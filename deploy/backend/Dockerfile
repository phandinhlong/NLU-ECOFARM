# WildFly 32 (Jakarta EE 10, Java 17) — build WAR từ Maven, copy vào image
FROM eclipse-temurin:17-jdk-alpine AS builder

WORKDIR /build
COPY ecofarm_backend/pom.xml .
COPY ecofarm_backend/src ./src
COPY ecofarm_backend/mvnw .
COPY ecofarm_backend/.mvn ./.mvn
RUN chmod +x mvnw && ./mvnw -B -DskipTests package

# ---- Runtime ----
FROM quay.io/wildfly/wildfly:32.0.1.Final-jdk17

USER root
RUN set -eux; \
    cat /etc/os-release || true; \
    command -v microdnf || true; \
    command -v dnf || true; \
    command -v yum || true; \
    command -v apt-get || true; \
    command -v apk || true
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

COPY --from=builder /build/target/ecofarm_backend-1.0-SNAPSHOT.war /opt/jboss/wildfly/standalone/deployments/ROOT.war

RUN mkdir -p /data/uploads /opt/jboss/wildfly/standalone/log \
    && chown -R jboss:jboss /data/uploads /opt/jboss/wildfly/standalone/log

USER jboss

EXPOSE 8080 9990

HEALTHCHECK --interval=30s --timeout=10s --start-period=40s --retries=3 \
  CMD curl -f http://localhost:8080/health || exit 1

ENTRYPOINT ["/opt/jboss/wildfly/bin/standalone.sh", "-b", "0.0.0.0", "-bmanagement", "0.0.0.0"]
