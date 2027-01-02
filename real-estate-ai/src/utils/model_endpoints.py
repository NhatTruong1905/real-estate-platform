"""URL and protocol configuration shared by model adapters."""

import re
from urllib.parse import urlsplit, urlunsplit


GOOGLE_BASE_URL = "https://generativelanguage.googleapis.com"
OPENAI_BASE_URL = "https://api.openai.com/v1"


class ModelConfigurationError(ValueError):
    """Safe configuration error messages contain variable names, never secrets."""


def api_base_url(value, name, suffix=""):
    base = value.strip().rstrip("/")
    if suffix and base.endswith(suffix):
        base = base[:-len(suffix)]
    try:
        url = urlsplit(base)
        port = url.port
    except ValueError:
        raise ModelConfigurationError(f"{name} contains an invalid URL or port") from None
    if (url.scheme not in {"http", "https"} or not url.hostname or
            url.username or url.password or url.query or url.fragment or
            any(char.isspace() for char in base) or port == 0):
        raise ModelConfigurationError(f"{name} must be an HTTP(S) URL without credentials/query/fragment")
    return base


def runtime_url(value, host_alias=""):
    """Development containers reach host-local model APIs via a host alias."""
    if not host_alias:
        return value
    if not re.fullmatch(r"[a-zA-Z0-9_.:-]+", host_alias):
        raise ModelConfigurationError("AI_HOST_ALIAS must be a hostname or IP address")
    url = urlsplit(value)
    if url.hostname not in {"localhost", "127.0.0.1", "::1"}:
        return value
    host = f"[{host_alias}]" if ":" in host_alias else host_alias
    return urlunsplit(url._replace(netloc=f"{host}:{url.port}" if url.port else host))


def rerank_endpoint(base, provider):
    base = api_base_url(base, "RERANK_BASE_URL")
    if urlsplit(base).path.endswith("/rerank"):
        return base
    if provider == "tei" or re.search(r"/v\d+$", urlsplit(base).path):
        return base + "/rerank"
    # Backward compatible with the existing vLLM/Jina-style local service.
    return base + "/v1/rerank"
