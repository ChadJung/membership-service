package com.domain.membership.auth;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class AuthServiceApplicationTest {

    @Test
    @DisplayName("OAuth2 키가 없어도 애플리케이션이 기동한다")
    void contextLoadsWithoutOAuthCredentials() {
    }
}
