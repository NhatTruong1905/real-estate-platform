# Kiểm thử tương tác giao diện Web

Gọi bằng lời nhắn trong **Codex hoặc Antigravity**: **“Chạy test giúp tôi chức năng đăng nhập”**, **“Test tạo, sửa, xóa tin bằng dữ liệu test”**. Agent chỉ kiểm thử và báo cáo, không sửa ứng dụng. Không chạy theo lịch/ngầm.

| Nền tảng | Cách gọi tường minh | Cấu hình |
| --- | --- | --- |
| Codex | `$web-ui-test` kèm chức năng cần test | `.codex/agents/web_ui_tester.toml`, `.codex/config.toml` |
| Antigravity | `/web-ui-test` kèm chức năng cần test | `.agents/agents/web_ui_tester.md`, `.agents/mcp_config.json` |

Cả hai dùng chung skill, rules, tài khoản local, MCP bridge và bộ tạo báo cáo. Không cần cài lại sáu skill hay mở cả hai nền tảng cùng lúc. Nếu phiên chưa nhận custom agent/MCP mới, mở lại phiên trong repository; Antigravity CLI có thể dùng `/skills reload` để nạp skill. Phiên bản không hỗ trợ custom agent có thể chạy skill trong agent chính. Không tuyên bố đã test thành công chỉ vì cấu hình được nạp.

## Thư mục

```text
.codex/agents/web_ui_tester.toml         Vai trò agent
.agents/agents/web_ui_tester.md         Vai trò agent Antigravity
.agents/mcp_config.json                 MCP workspace Antigravity
.agents/rules/web-ui-testing.md         Quy tắc UI-only và dọn dữ liệu
.agents/skills/web-ui-test/             Quy trình, bridge MCP, trình tạo log
.agents/private/web-ui-test/            Credential/runtime local (Git ignore)
docs/ui-test-reports/
  YYYY-MM-DD/
    <HHMMSS>_<feature>_<id>/
      run.json                         Ca test + ledger dọn dữ liệu
      assets/                          Bằng chứng đã che dữ liệu nhạy cảm
      log_success_YYYY-MM-DD_HHMMSS.md  Hoặc log_error_...md
```

Tên file và thời gian dùng giờ Việt Nam UTC+7, có run-id tránh ghi đè khi test cùng ngày. Chưa có run chức năng thì không tạo log success giả.

## Nội dung mỗi báo cáo

- Ngày giờ bắt đầu/kết thúc, run-id, URL/môi trường, chức năng và vai trò test (không có mật khẩu).
- Danh sách ca: bước thao tác thật, kết quả mong đợi, kết quả quan sát, PASS/FAIL/BLOCKED/NOT_RUN và bằng chứng.
- Mỗi lỗi: mức độ, URL, điều kiện trước, cách tái hiện, expected/actual, số lần lỗi/số lần thử, ảnh/Console/Network đã lọc, tác động. Ghi rõ giả thuyết chưa xác minh, không gọi suy đoán là nguyên nhân đã chứng minh.
- Ledger dữ liệu test: marker, ID/URL, thao tác, kết quả dọn, cách xác minh không còn hiển thị; phân biệt xóa mềm với xóa thật. Dữ liệu thật không được sửa/xóa.
- Phần chưa kiểm tra, hạn chế công cụ/môi trường, tồn dư và việc cần người dùng xử lý.

## Quy ước kết quả

| Trạng thái | Tệp | Ý nghĩa |
| --- | --- | --- |
| PASS | `log_success_...md` | Có ca UI thực sự, tất cả PASS, không có bug mở/tồn dư |
| FAIL | `log_error_...md` | Có lỗi chức năng được quan sát |
| BLOCKED / INCOMPLETE | `log_error_...md` | Không đủ quyền/công cụ/server/phạm vi để hoàn tất; không mặc định là bug ứng dụng |
| CLEANUP_REQUIRED | `log_error_...md` | Còn dữ liệu run tạo chưa dọn được, phải ghi ID/URL |

`run.json` được tạo bằng `report.py init`, agent điền kết quả rồi dùng `report.py finish` để xuất báo cáo. Không ghi password, token, cookie hoặc auth headers vào run.json, log và ảnh. Chỉ lưu username khi thực sự cần phân biệt vai trò. Hai tài khoản được người dùng cấp có alias seller/customer; customer hiện là tài khoản admin nên không thể suy ra đã kiểm thử quyền khách thường.

Mỗi phần tử `cases` có các trường `id`, `title`, `steps` (mảng thao tác UI), `expected`, `actual`, `status` và `evidence` (đường dẫn ảnh/log đã lọc). Mỗi phần tử `test_data` có `marker`, `id`/`url` nhìn thấy trên UI, `created_by_run`, `actions`, `cleanup_status` (`PLANNED`, `CREATED`, `CLEANED` hoặc `NOT_CREATED`) và `verification`. Ghi `PLANNED` trước khi tạo; không đánh dấu `NOT_CREATED` nếu chưa xác minh thao tác thất bại không để lại bản ghi. Một lần dọn bị lỗi vẫn giữ `CREATED`, helper sẽ phân loại `CLEANUP_REQUIRED`.

Nếu UI chưa có nút xóa tin nhắn hoặc dữ liệu phụ, agent không tự gửi để rồi để lại dữ liệu. Chỉ thực hiện khi người dùng cấp ngoại lệ cụ thể cho run đó, ghi rõ ngoại lệ và tồn dư trong log_error; không dùng API/DB để dọn thay UI.
