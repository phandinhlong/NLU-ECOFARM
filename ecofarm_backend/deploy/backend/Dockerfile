FROM debian:bookworm-slim

ENV DEBIAN_FRONTEND=noninteractive
ENV WILDFLY_VERSION=36.0.1.Final
ENV WILDFLY_HOME=/opt/wildfly
ENV LANG=C.UTF-8

RUN apt-get update \
 && apt-get install -y --no-install-recommends curl tar gzip openjdk-17-jdk-headless \
 && rm -rf /var/lib/apt/lists/*

RUN curl -fsSL "https://github.com/wildfly/wildfly/releases/download/${WILDFLY_VERSION}/wildfly-${WILDFLY_VERSION}.tar.gz" -o /tmp/wildfly.tar.gz \
 && tar -xzf /tmp/wildfly.tar.gz -C /opt \
 && mv "/opt/wildfly-${WILDFLY_VERSION}" "${WILDFLY_HOME}" \
 && rm /tmp/wildfly.tar.gz

# PostgreSQL JDBC driver dưới dạng WildFly module.
# jboss-deployment-structure.xml của WAR khai báo dependency org.postgresql.postgresql,
# thiếu module này thì deployment fail ngay khi start.
COPY postgresql-module/ /opt/wildfly/modules/org/postgresql/postgresql/main/

EXPOSE 8080 9990

# Datasource java:jboss/datasources/EcofarmDS được deploy qua deployments/ecofarm-ds.xml
# (do deploy.sh render từ .env), không nhúng thông tin DB vào image.
CMD ["/opt/wildfly/bin/standalone.sh", "-b", "0.0.0.0", "-bmanagement", "127.0.0.1"]
