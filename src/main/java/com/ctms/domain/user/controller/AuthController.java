package com.ctms.domain.user.controller;

import com.ctms.common.ApiResponse;
import com.ctms.domain.user.service.AuthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ApiResponse<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        String token = authService.login(request.email(), request.password());
        return ApiResponse.ok(new TokenResponse(token));
    }

    public record LoginRequest(
            @Email @NotBlank String email,
            @NotBlank String password) {}

    public record TokenResponse(String accessToken) {}
}
