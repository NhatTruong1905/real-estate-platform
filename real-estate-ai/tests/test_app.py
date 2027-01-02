"""Offline regression checks for the RAG package reorganization."""

import importlib
import pkgutil
from dataclasses import replace
from unittest.mock import patch

import pytest
from fastapi.testclient import TestClient

import src
from src import config
from src.embeddings.embedding_contract import embedding_contract


@pytest.fixture
def settings_env(monkeypatch):
    values = {
        "PROPERTY_API_TOKEN": "test-token",
        "QDRANT_STATE_DATABASE_URL": "postgresql://test:test@localhost/test",
    }
    monkeypatch.setattr(config.os, "environ", values)
    return values


def test_all_modules_import_without_connecting_to_services():
    for module in pkgutil.walk_packages(src.__path__, prefix="src."):
        importlib.import_module(module.name)


def test_local_import_targets_exist():
    import ast
    from pathlib import Path
    root = Path(src.__file__).resolve().parent.parent
    for path in [root / "main.py", *(root / "src").rglob("*.py")]:
        tree = ast.parse(path.read_text(encoding="utf-8"))
        for node in ast.walk(tree):
            if isinstance(node, ast.ImportFrom) and node.module:
                assert not node.module.startswith(("rag.", "api."))
                if node.module.startswith("src."):
                    target = root.joinpath(*node.module.split("."))
                    assert target.with_suffix(".py").is_file() or (target / "__init__.py").is_file()


def test_api_lifespan_and_health():
    import main
    with patch.object(main.rag_service, "initialize") as initialize, \
            patch.object(main.rag_service, "close") as close:
        with TestClient(main.app) as client:
            response = client.get("/healthz")
            assert response.status_code == 200
            assert response.json() == {"status": "ok"}
            paths = client.get("/openapi.json").json()["paths"]
            assert "/api/chat-rag/stream" in paths
            assert "/api/chat-rag/v2/stream" in paths
        initialize.assert_called_once()
        close.assert_called_once()


def test_yaml_defaults_and_environment_precedence(settings_env, monkeypatch):
    monkeypatch.setattr(config, "load_defaults", lambda: {
        "CHUNK_SIZE": "600", "CHUNK_OVERLAP": "60", "RERANK_ENABLED": "true",
    })
    assert config.Settings.from_env().chunk_size == 600
    assert config.Settings.from_env().rerank_enabled is True
    settings_env["CHUNK_SIZE"] = "700"
    assert config.Settings.from_env().chunk_size == 700


@pytest.mark.parametrize("size,overlap", [("0", "0"), ("450", "-1"), ("450", "450")])
def test_invalid_chunk_config_is_rejected(settings_env, size, overlap):
    settings_env.update(CHUNK_SIZE=size, CHUNK_OVERLAP=overlap)
    with pytest.raises(ValueError):
        config.Settings.from_env()


def test_chunking_matches_embedding_contract(settings_env):
    from src.chunking.chunker import create_chunker
    settings = config.Settings.from_env()
    contract = embedding_contract(settings, 768)
    assert (contract["chunk_size"], contract["chunk_overlap"]) == (450, 50)
    settings = replace(settings, chunk_size=100, chunk_overlap=10)
    chunks = create_chunker(settings).split_text("a" * 250)
    assert list(map(len, chunks)) == [100, 100, 70]
    assert embedding_contract(settings, 768)["chunk_size"] == 100


def test_postgres_ca_path_is_relative_to_service_root(monkeypatch):
    from pathlib import Path
    from src.vectordb import index_state
    monkeypatch.setenv("QDRANT_STATE_DATABASE_CA_FILE", "deploy/supabase-prod-ca-2021.crt")
    with patch.object(index_state.ssl, "create_default_context") as context, \
            patch("pg8000.dbapi.connect"):
        index_state.connect_postgres("postgresql://test:test@localhost/test")
    expected = Path(__file__).resolve().parents[1] / "deploy/supabase-prod-ca-2021.crt"
    assert Path(context.call_args.kwargs["cafile"]) == expected
