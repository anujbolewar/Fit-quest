"""
Evaluates activity events against trigger conditions.
Uses Redis for sub-millisecond cooldown checks.
Returns winning trigger name or None.
"""

from datetime import datetime
from typing import Optional

from apps.ai_coach.triggers.trigger_config import TRIGGERS, GLOBAL_COOLDOWN_MINUTES
from apps.ai_coach.cache.redis_client import (
    check_global_cooldown,
    check_trigger_cooldown,
    set_global_cooldown,
    set_trigger_cooldown,
    get_session_avg_cadence,
    update_cadence,
)
from apps.ai_coach.database.supabase_client import log_trigger


def evaluate(user_id: str, event: dict) -> Optional[str]:
    fired = _evaluate_conditions(user_id, event)
    if not fired:
        return None

    fired.sort(key=lambda t: TRIGGERS[t]["priority"])

    for trigger_name in fired:
        if _passes_cooldown(user_id, trigger_name):
            _record_fire(user_id, trigger_name)
            return trigger_name

    return None


def _evaluate_conditions(user_id: str, event: dict) -> list[str]:
    fired = []

    steps_today = event.get("steps_today", 0)
    step_goal = event.get("step_goal", 8000)
    steps_remaining = step_goal - steps_today
    streak = event.get("streak", 0)
    hex_changed = event.get("hex_changed", False)
    cadence_spm = event.get("cadence_spm", 0)
    session_active = event.get("session_active", False)
    hour = datetime.now().hour

    if steps_today >= step_goal:
        fired.append("GOAL_ACHIEVED")
    elif 0 < steps_remaining <= 150:
        fired.append("NEAR_GOAL")

    if steps_today in [5000, 10000, 15000, 20000] and steps_today > 0:
        fired.append("MILESTONE")

    if hex_changed:
        fired.append("HEX_ENTRY")

    if cadence_spm > 0 and session_active:
        update_cadence(user_id, cadence_spm)
        baseline = get_session_avg_cadence(user_id)
        if baseline and cadence_spm < baseline * 0.60:
            fired.append("CADENCE_DROP")

    if streak > 0 and steps_today == 0 and hour >= 20:
        fired.append("STREAK_RISK")

    return fired


def _passes_cooldown(user_id: str, trigger_name: str) -> bool:
    if check_global_cooldown(user_id):
        return False
    if check_trigger_cooldown(user_id, trigger_name):
        return False
    return True


def _record_fire(user_id: str, trigger_name: str):
    config = TRIGGERS[trigger_name]
    set_global_cooldown(user_id, ttl_seconds=GLOBAL_COOLDOWN_MINUTES * 60)
    set_trigger_cooldown(user_id, trigger_name, ttl_seconds=config["cooldown_minutes"] * 60)
    try:
        log_trigger(user_id, trigger_name)
    except Exception:
        pass
