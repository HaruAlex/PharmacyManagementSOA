# Kế hoạch triển khai: Hoàn thiện BE-51/62/71/104/106/46/47

**Ngày:** 2026-12-07 | **Đặc tả:** `docs/implementation/feature-spec.md`  
**Trạng thái cập nhật:** Đã triển khai BE-51, BE-62, các API BE-104/106, một phần BE-71 và tạo collection BE-46. BE-47 cùng kiểm chứng SQL Server/runtime còn chưa đạt; các rủi ro tồn tại được ghi rõ trong `docs/INTEGRATION_REPORT.md`.

## Tóm tắt

Hoàn thiện các gap BE được xác nhận và kiểm soát rủi ro branch-scope, in-memory persistence, FEFO, API duyệt chuyển kho và báo cáo. Kế hoạch giữ các service/framework, SQL Server và database/schema hiện tại; dùng routes hiện có làm căn cứ, còn contract chưa có sẽ được chốt riêng trước khi triển khai. Mỗi đầu việc cần đi qua test tầng phù hợp; runtime chỉ được kiểm chứng trên môi trường SQL Server/Consul đã được phép dùng.

## Bối cảnh kỹ thuật

**Ngôn ngữ/nền tảng:** Java, Play Framework (các service có `conf/routes` và `sbt`).  
**Service liên quan:** Auth, Purchase, Inventory, Sales, Report; API Gateway/Consul trong kiểm thử tích hợp.  
**Lưu trữ:** SQL Server, database `PharmacyManagementSOA` dùng chung; schema hiện có `auth`, `catalog`, `purchase`, `inventory`, `sales`.  
**Kiểm thử:** test suite module SBT hiện hữu; repository/integration tests với SQL Server test được duyệt; collection Postman và runtime qua Gateway cho luồng đã có contract.  
**Mục tiêu hiệu năng:** Không đặt SLA mới khi chưa có yêu cầu đo lường. Query mới phải giữ filter ngày/branch và không gây truy xuất toàn chuỗi ngoài quyền.  
**Ràng buộc:** Không đổi database/schema ownership/ID; không tạo Report Service; không thêm contract/KPI chưa được phê duyệt; không chạy mutation/migration trên DB thật nếu chưa có DB đích/backup và xác nhận.  
**Nguồn thiết kế:** `architecture/current-state.md`, `constitution.md`, `feature-spec.md`, hai tài liệu rà soát đầu vào.

## Kiểm tra Constitution

| Nguyên tắc | Kết quả | Cách giữ |
|---|---|---|
| Giữ SOA/framework | Đạt | Bổ sung trong module/service đang sở hữu. |
| Shared SQL Server DB, schema hiện hữu | Đạt có điều kiện | Chỉ additive change sau xác nhận; importer/compare schema là nguồn migration. |
| Branch scope ở repository | Đạt | Task riêng cho transfer request và prescription; test xuyên call path. |
| Persistence và tính nguyên tử | Đạt | Dùng JDBC/SQL Server, transaction cho chuyển trạng thái/tồn/ledger; test read-back. |
| Không bịa API/KPI | Đạt có điều kiện | Các quyết định chưa rõ là blocking items, không tự đặt route hay metric. |
| Bằng chứng theo tầng | Đạt | Unit, DB integration, Gateway/runtime được báo cáo riêng. |
| Chỉ scope được duyệt | Đạt | Không có task mở rộng database/service hoặc code ngoài các gap liên quan. |

## Quyết định kỹ thuật và điểm đang chặn

- Dùng `auth.Roles.IsActive` cho soft-delete role theo `yeu-cau-sprint1.md`; permission hiện không có `IsActive`, nên semantics xóa permission cần xác nhận trong giới hạn schema hiện tại.
- BE-62 có thể đối chiếu `catalog.BranchDrugSettings.MinimumStock` với tồn từ `inventory.DrugLots` + `inventory.StockByLot`; chi tiết tồn khả dụng và output cần xác nhận.
- BE-71 đã có handler, route, authorization, bảng request chuẩn và transaction tạo transfer; các API transfer/receive cũ vẫn cần được đồng bộ để xác minh toàn bộ vòng đời.
- Branch scope của Prescription chưa thể coi `CreatedBy` là branch owner; schema thiếu `BranchId`.
- Low-stock alert/stock adjustment không có bảng tương ứng được thấy trong schema tổng hợp. Thiết kế additive schema cần xác nhận; không dùng in-memory mặc định cho production.
- BE-104/106: số liệu ứng viên được truy vết trong `architecture/current-state.md`; không chọn KPI hoặc contract trước xác nhận.
- Không có migration DB/runtime trong giai đoạn tạo plan. Không đổi database/schema/ID contract.

## Hướng dẫn áp dụng

Không có migration/rewrite guideline áp dụng: đây là bổ sung tính năng trên service Java/Play hiện hữu, không chuyển framework. Quy tắc kiến trúc áp dụng là convention trong constitution và các routes/JDBC/schema hiện tại. Testing Strategy theo `runtime-validation` Part 1.

## Các bước triển khai

### P1.1 — Chốt các contract/decision chặn
- **Requirements:** REQ-001, REQ-002, REQ-003, REQ-008, REQ-009, REQ-012
- **Đầu vào thiết kế:** `feature-spec.md` §6; `architecture/current-state.md`; routes hiện tại.
- **Mô tả:** Lập quyết định được người dùng/sản phẩm duyệt cho route, role, request/response, branch semantics, KPI/formula/time period. Giữ nguyên các route đang có; chưa thêm route/payload mới trước quyết định. Chọn chính sách permission removal và bảng nguồn low-stock/adjustment.

### P1.2 — Hoàn thiện truy vấn theo branch
- **Requirements:** REQ-004, REQ-005
- **Đầu vào thiết kế:** `StockTransferRequestController`, `StockTransferRequestService`, `StockTransferRequestRepository`; `PrescriptionRepository`; schema `sales.Prescriptions`/`sales.Invoices`.
- **Mô tả:** Truyền branch scope xuyên controller-service-repository cho transfer request theo ID và duyệt; tìm toàn bộ call path prescription để bắt buộc branch authorization cho SP. Không triển khai nếu prescription branch ownership chưa có quyết định; không lấp bằng CreatedBy.

### P2.1 — Lưu bền vững repository Inventory
- **Requirements:** REQ-006
- **Đầu vào thiết kế:** interface/repository hiện có; schema Inventory/Sales; `docs/database/00_import_schema.sql`, `06_compare_schema_readonly.sql`.
- **Mô tả:** Bổ sung JDBC repository cho low-stock alert, stock adjustment, Sales return và FEFO; bind Guice sang DB-backed implementation. Dùng các bảng tồn/lô/ledger hiện hữu cho FEFO; thiết kế bảng/migration cho alert/adjustment chỉ sau xác nhận. Giữ nghiệp vụ Sales Return và Inventory restore nhất quán, transaction-aware.

### P2.2 — Hoàn tất FEFO Sales–Inventory
- **Requirements:** REQ-006, REQ-007
- **Đầu vào thiết kế:** `InventoryClient`, các route Sales stock hiện có trong `inventory-service/conf/routes`, `SalesStockRepository`, `DrugLots`/`StockByLot`/`StockLedger`.
- **Mô tả:** Thay đường gọi unsupported bằng hợp đồng Inventory đã có hoặc được xác nhận. Kiểm tra phân bổ FEFO, chống tồn âm, timeout/failure/compensation và idempotency; không tự tạo route mới.

### P3.1 — BE-51 Role/Permission lifecycle
- **Requirements:** REQ-001
- **Đầu vào thiết kế:** `auth-service/conf/routes`, Role/Permission controllers/services/repositories, `auth.Roles`/`auth.Permissions`/`auth.RolePermissions`, `yeu-cau-sprint1.md` PHASE 6.
- **Mô tả:** Hoàn thiện API lifecycle sau khi semantics DELETE được duyệt; role soft-deactivate, kiểm tra user active; permission không xóa khi còn assignment; bảo vệ quyền AD, audit và invalidation theo conventions hiện hành.
- **Đã triển khai:** `DELETE /api/roles/:id` vô hiệu hóa role nếu không còn user hoạt động; `DELETE /api/permissions/:id` xóa permission chưa được gán, từ chối `USER_MANAGE`; có audit và test service. Các route cần xác thực qua test; chưa kiểm thử SQL Server runtime.

### P3.2 — BE-62 Gợi ý đặt hàng
- **Requirements:** REQ-002
- **Đầu vào thiết kế:** Purchase routes/repository/service; `catalog.BranchDrugSettings`; `inventory.DrugLots`/`StockByLot`; Gateway route-role config hiện có.
- **Mô tả:** Tạo truy vấn read-only theo ngưỡng đã được duyệt, có branch authorization và test dưới/bằng/trên threshold. Chưa tự sinh purchase order, supplier selection hoặc quantity recommendation.
- **Đã triển khai:** Thêm route `GET /purchase-orders/recommendations/low-stock`, bắt buộc branch hiện hành, truy vấn thuốc hoạt động với lô chưa hết hạn/không bị khóa và chỉ trả tồn nhỏ hơn `MinimumStock`. Response không suy diễn số lượng mua; test service xác nhận branch scope.

### P3.3 — BE-71 Duyệt và sinh transfer
- **Requirements:** REQ-003, REQ-004
- **Đầu vào thiết kế:** `StockTransferRequestService`, `StockTransferRequestRepository`, `StockTransferRequestController`, `inventory.StockTransfers`/`StockTransferDetails`.
- **Mô tả:** Hoàn thiện persistence transaction và route/handler đã duyệt. Bảo đảm request state + transfer headers/details cùng commit, branch scope cho approver và retry không tạo phiếu trùng.

### P4.1 — BE-104/106 báo cáo
- **Requirements:** REQ-008, REQ-009, REQ-012
- **Đầu vào thiết kế:** `ReportController`, `ReportRepository`, `report-service/conf/routes`, các bảng nguồn trong `architecture/current-state.md`, quyền Report Gateway hiện có.
- **Mô tả:** Sau khi KPI/contract/role được duyệt, tạo truy vấn có status/date/branch filter, so sánh dữ liệu cùng định nghĩa và trả kết quả theo convention đã chọn. Không tính lợi nhuận thiếu phân bổ giá vốn; test query trên SQL Server test.
- **Đã triển khai:** Thêm routes cho so sánh chi nhánh và dashboard cùng Gateway role policy; trả doanh thu, số hóa đơn, lượng bán trong kỳ và tồn khả dụng snapshot. Chỉ AD được gọi BE-104; dashboard cho AD/WH/SP theo branch scope. Unit test xác nhận trạng thái lọc và điều kiện tồn; chưa có SQL Server runtime verification.

### P5.1 — Collection Sales và kiểm thử tích hợp BE-47
- **Requirements:** REQ-007, REQ-010, REQ-011
- **Đầu vào thiết kế:** `sales-service/conf/routes`, `inventory-service/conf/routes`, `api-gateway/conf/application.conf`, `auth-service/postman/AuthService.postman_collection.json`, test module hiện có.
- **Mô tả:** Tạo collection Sales chỉ dùng route đã có/được phê duyệt, environment không chứa secret; bổ sung test tích hợp cho persistence, FEFO, branch, BE-71 và report. Chạy qua Gateway/Consul/SQL Server trên môi trường được cho phép; ghi rõ pass/fail/skip và các gate chưa đạt; cập nhật `docs/INTEGRATION_REPORT.md` theo checklist hiện hành. Không chạy mutation DB nếu chưa có phê duyệt riêng.
- **Đã triển khai một phần:** Tạo Postman collection và environment rỗng không chứa credentials tại `sales-service/postman/`. Chưa chạy collection do Gateway/Consul/backend/SQL Server end-to-end chưa được xác minh; chưa có cleanup tự động.

### Trạng thái kiểm chứng đợt triển khai

- Auth: 88/88 test; Purchase: 12/12; Report: 29/29; Gateway: 3/3; Inventory: 120/120.
- Collection Postman hợp lệ về JSON nhưng chưa chạy trên Gateway; chưa có SQL Server read-back hoặc kiểm chứng Consul/runtime.
- BE-71 chưa được coi là hoàn tất end-to-end: các repository/API chuyển kho và nhận hàng hiện hữu chưa được xác minh đọc/tiếp tục các transfer mới sinh bởi luồng approve.
- Rủi ro persistence, Sales FEFO, prescription branch scope và tích hợp toàn hệ thống được liệt kê trong báo cáo tích hợp.

## Cấu trúc dự kiến liên quan implementation

```text
auth-service/
  app/controllers/  app/services/  app/repositories/
  conf/routes
inventory-service/
  app/controllers/StockTransferRequestController.java
  app/services/StockTransferRequestService.java
  app/repositories/StockTransferRequestRepository.java
  app/repositories/{alerts,adjustments,returns,fefo}/
  conf/routes
purchase-service/
  app/controllers/  app/service/  app/repository/
  conf/routes
sales-service/
  app/clients/InventoryClient.java
  app/repositories/PrescriptionRepository.java
  app/services/
report-service/
  app/controllers/ReportController.java
  app/repositories/ReportRepository.java
  conf/routes
docs/database/
  00_import_schema.sql
  06_compare_schema_readonly.sql
tests/postman/
  [Sales collection/environment path to confirm before execution]
```

## Chiến lược kiểm thử

- **appType:** REST API / service-to-service; không có UI thuộc phạm vi các BE này.
- **Hành trình trọng yếu:**
  1. AD sửa RBAC hợp lệ, bị chặn khi xóa permission còn gán hoặc vô hiệu hóa role đang dùng.
  2. User branch-scoped yêu cầu gợi ý tồn dưới ngưỡng và không tạo đơn mua tự động.
  3. Approver duyệt request hợp lệ tạo transfer đúng một lần; truy vấn ID branch khác không rò dữ liệu.
  4. Sales dùng FEFO qua Inventory; lỗi/thiếu tồn không gây tồn âm hoặc trạng thái không nhất quán.
  5. Report branch/time-scoped trả chỉ số có thể đối chiếu về SQL; Dashboard/branch compare chỉ gồm metric đã duyệt.
- **primaryValidationStack:** SBT module test; integration test với SQL Server test riêng biệt và service dependencies được stub/contract-test độc lập; Gateway + Consul + các service qua HTTP cho smoke/E2E; Postman collection cho kịch bản đã duyệt.
- **fallbackMatrix:**
  - `infra-tier`: SQL Server thực tế trong test database được phê duyệt là primary. Nếu không có test DB được phép, giới hạn ở unit/integration dùng JDBC mock và đánh dấu DB persistence `UNVERIFIED`; không coi H2 là thay thế SQL Server vì có T-SQL/SQL Server-specific behavior. Test service-to-service dùng mock HTTP/stub hợp đồng; cần runtime thật để chứng minh Consul/Gateway.
  - `browser-tier`: Không áp dụng—không có giao diện người dùng/browser trong phạm vi. Kiểm thử API native/Postman là tier phù hợp, không cần Playwright.
- **Yêu cầu môi trường:** JDK/SBT versions theo project; SQL Server test DB disposable/backup-approved; Consul/Gateway/backend ports; test users/branches fixture; Postman/Newman khi dùng collection. Docker/Node availability chưa được xác minh ở lượt tài liệu này và không được suy ra từ snapshot cũ.
- **Test data:** Fixture branch A/B, role AD/WH/SP, threshold, lô nhiều expiry date, tồn, request transfer, invoices/prescriptions. Tạo trong DB kiểm thử được duyệt bằng test fixture; unique test identifiers; rollback/cleanup; không dùng/ghi lên DB dùng chung thật.
- **Known gaps:** SQL Server test DB không sẵn → DB persistence, schema compat, transaction `UNVERIFIED`; Consul/Gateway không sẵn → E2E định tuyến `UNVERIFIED`; không có prescription fixture branch relationship → REQ-005 không thể được nghiệm thu; API/KPI chưa được duyệt → endpoints/report tests bị block, không được tạo contract giả.
- **PASS:** Mọi module test mới chạy bằng lệnh module chuẩn với exit code 0; SQL integration tests có write/read-back và rollback; Gateway/runtime collection có command, environment, kết quả/status rõ; không có cross-branch leakage hoặc duplicate transfer/ledger.
- **Rà soát cuối:** Kiểm tra các route mới có phê duyệt, role/branch tại service layer, schema diff, metrics traceable, retry/idempotency, test run exit codes và giới hạn chưa xác minh.
- **External dependencies/test seams:** SQL Server dùng test DB riêng; Auth/JWT/Consul/Gateway và các service gọi nhau dùng mock HTTP/stub cho module tests, contract tests cho payload/protocol đã duyệt, runtime thật cho integration gate. Không bắt implementer phụ thuộc thủ công vào production data.
- **Test setup:** Reuse fixture/base helpers trong module hiện có; không tạo riêng framework kiểm thử song song. Mỗi task chạy lại test module bị ảnh hưởng và báo pass/fail/skip. Nếu suite không thể chạy vì prerequisite được phép chưa có, báo `UNVERIFIED`/blocker, không tuyên bố pass.

## Task Breakdown

### Phase 1 — Setup và xác nhận đầu vào

- [ ] T001 [Plan: P1.1] Chốt bằng văn bản route, role, payload/status cho các API mới BE-62/71/104/106 và ngữ nghĩa delete của Permission trong `docs/implementation/feature-spec.md`; không sửa route/source trước khi được duyệt.
- [ ] T002 [Plan: P1.1] Chốt branch ownership của Prescription, dữ liệu threshold/available stock, metric dashboard/so sánh, DB test/backup và quyền chạy runtime; cập nhật quyết định trong `docs/implementation/feature-spec.md` hoặc artifact được duyệt.

### Phase 2 — Nền tảng bảo mật và persistence

- [x] T003 [Plan: P1.2] Truyền `branchId` qua `inventory-service/app/controllers/StockTransferRequestController.java`, `inventory-service/app/services/StockTransferRequestService.java` và `inventory-service/app/repositories/StockTransferRequestRepository.java`; thêm test cho cùng branch, khác branch và actor không đủ quyền.
- [ ] T004 [Plan: P1.2] Áp branch-scope đã duyệt cho `sales-service/app/repositories/PrescriptionRepository.java` và các call path trong `sales-service/app/services/PrescriptionService.java`/`InvoiceService.java`; thêm test SP cross-branch, scope hợp lệ, prescription chưa gắn branch theo quyết định.
- [ ] T005 [Plan: P2.1] Thiết kế schema additive được duyệt cho low-stock alert và stock adjustment, cập nhật `docs/database/00_import_schema.sql` và `docs/database/06_compare_schema_readonly.sql`; không chạy migration trên DB ngoài test được phép.
- [ ] T006 [Plan: P2.1] Tạo `inventory-service/app/repositories/alerts/JdbcLowStockAlertRepository.java` triển khai `LowStockAlertRepository`, thay binding `InMemoryLowStockAlertRepository` tại module Inventory và kiểm thử persistence.
- [ ] T007 [Plan: P2.1] Tạo `inventory-service/app/repositories/adjustments/JdbcStockAdjustmentRepository.java` triển khai `StockAdjustmentRepository`; bao transaction adjustment/ledger và kiểm thử persistence/read-back/rollback.
- [ ] T008 [Plan: P2.1] Tạo `inventory-service/app/repositories/returns/JdbcSalesReturnRepository.java` triển khai `SalesReturnRepository`; bảo toàn liên kết Sales return/Inventory ledger, branch scope và kiểm thử persistence/read-back/idempotency theo contract.
- [ ] T009 [Plan: P2.1, P2.2] Tạo `inventory-service/app/repositories/fefo/JdbcFefoRepository.java` thay binding `InMemoryFefoRepository` trên `inventory.DrugLots`, `inventory.StockByLot`, `inventory.StockLedger`; kiểm tra FEFO, lock/conditional update, tồn âm và rollback.
- [ ] T010 [Plan: P2.2] Hoàn thiện `sales-service/app/clients/InventoryClient.java` để không còn UnsupportedOperationException; dùng route/payload FEFO đã chứng minh hoặc được phê duyệt và thêm tests với stub HTTP cho success, timeout, lỗi và branch/request headers.

### Phase 3 — User stories

#### US1 — RBAC (P1)

- [x] T011 [US1] [Plan: P3.1] Hoàn thiện lifecycle Role/Permission/RolePermission trong `auth-service/conf/routes`, `auth-service/app/controllers/RoleController.java`, `PermissionController.java`, `auth-service/app/repositories/RoleRepository.java`, `PermissionRepository.java`, `RolePermissionRepository.java` và các repository JDBC; tuân thủ soft-delete/assignment guard, transaction, audit/cache invalidation và test dương/âm.

#### US2 — Gợi ý đặt hàng (P1)

- [x] T012 [US2] [Plan: P3.2] Thêm read-only recommendation trong `purchase-service/conf/routes`, `purchase-service/app/controllers/PurchaseController.java`, `purchase-service/app/service/PurchaseService.java`, `purchase-service/app/repository/PurchaseRepository.java`; chỉ dùng threshold/stock/filter/permission contract đã duyệt; test service branch scope và không tạo purchase order. Chưa có test SQL Server cho các ngưỡng.

#### US3 — Duyệt yêu cầu chuyển kho (P1)

- [ ] T013 [US3] [Plan: P3.3] (Đã triển khai, cần xác minh SQL Server) Transaction approve-and-create-transfer tạo header/details và cập nhật request trong `inventory-service/app/repositories/StockTransferRequestRepository.java`; Inventory unit tests đạt nhưng chưa có SQL integration/read-back.
- [ ] T014 [US3] [Plan: P3.3] (Đã nối route/policy, cần E2E) Handler/route approve tại `inventory-service/conf/routes`, Gateway mapping/role tại `api-gateway/conf/application.conf`; còn phải kiểm chứng role/branch và response qua HTTP runtime.

#### US4 — Báo cáo so sánh và dashboard (P1)

- [ ] T015 [US4] [Plan: P4.1] (Đã triển khai, cần xác minh SQL Server) API BE-104/106 có truy vấn, routes, role policy và unit tests; cần read-back/query execution trên SQL Server thật.

### Phase 4 — Tích hợp, Postman và bàn giao

- [ ] T016 [Plan: P5.1] (Đã tạo một phần) Tạo `sales-service/postman/SalesService.postman_collection.json` và environment rỗng; collection có status/schema assertions nhưng chưa chạy, chưa bao gồm đầy đủ return/cleanup.
- [ ] T017 [Plan: P5.1] Thêm/rà soát integration tests tại `inventory-service/test/`, `sales-service/test/`, `purchase-service/test/`, `report-service/test/` và `api-gateway/test/` cho persistence, branch scope, BE-71, FEFO, report; chỉ kiểm thử route được duyệt và dùng SQL Server test được phép.
- [ ] T018 [Plan: P5.1] Chạy lệnh test module và smoke/E2E qua Gateway/Consul trên môi trường được cấp quyền; cập nhật `docs/INTEGRATION_REPORT.md` với command, exit code, pass/fail/skip, DB schema comparison, route/sequence đã xác minh và giới hạn; không ghi nhận runtime pass nếu chưa thực sự chạy.

## Requirement Mapping

| REQ ID | Tóm tắt | Plan Items | Implementation Evidence |
|---|---|---|---|
| REQ-001 | Hoàn thiện RBAC | P1.1, P3.1 | `auth-service/conf/routes`, `auth-service/app/controllers/RoleController.java`, `PermissionController.java`, service/repository tương ứng |
| REQ-002 | Gợi ý tồn thấp | P1.1, P3.2 | `purchase-service/app/controllers/`, `purchase-service/app/service/`, `purchase-service/app/repository/PurchaseRepository.java` |
| REQ-003 | Duyệt và tạo transfer thật | P1.1, P3.3 | `inventory-service/app/services/StockTransferRequestService.java`, `inventory-service/app/repositories/StockTransferRequestRepository.java`, `inventory-service/app/controllers/StockTransferRequestController.java` |
| REQ-004 | Branch-scope transfer request ID | P1.2, P3.3 | `inventory-service/app/controllers/StockTransferRequestController.java`, `StockTransferRequestService.java`, `StockTransferRequestRepository.java` |
| REQ-005 | Branch-scope prescription | P1.2 | `sales-service/app/repositories/PrescriptionRepository.java`, `sales-service/app/services/PrescriptionService.java`, `InvoiceService.java` |
| REQ-006 | Inventory persistence | P2.1, P2.2 | Inventory alert/adjustment/returns/FEFO repositories; `docs/database/00_import_schema.sql`, `06_compare_schema_readonly.sql` |
| REQ-007 | Sales–Inventory FEFO hoạt động | P2.2, P5.1 | `sales-service/app/clients/InventoryClient.java`; `inventory-service/app/repositories/fefo/`; Sales/Inventory tests |
| REQ-008 | So sánh chi nhánh | P1.1, P4.1 | `report-service/app/controllers/ReportController.java`, `report-service/app/repositories/ReportRepository.java`, `report-service/conf/routes` |
| REQ-009 | Dashboard tổng quan | P1.1, P4.1 | `report-service/app/controllers/ReportController.java`, `report-service/app/repositories/ReportRepository.java`, `report-service/conf/routes` |
| REQ-010 | Postman luồng Sales | P5.1 | `sales-service/postman/` hoặc vị trí đã phê duyệt; environment không chứa secret |
| REQ-011 | Tích hợp và bằng chứng BE-47 | P5.1 | module tests, Gateway/Consul runtime evidence và kết quả nghiệm thu được duyệt |
| REQ-012 | Không tự tạo contract/scope | P1.1, P1.2, P3.1–P5.1 | các quyết định đã duyệt; diff routes/schema; `docs/implementation/feature-spec.md` |

## Theo dõi độ phức tạp

Không có vi phạm Constitution được đề xuất. Schema additive cho alert/adjustment và route/KPI mới đang là quyết định cần phê duyệt, không phải ngoại lệ được mặc định chấp thuận.
