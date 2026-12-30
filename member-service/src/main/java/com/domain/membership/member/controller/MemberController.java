package com.domain.membership.member.controller;

import com.domain.membership.member.dto.MemberSubscribeRequest;
import com.domain.membership.member.dto.MemberResponse;
import com.domain.membership.member.service.MemberService;
import com.domain.membership.common.exception.BusinessException;
import com.domain.membership.common.exception.ErrorCode;
import com.domain.membership.common.response.ApiResponse;
import com.domain.membership.common.type.Role;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Objects;

@RestController
@RequestMapping("/api/v1/memberships")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MemberResponse> subscribe(
            @RequestHeader("X-User-Id") Long userId,
            @RequestBody @Valid MemberSubscribeRequest request) {
        return ApiResponse.success(memberService.subscribe(userId, request));
    }

    @DeleteMapping("/{userId}")
    public ApiResponse<MemberResponse> cancel(
            @RequestHeader("X-User-Id") Long callerId,
            @RequestHeader(value = "X-User-Role", required = false) String callerRole,
            @PathVariable Long userId) {
        // Self-service by default; ADMIN may cancel on behalf of any member.
        if (!Objects.equals(callerId, userId) && !Role.ADMIN.name().equals(callerRole)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        return ApiResponse.success(memberService.cancel(userId));
    }

    @GetMapping("/{userId}")
    public ApiResponse<MemberResponse> getMembership(@PathVariable Long userId) {
        return ApiResponse.success(memberService.getMembership(userId));
    }
}
