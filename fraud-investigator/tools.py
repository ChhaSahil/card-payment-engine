import os
import redis
import requests
from langchain_core.tools import tool

FRAUD_SERVICE_URL = "http://localhost:8081/api/v1/fraud"
redis_client = redis.Redis(host="localhost",port=6379,decode_responses=True)

AUTH_LEDGER_URL = os.getenv("AUTH_LEDGER_URL","http://localhost:8080")
REDIS_HOST = os.getenv("REDIS_HOST","localhost")
REDIS_PORT = int(os.getenv("REDIS_PORT","6379"))

@tool
def get_card_fraud_history(card_id: str)->str:
    """Fetch the last 20 persisted fraud decisions for a cardId from fraud-service (PostgreSQL)."""
    try:
        resp = requests.get(f"{FRAUD_SERVICE_URL}/cards/{card_id}",timeout=5)
        resp.raise_for_status()
        history = resp.json()
        if not history:
            return f"No prior fraud decisions found in fraud_db for card id {card_id}"
        return str(history)
    except Exception as e:
        return f"Error querying fraud-service: {e}"

@tool
def get_live_redis_velocity(card_id:str)->str:
    """Fetch the live 60-second sliding-window swipe timestamps for a cardId directly from Redis."""
    try:
        key = f"fraud:velocity:{card_id}"
        entries = redis_client.zrange(key, 0,-1,withscores=True)
        if not entries:
            return f"No active swipes in Redis 60s window for card {card_id} (key expired or empty)."
        return f"Active swipes in Redis ({len(entries)} total):{entries}"
    except Exception as e:
        return f"Error querying Redis: {e}"

@tool
def freeze_card(card_id: str, reason: str)->str:
    """Freeze a payment card in auth-ledger-service to block all future transactions.
    ONLY call this tool when you have HIGH confidence that the card is experiencing confirmed fraud.
    """
    try:
        resp = requests.post(
            f"{AUTH_LEDGER_URL}/api/v1/cards/{card_id}/freeze",
            json = {"reason": reason},
            timeout=5,
        )
        resp.raise_for_status()
        return f"Card {card_id} is successfully frozen: {resp.json()}"
    except Exception as e:
        return f"Failed to freeze card {card_id}: {str(e)}"

