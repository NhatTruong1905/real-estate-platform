"""Read-only backend adapter. The proposed endpoint is not implemented yet."""

import httpx

from src.moderation.config import ModerationSettings
from src.moderation.rules import normalize_title
from src.moderation.schemas import ModerationRequest, TitleLookupResult


class TitleLookupUnavailable(RuntimeError):
    pass


class BackendTitleLookup:
    def __init__(self, client: httpx.AsyncClient, settings: ModerationSettings):
        self.client = client
        self.settings = settings

    async def lookup(self, request: ModerationRequest) -> TitleLookupResult:
        if not self.settings.title_lookup_url or not self.settings.backend_token:
            raise TitleLookupUnavailable("Title lookup is not configured")
        try:
            response = await self.client.post(
                self.settings.title_lookup_url,
                headers={"X-Moderation-Service-Token": self.settings.backend_token},
                json={"listing_id": request.listing_id,
                      "listing_version": request.listing_version,
                      "title": request.listing.title},
                timeout=self.settings.tool_timeout_seconds,
            )
            response.raise_for_status()
            result = TitleLookupResult.model_validate(response.json())
            if (result.listing_id, result.listing_version) != (
                request.listing_id, request.listing_version
            ):
                raise ValueError("Title lookup snapshot mismatch")
            if any(match.listing_id == request.listing_id or
                   normalize_title(match.title) != normalize_title(request.listing.title)
                   for match in result.matches):
                raise ValueError("Invalid duplicate title evidence")
            return result
        except (httpx.HTTPError, ValueError) as error:
            raise TitleLookupUnavailable("Title lookup failed") from error
