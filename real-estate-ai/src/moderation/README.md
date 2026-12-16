# Moderation foundation

Module riêng cho kiểm duyệt, không sử dụng RAG/Qdrant/reranker hoặc lịch sử chatbot.
Đây là khung chuẩn bị, **chưa phải Agent kiểm duyệt hoàn chỉnh và chưa bật tự duyệt thực tế**.

## Chạy riêng trong giai đoạn phát triển

Từ `real-estate-ai/`, sử dụng môi trường Python hiện có:

```powershell
.venv\Scripts\python.exe -m uvicorn src.moderation.app:app --host 127.0.0.1 --port 8002 --env-file .env
```

OpenAPI: `http://127.0.0.1:8002/docs`. Cùng router cũng được đăng ký trong `main:app`;
chạy `main:app` vẫn yêu cầu cấu hình và khởi tạo chatbot hiện có.
Không cần dependencies mới ngoài `requirements.txt`.

## Đã chuẩn bị

- `schemas.py`: snapshot đầu vào, phân tích có cấu trúc và bằng chứng, định danh tác vụ/phiên bản do ứng dụng giữ.
- `rules.py`: độ dài tiêu đề/mô tả, ảnh, địa chỉ, giá cụ thể và diện tích; chuẩn hóa tiêu đề.
- `tools.py`: HTTP adapter chỉ đọc để tìm tiêu đề trùng, timeout và kiểm tra dữ liệu trả về.
- `prompts.py`: system prompt nháp, phân biệt nội dung tin với chỉ dẫn.
- `service.py`: cổng `Analyzer`, cổng title lookup, điều phối và kiểm tra trích dẫn trước khi trả kết quả.
- `router.py`: `POST /api/internal/moderation/analyze`, xác thực bằng header `X-Moderation-Service-Token`.
- `bootstrap.py`: cấu hình và HTTP client khởi tạo/đóng theo lifespan, không gọi mạng lúc import.
- Log chỉ ghi task/id/version, thời gian và loại lỗi; không ghi token/nội dung tin vào log.

## Cấu hình

| Biến | Ý nghĩa |
|---|---|
| `MODERATION_ENABLED` | Mặc định `false`; bật cờ chưa đủ để chạy phân tích khi chưa có model adapter |
| `MODERATION_GATEWAY_TOKEN` | Secret riêng Backend dùng gọi AI; bỏ trống thì endpoint trả 503 |
| `MODERATION_TITLE_LOOKUP_URL` | URL đầy đủ của endpoint Backend tìm tiêu đề; đang để trống vì endpoint chưa xây |
| `MODERATION_BACKEND_TOKEN` | Secret AI dùng gọi tool Backend, không tái sử dụng token của chatbot |
| `MODERATION_TOOL_TIMEOUT_SECONDS` | Timeout tool, mặc định 10 giây; retry bền vững thuộc worker Backend |

Không nhận URL hay SQL từ tin đăng/mô hình. Giữ endpoint nội bộ trên private network/TLS khi triển khai.

## Hợp đồng nội bộ dự thảo

Schema JSON dùng chung: [contracts/ai-moderation](../../../../contracts/ai-moderation/).
Backend cần ánh xạ DTO hiện có sang snapshot dưới đây; schema này chưa được nối vào luồng đăng tin.

```json
{
  "task_id": "moderation_123_v1",
  "listing_id": 123,
  "listing_version": 1,
  "policy_version": "moderation-v1",
  "listing": {
    "title": "Cho thuê căn hộ hai phòng ngủ",
    "description": "Căn hộ có hai phòng ngủ, nội thất đầy đủ, khu vực thuận tiện di chuyển.",
    "transaction_type": "rent",
    "property_type": "apartment",
    "price_mode": "negotiable",
    "area_m2": "80",
    "area_type": "usable",
    "address": "Địa chỉ từ dữ liệu Backend đã kiểm tra",
    "image_count": 3
  }
}
```

`image_count` do Backend tính từ ảnh đã tải lên; danh mục, địa chỉ, đơn vị và quyền sở hữu tin cũng phải được Backend xác thực.
Chuỗi `property_type` trong ví dụ chưa phải mã danh mục thật. Với giá cụ thể, gửi `price` và `price_basis`.
Schema Pydantic không thay thế toàn bộ quy tắc nghiệp vụ.

Tool title lookup gửi `listing_id`, `listing_version`, `title`, không gửi user ID do AI lựa chọn.
Backend phải kiểm tra phiên bản, xác định chủ tin từ DB và chỉ tìm trong tin của cùng người đó,
loại trừ chính tin đang duyệt; không đọc dữ liệu công khai để thay thế truy vấn này.
Endpoint dự kiến có thể là `POST /api/internal/moderation/title-duplicates` trong Spring Boot,
**chưa được hiện thực**. Response theo `TitleLookupResult`:

```json
{"listing_id":123,"listing_version":1,"matches":[]}
```

Trả tối đa 20 kết quả khớp chính xác sau chuẩn hóa; không cần tổng số để quyết định có nghi vấn.
Backend có thể trả 409 khi phiên bản cũ; worker phải kiểm tra lại phiên bản trước khi retry/áp kết quả.

## Trạng thái chưa sẵn sàng và lỗi

- Không có token cấu hình: 503 `MODERATION_NOT_CONFIGURED`; sai token: 401 `MODERATION_UNAUTHORIZED`.
- Tắt cờ: 503 `MODERATION_DISABLED`; adapter model chưa nối: 503 `AI_ANALYSIS_UNAVAILABLE`.
- Tool lỗi/sai schema: 503 `TITLE_LOOKUP_FAILED`; lỗi phân tích khác: 503 `AI_ANALYSIS_FAILED`.
- Request sai schema: 422 theo validation FastAPI. Các mã lỗi nằm trong `detail.code`.
- Không có đường xử lý giả trả "đạt" khi model/tool thiếu. Không retry bằng background task trong RAM.
- Response thành công chỉ là phân tích; không có trạng thái xuất bản cuối cùng. Backend phải đối chiếu task,
  phiên bản, bằng chứng, quyết định staff và áp chính sách trong transaction trước khi gửi email qua Outbox.

## Việc tiếp theo

1. Chốt provider/model và hiện thực `Analyzer` bằng cấu hình riêng moderation, trả `AnalysisResult`.
   Chưa tự lấy cấu hình/khởi tạo LLM của chatbot; adapter phải có timeout, giới hạn đầu ra và concurrency.
2. Rà soát file chính sách nội dung/spam; xác nhận sai số giá (10.000 VND mới là đề xuất), rồi chuyển
   các điều khoản đã chốt thành prompt/config có phiên bản. Prompt hiện tại chỉ là khung, chưa đầy đủ chính sách.
3. Xây endpoint tool Backend, bảng phiên bản/tác vụ/lịch sử, worker có lease/retry và bảo vệ quyết định staff.
4. Áp quyết định: đạt → xuất bản/email user; lỗi rõ → yêu cầu sửa/email user; khó → HUMAN_REVIEW/email staff.
5. Chuẩn bị dữ liệu đánh giá và kiểm tra các tình huống đồng thời, stale version, mail trùng trước triển khai.

Chỉ endpoint nội bộ mới được thêm. Hợp đồng chatbot, Web và Mobile hiện có chưa thay đổi;
chưa triển khai DB trạng thái mới, email, giao diện hoặc hàng đợi moderation.

Chính sách: [MODERATION_POLICY_V1.md](../../../../docs/moderation/MODERATION_POLICY_V1.md),
[CONTENT_AND_SPAM_POLICY_V1.md](../../../../docs/moderation/CONTENT_AND_SPAM_POLICY_V1.md).

## Kiểm chứng ngày 16/12/2026

- Offline smoke checks đạt: standalone lifespan/OpenAPI, token sai trả 401, model chưa nối trả 503,
  giá thỏa thuận hợp lệ, thiếu ảnh có lỗi, tool sai phiên bản hoặc trả chính tin hiện tại bị từ chối.
- Tool/model được thay bằng dữ liệu giả trong kiểm tra offline; chưa gọi model hoặc Backend thật.
- Bộ test hiện có `tests/test_app.py`: 6 đạt, 3 lỗi do Windows Application Control chặn
  DLL `uuid_utils` khi import dependency chatbot. Lần chạy mặc định còn bị plugin LangSmith
  chặn ở DLL `xxhash`; tắt plugin autoload cho phép chạy và xác định 3 lỗi trên.
- Không có thay đổi Web/Mobile hoặc trạng thái/email thực tế của tin đăng.
