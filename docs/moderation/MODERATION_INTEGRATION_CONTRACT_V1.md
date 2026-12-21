# Hợp đồng tích hợp AI moderation v1 và công việc tiếp theo

> Ngày đối chiếu mã nguồn: 21/12/2026 (giờ Việt Nam).
> Trạng thái: **Bản nháp kỹ thuật dựa trên code hiện có; chưa nghiệm thu tích hợp**.
> Tài liệu phân biệt phần đã có trong code và phần đề xuất cần triển khai. Không xác nhận dịch vụ đang chạy hoặc mô hình đã hoạt động.

Tài liệu nghiệp vụ: [chính sách moderation](MODERATION_POLICY_V1.md), [nội dung/spam](CONTENT_AND_SPAM_POLICY_V1.md), [lịch trực và HUMAN_REVIEW](../backend/STAFF_SCHEDULING_AND_MODERATION_ROUTING.md). Khi khác với nghiên cứu ban đầu, dùng phạm vi bán/cho thuê, tự duyệt tin đạt và điều phối staff theo ca trong chính sách v1 hiện hành.

## 1. Kết quả rà soát: đã làm đến đâu?

| Hạng mục | Hiện trạng trong code ngày đối chiếu |
|---|---|
| FastAPI moderation | Đã có module `src/moderation/`, schema Pydantic, router, quy tắc cố định, prompt nháp và adapter HTTP tìm tiêu đề trùng |
| Đăng ký router | Có trong `main.py`; có app độc lập `src.moderation.app:app` để phát triển không phụ thuộc khởi tạo RAG |
| Mô hình moderation | Có interface `Analyzer`; bootstrap chưa truyền analyzer nên phân tích chưa chạy được với mô hình thật |
| Tra tiêu đề trùng | FastAPI đã có adapter; Backend chưa có endpoint tương ứng trong phần code được rà soát |
| Dữ liệu Backend | Có tin, ảnh, chủ tin, danh mục, giá, diện tích; thiếu chế độ giá, cơ sở tính giá và loại diện tích rõ ràng |
| Phiên bản | Có `indexVersion` và DTO `reviewVersion`; chưa có phiên bản nội dung moderation riêng |
| Trạng thái | Enum có `PENDING`, `PUBLISHED`, `REJECTED`, `DELETED`; giá trị lưu qua `getStatus()` là chuỗi tiếng Việt |
| Tác vụ/worker moderation | Chưa có luồng tác vụ bền vững gọi FastAPI và áp dụng kết quả trong phần code được rà soát |
| Mail | Có Outbox tiếp nhận, duyệt, từ chối/yêu cầu sửa hiện tại và gửi lại; chưa đủ sự kiện cho chính sách mới |
| Staff | Đã có lịch trực/resolver theo tài liệu riêng; chưa nối luồng HUMAN_REVIEW/claim |

**Kết luận:** đã có khung AI và phần chính sách. Việc tiếp theo là hoàn thiện ánh xạ dữ liệu Backend, endpoint tra trùng và adapter mô hình; không tạo lại module moderation từ đầu.

Nguồn đã đọc:

- Backend: [PropertyEntity](../../real-estate-backend/src/main/java/com/ndnt/model/entity/PropertyEntity.java), [PropertyDTO](../../real-estate-backend/src/main/java/com/ndnt/model/dto/PropertyDTO.java), [PropertyServiceImpl](../../real-estate-backend/src/main/java/com/ndnt/services/impl/property/PropertyServiceImpl.java), [StatusProperty](../../real-estate-backend/src/main/java/com/ndnt/model/enums/StatusProperty.java).
- Hạ tầng: [PropertyMailOutbox](../../real-estate-backend/src/main/java/com/ndnt/services/impl/property/PropertyMailOutbox.java), [ApiSecurityConfig](../../real-estate-backend/src/main/java/com/ndnt/configs/ApiSecurityConfig.java), [AIPropertySourceController](../../real-estate-backend/src/main/java/com/ndnt/controllers/api/property/AIPropertySourceController.java), [AIPropertySourceServiceImpl](../../real-estate-backend/src/main/java/com/ndnt/services/impl/property/AIPropertySourceServiceImpl.java).
- AI: [schemas](../../real-estate-ai/src/moderation/schemas.py), [router](../../real-estate-ai/src/moderation/router.py), [service](../../real-estate-ai/src/moderation/service.py), [rules](../../real-estate-ai/src/moderation/rules.py), [tools](../../real-estate-ai/src/moderation/tools.py), [bootstrap](../../real-estate-ai/src/moderation/bootstrap.py), [config](../../real-estate-ai/src/moderation/config.py), [prompt](../../real-estate-ai/src/moderation/prompts.py), [app độc lập](../../real-estate-ai/src/moderation/app.py), [main](../../real-estate-ai/main.py).

## 2. Luồng tích hợp mục tiêu

1. Spring Boot tiếp nhận tin, lưu snapshot/phiên bản và tác vụ trong cùng transaction.
2. Worker Backend đọc snapshot đã lưu, gọi FastAPI; không giữ transaction DB trong lúc chờ mạng/mô hình.
3. FastAPI gọi tool chỉ đọc của Backend để tìm tiêu đề trùng, gọi analyzer, kiểm tra bằng chứng và gộp lỗi quy tắc.
4. FastAPI trả phân tích; Backend kiểm tra hợp đồng và bằng chứng, khóa/đối chiếu phiên bản hiện hành rồi mới ghi quyết định, lịch sử và Outbox trong transaction.
5. Với HUMAN_REVIEW, Backend chọn người trực, quản lý đợt điều phối/claim và gửi mail. Mô hình không chọn staff hoặc đổi trạng thái.

Hiện `ModerationService` yêu cầu analyzer ngay từ đầu, sau đó tra tiêu đề, gọi analyzer rồi mới gộp `check_rules()`. Thiếu analyzer sẽ trả lỗi; không có chế độ ngầm dùng riêng rules để coi tin đã kiểm duyệt đạt.

## 3. Ánh xạ snapshot Backend → AI

| Trường AI | Nguồn Backend | Khoảng thiếu/quy ước cần thực hiện |
|---|---|---|
| `listing_id` | `PropertyEntity.id` | Số nguyên dương |
| `listing_version` | Chưa có trường chuyên biệt | Bổ sung phiên bản nội dung/snapshot; không tự gán `indexVersion` |
| `task_id` | Chưa có tác vụ moderation | Tạo bền vững, giữ nguyên khi retry cùng tác vụ |
| `title`, `description` | Trường cùng tên | Giữ văn bản nguồn để đối chiếu quote; chốt cách xử lý null mô tả |
| `transaction_type` | `type.code` | `type` là **loại giao dịch**; cần xác minh mã danh mục thực tế trước khi ánh xạ sang `sale`/`rent`, không hardcode ID |
| `property_type` | `category.code` | `category` là **phân khúc/loại BĐS**; dùng mã ổn định thuộc danh mục |
| `price_mode` | Chưa có | Cần trường `fixed`/`negotiable`; DTO hiện yêu cầu giá số dương, chưa hỗ trợ đầy đủ giá thỏa thuận |
| `price` | `price: BigDecimal` | Nguồn index hiện gọi là VND; đề xuất truyền chuỗi thập phân để giữ chính xác, không qua float |
| `price_basis` | Chưa có | Chốt tổng giá/giá m²/kỳ thuê; không tự mặc định thuê theo tháng |
| `currency` | Nguồn index hiện dùng VND | Schema AI chỉ nhận `VND` |
| `area_m2` | `area: BigDecimal` | Nguồn index hiện gọi là m²; đề xuất chuỗi thập phân |
| `area_type` | Chưa có | Không đoán `land`/`construction`/`usable` từ một số diện tích |
| `address` | `address`, `ward`, district của ward, `city` | Xây chuỗi nhất quán từ dữ liệu đã lưu, giữ nguyên trong snapshot |
| `image_count` | Metadata ảnh qua `ImageStorageService.propertyImages()` | Đếm ảnh đã lưu sau xử lý upload/retained, không đếm số file request |
| `attributes` | `floorCount`, `bedroomCount`, `bathroomCount`, `direction` | Đề xuất khóa `floor_count`, `bedroom_count`, `bathroom_count`, `direction`; Backend kiểm tra kiểu/danh mục |
| `legal_declaration` | `legal` | DTO hiện bắt buộc và giới hạn 45 ký tự; chính sách không bổ sung trường pháp lý bắt buộc mới |

### Các điểm chặn trước khi coi hợp đồng là hoàn tất

- Chọn cách lưu `price_mode`, cơ sở giá, loại diện tích và nội dung moderation version; xác định xử lý dữ liệu cũ không biết đơn vị/kỳ. Không tự điền giá trị đoán để vượt schema.
- Schema hiện có `price_basis` nhưng chưa biểu diễn độc lập kỳ thuê và phạm vi thuê (cả căn/phòng). Nếu cần so sánh các trường hợp kết hợp, bổ sung schema trước khi áp dụng; chưa rõ thì chuyển staff.
- Schema chỉ có một `area_m2`/`area_type`; nhiều loại diện tích cần thiết kế thêm nếu sản phẩm cho nhập đồng thời.
- `PropertyDTO.reviewVersion` hiện được lấy từ `indexVersion`; kiểm tra phiên bản khi staff duyệt hiện chỉ thực hiện nếu request có trường này. Đây chưa phải cơ chế bảo vệ đầy đủ cho moderation mới.
- Giới hạn API hiện cho tiêu đề tối đa 255, mô tả chưa có annotation độ dài; policy yêu cầu 10–150 và 50–10.000 sau trim. Phân biệt validation tiếp nhận với lỗi nội dung moderation, chốt cách đếm Unicode nhất quán Java/Python/Client.
- Ngưỡng giá 10.000 VND, sai số diện tích, điều khoản tự từ chối và ánh xạ `REJECTED` cũ còn chờ chốt theo policy; không biến các đề xuất thành mặc định đã duyệt.

## 4. API phân tích hiện có trong FastAPI

### 4.1. Request

`POST /api/internal/moderation/analyze`

Headers: `Content-Type: application/json`, `X-Moderation-Service-Token: <token nội bộ>`. Không dùng JWT của người đăng, không chuyển token này xuống Web/Mobile.

| Trường | Kiểu và giới hạn schema hiện có |
|---|---|
| `task_id` | Chuỗi 1–100, chỉ chữ ASCII, số, `_`, `-` |
| `listing_id`, `listing_version` | Integer > 0 |
| `policy_version` | Literal `moderation-v1`, có mặc định |
| `listing` | Snapshot bắt buộc; các model đều `extra="forbid"` |
| `title`, `description`, `address` | String bắt buộc, max lần lượt 2.000 / 20.000 / 2.000; đây là giới hạn truyền tải, không thay ngưỡng nghiệp vụ |
| `transaction_type` | `sale` hoặc `rent` |
| `property_type` | String 1–100 |
| `price_mode` | `fixed` hoặc `negotiable` |
| `price` | Decimal hữu hạn hoặc null, mặc định null |
| `price_basis` | `total`, `per_m2`, `per_month`, `per_year`, `other` hoặc null |
| `currency` | `VND`, có mặc định |
| `area_m2`, `area_type` | Decimal hữu hạn bắt buộc; loại `land`, `construction`, `usable` |
| `image_count` | Integer 0–1.000; không phải giới hạn upload sản phẩm |
| `attributes` | Object giá trị scalar/null, mặc định `{}` |
| `legal_declaration` | String tối đa 5.000 hoặc null, mặc định null |

Ví dụ snapshot mục tiêu sau khi Backend bổ sung đủ dữ liệu (không phải DTO hiện hành gửi trực tiếp):

```json
{
  "task_id": "mod_123_v1_r1",
  "listing_id": 123,
  "listing_version": 1,
  "policy_version": "moderation-v1",
  "listing": {
    "title": "Bán nhà diện tích đất 80 m²",
    "description": "Bán nhà có diện tích đất 80 m², khu dân cư yên tĩnh, thuận tiện đi lại và xem nhà theo lịch hẹn.",
    "transaction_type": "sale",
    "property_type": "house",
    "price_mode": "fixed",
    "price": "3000000000.00",
    "price_basis": "total",
    "currency": "VND",
    "area_m2": "80.00",
    "area_type": "land",
    "address": "Địa chỉ minh họa đã chuẩn hóa từ tin",
    "image_count": 1,
    "attributes": {"bedroom_count": 2},
    "legal_declaration": null
  }
}
```

`house` chỉ minh họa, không xác nhận là mã danh mục đang có. DTO public chứa thông tin chủ tin không được chuyển nguyên vẹn cho AI.

### 4.2. Response HTTP 200

Ví dụ hợp lệ về cấu trúc cho tin không có phát hiện; chưa phải kết quả đo của mô hình:

```json
{
  "task_id": "mod_123_v1_r1",
  "listing_id": 123,
  "listing_version": 1,
  "policy_version": "moderation-v1",
  "prompt_version": "moderation-prompt-v1-draft",
  "model": "configured-model-id",
  "issues": [],
  "requires_human_review": false,
  "review_reason": null,
  "title_lookup": {"listing_id": 123, "listing_version": 1, "matches": []}
}
```

- `issues`: tối đa 100; mỗi issue có `code` thuộc allowlist trong `schemas.py`, `severity` (`low`/`medium`/`high`), `message` 1–2.000, 1–20 evidence, `suggested_action` (`request_changes`/`human_review`). Danh mục và ý nghĩa mã lỗi xem mục 4 của policy.
- Evidence có `source` (`listing`/`rule`/`title_lookup`), `field` 1–100, `quote` tối đa 20.000 hoặc null, `related_listing_id` số nguyên dương hoặc null.
- `requires_human_review=true` phải có `review_reason` không trắng. Không có trường trạng thái cuối cùng hoặc quyền xuất bản trong response.
- Analyzer chỉ trả `AnalysisResult`; service hiện chỉ chấp nhận evidence của analyzer là `source=listing`, quote có thật trong trường chuỗi đầu vào và không có related ID. Evidence số/quy tắc/tiêu đề trùng do code tạo, không để mô hình tự khai làm bằng chứng tool.
- Service tự thêm nghi vấn trùng khi tool có matches. Backend vẫn phải tự kiểm tra ID/phiên bản/task/policy, schema và bằng chứng trước khi áp kết quả; HTTP 200 không tự động đồng nghĩa được xuất bản.
- Chưa có trường `contract_version` riêng. Trước khi thay đổi phá tương thích, cần bổ sung phiên bản hợp đồng hoặc endpoint phiên bản hóa đồng bộ hai phía; không dùng `policy_version` thay cho mọi phiên bản kỹ thuật.

### 4.3. Lỗi hiện hành và xử lý mục tiêu

Lỗi chủ động của router dùng JSON `{"detail":{"code":"..."}}`, chưa phải Spring `ProblemDetail`.

| HTTP / tình huống | Mã hiện có | Hướng xử lý phía Backend cần triển khai |
|---|---|---|
| 401 | `MODERATION_UNAUTHORIZED` | Kiểm tra cấu hình token, cảnh báo vận hành; không lặp vô hạn hoặc báo lỗi nội dung cho người đăng |
| 503 | `MODERATION_NOT_CONFIGURED`, `MODERATION_DISABLED` | Không xuất bản, ghi nguyên nhân; chuyển staff theo chế độ vận hành |
| 503 | `TITLE_LOOKUP_FAILED` | Retry có giới hạn; không coi là đã kiểm tra không trùng |
| 503 | `AI_ANALYSIS_UNAVAILABLE` | Bao gồm thiếu analyzer hoặc bằng chứng analyzer không hợp lệ; ghi lỗi kỹ thuật |
| 503 | `AI_ANALYSIS_FAILED` | Lỗi ngoài các trường hợp trên, ghi lỗi kỹ thuật |
| 422 | FastAPI validation `detail` dạng danh sách | Lỗi contract/request; không coi là lỗi nội dung moderation, cần sửa mapping/schema |
| Mất kết nối/timeout | Có thể không có HTTP body | Worker tự ghi lỗi transport, retry hữu hạn rồi staff |
| 200 nhưng sai schema/ID/quote | Backend phát hiện | Không áp dụng; lưu lỗi phân tích và xử lý theo policy |

Các mã hệ thống dự kiến trong policy như `AI_TIMEOUT`/`AI_INVALID_RESULT` cần được ánh xạ ở Backend; không giả định router đã trả các mã đó. Timeout toàn bộ lượt phân tích, ngân sách gọi mô hình và cấu hình retry Backend chưa được triển khai/chốt trong phạm vi code đã đọc.

## 5. Tool tra tiêu đề trùng: adapter có, endpoint Backend cần làm

**Endpoint đề xuất:** `POST /api/internal/moderation/title-lookup`. URL thật được đặt bằng `MODERATION_TITLE_LOOKUP_URL`; hiện adapter không hardcode path này.

Header: `X-Moderation-Service-Token`, giá trị lấy từ `MODERATION_BACKEND_TOKEN` phía AI. Đề xuất dùng token riêng cho từng chiều, không tái sử dụng token index `X-AI-Service-Token`.

Request adapter hiện gửi:

```json
{"listing_id":123,"listing_version":1,"title":"Bán nhà diện tích đất 80 m²"}
```

Response adapter hiện nhận:

```json
{
  "listing_id":123,
  "listing_version":1,
  "matches":[{"listing_id":456,"title":"Bán nhà diện tích đất 80 m²"}]
}
```

Yêu cầu triển khai Backend:

- Xác thực service ở endpoint/filter: security chain hiện chỉ yêu cầu đăng nhập cho `/api/secure/**`; tiền tố `/api/internal/**` tự nó không đủ bảo vệ.
- Tìm task/snapshot đáng tin cậy theo tin và phiên bản; xác minh title đúng snapshot. Backend tự lấy chủ tin, không nhận `user_id` hoặc SQL từ mô hình.
- So khớp bằng sau gộp khoảng trắng và `casefold` tương thích `normalize_title()` Python, giữ dấu tiếng Việt; không dùng LIKE/collation mặc định để kết luận trùng chính xác.
- Loại chính tin hiện tại, chỉ cùng người đăng; phạm vi trạng thái cần chốt, đề xuất các tin chưa xóa. Trả tối đa 20 matches theo thứ tự ổn định.
- Đề xuất 401 sai token, 404 không có nguồn, 409 phiên bản/title hết hiệu lực và 422 payload sai. Đây là yêu cầu cho endpoint mới, chưa phải hành vi đã có.
- Adapter hiện gom HTTP lỗi/timeout/schema sai thành `TITLE_LOOKUP_FAILED`. Cần phân loại thêm nếu muốn worker bỏ tác vụ cũ ngay thay vì retry lỗi 409.
- Schema hiện không nhận `count`, `status` trong match hoặc trường thừa. Nếu cần theo mô tả nghiệp vụ, mở rộng đồng bộ hai phía trước khi trả.

Không dùng API nguồn index hiện có để thay tool này: nguồn index cố ý trả tombstone/không có nội dung cho tin chưa xuất bản; moderation cần snapshot tin đang chờ duyệt được phân quyền riêng.

## 6. Cấu hình và giới hạn vận hành hiện tại

| Biến môi trường AI | Hiện trạng |
|---|---|
| `MODERATION_ENABLED` | Mặc định `false` |
| `MODERATION_GATEWAY_TOKEN` | Token để Backend gọi FastAPI; thiếu thì 503 |
| `MODERATION_TITLE_LOOKUP_URL` | URL tuyệt đối của tool Backend, do vận hành cấu hình |
| `MODERATION_BACKEND_TOKEN` | Token để AI gọi tool Backend |
| `MODERATION_TOOL_TIMEOUT_SECONDS` | Mặc định 10, hợp lệ trong `(0, 60]` giây |

Chỉ bật `MODERATION_ENABLED=true` chưa đủ: bootstrap vẫn tạo `ModerationService` không có analyzer. Cần viết adapter và wiring trước. App độc lập có thể được dùng qua `uvicorn src.moderation.app:app` từ thư mục `real-estate-ai`; tài liệu này không thực hiện khởi động server.

Chưa có persistence/idempotency trong FastAPI moderation: gọi lại có thể phân tích lại. Backend phải sở hữu tác vụ, retry và áp dụng kết quả duy nhất. Timeout phía Backend không chứng minh tác vụ bên AI đã bị hủy; kết quả muộn không được ghi đè phiên bản mới/staff.

## 7. Tình huống kiểm chứng cần có khi triển khai

| Tình huống | Kết quả mong đợi |
|---|---|
| Snapshot ví dụ hợp lệ, tool không trùng, AI không có lỗi | Response 200 không phát hiện; Backend chỉ xuất bản sau khi mọi kiểm tra bắt buộc đạt |
| Mô tả ghi diện tích đất 100 m², tiêu đề ghi 80 m² | `AREA_CONFLICT`, evidence quote đúng hai trường; Backend yêu cầu sửa nếu rõ ràng, cùng loại diện tích |
| Giá cấu trúc và mô tả khác nhau | Chỉ `PRICE_CONFLICT` khi cùng cơ sở/kỳ/phạm vi và vượt ngưỡng đã chốt; chưa đủ cơ sở thì staff |
| Tool trả match 456 cùng chủ tin | Thêm `DUPLICATE_TITLE_SUSPECTED`, `requires_human_review=true`; không tự từ chối |
| Analyzer quote không tồn tại | Hiện service trả 503 `AI_ANALYSIS_UNAVAILABLE`; Backend không xuất bản |
| AI timeout/tool lỗi | Giữ chờ, retry hữu hạn; hết lượt HUMAN_REVIEW, không ghi lỗi nội dung cho người đăng |
| Task v1 trả sau khi tin đã là v2 hoặc staff đã quyết định | Bỏ kết quả cũ, lưu dấu vết; không tạo mail/quyết định mới |
| Worker dừng hoặc nhận lại cùng task | Phục hồi được; không trùng quyết định/Outbox |

Đây là kế hoạch kiểm chứng, không phải kết quả test đã chạy.

## 8. Bạn nên làm gì tiếp theo?

Thứ tự đề xuất để tiếp tục từ code đã có:

1. **Hoàn thiện dữ liệu và chốt contract:** xử lý các điểm chặn ở mục 3, xác minh mã giao dịch/danh mục thực tế, chốt ngưỡng còn mở. Cập nhật schema hiện có thay vì tạo contract cạnh tranh. Đầu ra: bảng mapping không còn trường bắt buộc phải đoán.
2. **Làm nền Backend:** migration phiên bản nội dung/snapshot/tác vụ/lịch sử và ánh xạ trạng thái tương thích dữ liệu cũ. Có thể giữ tên `PENDING` hay đổi tên sau khi xác định tác động client. Đầu ra: lưu tin và task nhất quán, chưa tự gọi AI trong request người dùng.
3. **Triển khai tool title lookup:** theo mục 5, có xác thực, đối chiếu snapshot và truy vấn cùng chủ tin. Đầu ra: `BackendTitleLookup` hiện có gọi được endpoint thật.
4. **Nối mô hình vào `Analyzer`:** chọn provider/model, structured output theo `AnalysisResult`, timeout và wiring bootstrap. Có thể phát triển bằng snapshot mẫu song song với nền Backend; chưa cho tự xuất bản. Đầu ra: app độc lập phân tích được tin và trả bằng chứng hợp lệ.
5. **Tích hợp worker và bộ quyết định:** gọi FastAPI, phân loại lỗi/retry, kiểm tra phiên bản, quyết định theo policy, ghi lịch sử/Outbox và đồng bộ nguồn tìm kiếm khi thay trạng thái. Đầu ra: luồng từ tiếp nhận đến kết quả có thể phục hồi, không xử lý trùng.
6. **Nối HUMAN_REVIEW:** resolver người trực, đợt giao việc/claim, fallback và bàn giao tin tồn; hoàn thiện email kết quả riêng cho yêu cầu sửa/từ chối. Đầu ra: ca khó không bị mất và staff có thể xử lý đúng quyền.
7. **Đánh giá trước bật tự động:** chuẩn bị 100–300 tin có nhãn và tập đánh giá riêng; đo từng nhóm lỗi, kiểm chứng các tình huống mục 7, chốt ngưỡng chất lượng và cơ chế tạm dừng. Phạm vi tự duyệt vẫn theo policy đã chốt cho tin bán/cho thuê đạt kiểm tra.

**Việc nên giao ngay ở lượt triển khai tiếp theo:** “Hoàn thiện mapping và schema moderation từ contract v1, đề xuất migration cho giá thỏa thuận/cơ sở giá/loại diện tích và phiên bản nội dung; đánh dấu rõ quyết định nghiệp vụ còn cần chốt trước khi sửa API client.”

## 9. Kiểm chứng và tác động của lần cập nhật này

- Đã đọc mã nguồn và đối chiếu thủ công schema/router/service với tài liệu nghiệp vụ; rà đường dẫn liên kết và `git diff --check` khi cập nhật.
- Chỉ bổ sung tài liệu; chưa thay đổi ứng dụng, API public, database hoặc cấu hình môi trường. Không chạy build, test, gọi mô hình hay QA trình duyệt trong lượt tài liệu này.
- Chưa xác minh danh mục trong database, hành vi runtime, chất lượng mô hình hoặc gửi email thật. Các phát biểu “đã có” ở trên chỉ xác nhận cấu trúc mã nguồn.
- Chưa phát sinh thay đổi client cần bàn giao Mobile. Khi triển khai trạng thái/validation/API tác động client, bắt buộc cập nhật [bàn giao Web → Mobile](../handoffs/WEB_TO_MOBILE_HANDOFF.md) theo rules; không sửa Flutter trong giai đoạn này.
