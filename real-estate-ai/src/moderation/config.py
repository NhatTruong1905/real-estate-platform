"""Moderation configuration. No network access or secrets loaded at import time."""

import os
from dataclasses import dataclass, field


@dataclass(frozen=True)
class ModerationSettings:
    enabled: bool = False
    gateway_token: str = field(default="", repr=False)
    title_lookup_url: str = ""
    backend_token: str = field(default="", repr=False)
    tool_timeout_seconds: float = 10

    @classmethod
    def from_env(cls):
        timeout = float(os.getenv("MODERATION_TOOL_TIMEOUT_SECONDS", "10"))
        if not 0 < timeout <= 60:
            raise ValueError("MODERATION_TOOL_TIMEOUT_SECONDS must be in (0, 60]")
        return cls(
            enabled=os.getenv("MODERATION_ENABLED", "false").lower() == "true",
            gateway_token=os.getenv("MODERATION_GATEWAY_TOKEN", ""),
            title_lookup_url=os.getenv("MODERATION_TITLE_LOOKUP_URL", ""),
            backend_token=os.getenv("MODERATION_BACKEND_TOKEN", ""),
            tool_timeout_seconds=timeout,
        )
