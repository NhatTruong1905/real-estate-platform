# Local reranker models

Official model: `Qwen/Qwen3-Reranker-0.6B` (Apache-2.0).

From `real-estate-ai/`:

```powershell
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\hf.exe download Qwen/Qwen3-Reranker-0.6B --revision e61197ed45024b0ed8a2d74b80b4d909f1255473 --local-dir ./models/Qwen3-Reranker-0.6B
```

The Hugging Face CLI downloads the pinned official revision directly to
`models/Qwen3-Reranker-0.6B/`. The existing `download-manifest.json` from the first
download is retained with the model. Keep the pinned revision to reproduce a deployment. Model weights and download caches are ignored
by Git. Do not commit or upload them with application source.

Serving uses **vLLM pooling**, the official Qwen3 yes/no classifier overrides and
the checked-in chat template. It does not use a generic text-generation endpoint.
The 6 GB development GPU profile uses FP16 without quantization,
one sequence and 2048 tokens. Fit, performance and Vietnamese retrieval quality
must be measured on the actual machine; the 0.6B weights are substantially smaller, but memory usage still needs a live smoke test. See `docs/SETUP_FULL_STACK.md` for the WSL2/Docker commands.

## Local CPU test runtime (02/01/2027)

The configured GPU container was attempted and rejected by NVIDIA's runtime:
the cached vLLM 0.21.0 image uses CUDA 13.0.2, while the Windows driver is 560.94.
No CUDA checks or Windows security settings were disabled.

For this machine's immediate testing, the same local weights are running in
`realestate-ai-reranker-cpu`, using Transformers/PyTorch on CPU inside the cached
image `realestate-qwen-reranker:vllm-0.21.0`. This is real model inference with
the Qwen yes/no scoring template, not the vLLM GPU engine. Port 8001 is published
on loopback only, with Bearer auth from the existing rerank key. Windows and
Ubuntu WSL can reach `http://127.0.0.1:8001/v1/rerank`.

The temporary, Git-ignored helper is at
`.agents/private/rerank-local/server.py` relative to the monorepo root; it and
the model are mounted read-only. This is a machine-local test container, not a
portable production deployment. Keep that helper file while using the container.

```powershell
docker start realestate-ai-reranker-cpu
docker logs --tail 30 realestate-ai-reranker-cpu
docker stop realestate-ai-reranker-cpu
```

Health: `http://localhost:8001/healthz`; OpenAPI: `http://localhost:8001/docs`.
The existing `rerank-check` succeeds over HTTP 200, a short Vietnamese example
ranks the matching listing first, and the chatbot's actual rerank client logs
`rerank status=ok` and reorders deliberately reversed inputs. A request over
20 indexed property texts selected five documents in about 19.1 seconds on CPU.
This is serving/integration evidence, not a retrieval-quality benchmark.

Local `.env` now has `RERANK_ENABLED=true` and `RERANK_TIMEOUT_SECONDS=60` to
accommodate CPU latency; the model, API key, candidate count, and document limit
are unchanged. Restart the AI API after changing these flags. CPU memory usage
was approximately 2.9 GiB; the container is limited to six CPUs and 5 GiB RAM.
For the existing GPU Compose service, update to a compatible NVIDIA driver
before trying again. Production can retain vLLM or use a compatible rerank API.
