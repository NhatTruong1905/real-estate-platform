# Bàn giao nghiệp vụ web sang mobile

> **Chế độ hiện tại**: Tập trung hoàn thiện `real_estate_frontend-web` trước (`Web-First, Mobile-Deferred`).
> Agent làm Web/Backend/AI bắt buộc cập nhật tệp bàn giao duy nhất này sau mỗi lượt có ảnh hưởng tới client theo [.agents/rules/web-to-mobile-handoff.md](../../.agents/rules/web-to-mobile-handoff.md). Agent làm Flutter đọc mục liên quan trước khi sửa mã và đổi trạng thái sang `✅ Đã đồng bộ` khi hoàn tất.

## Các mục bàn giao

| Nghiệp vụ | Trạng thái Mobile | Tóm tắt & Tài liệu chi tiết |
| --- | --- | --- |
| Đăng nhập Google & Facebook qua Clerk (Token Exchange) | `⏳ Chờ Mobile` | Backend đã tạm vô hiệu hóa `/api/auth/google` & `/api/auth/facebook` tự build và mở `POST /api/auth/clerk` đổi Clerk JWT sang JWT tự build của hệ thống; Web đã tích hợp `@clerk/react` trên `/login`, `/register`, `/sso-callback`. Xem mục [Đăng nhập Google & Facebook qua Clerk](#đăng-nhập-google--facebook-qua-clerk). |
| Quản lý khách hàng & Liên hệ (Backend API v2) | `⏳ Chờ Mobile` | Backend đã tách gói `controllers/api/customer` & `chat`, mở API gom nhóm sẵn khách hàng của chủ tin (`GET /api/secure/seller/customers`) và gửi liên hệ an toàn (`POST /api/secure/properties/{propertyId}/inquiries`); giữ nguyên các endpoint `/interactions*` cũ để Flutter chưa gãy. Xem mục [Quản lý khách hàng & Liên hệ](#quản-lý-khách-hàng--liên-hệ). |
| Chatbot AI | `⏳ Chờ Mobile` | Web đã chuyển sang SSE v2, hiển thị thẻ tin và hỗ trợ tham chiếu tin. Flutter còn chờ chuyển hợp đồng API. Xem mục [Chatbot AI](#chatbot-ai). |
| Gửi lại tin bị từ chối | `⏳ Chờ Mobile` | Đã triển khai backend và web (`Lưu chỉnh sửa` tách với `Gửi lại để xét duyệt`). Xem mục [Gửi lại tin bị từ chối](#gửi-lại-tin-bị-từ-chối) bên dưới. |
| Chi tiết tin của tôi | `⏳ Chờ Mobile` | Web mở chi tiết riêng cho chủ tin (`/seller/properties/{id}`) qua `GET /api/secure/properties/{id}/mine`. Xem mục [Chi tiết tin của tôi](#chi-tiết-tin-của-tôi). |
| Liên hệ hỗ trợ | `⏳ Chờ Mobile` | Chân trang web & FAQ dùng `support@nhtr.id.vn` và số `0967 294 349`. Xem mục [Liên hệ hỗ trợ](#liên-hệ-hỗ-trợ). |
| Thứ tự danh sách tin | `⏳ Chờ Mobile` | `GET /api/secure/properties` xếp theo thời điểm sửa mới nhất; `GET /api/properties` xếp theo ID giảm dần. Flutter giữ nguyên thứ tự trả về từ API. |
| Điều hướng form duyệt Admin | `➖ Chỉ Web / Admin` | Nút **Lưu bài đăng** ở trang quản trị SSR đưa về `/admin/properties-list` khi thành công, giữ form khi lỗi `409`. Không ảnh hưởng Flutter. |

Danh sách **Tin đăng của tôi** từ `GET /api/secure/properties` trả tin theo thời gian chỉnh sửa mới nhất trước, cả khi có và không có phân trang. Tin chưa chỉnh sửa dùng ngày đăng. Nếu trùng thời điểm, ID lớn hơn đứng trước. API công khai `GET /api/properties` dùng cho trang chủ trả tin đã công khai theo ID giảm dần. Flutter có thể giữ thứ tự trả về từ hai API, kể cả khi ghép các trang.

## Đăng nhập Google & Facebook qua Clerk

- **Cập nhật**: 08/12/2026 — **Trạng thái Mobile**: `⏳ Chờ Mobile`
- **Phạm vi**: Màn hình `/login`, `/register` và route callback `/sso-callback` trên Web; luồng OAuth ở Backend (`OAuthApiController`, `ClerkOAuthProvider`, `OAuthLoginServiceImpl`). Toàn bộ hệ thống **giữ nguyên JWT tự build** (`JwtUtils` / `JwtFilter`), chỉ dùng Clerk cho bước đăng nhập Google & Facebook rồi đổi sang JWT của hệ thống.
- **Hành vi & Quy tắc nghiệp vụ**:
  - Người dùng bấm **Google** hoặc **Facebook** trên `/login` hoặc `/register` → Clerk xử lý OAuth và redirect về `/sso-callback` (dùng `<HandleSSOCallback />` của `@clerk/react` v6 kèm `signInUrl="/login"`, `signUpUrl="/register"` trên `ClerkProvider` để xử lý transfer + protect-check ngay trong app, tránh nhảy sang `accounts.dev`) → hoàn tất phiên Clerk → gọi `POST /api/auth/clerk` gửi `{ token: clerkSessionJwt }` để đổi lấy JWT tự build của Backend → lưu vào `session` → tự động gọi `clerk.signOut()` để đóng phiên Clerk tạm, tránh lệch trạng thái khi đăng xuất.
  - Ở Backend: `ClerkOAuthProvider` xác thực chữ ký `RS256` bằng JWKS (cache 10 phút, tự refresh khi gặp `kid` mới), kiểm tra `exp`, `nbf`, `iss`, sau đó gọi `GET https://api.clerk.com/v1/users/{sub}` (bằng `CLERK_SECRET_KEY`) để lấy email chính, họ tên, ảnh đại diện và nhãn nhà cung cấp (`Google`/`Facebook`).
  - `OAuthLoginServiceImpl` tìm user theo `username` trước, nếu chưa thấy sẽ đối chiếu thêm theo `email` (`findEntityByIdentifier`): nếu tài khoản đã tồn tại và đang hoạt động (`status == 1`) thì đăng nhập vào đúng tài khoản đó; nếu bị khóa (`status != 1`) trả `403`; nếu chưa có thì tự tạo user mới với `ROLE_USER` và cấp JWT tự build.
  - Ngoại lệ: token trống/sai định dạng/hết hạn/chữ ký sai/thiếu cấu hình Clerk trả `401` (`InvalidOAuthTokenException`); nếu Web chưa cấu hình `VITE_CLERK_PUBLISHABLE_KEY`, ứng dụng vẫn chạy bình thường với đăng nhập tài khoản/mật khẩu và chỉ báo lỗi tiếng Việt khi bấm nút Google/Facebook.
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
- **Kết quả kiểm tra**:
  - Đã kiểm tra: Backend `mvn test` đạt **294/294 tests pass** (0 fail, 0 error, 2 skipped); Web `npm run lint` (0 lỗi, 0 cảnh báo ở các tệp mới/sửa) và `npm run build` (`tsc -b && vite build`) thành công.
  - Chưa kiểm tra: Luồng bấm đăng nhập Google/Facebook thật trên trình duyệt (chờ điền `VITE_CLERK_PUBLISHABLE_KEY`, `CLERK_ISSUER` / `CLERK_JWKS_URL`, `CLERK_SECRET_KEY` của ứng dụng `app_3NAmei6lKHZlW4TwWlUYJ1C1o9g` vào `.env` và bật Google/Facebook trên Clerk Dashboard).

## Quản lý khách hàng & Liên hệ

- **Cập nhật**: 06/12/2026 — **Trạng thái Mobile**: `⏳ Chờ Mobile`
- **Phạm vi**: Tái cấu trúc `real-estate-backend/src/main/java/com/ndnt/controllers/api/` và `services/` theo 5 gói nghiệp vụ (`auth`, `property`, `customer`, `chat`, `user`), giữ nguyên toàn bộ `model/`.
- **Hành vi & Quy tắc nghiệp vụ**:
  - **Chủ tin (Seller)**: Lấy danh sách khách hàng tiềm năng đã được Backend gom nhóm sẵn theo cặp `(customerId, propertyId)` (không còn phải tự gom nhóm mảng `InteractionDTO` thô ở client và triệt tiêu lỗi N+1 SQL nhờ `JOIN FETCH`). Kiểm tra chặt quyền sở hữu bài đăng khi đánh dấu hoàn tất hỗ trợ (`403` nếu không phải chủ tin, `404` nếu tin không tồn tại).
  - **Khách mua (Buyer)**: Khi gửi liên hệ/hẹn xem nhà theo bài đăng, Backend tự xác định `senderId` từ JWT `Principal` và `receiverId` từ chủ sở hữu thật của `propertyId` (chặn giả mạo ID và chặn tự gửi liên hệ cho tin của chính mình với lỗi `400`).
  - **Tương thích ngược**: Các endpoint cũ (`/api/secure/interactions-receiver`, `/api/secure/interactions`, `/api/secure/interactions/property/{propertyId}`, `/api/secure/interactions/completed`, `/api/interaction-types`) vẫn được giữ nguyên hành vi để app Flutter hiện tại chạy bình thường trong thời gian chờ refactor Mobile.
- **Hợp đồng API mới**:
  - `GET /api/secure/seller/customers?propertyId=&status=&keyword=&page=1&limit=20` (JWT): trả `ResponseDTO.data` gồm `{ content: SellerCustomerSummary[], currentPage, totalItems, totalPages }`.
  - `GET /api/secure/seller/customers/{customerId}/activities?propertyId=` (JWT): trả lịch sử tương tác chi tiết của khách hàng đó trên tin của chủ nhà.
  - `POST /api/secure/seller/customers/completed` (JWT): đánh dấu hoàn tất xem nhà/tư vấn có kiểm tra chủ sở hữu tin.
  - `POST /api/secure/properties/{propertyId}/inquiries` (JWT, body `{ interactionTypeCode, interactionTypeId, message }`): khách mua tạo liên hệ/hẹn xem an toàn.
  - `GET /api/secure/chat/conversations` & `GET /api/secure/chat/properties/{propertyId}/messages?partnerId=` (JWT): đọc danh sách hội thoại và lịch sử tin nhắn chat qua REST.
- **Tệp tham chiếu**:
  - Backend Controllers: [SellerCustomerApiController.java](../../real-estate-backend/src/main/java/com/ndnt/controllers/api/customer/SellerCustomerApiController.java), [PropertyInquiryApiController.java](../../real-estate-backend/src/main/java/com/ndnt/controllers/api/customer/PropertyInquiryApiController.java), [ChatHistoryApiController.java](../../real-estate-backend/src/main/java/com/ndnt/controllers/api/chat/ChatHistoryApiController.java).
  - Backend Services (Interfaces & Impls): [SellerCustomerService.java](../../real-estate-backend/src/main/java/com/ndnt/services/interfaces/customer/SellerCustomerService.java) ([Impl](../../real-estate-backend/src/main/java/com/ndnt/services/impl/customer/SellerCustomerServiceImpl.java)), [PropertyInquiryService.java](../../real-estate-backend/src/main/java/com/ndnt/services/interfaces/customer/PropertyInquiryService.java) ([Impl](../../real-estate-backend/src/main/java/com/ndnt/services/impl/customer/PropertyInquiryServiceImpl.java)), [ChatMessagingService.java](../../real-estate-backend/src/main/java/com/ndnt/services/interfaces/chat/ChatMessagingService.java) ([Impl](../../real-estate-backend/src/main/java/com/ndnt/services/impl/chat/ChatMessagingServiceImpl.java)).
  - Centralized Exceptions & Handlers: [AuthExceptionHandler.java](../../real-estate-backend/src/main/java/com/ndnt/controlleradvices/AuthExceptionHandler.java), [InvalidDataExceptionHandler.java](../../real-estate-backend/src/main/java/com/ndnt/controlleradvices/InvalidDataExceptionHandler.java), `controlleradvices/exceptions/*`.
- **Việc cần thực hiện ở Flutter (`real_estate_frontend-mobile` — giai đoạn sau)**:
  - Thay `APIInteractionMixin.dart` và vòng lặp gom nhóm thủ công trong `lib/screens/seller/SellerCustomers.dart` bằng `CustomerRepository` gọi thẳng `GET /api/secure/seller/customers` và `POST /api/secure/properties/{propertyId}/inquiries` qua `ApiClient`.
  - Chuyển phần đồng bộ lịch sử chat trong `lib/services/chat/chat_interaction_sync.dart` sang `GET /api/secure/chat/conversations` và `/messages`.
- **Kết quả kiểm tra**:
  - Đã kiểm tra: Toàn bộ test suite Backend (`mvn test`) đạt **294/294 tests pass (0 failures, 0 errors)**; thư mục `model/` không có bất kỳ thay đổi nào.
  - Chưa kiểm tra: Tích hợp giao diện Quản lý khách hàng trên `real_estate_frontend-web` (sẽ thực hiện khi dựng màn hình Seller Customers trên Web).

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
