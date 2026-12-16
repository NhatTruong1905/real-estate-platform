import hmac
import logging
import time

from fastapi import APIRouter, Depends, HTTPException, Request

from src.moderation.schemas import ModerationRequest, ModerationResponse
from src.moderation.service import AnalysisUnavailable
from src.moderation.tools import TitleLookupUnavailable

log = logging.getLogger(__name__)
router = APIRouter(prefix="/api/internal/moderation", tags=["Internal moderation"])


def authorize(request: Request):
    settings = request.app.state.moderation_settings
    if not settings.gateway_token:
        raise HTTPException(503, detail={"code": "MODERATION_NOT_CONFIGURED"})
    actual = request.headers.get("X-Moderation-Service-Token", "")
    if not hmac.compare_digest(actual.encode(), settings.gateway_token.encode()):
        raise HTTPException(401, detail={"code": "MODERATION_UNAUTHORIZED"})
    if not settings.enabled:
        raise HTTPException(503, detail={"code": "MODERATION_DISABLED"})


@router.post("/analyze", response_model=ModerationResponse, dependencies=[Depends(authorize)])
async def analyze(payload: ModerationRequest, request: Request):
    started = time.monotonic()
    outcome = "failed"
    try:
        result = await request.app.state.moderation_service.analyze(payload)
        outcome = "completed"
        return result
    except TitleLookupUnavailable:
        raise HTTPException(503, detail={"code": "TITLE_LOOKUP_FAILED"}) from None
    except AnalysisUnavailable:
        raise HTTPException(503, detail={"code": "AI_ANALYSIS_UNAVAILABLE"}) from None
    except Exception as error:
        log.error("moderation failure_type=%s", type(error).__name__)
        raise HTTPException(503, detail={"code": "AI_ANALYSIS_FAILED"}) from None
    finally:
        log.info("moderation task=%s listing=%s version=%s outcome=%s duration_ms=%d",
                 payload.task_id, payload.listing_id, payload.listing_version, outcome,
                 (time.monotonic() - started) * 1000)
