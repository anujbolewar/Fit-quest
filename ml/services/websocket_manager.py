"""
Manages all active WebSocket connections.
Delivers messages instantly when trigger fires.
Queues messages in Redis if user is disconnected.
"""

import json
import logging
from typing import Optional
from fastapi import WebSocket

from apps.ai_coach.cache.redis_client import queue_message, pop_queued_message
from apps.ai_coach.database.supabase_client import mark_message_delivered

logger = logging.getLogger(__name__)

_connections: dict[str, WebSocket] = {}


async def connect(user_id: str, websocket: WebSocket):
    await websocket.accept()
    _connections[user_id] = websocket
    logger.info(f"WS connected: {user_id} (total: {len(_connections)})")

    queued = pop_queued_message(user_id)
    if queued:
        await _send(user_id, queued["trigger"], queued["message"], source="queued")


def disconnect(user_id: str):
    _connections.pop(user_id, None)
    logger.info(f"WS disconnected: {user_id}")


def is_connected(user_id: str) -> bool:
    return user_id in _connections


async def deliver(user_id: str, trigger_name: str, message: str):
    if is_connected(user_id):
        success = await _send(user_id, trigger_name, message, source="live")
        if success:
            mark_message_delivered(user_id, trigger_name)
    else:
        queue_message(user_id, trigger_name, message)
        logger.info(f"Queued message for disconnected user {user_id}")


async def _send(user_id: str, trigger_name: str, message: str, source: str = "live") -> bool:
    ws = _connections.get(user_id)
    if not ws:
        return False

    payload = json.dumps({
        "type": "COACH_MESSAGE",
        "trigger": trigger_name,
        "message": message,
        "source": source,
    })

    try:
        await ws.send_text(payload)
        return True
    except Exception as e:
        logger.warning(f"WS send failed for {user_id}: {e}")
        disconnect(user_id)
        queue_message(user_id, trigger_name, message)
        return False
