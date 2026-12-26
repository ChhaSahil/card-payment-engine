package com.paymentengine.fraud_service.consumer;

import com.paymentengine.fraud_service.dto.PaymentEvent;
import com.paymentengine.fraud_service.service.FraudScoringService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentEventConsumer {
    private final ObjectMapper objectMapper;
    private final FraudScoringService fraudScoringService;

    @KafkaListener(topics = "payment-events", groupId = "fraud-service-group")
    public void onPaymentEvent(ConsumerRecord<String, String> record) {
        try{
            PaymentEvent event = objectMapper.readValue(record.value(), PaymentEvent.class);

            fraudScoringService.evaluate(event);
        }catch (Exception e) {
            log.error("Failed to deserialize payment event at offset={}: {}",
                    record.offset(), record.value(), e);
            throw new RuntimeException("Failed to process payment event", e);
        }
    }
}
