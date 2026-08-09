# ── Stage 1: Build ────────────────────────────────────────────────────────────
FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /app

# Copy pom first so dependency layer is cached separately from source
COPY pom.xml .
RUN mvn dependency:go-offline -q

COPY src ./src
RUN mvn package -DskipTests -q

# ── Stage 2: Runtime ──────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

# Non-root user for security
RUN groupadd -r appgroup && useradd -r -g appgroup appuser
USER appuser

COPY --from=builder /app/target/api-monitoring-platform-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8080

# Railway's private network (*.railway.internal, e.g. redis.railway.internal) is
# IPv6-only. The JVM prefers IPv4 by default, which makes it fail to connect to
# internal hostnames even when the target service is healthy — preferIPv6Addresses
# fixes DNS/connection resolution over Railway's private network.
ENTRYPOINT ["java", "-Djava.net.preferIPv6Addresses=true", "-jar", "app.jar"]
