package com.domain.membership.auth.security;

import com.domain.membership.auth.entity.Account;
import com.domain.membership.auth.repository.AccountRepository;
import com.domain.membership.common.auth.JwtSupport;
import com.domain.membership.common.exception.BusinessException;
import com.domain.membership.common.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

// Bridges Spring Security's session-based OAuth2 login handshake back into
// this project's stateless JWT model: once Google/Kakao confirm the user,
// issue our own access+refresh tokens and hand them to the SPA via a URL
// fragment (never a query param, so tokens don't land in server access logs).
@Component
@RequiredArgsConstructor
public class OAuth2LoginSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final AccountRepository accountRepository;
    private final JwtSupport jwtSupport;

    @Value("${app.oauth2.frontend-redirect-uri}")
    private String frontendRedirectUri;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                         Authentication authentication) throws IOException {
        OAuth2User oAuth2User = (OAuth2User) authentication.getPrincipal();
        Long accountId = ((Number) oAuth2User.getAttributes()
                .get(CustomOAuth2UserService.ATTR_ACCOUNT_ID)).longValue();

        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND));

        String accessToken = jwtSupport.issueAccessToken(account.getId(), account.getEmail(), account.getRole());
        String refreshToken = jwtSupport.issueRefreshToken(account.getId(), account.getEmail(), account.getRole());

        String redirectUrl = frontendRedirectUri
                + "#access_token=" + accessToken
                + "&refresh_token=" + refreshToken
                + "&role=" + account.getRole();
        getRedirectStrategy().sendRedirect(request, response, redirectUrl);
    }
}
