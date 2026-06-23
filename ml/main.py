"""
main.py — FastAPI app entry point.
Loads embedding model once at startup.
Registers all routers.
Starts pre-generation background loop.
"""

import asyncio
import logging
from contextlib import asynccontextmanager
from fastapi import FastAPI
from apps.ai_coach.routers import event, feedback, onboarding
from sentence_transformers import SentenceTransformer

from apps.ai_coach.routers import websocket
from apps.ai_coach.services.pre_generation_engine import run_pre_generation_loop
from apps.ai_coach.triggers.trigger_config import TRIGGERS

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

embedding_model: SentenceTransformer = None


@asynccontextmanager
async def lifespan(app: FastAPI):
    global embedding_model

    logger.info("Loading embedding model...")
    embedding_model = SentenceTransformer("all-MiniLM-L6-v2")
    logger.info("Embedding model ready.")

    pregen_task = asyncio.create_task(run_pre_generation_loop(embedding_model))
    logger.info("Pre-generation engine started.")

    yield

    pregen_task.cancel()
    try:
        await pregen_task
    except asyncio.CancelledError:
        pass
    logger.info("Shutdown complete.")


app = FastAPI(
    title="FitQuest AI Service",
    version="1.0.0",
    lifespan=lifespan,
)

app.include_router(event.router)
app.include_router(onboarding.router)
app.include_router(feedback.router)
app.include_router(websocket.router)


@app.get("/ai/health")
async def health():
    return {
        "status": "ok",
        "model_loaded": embedding_model is not None,
        "triggers": list(TRIGGERS.keys()),
    }
