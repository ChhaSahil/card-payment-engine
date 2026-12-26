from typing import Literal
import os
import requests
from pydantic import BaseModel
from fastapi import FastAPI, HTTPException
from db import init_db, get_investigation, get_card_investigations, update_case_review

app = FastAPI(title = "Fraud Investigator Case API", version="1.0.0")
AUTH_LEDGER_URL = os.getenv("AUTH_LEDGER_URL", "http://localhost:8080")

class CaseReviewRequest(BaseModel):
    review_status: Literal["CONFIRMED FRAUD","FALSE_POSITIVE_OVERRIDDEN"]
    reviewed_by: str
    reviewer_notes: str=""
    unfreeze_card: bool=False

@app.patch("/api/v1/cases/{auth_id}/review")
def review_case(auth_id: str, req: CaseReviewRequest):
    updated = update_case_review(
        auth_id=auth_id,
        review_status=req.review_status,
        reviewed_by=req.reviewed_by,
        reviewer_notes=req.reviewer_notes,
    )
    if not updated:
        raise HTTPException(status_code=404, detail="Investigation case not found")
    card_unfrozen = False
    should_unfreeze = req.unfreeze_card or req.review_status=="FALSE_POSITIVE_OVERRIDDEN"

    if should_unfreeze:
        card_id=str(updated["card_id"])
        resp = requests.delete(
            f"{AUTH_LEDGER_URL}/api/v1/cards/{card_id}/freeze",
            timeout=5,
        )
        resp.raise_for_status()
        card_unfrozen=True
    return {
        "case":updated,
        "card_unfrozen": card_unfrozen,
    }

@app.on_event("startup")
def startup():
    init_db()

@app.get("/api/v1/cases/{auth_id}")
def fetch_case(auth_id:str):
    case = get_investigation(auth_id)
    if not case:
        raise HTTPException(status_code = 404, detail=f"No investigation found for authId: {auth_id}")
    return case

@app.get("/api/v1/cases/cards/{card_id}")
def fetch_card_cases(card_id:str):
    return get_card_investigations(card_id)

