package com.domain.membership.payment.service;

import com.domain.membership.common.client.MemberSnapshot;
import com.domain.membership.common.event.PaymentEvent;
import com.domain.membership.common.exception.BusinessException;
import com.domain.membership.common.exception.ErrorCode;
import com.domain.membership.common.type.MembershipStatus;
import com.domain.membership.payment.client.MemberClient;
import com.domain.membership.payment.dto.PaymentRequest;
import com.domain.membership.payment.dto.PaymentResponse;
import com.domain.membership.payment.entity.Payment;
import com.domain.membership.payment.entity.PaymentStatus;
import com.domain.membership.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final MemberClient memberClient;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public PaymentResponse processPayment(Long userId, PaymentRequest request) {
        // Idempotent retry: a replayed request returns the original payment
        // without charging again.
        if (request.idempotencyKey() != null) {
            Optional<Payment> replayed = paymentRepository.findByIdempotencyKey(request.idempotencyKey());
            if (replayed.isPresent()) {
                log.info("멱등성 키 재요청, 기존 결제 반환: idempotencyKey={}", request.idempotencyKey());
                return PaymentResponse.from(replayed.get());
            }
        }

        // Live authorization against member-service; the fee comes from the
        // grade enum, never from the client request. userId comes from the
        // gateway-verified JWT (X-User-Id), not the request body.
        MemberSnapshot member = memberClient.getActiveMember(userId);

        // One charge per billing cycle: reject while a completed payment still
        // covers the current period.
        if (paymentRepository.existsByMemberIdAndStatusAndNextPaymentDateAfter(
                member.memberId(), PaymentStatus.COMPLETED, LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.PAYMENT_ALREADY_PAID);
        }

        Payment payment = Payment.builder()
                .memberId(member.memberId())
                .amount(member.grade().getMonthlyFee())
                .paymentMethod(request.paymentMethod())
                .nextPaymentDate(nextBillingDate(member.expiredAt()))
                .idempotencyKey(request.idempotencyKey())
                .build();

        try {
            String transactionId = UUID.randomUUID().toString();
            payment.complete(transactionId);
            paymentRepository.save(payment);
            deschedulePrevious(member.memberId(), payment.getId());

            // member-service consumes this event and renews the membership.
            eventPublisher.publishEvent(PaymentEvent.completed(
                    payment.getId(), member.memberId(), member.userId(), payment.getAmount()));
            log.info("결제 완료: memberId={}, amount={}", member.memberId(), payment.getAmount());
        } catch (Exception e) {
            payment.fail();
            paymentRepository.save(payment);
            eventPublisher.publishEvent(PaymentEvent.failed(
                    payment.getId(), member.memberId(), member.userId(), payment.getAmount()));
            log.error("결제 실패: memberId={}", member.memberId(), e);
            throw new BusinessException(ErrorCode.PAYMENT_FAILED);
        }

        return PaymentResponse.from(payment);
    }

    public List<PaymentResponse> getPaymentHistory(Long userId) {
        MemberSnapshot member = memberClient.getMember(userId);

        return paymentRepository.findByMemberIdOrderByPaymentDateDesc(member.memberId())
                .stream()
                .map(PaymentResponse::from)
                .toList();
    }

    @Transactional
    public void processScheduledRenewals() {
        List<Payment> duePayments = paymentRepository.findPaymentsDueForRenewal(
                PaymentStatus.COMPLETED, LocalDateTime.now());

        log.info("정기결제 대상: {}건", duePayments.size());

        Set<Long> renewedMemberIds = new HashSet<>();
        for (Payment lastPayment : duePayments) {
            // Legacy rows may leave several due payments per member; bill once
            // and absorb the duplicates so they never re-qualify.
            if (renewedMemberIds.contains(lastPayment.getMemberId())) {
                lastPayment.deschedule();
                continue;
            }
            try {
                MemberSnapshot member = memberClient.getMemberById(lastPayment.getMemberId());
                // Never charge a cancelled membership. It cannot become active
                // again, so take it out of the renewal query for good.
                if (member.status() == MembershipStatus.CANCELLED) {
                    lastPayment.deschedule();
                    log.info("해지 회원 정기결제 제외: memberId={}", member.memberId());
                    continue;
                }

                Payment renewal = Payment.builder()
                        .memberId(member.memberId())
                        .amount(member.grade().getMonthlyFee())
                        .paymentMethod(lastPayment.getPaymentMethod())
                        .nextPaymentDate(nextBillingDate(member.expiredAt()))
                        .build();

                String transactionId = UUID.randomUUID().toString();
                renewal.complete(transactionId);
                paymentRepository.save(renewal);
                deschedulePrevious(member.memberId(), renewal.getId());
                renewedMemberIds.add(member.memberId());

                eventPublisher.publishEvent(PaymentEvent.completed(
                        renewal.getId(), member.memberId(), member.userId(), renewal.getAmount()));
                log.info("정기결제 갱신 완료: memberId={}", member.memberId());
            } catch (Exception e) {
                log.error("정기결제 갱신 실패: memberId={}", lastPayment.getMemberId(), e);
            }
        }
    }

    // Mirrors Member.renew(): the next cycle starts where the current coverage
    // ends, so paying early never shortens the paid period.
    private LocalDateTime nextBillingDate(LocalDateTime expiredAt) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime base = (expiredAt != null && expiredAt.isAfter(now)) ? expiredAt : now;
        return base.plusMonths(1);
    }

    private void deschedulePrevious(Long memberId, Long newPaymentId) {
        paymentRepository.findByMemberIdAndStatusAndNextPaymentDateIsNotNull(memberId, PaymentStatus.COMPLETED)
                .stream()
                .filter(p -> !p.getId().equals(newPaymentId))
                .forEach(Payment::deschedule);
    }
}
