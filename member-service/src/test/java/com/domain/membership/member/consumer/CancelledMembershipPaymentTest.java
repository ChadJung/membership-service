package com.domain.membership.member.consumer;

import com.domain.membership.common.event.PaymentEvent;
import com.domain.membership.common.type.MembershipGrade;
import com.domain.membership.common.type.MembershipStatus;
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
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "spring.kafka.listener.auto-startup=false")
@ActiveProfiles("local")
class CancelledMembershipPaymentTest {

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

    @MockBean
    private KafkaTemplate<String, String> kafkaTemplate;

    @Test
    @DisplayName("해지 후 늦게 도착한 결제 완료 이벤트는 멤버십을 되살리지 않는다")
    void lateEvent_keepsCancelled() throws Exception {
        Member member = subscribe(7001L);
        memberService.cancel(7001L);
        Member cancelled = reload(member);

        consumer.handlePaymentEvent(completed(91001L, member));

        Member after = reload(member);
        assertThat(after.getStatus()).isEqualTo(MembershipStatus.CANCELLED);
        assertThat(after.getExpiredAt()).isEqualTo(cancelled.getExpiredAt());
        assertThat(after.getCancelledAt()).isEqualTo(cancelled.getCancelledAt());
    }

    @Test
    @DisplayName("재가입한 뒤 이전 멤버십의 결제 이벤트가 와도 활성 멤버십은 하나다")
    void lateEventAfterResubscribe_keepsSingleActiveMembership() throws Exception {
        Member previous = subscribe(7002L);
        memberService.cancel(7002L);
        memberService.subscribe(7002L, new MemberSubscribeRequest(MembershipGrade.PREMIUM));

        consumer.handlePaymentEvent(completed(91002L, previous));

        assertThat(memberRepository.findAll())
                .filteredOn(m -> m.getUserId().equals(7002L) && m.getStatus() == MembershipStatus.ACTIVE)
                .hasSize(1);
    }

    @Test
    @DisplayName("갱신하지 않은 결제는 환불 필요로 기록하고 재전달에도 한 건만 남는다")
    void lateEvent_recordedForRefund() throws Exception {
        Member member = subscribe(7003L);
        memberService.cancel(7003L);
        String payload = completed(91003L, member);

        consumer.handlePaymentEvent(payload);
        consumer.handlePaymentEvent(payload);

        assertThat(processedPaymentRepository.findById(91003L))
                .get()
                .extracting(ProcessedPayment::getOutcome)
                .isEqualTo(ProcessedPayment.Outcome.REFUND_REQUIRED);
    }

    private Member subscribe(Long userId) {
        memberService.subscribe(userId, new MemberSubscribeRequest(MembershipGrade.BASIC));
        return memberRepository.findByUserIdAndStatus(userId, MembershipStatus.ACTIVE).orElseThrow();
    }

    private Member reload(Member member) {
        return memberRepository.findById(member.getId()).orElseThrow();
    }

    private String completed(Long paymentId, Member member) throws JsonProcessingException {
        return objectMapper.writeValueAsString(
                PaymentEvent.completed(paymentId, member.getId(), member.getUserId(), 2990));
    }
}
