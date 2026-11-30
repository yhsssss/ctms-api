package com.ctms;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import java.util.TimeZone;

@SpringBootApplication
@EnableJpaAuditing(auditorAwareRef = "securityAuditorAware")
public class CtmsApplication {

    /**
     * CTMS 업무 시각 = 미국 동부 (사내·회사 서버와 같음). 저장되는 일시(create_dttm, submitted_at 등)가 이 시각으로 찍힌다.
     * PC 시간대를 따르면 한국 PC 에서 로컬로 운영 DB 에 붙였을 때 14시간 어긋난 시각이 저장된다 (2026-11-30).
     * main 에서 정해 두면 ./gradlew bootRun · IntelliJ 실행 · java -jar · 서버 컨테이너 모두 같다.
     * (JDBC 쪽 시간대는 따로 DB_TIMEZONE)
     */
    static final String APP_TIME_ZONE = "America/New_York";

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone(APP_TIME_ZONE));
        SpringApplication.run(CtmsApplication.class, args);
    }
}
