package com.domain.membership.gateway.config;

import com.domain.membership.common.auth.JwtSupport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class JwtConfig {

    @Bean
    public JwtSupport jwtSupport(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.access-ttl-seconds}") long accessTtlSeconds,
            @Value("${app.jwt.refresh-ttl-seconds}") long refreshTtlSeconds) {
        // The gateway only ever calls parse(); TTLs are unused here but kept
        // so this bean shares the exact constructor contract as auth-service's.
        return new JwtSupport(secret, accessTtlSeconds * 1000, refreshTtlSeconds * 1000);
    }
}
