---
name: web-to-mobile-handoff
description: "Sử dụng khi cần ghi nhận, cập nhật, rà soát (audit) tài liệu bàn giao nghiệp vụ từ Web/Backend/AI sang Flutter Mobile trong docs/handoffs/, hoặc khi đọc tài liệu bàn giao để triển khai/refactor tính năng tương ứng trên real_estate_frontend-mobile."
---

# Kỹ năng Bàn giao Nghiệp vụ Web sang Mobile (`web-to-mobile-handoff`)

Skill này cung cấp quy trình và biểu mẫu chuẩn để đồng bộ nghiệp vụ giữa `real_estate_frontend-web` (cùng `real-estate-backend`, `real-estate-ai`) và `real_estate_frontend-mobile` (Flutter).

## 1. Hai chế độ vận hành

### Chế độ A — Ghi nhận bàn giao khi làm Web / Backend / AI (Mặc định hiện tại)
1. Đọc [docs/handoffs/WEB_TO_MOBILE_HANDOFF.md](../../../docs/handoffs/WEB_TO_MOBILE_HANDOFF.md) để kiểm tra xem nghiệp vụ vừa sửa đã có mục bàn giao hay chưa.
2. Sửa hoặc thêm mục trực tiếp trong `WEB_TO_MOBILE_HANDOFF.md` theo biểu mẫu mục 2 bên dưới, và cập nhật dòng tương ứng ở bảng **Các mục bàn giao** lên đầu hoặc đúng trạng thái `⏳ Chờ Mobile` (hoặc `➖ Chỉ Web / Admin` nếu không áp dụng cho Mobile). Không tách thêm tệp lẻ trong `docs/handoffs/`.
3. Không sửa mã nguồn trong `real_estate_frontend-mobile/` nếu người dùng không yêu cầu.

### Chế độ B — Triển khai trên Flutter Mobile từ tài liệu bàn giao (Giai đoạn sau)
1. Mở `docs/handoffs/WEB_TO_MOBILE_HANDOFF.md` và lọc các mục đang `⏳ Chờ Mobile` thuộc phạm vi người dùng yêu cầu.
2. Mở đối chiếu các tệp Web và Backend được dẫn link trong mục bàn giao để nắm chính xác DTO, mã lỗi và edge-cases.
3. Triển khai trên `real_estate_frontend-mobile` theo kiến trúc mở rộng:
   - Gọi mạng qua `lib/core/network/api_client.dart` + `Repository` (không thêm hàm vào `lib/mixin/api/`).
   - Tái sử dụng model/card chung tại `lib/entities/` và quản lý state qua Controller/Notifier tập trung (không tạo biến toàn cục mới).
4. Kiểm chứng bằng `flutter analyze` / build / kiểm tra luồng thực tế, sau đó cập nhật trạng thái mục bàn giao trong `WEB_TO_MOBILE_HANDOFF.md` thành `✅ Đã đồng bộ` kèm danh sách tệp Flutter đã cập nhật.

---

## 2. Biểu mẫu chuẩn cho một mục bàn giao

### A. Dòng trong bảng tổng tại `WEB_TO_MOBILE_HANDOFF.md`
```markdown
| <Tên nghiệp vụ> | `⏳ Chờ Mobile` | <Tóm tắt 1 câu về thay đổi mới nhất & link anchor tới mục bên dưới> |
```

### B. Khung nội dung chi tiết (trong `WEB_TO_MOBILE_HANDOFF.md`)
```markdown
## <Tên nghiệp vụ>

- **Cập nhật**: DD/MM/YYYY — **Trạng thái Mobile**: `⏳ Chờ Mobile`
- **Màn hình / Route Web**: `<route hoặc tên màn hình>`
- **Hành vi & Quy tắc nghiệp vụ**:
  - Luồng người dùng, phân quyền (Khách / Chủ tin / Admin) và chuyển đổi trạng thái.
  - Quy tắc validation đầu vào và cách xử lý lỗi (`401`, `403`, `404`, `409`, mất mạng, hủy thao tác).
- **Hợp đồng API / Dữ liệu**:
  - `<METHOD> <path>` (hoặc SSE/STOMP), request query/body, cấu trúc response/lỗi (`ProblemDetail`).
- **Tệp tham chiếu**:
  - Web: [Tên tệp](../../real_estate_frontend-web/src/...)
  - Backend / AI (nếu có): [Tên tệp](../../real-estate-backend/src/...)
- **Việc cần làm trên Flutter (`real_estate_frontend-mobile`)**:
  - Tệp hiện tại liên quan: `lib/...`
  - Hướng triển khai: Đưa API vào `<Feature>Repository`, state vào `<Feature>Controller`, dùng chung UI tại `entities/...` (nếu có).
- **Kết quả kiểm tra**:
  - Đã kiểm tra: `npm run build`, `npm run lint`, kịch bản trình duyệt/test cụ thể.
  - Chưa kiểm tra / Lưu ý: <ghi rõ nếu có>.
```
