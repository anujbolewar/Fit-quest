# FitQuest AI Coach

Passive, context-aware voice coaching via RAG + LLM.

This service pre-generates messages before triggers fire so delivery stays near-zero latency.

## Main Responsibilities

- Evaluate event-based triggers.
- Generate contextual coaching messages.
- Store and retrieve user activity state.
- Deliver messages over WebSocket.

## Entry Points

- `main.py`: application startup and router wiring.
- `routers/`: onboarding, events, feedback, and websocket endpoints.
- `services/`: message generation, RAG, and delivery helpers.
- `triggers/`: trigger rules and evaluation engine.
- `database/`: Supabase RPC and schema support.

## Local Run

```bash
pip install -r requirements.txt
python vector_seed.py
uvicorn main:app --reload --port 8001
```

Health check: `GET /ai/health`