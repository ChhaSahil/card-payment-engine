import os
import json
import logging
from confluent_kafka import Consumer
from agent import investigate_alert
from db import init_db, save_investigation

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s[%(levelname)s] %(message)s]"
)

logger = logging.getLogger("fraud-investigator")

KAFKA_BOOTSTRAP_SERVERS = os.getenv("KAFKA_BOOTSTRAP_SERVERS", "127.0.0.1:9092")
FRAUD_TOPIC = "fraud-events"
GROUP_ID = "fraud-investigator-group"


def run_consumer():
    init_db()
    consumer = Consumer({
        "bootstrap.servers": KAFKA_BOOTSTRAP_SERVERS,
        "group.id": GROUP_ID,
        "auto.offset.reset":"earliest",
        "enable.auto.commit": True,
    }
    )
    consumer.subscribe([FRAUD_TOPIC])
    logger.info("Listening on topic '%s' (group=%s)...",FRAUD_TOPIC, GROUP_ID)

    try:
        while True:
            msg = consumer.poll(1.0)
            if msg is None:
                continue
            if msg.error():
                logger.error("Kafka error: %s", msg.error())
                continue
            event = json.loads(msg.value().decode("utf-8"))
            decision = event.get("decision")
            auth_id = event.get("authId")
            card_id = event.get("cardId")
            score = event.get("riskScore")

            if decision not in ("REVIEW", "BLOCK"):
                logger.info("Skipping %s event | authId=%s score=%s", decision, auth_id, score)
                continue
            logger.warning(
                "ALERT TRIGGERED | decision=%s score=%s authId=%s cardId=%s rules=%s",
                decision,score,auth_id,card_id,event.get("triggeredRules")
            )
            report = investigate_alert(event)
            save_investigation(auth_id,card_id,score,report)
        
            print("\n"+"="*70)
            print(f"AI FRAUD INVESTIGATION REPORT | authId = {auth_id}")
            print("\n"+"="*70)
            print(json.dumps(report, indent=2))
            print("="*70+"\n")
    except KeyboardInterrupt:
        logger.info("Shutting down consumer....")
    finally:
        consumer.close()

if __name__ == "__main__":
    run_consumer()