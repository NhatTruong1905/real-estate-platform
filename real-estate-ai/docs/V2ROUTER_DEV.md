# Chatbot DeepSeek qua V2Router

Cấu hình ngày 02/01/2027. Dùng DeepSeek qua adapter OpenAI-compatible, tên provider
trong ứng dụng là `openai_compatible` (`legacy` vẫn là alias cũ). API public và SSE v2 giữ nguyên.

## Cấu hình riêng

Đặt trong `real-estate-ai/.env` đã bị Git bỏ qua:

```dotenv
LLM_PROVIDER=openai_compatible
LLM_BASE_URL=https://api.v2router.com/v1
LLM_MODEL=v2r3/deepseek-v4.1-flash-1214
LLM_API_KEY=<key riêng>
LLM_STRUCTURED_OUTPUT_METHOD=json_mode
LLM_THINKING_ENABLED=false
```

`v2r3/deepseek-v4.1-flash-1214` được giữ theo `.env` người dùng và đã xác nhận
tồn tại trong `/v1/models` của tài khoản ngày 02/01/2027. Không thay bằng ID
Hugging Face hoặc ID provider khác. Không thêm `/v1` lần nữa hoặc dùng
`/chat/completions` làm base URL. Khoảng trắng đầu chuỗi và endpoint được dán
nhầm trong `.env` đã được sửa; adapter cũng chuẩn hóa các trường hợp này.

Chat và trích xuất tiêu chí dùng chung DeepSeek. JSON mode có schema trong
system prompt và kiểm tra Pydantic; thinking tắt bằng tùy chọn DeepSeek.
Nếu đổi sang provider không hỗ trợ thinking toggle, để trống
`LLM_THINKING_ENABLED`. Gemini embedding có nhóm `EMBEDDING_*` riêng, không
cần cấu hình Gemini LLM khi chỉ dùng DeepSeek để trả lời. Xem
[hướng dẫn cấu hình model](MODEL_PROVIDERS.md) để đổi provider/URL/key/model
của cả ba tầng bằng `.env`.

## Kiểm chứng DeepSeek hiện tại

Trong Ubuntu/Linux, chạy bằng Python có dependency:

```bash
python -m src.cli.dev setup-check
# Ba request LLM thật, có thể dùng quota/phát sinh phí:
python -m src.cli.dev llm-smoke --allow-api-calls
```

Ngày 02/01/2027: setup-check đạt; cả ba request chat, structured intent JSON và
streaming đều HTTP 200. Intent smoke nhận đúng 2 phòng ngủ/ngân sách 4 tỷ.
Suite AI hiện có 9/9 đạt trong WSL. Không gọi embedding hoặc lập lại index.
Đây là kiểm chứng tầng LLM; chưa nghiệm thu toàn bộ câu trả lời RAG qua Backend.

Giữ cấu hình Gemini embedding, Qdrant, PostgreSQL state và token nguồn Backend
hiện có. Việc đổi LLM trả lời/trích xuất tiêu chí không yêu cầu re-index.
Không đặt key V2Router vào biến `VITE_*` hoặc cấu hình Mobile.

## Môi trường dev và cách chạy

Các cổng dưới đây là cấu hình phiên dev đã ghi nhận, không khẳng định mọi
service đang chạy. Cần khớp cổng và token với Backend thực tế. Tại lần kiểm tra
hybrid ngày 02/01, cổng 8081 chưa có listener và Backend 8080 trả 401 với token
AI hiện có; đổi LLM không tự giải quyết kết nối nguồn dữ liệu này.

- Web: `http://localhost:5173`.
- Backend: `http://localhost:8081`; token `property.index.service-token` phải
  khớp `PROPERTY_API_TOKEN` của AI.
- AI: `http://localhost:8000`; kiểm tra process bằng `/healthz` và API bằng `/docs`.
- Web được khởi động với `VITE_API_BASE_URL=http://localhost:8081/api` và
  `VITE_AI_BASE_URL=http://localhost:8000/api` trong environment của process.
- Backend dev được khởi động với mail worker, indexing publisher và storage
  cleanup tắt cho phiên thử này.

Windows venv hiện bị Application Control chặn DLL `uuid_utils`. Đã chuẩn bị
venv Linux riêng tại `/home/admin1/.venvs/realestate-ai-dev` trong Ubuntu WSL,
cài từ `requirements.txt`; không thay đổi chính sách bảo vệ Windows.

Lệnh local hiện tại (cập nhật 02/01/2027): mở PowerShell ở `real-estate-ai/`
và chạy `python main.py`. Launcher tự dùng venv Ubuntu bên dưới và ánh xạ
Backend loopback sang Windows host khi WSL dùng NAT. Có thể dùng
`python main.py --reload` để bật reload trong phát triển. Xem
[README](../README.md) cho Docker production và cấu hình launcher.

Nếu muốn chạy thủ công trong terminal Ubuntu:

```bash
cd /mnt/d/real-estate-platform/real-estate-ai
# WSL hiện dùng NAT: Backend Windows không nằm ở localhost của Linux.
export PROPERTY_API_URL="http://$(ip route show default | awk '{print $3}'):8081/api/internal/ai"
/home/admin1/.venvs/realestate-ai-dev/bin/python -m uvicorn main:app --host 0.0.0.0 --port 8000
```

Nếu chạy toàn bộ service trong Windows sau khi môi trường dependency được xử
lý, dùng `PROPERTY_API_URL=http://127.0.0.1:8081/api/internal/ai` như `.env`.
Không lưu địa chỉ NAT tạm thời vào cấu hình production.

Log AI: `/home/admin1/.local/state/realestate-ai-dev/api.log`.
Log Web/Backend của phiên: `%TEMP%/realestate-chatbot-dev/`.

## Lịch sử provider trước khi chuyển DeepSeek (01/01/2027)

Các kết quả trong mục này thuộc model cũ `v2fr/gpt-5.6-sol`, không phải kết quả
smoke DeepSeek ngày 02/01 ở trên.

Đã gọi chat thật thành công, HTTP 200, nhận `DEV_CONNECTION_OK`.
Các lần kiểm tra tiếp theo gặp HTTP 429 `UPSTREAM_COOLDOWN` với
`Retry-After: 30`, sau đó HTTP 503 do circuit breaker upstream đang mở.
Đây chưa phải bằng chứng structured output hoặc streaming của model đã đạt.
Khi gặp tình trạng này, chờ provider phục hồi rồi thử lại; tránh gửi liên tục.

`/healthz` trả 200 chỉ xác nhận AI process khởi động, không chứng minh provider
đang phục vụ hoặc toàn bộ truy vấn RAG đã thành công.

Kiểm chứng cuối phiên: Web `/`, Backend `/api/properties?limit=1` và AI
`/healthz` đều HTTP 200. Request thật tới `/api/chat-rag/v2/stream` nhận event
`error`, không có `done`; log AI ghi `OpenAIAPIError`. Chưa nghiệm thu trả lời
RAG, structured intent hoặc streaming thành công qua ứng dụng. Đã xác minh AI
trong WSL truy cập nguồn Backend Windows bằng token hiện có (HTTP 200).

Để quay lại Gemini LLM, đặt `LLM_PROVIDER=gemini`, đổi `LLM_BASE_URL`,
`LLM_MODEL`, `LLM_API_KEY` sang dịch vụ Gemini rồi khởi động lại AI.
Không cần thay cấu hình client hoặc index nếu giữ nguyên embedding.
