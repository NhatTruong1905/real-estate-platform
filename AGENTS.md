# Quy tắc làm việc trong Monorepo `real-estate-platform`

Dự án gồm 4 phân hệ chính:
- `real-estate-backend/` — Spring Boot REST API, Admin Thymeleaf, Outbox (Mail & RabbitMQ).
- `real-estate-ai/` — FastAPI Python RAG Chatbot (Qdrant + Postgres + Reranker).
- `real_estate_frontend-web/` — React + TypeScript + Vite.
- `real_estate_frontend-mobile/` — Flutter (Android/iOS).

## 1. Chiến lược phát triển hiện tại (`Web-First, Mobile-Deferred`)

1. **Ưu tiên hoàn thiện & chuẩn hóa `real_estate_frontend-web` trước**: Phần `real_estate_frontend-mobile` được dời sang giai đoạn sau. **Không tự ý sửa mã trong `real_estate_frontend-mobile/`** khi đang thực hiện yêu cầu của Web, Backend hoặc AI, trừ khi người dùng chỉ định rõ.
2. **Bắt buộc ghi nhận bàn giao sang Mobile sau mỗi thay đổi liên quan tới Client**:
   - Mọi lượt làm việc có chỉnh sửa `real_estate_frontend-web/`, hoặc thay đổi API / SSE / WebSocket / cấu trúc lỗi ở `real-estate-backend/` và `real-estate-ai/` có ảnh hưởng đến client, **phải cập nhật** [tài liệu bàn giao nghiệp vụ Web sang Mobile](docs/handoffs/WEB_TO_MOBILE_HANDOFF.md) trước khi kết thúc lượt trả lời.
   - Tuân thủ đầy đủ quy trình tại [.agents/rules/frontend.md](.agents/rules/frontend.md) và [.agents/rules/web-to-mobile-handoff.md](.agents/rules/web-to-mobile-handoff.md).
3. **Khi làm việc với `real_estate_frontend-mobile/` (ở giai đoạn sau)**:
   - Bắt buộc đọc [docs/handoffs/WEB_TO_MOBILE_HANDOFF.md](docs/handoffs/WEB_TO_MOBILE_HANDOFF.md) trước khi sửa mã, sau đó cập nhật trạng thái mục bàn giao sang `✅ Đã đồng bộ` khi hoàn tất và kiểm tra xong.

## 2. Bộ Rules & Skills dùng chung (`.agents/`)

Tương thích tự động cho cả **Antigravity** và **Codex**:
- **Rules luôn bật (`always_on`)**:
  - [.agents/rules/frontend.md](.agents/rules/frontend.md): Quy tắc kiểm chứng (`build`/`lint`), không tự sinh unit test ngoài yêu cầu, và chế độ đóng băng tạm thời Mobile.
  - [.agents/rules/web-to-mobile-handoff.md](.agents/rules/web-to-mobile-handoff.md): Cấu trúc 6 mục bắt buộc và trạng thái bàn giao Web → Mobile.
- **Rule kiến trúc theo ngữ cảnh (`model_decision`)**:
  - [.agents/rules/architecture-solid.md](.agents/rules/architecture-solid.md) & [docs/researchs/SOLID_ARCHITECTURE_REDESIGN.md](docs/researchs/SOLID_ARCHITECTURE_REDESIGN.md): Định hướng tách module, Feature-Sliced (`entities/` + `features/`), chuẩn lỗi `ProblemDetail` và dọn dẹp tầng hạ tầng khi scale lớn.
- **Skills chuyên dụng trong dự án**:
  - [.agents/skills/web-to-mobile-handoff/SKILL.md](.agents/skills/web-to-mobile-handoff/SKILL.md): Biểu mẫu chuẩn để ghi nhận hoặc rà soát bàn giao Web → Mobile.
  - `.agents/skills/impeccable/` & `.agents/skills/ui-ux-pro-max/`: Thiết kế, rà soát và tinh chỉnh giao diện UI/UX.
