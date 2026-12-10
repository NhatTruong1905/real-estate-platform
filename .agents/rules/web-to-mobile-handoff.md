---
trigger: always_on
description: "Quy trình bắt buộc ghi nhận và cập nhật tài liệu bàn giao nghiệp vụ từ Web/Backend/AI sang Flutter Mobile."
---

# Quy trình bàn giao nghiệp vụ Web sang Mobile

Mục tiêu: Đảm bảo mọi nghiệp vụ, luồng giao diện, validation và hợp đồng API làm trên Web đều được lưu vết đầy đủ vào `docs/handoffs/` để giai đoạn sau triển khai/refactor `real_estate_frontend-mobile` chính xác 100% mà không phải đọc mò lại toàn bộ mã nguồn Web.

## 1. Khi nào bắt buộc cập nhật tài liệu bàn giao?

Trước khi kết thúc **bất kỳ lượt làm việc nào** có một trong các thay đổi sau:
1. Thêm mới, chỉnh sửa hoặc refactor màn hình, luồng người dùng, validation, phân quyền, trạng thái hiển thị trong `real_estate_frontend-web/`.
2. Thay đổi hợp đồng REST API, SSE stream, WebSocket STOMP hoặc cấu trúc lỗi trong `real-estate-backend/` hoặc `real-estate-ai/` mà ứng dụng Web/Mobile sử dụng.
3. Ngay cả khi chỉnh sửa chỉ thuần bố cục/trình bày (CSS/UI polish) trên Web: vẫn ghi chú ngắn gọn tác động và nêu rõ Mobile **có cần áp dụng tương ứng hay không**.

## 2. Cấu trúc lưu trữ trong `docs/handoffs/`

- **Tệp bàn giao duy nhất**: [docs/handoffs/WEB_TO_MOBILE_HANDOFF.md](../../docs/handoffs/WEB_TO_MOBILE_HANDOFF.md).
  - Bảng **Các mục bàn giao** ở đầu tệp theo dõi trạng thái từng nghiệp vụ bằng nhãn chuẩn:
    - `⏳ Chờ Mobile`: Đã xong trên Web/Backend, chờ triển khai trên Flutter.
    - `🔄 Đang làm Mobile`: Đang chuyển đổi sang Flutter.
    - `✅ Đã đồng bộ`: Cả Web và Flutter đã khớp nghiệp vụ & kiểm tra xong.
    - `➖ Chỉ Web / Admin`: Thay đổi riêng cho Admin SSR hoặc bố cục riêng của Web, Mobile không cần làm.
- **Nguyên tắc cập nhật gọn gàng**:
  - Cập nhật trực tiếp vào mục nghiệp vụ tương ứng trong `WEB_TO_MOBILE_HANDOFF.md` (nếu nghiệp vụ đã tồn tại thì cập nhật tại chỗ, giữ lịch sử gọn gàng, không tạo mục trùng và không tách thêm tệp lẻ trong `docs/handoffs/`).

## 3. Nội dung bắt buộc cho mỗi mục bàn giao

Mỗi mục cập nhật phải trả lời ngắn gọn, đủ ý 6 điểm sau:
1. **Ngày & Phạm vi**: Ngày cập nhật (`DD/MM/YYYY`), tên nghiệp vụ, route/màn hình trên Web.
2. **Hành vi & Quy tắc nghiệp vụ**: Luồng thao tác, quyền/vai trò, chuyển đổi trạng thái, quy tắc kiểm tra dữ liệu đầu vào (validation) và xử lý ngoại lệ (`401`, `403`, `404`, `409`, timeout, hủy yêu cầu).
3. **Hợp đồng API / Dữ liệu (nếu có)**: Endpoint, method, headers/JWT, request params/body, response DTO hoặc mã lỗi.
4. **Tệp nguồn đối chiếu**: Liên kết tương đối tới các tệp Web (`real_estate_frontend-web/...`) và Backend/AI (`real-estate-backend/...`, `real-estate-ai/...`) vừa thay đổi.
5. **Việc cần làm ở Flutter (`real_estate_frontend-mobile`)**: Chỉ rõ tệp/màn hình Flutter hiện hữu bị ảnh hưởng (`lib/...`) và lưu ý kiến trúc khi làm (tái sử dụng component ở `entities/`, gọi qua `ApiClient`/`Repository`, đồng bộ state yêu thích/phiên đăng nhập).
6. **Kết quả kiểm chứng**: Ghi rõ kết quả `build`, `lint`, kiểm thử trình duyệt/API đã thực hiện và những phần chưa kiểm tra.

## 4. Quy trình khi quay lại làm Mobile (giai đoạn sau)

1. Đọc bảng tổng hợp và các mục liên quan tại `docs/handoffs/WEB_TO_MOBILE_HANDOFF.md`.
2. Đối chiếu với tệp nguồn Web và API thực tế được dẫn link trong mục bàn giao.
3. Sau khi triển khai và kiểm tra xong trên Flutter, cập nhật lại trạng thái mục đó sang `✅ Đã đồng bộ` kèm ghi chú tệp Flutter đã sửa và kết quả kiểm tra.
