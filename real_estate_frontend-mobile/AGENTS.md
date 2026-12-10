# Quy tắc làm việc cho `real_estate_frontend-mobile`

1. **Giai đoạn hiện tại**: Phân hệ Mobile đang chờ sau khi hoàn thiện Web. Chỉ chỉnh sửa mã nguồn trong thư mục này khi người dùng yêu cầu trực tiếp.
2. **Trước khi sửa mã**: Bắt buộc đọc [../docs/handoffs/WEB_TO_MOBILE_HANDOFF.md](../docs/handoffs/WEB_TO_MOBILE_HANDOFF.md), đồng thời đối chiếu với tệp nguồn Web và API hiện hành.
3. **Định hướng chuẩn hóa kiến trúc**:
   - Không viết thêm hàm gọi mạng mới vào `lib/mixin/api/` và không tạo thêm biến toàn cục kiểu `globalProperties` hay `userFavoriteIds`.
   - Ưu tiên đi qua `ApiClient` tập trung (`Dio` + Auth Interceptor), quản lý phiên/yêu thích qua State Controller/Notifier tập trung, và đặt model/widget dùng chung vào `lib/entities/`.
4. **Sau khi hoàn thành**: Kiểm tra bằng `flutter analyze` / build thực tế và cập nhật trạng thái mục tương ứng trong [../docs/handoffs/WEB_TO_MOBILE_HANDOFF.md](../docs/handoffs/WEB_TO_MOBILE_HANDOFF.md) sang `✅ Đã đồng bộ`.
