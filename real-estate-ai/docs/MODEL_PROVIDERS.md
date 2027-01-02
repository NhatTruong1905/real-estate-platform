# Đổi LLM, embedding và rerank bằng `.env`

Cập nhật 02/01/2027. Ba dịch vụ được cấu hình độc lập. Chọn đúng **provider giao
thức**, model ID, URL và API key rồi khởi động lại API/worker; không cần sửa code
khi API dùng một trong các giao thức đã hỗ trợ. URL/key không tự biến một API
khác định dạng thành API tương thích, cũng không tự tải hoặc khởi động model local.

| Nhóm | Provider | Giao thức |
|---|---|---|
| LLM | `openai_compatible` | Chat Completions, streaming và structured output theo chế độ đã chọn |
| LLM | `gemini` | Gemini Developer API qua Google GenAI SDK |
| Embedding | `openai_compatible` | OpenAI `/embeddings`, nhận input văn bản và trả `data[].embedding` |
| Embedding | `gemini` | Gemini embedding, query/document dùng retrieval task tương ứng |
| Rerank | `cohere` | `{model,query,documents,top_n}` → `{results:[{index,relevance_score}]}`; dùng cho Cohere-style/vLLM/Jina tương thích |
| Rerank | `tei` | `{query,texts,truncate}` → `[{index,score}]`; model do server TEI chọn |

Đối chiếu giao thức: [OpenAI embeddings trong LangChain](https://docs.langchain.com/oss/python/integrations/embeddings/openai),
[Cohere rerank](https://docs.cohere.com/reference/rerank),
[TEI rerank](https://huggingface.co/docs/text-embeddings-inference/en/quick_tour#re-rankers).

## Ba nhóm cấu hình

File `.env` local đã được sắp xếp thành ba nhóm, giữ nguyên key/model đang dùng.
Mẫu đầy đủ ở [`.env.example`](../.env.example).

```dotenv
# LLM: DeepSeek hiện tại qua V2Router
LLM_PROVIDER=openai_compatible
LLM_BASE_URL=https://api.v2router.com/v1
LLM_API_KEY=<key của dịch vụ LLM>
LLM_MODEL=v2r3/deepseek-v4.1-flash-1214
LLM_STRUCTURED_OUTPUT_METHOD=json_mode
LLM_THINKING_ENABLED=false
LLM_TIMEOUT_SECONDS=120

# EMBEDDING: Gemini hiện tại
EMBEDDING_PROVIDER=gemini
EMBEDDING_BASE_URL=https://generativelanguage.googleapis.com
EMBEDDING_API_KEY=<key của dịch vụ embedding>
EMBEDDING_MODEL=models/gemini-embedding-001
EMBEDDING_DIMENSIONS=
EMBEDDING_TIMEOUT_SECONDS=60

# RERANK: Qwen local hiện tại
RERANK_ENABLED=true
RERANK_PROVIDER=cohere
RERANK_BASE_URL=http://127.0.0.1:8001/v1
RERANK_API_KEY=<key bảo vệ dịch vụ rerank>
RERANK_MODEL=Qwen/Qwen3-Reranker-0.6B
RERANK_TIMEOUT_SECONDS=60
```

`LLM_BASE_URL` và `EMBEDDING_BASE_URL` là API base, ví dụ `https://host/v1`.
Adapter cũng nhận biết và bỏ phần `/chat/completions` hoặc `/embeddings` nếu
dán nguyên endpoint. Gemini dùng base Developer API như mẫu trên.
Rerank chấp nhận cả base có `/v1`, `/v2` lẫn endpoint đầy đủ `/rerank`:

```dotenv
# Ví dụ Cohere: thay model bằng ID tài khoản được sử dụng
RERANK_PROVIDER=cohere
RERANK_BASE_URL=https://api.cohere.com/v2/rerank
RERANK_MODEL=<model ID của provider>

# Ví dụ TEI local: model đã được chọn lúc khởi động server TEI
RERANK_PROVIDER=tei
RERANK_BASE_URL=http://127.0.0.1:8082/rerank
```

Rerank gửi API key qua Bearer auth; key có thể trống nếu server local không yêu
cầu xác thực. SDK OpenAI yêu cầu một chuỗi key: server LLM/embedding local không
auth có thể đặt key thành `not-needed`. Không đặt key trong URL hoặc biến `VITE_*`.

Với model không hỗ trợ tùy chọn thinking của DeepSeek, để
`LLM_THINKING_ENABLED=` trống. Chọn structured mode theo provider:
`json_mode` (JSON kèm schema trong prompt), `function_calling` hoặc `json_schema`.
Chế độ Gemini native không dùng biến structured mode này. `EMBEDDING_DIMENSIONS`
chỉ đặt khi model hỗ trợ kích thước đầu ra tùy chọn; để trống dùng mặc định model.

## Sau khi đổi cấu hình

- LLM hoặc rerank: restart API bằng `python main.py`. Không cần lập lại index.
- Đổi key embedding mà giữ nguyên vector space: restart API và worker, không
  cần re-index. Đổi model/provider/kích thước hoặc endpoint embedding custom:
  thực hiện quy trình index mới dưới đây.
- Docker: `.env.production` có cùng tên biến. Tạo lại container API/worker để
  nạp env mới; chỉ `docker restart` không cập nhật env đã truyền vào container.

```bash
docker compose --env-file .env.production -f compose.production.yaml up -d --build --force-recreate api worker
```

Compose dev đặt `AI_HOST_ALIAS=host.docker.internal`: URL model loopback được
ánh xạ sang host khi gửi request; URL cloud giữ nguyên. Các override cũ
`RERANK_CONTAINER_BASE_URL`/`PROPERTY_API_CONTAINER_URL` vẫn được hỗ trợ, nếu
không cần thì bỏ để URL chính được dùng. Với WSL, URL phải truy cập được từ WSL;
dịch vụ rerank Docker hiện tại đã kiểm tra dùng được `127.0.0.1:8001`.

## Đổi embedding mà không làm hỏng index đang dùng

Hai model embedding có cùng số chiều vẫn có thể tạo vector space khác nhau.
Ứng dụng kiểm tra manifest và từ chối trộn chúng. Cấu hình mới có thêm schema
PostgreSQL độc lập, nên không cần tạo cả database Supabase mới:

```dotenv
EMBEDDING_PROVIDER=openai_compatible
EMBEDDING_BASE_URL=https://embedding-provider.example/v1
EMBEDDING_API_KEY=<key mới>
EMBEDDING_MODEL=<model ID mới>
EMBEDDING_DIMENSIONS=
QDRANT_COLLECTION=realestate_embedding_v2
QDRANT_STATE_SCHEMA=chatbot_index_embedding_v2
```

Tên schema chỉ gồm chữ thường, chữ số, `_`, bắt đầu bằng chữ/`_`, tối đa 63 ký
tự. Hai tên index/state phải khác bộ cũ. Đổi các biến này cho **cả API và worker**;
dừng worker cũ trước khi chuyển cấu hình. Các lệnh sau gọi API thật và có thể
tính phí; chạy trong Ubuntu/Linux có dependency hoặc bằng Compose `run --rm`:

```bash
python -m src.cli.dev embedding-smoke --allow-api-calls
python -m src.cli.dev sync-backend --allow-api-calls --limit 20 --after 0
# Lặp sync với next_after trả về đến khi hết dữ liệu; xử lý failed nếu có.
python -m src.cli.dev lexical-setup
python -m src.cli.dev qdrant-check
```

`embedding-smoke` đo dimension query/document và ghi `embedding-smoke.json`
(Git bỏ qua); `sync-backend` dùng manifest này để tạo collection/schema mới.
Quy trình không tự xóa collection/schema cũ. Gemini đang dùng vẫn giữ đúng
contract revision 1, nên việc đổi tên biến trong `.env` lần này không yêu cầu
re-index dữ liệu hiện có. API không tự di chuyển index khi khởi động.

## Kiểm tra từng dịch vụ

```bash
python -m src.cli.dev setup-check
python -m src.cli.dev llm-smoke --allow-api-calls
python -m src.cli.dev embedding-smoke --allow-api-calls
python -m src.cli.dev rerank-check
```

Smoke gọi model thật có thể dùng quota; không dùng chúng thay benchmark chất
lượng. OpenAI-compatible embedding và TEI/Cohere codecs đã được kiểm tra bằng
mock HTTP; credential thật của provider mới vẫn cần smoke sau khi bạn điền.
`setup-check` kiểm tra cấu hình và state, không chứng minh mọi API đang phục vụ.

Các biến cũ `AI_*`, `GOOGLE_API_KEY`, `GOOGLE_LLM_API_KEY`,
`GOOGLE_EMBEDDING_API_KEY`, `GEMINI_LLM_MODEL`, `GEMINI_EMBEDDING_MODEL` và
`LLM_PROVIDER=legacy` vẫn đọc được khi chưa có biến chuẩn tương ứng. Biến mới
được ưu tiên kể cả khi để trống, để không vô tình gửi key cũ sang dịch vụ mới.

## Kết quả kiểm chứng 02/01/2027

- WSL: suite hiện có 9/9 đạt; DeepSeek chat/JSON/streaming, Gemini embedding
  query/document và Qwen rerank đều gọi thật HTTP 200 sau khi chuyển tên env.
- HTTP giả lập qua SDK/adapter: OpenAI-compatible embedding raw text/float và
  dimensions, Cohere/TEI rerank, alias và thứ tự ưu tiên key, URL container,
  schema validation và chặn trộn vector space đều đạt.
- Docker: build image `realestate-ai:production` thành công; container khởi
  động và health/OpenAPI đạt, suite 9/9 đạt. Cùng cấu hình env gọi thật DeepSeek,
  Gemini embedding và Qwen qua `host.docker.internal` đều HTTP 200. Xác nhận
  `.env`/`.env.production` không nằm trong image; container kiểm tra đã dọn.
- Index hiện có vẫn hợp lệ, 3072 chiều/contract revision 1/20 points. Không
  re-index hoặc thay model/key đang dùng. Provider mới chưa có credential thật
  chỉ được kiểm tra ở mức giao thức giả lập; chưa nghiệm thu lại RAG/Backend
  đầu-cuối hoặc benchmark chất lượng.
