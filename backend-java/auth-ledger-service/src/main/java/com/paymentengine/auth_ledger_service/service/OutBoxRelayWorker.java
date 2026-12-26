package com.paymentengine.auth_ledger_service.service;

import com.paymentengine.auth_ledger_service.entity.OutboxEvent;
import com.paymentengine.auth_ledger_service.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutBoxRelayWorker {
    private static final String TOPIC = "payment-events";

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Scheduled(fixedDelay = 2000)
    public void relayUnpublishedEvent(){
        List<OutboxEvent> events = outboxEventRepository.findTop50ByPublishedFalseOrderByCreatedAtAsc();
        if(events.isEmpty()){
            return;
        }
        for(OutboxEvent event : events){
            try{
                String partitionKey = event.getAggregateId().toString();
                kafkaTemplate.send(TOPIC, partitionKey, event.getPayload()).get(5,TimeUnit.SECONDS);

                event.setPublished(true);
                outboxEventRepository.save(event);

                log.info("Published outbox event {} ({}) for card {}",
                        event.getEventId(), event.getEventType(), partitionKey);

            }catch(Exception e){
                log.error("Failed to publish outbox event {}. Will retry on next poll.",
                        event.getEventId(), e);

                break;
            }
        }
    }
}
