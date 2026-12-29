FROM eclipse-temurin:21-jre-jammy@sha256:82f1bb6eea38a04669b8c8a2acd21112cf4048805e652729d5de7f62335cb31a

WORKDIR /app

RUN groupadd --system --gid 10001 securefindings \
    && useradd --system --uid 10001 --gid 10001 --no-create-home \
        --home-dir /nonexistent --shell /usr/sbin/nologin securefindings

COPY --chown=10001:10001 target/securefindings-api-*.jar /app/app.jar

USER 10001:10001

EXPOSE 8080

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0"

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
