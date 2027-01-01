# Chatbot dev qua V2Router

Cấu hình ngày 01/01/2027. Dùng adapter OpenAI-compatible hiện có, tên provider
trong ứng dụng là `legacy`. API public và SSE v2 giữ nguyên.

## Cấu hình riêng

Đặt trong `real-estate-ai/.env` đã bị Git bỏ qua:

```dotenv
LLM_PROVIDER=legacy
AI_BASE_URL=https://api.v2router.com/v1
AI_MODEL=v2fr/gpt-5.6-sol
AI_API_KEY=<key riêng>
```

`v2fr/gpt-5.6-sol` là ID trả về từ `/v1/models` của tài khoản tại thời điểm
kiểm tra; response chat nhận diện model là `gpt-5.6-sol`. Không thêm `/v1`
lần nữa hoặc dùng `/chat/completions` làm base URL.

Giữ cấu hình Gemini embedding, Qdrant, PostgreSQL state và token nguồn Backend
hiện có. Việc đổi LLM trả lời/trích xuất tiêu chí không yêu cầu re-index.
Không đặt key V2Router vào biến `VITE_*` hoặc cấu hình Mobile.

## Môi trường chạy hiện tại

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

Khi cần chạy lại AI, dừng process AI cũ trước, rồi mở terminal Ubuntu:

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

## Giới hạn của provider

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

Để quay lại Gemini, đặt `LLM_PROVIDER=gemini`, xác nhận `GEMINI_LLM_MODEL` và
key hiện có rồi khởi động lại AI. Không cần thay key hoặc cấu hình client.
