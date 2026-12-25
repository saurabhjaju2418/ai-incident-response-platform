# Beacon API — multi-stage build.
# Stage 1 builds the jar with Maven; stage 2 is a small JRE-only image
# that runs as a non-root user. See docs/DEPLOYMENT-CI-CD-DOCKER-K8S.md.
FROM maven:3-eclipse-temurin-25 AS build
WORKDIR /workspace
# Dependencies first (cached layer): only re-downloaded when pom.xml changes.
COPY pom.xml .
RUN mvn -q -B dependency:go-offline || true
COPY src src
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:25-jre
WORKDIR /app
# wget is only for the HEALTHCHECK below; no shell tools needed at runtime.
RUN apt-get update \
 && apt-get install -y --no-install-recommends wget \
 && rm -rf /var/lib/apt/lists/* \
 && groupadd --system --gid 10001 app \
 && useradd --system --uid 10001 --gid app --home-dir /app app
COPY --from=build --chown=app:app /workspace/target/beacon-incident-api-*.jar app.jar
USER app
EXPOSE 8080
# Spring Boot Actuator health (probes enabled in application.yml).
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -q -O /dev/null http://127.0.0.1:8080/actuator/health || exit 1
ENTRYPOINT ["java","-XX:MaxRAMPercentage=75","-jar","/app/app.jar"]
