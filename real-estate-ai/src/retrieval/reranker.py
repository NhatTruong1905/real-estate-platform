import logging
import math
import threading
import time
from concurrent.futures import ThreadPoolExecutor, TimeoutError

import httpx

from src.utils.model_endpoints import rerank_endpoint, runtime_url

log = logging.getLogger(__name__)


class Reranker:
    def __init__(self, settings, transport=None):
        self.settings = settings
        self.transport = transport
        self.endpoint = (runtime_url(rerank_endpoint(settings.rerank_base_url, settings.rerank_provider),
                                     settings.host_alias) if settings.rerank_enabled else "")
        self.slots = threading.BoundedSemaphore(settings.concurrency)
        self.executor = ThreadPoolExecutor(max_workers=settings.concurrency, thread_name_prefix="rerank")
        self.client = httpx.Client(timeout=settings.timeout, transport=transport, trust_env=False,
                                   limits=httpx.Limits(max_connections=settings.concurrency,
                                                      max_keepalive_connections=settings.concurrency))

    def _request(self, query, docs, timeout):
        headers = {"Authorization": "Bearer " + self.settings.rerank_api_key} if self.settings.rerank_api_key else {}
        documents = [d.page_content[:self.settings.document_chars] for d in docs]
        if self.settings.rerank_provider == "tei":
            body = {"query": query[:4000], "texts": documents, "truncate": True}
        else:
            body = {"model": self.settings.rerank_model, "query": query[:4000],
                    "documents": documents, "top_n": min(self.settings.top_n, len(docs))}
        response = self.client.post(self.endpoint, headers=headers, timeout=timeout, json=body)
        response.raise_for_status()
        data = response.json()
        tei = self.settings.rerank_provider == "tei"
        rows = data if tei else data["results"]
        expected = min(self.settings.top_n, len(docs))
        if not isinstance(rows, list) or len(rows) != (len(docs) if tei else expected):
            raise ValueError("result_count")
        seen = set()
        for row in rows:
            index, score = row["index"], row["score" if tei else "relevance_score"]
            if type(index) is not int or not 0 <= index < len(docs) or index in seen:
                raise ValueError("result_index")
            if type(score) not in (int, float) or not math.isfinite(score):
                raise ValueError("result_score")
            seen.add(index)
        return [docs[r["index"]] for r in
                sorted(rows, key=lambda r: r["score" if tei else "relevance_score"], reverse=True)[:expected]]

    def rerank(self, query, docs):
        if not self.settings.rerank_enabled or not docs:
            return docs
        start = time.monotonic()
        acquired = self.slots.acquire(timeout=self.settings.timeout)
        try:
            if not acquired:
                raise TimeoutError()
            remaining = self.settings.timeout - (time.monotonic() - start)
            if remaining <= 0:
                self.slots.release()
                raise TimeoutError()
            future = self.executor.submit(self._request, query, docs, remaining)
            future.add_done_callback(lambda _: self.slots.release())
            result = future.result(timeout=remaining)
            log.info("rerank status=ok candidates=%d elapsed_ms=%.1f", len(docs), (time.monotonic()-start)*1000)
            return result
        except Exception as exc:
            log.warning("rerank status=degraded reason=%s candidates=%d elapsed_ms=%.1f",
                        type(exc).__name__, len(docs), (time.monotonic()-start)*1000)
            return docs

    def close(self):
        self.executor.shutdown(wait=False, cancel_futures=True)
        self.client.close()
