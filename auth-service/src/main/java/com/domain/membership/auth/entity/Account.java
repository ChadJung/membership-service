package com.domain.membership.auth.entity;

import com.domain.membership.common.type.AuthProvider;
import com.domain.membership.common.type.Role;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "accounts", uniqueConstraints = {
        @UniqueConstraint(name = "uk_accounts_email", columnNames = "email"),
        @UniqueConstraint(name = "uk_accounts_provider_id", columnNames = {"provider", "provider_id"})
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 191)
    private String email;

    // Null for accounts that only ever logged in via OAuth2.
    @Column(length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AuthProvider provider;

    // Null for LOCAL accounts; the provider's subject/id for OAuth2 accounts.
    @Column(length = 100)
    private String providerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Builder
    public Account(String email, String passwordHash, AuthProvider provider, String providerId, Role role) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.provider = provider;
        this.providerId = providerId;
        this.role = role != null ? role : Role.USER;
        this.createdAt = LocalDateTime.now();
    }

    public static Account local(String email, String passwordHash) {
        return Account.builder()
                .email(email)
                .passwordHash(passwordHash)
                .provider(AuthProvider.LOCAL)
                .role(Role.USER)
                .build();
    }

    public static Account oauth(String email, AuthProvider provider, String providerId) {
        return Account.builder()
                .email(email)
                .provider(provider)
                .providerId(providerId)
                .role(Role.USER)
                .build();
    }

    // Backfills the provider id the first time an account originally created
    // via signup/login logs in through the matching OAuth2 provider.
    public void linkProviderId(String providerId) {
        this.providerId = providerId;
    }
}
