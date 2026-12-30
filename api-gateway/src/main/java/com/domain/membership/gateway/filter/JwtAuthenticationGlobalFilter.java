package com.domain.membership.gateway.filter;

import com.domain.membership.common.auth.JwtSupport;
import com.domain.membership.common.type.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/**
 * State-changing membership/payment endpoints require a valid access token;
 * everything else (all GETs, /api/v1/auth/**, /oauth2/**) passes through —
 * auth-service enforces its own protected paths (e.g. /me) internally.
 * On success this strips any client-supplied X-User-Id/X-User-Role headers
 * and replaces them with values derived from the verified token, so
 * member-service/payment-service can trust those headers without running
 * their own JWT verification.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationGlobalFilter implements GlobalFilter, Ordered {

    private static final String HEADER_USER_ID = "X-User-Id";
    private static final String HEADER_USER_ROLE = "X-User-Role";

    private final JwtSupport jwtSupport;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        if (!requiresAuth(request)) {
            return chain.filter(exchange);
        }

        String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            return unauthorized(exchange, "로그인이 필요합니다.");
        }

        Claims claims;
        try {
            claims = jwtSupport.parse(header.substring(7));
        } catch (JwtException e) {
            return unauthorized(exchange, "유효하지 않거나 만료된 토큰입니다.");
        }
        if (!JwtSupport.TYPE_ACCESS.equals(claims.get(JwtSupport.CLAIM_TYPE, String.class))) {
            return unauthorized(exchange, "액세스 토큰으로 요청해야 합니다.");
        }

        Long userId = JwtSupport.accountId(claims);
        Role role = JwtSupport.role(claims);

        ServerHttpRequest mutated = request.mutate()
                .headers(h -> {
                    h.remove(HEADER_USER_ID);
                    h.remove(HEADER_USER_ROLE);
                    h.set(HEADER_USER_ID, String.valueOf(userId));
                    h.set(HEADER_USER_ROLE, role.name());
                })
                .build();

        return chain.filter(exchange.mutate().request(mutated).build());
    }

    private boolean requiresAuth(ServerHttpRequest request) {
        String path = request.getURI().getPath();
        HttpMethod method = request.getMethod();
        if (HttpMethod.POST.equals(method) && "/api/v1/memberships".equals(path)) {
            return true;
        }
        if (HttpMethod.DELETE.equals(method) && path.startsWith("/api/v1/memberships/")) {
            return true;
        }
        return HttpMethod.POST.equals(method) && "/api/v1/payments".equals(path);
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = "{\"success\":false,\"error\":{\"code\":\"AUTH_005\",\"message\":\"" + message + "\"}}";
        var buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
