package com.domain.membership.auth.repository;

import com.domain.membership.auth.entity.Account;
import com.domain.membership.common.type.AuthProvider;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<Account> findByEmailAndProvider(String email, AuthProvider provider);

    Optional<Account> findByProviderAndProviderId(AuthProvider provider, String providerId);
}
