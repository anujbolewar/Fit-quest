"""
POST /ai/onboarding — called by Django once on user registration.
Derives persona and stores user profile.
"""

from fastapi import APIRouter
from pydantic import BaseModel
from typing import Optional
from apps.ai_coach.database.supabase_client import upsert_user

router = APIRouter(prefix="/ai", tags=["ai"])

PERSONA_MAP = {
    ("beginner", "exploration"): "explorer",
    ("beginner", "weight_loss"): "beginner",
    ("beginner", "fitness"): "beginner",
    ("beginner", "competition"): "beginner",
    ("intermediate", "exploration"): "explorer",
    ("intermediate", "competition"): "competitor",
    ("intermediate", "fitness"): "intermediate",
    ("intermediate", "weight_loss"): "intermediate",
    ("runner", "competition"): "competitor",
    ("runner", "fitness"): "runner",
    ("runner", "exploration"): "runner",
    ("runner", "weight_loss"): "runner",
}


class OnboardingPayload(BaseModel):
    user_id: str
    activity_level: str
    primary_goal: str
    preferred_time: str
    days_per_week: int
    step_goal: Optional[int] = None
    health_connect_30day_avg: Optional[int] = None


@router.post("/onboarding", status_code=201)
async def onboarding(payload: OnboardingPayload):
    persona = PERSONA_MAP.get(
        (payload.activity_level, payload.primary_goal),
        "intermediate"
    )

    habitual_hour = {"morning": 7, "afternoon": 13, "evening": 19}.get(
        payload.preferred_time, 7
    )

    cold_start_avg = payload.health_connect_30day_avg or 4000

    step_goal = payload.step_goal or max(
        cold_start_avg + 1000,
        6000
    )

    upsert_user(payload.user_id, {
        "persona": persona,
        "activity_level": payload.activity_level,
        "primary_goal": payload.primary_goal,
        "habitual_hour": habitual_hour,
        "step_goal": step_goal,
        "cold_start_avg": cold_start_avg,
        "streak": 0,
    })

    return {
        "status": "created",
        "persona": persona,
        "step_goal": step_goal,
        "habitual_hour": habitual_hour,
    }
