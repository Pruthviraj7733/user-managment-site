ARG ARTIFACT=builder
ARG TOMCAT_IMAGE=tomcat:10.1-jre21-temurin
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp clean verify

# CI can reuse the exploded WAR produced by a successful Maven verify.
FROM scratch AS verified
COPY target/nexora/ /build/target/nexora/
FROM ${ARTIFACT} AS artifact

FROM ${TOMCAT_IMAGE}
LABEL org.opencontainers.image.title="Nexora HRMS" org.opencontainers.image.version="2.0.0"
WORKDIR /usr/local/tomcat
RUN set -eux; \
    groupadd -g 10001 appuser; \
    useradd -u 10001 -g 10001 -M -s /usr/sbin/nologin appuser; \
    command -v curl; \
    mkdir -p conf/Catalina/localhost; \
    chown -R 10001:10001 conf/Catalina logs temp work webapps; \
    ln -s /usr/local/tomcat/webapps/ROOT /opt/nexora
COPY --chown=10001:10001 --from=artifact /build/target/nexora/ webapps/ROOT/
USER 10001:10001
EXPOSE 8080
CMD ["catalina.sh","run"]
