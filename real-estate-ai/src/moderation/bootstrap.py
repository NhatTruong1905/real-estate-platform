"""Lifecycle owned by the ASGI application; no chatbot or vector DB dependency."""

import httpx

from src.moderation.config import ModerationSettings
from src.moderation.service import ModerationService
from src.moderation.tools import BackendTitleLookup


async def initialize_moderation(app):
    settings = ModerationSettings.from_env()
    client = httpx.AsyncClient(follow_redirects=False)
    app.state.moderation_settings = settings
    app.state.moderation_http_client = client
    app.state.moderation_service = ModerationService(BackendTitleLookup(client, settings))


async def close_moderation(app):
    await app.state.moderation_http_client.aclose()
