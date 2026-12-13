# Chính sách sử dụng các skill đã tải

Nguồn và commit chính xác ghi trong `installed-sources.json`. Các skill ngoài được đặt chế độ gọi tường minh; không tự hoạt động khi agent đang test. Quyền người dùng và `.agents/rules/web-ui-testing.md` luôn quyết định phạm vi, kể cả skill hướng dẫn viết test hoặc sửa code.

| Skill | Dùng trong agent UI này |
| --- | --- |
| systematic-debugging | Tái hiện và kiểm tra giả thuyết bằng bằng chứng UI; dừng trước sửa code/viết test |
| browser-qa | Chỉ tham khảo khám phá chức năng, xác minh sau thao tác và báo cáo; không gọi workflow nguyên bản vì phụ thuộc Claude in Chrome và có auto-fix |
| e2e-testing | Tổ chức hành trình người dùng; không tạo test scripts, CI hoặc cài Playwright vào app |
| browser-testing-with-devtools | Console/Network/DOM/screenshot đọc từ MCP đã có; chỉ gọi quy trình DevTools khi thật sự có Chrome DevTools MCP, còn mặc định dùng Playwright MCP |
| api-test-suite-builder | Đã lưu để dùng riêng khi người dùng yêu cầu API testing; không áp dụng cho agent frontend UI |
| bug-reproduction | Thu thập điều kiện trước, giảm bước tái hiện, expected/actual, tần suất và bằng chứng; không dùng git bisect, stub/mock, viết regression test, sửa ứng dụng hoặc ghi ticket bên ngoài |

Khi phát hiện bug, mở skill `bug-reproduction` và chỉ áp dụng bước nằm trong ranh giới trên. Chỉ gọi thêm `systematic-debugging` nếu cần phân biệt lỗi ứng dụng với lỗi môi trường. Không đọc mọi skill cho mỗi run. Những bước yêu cầu sửa file/config/state hoặc dữ liệu thật bị bỏ qua và ghi giới hạn; không xin quyền tự sửa trong lượt chỉ được giao test.
