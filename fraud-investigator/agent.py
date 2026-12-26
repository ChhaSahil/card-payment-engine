import json
from typing import Literal
from pydantic import BaseModel, Field
from dotenv import load_dotenv
from langchain_google_genai import ChatGoogleGenerativeAI
from langgraph.prebuilt import create_react_agent
from tools import get_card_fraud_history,get_live_redis_velocity,freeze_card

load_dotenv()

class InvestigationReport(BaseModel):
    verdict: Literal["CONFIRM_FRAUD", "FALSE_POSITIVE", "ESCALATE_TO_HUMAN"]=Field(
        description="Final fraud investigation verdict."
    )
    confidence: Literal["HIGH","MEDIUM","LOW"] = Field(
        description="Confidence level in the verdict."
    )
    evidence_summary: list[str]=Field(
         description="2-3 concise bullet points citing exact amounts in INR (paise / 100), swipe counts, and triggered rules."
    )
    recommended_action: str=Field(
        description = "Concrete next step, e.g., Freeze card, send OTP challenge, or allow."
    )

llm = ChatGoogleGenerativeAI(
    model = "gemini-3.5-flash-lite",
)
structured_llm = llm.with_structured_output(InvestigationReport)

SYSTEM_PROMPT = """You are a senior Payment Fraud Investigator at a card network.
When given a flagged card authorization event (REVIEW or BLOCK), you MUST:
1. Call `get_card_fraud_history` for the cardId to inspect past scores, amounts, and rules.
2. Call `get_live_redis_velocity` for the cardId to check rapid-fire swipe bursts.
3. If the evidence confirms fraud with HIGH confidence (e.g., rapid-fire velocity bursts or carding escalation), you MUST call `freeze_card` for that cardId with a concise reason.
4. Summarize your findings clearly, converting amounts from paise to INR (paise / 100), and note whether the card was frozen.
"""

fraud_agent = create_react_agent(
    model=llm,
    tools = [get_card_fraud_history,get_live_redis_velocity,freeze_card],
    prompt = SYSTEM_PROMPT,
)

def _extract_text(content)->str:
    if isinstance(content,list):
        return "\n".join(
            block["text"] for block in content if isinstance(block,dict) and "text" in block
        )
    return str(content)

def investigate_alert(event: dict)->str:
    user_message = (
        "Investigate this flagged payment alert:\n"
        f"{json.dumps(event,indent=2)}"
    )
    result = fraud_agent.invoke({"messages":[("user",user_message)]})
    raw_findings = _extract_text(result["messages"][-1].content)
    report: InvestigationReport = structured_llm.invoke(
        [("user",f"Convert these fraud investigation findings into the structured report:\n\n{raw_findings}")]
    )
    return report.model_dump()