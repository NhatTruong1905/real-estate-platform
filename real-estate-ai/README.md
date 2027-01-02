# Chatbot AI — Real Estate RAG

API FastAPI trả lời câu hỏi bất động sản bằng Gemini hoặc provider OpenAI-compatible, tìm kiếm Qdrant và dữ liệu
chuẩn từ backend. Worker RabbitMQ cập nhật chỉ mục; PostgreSQL lưu trạng thái và
hỗ trợ tìm kiếm lexical. Thư mục dịch vụ trong monorepo là `real-estate-ai/`.

Đổi dịch vụ model bằng ba nhóm `LLM_*`, `EMBEDDING_*`, `RERANK_*` trong `.env`.
Xem [hướng dẫn provider, URL/key và đổi embedding an toàn](docs/MODEL_PROVIDERS.md)
và [mẫu cấu hình](.env.example). Các biến cũ vẫn được hỗ trợ.

```text
real-estate-ai/
├── README.md
├── requirements.txt
├── .env.example
├── .env                     # Bí mật cục bộ, được Git bỏ qua
├── .gitignore
├── config.yaml              # Giá trị mặc định không chứa bí mật
├── main.py                  # Entry point FastAPI
├── src/
│   ├── config.py
│   ├── pipeline.py          # Điều phối luồng RAG
│   ├── ingestion/
│   │   ├── loader.py        # Nạp dữ liệu backend
│   │   ├── worker.py
│   │   ├── broker.py
│   │   └── messaging.py
│   ├── chunking/
│   │   └── chunker.py
│   ├── embeddings/
│   │   ├── embedder.py
│   │   └── embedding_contract.py
│   ├── vectordb/
│   │   ├── vector_store.py
│   │   └── index_state.py
│   ├── retrieval/
│   │   ├── retriever.py
│   │   ├── reranker.py
│   │   ├── ranking.py
│   │   ├── context.py
│   │   ├── conversation.py
│   │   ├── criteria.py
│   │   └── filters.py
│   ├── prompts/
│   │   └── prompt_templates.py
│   ├── llm/
│   │   └── llm_client.py
│   ├── api/
│   │   ├── routes.py
│   │   └── schemas.py
│   ├── utils/
│   │   ├── helpers.py
│   │   └── output.py
│   └── cli/
│       ├── serve.py          # Launcher local / Docker
│       ├── dev.py
│       └── setup_check.py
├── tests/
│   └── test_app.py
├── deploy/
├── docs/
├── models/
├── papers/
├── Dockerfile
├── compose.yaml
├── compose.production.yaml
└── compose.postgres.yaml
```

Mỗi package trong `src/` có `__init__.py`. Nguồn dữ liệu hiện tại là backend;
`loader.py` giữ tích hợp này, chưa bổ sung bộ đọc PDF/CSV/web.

## Chạy local

Từ PowerShell trên máy dev hiện tại, chỉ cần:

```powershell
cd D:\real-estate-platform\real-estate-ai
python main.py
```

`python -m main` cũng tương đương; không dùng `python -m main.py`.
Trên Windows, launcher tự chuyển sang Ubuntu WSL và dùng Python tại
`~/.venvs/realestate-ai-dev/bin/python` (máy hiện tại đã có). Nhờ vậy dependency
chạy trong Linux thay vì DLL Windows đang bị Application Control chặn.
Không thay đổi chính sách bảo vệ Windows hoặc thay thế thư viện UUID.

Launcher đọc `.env` hiện có, chuyển địa chỉ Backend loopback sang Windows host
khi WSL dùng NAT và giữ nguyên cổng/path (AI hiện được cấu hình gọi cổng 8081).
Nếu WSL báo networking mode `mirrored`, giữ nguyên loopback. Không sửa `.env`.
Backend vẫn cần được khởi động riêng với token/profile phù hợp.

Swagger: <http://localhost:8000/docs>. Health: <http://localhost:8000/healthz>.
Nhấn **Ctrl+C** để dừng. Reload mặc định tắt; khi phát triển có thể bật:

```powershell
python main.py --reload
python main.py --port 8003
```

Nếu dùng distro/venv khác, đặt biến môi trường trong PowerShell trước khi chạy:

```powershell
$env:AI_WSL_DISTRO = "Ubuntu"
$env:AI_WSL_PYTHON = "/home/your-user/.venvs/realestate-ai-dev/bin/python"
```

`AI_WSL_BACKEND_HOST` là override tùy chọn cho IP/hostname Windows host.
Launcher chuyển tiếp các override PowerShell `HOST`, `PORT`, `AI_RELOAD`,
`PROPERTY_API_URL`, `AI_WSL_BACKEND_HOST` sang WSL; cấu hình dịch vụ/key khác
đọc từ `.env` chung trong repo. `AI_WSL_DISTRO` và `AI_WSL_PYTHON` phải đặt trong
environment PowerShell, vì việc chọn runtime xảy ra trước khi nạp `.env`.

Trên máy mới, tạo venv **trong terminal Ubuntu** một lần:

```bash
cd /mnt/d/real-estate-platform/real-estate-ai
python3 -m venv ~/.venvs/realestate-ai-dev
~/.venvs/realestate-ai-dev/bin/python -m pip install -r requirements.txt
```

Trên Linux/macOS, `python main.py` chạy trực tiếp bằng Python hiện tại.
Thiết lập venv và dependency trước:

```bash
python -m venv .venv
source .venv/bin/activate
python -m pip install -r requirements.txt
python main.py
```

Nếu chưa có `.env`, sao chép `.env.example` rồi điền cấu hình/key thật.
API chỉ khởi động khi PostgreSQL manifest và collection Qdrant đã tồn tại và
khớp embedding contract. Lệnh chạy server không tự lập chỉ mục hoặc khởi động
worker. Xem [thiết lập lần đầu](docs/SETUP_CHATBOT.md) nếu cần tạo index.
Với `LLM_PROVIDER=openai_compatible` (hoặc alias `legacy`), không chạy `gemini-smoke` vì lệnh này yêu cầu
profile Gemini; giữ collection/state đã thiết lập nếu chỉ đổi model trả lời.

API và CLI nạp `.env`. Biến môi trường được ưu tiên hơn `.env`, rồi đến
`config.yaml`, cuối cùng là mặc định trong mã. API key, token và DSN có mật khẩu
đặt trong `.env`. `config.yaml` dùng tên biến môi trường cho mặc định không bí mật.
Giữ chunk size 450 và overlap 50 để tương thích chỉ mục cũ. Đổi các thông số này
cần tạo collection và trạng thái chỉ mục riêng theo embedding contract.
Log hiện ghi ra console.

## LLM DeepSeek qua V2Router

Cấu hình `.env` hiện tại dùng DeepSeek cho cả câu trả lời và trích xuất tiêu chí:

```dotenv
LLM_PROVIDER=openai_compatible
LLM_BASE_URL=https://api.v2router.com/v1
LLM_MODEL=v2r3/deepseek-v4.1-flash-1214
LLM_API_KEY=<key riêng của V2Router>
LLM_STRUCTURED_OUTPUT_METHOD=json_mode
LLM_THINKING_ENABLED=false
```

`openai_compatible` là giao thức adapter, không phải tên model; `legacy` là alias cũ.
Model ID cần đúng với `/models` của provider/tài khoản; không thay bằng tên
Hugging Face hoặc ID của nhà cung cấp khác. `LLM_BASE_URL` là base API, không
phải URL đầy đủ `/chat/completions`. Adapter chuẩn hóa khoảng trắng/dấu slash
và nhận biết endpoint được dán nhầm, đồng thời từ chối URL sai định dạng.

`json_mode` gửi `response_format=json_object`, kèm schema tiêu chí trong system
prompt và kiểm tra kết quả bằng Pydantic. Có thể chọn `function_calling` hoặc
`json_schema` nếu provider khác hỗ trợ; mặc định adapter là `function_calling`
khi biến không được đặt. `LLM_THINKING_ENABLED=false` gửi tùy chọn tắt thinking
của DeepSeek; để trống biến này khi dùng provider không hỗ trợ tùy chọn đó.
Xem [JSON Output](https://api-docs.deepseek.com/guides/json_mode/) và
[Thinking Mode](https://api-docs.deepseek.com/guides/thinking_mode/) của DeepSeek;
khả năng thực tế qua router vẫn phải kiểm tra riêng.

Gemini hiện dùng cho embedding qua `EMBEDDING_*`, không dùng làm LLM khi
`LLM_PROVIDER=openai_compatible`. Có thể đổi embedding sang OpenAI-compatible
theo hướng dẫn provider. Qdrant/PostgreSQL hybrid
không phụ thuộc lựa chọn LLM và không cần lập lại index khi chỉ đổi LLM.

Trong Ubuntu/Linux, kiểm tra cấu hình và chạy smoke của provider đang chọn:

```bash
python -m src.cli.dev setup-check
# Gọi LLM thật ba lần, có thể sử dụng quota/phát sinh phí:
python -m src.cli.dev llm-smoke --allow-api-calls
```

Trên máy hiện tại dùng `~/.venvs/realestate-ai-dev/bin/python` trong Ubuntu.
Smoke kiểm tra chat, JSON tiêu chí (2 phòng ngủ/ngân sách 4 tỷ) và streaming;
không gọi embedding, không ghi vector hoặc manifest. `gemini-smoke` vẫn dành
riêng cho profile Gemini. Với Docker, chạy cùng command bằng
`docker compose --env-file .env.production -f compose.production.yaml run --rm api python -m src.cli.dev llm-smoke --allow-api-calls`.
Thay cấu hình xong cần restart API hoặc tạo lại container để nạp env mới.

## Hybrid search

Mặc định `CHAT_POSTGRES_LEXICAL=true`: mỗi lượt tìm tin truy vấn hai nguồn độc lập:
Gemini embedding + Qdrant tìm ngữ nghĩa và PostgreSQL full-text tìm từ khóa trên
toàn bộ các tin công khai đã đồng bộ trong `chatbot_index.parents`. Hai danh sách
được hợp theo ID và xếp hạng bằng RRF (`k=60`, trọng số hai nguồn bằng nhau).
Nhánh từ khóa có thể bổ sung tin không xuất hiện trong kết quả vector.

Truy vấn từ khóa ưu tiên từ của câu hỏi mới nhất rồi bổ sung ngữ cảnh tìm kiếm
đã có; giới hạn 24 từ duy nhất, tìm theo OR. Cả dữ liệu và câu hỏi được chuẩn hóa
chữ thường, dấu tiếng Việt (`đ` thành `d`), nên `Thảo Điền` và `thao dien` có
cùng từ khóa. Đây là PostgreSQL `ts_rank`, không phải BM25. BM25-style trên tập
ứng viên chỉ là chế độ cũ khi `CHAT_POSTGRES_LEXICAL=false` và
`CHAT_LEXICAL_FUSION=true`.

Mọi ứng viên vẫn được đối chiếu với Backend về công khai/phiên bản/nội dung;
sau đó áp bộ lọc giá, diện tích, khu vực, phòng ngủ và pháp lý trước khi chọn
ngữ cảnh. Qwen rerank là bước tùy chọn sau đó và vẫn tắt nếu
`RERANK_ENABLED=false`. Tìm theo mã tin/tham chiếu tin đi thẳng theo ID như cũ.
Hybrid không cần đổi embedding hoặc tạo lại collection Qdrant.

Trên máy local ngày 02/01/2027, Qwen đã được khởi động ở container
`realestate-ai-reranker-cpu` trên cổng 8001 do driver chưa chạy được image vLLM
CUDA 13. `.env` local đã bật rerank và timeout 60 giây; cần restart AI để nhận
cấu hình. Dừng/chạy lại bằng `docker stop realestate-ai-reranker-cpu` hoặc
`docker start realestate-ai-reranker-cpu`. Xem [cách chạy và kiểm chứng](models/README.md#local-cpu-test-runtime-02012027).

Sau khi có schema/state từ lần đồng bộ đầu tiên, tạo chỉ mục GIN bằng lệnh
riêng trong Ubuntu/Linux (không gọi LLM/embedding):

```bash
python -m src.cli.dev lexical-setup
```

Trên máy dev hiện tại, dùng Python WSL đã cài dependency:

```bash
cd /mnt/d/real-estate-platform/real-estate-ai
~/.venvs/realestate-ai-dev/bin/python -m src.cli.dev lexical-setup
```

Lệnh tạo chỉ mục `chatbot_parents_lexical_folded_idx` bằng `CONCURRENTLY`,
không sửa bản ghi hoặc vector và có thể chạy lại. Cần quyền tạo index trên
bảng state. Có thể dùng trực tiếp [SQL tương đương](deploy/postgres_lexical_index.sql)
ngoài transaction. API startup không tự chạy DDL; nếu chỉ mục chưa có, truy vấn
vẫn đúng nhưng có thể chậm khi tập dữ liệu lớn. Không có fallback im lặng khi
dịch vụ truy xuất lỗi; API giữ cách báo lỗi hiện hành.

Khởi động lại API bằng `python main.py` để nhận cấu hình local mới. Với Docker,
tạo lại container sau khi thay env/config. Muốn quay lại semantic + lexical
reranking cũ, đặt `CHAT_POSTGRES_LEXICAL=false` rồi khởi động lại; không cần xóa
index. Các endpoint, JSON và SSE v2 không đổi.

## Docker production

Docker chạy Linux trực tiếp, không dùng WSL launcher. Dockerfile gọi
`python main.py`, bind `0.0.0.0`, đọc `PORT` (mặc định 8000), tắt reload và nhận
SIGTERM qua tiến trình Python trực tiếp. Entry point ASGI `main:app` vẫn dùng
được với Uvicorn hoặc nền tảng hosting hiện có.

Trên server có Docker Engine và Compose, tạo file riêng một lần:

```bash
cp .env.example .env.production
# Điền key/token, model và URL production trong .env.production trước khi chạy.
docker compose --env-file .env.production -f compose.production.yaml build
# Sau khi đã khởi tạo schema/state theo phần thiết lập lần đầu:
docker compose --env-file .env.production -f compose.production.yaml run --rm api python -m src.cli.dev lexical-setup
docker compose --env-file .env.production -f compose.production.yaml up -d --build
docker compose --env-file .env.production -f compose.production.yaml logs --tail 80 api worker
```

`compose.production.yaml` là file **độc lập**, không ghép với `compose.yaml`.
Nó nạp `.env.production` cho cả API và worker, không ghi đè URL bằng địa chỉ
Backend Windows dev. Cần cấu hình:

- `PROPERTY_API_URL`: URL Backend truy cập được từ container, ví dụ
  `http://backend:8080/api/internal/ai` nếu cùng Docker network. Không dùng
  `localhost` để chỉ container Backend khác.
- Qdrant, PostgreSQL state, RabbitMQ và key LLM/embedding cho môi trường
  production; index phải được chuẩn bị trước. Chứng chỉ CA ngoài image phải
  được mount vào container nếu dùng đường dẫn riêng.
- `CHAT_CORS_ORIGINS`: origin Web production. Giữ `RERANK_ENABLED=false`
  nếu chưa có rerank service; khi bật, đặt `RERANK_BASE_URL` truy cập được từ container.

Compose publish `127.0.0.1:8000` để reverse proxy trên host chuyển tiếp HTTPS
vào API. Nếu proxy ở container khác, nối cùng Docker network và gọi `api:8000`.
API và worker là hai tiến trình riêng; chỉ cần API thì thêm `api` vào cuối lệnh
`up`. `restart: unless-stopped` áp dụng cho cả hai. File `.env.production` bị
Git bỏ qua và không được copy vào Docker image. Không cần bật profile `rerank`
hoặc tải model local khi rerank đang tắt.

Nếu nền tảng hosting chỉ nhận Dockerfile, build image rồi cung cấp biến môi
trường bằng secret/env của nền tảng; không đưa `.env` vào image. Có thể chạy
worker bằng cùng image với command `python -m src.ingestion.worker`.

## Các lệnh vận hành khác

Chạy các lệnh Python này trong môi trường Linux/WSL đã cài dependency:

```bash
python -m src.ingestion.worker
python -m src.ingestion.broker check
python -m src.cli.dev --help
python -m pytest --disable-plugin-autoload tests -q
docker compose --profile app up --build
```

Lệnh cũ `python -m rag.worker` chuyển thành `python -m src.ingestion.worker`;
`rag.broker` chuyển thành `src.ingestion.broker`; `rag.dev` chuyển thành
`src.cli.dev`. Cần cập nhật các lệnh này trong cấu hình triển khai bên ngoài repo
nếu đang sử dụng. Entry point `main:app` và các URL API giữ nguyên.

Kiểm thử trong `tests/` chạy offline, mock phần khởi tạo dịch vụ. Xem
[thiết lập chatbot](docs/SETUP_CHATBOT.md) và
[thiết lập toàn bộ stack](docs/SETUP_FULL_STACK.md) để cấu hình và kiểm tra tích hợp thật.
