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

## 3. Agent kiểm thử tương tác Web (chỉ chạy theo yêu cầu)

- Khi người dùng nói “chạy test giúp tôi chức năng …”, “test giao diện …”, “retest …” hoặc gọi skill `web-ui-test`, dùng agent `web_ui_tester` của nền tảng hiện tại: [Codex](.codex/agents/web_ui_tester.toml) hoặc [Antigravity](.agents/agents/web_ui_tester.md). Nếu runtime chưa có role riêng, đọc tệp role rồi truyền các chỉ dẫn đó cho subagent thường; nếu không có delegation, thực hiện cùng quy trình trong phiên hiện tại. Không cần mở nền tảng còn lại. Không tự chạy QA chỉ vì vừa sửa code.
- Bắt buộc đọc [.agents/rules/web-ui-testing.md](.agents/rules/web-ui-testing.md) và [.agents/skills/web-ui-test/SKILL.md](.agents/skills/web-ui-test/SKILL.md). Quy tắc này giới hạn agent ở browser MCP, không Computer Use, không API test, không code test và không tự sửa lỗi.
- Chỉ ghi log/bằng chứng trong `docs/ui-test-reports/` và runtime tạm tại `.agents/private/web-ui-test/`. Tài khoản local bị Git bỏ qua. Không thay đổi tệp ứng dụng hoặc dừng/khởi động server trong lượt QA nếu người dùng chưa yêu cầu riêng.
- Mỗi lần chạy có báo cáo ngày giờ Việt Nam, ghi rõ coverage, lỗi/bằng chứng hoặc thành công và kết quả dọn dữ liệu. CRUD chỉ trên dữ liệu do run tạo, không thao tác dữ liệu thật. Xem [hướng dẫn báo cáo](docs/ui-test-reports/README.md).
