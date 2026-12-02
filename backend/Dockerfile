# syntax=docker/dockerfile:1
FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /workspace
COPY gradlew gradlew.bat settings.gradle build.gradle gradle.properties ./
COPY gradle ./gradle
COPY backend ./backend
ARG SERVICE
RUN --mount=type=cache,target=/root/.gradle,sharing=locked \
    chmod +x gradlew && ./gradlew --no-daemon ":${SERVICE}:bootJar"

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S abacus && adduser -S -G abacus abacus
ARG SERVICE
COPY --from=build --chown=abacus:abacus /workspace/backend/${SERVICE}/build/libs/${SERVICE}.jar app.jar
USER abacus
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
