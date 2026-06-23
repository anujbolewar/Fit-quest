"""
WS /ws/{user_id} — app connects here on session start.
"""

from fastapi import APIRouter, WebSocket, WebSocketDisconnect
from apps.ai_coach.services.websocket_manager import connect, disconnect

router = APIRouter(tags=["websocket"])


@router.websocket("/ws/{user_id}")
async def websocket_endpoint(websocket: WebSocket, user_id: str):
    await connect(user_id, websocket)
    try:
        while True:
            await websocket.receive_text()
    except WebSocketDisconnect:
        disconnect(user_id)
