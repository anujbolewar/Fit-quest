"""
POST /ai/event — receives activity event from Django.
Returns 202 immediately. All processing is async.
"""

import asyncio
import logging
from fastapi import APIRouter, BackgroundTasks
from pydantic import BaseModel
from typing import Optional

from apps.ai_coach.triggers.trigger_engine import evaluate
from apps.ai_coach.cache.redis_client import mark_user_active, get_cached_message, clear_cached_message
from apps.ai_coach.services.websocket_manager import deliver
from apps.ai_coach.database.supabase_client import upsert_daily_steps, log_hex_entry, get_hex_visit_count

logger = logging.getLogger(__name__)
router = APIRouter(prefix="/ai", tags=["ai"])


class ActivityEvent(BaseModel):
    user_id: str
    steps_today: int
    step_goal: int = 8000
    streak: int = 0
    current_hex_id: Optional[str] = None
    hex_changed: bool = False
    hex_name: Optional[str] = None
    session_active: bool = True
    cadence_spm: float = 0.0
    timestamp: Optional[str] = None


@router.post("/event", status_code=202)
async def receive_event(event: ActivityEvent, background_tasks: BackgroundTasks):
    background_tasks.add_task(_process_event, event.model_dump())
    return {"status": "accepted"}


async def _process_event(event: dict):
    user_id = event["user_id"]

    try:
        upsert_daily_steps(user_id, event["steps_today"], event["session_active"])
    except Exception as e:
        logger.error(f"Failed to upsert steps for {user_id}: {e}")

    if event.get("hex_changed") and event.get("current_hex_id"):
        try:
            log_hex_entry(user_id, event["current_hex_id"], event.get("hex_name"))
            event["hex_visit_count"] = get_hex_visit_count(user_id, event["current_hex_id"])
        except Exception as e:
            logger.error(f"Failed to log hex for {user_id}: {e}")

    mark_user_active(user_id, event)

    trigger_name = evaluate(user_id, event)
    if not trigger_name:
        return

    message = get_cached_message(user_id, trigger_name)

    if message:
        clear_cached_message(user_id, trigger_name)
        logger.info(f"Cache hit [{trigger_name}] for {user_id}")
    else:
        logger.warning(f"Cache miss [{trigger_name}] for {user_id} — generating live")
        message = await _generate_live(user_id, trigger_name, event)

    if message:
        await deliver(user_id, trigger_name, message)


async def _generate_live(user_id: str, trigger_name: str, event: dict) -> Optional[str]:
    try:
        import apps.ai_coach.main as main
        from apps.ai_coach.database.supabase_client import get_user, log_message
        from apps.ai_coach.services.rag_pipeline import build_situation_string, retrieve_context
        from apps.ai_coach.services.message_generator import generate_message

        user = get_user(user_id)
        if not user:
            return None

        situation = build_situation_string(trigger_name, user, event)
        rag = await retrieve_context(user_id, situation, main.embedding_model)
        message, source = generate_message(trigger_name, event, user, rag)

        persona = (rag.get("persona") or {})
        styles = rag.get("motivation_styles") or []
        psych = rag.get("psych_guidelines") or []

        log_message(
            user_id=user_id,
            trigger_name=trigger_name,
            message=message,
            persona_used=persona.get("label", "unknown"),
            motivation_style_used=styles[0]["label"] if styles else "unknown",
            psych_principle_used=psych[0]["principle"] if psych else "unknown",
        )

        return message
    except Exception as e:
        logger.error(f"Live generation failed for {user_id}/{trigger_name}: {e}")
        return None
