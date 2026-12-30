package com.domain.membership.auth.controller;

import com.domain.membership.auth.dto.AccountResponse;
import com.domain.membership.auth.dto.LoginRequest;
import com.domain.membership.auth.dto.RefreshRequest;
import com.domain.membership.auth.dto.SignupRequest;
import com.domain.membership.auth.dto.TokenResponse;
import com.domain.membership.auth.service.AuthService;
import com.domain.membership.common.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<TokenResponse> signup(@RequestBody @Valid SignupRequest request) {
        return ApiResponse.success(authService.signup(request));
    }

    @PostMapping("/login")
    public ApiResponse<TokenResponse> login(@RequestBody @Valid LoginRequest request) {
        return ApiResponse.success(authService.login(request));
    }

    @PostMapping("/refresh")
    public ApiResponse<TokenResponse> refresh(@RequestBody @Valid RefreshRequest request) {
        return ApiResponse.success(authService.refresh(request.refreshToken()));
    }

    // Identity comes from the JWT set by JwtAuthenticationFilter, not a path
    // variable — callers can only ever look up their own account.
    @GetMapping("/me")
    public ApiResponse<AccountResponse> me(Authentication authentication) {
        Long accountId = (Long) authentication.getPrincipal();
        return ApiResponse.success(authService.me(accountId));
    }
}
