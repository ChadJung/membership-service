package com.domain.membership.payment.event;

import com.domain.membership.common.event.PaymentEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class KafkaEventPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    // Publish only committed state: member-service renews on COMPLETED, so a
    // rolled-back payment must never reach it. An event published outside a
    // transaction is dropped by these listeners.
    @Async
    @TransactionalEventListener
    public void handlePaymentEvent(PaymentEvent event) {
        send(event);
    }

    // A failed payment throws and rolls its transaction back, so the FAILED
    // notification has to be sent from the rollback phase.
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    public void handleRolledBackPaymentEvent(PaymentEvent event) {
        if (PaymentEvent.TYPE_FAILED.equals(event.type())) {
            send(event);
        }
    }

    private void send(PaymentEvent event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            kafkaTemplate.send("payment-events", payload);
            log.info("이벤트 발행: topic=payment-events, payload={}", payload);
        } catch (JsonProcessingException e) {
            log.error("이벤트 직렬화 실패", e);
        }
    }
}
