
def embedding_contract(settings, dimension):
    from importlib.metadata import version
    from src.utils.model_endpoints import GOOGLE_BASE_URL, ModelConfigurationError

    if settings.embedding_dimensions is not None and settings.embedding_dimensions != dimension:
        raise ModelConfigurationError("EMBEDDING_DIMENSIONS differs from the index; use a new collection and state schema")
    native_gemini = settings.embedding_provider == "gemini"
    contract = {"model": settings.embedding_model, "dimension": dimension,
            "query_task": "RETRIEVAL_QUERY", "document_task": "RETRIEVAL_DOCUMENT",
            "normalization": "none-client;cosine-store", "distance": "Cosine",
            "preprocessing": "raw-text-v1", "chunk_size": settings.chunk_size, "chunk_overlap": settings.chunk_overlap,
            "adapter_version": version("langchain-google-genai"), "revision": 1}
    # Preserve the existing Gemini contract exactly: new env names/keys do not
    # force re-indexing when the vector space is unchanged.
    if native_gemini and settings.embedding_base_url == GOOGLE_BASE_URL:
        return contract
    contract.update(provider=settings.embedding_provider, endpoint=settings.embedding_base_url,
                    revision=2)
    if not native_gemini:
        contract.update(query_task="EMBEDDING", document_task="EMBEDDING",
                        adapter_version=version("langchain-openai"))
    return contract
