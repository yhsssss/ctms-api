package com.ctms.infrastructure.security;

import com.ctms.infrastructure.security.JwtTokenProvider.TokenClaims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final CustomUserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = resolveToken(request);
        if (StringUtils.hasText(token)) {
            jwtTokenProvider.parse(token).ifPresent(claims -> authenticate(claims, request));
        }
        filterChain.doFilter(request, response);
    }

    /**
     * 서명이 맞아도 아래면 인증하지 않는다 — 인증 없이 넘겨 401 로 끝나게 함
     * - 사용자가 없음
     * - 비활성 계정 (비활성화 즉시 끊김)
     * - 토큰 세대가 다름 (로그아웃·비밀번호 변경·비활성화 이전에 발급된 토큰)
     */
    private void authenticate(TokenClaims claims, HttpServletRequest request) {
        UserPrincipal principal;
        try {
            principal = userDetailsService.loadUserById(claims.userId());
        } catch (UsernameNotFoundException e) {
            return;
        }
        if (!principal.isEnabled() || principal.getTokenVersion() != claims.tokenVersion()) {
            return;
        }
        var auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private String resolveToken(HttpServletRequest request) {
        String bearer = request.getHeader("Authorization");
        if (StringUtils.hasText(bearer) && bearer.startsWith("Bearer ")) {
            return bearer.substring(7);
        }
        return null;
    }
}
