package com.ctms.domain.user.controller;

import com.ctms.common.ApiResponse;
import com.ctms.domain.user.service.AuthService;
import com.ctms.infrastructure.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /** 접속 IP 는 프록시 뒤에서도 실제 IP — application.yml 의 server.forward-headers-strategy */
    @PostMapping("/login")
    public ApiResponse<TokenResponse> login(@Valid @RequestBody LoginRequest request,
                                            HttpServletRequest httpRequest) {
        String token = authService.login(request.email(), request.password(), httpRequest.getRemoteAddr());
        return ApiResponse.ok(new TokenResponse(token));
    }

    /**
     * 이 계정으로 발급된 토큰을 모두 무효로 한다 (다른 기기 포함).
     * 토큰이 없거나 이미 무효여도 200 — 프론트는 결과와 상관없이 저장된 토큰을 지우면 된다
     */
    @PostMapping("/logout")
    public ApiResponse<Void> logout(@AuthenticationPrincipal UserPrincipal principal) {
        if (principal != null) {
            authService.logout(principal.getId());
        }
        return ApiResponse.ok();
    }

    /** email 은 이메일 또는 portal 로그인 아이디  TODO: 아이디만 남기도록 정리해 도 될듯 (Sunny) */
    public record LoginRequest(
            @NotBlank String email,
            @NotBlank String password) {}

    public record TokenResponse(String accessToken) {}
}
