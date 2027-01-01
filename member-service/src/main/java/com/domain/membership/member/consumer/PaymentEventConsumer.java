package com.domain.membership.member.consumer;

import com.domain.membership.common.event.PaymentEvent;
import com.domain.membership.common.type.MembershipStatus;
import com.domain.membership.member.entity.Member;
import com.domain.membership.member.entity.ProcessedPayment;
import com.domain.membership.member.entity.ProcessedPayment.Outcome;
import com.domain.membership.member.repository.MemberRepository;
import com.domain.membership.member.repository.ProcessedPaymentRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Renews the membership when payment-service reports a completed payment.
 * This is the only path that extends expiredAt — member-service owns the
 * member state and payment-service never writes to member_db directly.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentEventConsumer {

    private final MemberRepository memberRepository;
    private final ProcessedPaymentRepository processedPaymentRepository;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = "payment-events", groupId = "member-service")
    @Transactional
    public void handlePaymentEvent(String payload) {
        PaymentEvent event;
        try {
            event = objectMapper.readValue(payload, PaymentEvent.class);
        } catch (JsonProcessingException e) {
            log.error("결제 이벤트 파싱 실패: payload={}", payload, e);
            return;
        }

        if (!PaymentEvent.TYPE_COMPLETED.equals(event.type())) {
            return;
        }

        // Kafka redelivers after rebalances, restarts and producer retries.
        if (processedPaymentRepository.existsById(event.paymentId())) {
            log.info("이미 처리한 결제 이벤트, 건너뜀: paymentId={}", event.paymentId());
            return;
        }

        memberRepository.findById(event.memberId()).ifPresentOrElse(
                member -> apply(event, member),
                () -> log.warn("결제 이벤트에 해당하는 회원 없음: memberId={}", event.memberId())
        );
    }

    // The record is saved in the same transaction as the renewal: both commit or
    // neither does. A concurrent duplicate fails on the primary key and rolls back.
    private void apply(PaymentEvent event, Member member) {
        // The charge can arrive after the member cancelled. The money has been
        // taken, so keep a trace for a refund instead of reviving the membership.
        if (member.getStatus() == MembershipStatus.CANCELLED) {
            processedPaymentRepository.save(new ProcessedPayment(event.paymentId(), Outcome.REFUND_REQUIRED));
            log.warn("해지된 멤버십의 결제 완료 이벤트, 환불 필요: paymentId={}, memberId={}",
                    event.paymentId(), event.memberId());
            return;
        }

        processedPaymentRepository.save(new ProcessedPayment(event.paymentId(), Outcome.RENEWED));
        member.renew();
        log.info("결제 완료 이벤트 수신, 멤버십 갱신: memberId={}, userId={}",
                event.memberId(), event.userId());
    }
}
