# CTMS API 이미지
#
# 빌드 인자
#   GRADLE_DISTRIBUTION_URL  gradle 배포본을 받을 주소 (선택). 비우면 gradle-wrapper.properties 그대로.
#                            services.gradle.org 가 막힌 망에서 빌드할 때 미러로 덮어쓴다 — 예)
#                            https://downloads.gradle.org/distributions/gradle-8.10-bin.zip
#
#   docker build -t ctms-api .
#
# 실행 값은 전부 환경변수 — DB_HOST, DB_PORT, DB_NAME, DB_USERNAME, DB_PASSWORD, JWT_SECRET 등
# (src/main/resources/application.yml, .env.example 참고)

FROM eclipse-temurin:21-jdk AS builder
WORKDIR /app
ARG GRADLE_DISTRIBUTION_URL=""
COPY gradlew gradlew
COPY gradle gradle
# 레포의 wrapper 설정은 그대로 두고 이 빌드 안에서만 주소를 바꾼다
RUN if [ -n "$GRADLE_DISTRIBUTION_URL" ]; then \
      sed -i "s#^distributionUrl=.*#distributionUrl=${GRADLE_DISTRIBUTION_URL}#" \
        gradle/wrapper/gradle-wrapper.properties; \
    fi \
 && chmod +x gradlew \
 && ./gradlew --no-daemon --version
COPY build.gradle settings.gradle ./
COPY src src
# bootJar 만 — build 는 -plain.jar 까지 만들어 아래 COPY *.jar 가 두 파일을 만나 실패함
RUN ./gradlew bootJar --no-daemon

# Playwright Java image includes Chromium
FROM mcr.microsoft.com/playwright/java:v1.44.0-jammy
WORKDIR /app

RUN mkdir -p /app/uploads

# PDF 로고. docker-compose 는 이 자리에 ./branding 을 마운트해 덮어씀 —
# 마운트가 없는 환경(Railway 등)에서는 이미지에 든 파일을 씀
COPY branding /app/branding
ENV PDF_LOGO_PATH=/app/branding/logo.png
ENV STORAGE_LOCAL_BASE_PATH=/app/uploads

COPY --from=builder /app/build/libs/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
