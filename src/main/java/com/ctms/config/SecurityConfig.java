package com.ctms.config;

import com.ctms.common.ApiResponse;
import com.ctms.common.exception.ErrorCode;
import com.ctms.infrastructure.security.JwtAuthenticationFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ObjectMapper objectMapper;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**").permitAll()
                // 403/404 등은 /error 로 다시 디스패치되는데, 그때는 JWT 필터가 돌지 않아 익명으로 보임.
                // 막아 두면 원래 상태 대신 401 이 나가서 권한 부족도 로그아웃으로 처리됨
                .requestMatchers("/error").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/studies/**").hasAnyRole("ADMIN", "PM")
                .requestMatchers(HttpMethod.PUT, "/api/studies/**").hasAnyRole("ADMIN", "PM")
                .requestMatchers("/api/question-bank/**").hasAnyRole("ADMIN", "PM")
                // CRA는 for-report(GET)만 접근 허용, 나머지 템플릿 편집은 ADMIN/PM만
                .requestMatchers(HttpMethod.GET, "/api/templates/for-report").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/templates/available").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/templates/**").hasAnyRole("ADMIN", "PM")
                .requestMatchers(HttpMethod.PUT, "/api/templates/**").hasAnyRole("ADMIN", "PM")
                .requestMatchers(HttpMethod.DELETE, "/api/templates/**").hasAnyRole("ADMIN", "PM")
                .requestMatchers(HttpMethod.GET, "/api/templates/**").hasAnyRole("ADMIN", "PM")
                // 본인 정보는 역할이 없어도 조회 가능 - (역할 미지정 안내용)
                .requestMatchers(HttpMethod.GET, "/api/users/me").authenticated()
                // 그 외에는 CTMS 역할이 지정된 사용자만 — portal 에서 갓 들어온 미지정 사용자 차단
                .anyRequest().hasAnyRole("ADMIN", "PM", "CRA", "DM")
            )
            // 토큰이 없거나 무효면 401 — 기본값(403)이면 권한 부족과 구분이 안 돼 프론트가 로그인 화면으로 보내지 못함.
            // 로그인은 됐지만 역할이 모자란 경우는 403
            .exceptionHandling(e -> e.authenticationEntryPoint((request, response, ex) -> {
                response.setStatus(ErrorCode.UNAUTHORIZED.getStatus().value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding("UTF-8");
                objectMapper.writeValue(response.getWriter(),
                        ApiResponse.fail(ErrorCode.UNAUTHORIZED.getMessage()));
            }))
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of("*"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
