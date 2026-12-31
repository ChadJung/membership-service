package com.domain.membership.member.repository;

import com.domain.membership.member.entity.ProcessedPayment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedPaymentRepository extends JpaRepository<ProcessedPayment, Long> {
}
