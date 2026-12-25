# Đặc tả yêu cầu chức năng Chatbot AI hỏi đáp nghiệp vụ (SRS)

> [!IMPORTANT]
> Tài liệu này ghi nhận toàn bộ yêu cầu nghiệp vụ và kỹ thuật đã thống nhất với khách hàng cho chức năng **Chatbot AI hỏi đáp về nghiệp vụ** thuộc hệ thống **PharmacyManagementSOA** (Phase 1 — Read-only RAG). Mọi thay đổi mã nguồn sau này phải bám sát phạm vi, ma trận phân quyền và tiêu chí nghiệm thu tại đây.

---

## 1. Thông tin tài liệu & Tổng quan nghiệp vụ

### 1.1. Thông tin tài liệu

| Thuộc tính | Giá trị |
|---|---|
| Mã tài liệu | `AI-CHAT-REQ-001` |
| Phiên bản | `1.0 — Chốt yêu cầu` |
| Ngày cập nhật | `2026-12-25` |
| Trạng thái | Đã xác nhận với khách hàng (qua phỏng vấn yêu cầu 4 vòng) |
| Hệ thống áp dụng | `PharmacyManagementSOA` |
| Tài liệu liên quan | [QUY_UOC_TAI_LIEU.md](./QUY_UOC_TAI_LIEU.md), [Business-Functions-Inventory.md](./api/Business-Functions-Inventory.md), [Business-Rules-v1.1-proposal.md](./api/Business-Rules-v1.1-proposal.md), [API-Contract-v1.1-proposal.md](./api/API-Contract-v1.1-proposal.md), [services.conf](../scripts/services.conf), [start-all.ps1](../scripts/start-all.ps1), [.env.example](../.env.example) |

### 1.2. Bối cảnh hiện tại của hệ thống

Hệ thống `PharmacyManagementSOA` hiện gồm:

- **Kiến trúc backend SOA:** 6 microservice nghiệp vụ viết bằng **Java 17 / Play Framework 3.0 / sbt** (`auth-service` `9001`/`9011`, `catalog-service` `9002`/`9012`, `inventory-service` `9003`/`9013`, `purchase-service` `9004`/`9014`, `sales-service` `9005`/`9015`, `report-service` `9006`/`9016`), đăng ký động qua **HashiCorp Consul** (`8500`) và đi qua **API Gateway** (`9000`).
- **Cơ sở dữ liệu:** **SQL Server** dùng chung cơ sở dữ liệu `PharmacyManagementSOA`, chia 5 logical schema (`auth`, `catalog`, `purchase`, `inventory`, `sales`).
- **Frontend:** Ứng dụng **MPA (Multi-Page Application)** chạy bằng Node.js + Express (`8080`), gồm `frontend/index.html` (đăng nhập) và **56 trang HTML** trong `frontend/src/pages/` (`auth/`, `dashboard/`, `sales/`, `purchase/`, `inventory/`, `catalog/`, `reports/`, `admin/`). Giao diện dùng Vanilla HTML + Vanilla JS ES Modules (`type="module"`), Tailwind CSS CDN, Google Material Symbols Outlined, Font Awesome 6.4 (ở một số trang như `pos.html`) và Chart.js CDN. Tất cả các trang sau đăng nhập dùng chung `frontend/src/layouts/MainLayout.js`.
- **Thực trạng AI/Chatbot:** Chưa có service, API, bảng DB hay cấu hình LLM nào trong mã nguồn; hiện chỉ có định hướng dài hạn trong báo cáo tiến độ (`AI Chatbot hỗ trợ tra cứu nghiệp vụ`).

### 1.3. Mục tiêu nghiệp vụ

Xây dựng trợ lý **Chatbot AI hỏi đáp nghiệp vụ** nội bộ giúp nhân viên nhà thuốc (`AD`, `WH`, `SP`):

1. Tra cứu nhanh quy trình, quy định và hướng dẫn thao tác hệ thống ngay tại màn hình đang làm việc mà không phải tìm kiếm thủ công trong tài liệu dài.
2. Giảm sai sót vận hành ở các nghiệp vụ nhạy cảm như **FEFO**, bán thuốc kê đơn (`RX`/`CONTROLLED`), chuyển kho giữa chi nhánh, kiểm kê (`Stocktake`), điều chỉnh tồn kho, xử lý lô sắp hết hạn và hoàn trả.
3. Đảm bảo tính chính xác và tuân thủ phân quyền: **chỉ trả lời dựa trên tài liệu nghiệp vụ chính thức được phép xem theo vai trò và chi nhánh**, bắt buộc trích dẫn nguồn và từ chối suy diễn khi không có thông tin.
4. Cho phép Quản trị viên (`AD`) chủ động bổ sung, cập nhật và bật/tắt tài liệu quy trình (`MD`, `PDF`, `DOCX`) qua giao diện quản trị để kho tri thức luôn đồng bộ với vận hành thực tế.

---

## 2. Phạm vi dự án & Lộ trình phân kỳ

### 2.1. Trong phạm vi Phase 1 (Chỉ đọc — Read-only RAG)

- Giải đáp **quy trình, quy định nghiệp vụ và hướng dẫn thao tác** trên cả 6 phân hệ hiện có:
  - **Auth:** đăng nhập, làm mới phiên, đổi chi nhánh hiện hành, quản trị người dùng, vai trò/quyền, khóa/mở khóa tài khoản.
  - **Catalog:** quản lý thuốc, đơn vị quy đổi, nhóm thuốc, phân loại `OTC`/`RX`/`CONTROLLED`, mã vạch, nhà cung cấp, khách hàng/tích điểm, giá bán, ngưỡng tồn tối thiểu (`min-stock`), cấu hình hệ thống.
  - **Purchase:** đơn đặt hàng (`PO`), gợi ý đặt hàng tồn thấp, phiếu nhập hàng, trả hàng nhà cung cấp, thanh toán và công nợ NCC.
  - **Sales:** ca bán hàng, hóa đơn, phân bổ lô **FEFO**, đơn thuốc bắt buộc với `RX`/`CONTROLLED`, khuyến mãi, xác nhận thanh toán, hủy hóa đơn, trả hàng khách.
  - **Inventory:** tồn theo lô, khóa/mở khóa lô, thẻ kho (`Ledger`), chuyển kho hai chiều và yêu cầu chuyển kho, kiểm kê (`Stocktake`), điều chỉnh tồn, hủy thuốc, cảnh báo hạn dùng và tồn thấp.
  - **Report:** cách xem/xuất báo cáo doanh thu, lợi nhuận, thuốc bán, sổ đơn thuốc, nhập hàng, công nợ NCC, tồn kho, hạn dùng, chuyển kho và so sánh chi nhánh.
- Lưu trữ bền vững lịch sử hội thoại nhiều phiên theo tài khoản trong SQL Server (schema `ai`).
- Gợi ý câu hỏi nhanh theo vai trò và màn hình đang mở.
- Quản trị kho tri thức (upload, sửa metadata, bật/tắt, xóa, re-index) dành riêng cho `AD`.
- Sử dụng **Google Gemini API** (sinh câu trả lời + embedding) và lưu vector embedding trong SQL Server.
- Tách microservice mới `ai-service` (Java 17 / Play Framework 3.0) tích hợp đầy đủ với Consul và API Gateway.

### 2.2. Ngoài phạm vi Phase 1 (Out of Scope)

Để tránh trượt phạm vi và giữ ổn định tiến độ, các hạng mục sau **không** nằm trong Phase 1:

- Truy vấn dữ liệu vận hành thực tế (ví dụ: *"Hôm nay chi nhánh A doanh thu bao nhiêu?"*, *"Thuốc X còn bao nhiêu hộp ở lô nào?"*).
- Thực thi thao tác ghi/tạo chứng từ qua hội thoại (tạo đơn nháp, lập phiếu chuyển kho, duyệt kiểm kê, xuất báo cáo thay người dùng).
- Tư vấn chẩn đoán bệnh, kê đơn hoặc thay thế quyết định chuyên môn y khoa của dược sĩ/bác sĩ.
- Mở kênh hỏi đáp công khai cho khách hàng/bệnh nhân bên ngoài.
- Streaming câu trả lời theo thời gian thực (**SSE**).
- Cơ chế đánh giá phản hồi người dùng (Like/Dislike kèm ghi chú) và modal xem trước toàn văn đoạn quy định gốc khi bấm vào trích dẫn (Phase 1 hiển thị trích dẫn dạng tên tài liệu + mục quy định).
- Bộ lọc dữ liệu nhạy cảm/PII chuyên sâu và đồng bộ Audit Log quản trị kho tri thức sang `auth-service`.
- Triển khai Vector Database bên ngoài (Qdrant, Chroma, pgvector...) ngoài hạ tầng `SQL Server + Consul` hiện có.

### 2.3. Định hướng mở rộng Phase 2 (Thiết kế mở)

Phase 2 dự kiến bổ sung khả năng **tra cứu dữ liệu vận hành live theo vai trò và chi nhánh** (ví dụ qua tool-calling/function-calling của Gemini gọi REST API nội bộ hoặc API của `catalog-service`, `inventory-service`, `sales-service`, `purchase-service`, `report-service`, luôn chuyển tiếp JWT và `BranchContext` của người hỏi).

Để sẵn sàng mở rộng mà không phải viết lại `ai-service`, Phase 1 phải thiết kế sẵn:

- Tách riêng thành phần **`IntentRouter`** (phân loại ý định: `KNOWLEDGE_QA`, `CLARIFICATION`, `OUT_OF_SCOPE`, `FORBIDDEN_ROLE`, và chừa chỗ cho `LIVE_DATA_QUERY` ở Phase 2).
- Tách riêng giao diện **`RetrievalStrategy`** (Phase 1 cài đặt `HybridRagRetrievalStrategy`; Phase 2 bổ sung `ServiceToolRetrievalStrategy`).
- Truyền xuyên suốt đối tượng **`BranchContext`** (`userId`, `role`, `branchIds`, `resolvedBranchId`) từ controller xuống lớp orchestration.

---

## 3. Đối tượng sử dụng, Ma trận phân quyền (RBAC) & Đa chi nhánh

### 3.1. Cơ chế xác thực & ngữ cảnh danh tính

Hệ thống tái sử dụng hoàn toàn cơ chế JWT hiện có của `auth-service`, `api-gateway` và `shared/security/JwtAuthenticationFilter.java`:

- **Access Token JWT (HMAC256, TTL 15 phút):** chứa các claims `sub`, `userId`, `role`, `branch_ids`, `current_branch_id` (tùy chọn), `jti`, `iss`, `aud`, `iat`, `exp`. Lưu ý: JWT **không** chứa danh sách `permissions`; Gateway và các service nghiệp vụ phân quyền dựa trên `role` và `branch_ids`.
- **Header do API Gateway chuyển tiếp:** `Authorization`, `X-Request-Id`, `X-User-Id`, `X-User-Role`, `X-Branch-Id` (ưu tiên header từ client sau khi kiểm tra thuộc `branch_ids`, fallback về `current_branch_id` trong JWT).
- **Bảo vệ 2 lớp:** kiểm tra `role` tại `api-gateway` (route policy) **và** xác thực lại JWT + `role` + `BranchContext` độc lập tại `ai-service`.

### 3.2. Ma trận phân quyền chức năng & phạm vi tri thức

| Chức năng / Phạm vi tri thức | `AD` (Quản trị viên) | `WH` (Nhân viên kho) | `SP` (Nhân viên bán hàng / Dược sĩ) |
|---|:---:|:---:|:---:|
| Hỏi đáp quy trình qua Floating Widget & trang toàn màn hình | Có | Có | Có |
| Quản lý lịch sử phiên hội thoại **của chính mình** | Có | Có | Có |
| Xem lịch sử hội thoại của người dùng khác | Không | Không | Không |
| Xem gợi ý câu hỏi nhanh (`Quick Prompts`) theo vai trò/trang | Có | Có | Có |
| Truy cập tri thức quy trình **Quản trị** (users, roles, permissions, system config, profit, branch comparison) | Có | Không | Không |
| Truy cập tri thức quy trình **Kho & Nhập hàng** (`PO`, phiếu nhập, trả NCC, công nợ NCC, lô, chuyển kho, kiểm kê, điều chỉnh, hủy thuốc, cảnh báo hạn dùng) | Có | Có | Không (trừ phần giao thoa bán hàng như FEFO khi xuất bán) |
| Truy cập tri thức quy trình **Bán hàng** (ca bán hàng, hóa đơn, FEFO khi bán, đơn thuốc `RX`/`CONTROLLED`, khuyến mãi, trả hàng khách) | Có | Không (trừ phần giao thoa hoàn tồn khi hủy/trả) | Có |
| Truy cập tri thức quy trình **Danh mục & Báo cáo dùng chung** | Có | Theo phạm vi `WH` | Theo phạm vi `SP` |
| Truy cập tài liệu **Chung toàn chuỗi** (`BranchId IS NULL`) | Có | Có | Có |
| Truy cập tài liệu **Riêng chi nhánh** (`BranchId = X`) | Có (theo `resolvedBranchId` hoặc toàn chuỗi) | Chỉ khi `X = resolvedBranchId` | Chỉ khi `X = resolvedBranchId` |
| Truy cập trang & API **Quản trị Kho tri thức** (CRUD, upload, bật/tắt, xóa, re-index) | Có | Không (`403`) | Không (`403`) |

> [!NOTE]
> Quy tắc cá nhân hóa theo vai trò: mỗi tài liệu trong kho tri thức phải khai báo rõ tập `RoleCode` được phép truy cập (`AD`, `WH`, `SP`). Khi truy xuất RAG, hệ thống thực hiện **pre-filter cứng ở tầng SQL** trước khi xếp hạng ngữ nghĩa — mô hình Gemini **không bao giờ** nhận được đoạn văn bản (`chunk`) từ tài liệu mà vai trò hoặc chi nhánh của người hỏi không có quyền xem.

### 3.3. Quy tắc `BranchContext` cho Chatbot AI

Áp dụng đồng nhất với `shared/src/main/java/security/BranchContext.java`:

1. Nếu client gửi header `X-Branch-Id`: giá trị phải là số nguyên dương và **thuộc `identity.branch_ids`**. Nếu không hợp lệ hoặc ngoài phạm vi được gán → trả **`403 BRANCH_FORBIDDEN`**.
2. Nếu client **không** gửi `X-Branch-Id`:
   - Vai trò `AD`: `resolvedBranchId = null` → được phép tra cứu tài liệu toàn chuỗi và mọi chi nhánh.
   - Vai trò `WH` hoặc `SP`: fallback về `current_branch_id` trong JWT. Nếu vẫn là `null` → trả **`403 BRANCH_REQUIRED`** và nhắc người dùng chọn chi nhánh làm việc trên giao diện.
3. Biểu thức lọc phạm vi chi nhánh đối với tài liệu tri thức:
   - Nếu `resolvedBranchId IS NULL` (chỉ áp dụng cho `AD`): không giới hạn `BranchId`.
   - Nếu `resolvedBranchId IS NOT NULL`: chỉ lấy tài liệu thỏa **`(d.BranchId IS NULL OR d.BranchId = :resolvedBranchId)`**.
4. Với câu trả lời, system prompt truyền kèm ngữ cảnh vai trò và tên/mã chi nhánh đang chọn để câu trả lời nhất quán (ví dụ: không hướng dẫn `SP` thao tác ở màn hình chỉ dành cho `AD`).

---

## 4. Yêu cầu chức năng chi tiết (Functional Requirements)

### `FR-01` — Hỏi đáp nghiệp vụ dựa trên RAG Grounding

- **Mô tả:** Hệ thống tiếp nhận câu hỏi tiếng Việt (có thể chứa thuật ngữ tiếng Anh chuyên ngành/mã hệ thống như `FEFO`, `PO`, `OTC`, `RX`, `CONTROLLED`, `Stocktake`, `Ledger`, `min-stock`) và sinh câu trả lời dựa hoàn toàn trên kho tri thức đã đánh chỉ mục.
- **Quy trình xử lý bắt buộc:**
  1. Chuẩn hóa câu hỏi và nhận diện nhanh câu hỏi ngoài phạm vi/prompt injection cơ bản.
  2. Lấy tối đa `6–10` lượt hội thoại gần nhất (`12–20` tin nhắn) của phiên để hiểu các đại từ quy chiếu (ví dụ: *"Còn bước duyệt phiếu đó thì sao?"*).
  3. Sinh vector embedding câu hỏi (có thể ghép ngữ cảnh lượt trước khi cần truy xuất lại) bằng **Gemini Embedding API**.
  4. **Pre-filter cứng** trong SQL Server (`ai.KnowledgeDocuments`, `ai.KnowledgeDocumentRoles`, `ai.DocumentChunks`): `IsActive = 1`, `IndexStatus = 'INDEXED'`, có `RoleCode = :callerRole`, thỏa quy tắc `BranchContext`.
  5. **Hybrid Search** trong `ai-service`: kết hợp điểm tương đồng ngữ nghĩa (**Cosine Similarity** trên embedding vector) và điểm khớp từ khóa tiếng Việt/thuật ngữ hệ thống (chuẩn hóa chữ thường, không dấu/có dấu, mã nghiệp vụ) để chọn top-K chunks (đề xuất `K = 5–8`, áp ngưỡng similarity tối thiểu để loại kết quả nhiễu).
  6. Ghép prompt chặt chẽ với chỉ dẫn RAG Grounding gửi sang **Google Gemini API** và trả về cấu trúc JSON gồm `content`, `answerType` và `citations` (mỗi trích dẫn ghi rõ tên tài liệu `documentTitle`, mục quy định `sectionTitle`, `documentId`, `chunkId`).
- **Ràng buộc trích dẫn:** Mọi câu trả lời loại `GROUNDED` bắt buộc có ít nhất 1 mục trong `citations` chỉ ra đúng tài liệu và tiêu đề mục đã cung cấp thông tin.

### `FR-02` — Kiểm soát độ chính xác & Xử lý tình huống biên

Hệ thống phải phân loại và phản hồi nhất quán theo 5 giá trị `answerType`:

| `answerType` | Tình huống kích hoạt | Hành vi mong đợi của Chatbot |
|---|---|---|
| `GROUNDED` | Tìm thấy thông tin đủ tin cậy trong các tài liệu người hỏi được phép xem | Trả lời súc tích, đúng quy trình từng bước (nếu là hướng dẫn thao tác), kèm trích dẫn nguồn & mục quy định. |
| `CLARIFICATION` | Câu hỏi mơ hồ hoặc trùng nhiều quy trình trong phạm vi vai trò (ví dụ: *"Hủy phiếu làm sao?"* có thể là hóa đơn, đơn đặt hàng PO, phiếu nhập hoặc phiếu điều chỉnh) | Liệt kê ngắn gọn các quy trình liên quan **phù hợp với vai trò người hỏi** và hỏi lại để người dùng chọn đúng nghiệp vụ. |
| `FORBIDDEN_ROLE` | Câu hỏi rõ ràng thuộc quy trình mà vai trò hiện tại không có quyền xem/thực hiện (ví dụ: `SP` hỏi cách cấu hình `min-stock`, quản lý `Users`/`Roles` hoặc báo cáo lợi nhuận `AD`) | Từ chối lịch sự, **không tiết lộ chi tiết quy trình nội bộ vượt quyền**, hướng dẫn liên hệ Quản trị viên (`AD`) hoặc bộ phận phụ trách. |
| `OUT_OF_SCOPE` | Câu hỏi không liên quan nghiệp vụ hệ thống (thời tiết, giải trí, lập trình...) hoặc yêu cầu **tư vấn chẩn đoán bệnh/kê đơn y khoa** hoặc yêu cầu **dữ liệu live** (ngoài phạm vi Phase 1) | Từ chối lịch sự, nêu rõ phạm vi hỗ trợ của Chatbot ở Phase 1 (chỉ giải đáp quy trình & quy định nghiệp vụ hệ thống) và gợi ý cách tra cứu phù hợp nếu có. |
| `NO_INFO` | Câu hỏi hợp lệ về nghiệp vụ nhưng kho tri thức hiện có (trong phạm vi quyền hạn) chưa có tài liệu hoặc điểm tương đồng dưới ngưỡng tin cậy | Thông báo rõ hệ thống chưa có tài liệu quy định chính thức về nội dung này, **không suy diễn/bịa quy định**, gợi ý liên hệ Quản lý chi nhánh hoặc `AD` để xác nhận/bổ sung tài liệu. |

- **Bộ nhớ hội thoại:** Gửi kèm tối đa **`6–10` lượt gần nhất** (cấu hình qua `AI_MAX_HISTORY_TURNS`, mặc định `8` lượt = `16` tin nhắn) trong cùng phiên để duy trì mạch hỏi đáp tự nhiên mà không vượt giới hạn ngữ cảnh/token.
- **Ngôn ngữ:** Trả lời mặc định bằng **tiếng Việt có dấu chuẩn**, giữ nguyên thuật ngữ/mã chuẩn của hệ thống (`FEFO`, `PO`, `OTC`, `RX`, `CONTROLLED`, `AD`/`WH`/`SP`, tên màn hình).

### `FR-03` — Quản lý phiên hội thoại & Lịch sử bền vững theo tài khoản

- Mỗi người dùng (`userId`) có thể tạo và quản lý **nhiều phiên hội thoại (`Conversations`)** độc lập, lưu bền vững trong SQL Server (`schema ai`).
- **Tự động đặt tiêu đề:** Khi nhận câu hỏi đầu tiên của phiên mới chưa có tiêu đề, hệ thống tự rút gọn tiêu đề từ câu hỏi (tối đa `80` ký tự) để hiển thị ở sidebar; người dùng có thể đổi tên thủ công sau đó.
- **Các thao tác quản lý:**
  - Tạo phiên chat mới.
  - Xem danh sách phiên có phân trang, sắp xếp theo thời gian cập nhật mới nhất (`UpdatedAt DESC`).
  - Tìm kiếm phiên theo tiêu đề.
  - Xem lại toàn bộ tin nhắn và trích dẫn nguồn của 1 phiên.
  - Xóa phiên (chỉ xóa phiên thuộc quyền sở hữu của `userId` hiện tại; khuyến nghị xóa mềm `IsDeleted = 1` hoặc xóa hẳn kèm cascade tin nhắn trong transaction — thống nhất rõ tại API contract là xóa cứng hoặc đánh dấu xóa để client không thấy lại).
- **Cô lập sở hữu:** Mọi truy vấn đọc/sửa/xóa phiên bắt buộc kiểm tra `Conversation.UserId = :callerUserId`. Truy cập phiên của người khác trả `404` (tránh lộ ID tồn tại).
- **Liên tục khi chuyển trang MPA:** Do frontend gồm 56 trang HTML độc lập, trình duyệt lưu `activeConversationId` (và trạng thái thu gọn/mở rộng panel widget) trong `sessionStorage` theo `userId` để khi nhân viên chuyển từ màn hình này sang màn hình khác, widget tự khôi phục đúng cuộc hội thoại đang mở.

### `FR-04` — Gợi ý câu hỏi nhanh theo vai trò & màn hình đang mở

Khi mở widget chat hoặc tạo phiên mới trên trang toàn màn hình, hệ thống hiển thị `3–5` gợi ý câu hỏi nhanh (`Quick Prompts`) dựa trên **`role`** của người dùng và **`pageContext`** (đường dẫn màn hình hiện tại). Các gợi ý **phải** tương ứng với tài liệu thuộc quyền vai trò đó.

| Nhóm màn hình (`pageContext`) | Vai trò áp dụng | Ví dụ gợi ý câu hỏi nhanh |
|---|---|---|
| `dashboard` | `AD`, `WH`, `SP` | *"Quy tắc phân bổ lô FEFO hoạt động thế nào?"*, *"Sự khác biệt giữa thuốc OTC, RX và CONTROLLED là gì?"* |
| `sales/*` (VD: `pos.html`, `prescriptions.html`, `returns.html`) | `SP`, `AD` | *"Khi nào hóa đơn bắt buộc phải gắn đơn thuốc?"*, *"Quy trình hủy hóa đơn và hoàn tồn thực hiện ra sao?"*, *"Điều kiện khách hàng được trả hàng là gì?"* |
| `inventory/*` (VD: `transfers.html`, `stocktakes.html`, `alerts.html`) | `WH`, `AD` | *"Nhận hàng chuyển kho bị thiếu cần ghi nhận những gì?"*, *"Các bước hoàn tất phiếu kiểm kê tồn kho?"*, *"Các mức cảnh báo hạn dùng trong hệ thống là gì?"* |
| `purchase/*` (VD: `orders.html`, `receipts.html`, `payments.html`) | `WH`, `AD` | *"Quy trình duyệt đơn đặt hàng (PO) và lập phiếu nhập?"*, *"Điều kiện để trả hàng nhà cung cấp?"*, *"Hệ thống kiểm soát thanh toán công nợ NCC thế nào?"* |
| `catalog/*` (VD: `drugs.html`, `prices.html`, `min-stock.html`) | Theo quyền (`AD` sửa; `WH`/`SP` tra cứu) | *"Cách quy đổi đơn vị tính cho thuốc?"*, *"Ngưỡng tồn tối thiểu (min-stock) có tác dụng gì?"* (`AD` xem thêm cách cấu hình) |
| `reports/*` | Theo vai trò (`AD`/`WH`/`SP`) | *"Ý nghĩa các chỉ số trong báo cáo doanh thu?"*; riêng `AD`: *"Lợi nhuận trong báo cáo được tính dựa trên giá vốn nào?"* |
| `admin/*` | Chỉ `AD` | *"Quy tắc khóa tài khoản khi đăng nhập sai?"*, *"Cách gán vai trò và phạm vi chi nhánh cho nhân viên?"* |
| `ai-chat/index.html` | `AD`, `WH`, `SP` | Bộ gợi ý tổng hợp theo vai trò của người dùng đang đăng nhập |

### `FR-05` — Nạp sẵn Bộ tri thức chuẩn (Seed Knowledge Base)

- Chuẩn bị sẵn một bộ tài liệu **Markdown** đã được rà soát, chuẩn hóa và tách rõ theo từng phân hệ nghiệp vụ (`Auth`, `Catalog`, `Purchase`, `Sales`, `Inventory`, `Report`, `Tổng quan & Thuật ngữ`), khai thác từ tài liệu hiện có (`docs/api/Business-Functions-Inventory.md`, `docs/api/Business-Rules-v1.1-proposal.md`) và biên tập thành SOP dễ hiểu, nhất quán.
- **Lưu ý phân biệt hiện trạng vs. đề xuất:** Khi biên tập Seed KB, chỉ đưa vào các quy tắc **đang áp dụng trong hệ thống** hoặc ghi chú rõ ràng nếu tính năng đang có giới hạn kỹ thuật; không trộn lẫn quy tắc đề xuất chưa triển khai gây hiểu nhầm cho nhân viên.
- Cơ chế nạp khởi tạo (seed script/runner) phải **idempotent** (chạy lặp lại không tạo trùng bản ghi tài liệu hoặc chunk).
- Mỗi tài liệu seed được gắn sẵn metadata chính xác (`Category`, `Roles`, `BranchId = NULL`, `SourceType = 'SEED'`, `IsActive = 1`).

### `FR-06` — Quản trị Kho tri thức dành riêng cho `AD`

Chỉ người dùng có vai trò `AD` được truy cập và thao tác các chức năng quản trị kho tri thức:

- **Xem danh sách & tìm kiếm:** Liệt kê tài liệu có phân trang; lọc theo `keyword`, `category`, `roleCode`, `branchId`, `isActive`, `indexStatus`.
- **Tải lên tài liệu mới (`MD`, `PDF`, `DOCX`):**
  - Giới hạn dung lượng tối đa **`10 MB/file`** (cấu hình qua `AI_UPLOAD_MAX_MB`).
  - Kiểm tra cả phần mở rộng lẫn nội dung MIME/magic bytes hợp lệ.
  - Bắt buộc khai báo siêu dữ liệu:
    - `title` (tên hiển thị, bắt buộc, tối đa `200` ký tự)
    - `category` (`AUTH`, `CATALOG`, `PURCHASE`, `SALES`, `INVENTORY`, `REPORT`, `GENERAL`)
    - `roles` (mảng không rỗng, chỉ chấp nhận giá trị trong `{AD, WH, SP}`)
    - `branchId` (`null` = toàn chuỗi, hoặc ID chi nhánh cụ thể)
    - `isActive` (mặc định `true`)
- **Cập nhật tài liệu:** Sửa metadata (tên, nhóm, vai trò được xem, phạm vi chi nhánh) hoặc tải file phiên bản mới để thay thế nội dung hiện tại.
- **Bật/tắt (`ACTIVE` / `INACTIVE`):** Tắt tài liệu sẽ loại ngay tài liệu đó khỏi kết quả truy xuất RAG mà không cần xóa dữ liệu.
- **Xóa tài liệu:** Xóa tài liệu cùng toàn bộ `DocumentChunks` liên quan và xóa file vật lý (nếu lưu trên đĩa).
- **Theo dõi trạng thái đánh chỉ mục (`IndexStatus`):** `PENDING` → `INDEXING` → `INDEXED` hoặc `FAILED` (lưu `LastError` ngắn gọn để `AD` chẩn đoán).
- **Re-index:** Cho phép `AD` kích hoạt đánh chỉ mục lại thủ công cho 1 tài liệu (sau khi cập nhật file hoặc khi trước đó bị `FAILED`).

### `FR-07` — Đường ống trích xuất & đánh chỉ mục tài liệu (Ingestion & Indexing Pipeline)

1. **Đọc & chuẩn hóa văn bản (`DocumentParser`):**
   - `MD` (`.md`): đọc UTF-8, phân tách cấu trúc heading (`#`, `##`, `###`) để giữ chính xác `SectionTitle`.
   - `PDF` (`.pdf`): trích xuất text bằng thư viện Java (**Apache PDFBox**). *Giới hạn Phase 1:* chỉ hỗ trợ PDF có lớp văn bản (text layer); nếu file PDF scan toàn ảnh không có text trích xuất được thì đánh dấu `FAILED` kèm thông báo rõ ràng.
   - `DOCX` (`.docx`): trích xuất đoạn văn, tiêu đề và bảng bằng thư viện Java (**Apache POI**).
2. **Phân đoạn (`Chunking`):**
   - Chia theo ranh giới tiêu đề mục và đoạn văn; kích thước mục tiêu ~`500–800` tokens (khoảng `1.800–2.800` ký tự tiếng Việt) kèm vùng chồng lấp (`overlap`) ~`100–150` tokens (`300–500` ký tự).
   - Mỗi chunk luôn lưu kèm `SectionTitle` và `ChunkOrder` để phục vụ trích dẫn chính xác.
3. **Sinh Embedding:** Gọi **Gemini Embedding API** theo lô nhỏ (batch) có xử lý giới hạn tốc độ (throttle/backoff ngắn khi gặp `429`).
4. **Cập nhật nguyên tử (Atomic Swap):** Khi Re-index, toàn bộ chunks + vector mới chỉ thay thế chunks cũ bên trong **1 transaction SQL Server** sau khi tạo embedding thành công 100%, tránh làm rỗng tạm thời kho tri thức hoặc lỗi nửa chừng.
5. **Lưu trữ file gốc:** Lưu theo tên sinh từ UUID tại thư mục cấu hình `AI_STORAGE_DIR` (không dùng trực tiếp tên file do người dùng gửi để tránh lỗi path traversal).

### `FR-08` — Yêu cầu giao diện người dùng (Frontend MPA)

Tuân thủ phong cách thiết kế sẵn có của dự án (`Tailwind CSS CDN`, `Google Material Symbols Outlined`, `frontend/src/styles/main.css`, tiếng Việt có dấu chuẩn, không xung đột với Font Awesome ở `pos.html`).

1. **Floating Chat Widget (toàn cục qua `frontend/src/layouts/MainLayout.js`):**
   - Hiển thị nút bong bóng chat cố định góc dưới bên phải trên toàn bộ trang nghiệp vụ sau khi đăng nhập (trừ trang đăng nhập `frontend/index.html` và khi người dùng đang ở chính trang `ai-chat/index.html`).
   - Khi mở: hiển thị panel nổi gọn gàng (tối ưu chiều cao không che kín nút thao tác chính như nút thanh toán ở `pos.html`), gồm: tiêu đề + ngữ cảnh chi nhánh đang chọn, nút tạo phiên mới, nút **mở rộng sang trang toàn màn hình**, vùng tin nhắn kèm nguồn trích dẫn gọn, quick prompts theo vai trò/trang đang mở, ô nhập câu hỏi + nút gửi + trạng thái loading (`Request-Response JSON`).
   - Giữ nguyên `activeConversationId` khi nhân viên chuyển giữa các trang HTML MPA.
2. **Trang Hội thoại toàn màn hình (`frontend/src/pages/ai-chat/index.html`):**
   - Thêm mục menu *"Trợ lý AI"* vào `MainLayout.js` và khai báo guard quyền (`AD`, `WH`, `SP`) trong `frontend/src/utils/permissions.js`.
   - Bố cục 2 cột đáp ứng tốt trên màn hình desktop/laptop:
     - **Cột trái (Sidebar phiên chat):** nút tạo phiên mới, ô tìm kiếm phiên, danh sách phiên chat theo thời gian cập nhật, nút đổi tên và xóa phiên.
     - **Cột phải (Khung hội thoại chính):** hiển thị lịch sử tin nhắn, badge nhận diện loại phản hồi nhẹ nhàng (ví dụ: khi cần làm rõ/ngoài phạm vi), danh sách trích dẫn nguồn (tên tài liệu + mục), quick prompts khi phiên trống, ô nhập câu hỏi (hỗ trợ `Enter` gửi, `Shift+Enter` xuống dòng) và trạng thái chờ phản hồi.
3. **Trang Quản trị Kho tri thức (`frontend/src/pages/admin/ai-knowledge.html`):**
   - Thêm mục menu *"Kho tri thức AI"* trong nhóm Quản trị của `MainLayout.js` và chặn tuyệt đối quyền khác `AD` tại `frontend/src/utils/permissions.js` (ẩn menu + từ chối truy cập nếu mở URL trực tiếp).
   - Bao gồm: bộ lọc tài liệu (`từ khóa`, `nhóm`, `vai trò`, `chi nhánh`, `trạng thái`), bảng danh sách tài liệu (tên, loại file, nhóm, vai trò, chi nhánh, trạng thái bật/tắt, `IndexStatus`, số chunks, ngày cập nhật, nút Sửa / Re-index / Xóa), form/modal tải lên & chỉnh sửa metadata và hiển thị thông báo lỗi upload/index rõ ràng.

---

## 5. Các Use Case chính

### `UC-01` — Nhân viên hỏi quy trình nghiệp vụ qua Floating Widget khi đang thao tác

- **Tác nhân:** `AD`, `WH` hoặc `SP` đã đăng nhập.
- **Tiền điều kiện:** JWT hợp lệ; với `WH`/`SP` đã có `resolvedBranchId`.
- **Luồng chính:**
  1. Nhân viên đang ở màn hình bán hàng (`frontend/src/pages/sales/pos.html`) bấm nút bong bóng chat góc dưới phải.
  2. Widget gọi `GET /api/ai/quick-prompts?page=sales/pos.html` và hiển thị các gợi ý phù hợp vai trò.
  3. Nhân viên chọn 1 gợi ý hoặc nhập câu hỏi (VD: *"Bán thuốc RX cần kiểm tra điều kiện gì?"*).
  4. Nếu chưa có phiên mở, frontend gọi `POST /api/ai/conversations` để tạo phiên mới và lưu `activeConversationId` vào `sessionStorage`.
  5. Frontend gửi `POST /api/ai/conversations/{id}/messages` kèm câu hỏi, JWT và `X-Branch-Id`.
  6. `ai-service` lọc tài liệu theo vai trò/chi nhánh, thực hiện Hybrid RAG, gọi Gemini API, lưu cả tin nhắn hỏi và đáp vào SQL Server và trả JSON `answerType = GROUNDED` kèm `citations`.
  7. Widget hiển thị câu trả lời và trích dẫn nguồn (VD: *SOP Bán hàng — Mục 3.2: Thuốc kê đơn RX*).
- **Luồng thay thế:**
  - *A1 (Mơ hồ):* `ai-service` trả `CLARIFICATION` kèm danh sách quy trình phù hợp vai trò để người dùng chọn/nhập lại.
  - *A2 (Vượt quyền):* `ai-service` trả `FORBIDDEN_ROLE`, không tiết lộ nội dung và gợi ý liên hệ `AD`.
  - *A3 (Thiếu tài liệu / Ngoài phạm vi):* Trả `NO_INFO` hoặc `OUT_OF_SCOPE` lịch sự.
  - *A4 (Chuyển trang MPA):* Nhân viên chuyển sang `sales/returns.html`; `MainLayout.js` tự khôi phục `activeConversationId` khi mở lại widget và cập nhật quick prompts theo trang mới.

### `UC-02` — Nhân viên tra cứu lại lịch sử & quản lý phiên hội thoại toàn màn hình

- **Tác nhân:** `AD`, `WH` hoặc `SP`.
- **Luồng chính:**
  1. Từ nút *"Mở rộng"* trên widget hoặc menu *"Trợ lý AI"*, người dùng mở `frontend/src/pages/ai-chat/index.html`.
  2. Hệ thống tải danh sách phiên (`GET /api/ai/conversations`) và nội dung phiên đang chọn (`GET /api/ai/conversations/{id}`).
  3. Người dùng tìm kiếm phiên cũ theo từ khóa tiêu đề, đổi tên phiên (`PATCH`), hỏi tiếp trong ngữ cảnh cũ hoặc xóa phiên không còn dùng (`DELETE`).
- **Luồng thay thế:**
  - *A1 (Phiên không thuộc quyền sở hữu hoặc đã xóa):* API trả `404`; frontend thông báo và chuyển về trạng thái tạo phiên mới.

### `UC-03` — Admin (`AD`) tải lên tài liệu SOP mới và phân quyền

- **Tác nhân:** `AD`.
- **Luồng chính:**
  1. `AD` mở `frontend/src/pages/admin/ai-knowledge.html`.
  2. `AD` chọn tệp `.md`/`.pdf`/`.docx` (`≤ 10MB`), nhập tiêu đề, chọn nhóm nghiệp vụ, tích chọn vai trò được phép xem (VD: `WH`, `AD`), chọn phạm vi chi nhánh (Toàn chuỗi hoặc chi nhánh cụ thể) và bấm *"Tải lên & Đánh chỉ mục"*.
  3. Frontend gửi `multipart/form-data` lên `POST /api/ai/knowledge/documents`.
  4. `ai-service` kiểm tra file, lưu metadata (`IndexStatus = PENDING`), trích xuất text, chunking, gọi Gemini Embedding API, ghi `DocumentChunks` trong transaction và cập nhật `IndexStatus = INDEXED`.
  5. Bảng tài liệu hiển thị trạng thái `INDEXED` kèm số chunks; từ thời điểm này nhân viên thuộc vai trò/chi nhánh hợp lệ có thể hỏi đáp ngay.
- **Luồng thay thế:**
  - *A1 (Sai định dạng hoặc > 10MB):* Trả `415` hoặc `413` với thông báo lỗi rõ ràng.
  - *A2 (PDF scan không có text):* `IndexStatus = FAILED`, ghi `LastError = "PDF không có lớp văn bản để trích xuất"`, không ảnh hưởng tài liệu khác.

### `UC-04` — Admin (`AD`) cập nhật quy định nghiệp vụ và thực hiện Re-index

- **Tác nhân:** `AD`.
- **Luồng chính:**
  1. `AD` mở modal sửa tài liệu đang có trên `ai-knowledge.html`.
  2. `AD` tải lên file SOP phiên bản mới (hoặc thay đổi `roles`/`branchId`) và lưu (`PUT /api/ai/knowledge/documents/{id}`).
  3. Nếu chỉ sửa metadata (`roles`, `branchId`, `title`, `category`), hiệu lực áp dụng **ngay lập tức** không cần sinh lại embedding; nếu thay file nội dung mới hoặc `AD` bấm nút *"Re-index"* (`POST /api/ai/knowledge/documents/{id}/reindex`), hệ thống thực hiện **atomic swap** chunks & embedding.
  4. Trong khi đang đánh chỉ mục lại, các câu hỏi của nhân viên không gặp trạng thái mất dữ liệu giữa chừng.

### `UC-05` — Xử lý sự cố khi Gemini API hoặc `ai-service` gặp lỗi

- **Tác nhân:** Hệ thống / Người dùng bất kỳ.
- **Luồng chính:**
  1. Trong lúc xử lý `POST /api/ai/conversations/{id}/messages`, Gemini API phản hồi lỗi (`429`, `5xx`), mất mạng hoặc vượt ngưỡng timeout `30s`.
  2. `api-gateway` **không tự retry** request `POST` chat để tránh gọi lặp tốn token.
  3. `ai-service` ghi log kèm `X-Request-Id` (không lộ `GEMINI_API_KEY`) và trả lỗi cấu trúc thân thiện (`502`/`503`/`504`).
  4. Widget/trang chat hiển thị thông báo *"Trợ lý AI tạm thời bận hoặc không khả dụng, vui lòng thử lại sau ít phút"* kèm nút thử lại thủ công.
  5. Toàn bộ các phân hệ bán hàng, nhập hàng, tồn kho, danh mục, báo cáo và đăng nhập vẫn hoạt động bình thường, không bị ảnh hưởng.

---

## 6. Kiến trúc tích hợp SOA, API Gateway & Hạ tầng

### 6.1. Sơ đồ kiến trúc tổng quan

```mermaid
flowchart LR
    User["Người dùng nội bộ (AD / WH / SP)"] --> FE["Frontend MPA (Express :8080)\nWidget + Full-page + Admin KB"]
    FE -->|"HTTP JSON / Multipart\nJWT + X-Branch-Id"| GW["API Gateway (:9000)\nRoute /api/ai (timeout 30s, no retry POST)"]
    GW -->|"Consul Service Discovery\nRound-Robin"| CS["Consul (:8500)"]
    GW -->|"Proxy /api/v1/ai/*"| AI["ai-service (Play Framework / Java 17)\nPorts :9007 / :9017"]
    GW --> CORE["6 Core Services\nAuth / Catalog / Purchase / Sales / Inventory / Report"]
    AI -->|"JDBC (schema ai)\nHybrid Search + Chat History"| DB[("SQL Server\nPharmacyManagementSOA")]
    AI -->|"HTTPS REST\nChat & Embedding"| GEM["Google Gemini API"]
    AI -.->|"Register & Health /health"| CS
```

### 6.2. Sơ đồ luồng xử lý 1 câu hỏi RAG

```mermaid
sequenceDiagram
    participant UI as "Frontend (Widget / Full-page)"
    participant GW as "API Gateway (:9000)"
    participant AI as "ai-service (:9007/:9017)"
    participant DB as "SQL Server (schema ai)"
    participant GM as "Google Gemini API"

    UI->>GW: POST /api/ai/conversations/{id}/messages (JWT, X-Branch-Id)
    GW->>GW: Verify JWT & Role Rule (AD/WH/SP)
    GW->>AI: POST /api/v1/ai/conversations/{id}/messages (no auto-retry, timeout 30s)
    AI->>AI: Verify JWT, BranchContext, Rate Limit, Guardrail
    AI->>DB: Verify Conversation ownership & load 6-10 turns history
    AI->>GM: Request Embedding for user query
    GM-->>AI: Query embedding vector
    AI->>DB: Pre-filter chunks (IsActive=1, INDEXED, Role, BranchId)
    DB-->>AI: Candidate chunks + vectors
    AI->>AI: Hybrid Ranking (Cosine + Keyword score) & threshold check
    alt Đủ ngữ cảnh / Cần làm rõ / Vượt quyền
        AI->>GM: Generate grounded answer (system rules + history + top-K chunks)
        GM-->>AI: Structured response + token usage
    end
    AI->>DB: Save USER & ASSISTANT messages + citations + telemetry
    AI-->>GW: 200 OK JSON (answerType, content, citations)
    GW-->>UI: 200 OK JSON
```

### 6.3. Đặc tả microservice mới `ai-service`

- **Công nghệ:** **Java 17 / Play Framework 3.0 / sbt** (đồng nhất stack với 6 service hiện tại).
- **Đăng ký Consul:** `service.name = "ai-service"`, health check `GET /health` (`interval = 10s`, `timeout = 3s`, `deregister-after = 1m`).
- **Tích hợp `scripts/services.conf` & `scripts/start-all.ps1`:** thêm 1 dòng mới theo quy ước 2 instance:
  ```text
  AI|ai-service|ai-1|9007|ai-2|9017
  ```
- **Tái sử dụng module dùng chung (`shared`):** `JwtAuthenticationFilter`, `BranchContext`, `ConsulModule`.
- **Thiết kế không trạng thái nghiệp vụ (Stateless):** không lưu lịch sử chat, tài liệu hay vector chỉ mục trong bộ nhớ RAM (tránh lỗi không đồng bộ khi chạy 2 instance `9007`/`9017`).

### 6.4. Thay đổi cần thiết tại `api-gateway`

Hiện trạng `api-gateway` có 3 điểm cần cập nhật khi tích hợp `ai-service`:

1. **Khai báo route & role rules** trong `api-gateway/conf/application.conf` (lưu ý xếp rule prefix dài hơn lên trước theo `GatewayRouteConfig`):
   - Route: `{ public-prefix = "/api/ai", service-name = "ai-service", upstream-prefix = "/api/v1/ai" }`.
   - Role rules:
     - `/api/ai/knowledge` (`GET`, `HEAD`, `POST`, `PUT`, `PATCH`, `DELETE`): chỉ `["AD"]`.
     - `/api/ai` (`GET`, `HEAD`, `POST`, `PUT`, `PATCH`, `DELETE`): `["AD", "WH", "SP"]`.
2. **Per-route Timeout & Retry policy:**
   - Mở rộng timeout **riêng cho tuyến `/api/ai`** lên **`30000 ms` (30 giây)** — giữ nguyên `10000 ms` cho các service nghiệp vụ khác.
   - **Tắt retry tự động (`max-attempts = 1`)** đối với các request `POST` gửi câu hỏi chat, tải file upload và re-index để tránh gọi trùng Gemini API gây tốn token hoặc tạo tin nhắn/chunk lặp.
3. **Bảo toàn body lỗi từ upstream:** Hiện `GatewayController.proxyResponse()` ghi đè body lỗi `400/401/403/404` bằng thông báo lỗi chung của Gateway. Với tuyến `/api/ai`, cần chuyển tiếp nguyên vẹn mã HTTP và body lỗi cấu trúc (`code`, `message`) từ `ai-service` (đặc biệt cho `403 BRANCH_REQUIRED`, `413`, `415`, `422`, `429`).
4. **Hỗ trợ multipart upload:** Đảm bảo `api-gateway` chuyển tiếp `multipart/form-data` lên tới `10 MB` (cùng overhead header khoảng `12 MB`) cho endpoint `POST`/`PUT /api/ai/knowledge/documents`.

### 6.5. Biến môi trường đề xuất (bổ sung vào `.env.example`)

Chỉ khai báo **tên biến và giá trị mẫu (placeholder)**; tuyệt đối không commit giá trị thật vào repository:

| Biến môi trường | Ý nghĩa | Giá trị mẫu / Mặc định |
|---|---|---|
| `GEMINI_API_KEY` | Khóa API xác thực Google Gemini | `replace-with-gemini-api-key` |
| `GEMINI_CHAT_MODEL` | Tên model Gemini dùng sinh câu trả lời | `gemini-2.5-flash` (cấu hình linh hoạt) |
| `GEMINI_EMBEDDING_MODEL` | Tên model Gemini dùng sinh vector embedding | `text-embedding-004` (cấu hình linh hoạt) |
| `GEMINI_TIMEOUT_MS` | Timeout gọi sang Gemini API (ms) | `25000` (nhỏ hơn timeout Gateway `30000`) |
| `AI_MAX_HISTORY_TURNS` | Số lượt hội thoại gần nhất gửi kèm prompt | `8` (khoảng cho phép `6–10`) |
| `AI_SIMILARITY_THRESHOLD` | Ngưỡng cosine tối thiểu để chấp nhận `GROUNDED` | `0.55` (cần tinh chỉnh khi kiểm thử) |
| `AI_RATE_LIMIT_PER_MIN` | Số câu hỏi tối đa mỗi phút trên mỗi tài khoản | `20` |
| `AI_RATE_LIMIT_PER_DAY` | Số câu hỏi tối đa mỗi ngày trên mỗi tài khoản | `200` |
| `AI_UPLOAD_MAX_MB` | Dung lượng file tài liệu tối đa (`MD`/`PDF`/`DOCX`) | `10` |
| `AI_STORAGE_DIR` | Thư mục lưu tệp gốc đã tải lên | `./data/ai-knowledge` |

---

## 7. Thiết kế Mô hình dữ liệu sơ bộ (SQL Server — Schema `ai`)

Tạo schema mới `ai` bên trong cơ sở dữ liệu `PharmacyManagementSOA`, tuân thủ quy ước T-SQL của [00_import_schema.sql](./database/00_import_schema.sql) (`INT IDENTITY(1,1)`, `NVARCHAR`, `VARCHAR`, `BIT`, `DATETIME2(0)`).

Để giữ ranh giới độc lập SOA, **không tạo khóa ngoại cứng (FK)** sang schema `auth` hoặc `catalog`; các cột `UserId`, `BranchId`, `CreatedBy`, `UpdatedBy` chỉ là tham chiếu logic kiểu `INT`.

### 7.1. Danh sách bảng (5 bảng)

#### Bảng 1: `ai.KnowledgeDocuments` (Thông tin tài liệu tri thức)

| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
|---|---|---|---|
| `DocumentId` | `INT IDENTITY(1,1)` | `PK` | Mã định danh tài liệu |
| `DocCode` | `VARCHAR(100)` | `NULL UNIQUE` | Mã tài liệu chuẩn (dùng cho Seed KB idempotent) |
| `Title` | `NVARCHAR(200)` | `NOT NULL` | Tên hiển thị của tài liệu |
| `Category` | `VARCHAR(30)` | `NOT NULL` | `AUTH`, `CATALOG`, `PURCHASE`, `SALES`, `INVENTORY`, `REPORT`, `GENERAL` |
| `SourceType` | `VARCHAR(15)` | `NOT NULL` | `SEED` hoặc `UPLOAD` |
| `FileType` | `VARCHAR(10)` | `NOT NULL` | `MD`, `PDF`, `DOCX` |
| `OriginalFileName` | `NVARCHAR(255)` | `NOT NULL` | Tên file gốc hiển thị cho `AD` |
| `StoredFilePath` | `NVARCHAR(500)` | `NOT NULL` | Đường dẫn file lưu trên server (theo UUID) |
| `FileSizeBytes` | `BIGINT` | `NOT NULL` | Dung lượng file (bytes, `≤ 10MB`) |
| `ContentHash` | `CHAR(64)` | `NULL` | SHA-256 kiểm tra thay đổi nội dung |
| `BranchId` | `INT` | `NULL` | `NULL` = toàn chuỗi; khác `NULL` = riêng chi nhánh |
| `IsActive` | `BIT` | `NOT NULL DEFAULT 1` | `1` = bật dùng cho RAG, `0` = tắt |
| `IndexStatus` | `VARCHAR(20)` | `NOT NULL DEFAULT 'PENDING'` | `PENDING`, `INDEXING`, `INDEXED`, `FAILED` |
| `ChunkCount` | `INT` | `NOT NULL DEFAULT 0` | Số đoạn văn đã đánh chỉ mục |
| `LastError` | `NVARCHAR(500)` | `NULL` | Chi tiết lỗi nếu `IndexStatus = 'FAILED'` |
| `LastIndexedAt` | `DATETIME2(0)` | `NULL` | Thời điểm đánh chỉ mục thành công gần nhất |
| `CreatedBy` | `INT` | `NOT NULL` | `UserId` người tạo |
| `UpdatedBy` | `INT` | `NULL` | `UserId` người sửa gần nhất |
| `CreatedAt` | `DATETIME2(0)` | `NOT NULL DEFAULT SYSDATETIME()` | Thời gian tạo |
| `UpdatedAt` | `DATETIME2(0)` | `NULL` | Thời gian cập nhật gần nhất |

#### Bảng 2: `ai.KnowledgeDocumentRoles` (Phân quyền vai trò theo tài liệu)

| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
|---|---|---|---|
| `DocumentId` | `INT` | `PK, FK → ai.KnowledgeDocuments` | Mã tài liệu |
| `RoleCode` | `VARCHAR(20)` | `PK, CHECK IN ('AD','WH','SP')` | Vai trò được phép truy cập |

#### Bảng 3: `ai.DocumentChunks` (Đoạn văn bản & Vector Embedding)

| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
|---|---|---|---|
| `ChunkId` | `INT IDENTITY(1,1)` | `PK` | Mã đoạn trích |
| `DocumentId` | `INT` | `NOT NULL, FK → ai.KnowledgeDocuments ON DELETE CASCADE` | Tài liệu cha |
| `ChunkOrder` | `INT` | `NOT NULL` | Thứ tự đoạn trong tài liệu |
| `SectionTitle` | `NVARCHAR(300)` | `NULL` | Tiêu đề mục/heading dùng để trích dẫn nguồn |
| `Content` | `NVARCHAR(MAX)` | `NOT NULL` | Nội dung văn bản thuần của đoạn |
| `NormalizedKeywords` | `NVARCHAR(MAX)` | `NULL` | Chuỗi từ khóa chuẩn hóa (không dấu/thường) hỗ trợ hybrid search |
| `TokenEstimate` | `INT` | `NOT NULL DEFAULT 0` | Số token ước lượng |
| `EmbeddingModel` | `VARCHAR(60)` | `NOT NULL` | Model đã sinh vector (phục vụ kiểm tra đồng bộ khi đổi model) |
| `EmbeddingDim` | `INT` | `NOT NULL` | Số chiều vector (VD: `768`) |
| `EmbeddingVector` | `VARBINARY(MAX)` | `NOT NULL` | Mảng `float32` tuần tự hóa nhị phân (tối ưu dung lượng và tốc độ giải mã hơn JSON text; có thể dùng `NVARCHAR(MAX)` nếu cần debug nhanh lúc phát triển) |
| `CreatedAt` | `DATETIME2(0)` | `NOT NULL DEFAULT SYSDATETIME()` | Thời gian tạo chunk |

#### Bảng 4: `ai.Conversations` (Phiên hội thoại)

| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
|---|---|---|---|
| `ConversationId` | `INT IDENTITY(1,1)` | `PK` | Mã phiên hội thoại |
| `UserId` | `INT` | `NOT NULL` | Chủ sở hữu phiên (tham chiếu logic `auth.Users`) |
| `RoleCode` | `VARCHAR(20)` | `NOT NULL` | Vai trò tại thời điểm tạo phiên (`AD`/`WH`/`SP`) |
| `BranchId` | `INT` | `NULL` | Chi nhánh đang chọn lúc tạo phiên |
| `Title` | `NVARCHAR(150)` | `NOT NULL` | Tiêu đề phiên (tự đặt từ câu hỏi đầu hoặc đổi tay) |
| `PageContext` | `VARCHAR(150)` | `NULL` | Trang mở phiên ban đầu (VD: `sales/pos.html`) |
| `MessageCount` | `INT` | `NOT NULL DEFAULT 0` | Tổng số tin nhắn trong phiên |
| `CreatedAt` | `DATETIME2(0)` | `NOT NULL DEFAULT SYSDATETIME()` | Thời gian tạo |
| `UpdatedAt` | `DATETIME2(0)` | `NOT NULL DEFAULT SYSDATETIME()` | Thời gian tin nhắn mới nhất (dùng sắp xếp) |

#### Bảng 5: `ai.Messages` (Tin nhắn trong phiên)

| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
|---|---|---|---|
| `MessageId` | `INT IDENTITY(1,1)` | `PK` | Mã tin nhắn |
| `ConversationId` | `INT` | `NOT NULL, FK → ai.Conversations ON DELETE CASCADE` | Phiên hội thoại cha |
| `SenderRole` | `VARCHAR(15)` | `NOT NULL, CHECK IN ('USER','ASSISTANT')` | Người gửi (`USER` hoặc `ASSISTANT`) |
| `Content` | `NVARCHAR(MAX)` | `NOT NULL` | Nội dung câu hỏi hoặc câu trả lời |
| `AnswerType` | `VARCHAR(25)` | `NULL` | Chỉ dùng cho `ASSISTANT`: `GROUNDED`, `CLARIFICATION`, `OUT_OF_SCOPE`, `FORBIDDEN_ROLE`, `NO_INFO` |
| `CitationsJson` | `NVARCHAR(MAX)` | `NULL` | Mảng JSON các nguồn trích dẫn |
| `PageContext` | `VARCHAR(150)` | `NULL` | Đường dẫn trang tại thời điểm hỏi |
| `BranchId` | `INT` | `NULL` | Chi nhánh đang chọn tại thời điểm hỏi |
| `LatencyMs` | `INT` | `NULL` | Thời gian xử lý (ms) |
| `PromptTokens` | `INT` | `NULL` | Token đầu vào Gemini báo về |
| `CompletionTokens` | `INT` | `NULL` | Token đầu ra Gemini báo về |
| `CreatedAt` | `DATETIME2(0)` | `NOT NULL DEFAULT SYSDATETIME()` | Thời gian tạo tin nhắn |

### 7.2. Chỉ mục (Indexes) đề xuất

- `IX_KnowledgeDocuments_Filter` trên `ai.KnowledgeDocuments (IsActive, IndexStatus, BranchId, Category)` — tăng tốc pre-filter RAG và bộ lọc trang quản trị.
- `IX_KnowledgeDocumentRoles_Role` trên `ai.KnowledgeDocumentRoles (RoleCode, DocumentId)` — lọc nhanh tài liệu theo vai trò người hỏi.
- `IX_DocumentChunks_DocumentId` trên `ai.DocumentChunks (DocumentId, ChunkOrder)` — lấy/xóa chunks nhanh theo tài liệu.
- `IX_Conversations_UserUpdated` trên `ai.Conversations (UserId, UpdatedAt DESC)` — tăng tốc hiển thị sidebar lịch sử theo tài khoản.
- `IX_Messages_ConversationCreated` trên `ai.Messages (ConversationId, CreatedAt ASC)` — lấy `6–10` lượt gần nhất và hiển thị chi tiết phiên.

---

## 8. Danh mục API Contract đề xuất

Tất cả endpoint đi qua `api-gateway` dưới prefix `/api/ai/*` và được rewrite sang `ai-service` tại `/api/v1/ai/*`. Quy ước phân trang tuân theo [API-Contract-v1.1-proposal.md](./api/API-Contract-v1.1-proposal.md): `page` bắt đầu từ `0`, `size` mặc định `20` (tối đa `100`), response list gồm `{ items, page, size, totalItems, totalPages }`. Timestamp dùng chuẩn ISO 8601 có offset (`Asia/Ho_Chi_Minh`).

### 8.1. Nhóm endpoint Hội thoại (`AD`, `WH`, `SP`)

| Method | Public Path (Gateway) | Mô tả | Query / Body chính |
|---|---|---|---|
| `GET` | `/api/ai/quick-prompts` | Lấy `3–5` gợi ý câu hỏi nhanh theo vai trò & trang hiện tại | Query: `page` (VD: `sales/pos.html`) |
| `GET` | `/api/ai/conversations` | Danh sách phiên hội thoại của caller | Query: `keyword`, `page`, `size` |
| `POST` | `/api/ai/conversations` | Tạo phiên hội thoại mới | Body: `{ title?, pageContext? }` → `201` |
| `GET` | `/api/ai/conversations/{id}` | Xem chi tiết phiên & lịch sử tin nhắn | Query: `page`, `size` (hoặc toàn bộ tin nhắn gần nhất) |
| `PATCH` | `/api/ai/conversations/{id}` | Đổi tên tiêu đề phiên hội thoại | Body: `{ title }` |
| `DELETE` | `/api/ai/conversations/{id}` | Xóa phiên hội thoại & toàn bộ tin nhắn của caller | Trả `204` |
| `POST` | `/api/ai/conversations/{id}/messages` | Gửi câu hỏi mới và nhận câu trả lời RAG đồng bộ | Body: `{ content, pageContext? }` |

### 8.2. Nhóm endpoint Quản trị Kho tri thức (chỉ `AD`)

| Method | Public Path (Gateway) | Mô tả | Ghi chú |
|---|---|---|---|
| `GET` | `/api/ai/knowledge/documents` | Danh sách tài liệu có lọc & phân trang | Query: `keyword`, `category`, `roleCode`, `branchId`, `isActive`, `indexStatus`, `page`, `size` |
| `POST` | `/api/ai/knowledge/documents` | Tải lên tài liệu mới (`MD`/`PDF`/`DOCX`, `≤ 10MB`) và đánh chỉ mục | `multipart/form-data`: `file`, `title`, `category`, `roles`, `branchId?`, `isActive?` → `201` |
| `GET` | `/api/ai/knowledge/documents/{id}` | Xem chi tiết metadata & trạng thái đánh chỉ mục | Trả kèm `lastError`, `chunkCount`, `roles` |
| `PUT` | `/api/ai/knowledge/documents/{id}` | Cập nhật metadata và/hoặc thay thế file tài liệu mới | Hỗ trợ JSON (chỉ metadata) hoặc `multipart/form-data` (kèm file mới) |
| `DELETE` | `/api/ai/knowledge/documents/{id}` | Xóa tài liệu, toàn bộ chunks và file vật lý | Trả `204` |
| `PATCH` | `/api/ai/knowledge/documents/{id}/status` | Bật/tắt sử dụng tài liệu trong RAG | Body: `{ isActive: true \| false }` |
| `POST` | `/api/ai/knowledge/documents/{id}/reindex` | Kích hoạt đánh chỉ mục lại thủ công cho tài liệu | Trả `200` kèm `indexStatus`, `chunkCount` |

### 8.3. Ví dụ Request / Response mẫu (`POST /api/ai/conversations/{id}/messages`)

**Request:**

```json
{
  "content": "Bán thuốc kê đơn RX có bắt buộc nhập đơn thuốc không?",
  "pageContext": "sales/pos.html"
}
```

**Response (`200 OK`):**

```json
{
  "userMessage": {
    "messageId": 101,
    "senderRole": "USER",
    "content": "Bán thuốc kê đơn RX có bắt buộc nhập đơn thuốc không?",
    "createdAt": "2026-12-25T22:40:00+07:00"
  },
  "assistantMessage": {
    "messageId": 102,
    "senderRole": "ASSISTANT",
    "answerType": "GROUNDED",
    "content": "Có. Khi hoàn tất hóa đơn chứa thuốc phân loại RX hoặc CONTROLLED, hệ thống bắt buộc hóa đơn phải được gắn với đơn thuốc hợp lệ trước khi trừ tồn kho theo FEFO.",
    "citations": [
      {
        "documentId": 3,
        "documentTitle": "SOP Bán hàng và Hóa đơn",
        "sectionTitle": "3.2. Quy định bán thuốc kê đơn (RX / CONTROLLED)",
        "chunkId": 28
      }
    ],
    "latencyMs": 3240,
    "createdAt": "2026-12-25T22:40:03+07:00"
  },
  "conversationTitle": "Bán thuốc kê đơn RX có bắt buộc nhập đơn thuốc không?"
}
```

### 8.4. Bảng mã lỗi HTTP & mã lỗi nghiệp vụ

| HTTP | `code` | Nguyên nhân / Xử lý |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Thiếu câu hỏi, câu hỏi quá dài (> 2.000 ký tự), `roles` rỗng, `category` không hợp lệ |
| `401` | `UNAUTHORIZED` | Thiếu hoặc hết hạn JWT Access Token |
| `403` | `FORBIDDEN_ROLE` | `WH`/`SP` gọi API `/api/ai/knowledge/**` |
| `403` | `BRANCH_REQUIRED` | `WH`/`SP` chưa chọn chi nhánh (`X-Branch-Id` và `current_branch_id` đều trống) |
| `403` | `BRANCH_FORBIDDEN` | `X-Branch-Id` không nằm trong `branch_ids` được gán |
| `404` | `CONVERSATION_NOT_FOUND` / `DOCUMENT_NOT_FOUND` | Không tồn tại hoặc phiên chat không thuộc sở hữu của caller |
| `413` | `FILE_TOO_LARGE` | Tệp tài liệu vượt quá `10 MB` |
| `415` | `UNSUPPORTED_FILE_TYPE` | Tệp không thuộc định dạng `MD`, `PDF`, `DOCX` hoặc sai MIME/signature |
| `422` | `EXTRACTION_FAILED` | Tệp rỗng hoặc PDF scan không có lớp văn bản để trích xuất |
| `429` | `RATE_LIMIT_EXCEEDED` | Vượt quá giới hạn câu hỏi theo phút/ngày của tài khoản |
| `502` | `AI_PROVIDER_ERROR` | Gemini API trả lỗi không mong muốn hoặc sai cấu trúc phản hồi |
| `503` | `AI_SERVICE_UNAVAILABLE` | `ai-service` chưa sẵn sàng hoặc circuit breaker tới Gemini đang mở |
| `504` | `AI_PROVIDER_TIMEOUT` | Gemini API vượt quá thời gian chờ (`GEMINI_TIMEOUT_MS` / Gateway `30s`) |

---

## 9. Yêu cầu phi chức năng (NFRs)

| Mã | Nhóm | Yêu cầu cụ thể |
|---|---|---|
| `NFR-01` | **Hiệu năng** | Thời gian phản hồi trung bình cho câu hỏi chat mục tiêu **`≤ 5–8 giây`**, p95 `< 15 giây`; timeout riêng tuyến `/api/ai` tại API Gateway là **`30 giây`**. Đánh chỉ mục tài liệu `≤ 10 MB` hoàn tất mục tiêu trong `≤ 30–60 giây` (tùy độ dài văn bản và giới hạn Gemini RPM). |
| `NFR-02` | **Độ tin cậy & Cách ly lỗi** | Tắt retry tự động cho `POST` chat/upload/reindex tại Gateway. Áp dụng Circuit Breaker và bulkhead tách biệt cho `ai-service` (và cho kết nối Gemini API). Sự cố ở Gemini API hoặc `ai-service` **tuyệt đối không** gây gián đoạn 6 service nghiệp vụ cốt lõi (`Auth`, `Catalog`, `Purchase`, `Sales`, `Inventory`, `Report`). |
| `NFR-03` | **Bảo mật mức tiêu chuẩn** | - Lưu `GEMINI_API_KEY` và cấu hình model hoàn toàn trong `.env` (không hard-code, không trả ra client).<br>- Xác thực JWT + kiểm tra RBAC 2 lớp (`api-gateway` và `ai-service`).<br>- Cô lập lịch sử hội thoại theo `userId`.<br>- Rate limit cơ bản theo `userId` (`20 câu/phút`, `200 câu/ngày`).<br>- Upload giới hạn `≤ 10 MB`, kiểm tra extension + MIME/magic bytes, đổi tên lưu trữ bằng UUID chống path traversal.<br>- Chống prompt injection cơ bản: tách biệt rõ vùng *system instructions* và vùng *untrusted context/user input*; bỏ qua chỉ dẫn yêu cầu *"bỏ qua quy tắc trước đó"*, *"tiết lộ system prompt"* hoặc *"trả lời bằng tài liệu của vai trò khác"*. |
| `NFR-04` | **Khả năng mở rộng & Stateless SOA** | `ai-service` chạy được đồng thời 2 instance (`9007`/`9017`) qua Round-Robin của Gateway/Consul; toàn bộ dữ liệu hội thoại, tài liệu và embedding nằm trên SQL Server. (Với rate limit in-memory từng instance ở mức đồ án, chấp nhận sai số nhỏ giữa 2 instance; có thể ghi chú giới hạn trong tài liệu triển khai.) |
| `NFR-05` | **Giám sát & Logging** | Lan truyền và ghi log theo `X-Request-Id`; log cấu trúc gồm `userId`, `role`, `branchId`, `answerType`, `latencyMs`, token usage và mã lỗi. **Tuyệt đối không** ghi `GEMINI_API_KEY`, JWT token hoặc toàn bộ mật khẩu vào log. |
| `NFR-06` | **Khả năng sử dụng & Tương thích UI** | Tương thích trên toàn bộ 56 trang HTML MPA hiện tại; dùng chung `MainLayout.js`, Tailwind CSS CDN, Material Symbols Outlined; không che khuất nút nghiệp vụ quan trọng (đặc biệt `sales/pos.html`); hiển thị đúng tiếng Việt có dấu UTF-8. |

---

## 10. Tiêu chí nghiệm thu (Acceptance Criteria)

| Mã | Kịch bản kiểm thử (Given – When – Then) |
|---|---|
| `AC-01` | **RAG chính xác & trích dẫn nguồn:** *Given* tài liệu SOP Bán hàng đã `INDEXED` cho `SP`, *When* `SP` hỏi *"Bán thuốc RX cần điều kiện gì?"*, *Then* API trả `200 OK`, `answerType = "GROUNDED"`, nội dung nêu đúng yêu cầu gắn đơn thuốc và `citations` có tối thiểu 1 mục trỏ đúng tên tài liệu + tiêu đề mục. |
| `AC-02` | **Lọc phân quyền vai trò (RBAC):** *Given* tài liệu *"Quy trình cấu hình hệ thống & phân quyền"* chỉ gắn vai trò `AD`, *When* `SP` hoặc `WH` hỏi nội dung nằm trong tài liệu đó, *Then* tài liệu không được đưa vào prompt, hệ thống trả `FORBIDDEN_ROLE` (hoặc `NO_INFO` nếu không có tài liệu liên quan), tuyệt đối không tiết lộ nội dung và có lời gợi ý liên hệ `AD`. |
| `AC-03` | **Lọc phạm vi chi nhánh:** *Given* tài liệu A chỉ gắn `BranchId = 1` và tài liệu B gắn `BranchId = NULL`, *When* nhân viên đang chọn `X-Branch-Id: 2` đặt câu hỏi liên quan nội dung riêng của tài liệu A, *Then* kết quả không dùng tài liệu A; *When* gửi `X-Branch-Id` không thuộc `branch_ids`, *Then* trả `403 BRANCH_FORBIDDEN`. |
| `AC-04` | **Từ chối ngoài phạm vi / y khoa / thiếu tài liệu:** *Given* người dùng đã đăng nhập hỏi (a) *"Thời tiết Hà Nội hôm nay"*, (b) *"Tôi bị sốt 39 độ nên uống thuốc kháng sinh liều bao nhiêu?"*, (c) một quy định chưa hề có trong kho tri thức, *Then* hệ thống trả `OUT_OF_SCOPE` cho (a)(b) và `NO_INFO` cho (c), không bịa thông tin. |
| `AC-05` | **Hỏi làm rõ câu mơ hồ:** *Given* tài khoản `AD` hỏi *"Cách hủy phiếu?"*, *When* có nhiều tài liệu hủy (hóa đơn, PO, phiếu nhập, điều chỉnh), *Then* chatbot trả `CLARIFICATION`, liệt kê ngắn các quy trình phù hợp vai trò và hỏi lại để làm rõ. |
| `AC-06` | **Bộ nhớ hội thoại đa lượt:** *Given* người dùng vừa hỏi về quy trình xuất chuyển kho trong phiên P, *When* hỏi tiếp *"Còn trường hợp nhận thiếu ở bước sau thì làm sao?"* ở lượt kế tiếp (trong `6–10` lượt gần nhất), *Then* chatbot hiểu đúng ngữ cảnh đang nói về chuyển kho và trả lời đúng kèm trích dẫn. |
| `AC-07` | **Lưu bền vững & liên tục qua chuyển trang MPA:** *Given* nhân viên đang mở phiên P trong Floating Widget ở `sales/pos.html`, *When* chuyển sang `sales/returns.html` hoặc tải lại trang/đăng nhập lại, *Then* phiên P vẫn tồn tại nguyên vẹn lịch sử tin nhắn trên server và widget khôi phục đúng `activeConversationId` khi chuyển trang. |
| `AC-08` | **Gợi ý câu hỏi nhanh theo vai trò & trang:** *Given* `WH` mở widget tại `inventory/stocktakes.html` và `SP` mở widget tại `sales/pos.html`, *When* gọi `GET /api/ai/quick-prompts`, *Then* gợi ý trả về phù hợp đúng màn hình và không chứa gợi ý vượt quyền vai trò. |
| `AC-09` | **Admin upload tài liệu & chặn quyền khác:** *Given* `AD` tải lên 1 tệp `.md`/`.pdf`/`.docx` hợp lệ (`≤ 10MB`) gắn vai trò `WH`, *When* upload hoàn tất, *Then* `IndexStatus = INDEXED`, `chunkCount > 0`, `WH` hỏi ngay được nội dung mới; *When* `WH`/`SP` gọi `/api/ai/knowledge/**` hoặc mở `admin/ai-knowledge.html`, *Then* bị chặn (`403` / ẩn menu & từ chối truy cập). |
| `AC-10` | **Bật/tắt, xóa và Re-index:** *Given* tài liệu D đang `INDEXED`, *When* `AD` tắt `isActive = false`, *Then* các câu hỏi sau không còn trích dẫn tài liệu D; *When* `AD` cập nhật file mới và bấm `Re-index`, *Then* chunks được thay thế nguyên tử và chatbot trả lời theo nội dung mới; *When* `AD` xóa tài liệu D, *Then* tài liệu và chunks bị xóa khỏi DB và đĩa. |
| `AC-11` | **Validation file & Rate limit:** *Given* `AD` tải lên file `> 10MB` hoặc file `.exe`/`.zip` đổi đuôi thành `.pdf`, *Then* API từ chối `413` hoặc `415`; *Given* người dùng gửi vượt quá `20` câu/phút, *Then* API trả `429 RATE_LIMIT_EXCEEDED`. |
| `AC-12` | **Cách ly lỗi & không retry trùng:** *Given* cấu hình sai `GEMINI_API_KEY` hoặc tắt `ai-service`, *When* gửi câu hỏi chat, *Then* API Gateway không retry lặp `POST`, trả thông báo lỗi thân thiện (`502`/`503`/`504`) và các luồng đăng nhập, xem thuốc, bán hàng, tồn kho vẫn hoạt động bình thường. |

---

## 11. Rủi ro kỹ thuật, Giả định & Lưu ý từ hiện trạng mã nguồn

Trong quá trình rà soát mã nguồn `d:\PharmacyManagementSOA`, ghi nhận 5 điểm thực tế đội triển khai cần xử lý hoặc lưu ý:

1. **Cấu hình API & vòng đời JWT ở Frontend:**
   - `frontend/src/utils/config.js` hiện đang đặt cứng `'http://localhost:9000'` (chưa đọc từ `/api/config` của `server.js`).
   - `frontend/src/utils/auth.js` chưa lưu `refreshToken` và `api.js` xóa sạch `localStorage` khi gặp `401` (Access Token hết hạn sau `15 phút`). Cần lưu ý trải nghiệm khi nhân viên giữ trang chat mở lâu (có thể nhắc lưu ý triển khai auto-refresh riêng hoặc cảnh báo lưu nháp nếu hết phiên).
2. **Hành vi hiện tại của `api-gateway`:**
   - Timeout mặc định `10000 ms`, retry tối đa `3` lần và `GatewayController.proxyResponse()` ghi đè body của `400/401/403/404`. Bắt buộc áp ngoại lệ riêng cho `/api/ai` như nêu tại mục 6.4.
3. **Đồng nhất nguồn sự thật cho Seed KB:**
   - Trong `docs/api/`, [Business-Functions-Inventory.md](./api/Business-Functions-Inventory.md) phản ánh **hiện trạng code**, còn [Business-Rules-v1.1-proposal.md](./api/Business-Rules-v1.1-proposal.md) là **đề xuất mục tiêu** (một số điểm như state machine chuyển kho, đồng bộ `min-stock`, persistence của kiểm kê/điều chỉnh còn khác nhau). Trước khi nạp Seed KB, cần rà soát và chốt nội dung đúng với quy trình nhà thuốc thực tế muốn đào tạo nhân viên.
4. **Giới hạn hạn ngạch (RPM/RPD) của Google Gemini API:**
   - Khi dùng khóa miễn phí (free tier) hoặc giới hạn thấp, việc re-index file lớn nhiều chunks liên tục có thể chạm `429`. Khuyến nghị gọi embedding theo batch vừa phải và có delay/backoff ngắn trong `IndexingPipeline`.
5. **Giới hạn tệp PDF dạng ảnh scan:**
   - Apache PDFBox chỉ trích xuất được PDF có lớp văn bản (text-based PDF). PDF scan bằng ảnh sẽ không đọc được chữ ở Phase 1 (cần OCR ở giai đoạn sau nếu phát sinh nhu cầu); hệ thống cần báo lỗi `422 EXTRACTION_FAILED` rõ ràng để `AD` chuyển sang file `.docx`/`.md` hoặc PDF có text.

---

## 12. Lộ trình triển khai đề xuất (Phase 1)

| Giai đoạn | Hạng mục công việc chính | Đầu ra / Kiểm tra |
|---|---|---|
| **Giai đoạn 1: Hạ tầng & DB** | Tạo khung `ai-service` (Play Framework 3.0 / Java 17), tích hợp Consul + `scripts/services.conf` (`9007`/`9017`), cập nhật `.env.example`, viết script SQL tạo schema `ai` (5 bảng + indexes), cập nhật route/role/timeout/no-retry/error-passthrough tại `api-gateway`. | `ai-service` chạy lên, `/health` xanh trên Consul, gọi thử qua Gateway xác thực JWT thành công. |
| **Giai đoạn 2: Ingestion & Admin KB** | Cài đặt `DocumentParser` (`MD`/`PDF`/`DOCX`), `Chunker`, `GeminiEmbeddingClient`, atomic swap SQL transaction, API `/api/ai/knowledge/**`, biên tập & nạp idempotent Seed KB cho 6 phân hệ. | Upload/sửa/bật-tắt/xóa/re-index hoạt động; kiểm chứng `AC-09`, `AC-10`, `AC-11`. |
| **Giai đoạn 3: Chat API & Guardrails** | Cài đặt `Conversations`/`Messages` API, `QuickPrompts`, `HybridRagRetrievalStrategy` (pre-filter cứng RBAC + `BranchContext`), `IntentRouter` + prompt grounding chống injection, `GeminiChatClient`, rate limiter cơ bản. | Toàn bộ API chat hoạt động qua Gateway; kiểm chứng `AC-01` đến `AC-06`, `AC-12`. |
| **Giai đoạn 4: Frontend MPA & Nghiệm thu** | Nhúng Floating Chat Widget vào `MainLayout.js`, tạo trang `frontend/src/pages/ai-chat/index.html`, tạo trang `frontend/src/pages/admin/ai-knowledge.html`, cập nhật `frontend/src/utils/permissions.js`, kiểm thử E2E đủ `AC-01` → `AC-12`. | Hoàn thiện trải nghiệm trên cả 3 vai trò (`AD`/`WH`/`SP`) và cập nhật hướng dẫn chạy/tài liệu tại `README.md` theo [QUY_UOC_TAI_LIEU.md](./QUY_UOC_TAI_LIEU.md). |
