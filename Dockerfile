# Stage 1: compile and test Java WAR
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /build
COPY pom.xml .
RUN mvn -B -ntp dependency:go-offline
COPY src ./src
RUN mvn -B -ntp clean verify

# Stage 2: minimal Tomcat runtime (JRE, no Maven)
FROM tomcat:10.1-jre21-temurin
LABEL org.opencontainers.image.title="Nexora User Management" org.opencontainers.image.version="1.0.0"
RUN apt-get update && \
    apt-get install -y --no-install-recommends curl iproute2 net-tools iputils-ping dnsutils unzip && \
    rm -rf /var/lib/apt/lists/*
RUN groupadd -g 10001 appuser && useradd -u 10001 -g 10001 -M -s /usr/sbin/nologin appuser
RUN rm -rf /usr/local/tomcat/webapps/*
COPY --from=builder /build/target/nexora.war /usr/local/tomcat/webapps/ROOT.war
RUN mkdir -p /opt/nexora && cd /opt/nexora && unzip -q /usr/local/tomcat/webapps/ROOT.war && \
    mkdir -p /usr/local/tomcat/conf/Catalina/localhost && \
    chown -R 10001:10001 /usr/local/tomcat/conf/Catalina /opt/nexora /usr/local/tomcat/logs /usr/local/tomcat/temp /usr/local/tomcat/work /usr/local/tomcat/webapps
WORKDIR /usr/local/tomcat
USER 10001:10001
EXPOSE 8080
CMD ["catalina.sh","run"]
