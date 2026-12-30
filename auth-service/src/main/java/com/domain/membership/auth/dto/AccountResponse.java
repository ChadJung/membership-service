package com.domain.membership.auth.dto;

import com.domain.membership.auth.entity.Account;
import com.domain.membership.common.type.AuthProvider;
import com.domain.membership.common.type.Role;

import java.time.LocalDateTime;

public record AccountResponse(
        Long id,
        String email,
        AuthProvider provider,
        Role role,
        LocalDateTime createdAt
) {
    public static AccountResponse from(Account account) {
        return new AccountResponse(
                account.getId(), account.getEmail(), account.getProvider(),
                account.getRole(), account.getCreatedAt());
    }
}
