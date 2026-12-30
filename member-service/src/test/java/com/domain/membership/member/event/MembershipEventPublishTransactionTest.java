package com.domain.membership.member.event;

import com.domain.membership.common.type.MembershipGrade;
import com.domain.membership.member.dto.MemberSubscribeRequest;
import com.domain.membership.member.service.MemberService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

@SpringBootTest(properties = "spring.kafka.listener.auto-startup=false")
@ActiveProfiles("local")
class MembershipEventPublishTransactionTest {

    private static final String TOPIC = "membership-events";
    // Long enough for the @Async publisher to run.
    private static final long WAIT_MS = 1000;

    @Autowired
    private MemberService memberService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockBean
    private KafkaTemplate<String, String> kafkaTemplate;

    @Test
    @DisplayName("트랜잭션이 롤백되면 가입 이벤트를 발행하지 않는다")
    void rolledBack_notPublished() {
        transactionTemplate.executeWithoutResult(status -> {
            memberService.subscribe(5001L, new MemberSubscribeRequest(MembershipGrade.BASIC));
            status.setRollbackOnly();
        });

        verify(kafkaTemplate, after(WAIT_MS).never()).send(eq(TOPIC), anyString());
    }

    @Test
    @DisplayName("가입 이벤트는 커밋 전에는 발행하지 않고 커밋 후에 발행한다")
    void published_onlyAfterCommit() {
        transactionTemplate.executeWithoutResult(status -> {
            memberService.subscribe(5002L, new MemberSubscribeRequest(MembershipGrade.BASIC));
            verify(kafkaTemplate, after(WAIT_MS).never()).send(eq(TOPIC), anyString());
        });

        verify(kafkaTemplate, timeout(WAIT_MS)).send(eq(TOPIC), anyString());
    }
}
