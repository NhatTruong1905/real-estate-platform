from src.config import Settings
from src.vectordb.index_state import IndexState


def configured(value):
    value = value.strip()
    return bool(value) and not value.upper().startswith(("REPLACE", "YOUR_", "<"))


def check_setup(settings: Settings):
    checks = []

    def add(name, ok, action):
        checks.append({"check": name, "status": "ok" if ok else "needs_setup",
                       "action": "" if ok else action})

    add("embedding_config", configured(settings.embedding_api_key) and configured(settings.embedding_model),
        "Set EMBEDDING_PROVIDER, EMBEDDING_BASE_URL, EMBEDDING_API_KEY and EMBEDDING_MODEL")
    if settings.llm_provider == "gemini":
        add("gemini_llm", configured(settings.llm_api_key) and configured(settings.llm_model),
            "Set LLM_API_KEY and LLM_MODEL for Gemini")
    else:
        from src.llm.llm_client import openai_config, structured_output_method
        try:
            values = openai_config(settings)
            structured_output_method(settings)
            ready = configured(values["api_key"]) and configured(values["model"])
        except ValueError:
            ready = False
        add("openai_compatible_llm", ready,
            "Set LLM_BASE_URL, LLM_MODEL, LLM_API_KEY and valid optional structured/thinking settings")
    if settings.rerank_enabled:
        add("rerank_config", bool(settings.rerank_base_url) and
            (settings.rerank_provider == "tei" or configured(settings.rerank_model)),
            "Set RERANK_PROVIDER, RERANK_BASE_URL and RERANK_MODEL")
    add("qdrant_profile", settings.vector_provider == "qdrant", "Set VECTOR_STORE_PROVIDER=qdrant")
    add("backend_source", configured(settings.property_api_token), "Set PROPERTY_API_TOKEN and PROPERTY_API_URL")
    add("live_collection", not settings.collection.endswith("_mock"), "Use a non-mock collection for real properties")
    from src.ingestion.messaging import BrokerSettings
    try:
        BrokerSettings.from_env()
        valid_broker = True
    except ValueError:
        valid_broker = False
    add("rabbitmq_config", valid_broker, "Set RABBITMQ_URL; this offline check does not connect")
    if settings.qdrant_url.startswith("https://"):
        add("qdrant_cloud_key", configured(settings.qdrant_api_key), "Set cluster Database API key, not management key")
    state = IndexState(settings)
    try:
        with state.connect() as db:
            ready = bool(state.execute(db, "SELECT value FROM manifest WHERE id=1").fetchone())
    except Exception:
        ready = False
    add("postgres_index_state", ready, "Verify the PostgreSQL connection and initialize the index state")
    return {"status": "configured_offline" if all(c["status"] == "ok" for c in checks) else "needs_setup",
            "checks": checks, "live_services_verified": False,
            "rerank": "enabled_requires_live_smoke" if settings.rerank_enabled else "disabled"}
