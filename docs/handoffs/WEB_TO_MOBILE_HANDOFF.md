# Bàn giao nghiệp vụ web sang mobile

> **Chế độ hiện tại**: Tập trung hoàn thiện `real_estate_frontend-web` trước (`Web-First, Mobile-Deferred`).
> Agent làm Web/Backend/AI bắt buộc cập nhật tệp bàn giao duy nhất này sau mỗi lượt có ảnh hưởng tới client theo [.agents/rules/web-to-mobile-handoff.md](../../.agents/rules/web-to-mobile-handoff.md). Agent làm Flutter đọc mục liên quan trước khi sửa mã và đổi trạng thái sang `✅ Đã đồng bộ` khi hoàn tất.

## Các mục bàn giao

| Nghiệp vụ | Trạng thái Mobile | Tóm tắt & Tài liệu chi tiết |
| --- | --- | --- |
| Đăng nhập Google & Facebook qua Clerk (Token Exchange) | `⏳ Chờ Mobile` | Backend đã tạm vô hiệu hóa `/api/auth/google` & `/api/auth/facebook` tự build và mở `POST /api/auth/clerk` đổi Clerk JWT sang JWT tự build của hệ thống; Web đã tích hợp `@clerk/react` trên `/login`, `/register`, `/sso-callback`. Xem mục [Đăng nhập Google & Facebook qua Clerk](#đăng-nhập-google--facebook-qua-clerk). |
| Quản lý khách hàng & Liên hệ | `⏳ Chờ Mobile` | Web đã nối danh sách, bộ lọc, phân trang, lịch sử và hoàn tất hỗ trợ với API seller. Xem mục [Quản lý khách hàng & Liên hệ](#quản-lý-khách-hàng--liên-hệ). |
| Tổng quan seller | `⏳ Chờ Mobile` | Tổng hợp tin đăng và lượt khách từ dữ liệu thật. Xem [Tổng quan seller](#tổng-quan-seller). |
| Quên mật khẩu qua email OTP | `⏳ Chờ Mobile` | Nhập tài khoản → gửi OTP đến email đã đăng ký → xác thực → mật khẩu mới. Xem [Quên mật khẩu qua email OTP](#quên-mật-khẩu-qua-email-otp). |
| Chat trực tiếp khách–seller & thông báo | `⏳ Chờ Mobile` | Web mở chat theo khách–tin đăng, lưu tin qua REST và nhận realtime qua queue riêng; thông báo mở đúng cuộc trò chuyện. Xem [Chat trực tiếp khách–seller](#chat-trực-tiếp-kháchseller). |
| Chatbot AI | `⏳ Chờ Mobile` | Web đã chuyển sang SSE v2, hiển thị thẻ tin và hỗ trợ tham chiếu tin. Flutter còn chờ chuyển hợp đồng API. Xem mục [Chatbot AI](#chatbot-ai). |
| Gửi lại tin bị từ chối | `⏳ Chờ Mobile` | Đã triển khai backend và web (`Lưu chỉnh sửa` tách với `Gửi lại để xét duyệt`). Xem mục [Gửi lại tin bị từ chối](#gửi-lại-tin-bị-từ-chối) bên dưới. |
| Chi tiết tin của tôi | `⏳ Chờ Mobile` | Web mở chi tiết riêng cho chủ tin (`/seller/properties/{id}`) qua `GET /api/secure/properties/{id}/mine`. Xem mục [Chi tiết tin của tôi](#chi-tiết-tin-của-tôi). |
| Liên hệ hỗ trợ | `⏳ Chờ Mobile` | Chân trang web & FAQ dùng `support@nhtr.id.vn` và số `0967 294 349`. Xem mục [Liên hệ hỗ trợ](#liên-hệ-hỗ-trợ). |
| Thứ tự danh sách tin | `⏳ Chờ Mobile` | `GET /api/secure/properties` xếp theo thời điểm sửa mới nhất; `GET /api/properties` xếp theo ID giảm dần. Flutter giữ nguyên thứ tự trả về từ API. |
| Điều hướng form duyệt Admin | `➖ Chỉ Web / Admin` | Nút **Lưu bài đăng** ở trang quản trị SSR đưa về `/admin/properties-list` khi thành công, giữ form khi lỗi `409`. Không ảnh hưởng Flutter. |
| Hiển thị menu seller khi chuyển trang | `➖ Chỉ Web / Admin` | Mục Tin nhắn dùng cùng lớp View Transition như bốn mục còn lại để tránh nháy khi chuyển trang. Xem [Hiển thị menu seller khi chuyển trang](#hiển-thị-menu-seller-khi-chuyển-trang). |

Danh sách **Tin đăng của tôi** từ `GET /api/secure/properties` trả tin theo thời gian chỉnh sửa mới nhất trước, cả khi có và không có phân trang. Tin chưa chỉnh sửa dùng ngày đăng. Nếu trùng thời điểm, ID lớn hơn đứng trước. API công khai `GET /api/properties` dùng cho trang chủ trả tin đã công khai theo ID giảm dần. Flutter có thể giữ thứ tự trả về từ hai API, kể cả khi ghép các trang.

## Đăng nhập Google & Facebook qua Clerk

- **Cập nhật**: 13/12/2026 — **Trạng thái Mobile**: `⏳ Chờ Mobile`
- **Phạm vi**: Màn hình `/login`, `/register` và route callback `/sso-callback` trên Web; luồng OAuth ở Backend (`OAuthApiController`, `ClerkOAuthProvider`, `OAuthLoginServiceImpl`). Toàn bộ hệ thống **giữ nguyên JWT tự build** (`JwtUtils` / `JwtFilter`), chỉ dùng Clerk cho bước đăng nhập Google & Facebook rồi đổi sang JWT của hệ thống.
- **Hành vi & Quy tắc nghiệp vụ**:
  - Người dùng bấm **Google** hoặc **Facebook** trên `/login` hoặc `/register` → Clerk xử lý OAuth và redirect về `/sso-callback` (dùng `<HandleSSOCallback />` của `@clerk/react` v6 kèm `signInUrl="/login"`, `signUpUrl="/register"` trên `ClerkProvider` để xử lý transfer + protect-check ngay trong app, tránh nhảy sang `accounts.dev`) → hoàn tất phiên Clerk → gọi `POST /api/auth/clerk` gửi `{ token: clerkSessionJwt }` để đổi lấy JWT tự build của Backend → lưu vào `session` → tự động gọi `clerk.signOut()` để đóng phiên Clerk tạm, tránh lệch trạng thái khi đăng xuất.
  - Ở Backend: `ClerkOAuthProvider` xác thực chữ ký `RS256` bằng JWKS (cache 10 phút, tự refresh khi gặp `kid` mới), kiểm tra `exp`, `nbf`, `iss`, sau đó gọi `GET https://api.clerk.com/v1/users/{sub}` (bằng `CLERK_SECRET_KEY`) để lấy email chính, họ tên, ảnh đại diện và nhãn nhà cung cấp (`Google`/`Facebook`).
  - `OAuthLoginServiceImpl` tìm user theo `username` trước, nếu chưa thấy sẽ đối chiếu thêm theo `email` (`findEntityByIdentifier`): nếu tài khoản đã tồn tại và đang hoạt động (`status == 1`) thì đăng nhập vào đúng tài khoản đó; nếu bị khóa (`status != 1`) trả `403`; nếu chưa có thì tự tạo user mới với `ROLE_USER` và cấp JWT tự build.
  - Ngoại lệ: token trống/sai định dạng/hết hạn/chữ ký sai/thiếu cấu hình Clerk trả `401` (`InvalidOAuthTokenException`); nếu Web chưa cấu hình `VITE_CLERK_PUBLISHABLE_KEY`, ứng dụng vẫn chạy bình thường với đăng nhập tài khoản/mật khẩu và chỉ báo lỗi tiếng Việt khi bấm nút Google/Facebook.
  - Bản sửa 13/12: chặn bấm OAuth lặp bằng ref; sau 20 giây chưa chuyển trang, hiển thị hướng dẫn kiểm tra kết nối/trình duyệt và nút tải lại. Không mở thêm yêu cầu OAuth trong lúc yêu cầu cũ còn chạy; khi SDK trả về hoặc báo lỗi, giải phóng trạng thái nút. Bộ đếm chỉ cảnh báo, không hủy yêu cầu Clerk.
  - Tinh chỉnh thông báo 13/12 theo yêu cầu: không coi SDK đang tải là lỗi; tạm khóa nút Google/Facebook đến khi sẵn sàng. Chỉ báo lỗi ngắn gọn khi đăng nhập thất bại, chưa khả dụng hoặc chờ kết nối quá lâu; không hiển thị cấu hình môi trường, thông báo thô của SDK hay hướng dẫn Brave Shields/Clerk. SDK trả về không lỗi thì không tự báo lỗi chuyển hướng. Flutter áp dụng cùng nguyên tắc thông báo dễ hiểu trong controller đăng nhập, hợp đồng API không đổi.
  - Sửa luồng quay lại đăng nhập sau đăng xuất (13/12): nút OAuth dùng `useAuth().isLoaded` để theo dõi readiness qua React, dùng khóa `submitting` của thao tác hiện tại thay cho `fetchStatus` dùng chung. Trước mỗi lần OAuth, gọi `signIn.reset()` để bỏ trạng thái của lần đăng nhập trước; nếu còn phiên Clerk thì đóng phiên bằng callback không điều hướng, sau đó mới bắt đầu SSO. Khi đổi JWT thành công, callback cũng đóng phiên Clerk mà không kích hoạt điều hướng mặc định, để giữ `returnTo` và thao tác lưu tin.
  - `/login` và `/register` lắng nghe `pageshow`; nếu trình duyệt khôi phục nguyên trang từ Back/Forward Cache (`persisted`), tải lại một lần để khởi tạo lại form/SDK. Lần tải mới không tiếp tục reload. Luồng đăng xuất username hiện có vẫn xóa JWT hệ thống và về trang chủ. Các API và phân quyền không đổi; không xóa JWT hệ thống chỉ vì bắt đầu hoặc thất bại OAuth.
  - Cấu hình Facebook OAuth development (13/12): Clerk đã chuyển sang custom credentials của ứng dụng Meta `RealEstateSystem` (App ID `919394881202868`); đã lưu và kiểm tra lại sau khi tải mới Clerk Dashboard. Meta đã lưu URI chuyển hướng `https://deep-quail-4754.clerk.accounts.dev/v1/oauth_callback`. App Secret chỉ lưu trong Clerk, không ghi vào repository/tài liệu. Ứng dụng Meta vẫn ở chế độ phát triển, chưa phát hành công khai; trang phát hành yêu cầu bổ sung chính sách quyền riêng tư và xác minh doanh nghiệp. Flutter dùng cùng kết nối Clerk nhưng cần cấu hình redirect/deep link riêng khi triển khai; không sửa Mobile trong lượt này.
  - Chuẩn bị phát hành công khai (13/12, chưa hoàn tất): người dùng xác nhận domain `https://nhtr.id.vn/`. Đã kiểm tra HTTP 200 cho trang chủ, `/privacy`, `/terms`; đã đọc chính sách thật trên trình duyệt, mục quyền người dùng có yêu cầu xóa dữ liệu và email liên hệ. Đã thêm nền tảng Website với Site URL `https://nhtr.id.vn/` để sửa lỗi domain không khớp (trước đó chỉ có Android); Meta báo "Đã lưu thay đổi". Kiểm tra sau khi tải lại: hết lỗi miền, domain `nhtr.id.vn`, privacy `/privacy`, terms `/terms`, URL hướng dẫn xóa dữ liệu `/privacy#section-5` và hạng mục `Doanh nghiệp và Trang` được giữ lại. Trang phát hành hiện còn yêu cầu xác minh doanh nghiệp, nút Đăng vẫn disabled. Đã mở hộp thoại "Xác minh doanh nghiệp cho RealEstateSystem"; Meta yêu cầu kết nối Business Suite và hiện nút "Tạo tài khoản mới", cần người dùng cung cấp thông tin chủ sở hữu/xác minh. Chưa tạo Clerk Production, chưa đổi khóa hoặc môi trường đang chạy, chưa phát hành ứng dụng Meta.
  - Biểu tượng Meta đã lưu cùng thông tin ứng dụng: [nhathat-meta-app-icon.png](../integrations/assets/nhathat-meta-app-icon.png), PNG 1024×1024 xuất từ [favicon.svg](../../real_estate_frontend-web/public/favicon.svg), giữ nguyên thiết kế. Người dùng đã chọn file trong hộp thoại native; sau khi lưu đã quan sát biểu tượng Nhà Thật trên thanh chọn ứng dụng Meta. Asset này dùng cho Dashboard Meta, không thay đổi UI hay mã Flutter. Lượt sửa lỗi miền chỉ cập nhật Dashboard/tài liệu; không chạy lại build/lint vì không sửa mã ứng dụng.
  - Callback dùng chung một Promise đổi token cho các lần effect chạy lại (React StrictMode hoặc cập nhật phiên Clerk); effect hiện hành nhận kết quả và điều hướng, tránh cờ `exchanged` chặn lần effect mới trong khi lần cũ đã bị cleanup. Không hiện lỗi mất phiên trong lúc chủ động đóng phiên Clerk sau khi đổi token.
  - Hai endpoint cũ `POST /api/auth/google` và `POST /api/auth/facebook` cùng `GoogleOAuthProvider`, `FacebookOAuthProvider` đã được **comment lại** theo yêu cầu.
- **Hợp đồng API / Dữ liệu**:
  - Endpoint: `POST /api/auth/clerk` (công khai, không yêu cầu JWT hệ thống).
  - Request body: `{ "token": "<clerk-session-jwt>" }`.
  - Response `200 OK`: `{ "status": "SUCCESS", "message": "Đăng nhập Google thành công" | "Đăng nhập Facebook thành công" | "Đăng nhập thành công", "token": "<custom-jwt>", "user": UserDTO }`.
  - Biến môi trường Backend: `CLERK_JWKS_URL`, `CLERK_ISSUER`, `CLERK_SECRET_KEY`; Web: `VITE_CLERK_PUBLISHABLE_KEY`.
- **Tệp tham chiếu**:
  - Backend: [OAuthApiController.java](../../real-estate-backend/src/main/java/com/ndnt/controllers/api/auth/OAuthApiController.java), [ClerkOAuthProvider.java](../../real-estate-backend/src/main/java/com/ndnt/services/impl/auth/ClerkOAuthProvider.java), [OAuthLoginServiceImpl.java](../../real-estate-backend/src/main/java/com/ndnt/services/impl/auth/OAuthLoginServiceImpl.java), [GoogleOAuthProvider.java](../../real-estate-backend/src/main/java/com/ndnt/services/impl/auth/GoogleOAuthProvider.java) (commented), [FacebookOAuthProvider.java](../../real-estate-backend/src/main/java/com/ndnt/services/impl/auth/FacebookOAuthProvider.java) (commented), [application.properties](../../real-estate-backend/src/main/resources/application.properties).
  - Web: [clerk.ts](../../real_estate_frontend-web/src/config/clerk.ts), [authApi.ts](../../real_estate_frontend-web/src/services/api/auth/authApi.ts), [ClerkSocialButtons.tsx](../../real_estate_frontend-web/src/components/auth/ClerkSocialButtons.tsx), [ClerkSsoCallbackScreen.tsx](../../real_estate_frontend-web/src/screens/auth/ClerkSsoCallbackScreen.tsx), [AuthScreen.tsx](../../real_estate_frontend-web/src/screens/auth/AuthScreen.tsx), [main.tsx](../../real_estate_frontend-web/src/main.tsx), [App.tsx](../../real_estate_frontend-web/src/App.tsx), [auth-seller.css](../../real_estate_frontend-web/src/styles/auth-seller.css).
- **Việc cần thực hiện ở Flutter (`real_estate_frontend-mobile` — giai đoạn sau)**:
  - Thay luồng gọi `/api/auth/google` và `/api/auth/facebook` hiện có (trong `lib/mixin/api/` hoặc màn hình đăng nhập) sang `AuthRepository` dùng Clerk SDK Flutter (`clerk_flutter`) để lấy Clerk session token, gửi lên `POST /api/auth/clerk` qua `ApiClient`, lưu JWT hệ thống và đóng phiên Clerk tạm sau khi đổi token thành công.
  - Controller màn hình đăng nhập cần chặn thao tác lặp và báo chờ lâu; Repository giữ một tác vụ đổi token đang chạy để không gọi API hai lần khi vòng đời UI thay đổi. Cơ chế StrictMode chỉ áp dụng cho React; Flutter cần bảo đảm controller còn hoạt động khi điều hướng. Chưa sửa mã Mobile trong lượt này.
  - Khi triển khai chuyển phương thức đăng nhập trên Flutter, khởi tạo lại attempt OAuth cũ trước khi bắt đầu và điều phối việc đóng phiên tạm/điều hướng trong AuthRepository + controller. Xử lý `pageshow`/Back-Forward Cache là riêng Web, không chép sang Flutter.
- **Kết quả kiểm tra**:
  - Đã kiểm tra: Backend `mvn test` đạt **294/294 tests pass** (0 fail, 0 error, 2 skipped); Web `npm run lint` (0 lỗi, 0 cảnh báo ở các tệp mới/sửa) và `npm run build` (`tsc -b && vite build`) thành công.
  - Kiểm tra 13/12: `npm run build` thành công (cảnh báo bundle lớn hơn 500 kB). `npm run lint` chưa chạy được vì Windows Application Control chặn `@oxlint/binding-win32-x64-msvc`; chưa xác nhận bản sửa vượt qua lint.
  - Kiểm tra lại sau tinh chỉnh thông báo cùng ngày: `npm run build` và `npm run lint` thành công; lint còn một cảnh báo sẵn có ở `PostPropertyScreen.tsx:23`, không còn cảnh báo ở hai tệp auth sửa trong lượt này. Chưa kiểm tra lại thao tác trình duyệt cho thay đổi thông báo.
  - Kiểm tra bản sửa chuyển phương thức đăng nhập cùng ngày: `npm run build` và `npm run lint` thành công, vẫn chỉ cảnh báo bundle lớn và cảnh báo có sẵn ở `PostPropertyScreen.tsx:23`. Trên Brave đã quan sát trang `/login`, nút OAuth, và Console có sự kiện Vite WebSocket bị đóng khi trang vào Back-Forward Cache; đây là dấu hiệu vòng đời trang, chưa chứng minh là nguyên nhân duy nhất. Sau sửa đã mở lại giao diện qua HMR, lần click tiếp bị công cụ chặn do phát hiện user input. Chưa kiểm chứng end-to-end chuỗi username → đăng xuất → Google/Facebook hoặc nhánh reload `pageshow`; chưa dùng tài khoản thật để hoàn tất OAuth. Không khởi chạy thêm frontend nền trong lượt này.
  - Cấu hình public `/v1/environment` của Clerk xác nhận Google và Facebook đều enabled/authenticatable; frontend dùng development instance. Trước khi sửa, đã thao tác trên Chrome từ `http://127.0.0.1:5173/login` và quan sát Google chuyển tới màn hình chọn tài khoản. Sau sửa đã mở lại giao diện login qua HMR; thao tác tiếp bị gián đoạn bởi thay đổi focus/input của cửa sổ.
  - Kiểm tra cấu hình Facebook 13/12: thao tác từ `http://localhost:5173/login` đã chuyển tới Facebook, nhận đúng tên `RealEstateSystem`, hiện màn hình "Bạn từng đăng nhập vào RealEstateSystem bằng Facebook" và nút "Tiếp tục dưới tên Trường"; lỗi "Ứng dụng không hoạt động" không xuất hiện trong lần thử này. Để người dùng tự hoàn tất bước tiếp tục. Lượt cấu hình này chỉ thay đổi Dashboard và tài liệu, không sửa mã và không chạy thêm frontend nền; build/lint nêu trên thuộc bản sửa mã trước.
  - Chưa kiểm tra: hoàn tất OAuth bằng tài khoản thật, callback đổi JWT với Backend, đăng nhập bằng tài khoản Facebook không có vai trò trên ứng dụng development, nhánh chờ 20 giây và kiểm chứng runtime StrictMode sau sửa. Không kết luận Brave Shields là nguyên nhân khi chưa có log lỗi của trình duyệt bị đứng. Hợp đồng API giữ nguyên; kết quả Backend nêu trên thuộc lượt kiểm tra trước.

## Quản lý khách hàng & Liên hệ

- **Cập nhật**: 13/12/2026 — **Trạng thái Mobile**: `⏳ Chờ Mobile`
- **Phạm vi**: Web `/seller/customers`; dùng API customer hiện có, không sửa Backend hoặc Mobile trong lượt này. Giữ nội dung bàn giao Backend ngày 06/12 bên dưới.
- **Hành vi & Quy tắc nghiệp vụ**:
  - **Chủ tin (Seller)**: Lấy danh sách khách hàng tiềm năng đã được Backend gom nhóm sẵn theo cặp `(customerId, propertyId)` (không còn phải tự gom nhóm mảng `InteractionDTO` thô ở client và triệt tiêu lỗi N+1 SQL nhờ `JOIN FETCH`). Kiểm tra chặt quyền sở hữu bài đăng khi đánh dấu hoàn tất hỗ trợ (`403` nếu không phải chủ tin, `404` nếu tin không tồn tại).
  - Web lưu `keyword`, `status`, `propertyId`, `page` trong URL; mỗi trang 10 nhóm, tìm kiếm quay về trang đầu; chỉ nhận page/propertyId nguyên dương và status 0/1. Số lượng là lượt khách theo tin, không phải số người duy nhất. Trạng thái nhóm lấy từ tương tác mới nhất: 1 cần theo dõi, 0 hoàn tất.
  - Mở một khách để xem liên hệ và lịch sử; chỉ bật hoàn tất khi có MESSAGE/VIEWING status 1 do khách gửi. POST body `[{propertyId,senderId:customerId}]`; Backend tự xác định người nhận từ JWT, cập nhật MESSAGE/VIEWING phù hợp thành 0. Tải lại lịch sử và danh sách sau thành công. Không đánh dấu PHONE hoặc mọi kênh là hoàn tất.
  - Có trạng thái đang tải, rỗng, lỗi và tải lại; hủy/loại bỏ kết quả cũ khi đổi bộ lọc. Request customer giới hạn chờ 20 giây; khi cập nhật mất phản hồi, yêu cầu tải lại lịch sử trước khi thử lại. JWT dùng cơ chế hiện có; 401 xóa phiên và yêu cầu đăng nhập, 403 báo không có quyền. Bộ lọc tin lỗi không chặn tìm kiếm khác.
  - **Khách mua (Buyer)**: Khi gửi liên hệ/hẹn xem nhà theo bài đăng, Backend tự xác định `senderId` từ JWT `Principal` và `receiverId` từ chủ sở hữu thật của `propertyId` (chặn giả mạo ID và chặn tự gửi liên hệ cho tin của chính mình với lỗi `400`).
  - **Tương thích ngược**: Các endpoint cũ (`/api/secure/interactions-receiver`, `/api/secure/interactions`, `/api/secure/interactions/property/{propertyId}`, `/api/secure/interactions/completed`, `/api/interaction-types`) vẫn được giữ nguyên hành vi để app Flutter hiện tại chạy bình thường trong thời gian chờ refactor Mobile.
- **Hợp đồng API mới**:
  - `GET /api/secure/seller/customers?propertyId=&status=&keyword=&page=1&limit=20` (JWT): trả `ResponseDTO.data` gồm `{ content: SellerCustomerSummary[], currentPage, totalItems, totalPages }`.
  - `GET /api/secure/seller/customers/{customerId}/activities?propertyId=` (JWT): trả lịch sử tương tác chi tiết của khách hàng đó trên tin của chủ nhà.
  - `POST /api/secure/seller/customers/completed` (JWT): đánh dấu hoàn tất xem nhà/tư vấn có kiểm tra chủ sở hữu tin.
  - `POST /api/secure/properties/{propertyId}/inquiries` (JWT, body `{ interactionTypeCode, interactionTypeId, message }`): khách mua tạo liên hệ/hẹn xem an toàn.
  - `GET /api/secure/chat/conversations` & `GET /api/secure/chat/properties/{propertyId}/messages?partnerId=` (JWT): đọc danh sách hội thoại và lịch sử tin nhắn chat qua REST.
- **Tệp tham chiếu**:
  - Web: [SellerCustomersScreen.tsx](../../real_estate_frontend-web/src/screens/seller/SellerCustomersScreen.tsx), [useSellerCustomers.ts](../../real_estate_frontend-web/src/hooks/useSellerCustomers.ts), [customerApi.ts](../../real_estate_frontend-web/src/services/api/seller/customerApi.ts), [seller-customers.css](../../real_estate_frontend-web/src/styles/seller-customers.css).
  - Backend Controllers: [SellerCustomerApiController.java](../../real-estate-backend/src/main/java/com/ndnt/controllers/api/customer/SellerCustomerApiController.java), [PropertyInquiryApiController.java](../../real-estate-backend/src/main/java/com/ndnt/controllers/api/customer/PropertyInquiryApiController.java), [ChatHistoryApiController.java](../../real-estate-backend/src/main/java/com/ndnt/controllers/api/chat/ChatHistoryApiController.java).
  - Backend Services (Interfaces & Impls): [SellerCustomerService.java](../../real-estate-backend/src/main/java/com/ndnt/services/interfaces/customer/SellerCustomerService.java) ([Impl](../../real-estate-backend/src/main/java/com/ndnt/services/impl/customer/SellerCustomerServiceImpl.java)), [PropertyInquiryService.java](../../real-estate-backend/src/main/java/com/ndnt/services/interfaces/customer/PropertyInquiryService.java) ([Impl](../../real-estate-backend/src/main/java/com/ndnt/services/impl/customer/PropertyInquiryServiceImpl.java)), [ChatMessagingService.java](../../real-estate-backend/src/main/java/com/ndnt/services/interfaces/chat/ChatMessagingService.java) ([Impl](../../real-estate-backend/src/main/java/com/ndnt/services/impl/chat/ChatMessagingServiceImpl.java)).
  - Centralized Exceptions & Handlers: [AuthExceptionHandler.java](../../real-estate-backend/src/main/java/com/ndnt/controlleradvices/AuthExceptionHandler.java), [InvalidDataExceptionHandler.java](../../real-estate-backend/src/main/java/com/ndnt/controlleradvices/InvalidDataExceptionHandler.java), `controlleradvices/exceptions/*`.
- **Việc cần thực hiện ở Flutter (`real_estate_frontend-mobile` — giai đoạn sau)**:
  - Thay logic gom nhóm thủ công tại `lib/screens/seller/seller_customers/seller_customers_view.dart`, `seller_customer_items.dart`, `seller_customer_history.dart` bằng `CustomerRepository` gọi API nhóm/lịch sử/hoàn tất qua `ApiClient`; controller quản lý bộ lọc/phân trang và bỏ phản hồi cũ. Đồng bộ quy tắc MESSAGE/VIEWING, số nhóm theo cặp và thời gian chờ. Gửi liên hệ dùng `POST /api/secure/properties/{propertyId}/inquiries`.
  - Chuyển phần đồng bộ lịch sử chat trong `lib/services/chat/chat_interaction_sync.dart` sang `GET /api/secure/chat/conversations` và `/messages`.
- **Kết quả kiểm tra**:
  - Đã kiểm tra: Toàn bộ test suite Backend (`mvn test`) đạt **294/294 tests pass (0 failures, 0 errors)**; thư mục `model/` không có bất kỳ thay đổi nào.
  - Web 13/12: `npm run build` đạt; `npm run lint` không lỗi, còn cảnh báo có sẵn `PostPropertyScreen.tsx:23`. API danh sách không JWT trả 401; Playwright MCP xác nhận route khách hàng chuyển về login và giữ returnTo. Sau khi đăng nhập tài khoản test do người dùng cung cấp: tải 6 nhóm, mở lịch sử thành công; tìm kiếm từ khóa không có kết quả và lọc status=0 ra trạng thái rỗng, query được lưu đúng URL; page=99 tự điều chỉnh về page=1 và tải lại 6 nhóm. Chi tiết 390px không tràn ngang, focus chuyển đến H2 và nút hoàn tất bật khi có MESSAGE/VIEWING chưa hoàn tất. Console seller không lỗi JavaScript. Chưa thực hiện mutation hoàn tất trên dữ liệu thật; chưa có đủ dữ liệu để bấm chuyển qua nhiều trang.

## Tổng quan seller

- **Cập nhật**: 13/12/2026 — **Trạng thái Mobile**: `⏳ Chờ Mobile`
- **Màn hình / Route Web**: `/seller/overview`.
- **Hành vi & Quy tắc nghiệp vụ**: Tổng số tin, tin đang hiển thị/chờ duyệt, lượt khách theo cặp khách–tin; số nhóm cần theo dõi, tin từ chối/đã xóa, 5 khách gần đây và 4 tin cập nhật gần đây. Không hiển thị doanh thu/lượt xem giả. Đếm trạng thái theo giá trị Backend tiếng Việt `Đang mở bán`, `Chờ duyệt`, `Từ chối`, `Đã xóa`. Có loading, empty, error/retry; bỏ phản hồi khi rời trang.
- **Hợp đồng API / Dữ liệu**: JWT hiện có; `GET /api/secure/properties` trả toàn bộ tin sở hữu (giữ thứ tự cập nhật mới nhất), `GET /api/secure/seller/customers?page=1&limit=5` lấy tổng nhóm và khách gần đây; thêm `status=1&page=1&limit=1` lấy totalItems cần theo dõi. Request chờ tối đa 20 giây; chưa có endpoint thống kê seller riêng, không gọi thống kê admin.
- **Tệp tham chiếu**: [SellerOverviewScreen.tsx](../../real_estate_frontend-web/src/screens/seller/SellerOverviewScreen.tsx), [useSellerOverview.ts](../../real_estate_frontend-web/src/hooks/useSellerOverview.ts), [sellerApi.ts](../../real_estate_frontend-web/src/services/api/seller/sellerApi.ts), [SellerCustomerApiController.java](../../real-estate-backend/src/main/java/com/ndnt/controllers/api/customer/SellerCustomerApiController.java).
- **Việc cần làm trên Flutter**: Đồng bộ `lib/screens/seller/seller_overview/seller_overview_view.dart`, `seller_overview_sections.dart`, `seller_overview_cards.dart`; dùng Repository/controller tổng hợp cùng hợp đồng, không dùng số mẫu hoặc nhãn enum tiếng Anh để đếm trạng thái tiếng Việt. CSS Web không cần sao chép.
- **Kết quả kiểm tra**: Build/lint đạt như mục khách hàng. Playwright MCP đăng nhập tài khoản test, đối chiếu trực tiếp API và UI cùng trả 19 tin, 10 đang hiển thị, 6 chờ duyệt, 6 nhóm khách; hiển thị 4 tin cập nhật gần đây. Không tràn ngang tại 390px và 1440px; đã xem ảnh render desktop. Việc lấy toàn bộ tin để tổng hợp phù hợp API hiện tại; khi dữ liệu lớn cần endpoint thống kê riêng.

## Hiển thị menu seller khi chuyển trang

- **Cập nhật**: 14/12/2026 — **Trạng thái Mobile**: `➖ Chỉ Web / Admin`.
- **Màn hình / Route Web**: Menu dùng chung trên `/seller/overview`, `/seller/properties`, `/seller/post`, `/seller/customers`, `/seller/messages`.
- **Hành vi & Quy tắc nghiệp vụ**: Bổ sung `seller-nav-messages` vào lớp View Transition `z-index: 3` cùng bốn mục menu còn lại, giữ chữ và biểu tượng Tin nhắn phía trên ảnh chụp sidebar và nền mục đang chọn khi chuyển trang. Không thay đổi quyền, validation hay xử lý lỗi.
- **Hợp đồng API / Dữ liệu**: Không thay đổi API, dữ liệu hoặc kết nối chat.
- **Tệp tham chiếu**: [motion.css](../../real_estate_frontend-web/src/styles/motion.css), [SellerLayout.tsx](../../real_estate_frontend-web/src/layouts/SellerLayout.tsx).
- **Việc cần làm trên Flutter**: Không cần áp dụng CSS View Transition của Web; không sửa mã Mobile.
- **Kết quả kiểm tra**: `npm run build` đạt, có cảnh báo bundle lớn hơn 500 kB; `npm run lint` đạt với cảnh báo hiện có tại `PostPropertyScreen.tsx:23`. Chưa kiểm chứng thao tác chuyển trang trên trình duyệt trong lượt sửa này.

## Quên mật khẩu qua email OTP

- **Cập nhật**: 13/12/2026 — **Trạng thái Mobile**: `⏳ Chờ Mobile`
- **Màn hình / Route Web**: `/forgot-password`, liên kết từ `/login`.
- **Hành vi & Quy tắc nghiệp vụ**: Nhập username/email/điện thoại → nhận OTP 6 chữ số tại email đã đăng ký → xác thực → mật khẩu mới tối thiểu 6 ký tự và xác nhận trùng → về đăng nhập. Không cho chọn email khôi phục khác. OTP có hiệu lực 2 phút, gửi lại sau 30 giây (cooldown UI), mã mới thay mã cũ; resetToken có hiệu lực 5 phút và chỉ lưu trong bộ nhớ. Không lưu OTP/token/mật khẩu vào URL hay storage. Chặn gửi trùng khi đang xử lý, giới hạn request 20 giây; hiển thị lỗi tài khoản/mã/email không khả dụng, cho gửi mã mới khi token hết hạn. Backend là nguồn xác thực thời hạn chính.
- **Hợp đồng API / Dữ liệu**: POST JSON `/api/auth/forgot-password` `{identifier}` → raw `{status:'OTP_SENT',identifier,maskedEmail,hasEmail,message}`; 404 tài khoản không tồn tại, 409 `EMAIL_NOT_CONFIGURED`, 503 `EMAIL_UNAVAILABLE`. POST `/api/auth/verify-otp` `{identifier,otp}` → `{status:'SUCCESS',resetToken,message}`, sai/hết hạn 400 `status:'FAIL'`. POST `/api/auth/reset-password` `{identifier,resetToken,newPassword}` → message; token không hợp lệ 400. Không bọc `data`, không dùng Clerk để đặt lại mật khẩu tài khoản hệ thống.
- **Tệp tham chiếu**: [ForgotPasswordScreen.tsx](../../real_estate_frontend-web/src/screens/auth/ForgotPasswordScreen.tsx), [usePasswordRecovery.ts](../../real_estate_frontend-web/src/hooks/usePasswordRecovery.ts), [passwordResetApi.ts](../../real_estate_frontend-web/src/services/api/auth/passwordResetApi.ts), [PasswordResetApiController.java](../../real-estate-backend/src/main/java/com/ndnt/controllers/api/auth/PasswordResetApiController.java), [OtpServiceImpl.java](../../real-estate-backend/src/main/java/com/ndnt/services/impl/auth/OtpServiceImpl.java).
- **Việc cần làm trên Flutter**: Đồng bộ các bước trong `lib/screens/forgot_password/forgot_password_view.dart`, `forgot_password_step_one.dart`, `forgot_password_step_two.dart`, `forgot_password_step_three.dart`; Repository gọi API qua ApiClient, controller giữ token tạm và xử lý cooldown/error; không yêu cầu nhập email nhận mã khác với tài khoản.
- **Kết quả kiểm tra**: Build/lint đạt; HTTP tài khoản ngẫu nhiên không tồn tại trả 404, OTP giả và resetToken giả trả 400 (không gửi mail hay đổi mật khẩu thật). Playwright MCP kiểm tra input bắt buộc, lỗi tài khoản không tồn tại, nút gửi phục hồi sau lỗi và không tràn ngang tại 390px/desktop. Console chỉ có 404 dự kiến của ca lỗi và cảnh báo Clerk development. Chưa kiểm chứng nhận email thật, OTP đúng và đổi mật khẩu thật. Backend hiện lưu OTP/token trong RAM; restart làm mất mã và nhiều instance cần kho dùng chung, chưa thay đổi trong lượt này.

## Chat trực tiếp khách–seller

- **Cập nhật**: 13/12/2026 — **Trạng thái Mobile**: `⏳ Chờ Mobile`
- **Màn hình / Route Web**: Chi tiết tin `/properties/:id` → `Mở tin nhắn` → `/messages?propertyId=&partnerId=`. Seller có `/seller/messages`, chuông thông báo trên mọi trang seller và liên kết chat trên từng dòng/chi tiết khách hàng. Header công khai cũng có chuông tin nhắn. Mỗi cặp `(propertyId, partnerId)` là cuộc trò chuyện riêng đối với tài khoản đang đăng nhập; không dùng chung phòng của toàn bộ người xem một tin.
- **Hành vi & Quy tắc nghiệp vụ**:
  - Tin gửi được lưu thành Interaction loại `MESSAGE`, status=1 trong transaction; chỉ phát sự kiện sau commit. Sender lấy từ JWT, receiver kiểm tra theo chủ tin/cặp liên hệ thật; không tin senderId, receiverId hoặc tên do client truyền. Không cho chat với chính mình, với tài khoản không hoạt động hoặc với người không phải chủ tin/khách đã liên hệ. Khách mới chỉ mở chat với tin đã công khai; khách đã có liên hệ có thể tiếp tục lịch sử. Seller chỉ trả lời khách có tương tác trên tin thuộc mình.
  - Nội dung trim, bắt buộc 1–4000 ký tự; lỗi 422 khi không hợp lệ, 403 khi sai cặp/quyền, 404 tin không tồn tại, 503 nếu thiếu loại MESSAGE. Chặn gửi lặp trong lúc xử lý; chỉ xóa nháp sau xác nhận lưu thành công. Lỗi kết nối lúc gửi yêu cầu kiểm tra lại lịch sử trước khi gửi lại vì server có thể đã lưu; chưa có idempotency key phía server.
  - Provider dùng một kết nối STOMP theo phiên đăng nhập trên toàn app, tự đăng ký lại subscription khi reconnect; đổi token/đăng xuất đóng phiên cũ và xóa state đang hiển thị. Gộp sự kiện trùng bằng ID đã lưu ở server. Hiển thị kết nối/tải/lỗi/rỗng, nút tải lại, tin gửi/nhận riêng và thời gian; chỉ cuộn vùng lịch sử, giữ vị trí khi người dùng đang đọc tin cũ. Mobile web ưu tiên khung chat khi đã chọn, có liên kết trở về tất cả cuộc trò chuyện và tên truy cập cho nút gửi chỉ hiện icon.
  - Khi không ở cuộc trò chuyện hoặc tab không được xem, tin mới hiện badge/chưa đọc trong chuông; nhấn thông báo mở đúng propertyId và partnerId. Khi mở lịch sử trong tab đang được xem, lưu mốc ID đã đọc theo tài khoản và cặp khách–tin. Badge tính số cuộc trò chuyện có tin cuối do đối tác gửi chưa đọc, không phải tổng số tin. **Mốc đọc hiện lưu localStorage theo account trên thiết bị**, không phải xác nhận đã đọc phía server hay đồng bộ nhiều thiết bị. Không dùng Interaction.status (trạng thái hỗ trợ) làm trạng thái đọc.
  - Fallback tải lại danh sách khi focus/tab visible, mỗi 30 giây và khi reconnect; lịch sử đang mở được đồng bộ lại theo revision. API mới chờ tối đa 20 giây. Không bật Browser Push hoặc gửi email thông báo trong luồng này; thông báo hoạt động khi web đang chạy.
- **Hợp đồng API / Dữ liệu**:
  - JWT hệ thống qua `Authorization: Bearer ...`. `GET /api/secure/chat/conversations` giữ contract cũ, bổ sung `lastMessageId`, `lastSenderId` trong mỗi nhóm; giữ `propertyId`, `propertyTitle`, `partnerId`, `partnerUsername`, `partnerFullname`, `partnerAvatar`, `lastMessage`, `lastMessageAt`.
  - `GET /api/secure/chat/properties/{propertyId}/context?partnerId=` → `{data:{propertyId,propertyTitle,partnerId,partnerName}}`, kiểm tra cặp được phép trước khi mở form gửi.
  - `GET /api/secure/chat/properties/{propertyId}/messages?partnerId=` giữ nguyên, trả `{data:ChatMessageDTO[]}` theo ID tăng. `POST` cùng đường dẫn, JSON `{partnerId,message}` → `{data:ChatMessageDTO}` chứa ID server, propertyId, senderId, receiverId, senderName, message, createdDate, timestamp.
  - Native WebSocket `/ws`, STOMP CONNECT có header `Authorization: Bearer <JWT>`; subscribe đúng `/user/queue/live-chat`. Backend gán Principal bằng username đã xác minh rồi `convertAndSendToUser(username, '/queue/live-chat', dto)` cho cả hai bên, gồm các phiên/tab cùng tài khoản. Không phát tin mới lên topic chung của tin đăng. SimpleBroker chỉ nhận `/topic`, `/queue`; `/user` dành riêng UserDestinationMessageHandler, tránh lỗi nhận tin trễ do broker xử lý sai prefix.
  - Interceptor bảo vệ queue mới, cấm subscribe wildcard và địa chỉ private của người khác, cấm gửi trực tiếp vào broker destinations. Các topic legacy `/topic/chat/{id}`, `/topic/user/{id}`, `/user/queue/messages` và `/app/chat`, `/app/chat/accept` giữ cho Mobile cũ; **chúng chưa được chuyển toàn bộ sang hợp đồng private mới**. Mobile phải chuyển trước khi dùng chat mới; không phát bản sao tin private mới lên topic legacy để tránh lộ giữa các khách.
  - `VITE_WS_URL` có thể chỉ định endpoint `wss://.../ws`; nếu thiếu thì suy ra từ `VITE_API_BASE_URL`. SimpleBroker hiện phục vụ một instance; nhiều instance cần broker relay/pub-sub chung. Lịch sử hiện trả toàn bộ, cần phân trang khi dữ liệu lớn. Không thay schema DB trong lượt này.
- **Tệp tham chiếu**:
  - Web: [ChatProvider.tsx](../../real_estate_frontend-web/src/features/live-chat/ChatProvider.tsx), [context.ts](../../real_estate_frontend-web/src/features/live-chat/context.ts), [api.ts](../../real_estate_frontend-web/src/features/live-chat/api.ts), [useConversation.ts](../../real_estate_frontend-web/src/features/live-chat/useConversation.ts), [ChatNotifications.tsx](../../real_estate_frontend-web/src/features/live-chat/ChatNotifications.tsx), [MessagesScreen.tsx](../../real_estate_frontend-web/src/screens/messages/MessagesScreen.tsx), [live-chat.css](../../real_estate_frontend-web/src/styles/live-chat.css), [PropertyDetailScreen.tsx](../../real_estate_frontend-web/src/screens/properties/PropertyDetailScreen.tsx), [SellerCustomersScreen.tsx](../../real_estate_frontend-web/src/screens/seller/SellerCustomersScreen.tsx).
  - Backend: [LiveChatApiController.java](../../real-estate-backend/src/main/java/com/ndnt/controllers/api/chat/LiveChatApiController.java), [LiveChatService.java](../../real-estate-backend/src/main/java/com/ndnt/services/interfaces/chat/LiveChatService.java), [LiveChatServiceImpl.java](../../real-estate-backend/src/main/java/com/ndnt/services/impl/chat/LiveChatServiceImpl.java), [ChatChannelInterceptor.java](../../real-estate-backend/src/main/java/com/ndnt/configs/ChatChannelInterceptor.java), [WebSocketConfig.java](../../real-estate-backend/src/main/java/com/ndnt/configs/WebSocketConfig.java), [ChatMessagingService.java](../../real-estate-backend/src/main/java/com/ndnt/services/interfaces/chat/ChatMessagingService.java), [ChatMessagingServiceImpl.java](../../real-estate-backend/src/main/java/com/ndnt/services/impl/chat/ChatMessagingServiceImpl.java).
- **Việc cần làm trên Flutter**: Không sửa Mobile trong lượt này. Chuyển `lib/services/ChatService.dart` sang CONNECT có JWT và queue private mới; dùng ChatRepository qua ApiClient cho context/lịch sử/POST gửi, bỏ việc gửi socket rồi tự tạo Interaction lần hai (gây trùng). Đồng bộ `lib/screens/chat/chat_view.dart`, `chat_message_bubble.dart`, `lib/screens/seller/seller_chat_customers/seller_chat_customers_view.dart` và `seller_customers/seller_customers_view.dart` cho khóa cặp khách–tin, thông báo/deep link và state theo account. `chat_acceptance_store.dart`/`chat_local_sessions.dart` không thay thế kiểm tra quyền của Backend; read marker cần scope tài khoản và thống nhất giới hạn lưu trên thiết bị.
- **Kết quả kiểm tra**: Web build đạt; lint chỉ cảnh báo cũ `PostPropertyScreen.tsx:23`; detector UI không có finding. Bộ test Backend hiện có chạy lại sau sửa prefix: **279 tests, 0 failure/error**. Playwright MCP dùng hai context cô lập với hai tài khoản test do người dùng cung cấp: mở từ tin #35 đến đúng seller, gửi tin, nhận thông báo ngoài chat, nhấn mở đúng khách–tin và giảm badge sau đọc, seller phản hồi, khách nhận frame WebSocket MESSAGE và cập nhật UI trong phép thử 3 giây; mở lại qua trang Khách hàng vẫn có lịch sử đã lưu. Sau sửa prefix đã kiểm tra thêm khách → seller đang ở Tổng quan nhận đúng thông báo/chưa đọc trong phép thử 3 giây, click mở lịch sử 5 tin và ghi mốc đọc ID 134. Đã thử API sai partner (403), nội dung trắng (422), giao diện 390px không tràn ngang và xem ảnh render 390/1440px. Tải mới trang khách sau các ca lỗi cho Console 0 errors; đăng nhập trực tiếp bản đang chạy `localhost:5173`/backend 8080 cũng kết nối và tải đủ 5 tin, không cần đổi `.env`. Có chạy server tạm 5174/8081 trong lúc test, dừng khi hoàn tất; không dừng server ban đầu của người dùng. Các tin kiểm thử có tiền tố `[Kiểm thử realtime 13/12]` còn trong lịch sử local. Chưa kiểm tra production HTTPS/reverse proxy, nhiều instance, gửi khi mất phản hồi sau commit, nhiều thiết bị hay tài khoản khách không có quyền admin (tài khoản thứ hai người dùng cung cấp là admin nhưng quyền chat vẫn kiểm tra cặp như mọi user).

## Chatbot AI

- **Cập nhật**: 24/11/2026 — **Trạng thái Mobile**: `⏳ Chờ Mobile`
- **Phạm vi**: Tích hợp Chatbot RAG SSE v2 giữa FastAPI AI service và client. Phần mobile chưa chuyển sang hợp đồng mới (`RagChatService.dart` và `RagChatModal.dart` vẫn sử dụng API cũ). Bộ lọc và thay đổi truy xuất phía máy chủ được dùng chung ngay khi AI service được triển khai.
- **Hợp đồng API / Dữ liệu (đồng bộ với Web)**:
  - Gửi `POST /api/chat-rag/v2/stream` tới AI service, header `Accept: text/event-stream` và body JSON:

```json
{
  "question": "Cho tôi biết thêm về tin thứ 2",
  "history": [
    {
      "role": "assistant",
      "content": "Tôi tìm thấy hai tin phù hợp.",
      "property_ids": ["101", "102"]
    }
  ]
}
```

  - `question` tối đa 4.000 ký tự. Gửi tối đa 15 tin lịch sử đã hoàn tất, mỗi tin tối đa 12.000 ký tự, `role` là `user` hoặc `assistant`.
  - `property_ids` tùy chọn. Với tin `assistant`, lấy ID theo thứ tự thẻ tin thực tế đã hiển thị (ví dụ trên tham chiếu ID `102`). AI kiểm tra lại trạng thái công khai và phiên bản dữ liệu; người dùng cũng có thể nhập `mã tin 102`.
  - Flutter có thể tiếp tục dùng `http.Client.send`, giải mã UTF-8 liên tục qua các chunk và tách frame SSE bằng dòng trống (một frame có thể trải qua nhiều chunk).

| Event | Payload | Xử lý trên mobile |
| --- | --- | --- |
| `delta` | `{"text":"…"}` | Nối vào phần trả lời đang hiển thị. |
| `properties` | `{"items":[…]}` | Giữ tạm danh sách thẻ, gồm `property_id`, `title`, `price_vnd`, `area_m2`, `district`, `ward`, `type` dưới dạng chuỗi. |
| `done` | `{}` | Xác nhận hoàn tất. Lưu câu trả lời và danh sách thẻ; điều hướng bằng `property_id`. |
| `error` | `{"code":"unavailable","message":"…"}` | Hiển thị lỗi riêng. Loại câu trả lời dở và thẻ tạm khỏi lịch sử gửi API. |

- **Việc cần thực hiện ở Flutter (`real_estate_frontend-mobile` — giai đoạn sau)**:
  1. Chuyển URL của `RagChatService` sang v2. Phân biệt HTTP `400`/`422`, `401`, `429`, timeout, event `error` và EOF trước `done`. Với `429` có thể dùng `Retry-After`. Không tự phát lại một request đã bắt đầu stream.
  2. Thêm nút **Dừng trả lời**, hủy request đang chạy khi xóa cuộc hội thoại hoặc đổi tài khoản. Chỉ lưu tin hợp lệ sau `done`. Tách dữ liệu theo tài khoản hoặc xóa khi đăng xuất vì key `rag_chat_history_v1` hiện dùng chung trên thiết bị.
  3. Dùng metadata của event `properties` để dựng thẻ. Tái sử dụng màn chi tiết đã có, giữ các kiểm tra quyền ở màn đó. Gửi lại thứ tự ID của thẻ nếu muốn hỗ trợ câu nối tiếp như *tin thứ 2*.
  4. Kiểm tra riêng các ca: thành công, không có kết quả, đổi thuê/mua và ngân sách, tin vừa ẩn, stream ngắt, dừng, xóa lịch sử và đổi tài khoản. Thử cả thiết bị/emulator lẫn URL triển khai thực tế.
  5. Nếu bật `CHAT_GATEWAY_TOKEN` ở FastAPI, mobile cũng phải đi qua gateway được phép chuyển tiếp, không đưa token nội bộ vào APK. App có thể tiếp tục gọi `POST /api/chat-rag` và `POST /api/chat-rag/stream` trong giai đoạn chuyển đổi khi routing và quyền truy cập còn tương thích.
- **Tệp tham chiếu**: [Báo cáo triển khai và benchmark web](../frontend/CHATBOT_WEB_IMPROVEMENTS.md) và [client web](../../real_estate_frontend-web/src/services/api/chat/chatApi.ts).

## Liên hệ hỗ trợ

Cập nhật 25/11/2026. [Chân trang web](../../real_estate_frontend-web/src/layouts/Footer.tsx) hiển thị **Hỗ trợ khách hàng** với email `support@nhtr.id.vn` và **Liên hệ hợp tác** với số `0967 294 349`. Hai liên kết mở ứng dụng email và gọi điện tương ứng. Không cần thay đổi API hay quyền truy cập. Khi cập nhật màn hình hỗ trợ trong Flutter, dùng địa chỉ này cho liên hệ hỗ trợ của Nhà Thật. Build và lint đã chạy thành công, hai liên kết đã được kiểm tra trên Edge headless với kích thước cửa sổ 390 và 1440 px.

Nút **Liên hệ qua email** trong mục **Vẫn cần hỗ trợ thêm?** trên [trang câu hỏi thường gặp](../../real_estate_frontend-web/src/screens/support/SupportScreens.tsx) mở thư mới đến `support@nhtr.id.vn`. Khi triển khai nút tương ứng trên Flutter, dùng cùng địa chỉ.

## Chi tiết tin của tôi

Cập nhật 24/11/2026. Web mở `/seller/properties/{id}` khi chọn một tin trong **Tin đăng của tôi**. Trang hiển thị ảnh, loại giao dịch, phân khúc, địa chỉ, giá, diện tích, số phòng/tầng, hướng, pháp lý, mô tả, trạng thái và thời điểm xét duyệt. Tin bị từ chối có lý do và nút **Sửa và gửi lại**.

Flutter gọi `GET /api/secure/properties/{id}/mine` bằng JWT rồi đọc DTO trong `data`. API này chỉ trả dữ liệu cho chủ tin và trả 404 nếu tin thiếu hoặc thuộc người khác. Không dùng API chi tiết công khai cho màn hình quản lý. Tái sử dụng cách hiển thị chi tiết thông số và ảnh, thêm khối trạng thái và điều hướng quay lại danh sách tin cá nhân.

Khối trạng thái trên web dùng nhãn chữ và biểu tượng, với màu vàng cho chờ duyệt, xanh cho đã duyệt, đỏ cho từ chối và trung tính cho các trạng thái còn lại. Lý do từ chối nằm ngay trên nút **Sửa và gửi lại**. Flutter có thể áp dụng cùng thứ tự thông tin khi triển khai giao diện, hợp đồng API giữ nguyên.

Đã kiểm tra build/lint web, điều hướng và lý do từ chối trên Edge với API giả lập. Backend có kiểm thử chủ tin đọc được lý do và tài khoản khác nhận 404.

## Gửi lại tin bị từ chối

Cập nhật 24/11/2026. Ở **Tin đăng của tôi** trên web, chủ tin bị từ chối có thể mở **Sửa và gửi lại**, xem lý do, sửa nội dung và ảnh, rồi **Lưu chỉnh sửa**. Lưu giữ trạng thái **Từ chối**. Nút **Gửi lại để xét duyệt** thực hiện bước riêng để chuyển tin về **Chờ duyệt**.

Màn hình sửa điền sẵn thông tin gốc, gồm tiêu đề, giao dịch, phân khúc, giá, diện tích, địa chỉ, tỉnh/thành phố, phường/xã, pháp lý, hướng, số phòng/tầng, mô tả và ảnh. Có thể sửa từng trường, giữ hoặc xóa ảnh cũ và thêm ảnh mới. Trường multipart `city` là tỉnh/thành phố, tối đa 45 ký tự. Khi có giá trị, backend ưu tiên giá trị đã nhập nếu phải phân tích địa chỉ để tìm phường/xã. Khi Flutter triển khai, điền sẵn `city` từ DTO và gửi lại giá trị mới trong bản sửa.

Đã kiểm tra từ chi tiết sang màn sửa trên Edge với API giả lập, gồm điền sẵn mô tả, đổi tỉnh/thành, xem lại và lưu bản sửa. Kiểm thử backend kiểm tra DTO trả về tỉnh/thành mới trong khi trạng thái tin vẫn là `Từ chối`.

Màn xác nhận sau khi lưu tách mã tin và trạng thái khỏi tiêu đề, đặt **Gửi lại để xét duyệt** làm hành động chính và **Xem tin đăng của tôi** làm hành động phụ. Trên màn hẹp, hai nút xếp dọc. Đã kiểm tra bố cục trên Edge ở 1200 px và 390 px. Flutter có thể dùng cùng thứ tự hành động và trạng thái, không cần thay đổi API.

1. Đọc tin bằng `GET /api/secure/properties/{id}/mine`. Chỉ hiển thị thao tác sửa và gửi lại cho chủ tin đang có trạng thái `Từ chối`.
2. Lưu bản sửa bằng `POST /api/secure/properties?rejectedDraft=true`, multipart như API đăng tin hiện có, kèm `id`. Khi đổi ảnh, gửi danh sách URL ảnh muốn giữ qua `images` và ảnh mới qua `files`. Bỏ trường `images` để giữ toàn bộ ảnh cũ. Gửi `images` rỗng để bỏ toàn bộ ảnh cũ.
3. Gửi lại bằng `POST /api/secure/properties/{id}/resubmit`, không có body, dùng JWT của chủ tin. Phản hồi thành công trả DTO ở `data`, trạng thái `Chờ duyệt` và thông tin từ chối của vòng trước được xóa. Lấy trạng thái từ API và tải lại danh sách.
4. Xử lý 403 nếu không phải chủ tin và 409 nếu trạng thái đã đổi hoặc hộp thư xét duyệt chưa được cấu hình. Ngăn bấm lặp trong khi chờ phản hồi. Nếu lỗi mạng, đọc lại trạng thái trước khi gửi lại.

Backend đưa một sự kiện `RESUBMITTED` vào outbox mỗi lượt gửi lại, mặc định gửi tới `moderation@nhtr.id.vn`. Các lần xét duyệt dùng phiên bản hiện tại của tin trong khóa outbox để gửi được thông báo cho nhiều vòng. Worker Resend cần chạy để thực sự giao thư. Flutter không cần thay đổi API. [Cấu hình gửi email](../integrations/RESEND_EMAIL_SETUP.md)

Form quản trị gửi `reviewVersion` khi xét duyệt để backend trả 409 nếu admin đang xem bản cũ. Flutter không cần gửi trường này trong luồng chủ tin.

Cập nhật 25/11/2026. Nút **Lưu bài đăng** trong trang quản trị đưa người dùng về `/admin/properties-list` khi lưu thành công. Khi lưu lỗi, form giữ nguyên dữ liệu và hiển thị thông báo. Thay đổi nằm ở [form quản trị](../../real-estate-backend/src/main/resources/templates/property/edit.html) và [mã xử lý form](../../real-estate-backend/src/main/resources/static/js/property-approval.js). Đã kiểm tra cú pháp JavaScript và hai nhánh thành công, lỗi 409 bằng phản hồi giả lập. Hợp đồng API giữ nguyên. Flutter không cần thay đổi.

Tệp đối chiếu web và backend gồm [màn hình sửa tin](../../real_estate_frontend-web/src/screens/seller/PostPropertyScreen.tsx), [seller API](../../real_estate_frontend-web/src/services/api/seller/sellerApi.ts) và [APIPropertyController](../../real-estate-backend/src/main/java/com/ndnt/controllers/api/APIPropertyController.java).

Kiểm tra đã đạt gồm build/lint web, luồng lưu và gửi lại trên Edge với API giả lập, cùng kiểm thử backend cho quyền chủ tin, gửi lại trùng, phiên xét duyệt cũ và email từ chối vòng thứ hai. Kiểm thử xác nhận email được ghi vào outbox. Chưa gửi email thật cho admin trong lần kiểm tra này.

## Quy chuẩn ghi nhận cho mỗi mục mới

Tuân thủ biểu mẫu đầy đủ tại [.agents/skills/web-to-mobile-handoff/SKILL.md](../../.agents/skills/web-to-mobile-handoff/SKILL.md), gồm 6 ý chính:
1. **Ngày & Phạm vi**: Ngày cập nhật, trạng thái Mobile (`⏳ Chờ Mobile` / `➖ Chỉ Web / Admin`), tên nghiệp vụ, màn hình/route Web.
2. **Hành vi & Quy tắc nghiệp vụ**: Quyền, chuyển đổi trạng thái, validation và các trường hợp lỗi (`401`, `403`, `404`, `409`, mất mạng, hủy yêu cầu).
3. **Hợp đồng API / Dữ liệu**: Endpoint, method/SSE/STOMP, request query/body, cấu trúc response DTO hoặc `ProblemDetail`.
4. **Tệp tham chiếu**: Liên kết tới tệp Web và Backend/AI vừa sửa.
5. **Việc cần thực hiện ở Flutter**: Tệp hiện tại trong `real_estate_frontend-mobile/lib/...` và hướng đặt vào kiến trúc mới (`ApiClient` + `Repository` + `entities/` + State Controller, không thêm vào `lib/mixin/api/`).
6. **Kết quả kiểm tra**: Ghi rõ kết quả `build`, `lint` và kịch bản kiểm thử đã chạy / chưa chạy.
- *Lưu ý*: Toàn bộ các mục bàn giao Web → Mobile được quản lý tập trung trong tệp duy nhất `docs/handoffs/WEB_TO_MOBILE_HANDOFF.md` để dễ tra cứu và đối chiếu.
