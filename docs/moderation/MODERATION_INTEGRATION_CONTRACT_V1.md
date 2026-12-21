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
