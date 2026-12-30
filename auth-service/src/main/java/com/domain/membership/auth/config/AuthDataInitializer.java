package com.domain.membership.auth.config;

import com.domain.membership.auth.entity.Account;
import com.domain.membership.auth.repository.AccountRepository;
import com.domain.membership.common.type.AuthProvider;
import com.domain.membership.common.type.Role;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Seeds a demo admin and a demo regular account on startup when the table is
 * empty, so the login flow is exercisable without a real signup first.
 * These accounts are unrelated to member-service's userId 1001-2000 seed
 * range (auth accounts get fresh identity-generated ids) — subscribing with
 * either seeded account here creates a brand-new Member row rather than
 * reusing the historical demo data.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthDataInitializer implements CommandLineRunner {

    private static final String DEMO_PASSWORD = "Demo1234!";
    private static final String ADMIN_PASSWORD = "Admin1234!";

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        if (accountRepository.count() > 0) {
            return;
        }

        Account admin = Account.builder()
                .email("admin@membership.local")
                .passwordHash(passwordEncoder.encode(ADMIN_PASSWORD))
                .provider(AuthProvider.LOCAL)
                .role(Role.ADMIN)
                .build();
        Account demoUser = Account.local("demo@membership.local", passwordEncoder.encode(DEMO_PASSWORD));

        accountRepository.saveAll(List.of(admin, demoUser));

        log.info("인증 시드 데이터 등록 완료: admin@membership.local / {} (ADMIN), demo@membership.local / {} (USER)",
                ADMIN_PASSWORD, DEMO_PASSWORD);
    }
}
