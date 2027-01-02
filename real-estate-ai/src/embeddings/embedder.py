def create_embedding(settings):
    from src.utils.model_endpoints import ModelConfigurationError, runtime_url

    if not settings.embedding_api_key or not settings.embedding_model:
        raise ModelConfigurationError("Set EMBEDDING_API_KEY and EMBEDDING_MODEL")
    base_url = runtime_url(settings.embedding_base_url, settings.host_alias)
    if settings.embedding_provider == "gemini":
        from langchain_google_genai import GoogleGenerativeAIEmbeddings
        options = dict(model=settings.embedding_model, google_api_key=settings.embedding_api_key,
                       base_url=base_url, vertexai=False,
                       client_args={"timeout": settings.embedding_timeout})
        if settings.embedding_dimensions is not None:
            options["output_dimensionality"] = settings.embedding_dimensions
        return GoogleGenerativeAIEmbeddings(**options)
    if settings.embedding_provider == "openai_compatible":
        from langchain_openai import OpenAIEmbeddings
        options = dict(model=settings.embedding_model, api_key=settings.embedding_api_key,
                       base_url=base_url, request_timeout=settings.embedding_timeout, max_retries=0,
                       check_embedding_ctx_length=False, chunk_size=100,
                       model_kwargs={"encoding_format": "float"})
        if settings.embedding_dimensions is not None:
            options["dimensions"] = settings.embedding_dimensions
        return OpenAIEmbeddings(**options)
    raise ModelConfigurationError("Unsupported EMBEDDING_PROVIDER")
