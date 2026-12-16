"""Standalone development entry point inside the existing AI service."""

from contextlib import asynccontextmanager

from fastapi import FastAPI

from src.moderation.bootstrap import close_moderation, initialize_moderation
from src.moderation.router import router


@asynccontextmanager
async def lifespan(app: FastAPI):
    await initialize_moderation(app)
    try:
        yield
    finally:
        await close_moderation(app)


app = FastAPI(title="Real Estate Moderation API", version="0.1.0", lifespan=lifespan)
app.include_router(router)
