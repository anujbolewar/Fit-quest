"""
Supabase connection + all DB query helpers.
"""

import os
from typing import Optional
from supabase import create_client, Client
from dotenv import load_dotenv

load_dotenv()

SUPABASE_URL = os.environ["SUPABASE_URL"]
SUPABASE_KEY = os.environ["SUPABASE_SERVICE_KEY"]

_client: Optional[Client] = None


def get_client() -> Client:
    global _client
    if _client is None:
        _client = create_client(SUPABASE_URL, SUPABASE_KEY)
    return _client


# ── User ──────────────────────────────────────────────────────────────────

def get_user(user_id: str) -> Optional[dict]:
    res = get_client().table("users").select("*").eq("id", user_id).maybe_single().execute()
    return res.data


def upsert_user(user_id: str, data: dict):
    get_client().table("users").upsert({"id": user_id, **data}).execute()


def update_user(user_id: str, data: dict):
    get_client().table("users").update(data).eq("id", user_id).execute()


# ── Daily Steps ───────────────────────────────────────────────────────────

def upsert_daily_steps(user_id: str, steps: int, session_active: bool):
    from datetime import date
    get_client().table("daily_steps").upsert({
        "user_id": user_id,
        "date": date.today().isoformat(),
        "steps": steps,
        "session_active": session_active,
    }).execute()


# ── Hex History ───────────────────────────────────────────────────────────

def log_hex_entry(user_id: str, hex_id: str, hex_name: Optional[str]):
    get_client().table("hex_history").insert({
        "user_id": user_id,
        "hex_id": hex_id,
        "hex_name": hex_name,
    }).execute()


def get_hex_visit_count(user_id: str, hex_id: str) -> int:
    res = (
        get_client()
        .table("hex_history")
        .select("id", count="exact")
        .eq("user_id", user_id)
        .eq("hex_id", hex_id)
        .execute()
    )
    return res.count or 0


# ── Trigger Log ───────────────────────────────────────────────────────────

def log_trigger(user_id: str, trigger_name: str):
    get_client().table("trigger_log").insert({
        "user_id": user_id,
        "trigger_name": trigger_name,
    }).execute()


# ── Coach Message Log ─────────────────────────────────────────────────────

def log_message(
    user_id: str,
    trigger_name: str,
    message: str,
    persona_used: str,
    motivation_style_used: str,
    psych_principle_used: str,
):
    get_client().table("coach_message_log").insert({
        "user_id": user_id,
        "trigger_name": trigger_name,
        "message": message,
        "persona_used": persona_used,
        "motivation_style_used": motivation_style_used,
        "psych_principle_used": psych_principle_used,
        "delivered": False,
    }).execute()


def mark_message_delivered(user_id: str, trigger_name: str):
    get_client().table("coach_message_log").update({"delivered": True}).eq(
        "user_id", user_id
    ).eq("trigger_name", trigger_name).eq("delivered", False).execute()


# ── Feedback Log ──────────────────────────────────────────────────────────

def log_feedback(
    user_id: str,
    trigger_name: str,
    message: str,
    acted: bool,
    steps_delta: Optional[int],
    response_delay_min: Optional[float],
):
    get_client().table("coach_feedback_log").insert({
        "user_id": user_id,
        "trigger_name": trigger_name,
        "message": message,
        "acted": acted,
        "steps_delta": steps_delta,
        "response_delay_min": response_delay_min,
    }).execute()

    _log_response_history(user_id, trigger_name, message, acted)


def _log_response_history(user_id: str, trigger_name: str, message: str, worked: bool):
    import apps.ai_coach.main as main
    user = get_user(user_id)
    if not user or main.embedding_model is None:
        return

    situation = (
        f"{user.get('persona', 'intermediate')} persona. "
        f"Trigger: {trigger_name}. "
        f"Streak: {user.get('streak', 0)} days."
    )

    embedding = main.embedding_model.encode(situation, normalize_embeddings=True).tolist()

    get_client().table("user_response_history").insert({
        "user_id": user_id,
        "situation": situation,
        "message": message,
        "trigger_name": trigger_name,
        "worked": worked,
        "embedding": embedding,
    }).execute()


# ── Vector Similarity Search ──────────────────────────────────────────────

def search_personas(embedding: list, limit: int = 1) -> list:
    res = get_client().rpc("match_personas", {
        "query_embedding": embedding,
        "match_count": limit,
    }).execute()
    return res.data or []


def search_motivation_styles(embedding: list, limit: int = 2) -> list:
    res = get_client().rpc("match_motivation_styles", {
        "query_embedding": embedding,
        "match_count": limit,
    }).execute()
    return res.data or []


def search_psych_guidelines(embedding: list, limit: int = 2) -> list:
    res = get_client().rpc("match_psych_guidelines", {
        "query_embedding": embedding,
        "match_count": limit,
    }).execute()
    return res.data or []


def search_situation_examples(embedding: list, limit: int = 2) -> list:
    res = get_client().rpc("match_situation_examples", {
        "query_embedding": embedding,
        "match_count": limit,
    }).execute()
    return res.data or []


def search_user_history(user_id: str, embedding: list, limit: int = 2) -> list:
    res = get_client().rpc("match_user_history", {
        "query_embedding": embedding,
        "target_user_id": user_id,
        "match_count": limit,
    }).execute()
    return res.data or []
