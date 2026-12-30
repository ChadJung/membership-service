package com.domain.membership.auth.security;

import com.domain.membership.common.auth.JwtSupport;
import com.domain.membership.common.type.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

// Populates the SecurityContext from a Bearer access token so endpoints like
// /api/v1/auth/me can resolve "who is calling" without a path variable.
// Downstream services (member/payment) don't run this filter themselves —
// they trust the X-User-Id header the gateway injects after doing this same
// verification (see api-gateway's JwtAuthenticationGlobalFilter).
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtSupport jwtSupport;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")) {
            try {
                Claims claims = jwtSupport.parse(header.substring(7));
                if (JwtSupport.TYPE_ACCESS.equals(claims.get(JwtSupport.CLAIM_TYPE, String.class))) {
                    Long accountId = JwtSupport.accountId(claims);
                    Role role = JwtSupport.role(claims);
                    var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
                    var authentication = new UsernamePasswordAuthenticationToken(accountId, null, authorities);
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (JwtException ignored) {
                // Leave the context unauthenticated; the filter chain's
                // authorizeHttpRequests rules decide whether that's fatal.
            }
        }
        chain.doFilter(request, response);
    }
}
