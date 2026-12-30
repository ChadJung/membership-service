package com.domain.membership.auth.dto;

import com.domain.membership.common.type.Role;

public record TokenResponse(
        String accessToken,
        String refreshToken,
        Long accountId,
        Role role
) {
}
