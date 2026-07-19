# ===================================================================
# BananaBillPro Backend — Multi-Stage Production Dockerfile
# ===================================================================
# Build: docker build -t bananabill-backend .
# Run:   docker run -p 8080:8080 --env-file .env bananabill-backend
# ===================================================================

# ============ Stage 1: Build ============
FROM maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /app

# Copy parent POM + all module POMs first (for dependency caching)
COPY pom.xml .
COPY common/pom.xml common/pom.xml
COPY billing-service/pom.xml billing-service/pom.xml
COPY farmer-service/pom.xml farmer-service/pom.xml
COPY analytics-service/pom.xml analytics-service/pom.xml
COPY identity-service/pom.xml identity-service/pom.xml
COPY gateway/pom.xml gateway/pom.xml
COPY monolith/pom.xml monolith/pom.xml

# Download dependencies (cached unless POMs change)
RUN mvn dependency:go-offline -B -q

# Copy source code
COPY common/src common/src
COPY billing-service/src billing-service/src
COPY farmer-service/src farmer-service/src
COPY analytics-service/src analytics-service/src
COPY identity-service/src identity-service/src
COPY gateway/src gateway/src
COPY monolith/src monolith/src

# Build (skip tests — tests run in CI pipeline)
RUN mvn clean package -pl monolith -am -DskipTests -B -q

# ============ Stage 2: Runtime ============
FROM eclipse-temurin:17-jre-alpine AS runtime

# Security: Run as non-root user
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
RUN apk add --no-cache curl tzdata

# Set timezone to IST
ENV TZ=Asia/Kolkata

WORKDIR /app

# Copy only the built JAR from build stage
COPY --from=build /app/monolith/target/*.jar app.jar

# Change ownership
RUN chown -R appuser:appgroup /app

# Switch to non-root user
USER appuser

# JVM Performance Tuning
ENV JAVA_OPTS="\
  -XX:+UseContainerSupport \
  -XX:MaxRAMPercentage=75.0 \
  -XX:InitialRAMPercentage=50.0 \
  -XX:+ExitOnOutOfMemoryError \
  -XX:+UseG1GC \
  -XX:+UseStringDeduplication \
  -Djava.security.egd=file:/dev/./urandom \
  -Dfile.encoding=UTF-8"

# No hardcoded secrets! All from env vars / docker-compose
# Required: JWT_SECRET, MONGODB_URI, SPRING_PROFILES_ACTIVE

EXPOSE 8080

# Health check via Spring Actuator
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD curl -f http://localhost:8080/api/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
