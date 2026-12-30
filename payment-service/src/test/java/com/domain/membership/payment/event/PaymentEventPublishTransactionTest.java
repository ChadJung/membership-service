package com.domain.membership.payment.event;

import com.domain.membership.common.client.MemberSnapshot;
import com.domain.membership.common.event.PaymentEvent;
import com.domain.membership.common.type.MembershipGrade;
import com.domain.membership.common.type.MembershipStatus;
import com.domain.membership.payment.client.MemberClient;
import com.domain.membership.payment.dto.PaymentRequest;
import com.domain.membership.payment.service.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

@SpringBootTest
@ActiveProfiles("local")
class PaymentEventPublishTransactionTest {

    private static final String TOPIC = "payment-events";
    // Long enough for the @Async publisher to run.
    private static final long WAIT_MS = 1000;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @MockBean
    private KafkaTemplate<String, String> kafkaTemplate;

    @MockBean
    private MemberClient memberClient;

    @BeforeEach
    void setUp() {
        // Ids outside the seed range so no seeded payment covers the current cycle.
        given(memberClient.getActiveMember(9001L)).willReturn(snapshot(9001L));
        given(memberClient.getActiveMember(9002L)).willReturn(snapshot(9002L));
    }

    @Test
    @DisplayName("트랜잭션이 롤백되면 결제 완료 이벤트를 발행하지 않는다")
    void rolledBack_notPublished() {
        transactionTemplate.executeWithoutResult(status -> {
            paymentService.processPayment(9001L, new PaymentRequest("CARD", null));
            status.setRollbackOnly();
        });

        verify(kafkaTemplate, after(WAIT_MS).never()).send(eq(TOPIC), anyString());
    }

    @Test
    @DisplayName("결제 완료 이벤트는 커밋 전에는 발행하지 않고 커밋 후에 발행한다")
    void published_onlyAfterCommit() {
        transactionTemplate.executeWithoutResult(status -> {
            paymentService.processPayment(9002L, new PaymentRequest("CARD", null));
            verify(kafkaTemplate, after(WAIT_MS).never()).send(eq(TOPIC), anyString());
        });

        verify(kafkaTemplate, timeout(WAIT_MS)).send(eq(TOPIC), anyString());
    }

    @Test
    @DisplayName("결제 실패 이벤트는 트랜잭션이 롤백되어도 발행한다")
    void failedEvent_publishedOnRollback() {
        transactionTemplate.executeWithoutResult(status -> {
            eventPublisher.publishEvent(PaymentEvent.failed(1L, 9003L, 9003L, 2990));
            status.setRollbackOnly();
        });

        verify(kafkaTemplate, timeout(WAIT_MS)).send(eq(TOPIC), contains("FAILED"));
    }

    private MemberSnapshot snapshot(Long id) {
        return new MemberSnapshot(id, id, MembershipGrade.BASIC, MembershipStatus.ACTIVE,
                LocalDateTime.now().plusDays(10));
    }
}
