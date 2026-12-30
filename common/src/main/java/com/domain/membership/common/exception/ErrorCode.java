package com.domain.membership.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // Member
    ALREADY_SUBSCRIBED(HttpStatus.CONFLICT, "MEMBER_001", "이미 활성화된 멤버십이 존재합니다."),
    MEMBERSHIP_NOT_FOUND(HttpStatus.NOT_FOUND, "MEMBER_002", "멤버십 정보를 찾을 수 없습니다."),

    // Payment
    PAYMENT_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "PAYMENT_001", "결제 처리에 실패했습니다."),
    PAYMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "PAYMENT_002", "결제 정보를 찾을 수 없습니다."),
    PAYMENT_ALREADY_PAID(HttpStatus.CONFLICT, "PAYMENT_003", "이번 결제 주기에 이미 완료된 결제가 있습니다."),

    // Benefit
    BENEFIT_NOT_AVAILABLE(HttpStatus.BAD_REQUEST, "BENEFIT_001", "사용 가능한 혜택이 없습니다."),

    // Auth
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "AUTH_001", "이미 가입된 이메일입니다."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "AUTH_002", "이메일 또는 비밀번호가 올바르지 않습니다."),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH_003", "유효하지 않거나 만료된 토큰입니다."),
    ACCOUNT_NOT_FOUND(HttpStatus.NOT_FOUND, "AUTH_004", "계정 정보를 찾을 수 없습니다."),
    AUTHENTICATION_REQUIRED(HttpStatus.UNAUTHORIZED, "AUTH_005", "로그인이 필요합니다."),

    // Common
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "COMMON_001", "잘못된 입력값입니다."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON_002", "서버 내부 오류가 발생했습니다."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "COMMON_003", "본인 또는 관리자만 수행할 수 있는 작업입니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
