# RESEARCH RECOMMEND SEARCH — GỢI Ý BẤT ĐỘNG SẢN CÁ NHÂN HÓA THEO TÌM KIẾM & HÀNH VI

> Tài liệu nghiên cứu & thiết kế kiến trúc tính năng **Recommend Search / "For You" Feed** cho nền tảng `real-estate-platform`.
> **Trạng thái**: Đề xuất thiết kế (chưa triển khai mã nguồn). Thiết kế tận dụng tối đa hạ tầng sẵn có của dự án: **Spring Boot (`real-estate-backend`) + FastAPI & Qdrant (`real-estate-ai`) + Gemini Embedding + React Web (`real_estate_frontend-web`)**, đồng bộ sang Flutter ở giai đoạn sau.

---

## 1. Mục tiêu và bài toán

Khi người dùng tìm kiếm bất động sản (gõ từ khóa, chọn bộ lọc quận/phường, loại hình, mức giá, diện tích) hoặc tương tác (xem chi tiết, lưu yêu thích, nhắn tin cho chủ nhà), hệ thống cần **học nhanh sở thích theo thời gian thực** (tương tự cơ chế "For You" của TikTok) để:

1. **Gợi ý nguồn cấp cá nhân hóa ("Dành cho bạn")** trên trang chủ và trang danh sách tin.
2. **Gợi ý truy vấn / bộ lọc tìm kiếm thông minh** khi người dùng quay lại thanh tìm kiếm.
3. **Gợi ý tin tương tự** ở trang chi tiết bất động sản.
4. **Giải thích lý do gợi ý** ngắn gọn trên thẻ tin (ví dụ: *"Phù hợp tìm kiếm căn hộ Quận 7"*, *"Tương tự tin bạn đã lưu"*).

### Đặc thù của Bất động sản khác với TikTok
- **Ràng buộc nghiệp vụ chặt (Hard/Soft Constraints)**: Người tìm *thuê phòng trọ 5 triệu ở Quận 7* sẽ không muốn thấy *biệt thự bán 30 tỷ ở Thủ Đức* dù văn phong mô tả tương đồng. Do đó không thể chỉ dùng Cosine Similarity thuần túy mà phải kết hợp khớp **loại giao dịch (Mua/Thuê)**, **biên độ giá (±25–30%)** và **vị trí địa lý**.
- **Tính thời điểm ngắn (Short-lived Intent)**: Nhu cầu tìm nhà thường tập trung trong vài ngày đến vài tuần và thay đổi nhanh khi người dùng đổi khu vực hoặc ngân sách → cần **Time Decay** mạnh.
- **Vòng đời tin ngắn & chính sách hiển thị**: Chỉ gợi ý các tin đang ở trạng thái `PUBLISHED` (loại bỏ `PENDING`, `REJECTED`, `DELETED` và không gợi ý tin do chính người dùng đăng).

---

## 2. Kiến trúc tổng thể (Hybrid 3 tầng: Signals → Retrieval → Ranking)

```mermaid
flowchart LR
    U["Client Web / Mobile"] -->|1. Log hành vi async| BE["Spring Boot Backend"]
    U -->|2. Yêu cầu Feed / Gợi ý| BE
    BE --> DB[("MySQL / PostgreSQL\nuser_behavior_event\nfavorite / interaction")]
    BE -->|3. Gửi profile + seed IDs| AI["FastAPI AI Service"]
    AI --> QD[("Qdrant Vector DB\nProperty Embeddings")]
    AI -->|4a. Vector Retrieval| CAND["Tập ứng viên\n50–100 tin"]
    DB -->|4b. Item-CF & Freshness| CAND
    CAND --> RANK["Tầng Ranking\nHybrid Score + Soft Filter + MMR"]
    RANK -->|5. Top-K Property IDs + Reason| BE
    BE -->|6. Kiểm tra PUBLISHED & Hydrate DTO| U
```

**Phân tách trách nhiệm rõ ràng giữa 2 backend:**
- **`real-estate-backend` (Spring Boot)**: Thu nhận sự kiện hành vi, quản lý `user_id` / `session_id`, lưu DB, kiểm tra chính sách hiển thị (`PUBLISHED`), gắn DTO chi tiết (giá, ảnh, trạng thái yêu thích) và làm **fallback** khi AI service chậm hoặc gián đoạn.
- **`real-estate-ai` (FastAPI + Qdrant)**: Tái sử dụng sẵn **Qdrant collection** và **Gemini Embedding** từ luồng Chatbot RAG để tính **User Interest Vector**, truy hồi ứng viên tốc độ cao, chấm điểm kết hợp (Hybrid Reranking) và đa dạng hóa bằng **MMR**.

---

## 3. Thiết kế dữ liệu thu thập hành vi (Implicit Feedback)

### 3.1. Bảng trọng số tín hiệu hành vi

Thay vì yêu cầu người dùng đánh giá sao, hệ thống dùng **phản hồi ngầm (Implicit Feedback)**:

| Loại sự kiện (`event_type`) | Ý nghĩa | Trọng số gốc ($w_0$) | Ghi chú thu thập |
|---|---|---:|---|
| `SEARCH` | Gửi từ khóa hoặc áp dụng bộ lọc tìm kiếm | `+1.5` | Lưu `search_query` + `filters_json` |
| `VIEW` | Mở trang chi tiết bất động sản | `+1.0` | Deduplicate trong 5 phút / cùng tin |
| `DWELL` | Ở lại xem chi tiết ≥ 30 giây hoặc xem ảnh | `+2.0` | Gửi 1 lần khi rời trang hoặc qua mốc 30s |
| `FAVORITE` | Lưu tin vào mục yêu thích | `+4.0` | Đồng bộ từ `favorite_property` |
| `UNFAVORITE` | Bỏ lưu yêu thích | `-2.0` | Giảm mạnh sở thích với cụm tin này |
| `INQUIRY` / `CHAT` | Gửi liên hệ hẹn xem hoặc mở chat với seller | `+6.0` | Tín hiệu chuyển đổi mạnh nhất |
| `SKIP` | Tin hiển thị trên feed nhưng bỏ qua nhanh (< 2s) | `-0.5` | Tùy chọn ở Giai đoạn 2 |

### 3.2. Schema đề xuất (MySQL / PostgreSQL)

```sql
CREATE TABLE user_behavior_event (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NULL,
    session_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(24) NOT NULL,
    property_id INT NULL,
    search_query VARCHAR(500) NULL,
    filters_json JSON NULL,
    dwell_ms INT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_ube_user_time (user_id, created_at DESC),
    INDEX idx_ube_session_time (session_id, created_at DESC),
    INDEX idx_ube_property_event (property_id, event_type, created_at DESC)
);
```

- **Hỗ trợ khách vãng lai (Cold Start)**: Luôn sinh `session_id` (UUID lưu ở `localStorage` / cookie). Khi người dùng đăng nhập, thực hiện `UPDATE user_behavior_event SET user_id = ? WHERE session_id = ? AND user_id IS NULL` để không mất lịch sử tìm kiếm trước khi đăng nhập.
- **Tận dụng dữ liệu sẵn có**: Không cần nhân bản bảng `favorite_property` hay `interaction`; có thể đọc kết hợp trực tiếp hoặc ghi song song sự kiện khi người dùng thao tác.

---

## 4. Thiết kế thuật toán 3 tầng

### 4.1. Tầng 1 — Suy giảm theo thời gian (Time Decay)

Hành vi càng gần hiện tại càng phản ánh đúng nhu cầu tức thời (cốt lõi giúp gợi ý "bắt gu" nhanh như TikTok):

$$w_i(t) = w_{0,i} \cdot e^{-\lambda \cdot \Delta t_i}, \qquad \lambda = \frac{\ln 2}{H}$$

Trong đó:
- $\Delta t_i$: khoảng thời gian từ lúc xảy ra hành vi $i$ đến hiện tại (tính theo giờ hoặc ngày).
- $H$ (*Half-life*): chu kỳ bán rã, đề xuất $H = 72\text{ giờ}$ (3 ngày) cho tìm kiếm/lượt xem và $H = 168\text{ giờ}$ (7 ngày) cho `FAVORITE`/`CHAT`. Sau $H$ giờ, trọng số của sự kiện giảm còn một nửa.

### 4.2. Tầng 2 — Retrieval đa nguồn (Candidate Generation: ~50–100 ứng viên)

Kết hợp 3 nguồn ứng viên để đảm bảo vừa đúng gu, vừa có tính cộng đồng, vừa không bị "mù" tin mới:

#### Nguồn A — Vector Content-Based trên Qdrant (chiếm ~60% ứng viên)
Mỗi tin BĐS $p$ đã có vector embedding $\mathbf{v}_p \in \mathbb{R}^d$ lưu trong Qdrant (tạo từ tiêu đề, loại hình, loại giao dịch, quận/phường, mô tả, pháp lý, khoảng giá).

1. **Tạo User Interest Vector ($\mathbf{u}$)** từ tối đa $N = 20$ sự kiện gần nhất có trọng số dương:
   - Với sự kiện gắn với `property_id`: lấy sẵn vector $\mathbf{v}_{p_i}$ từ Qdrant (không tốn chi phí gọi model embedding).
   - Với sự kiện `SEARCH` có `search_query` gần nhất: nhúng `search_query` thành vector $\mathbf{v}_{q_i}$ (cache theo chuỗi đã chuẩn hóa).
   - Tổng hợp trung bình có trọng số và chuẩn hóa $L_2$:

$$\mathbf{u} = \frac{\sum_{i=1}^{N} w_i(t) \cdot \mathbf{v}_i}{\left\| \sum_{i=1}^{N} w_i(t) \cdot \mathbf{v}_i \right\|_2}$$

2. **Truy vấn Qdrant**: Tìm Top-60 vector có độ tương đồng Cosine lớn nhất với $\mathbf{u}$, áp dụng **Qdrant Payload Filter** bắt buộc:
   - `status == "PUBLISHED"`
   - `owner_id != current_user_id`
   - Loại trừ các `property_id` đã bị `UNFAVORITE` hoặc mới bấm xem trong vài phút gần đây (tùy ngữ cảnh màn hình).

#### Nguồn B — Item-based Collaborative Filtering (chiếm ~25% ứng viên)
Từ ma trận tương tác ngầm `User × Property` (tổng hợp từ `favorite_property`, `interaction` và `user_behavior_event` trong 30 ngày gần nhất), tính độ tương đồng giữa hai bất động sản $(p, q)$ bằng Cosine Similarity:

$$\text{Sim}_{\text{cf}}(p, q) = \frac{\sum_{u \in U_{pq}} r_{u,p} \cdot r_{u,q}}{\sqrt{\sum_{u \in U_p} r_{u,p}^2} \cdot \sqrt{\sum_{u \in U_q} r_{u,q}^2}}$$

- Tính offline định kỳ (cron job mỗi 6–12 giờ hoặc mỗi đêm) lưu bảng `property_co_similarity(property_id, related_property_id, score)` (chỉ giữ Top-20 tin liên quan cho mỗi tin để truy vấn tức thì trong vài ms).
- Khi gợi ý cho user $u$, lấy các tin gần nhất user đã `VIEW`/`FAVORITE`/`CHAT` và mở rộng ra các tin liên quan có $\text{Sim}_{\text{cf}}$ cao nhất.

#### Nguồn C — Exploration & Freshness (chiếm ~15% ứng viên)
- Lấy thêm các tin mới đăng trong 7 ngày gần nhất hoặc có tỷ lệ quan tâm (CTR / lượt lưu) cao trong cùng loại giao dịch / thành phố để:
  - Giải quyết **Cold Start** cho tin mới đăng (chưa có ai tương tác vẫn có cơ hội tiếp cận người dùng).
  - Tạo yếu tố **khám phá (Exploration)** tương tự TikTok để phát hiện sở thích mới.

### 4.3. Tầng 3 — Hybrid Ranking, Ràng buộc BĐS & Đa dạng hóa (MMR)

#### Bước 1: Chấm điểm tổng hợp (Hybrid Score)
Với mỗi ứng viên $p$ trong tập 50–100 tin:

$$\text{Score}(u, p) = \alpha \cdot \text{Sim}_{\text{vec}}(u, p) + \beta \cdot \text{Match}_{\text{domain}}(u, p) + \gamma \cdot \text{Score}_{\text{cf}}(u, p) + \delta \cdot \text{Freshness}(p)$$

Đề xuất bộ trọng số khởi điểm (có thể tinh chỉnh qua offline benchmark):
- $\alpha = 0.40$ — Độ tương đồng ngữ nghĩa vector từ Qdrant ($\in [0, 1]$).
- $\beta = 0.35$ — Độ khớp ràng buộc nghiệp vụ BĐS ($\in [0, 1]$), tính từ hồ sơ bộ lọc gần nhất của user:
  - Khớp **loại giao dịch** (Mua bán / Cho thuê): `+0.40` (nếu ngược hẳn loại giao dịch → nhân phạt `0.3`).
  - Khớp **tầm giá** (nằm trong `[0.75 * P_pref, 1.25 * P_pref]`): `+0.30` (giảm dần tuyến tính ngoài biên độ).
  - Khớp **khu vực** (cùng phường `+0.20`, cùng quận `+0.15`, quận lân cận `+0.08`).
  - Khớp **loại hình BĐS** (căn hộ / nhà phố / đất nền...): `+0.10`.
- $\gamma = 0.15$ — Điểm lọc cộng tác Item-CF chuẩn hóa về $[0, 1]$ (khi dữ liệu chưa đủ dày, tự động dồn trọng số về $\alpha$ và $\beta$).
- $\delta = 0.10$ — Độ mới của tin: $\text{Freshness}(p) = e^{-0.05 \cdot \text{age\_days}(p)}$.

#### Bước 2: Đa dạng hóa kết quả bằng MMR (Maximal Marginal Relevance)
Tránh trường hợp Top-10 hiển thị 10 căn hộ cùng 1 dự án / cùng 1 chủ tin:

$$p^* = \arg\max_{p \in R \setminus S} \left[ \lambda_{\text{mmr}} \cdot \text{Score}(u, p) - (1 - \lambda_{\text{mmr}}) \cdot \max_{q \in S} \text{Sim}_{\text{vec}}(p, q) \right]$$

- Đề xuất $\lambda_{\text{mmr}} = 0.75$ (ưu tiên độ liên quan 75%, đa dạng 25%).
- Giới hạn cứng bổ sung (*business cap*): tối đa 2 tin cùng `owner_id` trong cùng 1 trang 12 tin.

---

## 5. Hợp đồng API đề xuất

### 5.1. Ghi nhận hành vi người dùng (Public + Optional JWT)
- **Endpoint**: `POST /api/events/behavior`
- **Headers**: `Authorization: Bearer <jwt>` (tùy chọn), `X-Session-Id: <uuid>` (bắt buộc với khách chưa đăng nhập).
- **Request body**:
```json
{
  "eventType": "SEARCH",
  "propertyId": null,
  "searchQuery": "căn hộ 2 phòng ngủ quận 7 dưới 4 tỷ",
  "filters": {
    "categoryCode": "BUY",
    "districtId": 7,
    "minPrice": 2000000000,
    "maxPrice": 4000000000
  },
  "dwellMs": null
}
```
- **Response**: `202 Accepted` (ghi bất đồng bộ, không chặn thao tác tìm kiếm hay mở trang của người dùng).

### 5.2. Lấy nguồn cấp gợi ý cá nhân hóa ("Dành cho bạn")
- **Endpoint**: `GET /api/recommendations/feed?limit=12&page=1`
- **Headers**: `Authorization: Bearer <jwt>` (tùy chọn), `X-Session-Id: <uuid>`.
- **Response `200 OK`**:
```json
{
  "data": {
    "strategy": "hybrid_vector_cf_mmr",
    "items": [
      {
        "property": { "id": 105, "title": "Căn hộ 2PN Phú Mỹ Hưng...", "price": 3600000000 },
        "score": 0.89,
        "reason": "Phù hợp tìm kiếm căn hộ Quận 7 gần đây"
      }
    ]
  }
}
```

### 5.3. Lấy bất động sản tương tự (Trang chi tiết tin)
- **Endpoint**: `GET /api/recommendations/similar/{propertyId}?limit=6`
- Kết hợp trực tiếp vector của `propertyId` trên Qdrant + cùng `category` + biên độ giá `±30%` + Item-CF.

### 5.4. Gợi ý truy vấn tìm kiếm cá nhân hóa (Search Autocomplete)
- **Endpoint**: `GET /api/search/suggestions?q=quan 7&limit=6`
- Trộn 2 nguồn: lịch sử tìm kiếm gần nhất của chính user (`SEARCH` events) + cụm từ tìm kiếm phổ biến / tên quận, phường, loại hình.

### 5.5. Nội bộ Spring Boot → FastAPI
- **Endpoint nội bộ**: `POST {AI_BASE_URL}/internal/recommendations/rank`
- Spring Boot gửi danh sách sự kiện gần nhất (`recent_events`: `property_ids`, `search_queries`, `weights`, `inferred_filters`) và `exclude_property_ids`; FastAPI tính User Vector, query Qdrant, chạy MMR và trả về danh sách `[{ property_id, score, reason }]` trong thời gian mục tiêu **< 250ms**.

---

## 6. Xử lý Cold Start, Cache và Fallback

| Tình huống | Chiến lược xử lý |
|---|---|
| **User mới tinh** (chưa đăng nhập, chưa tìm kiếm) | Trả về tin `PUBLISHED` mới nhất + có lượt lưu/tương tác cao nhất (`strategy: "popular_fresh"`). |
| **Khách vãng lai đã tìm 1–2 lần** | Tính gợi ý ngay theo `X-Session-Id` ngay từ lần tìm kiếm đầu tiên. |
| **Khách vừa đăng nhập** | Tự động gộp sự kiện từ `X-Session-Id` vào `user_id` ở Backend. |
| **FastAPI / Qdrant chậm (> 400ms) hoặc lỗi** | Circuit breaker / timeout ở Spring Boot → fallback sang SQL query lọc theo quận/loại giao dịch/tầm giá gần nhất trong `user_behavior_event`, đảm bảo UI không bao giờ lỗi trắng. |
| **Tối ưu hiệu năng** | Cache kết quả `feed` theo `(userId|sessionId)` với TTL 3–5 phút; tự xóa cache ngay khi user phát sinh sự kiện mạnh (`SEARCH`, `FAVORITE`, `INQUIRY`, `CHAT`). |

---

## 7. Đánh giá chất lượng (Phục vụ Khóa luận)

Để chứng minh hiệu quả thuật toán trong báo cáo khóa luận, cần xây dựng kịch bản đánh giá **Offline** (trên tập lịch sử tương tác tách theo thời gian: 80% cũ để tạo profile, 20% mới làm ground-truth) và **Online**:

### 7.1. Chỉ số Offline (Ablation Study)
So sánh 4 cấu hình trên cùng tập dữ liệu:
1. **Baseline**: Tin mới nhất (`ORDER BY id DESC`) / lọc SQL truyền thống.
2. **Content-Based Vector**: Qdrant Cosine Similarity không có Time Decay.
3. **Vector + Time Decay + Domain Constraints**: Thêm suy giảm thời gian và ràng buộc giá/quận/loại giao dịch.
4. **Full Hybrid + MMR**: Thêm Item-CF và đa dạng hóa MMR.

Các chỉ số đo lường:
- **Precision@K** & **Recall@K** ($K \in \{5, 10\}$): Tỷ lệ tin gợi ý trúng tin người dùng thực sự xem/lưu.
- **NDCG@10** (*Normalized Discounted Cumulative Gain*): Đánh giá chất lượng thứ hạng (tin người dùng thích đứng càng cao điểm càng lớn).
- **MRR** (*Mean Reciprocal Rank*): Vị trí trung bình của tin phù hợp đầu tiên.
- **ILD** (*Intra-List Diversity*): Độ đa dạng trung bình giữa các cặp tin trong Top-10 (chứng minh hiệu quả của MMR).
- **Latency (P50 / P95)**: Thời gian phản hồi đầu cuối của API gợi ý.

### 7.2. Chỉ số Online (Khi triển khai thực tế)
- **CTR (Click-Through Rate)**: Tỷ lệ người dùng bấm vào tin từ khối *"Dành cho bạn"*.
- **Save / Favorite Rate**: Tỷ lệ lưu tin từ danh sách gợi ý.
- **Inquiry / Chat Conversion Rate**: Tỷ lệ nhắn tin hoặc gửi liên hệ từ tin gợi ý.

---

## 8. Lộ trình triển khai đề xuất

- **Giai đoạn 1 — MVP (Khuyến nghị triển khai trước)**:
  1. Tạo bảng `user_behavior_event` + endpoint `POST /api/events/behavior` ở `real-estate-backend`.
  2. Xây dựng endpoint `/internal/recommendations/rank` ở `real-estate-ai` dùng **User Interest Vector (Time Decay) + Qdrant Cosine Search + Soft Domain Constraints + MMR**.
  3. Mở `GET /api/recommendations/feed` và `GET /api/recommendations/similar/{id}` ở Spring Boot (kèm fallback SQL).
  4. Tích hợp gửi event tìm kiếm/xem tin và hiển thị khối **"Gợi ý dành cho bạn"** trên `real_estate_frontend-web`.
- **Giai đoạn 2 — Nâng cấp Hybrid**:
  1. Thêm job tính ma trận **Item-based Collaborative Filtering** (`property_co_similarity`) từ `favorite_property`, `interaction` và `user_behavior_event`.
  2. Bổ sung `GET /api/search/suggestions` cho thanh tìm kiếm và cơ chế Exploration 15%.
- **Giai đoạn 3 — Đánh giá & Đồng bộ Mobile**:
  1. Chạy benchmark Offline (Baseline vs Hybrid + MMR) lấy bảng số liệu & biểu đồ cho khóa luận.
  2. Cập nhật tài liệu bàn giao [WEB_TO_MOBILE_HANDOFF.md](../handoffs/WEB_TO_MOBILE_HANDOFF.md) để triển khai đồng bộ lên `real_estate_frontend-mobile`.
