package com.paymentengine.fraud_service.service;

import com.paymentengine.fraud_service.dto.FraudEvaluatedEvent;
import com.paymentengine.fraud_service.dto.PaymentEvent;
import com.paymentengine.fraud_service.entity.FraudDecision;
import com.paymentengine.fraud_service.repository.FraudDecisionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class FraudScoringService {
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final FraudDecisionRepository fraudDecisionRepository;

    private static final String FRAUD_TOPIC = "fraud-events";
    private static final long WINDOW_MS = 60_000L;
    private static final int VELOCITY_THRESHOLD = 3;
    private static final long HIGH_AMOUNT_PAISE = 100_000L;

    public void evaluate(PaymentEvent event) {
        if(!"PENDING".equals(event.status()) && !"DECLINED".equals(event.status())) {
            return;
        }
        String dedupKey = "fraud:processed:"+event.authId();
        Boolean isNew = stringRedisTemplate.opsForValue().setIfAbsent(dedupKey,"1",Duration.ofHours(24));
        if(Boolean.FALSE.equals(isNew)) {
            log.info("Skipping duplicate payment event for authId={}", event.authId());
            return;
        }
        String velocityKey = "fraud:velocity:"+event.cardId();
        long nowMs = System.currentTimeMillis();
        ZSetOperations<String,String> zSet = stringRedisTemplate.opsForZSet();
        zSet.add(velocityKey,event.authId().toString(),nowMs);
        zSet.removeRangeByScore(velocityKey,0,nowMs-WINDOW_MS);

        Long swipesInWindow = zSet.zCard(velocityKey);
        stringRedisTemplate.expire(velocityKey,Duration.ofMinutes(2));

        int score = 0;
        List<String> rules = new ArrayList<>();

        if(swipesInWindow!=null && swipesInWindow>VELOCITY_THRESHOLD) {
            score += 40;
            rules.add("HIGH_VELOCIY_60S("+swipesInWindow+"_swipes)");
        }
        if(event.amount()>=HIGH_AMOUNT_PAISE) {
            score += 35;
            rules.add("HIGH_AMOUNT");
        }
        if("DECLINED".equals(event.status())) {
            score += 30;
            rules.add("DECLINED_ATTEMPT");
        }

        score = Math.min(score,100);
        String decision;
        if(score>=70){
            decision="BLOCK";
        }else if(score>=40){
            decision = "REVIEW";
        }
        else{
            decision="ALLOW";
        }

        FraudEvaluatedEvent result = new FraudEvaluatedEvent(
                event.authId(),
                event.accountId(),
                event.merchantId(),
                event.cardId(),
                event.amount(),
                event.currency(),
                score,
                decision,
                rules,
                Instant.now()
        );
        fraudDecisionRepository.save(FraudDecision.builder()
                .authId(result.authId())
                .cardId(result.cardId())
                .accountId(result.accountId())
                .merchantId(result.merchantId())
                .amount(result.amount())
                .currency(result.currency())
                .riskScore(result.riskScore())
                .decision(result.decision())
                .triggeredRules(String.join(",",result.triggeredRules()))
                .evaluatedAt(result.evaluatedAt())
                .build());
        try {
            String payload = objectMapper.writeValueAsString(result);
            kafkaTemplate.send(FRAUD_TOPIC, event.cardId().toString(), payload);

            log.info("Fraud evaluated | authId={} cardId={} swipes60s={} score={} decision={} rules={}",
                    event.authId(), event.cardId(), swipesInWindow, score, decision, rules);
        } catch (Exception e) {
            log.error("Failed to publish FraudEvaluatedEvent for authId={}", event.authId(), e);
        }

    }

}
