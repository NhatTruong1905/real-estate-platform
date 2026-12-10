# Quy tắc làm việc cho `real_estate_frontend-web`

1. Tuân thủ quy tắc gốc tại [../AGENTS.md](../AGENTS.md), [../.agents/rules/frontend.md](../.agents/rules/frontend.md) và [../.agents/rules/web-to-mobile-handoff.md](../.agents/rules/web-to-mobile-handoff.md).
2. **Kiểm chứng bắt buộc**: Không tự tạo unit test mới nếu không được yêu cầu; kiểm tra thay đổi bằng `npm run build`, `npm run lint` và thao tác trực quan khi công cụ hỗ trợ.
3. **Kiến trúc mở rộng**: Tách biệt UI và state/API (custom hooks), tuân theo hướng phụ thuộc một chiều `app -> pages/screens -> features -> entities -> shared`, không để các `features` import chéo nhau và không rẽ nhánh nghiệp vụ trong tầng HTTP lõi.
4. **Bàn giao bắt buộc cho Mobile**: Trước khi kết thúc bất kỳ lượt sửa đổi nào trên Web, phải cập nhật [../docs/handoffs/WEB_TO_MOBILE_HANDOFF.md](../docs/handoffs/WEB_TO_MOBILE_HANDOFF.md) với đầy đủ hành vi, quyền/trạng thái, validation, API contract, tệp tham chiếu và hướng dẫn ánh xạ sang Flutter. Không tự sửa mã trong `../real_estate_frontend-mobile/` trừ khi được yêu cầu rõ.
