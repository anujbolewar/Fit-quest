"""
POST /ai/feedback — app calls this 10min after message delivered.
Writes ML training data to Supabase.
"""

from fastapi import APIRouter
from pydantic import BaseModel
from typing import Optional
from apps.ai_coach.database.supabase_client import log_feedback

router = APIRouter(prefix="/ai", tags=["ai"])


class FeedbackPayload(BaseModel):
    user_id: str
    trigger_name: str
    message: str
    acted: bool
    steps_delta: Optional[int] = None
    response_delay_min: Optional[float] = None


@router.post("/feedback", status_code=200)
async def receive_feedback(payload: FeedbackPayload):
    log_feedback(
        user_id=payload.user_id,
        trigger_name=payload.trigger_name,
        message=payload.message,
        acted=payload.acted,
        steps_delta=payload.steps_delta,
        response_delay_min=payload.response_delay_min,
    )
    return {"status": "logged"}
