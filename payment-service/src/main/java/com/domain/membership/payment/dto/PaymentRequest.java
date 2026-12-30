package com.domain.membership.payment.dto;

import jakarta.validation.constraints.NotBlank;

// userId is not a client-supplied field: the gateway's JWT filter injects it
// as the X-User-Id header, so a caller can only ever pay for themselves.
public record PaymentRequest(
        @NotBlank(message = "결제 수단은 필수입니다.")
        String paymentMethod,

        // Optional client-generated key: retrying the same request returns the
        // original payment instead of charging again.
        String idempotencyKey
) {
}
