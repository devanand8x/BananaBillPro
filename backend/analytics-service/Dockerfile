# ============================================================
# analytics-service — Production Dockerfile (multi-stage)
# ============================================================

# ── Stage 1: Builder ─────────────────────────────────────────
FROM eclipse-temurin:17-jdk-alpine AS builder

WORKDIR /build

# Copy Maven wrapper and POM first (layer caching for deps)
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./

# Download dependencies (cached unless pom.xml changes)
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B -q

# Copy source and build
COPY src/ src/
RUN ./mvnw package -B -DskipTests -q \
    && mv target/*.jar target/app.jar

# ── Stage 2: Runtime ────────────────────────────────────────
FROM eclipse-temurin:17-jre-alpine

LABEL maintainer="BananaBillPro Team"
LABEL version="1.0.0"
LABEL description="BananaBillPro Analytics Service"

# Install curl for health checks, then clean up
RUN apk add --no-cache curl

# Create non-root user
RUN addgroup -g 1001 appgroup \
    && adduser -u 1001 -G appgroup -D -h /app appuser

WORKDIR /app

# Copy JAR from builder
COPY --from=builder --chown=appuser:appgroup /build/target/app.jar app.jar

# Switch to non-root user
USER appuser:appgroup

EXPOSE 8084

# Health check via Spring Boot Actuator
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD curl -f http://localhost:8084/actuator/health || exit 1

# JVM tuning for containers
ENTRYPOINT ["java", \
    "-XX:MaxRAMPercentage=75.0", \
    "-XX:+UseG1GC", \
    "-Djava.security.egd=file:/dev/./urandom", \
    "-jar", "app.jar"]
