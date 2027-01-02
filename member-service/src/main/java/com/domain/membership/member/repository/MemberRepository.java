package com.domain.membership.member.repository;

import com.domain.membership.member.entity.Member;
import com.domain.membership.common.type.MembershipStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    // A user keeps one row per membership (re-joining adds a new one), so a
    // lookup by userId alone must pick the newest row.
    Optional<Member> findFirstByUserIdOrderByIdDesc(Long userId);

    Optional<Member> findByUserIdAndStatus(Long userId, MembershipStatus status);

    boolean existsByUserIdAndStatus(Long userId, MembershipStatus status);

    @Query("SELECT m FROM Member m WHERE m.status = :status AND m.expiredAt < CURRENT_TIMESTAMP")
    List<Member> findExpiredMembers(@Param("status") MembershipStatus status);

    long countByStatus(MembershipStatus status);
}
