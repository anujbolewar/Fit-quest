"""
Embeds current situation string and retrieves coaching context via vector search.
All 5 queries run in parallel.
"""

import asyncio
from concurrent.futures import ThreadPoolExecutor

from apps.ai_coach.database.supabase_client import (
    search_personas,
    search_motivation_styles,
    search_psych_guidelines,
    search_situation_examples,
    search_user_history,
)

_executor = ThreadPoolExecutor(max_workers=5)


def build_situation_string(trigger_name: str, user: dict, event: dict) -> str:
    persona = user.get("persona", "intermediate")
    streak = user.get("streak", 0)
    steps_today = event.get("steps_today", 0)
    step_goal = event.get("step_goal", 8000)
    steps_remaining = step_goal - steps_today
    hex_name = event.get("hex_name", "unknown area")
    session_active = event.get("session_active", False)

    from datetime import datetime
    hour = datetime.now().hour
    time_of_day = (
        "morning" if hour < 12
        else "afternoon" if hour < 18
        else "evening"
    )

    parts = [
        f"{persona} persona.",
        f"Trigger: {trigger_name}.",
        f"Streak: {streak} days.",
        f"Steps today: {steps_today} of {step_goal} goal.",
    ]

    if steps_remaining > 0:
        parts.append(f"Steps remaining: {steps_remaining}.")
    if trigger_name == "HEX_ENTRY":
        parts.append(f"Entered hex: {hex_name}.")
    if session_active:
        parts.append("Active session in progress.")
    parts.append(f"Time of day: {time_of_day}.")

    return " ".join(parts)


async def retrieve_context(user_id: str, situation_string: str, embedding_model) -> dict:
    loop = asyncio.get_event_loop()

    embedding = await loop.run_in_executor(
        _executor,
        lambda: embedding_model.encode(situation_string, normalize_embeddings=True).tolist()
    )

    (
        personas,
        motivation_styles,
        psych_guidelines,
        examples,
        user_history,
    ) = await asyncio.gather(
        loop.run_in_executor(_executor, lambda: search_personas(embedding, limit=1)),
        loop.run_in_executor(_executor, lambda: search_motivation_styles(embedding, limit=2)),
        loop.run_in_executor(_executor, lambda: search_psych_guidelines(embedding, limit=2)),
        loop.run_in_executor(_executor, lambda: search_situation_examples(embedding, limit=2)),
        loop.run_in_executor(_executor, lambda: search_user_history(user_id, embedding, limit=2)),
    )

    return {
        "persona": personas[0] if personas else None,
        "motivation_styles": motivation_styles,
        "psych_guidelines": psych_guidelines,
        "situation_examples": examples,
        "user_history": user_history,
        "situation_string": situation_string,
        "embedding": embedding,
    }
