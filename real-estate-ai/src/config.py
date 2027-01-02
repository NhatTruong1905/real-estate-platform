import os
from dataclasses import dataclass, field
from urllib.parse import urlsplit
from pathlib import Path

import yaml

from src.utils.model_endpoints import (
    GOOGLE_BASE_URL, OPENAI_BASE_URL, ModelConfigurationError, api_base_url, runtime_url,
)


def positive(name, default, cast=int):
    value = cast(os.getenv(name, str(default)))
    import math
    if not math.isfinite(value) or value <= 0:
        raise ValueError(f"{name} must be positive and finite")
    return value


def load_defaults():
    path = Path(__file__).resolve().parents[1] / "config.yaml"
    with path.open(encoding="utf-8") as stream:
        defaults = yaml.safe_load(stream)
    if not isinstance(defaults, dict) or any(
        not isinstance(key, str) or not isinstance(value, (str, int, float, bool))
        for key, value in defaults.items()
    ):
        raise ValueError("config.yaml must contain a mapping of scalar defaults")
    return {key: str(value).lower() if isinstance(value, bool) else str(value)
            for key, value in defaults.items()}


@dataclass(frozen=True)
class Settings:
    llm_provider: str = "gemini"
    llm_api_key: str = field(default="", repr=False)
    llm_base_url: str = GOOGLE_BASE_URL
    llm_structured_output_method: str = "function_calling"
    llm_thinking_enabled: bool | None = None
    llm_timeout: float = 120.0
    google_api_key: str = field(default="", repr=False)
    google_llm_api_key: str = field(default="", repr=False)
    google_embedding_api_key: str = field(default="", repr=False)
    llm_model: str = ""
    embedding_provider: str = "gemini"
    embedding_api_key: str = field(default="", repr=False)
    embedding_base_url: str = GOOGLE_BASE_URL
    embedding_dimensions: int | None = None
    embedding_timeout: float = 60.0
    embedding_model: str = "models/gemini-embedding-001"
    chunk_size: int = 450
    chunk_overlap: int = 50
    vector_provider: str = "qdrant"
    qdrant_url: str = "http://localhost:6333"
    qdrant_api_key: str = field(default="", repr=False)
    collection: str = "realestate_gemini_dev_v1"
    state_database_url: str = field(default="", repr=False)
    state_schema: str = "chatbot_index"
    host_alias: str = ""
    source_provider: str = "backend"
    property_api_url: str = "http://127.0.0.1:8080/api/internal/ai"
    property_api_token: str = field(default="", repr=False)
    source_timeout: float = 10.0
    rerank_enabled: bool = False
    rerank_provider: str = "cohere"
    rerank_base_url: str = "http://127.0.0.1:8001"
    rerank_model: str = "Qwen/Qwen3-Reranker-0.6B"
    rerank_api_key: str = field(default="", repr=False)
    candidate_limit: int = 20
    lexical_fusion: bool = True
    postgres_lexical: bool = False
    top_n: int = 5
    timeout: float = 5.0
    concurrency: int = 1
    document_chars: int = 4000
    context_chars: int = 16000
    max_output_tokens: int = 2048

    @classmethod
    def from_env(cls):
        defaults = load_defaults()

        def env(name, default=""):
            return os.getenv(name, defaults.get(name, default))

        def number(name, default, cast=int):
            return positive(name, defaults.get(name, default), cast)

        def boolean(name, default):
            value = env(name, default).strip().lower()
            if value not in {"true", "false"}:
                raise ValueError(f"{name} must be true/false")
            return value == "true"

        def aliased(name, *old_names, default=""):
            # An explicitly empty new variable must never reuse an old API key.
            for key in (name, *old_names):
                if key in os.environ:
                    return os.environ[key].strip()
            for key in (name, *old_names):
                if key in defaults:
                    return defaults[key].strip()
            return default

        def provider(name, default, aliases, allowed):
            value = env(name, default).strip().lower()
            value = aliases.get(value, value)
            if value not in allowed:
                raise ModelConfigurationError(f"{name} must be one of: {', '.join(sorted(allowed))}")
            return value

        llm_provider = provider("LLM_PROVIDER", "gemini",
                                {"legacy": "openai_compatible", "openai": "openai_compatible"},
                                {"gemini", "openai_compatible"})
        embedding_provider = provider("EMBEDDING_PROVIDER", "gemini", {"openai": "openai_compatible"},
                                      {"gemini", "openai_compatible"})
        rerank_provider = provider("RERANK_PROVIDER", "cohere", {"vllm": "cohere", "jina": "cohere"},
                                   {"cohere", "tei"})
        google_key = env("GOOGLE_API_KEY", "").strip()
        google_llm_key = env("GOOGLE_LLM_API_KEY", "").strip() or google_key
        google_embedding_key = env("GOOGLE_EMBEDDING_API_KEY", "").strip() or google_key
        llm_key = (aliased("LLM_API_KEY", default=google_llm_key) if llm_provider == "gemini"
                   else aliased("LLM_API_KEY", "AI_API_KEY"))
        llm_model = (aliased("LLM_MODEL", "GEMINI_LLM_MODEL") if llm_provider == "gemini"
                     else aliased("LLM_MODEL", "AI_MODEL"))
        llm_base_aliases = ("AI_BASE_URL",) if llm_provider != "gemini" else ()
        llm_base = aliased("LLM_BASE_URL", *llm_base_aliases,
                           default=GOOGLE_BASE_URL if llm_provider == "gemini" else OPENAI_BASE_URL)
        embedding_base = aliased("EMBEDDING_BASE_URL",
                                 default=GOOGLE_BASE_URL if embedding_provider == "gemini" else OPENAI_BASE_URL)
        dimensions = aliased("EMBEDDING_DIMENSIONS")
        try:
            dimensions = int(dimensions) if dimensions else None
        except ValueError:
            raise ModelConfigurationError("EMBEDDING_DIMENSIONS must be a positive integer or empty") from None
        if dimensions is not None and dimensions <= 0:
            raise ModelConfigurationError("EMBEDDING_DIMENSIONS must be a positive integer or empty")
        thinking = aliased("LLM_THINKING_ENABLED", "AI_THINKING_ENABLED").lower()
        if thinking not in {"", "true", "false"}:
            raise ModelConfigurationError("LLM_THINKING_ENABLED must be true, false, or empty")
        structured = aliased("LLM_STRUCTURED_OUTPUT_METHOD", "AI_STRUCTURED_OUTPUT_METHOD", default="function_calling")
        if structured not in {"function_calling", "json_mode", "json_schema"}:
            raise ModelConfigurationError("LLM_STRUCTURED_OUTPUT_METHOD must be function_calling/json_mode/json_schema")
        host_alias = env("AI_HOST_ALIAS", "").strip()
        settings = cls(
            llm_provider=llm_provider,
            llm_api_key=llm_key,
            llm_base_url=api_base_url(llm_base, "LLM_BASE_URL", "/chat/completions"),
            llm_structured_output_method=structured,
            llm_thinking_enabled=None if not thinking else thinking == "true",
            llm_timeout=number("LLM_TIMEOUT_SECONDS", 120, float),
            google_api_key=env("GOOGLE_API_KEY", ""),
            google_llm_api_key=env("GOOGLE_LLM_API_KEY", ""),
            google_embedding_api_key=env("GOOGLE_EMBEDDING_API_KEY", ""),
            llm_model=llm_model,
            embedding_provider=embedding_provider,
            embedding_api_key=aliased("EMBEDDING_API_KEY", default=google_embedding_key if embedding_provider == "gemini" else ""),
            embedding_base_url=api_base_url(embedding_base, "EMBEDDING_BASE_URL", "/embeddings"),
            embedding_model=aliased("EMBEDDING_MODEL", "GEMINI_EMBEDDING_MODEL", default="models/gemini-embedding-001")
                if embedding_provider == "gemini" else aliased("EMBEDDING_MODEL"),
            embedding_dimensions=dimensions,
            embedding_timeout=number("EMBEDDING_TIMEOUT_SECONDS", 60, float),
            chunk_size=number("CHUNK_SIZE", 450),
            chunk_overlap=int(env("CHUNK_OVERLAP", "50")),
            vector_provider=env("VECTOR_STORE_PROVIDER", "qdrant"),
            qdrant_url=env("QDRANT_URL", "http://localhost:6333"),
            qdrant_api_key=env("QDRANT_API_KEY", ""),
            collection=env("QDRANT_COLLECTION", "realestate_gemini_dev_v1"),
            state_database_url=env("QDRANT_STATE_DATABASE_URL", "").strip(),
            state_schema=env("QDRANT_STATE_SCHEMA", "chatbot_index").strip(),
            host_alias=host_alias,
            source_provider=env("INDEX_SOURCE_PROVIDER", "backend"),
            property_api_url=runtime_url(env("PROPERTY_API_URL", "http://127.0.0.1:8080/api/internal/ai"), host_alias),
            property_api_token=env("PROPERTY_API_TOKEN", ""),
            source_timeout=number("PROPERTY_API_TIMEOUT_SECONDS", 10, float),
            rerank_enabled=boolean("RERANK_ENABLED", "false"),
            rerank_provider=rerank_provider,
            rerank_base_url=env("RERANK_BASE_URL", "http://127.0.0.1:8001").strip(),
            rerank_model=env("RERANK_MODEL", "Qwen/Qwen3-Reranker-0.6B").strip(),
            rerank_api_key=env("RERANK_API_KEY", "").strip(),
            candidate_limit=number("RERANK_CANDIDATE_LIMIT", 20),
            lexical_fusion=boolean("CHAT_LEXICAL_FUSION", "true"),
            postgres_lexical=boolean("CHAT_POSTGRES_LEXICAL", "false"),
            top_n=number("RERANK_TOP_N", 5),
            timeout=number("RERANK_TIMEOUT_SECONDS", 5, float),
            concurrency=number("RERANK_MAX_CONCURRENCY", 1),
            document_chars=number("RERANK_DOCUMENT_CHARS", 4000),
            context_chars=number("CONTEXT_MAX_CHARS", 16000),
            max_output_tokens=number("LLM_MAX_OUTPUT_TOKENS", 2048),
        )
        if not 0 <= settings.chunk_overlap < settings.chunk_size:
            raise ValueError("CHUNK_OVERLAP must be >= 0 and less than CHUNK_SIZE")
        if settings.vector_provider != "qdrant":
            raise ValueError("VECTOR_STORE_PROVIDER must be qdrant")
        if settings.top_n > settings.candidate_limit:
            raise ValueError("RERANK_TOP_N exceeds RERANK_CANDIDATE_LIMIT")
        if settings.source_provider != "backend":
            raise ValueError("INDEX_SOURCE_PROVIDER must be backend")
        if not settings.property_api_token:
            raise ValueError("Missing PROPERTY_API_TOKEN")
        if not settings.state_database_url:
            raise ValueError("Missing QDRANT_STATE_DATABASE_URL")
        import re
        if not re.fullmatch(r"[a-z_][a-z0-9_]{0,62}", settings.state_schema):
            raise ModelConfigurationError("QDRANT_STATE_SCHEMA must be a lowercase PostgreSQL identifier (max 63 chars)")
        if settings.rerank_enabled:
            api_base_url(settings.rerank_base_url, "RERANK_BASE_URL")
        for name in ("qdrant_url", "property_api_url"):
            url = urlsplit(getattr(settings, name))
            if url.scheme not in {"http", "https"} or not url.hostname or url.username or url.password or url.query or url.fragment:
                raise ValueError(f"Invalid {name}")
        return settings
