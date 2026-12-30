package com.domain.membership.member.dto;

import com.domain.membership.common.type.MembershipGrade;
import jakarta.validation.constraints.NotNull;

// userId is not a client-supplied field: the gateway's JWT filter injects it
// as the X-User-Id header, so a caller can only ever subscribe as themselves.
public record MemberSubscribeRequest(
        @NotNull(message = "멤버십 등급은 필수입니다.")
        MembershipGrade grade
) {
}
