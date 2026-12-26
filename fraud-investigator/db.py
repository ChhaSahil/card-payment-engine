import os
import json
import psycopg2
from psycopg2.extras import RealDictCursor
from dotenv import load_dotenv

load_dotenv()

DATABASE_URL = os.getenv("DATABASE_URL","postgresql://admin:password@localhost:5432/fraud_db")

def get_conn():
    return psycopg2.connect(DATABASE_URL)

def init_db():
    sql = """
    CREATE TABLE IF NOT EXISTS fraud_investigations(
        auth_id UUID PRIMARY KEY,
        card_id UUID NOT NULL,
        risk_score INT NOT NULL,
        verdict VARCHAR(32) NOT NULL,
        confidence VARCHAR(16) NOT NULL,
        evidence_summary JSONB NOT NULL,
        recommended_action TEXT NOT NULL,
        investigated_at TIMESTAMPTZ DEFAULT NOW()
    );
    ALTER TABLE fraud_investigations
        ADD COLUMN IF NOT EXISTS review_status TEXT DEFAULT 'PENDING_REVIEW',
        ADD COLUMN IF NOT EXISTS reviewed_by TEXT,
        ADD COLUMN IF NOT EXISTS reviewer_notes TEXT,
        ADD COLUMN IF NOT EXISTS reviewed_at TIMESTAMPTZ;
    """
    with get_conn() as conn:
        with conn.cursor() as curr:
            curr.execute(sql)
        conn.commit()

def save_investigation(auth_id: str, card_id: str, risk_score: int, report: dict):
    sql = """
    INSERT INTO fraud_investigations
    (auth_id,card_id,risk_score,verdict,confidence,evidence_summary,recommended_action)
    VALUES(%s,%s,%s,%s,%s,%s::jsonb,%s)
    ON CONFLICT(auth_id) DO UPDATE SET
    verdict = EXCLUDED.verdict,
    confidence = EXCLUDED.confidence,
    evidence_summary = EXCLUDED.evidence_summary,
    recommended_action = EXCLUDED.recommended_action,
    investigated_at = NOW();
    """
    with get_conn() as conn:
        with conn.cursor() as curr:
            curr.execute(sql,(
                auth_id,
                card_id,
                risk_score,
                report["verdict"],
                report["confidence"],
                json.dumps(report.get("evidence_summary")),
                report.get("recommended_action"),
            ))
        conn.commit()

def get_investigation(auth_id : str):
    sql = "SELECT * from fraud_investigations where auth_id=%s;"
    with get_conn() as conn:
        with conn.cursor(cursor_factory=RealDictCursor) as cur:
            cur.execute(sql,(auth_id,))
            return cur.fetchone()

def get_card_investigations(card_id:str):
    sql = """
    SELECT * FROM fraud_investigations
    where card_id=%s
    ORDER BY investigated_at DESC
    LIMIT 20;
    """
    with get_conn() as conn:
        with conn.cursor(cursor_factory=RealDictCursor) as cur:
            cur.execute(sql,(card_id,))
            return cur.fetchall()
        
def update_case_review(auth_id: str, review_status: str, reviewed_by: str, reviewer_notes: str):
    sql = """
    Update fraud_investigations
    set review_status = %s,
    reviewed_by = %s,
    reviewer_notes = %s,
    reviewed_at = NOW()
    where auth_id=%s
    RETURNING *;
    """
    with get_conn() as conn:
        with conn.cursor(cursor_factory = RealDictCursor) as cur:
            cur.execute(sql,(review_status,reviewed_by,reviewer_notes,auth_id))
            return cur.fetchone()