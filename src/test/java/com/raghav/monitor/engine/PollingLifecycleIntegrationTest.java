package com.raghav.monitor.engine;

import com.raghav.monitor.service.MonitoringConfigService;
import com.raghav.monitor.service.RegisteredServiceService;
import com.raghav.monitor.service.dto.MonitoringConfigRequest;
import com.raghav.monitor.service.dto.RegisterServiceRequest;
import com.raghav.monitor.service.dto.UpdateServiceRequest;
import com.sun.net.httpserver.HttpServer;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest
class PollingLifecycleIntegrationTest {
    private static final MonitoringConfigRequest FAST =
            new MonitoringConfigRequest("* * * * * *", 10000, 200, null, 95.0);

    @Autowired RegisteredServiceService registry;
    @Autowired MonitoringConfigService configs;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcTemplate db;
    @Autowired Validator validator;

    HttpServer target;
    Long id;
    AtomicInteger requests = new AtomicInteger();
    CountDownLatch release = new CountDownLatch(1);

    @BeforeEach
    void setup() throws IOException {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("admin", null, List.of()));
        target = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        target.createContext("/", exchange -> {
            requests.incrementAndGet();
            try {
                release.await(15, TimeUnit.SECONDS);
                exchange.sendResponseHeaders(200, -1);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } finally {
                exchange.close();
            }
        });
        target.start();
    }

    private void register() {
        id = registry.register(new RegisterServiceRequest("poll-test-" + UUID.randomUUID(),
                "http://127.0.0.1:" + target.getAddress().getPort(), "test@example.org", FAST)).id();
    }

    private int results() {
        return db.queryForObject("select count(*) from health_check_results where service_id = ?", Integer.class, id);
    }

    private void active(boolean active) {
        registry.update(id, new UpdateServiceRequest(null, null, null, active));
    }

    private void assertStopped() {
        int count = requests.get();
        int saved = results();
        await().during(Duration.ofMillis(1500)).atMost(Duration.ofSeconds(3)).untilAsserted(() -> {
            assertThat(requests.get()).isEqualTo(count);
            assertThat(results()).isEqualTo(saved);
        });
    }

    @Test
    void pauseDuringHttpThenResumeAndDeregister() {
        register();
        await().until(() -> requests.get() == 1);
        active(false);
        release.countDown();
        configs.update(id, FAST);
        assertStopped();
        assertThat(results()).isZero();
        active(true);
        await().until(() -> results() > 0);
        registry.deregister(id);
        assertStopped();
    }

    @Test
    void rollbackKeepsOldScheduleAndConfigDeleteStopsIt() {
        release.countDown();
        register();
        await().until(() -> results() > 0);
        transactions.executeWithoutResult(tx -> {
            registry.deregister(id);
            tx.setRollbackOnly();
        });
        int before = results();
        await().until(() -> results() > before);
        configs.update(id, new MonitoringConfigRequest("0 0 0 1 1 *", 5000, 200, null, null));
        assertStopped();
        configs.update(id, FAST);
        int previous = results();
        await().until(() -> results() > previous);
        configs.delete(id);
        assertThat(registry.getById(id).monitoringConfig()).isNull();
        assertStopped();
        configs.create(id, FAST);
        await().until(() -> results() > previous + 1);
    }

    @Test
    void invalidOrImpossibleCronFailsValidationIncludingInlineRegistration() {
        for (String cron : new String[]{"* * * * *", "0 0 0 31 2 *", "*/0 * * * * *"}) {
            var invalid = new MonitoringConfigRequest(cron, null, null, null, null);
            assertThat(validator.validate(invalid)).isNotEmpty();
            assertThat(validator.validate(new RegisterServiceRequest("test", "http://localhost",
                    "test@example.org", invalid))).isNotEmpty();
        }
        assertThat(validator.validate(FAST)).isEmpty();
    }

    @AfterEach
    void cleanup() {
        release.countDown();
        target.stop(0);
        try {
            if (id != null) {
                registry.deregister(id);
                db.update("delete from registered_services where id = ?", id);
            }
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
