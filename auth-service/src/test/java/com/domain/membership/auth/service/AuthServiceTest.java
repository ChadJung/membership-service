package com.domain.membership.auth.service;

import com.domain.membership.auth.dto.LoginRequest;
import com.domain.membership.auth.dto.SignupRequest;
import com.domain.membership.auth.entity.Account;
import com.domain.membership.auth.repository.AccountRepository;
import com.domain.membership.common.auth.JwtSupport;
import com.domain.membership.common.exception.BusinessException;
import com.domain.membership.common.exception.ErrorCode;
import com.domain.membership.common.type.AuthProvider;
import com.domain.membership.common.type.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private final JwtSupport jwtSupport =
            new JwtSupport("test-secret-test-secret-test-secret-123", 60_000, 120_000);

    @Mock
    private AccountRepository accountRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(accountRepository, passwordEncoder, jwtSupport);
    }

    @Test
    @DisplayName("이미 가입된 이메일로는 가입할 수 없다")
    void signupRejectsDuplicateEmail() {
        given(accountRepository.existsByEmail("a@b.com")).willReturn(true);

        assertThatThrownBy(() -> authService.signup(new SignupRequest("a@b.com", "password1")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.EMAIL_ALREADY_EXISTS);
    }

    @Test
    @DisplayName("비밀번호가 틀리면 로그인에 실패한다")
    void loginRejectsWrongPassword() {
        given(accountRepository.findByEmailAndProvider("a@b.com", AuthProvider.LOCAL))
                .willReturn(Optional.of(Account.local("a@b.com", "hash")));
        given(passwordEncoder.matches("wrong", "hash")).willReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("a@b.com", "wrong")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_CREDENTIALS);
    }

    @Test
    @DisplayName("액세스 토큰으로는 토큰을 갱신할 수 없다")
    void refreshRejectsAccessToken() {
        String access = jwtSupport.issueAccessToken(1L, "a@b.com", Role.USER);

        assertThatThrownBy(() -> authService.refresh(access))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_TOKEN);
    }
}
