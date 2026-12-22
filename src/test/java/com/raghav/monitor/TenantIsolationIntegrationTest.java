package com.raghav.monitor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.raghav.monitor.auth.JwtTokenProvider;
import com.raghav.monitor.auth.RefreshTokenService;
import com.raghav.monitor.auth.UserDetailsServiceImpl;
import com.raghav.monitor.auth.UserRepository;
import com.raghav.monitor.report.ReportStorageService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.mockito.Mockito.*;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TenantIsolationIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    @Autowired JwtTokenProvider tokens;
    @Autowired UserDetailsServiceImpl details;
    @Autowired UserRepository users;
    @Autowired RefreshTokenService refreshTokens;
    @Autowired EntityManager entities;
    @Autowired CacheManager cache;
    @MockitoBean ReportStorageService storage;

    private record Account(long id, String name, String bearer) {}
    private Account alice, bob, admin;
    private long service, other, alert;
    private String filename;

    private Account account(String role) {
        String name = "tenant-" + UUID.randomUUID();
        long id = db.queryForObject("""
                INSERT INTO users(username, password_hash, role) VALUES (?, 'unused', ?) RETURNING id
                """, Long.class, name, role);
        return new Account(id, name, "Bearer " + tokens.generateToken(details.loadUserByUsername(name)));
    }

    private long service(Long owner) {
        // Names and contact emails may match across accounts. Only owner_id grants access.
        return db.queryForObject("""
                INSERT INTO registered_services(name, base_url, owner_email, owner_id)
                VALUES ('checkout', 'https://example.org', 'shared@example.org', ?) RETURNING id
                """, Long.class, owner);
    }

    @BeforeEach
    void seed() {
        alice = account("VIEWER");
        bob = account("VIEWER");
        admin = account("ADMIN");
        service = service(alice.id());
        other = service(bob.id());
        db.update("INSERT INTO monitoring_configs(service_id, cron_expr) VALUES (?, '@daily')", service);
        db.update("""
                INSERT INTO health_check_results(service_id, status, response_time_ms, http_status)
                VALUES (?, 'UP', 120, 200)
                """, service);
        db.update("""
                INSERT INTO service_metrics_summary(service_id, period_type, period_start, uptime_pct)
                VALUES (?, 'DAILY', now(), 99)
                """, service);
        alert = db.queryForObject("""
                INSERT INTO alert_logs(service_id, alert_type, notified_email)
                VALUES (?, 'DOWN', 'alerts@example.org') RETURNING id
                """, Long.class, service);
        filename = "report-" + UUID.randomUUID() + ".csv";
        db.update("""
                INSERT INTO reports(service_id, filename, storage_location, period_from, period_to)
                VALUES (?, ?, 'private', now(), now())
                """, service, filename);
    }

    @AfterEach
    void evictTestKeys() {
        for (Account user : new Account[]{alice, bob, admin}) {
            cache.getCache("dashboard").evict("VIEWER:" + user.id());
            cache.getCache("dashboard").evict("ADMIN:" + user.id());
        }
    }

    private ResultActions as(Account user, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(AUTHORIZATION, user.bearer()));
    }

    private JsonNode data(ResultActions request) throws Exception {
        return json.readTree(request.andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString()).get("data");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/services/{id}", "/api/services/{id}/config",
            "/api/health/{id}/latest", "/api/health/{id}/history",
            "/api/metrics/{id}/history", "/api/metrics/{id}/summary", "/api/metrics/{id}/uptime",
            "/api/alerts/{id}", "/api/alerts/{id}?resolved=false", "/api/alerts/{id}/active",
            "/api/reports/{id}"
    })
    void serviceReadsRespectOwnership(String route) throws Exception {
        mvc.perform(get(route, service)).andExpect(status().isUnauthorized());
        for (long id : new long[]{service, -1}) {
            as(bob, get(route, id)).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Service not found with id: " + id))
                    .andExpect(jsonPath("$.data").doesNotExist());
        }
        verifyNoInteractions(storage);
        when(storage.getDownloadUrl(filename)).thenReturn("https://storage.example.org/signed");
        JsonNode owned = data(as(alice, get(route, service)));
        assertThat(owned.isEmpty()).isFalse();
        assertThat(data(as(admin, get(route, service)))).isEqualTo(owned);
    }

    @Test
    void registrationUsesPrincipalAndRejectsCrossAccountChanges() throws Exception {
        String payload = """
                {"name":"payments","baseUrl":"https://example.org","ownerEmail":"shared@example.org",
                 "ownerId":%d,"monitoringConfig":{"cronExpr":"@daily"}}
                """.formatted(bob.id());
        as(alice, post("/api/services").contentType(APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.ownerUsername").value(alice.name()));
        as(bob, post("/api/services").contentType(APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.ownerUsername").value(bob.name()));
        as(bob, put("/api/services/{id}", service).contentType(APPLICATION_JSON)
                .content("{\"name\":\"changed\",\"active\":false}")).andExpect(status().isNotFound());
        as(bob, delete("/api/services/{id}", service)).andExpect(status().isNotFound());
        as(alice, get("/api/services/{id}", service)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true))
                .andExpect(jsonPath("$.data.name").value("checkout"));
        as(alice, delete("/api/services/{id}", service)).andExpect(status().isOk());
        as(bob, get("/api/health/{id}/history", service)).andExpect(status().isNotFound());
        as(alice, get("/api/health/{id}/history", service)).andExpect(status().isOk());
        as(admin, put("/api/services/{id}", service).contentType(APPLICATION_JSON)
                .content("{\"active\":true}")).andExpect(status().isOk());
    }

    @Test
    void dashboardAndRegistryStayIsolatedAcrossCacheHitsAndRoleChanges() throws Exception {
        long legacy = service(null);
        as(admin, get("/api/services")).andExpect(jsonPath("$.data[*].id",
                hasItems((int) service, (int) other, (int) legacy)));
        as(admin, get("/api/metrics/dashboard")).andExpect(jsonPath("$.data[*].serviceId",
                hasItems((int) service, (int) other, (int) legacy)));
        assertThat(cache.getCache("dashboard").get("ADMIN:" + admin.id())).isNotNull();
        for (int i = 0; i < 2; i++) {
            assertVisible(alice, service);
            assertVisible(bob, other);
        }
        as(alice, get("/api/services/{id}", legacy)).andExpect(status().isNotFound());
        as(admin, get("/api/services/{id}", legacy)).andExpect(status().isOk());
        db.update("UPDATE users SET role = 'VIEWER' WHERE id = ?", admin.id());
        entities.clear();
        as(admin, get("/api/metrics/dashboard")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());
    }

    private void assertVisible(Account account, long id) throws Exception {
        as(account, get("/api/services")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value((int) id));
        as(account, get("/api/metrics/dashboard")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].serviceId").value((int) id));
    }

    @Test
    void onlyAdminsMayChangeConfigsResolveAlertsOrManageUsers() throws Exception {
        String config = "/api/services/{id}/config";
        String payload = "{\"cronExpr\":\"@hourly\"}";
        for (Account viewer : new Account[]{alice, bob}) {
            as(viewer, post(config, other).contentType(APPLICATION_JSON).content(payload)).andExpect(status().isForbidden());
            as(viewer, put(config, service).contentType(APPLICATION_JSON).content(payload)).andExpect(status().isForbidden());
            as(viewer, delete(config, service)).andExpect(status().isForbidden());
            as(viewer, put("/api/alerts/{id}/resolve", alert)).andExpect(status().isForbidden());
            as(viewer, get("/api/users")).andExpect(status().isForbidden());
            as(viewer, post("/api/users").contentType(APPLICATION_JSON)
                    .content("{\"username\":\"other\",\"password\":\"unused\",\"role\":\"ADMIN\"}"))
                    .andExpect(status().isForbidden());
            as(viewer, put("/api/users/{id}/deactivate", admin.id())).andExpect(status().isForbidden());
            as(viewer, post("/api/metrics/admin/aggregate/hourly")).andExpect(status().isForbidden());
            as(viewer, post("/api/metrics/admin/aggregate/daily")).andExpect(status().isForbidden());
            as(viewer, get("/api/users/me")).andExpect(jsonPath("$.data.username").value(viewer.name()));
        }
        as(admin, post(config, other).contentType(APPLICATION_JSON).content(payload)).andExpect(status().isCreated());
        as(admin, put(config, service).contentType(APPLICATION_JSON).content(payload)).andExpect(status().isOk());
        as(admin, delete(config, service)).andExpect(status().isOk());
        as(admin, put("/api/alerts/{id}/resolve", alert)).andExpect(status().isOk());
    }

    @Test
    void reportsAreAuthorizedBeforeStorageAccessOrRedirect() throws Exception {
        String generate = "/api/reports/{id}/generate";
        String download = "/api/reports/download/{filename}";
        mvc.perform(get(download, filename)).andExpect(status().isUnauthorized());
        as(bob, post(generate, service)).andExpect(status().isNotFound());
        as(bob, get(download, filename)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Report not found: " + filename))
                .andExpect(header().doesNotExist("Location"));
        as(bob, get(download, "missing.csv")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Report not found: missing.csv"));
        verifyNoInteractions(storage);
        String url = "https://storage.example.org/signed";
        when(storage.getDownloadUrl(anyString())).thenReturn(url);
        when(storage.store(anyString(), any())).thenReturn("private");
        for (Account allowed : new Account[]{alice, admin}) {
            as(allowed, post(generate, service)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.downloadUrl").value(url));
            as(allowed, get(download, filename)).andExpect(status().isFound())
                    .andExpect(redirectedUrl(url));
        }
    }

    @Test
    void localFileDownloadUsesTheSamePolicy(@TempDir Path temp) throws Exception {
        Path path = Files.writeString(temp.resolve(filename), "private csv");
        db.update("UPDATE reports SET storage_location = ? WHERE filename = ?", path.toString(), filename);
        when(storage.getDownloadUrl(filename)).thenReturn("http://localhost:8080/api/reports/download/" + filename);
        as(bob, get("/api/reports/download/{name}", filename)).andExpect(status().isNotFound());
        verifyNoInteractions(storage);
        as(alice, get("/api/reports/download/{name}", filename)).andExpect(status().isOk())
                .andExpect(content().string("private csv"));
    }

    @Test
    void disabledAccountLosesAccessEvenWithValidTokensAndCachedData() throws Exception {
        assertVisible(alice, service);
        String refresh = refreshTokens.create(users.findById(alice.id()).orElseThrow()).getToken();
        as(admin, put("/api/users/{id}/deactivate", alice.id())).andExpect(status().isOk());
        entities.flush();
        entities.clear();
        as(alice, get("/api/metrics/dashboard")).andExpect(status().isUnauthorized());
        as(alice, get("/api/services/{id}", service)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh").contentType(APPLICATION_JSON)
                .content(json.writeValueAsBytes(java.util.Map.of("refreshToken", refresh))))
                .andExpect(status().isUnauthorized());
    }
}
