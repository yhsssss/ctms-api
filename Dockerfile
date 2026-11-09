FROM eclipse-temurin:21-jdk AS builder
WORKDIR /app
COPY gradlew gradlew
COPY gradle gradle
COPY build.gradle settings.gradle ./
COPY src src
# bootJar 만 — build 는 -plain.jar 까지 만들어 아래 COPY *.jar 가 두 파일을 만나 실패함
RUN chmod +x gradlew && ./gradlew bootJar --no-daemon

# Playwright Java image includes Chromium
FROM mcr.microsoft.com/playwright/java:v1.44.0-jammy
WORKDIR /app

RUN mkdir -p /app/uploads

# PDF 로고. docker-compose 는 이 자리에 ./branding 을 마운트해 덮어씀 —
# 마운트가 없는 환경(Railway 등)에서는 이미지에 든 파일을 씀
COPY branding /app/branding
ENV PDF_LOGO_PATH=/app/branding/logo.png

COPY --from=builder /app/build/libs/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
