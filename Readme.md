# Card Payment Engine — Event-Driven Ledger & Autonomous AI Fraud Detection

A microservices-based card payment authorization engine built with **Java (Spring Boot)**, **Python (FastAPI + LangGraph + Gemini)**, **Apache Kafka**, **Redis**, and **PostgreSQL**.

It combines a double-entry/transactional-outbox payment ledger, sub-second Redis velocity fraud scoring, an autonomous AI fraud investigator that can freeze compromised cards, and a **Human-in-the-Loop (HITL)** analyst workflow for false-positive overrides and automated card unfreezing.

---

## Architecture

```mermaid
flowchart LR
    Client([Card Swipe / Client]) -->|POST /api/v1/authorizations| Auth[auth-ledger-service :8080]
    Auth -->|Ledger + Outbox TX| PG1[(PostgreSQL: card_engine)]
    Auth -->|Outbox Relay Worker| Kafka{{Apache Kafka}}

    Kafka -->|auth-events| Fraud[fraud-service :8081]
    Fraud -->|60s Sliding Window| Redis[(Redis 7)]
    Fraud -->|Risk Score & Rules| PG2[(PostgreSQL: fraud_db)]
    Fraud -->|fraud-events: REVIEW / BLOCK| Kafka

    Kafka -->|fraud-events| Consumer[fraud-investigator-consumer]
    Consumer <-->|Tool Calling| Gemini[LangGraph + Gemini AI]
    Consumer -->|Save Evidence| PG2
    Consumer -->|POST /cards/:id/freeze| Auth

    Analyst([Fraud Analyst]) -->|GET / PATCH /review| API[fraud-investigator-api :8082]
    API -->|Audit Trail| PG2
    API -->|DELETE /cards/:id/freeze on Override| Auth
