"""
Runs every 60s as a background task.
For each active user, predicts the most likely next trigger
and pre-generates the coaching message into Redis cache.
"""

import asyncio
import logging
from datetime import datetime

from apps.ai_coach.cache.redis_client import get_active_users, get_cached_message, cache_message
from apps.ai_coach.database.supabase_client import get_user, log_message
from apps.ai_coach.services.rag_pipeline import build_situation_string, retrieve_context
from apps.ai_coach.services.message_generator import generate_message

logger = logging.getLogger(__name__)

NEAR_GOAL_THRESHOLD = 300
STREAK_RISK_HOUR = 19
MILESTONE_PROXIMITY = 200


def predict_next_trigger(event: dict) -> list[str]:
    predicted = []

    steps_today = event.get("steps_today", 0)
    step_goal = event.get("step_goal", 8000)
    steps_remaining = step_goal - steps_today
    streak = event.get("streak", 0)
    hex_changed = event.get("hex_changed", False)
    hour = datetime.now().hour

    if 0 < steps_remaining <= NEAR_GOAL_THRESHOLD:
        predicted.append("NEAR_GOAL")

    milestones = [5000, 10000, 15000, 20000]
    for m in milestones:
        if 0 < (m - steps_today) <= MILESTONE_PROXIMITY:
            predicted.append("MILESTONE")
            break

    if hex_changed:
        predicted.append("HEX_ENTRY")

    if streak > 0 and steps_today == 0 and hour >= STREAK_RISK_HOUR:
        predicted.append("STREAK_RISK")

    return predicted


async def pre_generate_for_user(user_id: str, event: dict, embedding_model):
    predicted = predict_next_trigger(event)
    if not predicted:
        return

    user = get_user(user_id)
    if not user:
        return

    for trigger_name in predicted:
        if get_cached_message(user_id, trigger_name):
            continue

        try:
            situation = build_situation_string(trigger_name, user, event)
            rag = await retrieve_context(user_id, situation, embedding_model)
            message, source = generate_message(trigger_name, event, user, rag)

            cache_message(user_id, trigger_name, message, ttl_seconds=600)

            persona = rag.get("persona") or {}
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

            logger.info(f"Pre-generated [{trigger_name}] for {user_id} via {source}")

        except Exception as e:
            logger.error(f"Pre-gen failed for {user_id}/{trigger_name}: {e}")


async def run_pre_generation_loop(embedding_model):
    logger.info("Pre-generation engine started.")
    while True:
        try:
            active_users = get_active_users()
            if active_users:
                await asyncio.gather(*[
                    pre_generate_for_user(u["user_id"], u["event"], embedding_model)
                    for u in active_users
                ], return_exceptions=True)
        except Exception as e:
            logger.error(f"Pre-generation loop error: {e}")
        await asyncio.sleep(60)
