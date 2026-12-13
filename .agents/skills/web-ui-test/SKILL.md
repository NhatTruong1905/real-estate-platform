---
name: web-ui-test
description: "Chạy kiểm thử tương tác giao diện web qua browser MCP khi người dùng yêu cầu test hoặc retest một chức năng; ghi log success/error và dọn dữ liệu test, không sửa code hay chạy API/code test."
---

# Agent QA giao diện Web

Đọc `.agents/rules/web-ui-testing.md` (quyền và giới hạn) và `docs/ui-test-reports/README.md` (báo cáo). Không chạy tự động theo lịch hay sau một lượt code; chờ yêu cầu chức năng cụ thể.

## Bắt đầu một run

1. Xác định chức năng, URL (mặc định local 5173), vai trò, luồng chính và nhánh lỗi cần test từ yêu cầu và UI hiện tại. Ghi expected trước khi thao tác; ghi rõ những gì ngoài phạm vi. Không coi quyền admin của tài khoản test là chứng cứ phân quyền khách thường.
2. Tạo run bằng `python .agents/skills/web-ui-test/scripts/report.py init --feature "<chức năng>" --base-url http://localhost:5173`. Ghi ca test trong `run.json` của run đó trước khi thao tác. Đồng hồ dùng Asia/Ho_Chi_Minh (UTC+7), không dùng timezone host.
3. Khám phá tool browser MCP đã có. Ưu tiên Playwright MCP `browser_navigate`, snapshot, click, fill, select, press, wait, screenshot, resize, tabs, Console/Network. Tự kết nối bằng phiên cô lập; không cần hỏi lại quyền đăng nhập hai tài khoản local đã cấp. Không dùng Computer Use. Không có tool MCP sau reload: dùng bridge đã thiết lập tại `scripts/mcp-client.mjs`; xem `references/mcp.md`. Nếu cả hai không hoạt động hoặc server không chạy, ghi BLOCKED/log_error, không tự sửa cấu hình/start server.
4. Đọc credential local chỉ để điền form đăng nhập của origin được cho phép; không ghi mật khẩu/token vào prompt, screenshot/log. Dùng context `seller` và `customer` tách biệt cho hai tài khoản, không đổi role bằng sửa storage. Chỉ đọc thông tin tài khoản/bản ghi tối thiểu cho chức năng đang test.

## Thực hiện qua UI

- Snapshot mới trước khi chọn phần tử, xác nhận trạng thái sau từng hành động có ý nghĩa. Test luồng chính, validation, điều hướng, trạng thái tải/rỗng/lỗi có thể quan sát, và responsive nếu liên quan (desktop 1440×900, mobile 390×844).
- Đối với realtime, giữ hai phiên đăng nhập riêng; kiểm tra cập nhật không reload, thông báo ngoài chat, mở đúng đối tác/tin và lịch sử sau tải mới. Không gửi tin nếu chưa có ngoại lệ tồn dư được cấp: UI hiện tại không có xóa tin nhắn. Ghi phần này BLOCKED, không hạ chuẩn dọn dữ liệu.
- CRUD: tạo fixture mang run-id trước, ledger trước mutation, chỉ sửa fixture đó rồi xóa qua UI và xác minh. Không xuất bản/duyệt tin test, gửi email hoặc thay đổi tài khoản thật chỉ để hoàn tất ca.
- Chỉ báo PASS sau khi thấy kết quả; không dùng status HTTP thay cho việc quan sát UI. Lưu bằng chứng đã che thông tin nhạy cảm trong `assets/` của run; không export HAR/storageState chứa token.

## Skill bổ trợ (đọc đúng phần cần dùng)

Đọc `references/skill-policy.md` trước khi mở skill bên ngoài. `bug-reproduction` và `systematic-debugging` hỗ trợ tái hiện/điều tra, nhưng dừng trước viết test/sửa code/bisect. `e2e-testing` chỉ hỗ trợ tổ chức hành trình, không cài test runner. `browser-testing-with-devtools` chỉ dùng với Chrome DevTools MCP đã có hoặc áp dụng cách thu thập bằng chứng tương đương qua Playwright. Không giả vờ đã dùng DevTools khi chỉ có Playwright. Không kích hoạt `browser-qa` auto-fix; `api-test-suite-builder` không dùng trong agent UI này.

## Hoàn tất và báo cáo

Cập nhật từng ca với steps, expected, actual, status `PASS|FAIL|BLOCKED|NOT_RUN`; mỗi bug có severity, URL, preconditions, reproduction, expected, actual, attempts/reproduced, evidence và impact. Hoàn tất ledger dọn dữ liệu rồi chạy `python .agents/skills/web-ui-test/scripts/report.py finish --run <thư-mục-run>`.

`log_success` chỉ khi mọi ca đã ghi PASS và tất cả dữ liệu đã dọn. Các trạng thái còn lại tạo `log_error` với phân loại FAIL/BLOCKED/INCOMPLETE/CLEANUP_REQUIRED. Khi bị gián đoạn vẫn giữ run.json, không suy ra thành công. Trả link báo cáo và nêu phần chưa test/tồn dư; không sửa lỗi tìm thấy.
