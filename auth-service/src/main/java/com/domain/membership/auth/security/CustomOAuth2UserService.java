package com.domain.membership.auth.security;

import com.domain.membership.auth.entity.Account;
import com.domain.membership.auth.repository.AccountRepository;
import com.domain.membership.common.type.AuthProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Google and Kakao expose completely different attribute shapes (Kakao
// nests email under "kakao_account"), so this normalizes both into an
// Account row keyed by (provider, providerId) before Spring Security
// hands control to OAuth2LoginSuccessHandler.
@Service
@RequiredArgsConstructor
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    static final String ATTR_ACCOUNT_ID = "_membership_account_id";

    private final AccountRepository accountRepository;

    @Override
    @Transactional
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        OAuth2User oAuth2User = super.loadUser(userRequest);
        String registrationId = userRequest.getClientRegistration().getRegistrationId();
        Map<String, Object> attributes = oAuth2User.getAttributes();

        AuthProvider provider;
        String providerId;
        String email;

        if ("kakao".equals(registrationId)) {
            provider = AuthProvider.KAKAO;
            providerId = String.valueOf(attributes.get("id"));
            @SuppressWarnings("unchecked")
            Map<String, Object> kakaoAccount = (Map<String, Object>) attributes.get("kakao_account");
            email = kakaoAccount != null ? (String) kakaoAccount.get("email") : null;
        } else {
            provider = AuthProvider.GOOGLE;
            providerId = (String) attributes.get("sub");
            email = (String) attributes.get("email");
        }

        if (email == null) {
            throw new OAuth2AuthenticationException(
                    "이메일 정보를 가져올 수 없습니다. " + registrationId + " 로그인 설정의 이메일 동의 항목을 확인하세요.");
        }

        Account account = findOrCreateAccount(provider, providerId, email);

        Map<String, Object> mergedAttributes = new HashMap<>(attributes);
        mergedAttributes.put(ATTR_ACCOUNT_ID, account.getId());

        String nameAttributeKey = userRequest.getClientRegistration()
                .getProviderDetails().getUserInfoEndpoint().getUserNameAttributeName();
        return new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_" + account.getRole().name())),
                mergedAttributes,
                nameAttributeKey);
    }

    private Account findOrCreateAccount(AuthProvider provider, String providerId, String email) {
        return accountRepository.findByProviderAndProviderId(provider, providerId)
                .orElseGet(() -> accountRepository.findByEmail(email)
                        .map(existing -> {
                            existing.linkProviderId(providerId);
                            return existing;
                        })
                        .orElseGet(() -> accountRepository.save(Account.oauth(email, provider, providerId))));
    }
}
