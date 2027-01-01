package com.domain.membership.member.consumer;

import com.domain.membership.common.event.PaymentEvent;
import com.domain.membership.common.type.MembershipGrade;
import com.domain.membership.member.dto.MemberSubscribeRequest;
import com.domain.membership.member.entity.Member;
import com.domain.membership.member.entity.ProcessedPayment;
import com.domain.membership.member.repository.MemberRepository;
import com.domain.membership.member.repository.ProcessedPaymentRepository;
import com.domain.membership.member.service.MemberService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "spring.kafka.listener.auto-startup=false")
@ActiveProfiles("local")
class PaymentEventIdempotencyTest {

    @Autowired
    private PaymentEventConsumer consumer;

    @Autowired
    private MemberService memberService;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProcessedPaymentRepository processedPaymentRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockBean
    private KafkaTemplate<String, String> kafkaTemplate;

    @Test
    @DisplayName("같은 결제 완료 이벤트를 두 번 받아도 만료일은 한 번만 연장된다")
    void duplicateEvent_renewsOnce() throws Exception {
        Member member = subscribe(6001L);
        String payload = completed(90001L, member);

        consumer.handlePaymentEvent(payload);
        LocalDateTime afterFirst = expiredAt(member);
        consumer.handlePaymentEvent(payload);

        assertThat(afterFirst).isEqualTo(member.getExpiredAt().plusMonths(1));
        assertThat(expiredAt(member)).isEqualTo(afterFirst);
    }

    @Test
    @DisplayName("서로 다른 결제의 완료 이벤트는 각각 연장한다")
    void differentPayments_renewEach() throws Exception {
        Member member = subscribe(6002L);

        consumer.handlePaymentEvent(completed(90002L, member));
        consumer.handlePaymentEvent(completed(90003L, member));

        assertThat(expiredAt(member))
                .isEqualTo(member.getExpiredAt().plusMonths(1).plusMonths(1));
    }

    @Test
    @DisplayName("처리 트랜잭션이 롤백되면 재전달된 이벤트를 다시 처리한다")
    void rolledBack_redeliveryIsProcessed() throws Exception {
        Member member = subscribe(6003L);
        String payload = completed(90004L, member);

        transactionTemplate.executeWithoutResult(status -> {
            consumer.handlePaymentEvent(payload);
            status.setRollbackOnly();
        });
        assertThat(expiredAt(member)).isEqualTo(member.getExpiredAt());

        consumer.handlePaymentEvent(payload);

        assertThat(expiredAt(member)).isAfter(member.getExpiredAt());
    }

    @Test
    @DisplayName("같은 paymentId의 처리 기록은 두 번 저장할 수 없다")
    void processedPayment_duplicateKeyRejected() {
        processedPaymentRepository.saveAndFlush(new ProcessedPayment(90005L, ProcessedPayment.Outcome.RENEWED));

        assertThatThrownBy(() -> processedPaymentRepository.saveAndFlush(
                new ProcessedPayment(90005L, ProcessedPayment.Outcome.RENEWED)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // Returns the persisted state so expiry comparisons use the DB's timestamp precision.
    private Member subscribe(Long userId) {
        memberService.subscribe(userId, new MemberSubscribeRequest(MembershipGrade.BASIC));
        return memberRepository.findAll().stream()
                .filter(m -> m.getUserId().equals(userId))
                .findFirst()
                .orElseThrow();
    }

    private LocalDateTime expiredAt(Member member) {
        return memberRepository.findById(member.getId()).orElseThrow().getExpiredAt();
    }

    private String completed(Long paymentId, Member member) throws JsonProcessingException {
        return objectMapper.writeValueAsString(
                PaymentEvent.completed(paymentId, member.getId(), member.getUserId(), 2990));
    }
}
