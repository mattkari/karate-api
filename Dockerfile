# Multi-stage Dockerfile for Karate Test Framework
# Builds and executes tests in a containerized environment

# Stage 1: Build stage
FROM maven:3.9.6-eclipse-temurin-17-alpine AS builder

WORKDIR /build

# Copy project files
COPY pom.xml .
COPY src ./src

# Build the project (download dependencies and compile)
RUN mvn clean install -DskipTests -q

# Stage 2: Runtime stage — slim JRE image
FROM eclipse-temurin:17-jre-alpine

# Install any additional runtime dependencies if needed
RUN apk add --no-cache bash curl

WORKDIR /app

# Copy built artifacts and Maven wrapper for test execution
COPY --from=builder /build/target ./target
COPY --from=builder /build/pom.xml .
COPY --from=builder /build/src ./src
# Copy Maven installation from builder for test execution
COPY --from=builder /usr/share/maven /usr/share/maven
RUN ln -s /usr/share/maven/bin/mvn /usr/bin/mvn

# Create directory for test reports and certificates
RUN mkdir -p /app/target/karate-reports /app/certs

# Set environment variables with defaults
ENV ENV=dev
ENV KARATE_OPTIONS=""
# SSL/TLS Configuration
ENV TRUSTSTORE_PATH=""
ENV TRUSTSTORE_PASSWORD=""
ENV KEYSTORE_PATH=""
ENV KEYSTORE_PASSWORD=""

# Default command runs all tests, conditionally applying SSL configuration
CMD ["sh", "-c", "\
  SSL_OPTS=''; \
  if [ -n \"$TRUSTSTORE_PATH\" ]; then SSL_OPTS=\"$SSL_OPTS -Djavax.net.ssl.trustStore=$TRUSTSTORE_PATH\"; fi; \
  if [ -n \"$TRUSTSTORE_PASSWORD\" ]; then SSL_OPTS=\"$SSL_OPTS -Djavax.net.ssl.trustStorePassword=$TRUSTSTORE_PASSWORD\"; fi; \
  if [ -n \"$KEYSTORE_PATH\" ]; then SSL_OPTS=\"$SSL_OPTS -Djavax.net.ssl.keyStore=$KEYSTORE_PATH\"; fi; \
  if [ -n \"$KEYSTORE_PASSWORD\" ]; then SSL_OPTS=\"$SSL_OPTS -Djavax.net.ssl.keyStorePassword=$KEYSTORE_PASSWORD\"; fi; \
  mvn test -Dkarate.env=${ENV} ${KARATE_OPTIONS} $SSL_OPTS"]
