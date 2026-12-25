# Đặc tả quản lý nhân viên, lịch trực và điều phối HUMAN_REVIEW

> Tài liệu giao việc cho agent triển khai Backend Spring Boot và Admin Thymeleaf.
> Ngày: 16/12/2026, múi giờ nghiệp vụ `Asia/Ho_Chi_Minh`.
> Đây là đặc tả, chưa phải tính năng đã triển khai. Phần **Đã yêu cầu** là yêu cầu chủ dự án; phần **Đề xuất** là quy ước để rà soát khi triển khai.

## 1. Mục tiêu và phạm vi

**Đã yêu cầu:**

- Admin có khu vực riêng quản lý nhân viên và lịch làm việc.
- Click một nhân viên để phân công trong khoảng ngày từ/đến, theo hai ca trong ngày; nhân viên được làm một hoặc cả hai ca, nhiều ngày trong tuần.
- Quản lý lịch theo tuần. Tuần mới chưa được thay đổi thì lấy lịch tuần trước làm lịch tuần hiện tại.
- Có trang thời khóa biểu thể hiện thứ, ngày, giờ và tên các nhân viên trực.
- Tin AI không xử lý chắc chắn được chuyển `HUMAN_REVIEW`; email tới nhân viên đang trực để kiểm tra thủ công.

Phạm vi triển khai: `real-estate-backend/` với Admin Thymeleaf hiện có. Không sửa Flutter. Không xây hệ thống chấm công, lương hoặc theo dõi trạng thái online ở v1. Lịch được phân công là nguồn xác định trực, không phụ thuộc việc trình duyệt nhân viên đang mở.

Liên quan: [chính sách moderation](../moderation/MODERATION_POLICY_V1.md),
[chính sách nội dung/spam](../moderation/CONTENT_AND_SPAM_POLICY_V1.md).

**Thay đổi so với đề xuất cũ:** không gửi mọi ca `HUMAN_REVIEW` cho toàn bộ danh sách Gmail đang bật. Người nhận thông thường phải là nhân viên có tài khoản hoạt động và thuộc ca trực hiện hành. Hộp thư mặc định chỉ là fallback.

## 2. Nhân viên và phân quyền

Tái sử dụng tài khoản/role hiện có; agent cần đọc `UserEntity`, controller Admin và security trước khi chọn cách mở rộng. Không tạo hệ thống đăng nhập riêng.

| Vai trò | Quyền |
|---|---|
| `ROLE_ADMIN` | Xem/quản lý nhân viên, email nhận việc, trạng thái tham gia kiểm duyệt, cấu hình ca, tạo/sửa lịch, xem thời khóa biểu và điều phối lại tin |
| `ROLE_STAFF` | Truy cập Admin, xem/sửa/xử lý tin bất động sản và lịch sử tương tác đã được phân công. Đăng nhập chuyển tới danh sách tin. Dashboard, tài khoản, nhân viên, lịch trực, danh mục và phân công dành cho Admin |
| User thường | Không truy cập màn hình/lịch/dữ liệu nhân viên nội bộ |

- Menu STAFF gồm tin đăng và lịch sử liên hệ. Admin có đầy đủ menu quản trị. Backend kiểm tra quyền endpoint và phân công cho thao tác đọc/ghi trên từng tin hoặc tương tác; tài khoản trái quyền nhận 403 theo cơ chế hiện có.
- Nhân viên được phân ca phải có role staff, tài khoản đang hoạt động và được bật tham gia kiểm duyệt.
- Email nhận việc liên kết với nhân viên, có thể khác email đăng nhập. Đề xuất giữ yêu cầu Gmail từ chính sách trước, kiểm tra định dạng và lọc trùng người nhận; không yêu cầu tích hợp tài khoản Google.
- Khóa tài khoản/tắt tham gia kiểm duyệt có hiệu lực ngay với việc nhận tin mới. Không xóa lịch sử phân ca/quyết định; xử lý tin tồn theo mục 7.
- Mỗi thay đổi lưu người thao tác, thời gian và nội dung trước/sau. Không tự thu hồi quyền duyệt staff hiện có ngoài phạm vi công việc này.

## 3. Tuần và hai ca làm việc

- Tuần tính từ thứ Hai đến Chủ nhật theo giờ Việt Nam; `week_start` luôn là ngày thứ Hai.
- Có đúng hai vị trí ca cho mỗi ngày. **Đề xuất giờ ban đầu, chưa phải giờ chủ dự án đã chốt:** ca 1 `08:00–12:00`, ca 2 `13:00–17:00`.
- Admin cấu hình giờ hai ca; phải có bắt đầu < kết thúc, không trùng nhau và không qua ngày ở v1. Lưu phiên bản giờ trên lịch tuần để sửa cấu hình không làm đổi lịch sử.
- Nhận ca theo khoảng nửa mở `[bắt đầu, kết thúc)`: đúng 12:00 không còn ca 1; đúng 13:00 thuộc ca 2 theo ví dụ.
- Nhiều nhân viên có thể trực cùng ca; cùng nhân viên được trực cả hai ca. Khóa duy nhất theo tuần/ngày/ca/nhân viên để không tạo bản phân công trùng.
- Không bắt buộc thứ Bảy/Chủ nhật đều có người. Ô không có người phải được hiển thị rõ và áp dụng fallback khi có tin.
- Lưu thời điểm sự kiện bằng UTC; chuyển sang giờ Việt Nam khi xác định lịch và hiển thị. Không lấy timezone trình duyệt làm nguồn quyết định người nhận.

## 4. Luồng màn hình Admin

### 4.1. Danh sách và chi tiết nhân viên

- Danh sách có tên, tài khoản, Gmail nhận việc, trạng thái và số ca trong tuần được chọn; tìm kiếm/lọc hoạt động.
- Click tên mở chi tiết: thông tin, lịch hiện tại và form phân công.
- Form gồm ngày từ/đến (tính cả hai đầu), các thứ áp dụng, chọn ca 1/ca 2 hoặc cả hai; có thể trải qua nhiều tuần.
- Xem trước các ngày/ca sẽ thay đổi rồi lưu trong transaction. Hiển thị tổng số phân công tạo mới/bỏ qua vì đã có.
- Thêm lịch chỉ thêm các ô đã chọn; gỡ lịch là thao tác riêng có xác nhận phạm vi. Không xóa lịch nhân viên khác khi lưu một người.
- Đề xuất chỉ chỉnh lịch hiện tại/tương lai, không sửa quá khứ; chỉ sửa phần ca chưa bắt đầu. Ngoại lệ ca đang chạy cần thao tác Admin rõ ràng, ghi audit và tái điều phối tin tồn.

### 4.2. Trang thời khóa biểu

- Điều hướng tuần trước/hiện tại/tuần sau, chọn tuần theo ngày.
- Bảy cột thứ Hai → Chủ nhật, mỗi cột hiển thị ngày; hai hàng ca gồm khung giờ.
- Mỗi ô liệt kê tên nhân viên trực; click tên mở chi tiết với Admin. Đánh dấu hôm nay và ca đang diễn ra.
- Ô rỗng hiện “Chưa phân công”; tuần chưa được xác nhận hiển thị “Kế thừa từ tuần …”.
- Có chú thích nguồn lịch: Admin đã chỉnh, kế thừa hoặc tuần trống chủ động. Lịch dự kiến của tuần tương lai phải phân biệt với lịch đã lưu.
- Nút đề xuất: “Sao chép tuần trước”, “Sửa lịch”, “Để trống tuần này”. Không có thao tác quản trị dành cho staff.

## 5. Kế thừa lịch tuần trước

Phải phân biệt **không có lịch tuần** với **lịch tuần cố ý để trống**. Không dùng kiểm tra “không có dòng phân công” để tự động copy, vì sẽ khôi phục ca Admin đã chủ động bỏ.

Quy trình đề xuất:

1. Khi mở/chỉnh tuần mới hoặc khi xác định người trực, nếu tuần đã có bản lịch thì sử dụng bản đó, không ghi đè.
2. Nếu chưa có, tạo bản lịch bằng cách sao chép tuần ngay trước theo thứ và ca, dịch ngày thêm 7 ngày; giữ thông tin `source_week` và nguồn `INHERITED`.
3. Tuần bị bỏ qua nhiều tuần: giải quyết kế thừa tuần tự, có giới hạn và quy trình backfill; không chỉ tìm tuần trước rồi bỏ cuộc nếu nó chưa được sinh. Không copy từ tương lai.
4. Chỉ copy nhân viên còn đủ điều kiện. Các nhân viên bị loại được ghi audit/cảnh báo trên lịch; không gửi mail cho tài khoản đã khóa.
5. Nếu chưa có bất kỳ lịch nền nào, khởi tạo tuần trống và cảnh báo Admin. Nếu tuần trước cố ý trống thì tuần kế thừa cũng trống, không hồi sinh lịch cũ hơn.
6. Admin chỉnh tuần này không tự ghi đè tuần sau đã có lịch. Tuần sau chưa tồn tại sẽ kế thừa bản gần nhất khi cần.
7. Tác vụ đầu tuần chủ động tạo lịch; luồng đọc/điều phối cũng phải bảo đảm lịch tồn tại nếu tác vụ bị lỡ. Dùng unique `week_start` và transaction/lock để nhiều instance không tạo lịch kép.
8. Đọc lịch tương lai chỉ hiển thị bản dự kiến, không vô tình lưu mọi tuần do người dùng bấm xem. Chỉ lưu khi Admin xác nhận hoặc khi tuần bắt đầu/được dùng để điều phối.

## 6. Điều phối tin HUMAN_REVIEW

### 6.1. Chọn người nhận

1. Backend xác nhận tin/phiên bản hiện hành được chuyển `HUMAN_REVIEW` và chưa có quyết định staff.
2. Lấy thời điểm chuyển trạng thái, chuyển sang `Asia/Ho_Chi_Minh`, xác định ngày và ca đang chạy; không dùng thời điểm người đăng bắt đầu nhập tin hoặc thời điểm AI bắt đầu chạy.
3. Giải quyết lịch hiệu lực theo mục 5, chọn nhân viên được phân trong ca đó và còn đủ điều kiện.
4. **Đề xuất:** gửi tới tất cả nhân viên đủ điều kiện trong ca; họ cùng thấy hàng đợi nhưng chỉ một người được nhận xử lý. Người làm cả hai ca không nhận email trùng cho cùng đợt giao việc.
5. Lưu tin, lịch sử chuyển trạng thái, đợt điều phối, người nhận và email Outbox nhất quán. Email gửi nền; lỗi gửi không làm tin được xuất bản hoặc mất khỏi hàng đợi.

AI chỉ trả nghi vấn/bằng chứng; **Backend** quyết định lịch, người nhận và gửi mail. Không gửi toàn bộ lịch nhân viên cho mô hình và không để mô hình chọn email.

### 6.2. Email và nhận xử lý

- Email gồm mã tin, tiêu đề, phiên bản, thời gian chuyển staff, lỗi/nghi vấn, ca trực và link trang duyệt có yêu cầu đăng nhập.
- Click link không tự duyệt tin hoặc nhận việc. Backend xác thực quyền truy cập, không đặt token đăng nhập trong URL email.
- Đề xuất thao tác “Nhận xử lý” dùng cập nhật có điều kiện, đảm bảo duy nhất một staff nhận một tin/phiên bản tại một thời điểm. Staff khác thấy người đang xử lý, không ghi đè quyết định.
- Admin có thể gỡ/giao lại nếu người nhận vắng, ghi lý do. Ca hết giờ không tự hủy công việc staff đang xử lý; Admin có thể bàn giao nếu cần.
- Khi staff duyệt đạt: xuất bản và email người đăng giống tự duyệt. Yêu cầu sửa/từ chối: email người đăng; tin bị từ chối vẫn được sửa/gửi lại.

## 7. Ngoài ca, không có người trực và tin tồn

Các quy tắc dưới đây là **đề xuất vận hành**, cần được giữ rõ trong cấu hình và UI:

- Ngoài giờ hai ca, ngày không có lịch hoặc toàn bộ người trực bị khóa: giữ `HUMAN_REVIEW`, lưu đợt chưa có staff, gửi cảnh báo tới `property.mail.review-inbox`; không gửi đại trà cho nhân viên không trực.
- Nếu fallback chưa cấu hình: không làm mất tin; lưu cảnh báo, hiển thị hàng đợi chưa phân công cho Admin và cho phép retry/điều phối lại. Không đánh dấu đã thông báo thành công.
- Khi ca kế tiếp bắt đầu, worker rà tin `HUMAN_REVIEW` chưa nhận xử lý và giao/thông báo cho người trực ca mới. Đây là đợt bàn giao mới, không phải tạo quyết định moderation mới.
- Tin đã được staff nhận xử lý giữ người nhận qua đổi ca; Admin xử lý ngoại lệ nếu staff không tiếp tục được. Không tự gửi mọi tin đang xử lý cho ca sau.
- Nếu lịch/người trực thay đổi giữa ca: rà các tin còn chờ, chỉ gửi bổ sung cho người mới đủ điều kiện; không lặp email cho người cũ trong cùng đợt. Với staff đã bị khóa, thu hồi quyền xử lý và đưa tin tồn về hàng đợi giao lại.
- Email đã gửi không thu hồi được. Tại lúc nhận việc/duyệt, luôn kiểm tra lại quyền, phiên bản và quyết định hiện hành; email cũ không cấp quyền thao tác.
- Người đã hết ca không được nhận việc mới chỉ vì có email cũ. Người đã nhận việc trước khi hết ca được hoàn tất theo quyền nghiệp vụ; Admin vẫn có thể bàn giao.

## 8. Mô hình dữ liệu đề xuất

Tên bảng/class là gợi ý, phải ánh xạ chuẩn của dự án trước khi viết migration.

| Nhóm dữ liệu | Trường/ràng buộc chính |
|---|---|
| Cấu hình người kiểm duyệt | Liên kết user duy nhất, email nhận việc, enabled, audit; ưu tiên mở rộng/tái sử dụng cấu hình đã có |
| Cấu hình hai ca | Mã ca 1/2, giờ bắt đầu/kết thúc, phiên bản hiệu lực |
| `staff_schedule_week` | Unique week_start, nguồn MANUAL/INHERITED/EMPTY, source_week, timezone, phiên bản giờ ca, optimistic version, audit |
| `staff_shift_assignment` | Week, ngày, mã ca, staff_user_id; unique ngày/ca/staff; ca phải nằm trong tuần |
| Đợt điều phối kiểm duyệt | Tin, listing_version, review_round, dispatch_id, lý do NEW_REVIEW/HANDOVER/REASSIGN, thời gian, nguồn lịch, ca, trạng thái |
| Người nhận đợt điều phối | dispatch_id, staff_user_id, email snapshot, loại staff/fallback, trạng thái thông báo |
| Nhận xử lý | Tin/phiên bản/lần duyệt, staff, claimed_at, trạng thái, optimistic version; chỉ một claim đang hiệu lực |
| Audit và Mail Outbox | Người thay đổi, lịch trước/sau, quyết định, event key và lịch sử retry |

Chống trùng thông báo theo `(property_id, listing_version, review_round, dispatch_id, event_type, recipient_email)`.
`dispatch_id` phải được tạo bền vững với khóa nghiệp vụ chống trùng theo sự kiện giao việc, không sinh mới tùy ý mỗi lần retry.
Cùng tin có thể được thông báo lần nữa khi bàn giao ca: dùng đợt mới, không phá cơ chế chống trùng của một đợt.

Không dùng chỉ `(tin, phiên bản, loại mail, email)` cho mọi lần bàn giao vì sẽ chặn thông báo hợp lệ ở ca sau. Không dùng cache RAM làm nguồn lịch/claim/tác vụ duy nhất.

## 9. Gợi ý route và tổ chức mã

Route đề xuất, chưa phải API đã triển khai:

| Màn hình/thao tác | Route gợi ý |
|---|---|
| Danh sách nhân viên | `GET /admin/staff` |
| Chi tiết nhân viên | `GET /admin/staff/{id}` |
| Cập nhật thông tin nhận việc | `POST /admin/staff/{id}/moderation-profile` |
| Phân công theo khoảng ngày | `POST /admin/staff/{id}/assignments` |
| Gỡ phân công đã chọn | `POST /admin/staff/{id}/assignments/remove` |
| Thời khóa biểu tuần | `GET /admin/staff-schedule?week=YYYY-MM-DD` |
| Sao chép/xác nhận tuần | `POST /admin/staff-schedule/copy` |
| Chủ động để trống tuần | `POST /admin/staff-schedule/empty` |
| Hàng đợi staff | `GET /admin/moderation/reviews` |
| Nhận xử lý/giao lại | `POST /admin/moderation/reviews/{id}/claim` và route Admin reassign |

- Form SSR phải bảo vệ CSRF theo security hiện có. Tham số ID không được bỏ qua kiểm tra quyền đối tượng.
- Gửi optimistic version khi lưu lịch; xung đột thì yêu cầu tải lại, không âm thầm ghi đè lịch Admin khác vừa sửa.
- Invalid date/ca → validation; trái quyền → 403; đối tượng không tồn tại → 404; lịch/claim/phiên bản xung đột → 409 hoặc xử lý form tương đương. Tái sử dụng ProblemDetail/controller advice hiện có cho REST.
- Controller mỏng, tách use case lịch, truy vấn thời khóa biểu, giải quyết người trực và điều phối moderation. Theo `controllers/admin/`, `services/` interface, `services/impl/`, `repositories/`, `model/` hiện có.
- Lịch trực và điều phối nằm trong Spring Boot; FastAPI moderation không phụ thuộc lịch hoặc quyền quản trị nhân viên.

## 10. Lộ trình cho agent triển khai

1. Đọc AGENTS.md/rules và code User/security/duyệt tin/Mail Outbox. Đối chiếu trạng thái moderation và migration đang có; không tạo bản trùng.
2. Chốt giờ hai ca và các đề xuất vận hành; nếu chưa có giờ chính thức thì dùng giá trị mặc định được ghi rõ là cấu hình.
3. Làm dữ liệu nhân viên/lịch, validation và phân quyền; tiếp theo màn hình nhân viên và thời khóa biểu.
4. Làm cơ chế kế thừa có tính lặp lại an toàn, phân biệt tuần chưa tạo với tuần trống.
5. Làm resolver người trực, đợt giao việc, claim và mail Outbox; nối vào sự kiện chuyển `HUMAN_REVIEW` trong Backend khi luồng này đã có.
6. Làm fallback, bàn giao tin chưa nhận và xử lý khi khóa staff/thay lịch.
7. Kiểm tra tình huống mục 11; ghi rõ phần đã hoàn tất và phần còn chờ tích hợp AI. Không tuyên bố đã nối AI khi mới có UI lịch.

Nếu phần HUMAN_REVIEW chưa tồn tại, hoàn thiện quản lý lịch và cổng tích hợp trước; không giả lập trạng thái đã triển khai. Không tự sửa mobile. Khi thực sự đổi API/client hoặc Web, cập nhật tài liệu bàn giao theo rules. Không tự chạy agent QA trình duyệt khi chưa được yêu cầu riêng.

## 11. Tiêu chí nghiệm thu

- Admin mở nhân viên, chọn khoảng ngày và hai ca, lưu đúng các ngày đã chọn, không xóa lịch người khác.
- Một người trực cả hai ca; nhiều người trực một ca; thêm lặp không tạo dòng trùng.
- Thời khóa biểu đúng thứ/ngày/giờ/tên, thể hiện ô rỗng và nguồn kế thừa.
- Tuần mới tự kế thừa tuần trước; qua nhiều tuần không thao tác vẫn có lịch đúng. Tuần chủ động để trống không tự hồi sinh.
- Hai instance cùng tạo tuần/điều phối/nhận việc không tạo lịch, mail hoặc claim trùng.
- Staff/user không sửa hoặc đọc dữ liệu quản trị trái quyền bằng gọi route trực tiếp; form có CSRF.
- Tin chuyển HUMAN_REVIEW trong ca chỉ mail staff đang trực đủ điều kiện; người không trực không nhận.
- Đúng ranh giới ca/ngày/thứ Hai và timezone cho ra người nhận đúng; khoảng nghỉ áp dụng fallback.
- Không có staff/fallback lỗi thì tin vẫn trong hàng đợi; không được xuất bản hoặc biến mất.
- Ca mới nhận tin chưa ai claim; tin đã claim không bị tự cướp. Khóa staff hoặc đổi lịch xử lý được tin tồn.
- Hai staff bấm nhận/duyệt đồng thời chỉ có một kết quả; AI đến muộn không ghi đè staff.
- Tin phiên bản cũ/đã xóa/đã quyết định không được giao lại hoặc thao tác từ link email cũ.
- Email gửi lỗi có retry, không rollback quyết định tin; bàn giao tạo thông báo hợp lệ mà retry không gửi trùng.
- Tin đạt xuất bản/mail user; yêu cầu sửa/từ chối mail user, được gửi lại. Chỉ tin đã xuất bản hiện công khai.

## 12. Điểm còn cần xác nhận nghiệp vụ

- Giờ chính thức của ca 1 và ca 2; ngày nghỉ/lễ nếu có quy tắc khác lịch tuần.
- Gửi cho tất cả người trong ca hay chia đều từng tin: đặc tả đề xuất gửi cả ca và claim một người.
- Cho staff xem lịch chung hay chỉ lịch cá nhân; đặc tả đề xuất được xem lịch trực nội bộ cần thiết.
- SLA nhắc việc/escalation và thời gian tự thu hồi claim nếu bỏ dở: chưa đặt mặc định, Admin có thể giao lại.
- Có cho Admin sửa ca đang chạy không; nếu có cần audit và điều phối lại như các mục trên.

Các điểm này không thay đổi yêu cầu cốt lõi: quản lý ca theo tuần, kế thừa tuần trước và email HUMAN_REVIEW cho người đang trực.

## 13. Hiện trạng triển khai, cập nhật ngày 18/12/2026

### Giao diện ADMIN / STAFF cập nhật 25/12/2026

- ADMIN dùng danh sách nhân viên → hồ sơ/phân ca → xem trước tác động → xác nhận. Giao diện phân biệt tài khoản bị khóa, bật/tắt nhận việc, số ca và số ca thực sự thay đổi. Có chọn nhanh thứ, đếm ca được chọn, kiểm tra khoảng ngày tối đa 366 ngày và ít nhất một thứ/ca; Backend tiếp tục kiểm tra giờ ca, quyền, CSRF và revision.
- STAFF được GET `/admin/staff-schedule`, xem tên người trực nội bộ, nhãn Bạn và bộ lọc ca của tôi. Không được xem hồ sơ/Gmail, quản lý nhân viên hoặc thực hiện POST lịch. Đây là mở rộng quyền đọc so với giới hạn ngày 18/12; quyền xử lý tin/tương tác được giao giữ nguyên.
- Lịch 7 ngày × 2 ca hiển thị ngày/giờ Việt Nam, nguồn kế thừa, dự kiến/đã lưu, ca đang trong giờ và số ô có người đủ điều kiện. Không hiện thao tác thay thế toàn bộ tuần đã bắt đầu; thêm/gỡ ca tương lai ở hồ sơ. Màn hình nhỏ có menu cuộn, lịch cuộn ngang và cột ca cố định.
- Không có tích hợp HUMAN_REVIEW hoặc gửi email mới; thông báo tuần trống chỉ phản ánh phân công.

### Đã hiện thực

- Admin: `/admin/staff`, `/admin/staff/{id}`, form Gmail/bật-tắt nhận việc, lọc/tìm kiếm và số ca theo tuần. Tái sử dụng quản lý tài khoản hiện có để tạo/khóa tài khoản staff.
- Phân công theo khoảng ngày tối đa 366 ngày, chọn thứ và ca 1/2, xem trước rồi xác nhận thêm hoặc gỡ; gỡ chỉ tác động nhân viên được chọn.
- `/admin/staff-schedule`: thời khóa biểu 7 ngày × 2 ca, lịch dự kiến, nguồn kế thừa và cảnh báo chưa có người trực/nhân viên không còn đủ điều kiện.
- Staff được xem lịch, không được sửa hoặc truy cập quản lý nhân viên. Kiểm tra Admin ở cả route và service ghi; các form POST dùng CSRF của Spring Security/Thymeleaf.
- Snapshot giờ theo tuần; cấu hình mặc định `08:00–12:00`, `13:00–17:00`. Đổi mặc định áp dụng tuần mới, không sửa tuần đã lưu.
- Kế thừa tuần, backfill tuần tự tối đa 520 tuần; tuần rỗng chủ động không khôi phục lịch cũ. Xem tương lai không ghi lịch; scheduler đầu tuần và resolver bù lịch nếu cần.
- DB lock trên cấu hình lịch để tuần/kế thừa/thay đổi không trùng giữa các instance; preview có token revision để từ chối lưu khi dữ liệu đã đổi. Có audit trước/sau và ràng buộc unique phân công.
- Cổng tích hợp `StaffScheduleService.onDuty(Instant)` trả ngày/ca, danh sách staff đang trực đủ điều kiện và fallback khi không có người. Chủ tin/quyết định/Outbox phải được kiểm tra bởi use case moderation khi nối.
- Quy ước đã chọn cho v1: không sửa ca đã bắt đầu; sao chép/để trống toàn tuần chỉ cho tuần chưa bắt đầu. Tuần đang chạy chỉnh bằng thêm/gỡ ca tương lai ở chi tiết staff.

### Áp dụng database

Ứng dụng đang đặt `spring.jpa.hibernate.ddl-auto=none`; cần áp dụng **một** migration đúng loại DB trước khi truy cập chức năng:

- [PostgreSQL 007](../../real-estate-backend/db/migrations/007_staff_schedule_postgresql_forward.sql).
- [MySQL 007](../../real-estate-backend/db/migrations/007_staff_schedule_mysql_forward.sql).

Các script tạo bảng mới và cấu hình singleton. MySQL DDL tự commit; áp dụng migration theo quy trình của từng môi trường.

Ngày 18/12/2026 đã áp dụng migration MySQL 007 thành công vào database local `realestate_db`. Trước khi áp dụng, database thiếu cả 5 bảng lịch trực; trang quản lý nhân viên lỗi khi truy vấn `staff_schedule_config`. Cấu hình `ddl-auto=none` yêu cầu chạy migration để bổ sung schema.

### Các bảng quản lý nhân viên và ca làm

Tài khoản nhân viên lấy từ bảng `user`, lọc theo role có code `ROLE_STAFF`. Migration 007 bổ sung 5 bảng phục vụ lịch trực và thông tin nhận kiểm duyệt.

| Bảng | Vai trò |
|---|---|
| `staff_shift_assignment` | Mỗi dòng gán một nhân viên vào một ca của một ngày cụ thể. Lưu `staff_id`, `work_date`, `shift_number` và `week_id`. |
| `staff_schedule_week` | Lưu lịch tuần bắt đầu vào thứ Hai, giờ hai ca của tuần và nguồn lịch `EMPTY`, `INHERITED` hoặc `MANUAL`. Snapshot giờ giúp lịch tuần đã lưu giữ giờ cũ khi cấu hình mặc định thay đổi. |
| `staff_schedule_config` | Một dòng cấu hình có `id=1`, lưu giờ hai ca mặc định cho tuần mới cùng version/revision phục vụ kiểm soát thay đổi đồng thời. |
| `staff_moderation_profile` | Lưu Gmail nhận thông báo và trạng thái bật/tắt tham gia kiểm duyệt của từng nhân viên; `user_id` tham chiếu `user.id`. |
| `staff_schedule_audit` | Lưu người thực hiện, thời điểm, loại thao tác và chi tiết thay đổi lịch hoặc thông tin nhận việc. |

Quan hệ phân ca được lưu bằng `staff_shift_assignment.staff_id → user.id` và `staff_shift_assignment.week_id → staff_schedule_week.id`. Một nhân viên có nhiều dòng phân công; một lịch tuần có nhiều dòng phân công. Về nghiệp vụ, nhân viên và ca làm có quan hệ nhiều–nhiều, trong đó một ca cụ thể được xác định bởi `work_date` và `shift_number`.

Ví dụ, hai nhân viên cùng trực ca sáng ngày 21/12/2026 và nhân viên 8 trực thêm ca chiều được lưu như sau.

| staff_id | work_date | shift_number |
|---|---|---|
| 8 | 2026-12-21 | 1 |
| 9 | 2026-12-21 | 1 |
| 8 | 2026-12-21 | 2 |

Ràng buộc unique `(work_date, shift_number, staff_id)` ngăn gán trùng một nhân viên vào cùng ca. `shift_number` nhận giá trị 1 hoặc 2. Giờ mặc định ban đầu là 08:00–12:00 và 13:00–17:00, được sao chép vào lịch tuần khi tạo.

Số ca/tuần trên trang nhân viên được tính bằng số dòng phân công của nhân viên trong lịch tuần đang xem. Ví dụ trên có 2 ca cho nhân viên 8 và 1 ca cho nhân viên 9. Đây là số ca được phân công; dữ liệu chấm công thực tế cần một nghiệp vụ riêng.

Các bảng giao việc hiện có vẫn phục vụ đối tượng được giao và kiểm tra quyền truy cập của Staff.

| Bảng | Đối tượng phân công |
|---|---|
| `assignment_property` | Tin bất động sản do nhân viên phụ trách. |
| `assignment_user` | Khách hàng do nhân viên phụ trách. |
| `assignment_interaction` | Tương tác do nhân viên phụ trách. |

Ví dụ, lịch trực sáng thứ Hai của nhân viên A được lưu trong `staff_shift_assignment`; việc giao tin số 123 cho A được lưu trong `assignment_property`. Phân công xử lý tin có thể tiếp tục sau thời điểm kết thúc ca trực.

### Endpoint Admin quản lý và xem ca làm

Các route được xử lý bởi [StaffScheduleController](../../real-estate-backend/src/main/java/com/ndnt/controllers/admin/StaffScheduleController.java), dùng phiên đăng nhập Admin và form Thymeleaf. Các yêu cầu POST gửi CSRF token từ form.

| Method | Endpoint | Chức năng và tham số |
|---|---|---|
| GET | `/admin/staff` | Danh sách tài khoản `ROLE_STAFF`, tìm bằng `q`, lọc nhận kiểm duyệt bằng `enabled`, xem số ca theo `week`. |
| GET | `/admin/staff/{id}` | Thông tin nhận việc, form phân ca và lịch cá nhân trong `week`. |
| GET | `/admin/staff-schedule` | Thời khóa biểu 7 ngày, 2 ca trong `week`. Admin và Staff được xem. |
| POST | `/admin/staff/{id}/moderation-profile` | Lưu `email`, `enabled`, `version`; `week` giữ tuần đang xem khi quay lại chi tiết. |
| POST | `/admin/staff/{id}/assignments/preview` | Xem trước theo `from`, `to`, danh sách `days` (1–7), `shifts` (1–2), `remove`; nhận thêm `week` để giữ ngữ cảnh điều hướng. |
| POST | `/admin/staff/{id}/assignments` | Xác nhận thêm/gỡ ca với tham số của bước xem trước và token `versions`; `week` giữ tuần khi quay lại chi tiết. |
| POST | `/admin/staff-schedule/copy` | Sao chép tuần trước hoặc để trống tuần qua `week`, `version`, `empty`. |
| POST | `/admin/staff-schedule/configure` | Lưu `firstStart`, `firstEnd`, `secondStart`, `secondEnd`, `version`; `week` giữ tuần đang xem. |

Ngày nhận theo ISO `YYYY-MM-DD`, giờ theo ISO `HH:mm` hoặc `HH:mm:ss`. `week` chọn bất kỳ ngày nào trong tuần và được quy về thứ Hai. Khi bỏ `week`, các trang xem mặc định dùng tuần hiện tại theo múi giờ `Asia/Ho_Chi_Minh`. Form xác nhận phân ca cũ bỏ `week` sẽ quay về tuần chứa `from`.

Điều hướng từ danh sách sang thời khóa biểu, từ chi tiết về danh sách, quay lại từ xem trước và chuyển hướng sau khi lưu đều giữ tuần đã chọn. Redirect ghi ngày dưới dạng ISO để tránh phụ thuộc định dạng ngày theo locale. Trang chi tiết hiển thị thông báo khi nhân viên có 0 ca trong tuần.

Admin bắt đầu từ menu **Nhân viên & phân ca**, mở nhân viên, cấu hình Gmail và bật nhận kiểm duyệt, sau đó chọn ngày/thứ/ca để xem trước và xác nhận. Tài khoản phải hoạt động và bật nhận kiểm duyệt mới được thêm ca. Menu **Thời khóa biểu trực** mở lịch chung; chọn tuần hoặc chuyển tuần để xem các phân công.

Ngày/giờ sai hoặc thiếu thứ/ca trả 422, ID nhân viên không tồn tại trả 404, phiên bản dữ liệu cũ trả 409. Trang `/admin/error` nhận cả GET và POST, trả 403 để xử lý đúng yêu cầu POST bị từ chối vì quyền hoặc CSRF.

### Phần chờ luồng AI moderation

Backend hiện chỉ có trạng thái tin `PENDING`, `PUBLISHED`, `REJECTED`, `DELETED`; chưa có `HUMAN_REVIEW`, phiên bản kiểm duyệt, đợt giao việc hoặc claim. Vì vậy **chưa có gửi email HUMAN_REVIEW theo ca, hàng đợi claim, bàn giao/thu hồi claim hoặc điều phối lại tin tồn**. Không thay đổi quyền duyệt hoặc thư tiếp nhận/duyệt tin hiện có.

Agent xây luồng moderation tiếp theo cần:

1. Xây trạng thái, phiên bản và use case chuyển HUMAN_REVIEW.
2. Gọi resolver người trực từ use case; lưu đợt giao việc, người nhận và Outbox trong cùng transaction, có idempotency.
3. Xây claim, quyết định staff, fallback bền vững và worker bàn giao ở ca sau/khóa staff.
4. Kiểm tra lại phiên bản/quyền hiện hành tại thời điểm thao tác và không để AI đến muộn ghi đè staff.

Không gọi resolver trực tiếp từ mô hình để chọn người nhận hoặc gửi mail; Spring Boot sở hữu các quyết định này.

### Kết quả kiểm chứng

- Compile với Java 21/Maven wrapper: đạt.
- `StaffSchedulingIntegrationTest`: 8/8 đạt trên H2; kiểm tra persistence, hai ca/ranh giới giờ Việt Nam, kế thừa/backfill/preview, tuần trống, sao chép thay thế, loại staff tắt, xung đột lưu đồng thời, gỡ đúng người, render SSR, quyền và CSRF.
- `PropertyApprovalIntegrationTest` hiện có: 26/26 đạt. Tổng hai bộ: 34/34.
- Ngày 18/12/2026 chạy lại `StaffSchedulingIntegrationTest`: 8/8 đạt trên H2.
- MySQL local `realestate_db`: migration 007 đã tạo đủ 5 bảng; đã kiểm tra cấu hình ban đầu, khóa ngoại và unique của `staff_shift_assignment`.
- Backend compile và khởi động thành công trên cổng 8080. Đăng nhập Admin rồi gọi HTTP thực tế tới `/admin/staff`, `/admin/staff/8` và `/admin/staff-schedule`: cả ba trả 200 và render nội dung `staff-content`.
- Sau khi cập nhật controller và template, kiểm tra HTTP trên MySQL local đạt cho tìm kiếm/lọc danh sách, tuần chuẩn hóa về thứ Hai, giữ tuần trong liên kết/form và POST xem trước phân ca. Các nhánh dữ liệu sai trả 422, thiếu nhân viên trả 404 và POST thiếu CSRF trả 403. Đã sửa route trang lỗi để POST bị từ chối hiển thị 403, khắc phục phản hồi 405 trước đó.
- Chưa kiểm tra thao tác lưu phân ca trên MySQL, QA tương tác bằng browser, gửi mail thật hoặc migration trên PostgreSQL/production.
- Bàn giao Admin SSR: [WEB_TO_MOBILE_HANDOFF.md](../handoffs/WEB_TO_MOBILE_HANDOFF.md#quản-lý-nhân-viên-và-lịch-trực); không cần sửa Flutter.
