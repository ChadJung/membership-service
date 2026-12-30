package com.domain.membership.auth.service;

import com.domain.membership.auth.dto.AccountResponse;
import com.domain.membership.auth.dto.LoginRequest;
import com.domain.membership.auth.dto.SignupRequest;
import com.domain.membership.auth.dto.TokenResponse;
import com.domain.membership.auth.entity.Account;
import com.domain.membership.auth.repository.AccountRepository;
import com.domain.membership.common.auth.JwtSupport;
import com.domain.membership.common.exception.BusinessException;
import com.domain.membership.common.exception.ErrorCode;
import com.domain.membership.common.type.AuthProvider;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtSupport jwtSupport;

    @Transactional
    public TokenResponse signup(SignupRequest request) {
        if (accountRepository.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        Account account = Account.local(request.email(), passwordEncoder.encode(request.password()));
        accountRepository.save(account);
        return issueTokens(account);
    }

    public TokenResponse login(LoginRequest request) {
        Account account = accountRepository.findByEmailAndProvider(request.email(), AuthProvider.LOCAL)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS));

        if (account.getPasswordHash() == null
                || !passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        return issueTokens(account);
    }

    public TokenResponse refresh(String refreshToken) {
        Claims claims;
        try {
            claims = jwtSupport.parse(refreshToken);
        } catch (JwtException e) {
            throw new BusinessException(ErrorCode.INVALID_TOKEN);
        }
        if (!JwtSupport.TYPE_REFRESH.equals(claims.get(JwtSupport.CLAIM_TYPE, String.class))) {
            throw new BusinessException(ErrorCode.INVALID_TOKEN);
        }

        Account account = accountRepository.findById(JwtSupport.accountId(claims))
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND));
        return issueTokens(account);
    }

    public AccountResponse me(Long accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND));
        return AccountResponse.from(account);
    }

    private TokenResponse issueTokens(Account account) {
        String access = jwtSupport.issueAccessToken(account.getId(), account.getEmail(), account.getRole());
        String refresh = jwtSupport.issueRefreshToken(account.getId(), account.getEmail(), account.getRole());
        return new TokenResponse(access, refresh, account.getId(), account.getRole());
    }
}
