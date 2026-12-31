package com.domain.membership.member.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Persistable;

import java.time.LocalDateTime;

/**
 * Records a payment whose completion event has already renewed a membership.
 * Kafka delivers at least once; the primary key on paymentId rejects a second
 * renewal for the same payment.
 */
@Entity
@Table(name = "processed_payments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProcessedPayment implements Persistable<Long> {

    @Id
    private Long paymentId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime processedAt;

    public ProcessedPayment(Long paymentId) {
        this.paymentId = paymentId;
        this.processedAt = LocalDateTime.now();
    }

    @Override
    public Long getId() {
        return paymentId;
    }

    // The id is assigned by the publisher, so Spring Data would otherwise merge()
    // and silently update an existing row instead of failing on the duplicate key.
    @Override
    public boolean isNew() {
        return true;
    }
}
