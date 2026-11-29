# syntax=docker/dockerfile:1

# -------- Stage 1: Build with JDK 27 & Maven Wrapper --------
FROM eclipse-temurin:27-jdk-jammy AS builder
WORKDIR /workspace

COPY mvnw pom.xml checkstyle.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline

COPY src src
RUN ./mvnw -B clean package -DskipTests \
    && cp target/url-shorter-backend-*.jar target/app.jar

# -------- Stage 2: Minimal Non-Root JRE 27 Runtime --------
FROM eclipse-temurin:27-jre-jammy AS runtime

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system --gid 1001 appgroup \
    && useradd --system --uid 1001 --gid appgroup --shell /usr/sbin/nologin appuser

WORKDIR /app
RUN mkdir -p /app/logs && chown -R appuser:appgroup /app
COPY --from=builder --chown=appuser:appgroup /workspace/target/app.jar /app/app.jar

USER appuser:appgroup
EXPOSE 8080

ENV LOG_PATH=/app/logs
ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -Djava.security.egd=file:/dev/./urandom"

HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
    CMD curl -fsS http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
