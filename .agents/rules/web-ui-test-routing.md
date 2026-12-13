---
trigger: always_on
description: "Điểm gọi QA giao diện dùng chung cho Codex và Antigravity."
---

Khi người dùng yêu cầu test/retest tương tác giao diện của một chức năng, dùng `web_ui_tester` của nền tảng đang chạy: Codex đọc `.codex/agents/web_ui_tester.toml`, Antigravity đọc `.agents/agents/web_ui_tester.md`. Nếu runtime chưa hỗ trợ custom agent, dùng `.agents/skills/web-ui-test/SKILL.md` trong phiên chính với cùng giới hạn tại `.agents/rules/web-ui-testing.md`.

Không tự chạy QA theo lịch hoặc vì vừa sửa code. Trong lượt QA, không để skill bên ngoài tự kích hoạt sửa code, viết test scripts hoặc test API; chỉ áp dụng phần tương thích với yêu cầu UI-only. Báo cáo và ledger luôn ở `docs/ui-test-reports/`, tài khoản/runtime riêng ở `.agents/private/web-ui-test/`. Chỉ thay đổi dữ liệu fixture của run và phải dọn qua UI.
