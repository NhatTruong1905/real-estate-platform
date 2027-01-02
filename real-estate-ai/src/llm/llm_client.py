from src.utils.model_endpoints import ModelConfigurationError, api_base_url, runtime_url


def normalize_base_url(value):
    return api_base_url(value, "LLM_BASE_URL", "/chat/completions")


def openai_config(settings):
    if not settings.llm_api_key or not settings.llm_model:
        raise ModelConfigurationError("Set LLM_API_KEY and LLM_MODEL for the OpenAI-compatible LLM")
    result = dict(model=settings.llm_model, api_key=settings.llm_api_key,
                  base_url=runtime_url(normalize_base_url(settings.llm_base_url), settings.host_alias))
    if settings.llm_thinking_enabled is not None:
        result["extra_body"] = {"thinking": {"type": "enabled" if settings.llm_thinking_enabled else "disabled"}}
    return result


def structured_output_method(settings):
    method = settings.llm_structured_output_method
    if method not in {"function_calling", "json_mode", "json_schema"}:
        raise ModelConfigurationError("LLM_STRUCTURED_OUTPUT_METHOD must be function_calling/json_mode/json_schema")
    return method


def create_llm(settings):
    common = dict(temperature=0.0, timeout=settings.llm_timeout, max_retries=0,
                  max_tokens=settings.max_output_tokens)
    if settings.llm_provider == "gemini":
        from langchain_google_genai import ChatGoogleGenerativeAI
        key = settings.llm_api_key
        if not key or not settings.llm_model or settings.llm_model.startswith("REPLACE"):
            raise ModelConfigurationError("Set LLM_API_KEY and LLM_MODEL for Gemini")
        return ChatGoogleGenerativeAI(model=settings.llm_model, api_key=key,
                                     base_url=runtime_url(settings.llm_base_url, settings.host_alias),
                                     vertexai=False, temperature=0.0, retries=0,
                                     request_timeout=settings.llm_timeout, max_tokens=settings.max_output_tokens)
    from langchain_openai import ChatOpenAI
    return ChatOpenAI(**openai_config(settings), **common)


def create_intent_chain(settings, llm=None):
    """Use the same provider as chat, with an explicit structured-output contract."""
    import json
    from langchain_core.prompts import ChatPromptTemplate
    from src.api.schemas import RealEstateIntentSummary

    llm = llm if llm is not None else create_llm(settings)
    if settings.llm_provider == "gemini":
        return llm.with_structured_output(RealEstateIntentSummary)
    method = structured_output_method(settings)
    structured = llm.with_structured_output(RealEstateIntentSummary, method=method)
    if method != "json_mode":
        return structured
    # JSON mode guarantees JSON syntax, so supply the actual schema in the prompt
    # and keep Pydantic validation in the output parser.
    prompt = ChatPromptTemplate.from_messages([
        ("system", "Extract only real-estate search criteria stated in the input. "
         "Return one JSON object matching this JSON schema. Do not invent missing criteria. "
         "Schema: {schema}"),
        ("human", "{input}"),
    ]).partial(schema=json.dumps(RealEstateIntentSummary.model_json_schema(), ensure_ascii=False))
    return prompt | structured
