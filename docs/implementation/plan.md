# Kế hoạch chuyển đổi kiến trúc theo hướng SOA

**Ngày lập:** 2026-12-10
**Nguồn yêu cầu:** Lộ trình 7 mục do người dùng cung cấp trong cuộc trò chuyện
**Phạm vi:** Chuyển dần các service hiện hữu sang sở hữu dữ liệu độc lập, giao tiếp qua hợp đồng, có thể triển khai và kiểm thử độc lập.
**Trạng thái:** Kế hoạch tuần tự; chưa thực hiện migration hoặc thay đổi code.

> `REQ-001` đến `REQ-007` là mã truy vết riêng của kế hoạch này, được rút ra từ 7 mục trong yêu cầu người dùng; đây không phải mã yêu cầu sản phẩm đã được phê duyệt. Nội dung BE-63–66 và BE-100–101 chưa được cung cấp nên chỉ có task yêu cầu làm rõ, không tự suy diễn tính năng.

## Tóm tắt

Giữ Java, Play Framework, SQL Server, Consul và API Gateway hiện tại; không viết lại toàn hệ thống. Trình tự ưu tiên là xác định quyền sở hữu dữ liệu và hợp đồng trước, loại bỏ truy cập chéo schema, chuyển Report sang read model riêng, rồi mới tách database và quyền truy cập theo service. Mỗi service được chuyển lần lượt, có kiểm chứng đọc/ghi, rollback và tương thích trước khi gỡ cấu trúc cũ.

Kế hoạch không chọn sẵn message broker hoặc công cụ migration mới. Việc dùng REST command, transactional outbox, CDC hay kết hợp phải được quyết định ở bước thiết kế dựa trên hạ tầng được chấp thuận.

## Baseline chức năng hiện trạng

[Business-Functions-Inventory.md](../api/Business-Functions-Inventory.md) là danh mục chức năng hiện có theo routes và mã nguồn; [Business-Rules-v1.1-Code-Assessment.md](../api/Business-Rules-v1.1-Code-Assessment.md) ghi các giới hạn/persistence chưa đạt. Dùng hai tài liệu này làm baseline khi lập bản đồ owner, quyết định phạm vi chuyển đổi và thiết kế kiểm thử hồi quy.

Danh mục hiện trạng **không tự động biến mọi route/chức năng thành yêu cầu mục tiêu**. Trước khi thay đổi hoặc loại bỏ chức năng, cần ghi quyết định `giữ nguyên`, `thay đổi`, `ngừng hỗ trợ` hoặc `chưa rõ` trong ma trận bao phủ; mọi mục `chưa rõ` phải được làm rõ trước khi cắt bỏ. Chỉ các nghiệp vụ đã được duyệt mới trở thành acceptance criteria. Các chức năng chỉ có route hoặc dùng in-memory phải được đánh dấu `UNVERIFIED` cho persistence/runtime cho tới khi có bằng chứng kiểm thử phù hợp.

## Bối cảnh kỹ thuật

**Ngôn ngữ/nền tảng:** Java, Play Framework, SBT.
**Service:** API Gateway, Auth, Catalog, Purchase, Inventory, Sales, Report.
**Dữ liệu hiện tại:** SQL Server, database dùng chung với schema theo service.
**Giao tiếp:** Gateway/Consul và một số client HTTP giữa service; một số repository hiện truy vấn hoặc ghi schema thuộc service khác.
**Nguồn hiện trạng đã xem:** [README](../../README.md), [PurchaseRepository](../../purchase-service/app/repository/PurchaseRepository.java), [CustomerRepository](../../catalog-service/app/repositories/CustomerRepository.java), [ReportModule](../../report-service/app/modules/ReportModule.java), [tài liệu BE-86](../BE86_DOI_SOAT_TON_KHO.md), [script so sánh schema chỉ đọc](../database/06_compare_schema_readonly.sql).

**Giới hạn môi trường được kiểm tra khi lập kế hoạch:** Docker không có trên PATH; Node.js v24.13.0 có. SBT runner được tìm thấy nhưng lệnh kiểm tra kết thúc bất thường trước khi xác nhận phiên bản Java và khả năng chạy test module. Vì vậy kế hoạch yêu cầu SQL Server test database thật cho các kiểm thử SQL Server-specific; không xem mock hoặc H2 là bằng chứng persistence.

**Ràng buộc:** Không chạy migration trên production hoặc database dùng chung nếu chưa có phê duyệt, backup và kế hoạch rollback. Không xóa schema/tables cũ cho tới khi chứng minh không còn caller. Không tự định nghĩa nội dung cho các mã BE còn thiếu.

## Constitution Check

Tệp constitution cũ đã được người dùng dọn khỏi repository; không khôi phục hoặc giả định nội dung của nó. Các nguyên tắc dưới đây chỉ được lấy từ yêu cầu hiện tại:

| Nguyên tắc | Trạng thái | Áp dụng trong kế hoạch |
|---|---|---|
| Giữ stack và service hiện hữu | Đạt | Không đổi Java/Play, SQL Server, Consul hoặc Gateway nếu chưa có quyết định riêng. |
| Mỗi service sở hữu dữ liệu của mình | Mục tiêu | Chặn ghi trực tiếp qua schema service khác; tiến tới database và credentials riêng. |
| Tính nhất quán khi giao tiếp liên service | Cần quyết định/kiểm chứng | Dùng idempotency, outbox/inbox hoặc saga phù hợp; không giả định transaction phân tán. |
| Giữ tương thích API | Mục tiêu | Chuẩn hóa versioning có lộ trình; duy trì alias trong thời gian chuyển đổi. |
| An toàn dữ liệu và rollout | Bắt buộc | Migration có version, backup, kiểm thử, read-back và rollback. |
| Không bịa nghiệp vụ còn thiếu | Bắt buộc | BE-63–66 và BE-100–101 bị chặn cho đến khi có mô tả được duyệt. |

## Applied Guidelines

- Không áp dụng guideline chuyển framework: đây là tái cấu trúc kiến trúc trên Java/Play hiện hữu, không phải migration framework.
- Không thêm broker, database engine hoặc nền tảng deploy mới trong kế hoạch nếu chưa có quyết định được duyệt.

## Yêu cầu truy vết

| REQ ID | Yêu cầu từ roadmap |
|---|---|
| REQ-001 | Xác định service owner, chủ sở hữu dữ liệu và làm rõ các mã BE chưa có mô tả. |
| REQ-002 | Loại bỏ truy cập đọc/ghi trực tiếp qua schema của service khác; dùng hợp đồng API/sự kiện có retry và idempotency. |
| REQ-003 | Tách Report khỏi database giao dịch bằng read model/reporting store riêng. |
| REQ-004 | Chuẩn hóa hợp đồng REST, versioning, lỗi, phân trang, xác thực và contract test; giữ Gateway làm ingress cho client. |
| REQ-005 | Chuyển dần sang database và credential riêng cho từng service, có least privilege. |
| REQ-006 | Quản lý schema bằng migration tương thích, expand–migrate–contract và xử lý schema drift như `sales.Prescriptions.BranchId`. |
| REQ-007 | Đặt cổng test theo service, hợp đồng và E2E; xác minh persistence, branch scope, retry và lỗi liên service. |

## Implementation Steps

### Phase 1 — Chuẩn bị và quyết định kiến trúc

#### P1.1 — Lập bản đồ sở hữu dữ liệu và phụ thuộc
- **Requirements:** REQ-001, REQ-002, REQ-005
- **Design inputs:** yêu cầu người dùng; [danh mục chức năng hiện trạng](../api/Business-Functions-Inventory.md); [báo cáo đối chiếu code](../api/Business-Rules-v1.1-Code-Assessment.md); các repository và schema hiện hữu.
- **Mô tả:** Lập bảng service → bảng/schema sở hữu; lập danh sách mọi truy vấn/ghi chéo service, caller HTTP, transaction boundary và dữ liệu dùng chung. Đối chiếu từng nhóm chức năng hiện trạng với service owner và route liên quan để không bỏ sót luồng trong giai đoạn chuyển đổi. Xác nhận các nhóm sở hữu đề xuất: Auth, Catalog, Purchase, Inventory, Sales; Report chỉ sở hữu dữ liệu tổng hợp.
- **Deliverable:** owner map và ma trận chức năng `hiện trạng → owner → quyết định phạm vi → contract mục tiêu → bằng chứng kiểm thử`; các mục chưa được duyệt phải giữ trạng thái `chưa rõ`, không tự suy diễn.

#### P1.2 — Làm rõ mã BE chưa có đặc tả
- **Requirements:** REQ-001
- **Design inputs:** danh sách BE người dùng đã cung cấp.
- **Mô tả:** Xin mô tả nghiệp vụ, actor, API, dữ liệu và tiêu chí nghiệm thu cho BE-63–66 và BE-100–101. Không tạo route, schema, task triển khai hoặc giả định nội dung cho các mã này trước khi được duyệt.

#### P1.3 — Chốt hợp đồng và cách xử lý giao dịch liên service
- **Requirements:** REQ-002, REQ-003, REQ-004, REQ-006
- **Design inputs:** [PurchaseRepository](../../purchase-service/app/repository/PurchaseRepository.java), [CustomerRepository](../../catalog-service/app/repositories/CustomerRepository.java), [tài liệu BE-86](../BE86_DOI_SOAT_TON_KHO.md).
- **Mô tả:** Ghi quyết định cho Purchase→Inventory (REST command hay event), Catalog→Sales (xóa phụ thuộc hay projection), Report ingestion (outbox/CDC/khác), idempotency, retry, timeout, trạng thái pending và bù trừ. Chốt API compatibility và rollout schema. Chưa bắt đầu coding phần phụ thuộc vào quyết định này.

#### P1.4 — Chốt môi trường và chuẩn bằng chứng kiểm thử
- **Requirements:** REQ-007
- **Design inputs:** SBT test suites hiện có; yêu cầu sử dụng SQL Server test database.
- **Mô tả:** Chọn database test tách biệt, tài khoản test riêng, fixture có mã định danh duy nhất và cleanup; ghi rõ lệnh test chuẩn cho từng module. Nếu chưa có SQL Server test database được phép dùng, các tiêu chí persistence phải ghi `UNVERIFIED`, không thay bằng test in-memory.

### Phase 2 — Bỏ phụ thuộc dữ liệu chéo và khôi phục persistence

#### P2.1 — Chuẩn hóa API và contract test
- **Requirements:** REQ-004, REQ-007
- **Design inputs:** `api-gateway/conf/application.conf`, các `conf/routes` hiện có.
- **Mô tả:** Chuẩn hóa đường dẫn versioned, OpenAPI, payload/mã lỗi, pagination, request ID, idempotency và auth. Giữ alias cũ trong thời gian chuyển đổi. Thêm contract tests cho các API liên service và Gateway mapping; không thay đổi caller trước khi contract đã được duyệt.

#### P2.2 — Chuyển nghiệp vụ nhận hàng Purchase–Inventory về Inventory
- **Requirements:** REQ-002, REQ-007
- **Design inputs:** [PurchaseRepository](../../purchase-service/app/repository/PurchaseRepository.java), `inventory-service/conf/routes`, `inventory-service/app/repositories/StockLedgerRepository.java`.
- **Mô tả:** Inventory cung cấp contract nhận hàng đã duyệt và tự tạo lô, cập nhật tồn, ghi ledger trong ranh giới sở hữu của mình. Purchase không còn ghi trực tiếp `inventory.DrugLots`, `inventory.StockByLot` hoặc `inventory.StockLedger`. Bảo đảm xử lý lặp, timeout, retry, trạng thái pending và reconciliation; không tuyên bố atomicity xuyên hai database.

#### P2.3 — Bỏ Catalog truy vấn bảng Sales
- **Requirements:** REQ-002, REQ-007
- **Design inputs:** [CustomerRepository](../../catalog-service/app/repositories/CustomerRepository.java), API khách hàng Catalog và các caller Sales.
- **Mô tả:** Chốt semantics khi khách hàng đã được tham chiếu bởi hóa đơn/đơn thuốc; sau đó bỏ truy vấn trực tiếp `sales.*` khỏi Catalog. Dùng chính sách vòng đời phù hợp hoặc contract/projection đã duyệt; kiểm thử xóa mềm, tra cứu và lịch sử Sales.

#### P2.4 — Tạo read model cho Report
- **Requirements:** REQ-003, REQ-007
- **Design inputs:** [ReportModule](../../report-service/app/modules/ReportModule.java), `report-service/app/repositories/ReportRepository.java`.
- **Mô tả:** Thiết kế store/projection riêng, nguồn cập nhật và cách đối soát. Thay các repository Inventory/Expiry/Transfer đang in-memory bằng implementation bền vững. Chuyển dần truy vấn báo cáo khỏi OLTP; kiểm tra số liệu và branch filter so với nguồn chuẩn.

#### P2.5 — Hoàn thiện persistence Inventory
- **Requirements:** REQ-002, REQ-006, REQ-007
- **Design inputs:** `inventory-service/app/repositories/alerts/`, `adjustments/`, `stocktakes/`, `docs/database/00_import_schema.sql`.
- **Mô tả:** Thay binding in-memory cho low-stock alerts, stock adjustments và stocktakes bằng JDBC. Nếu schema thiếu bảng/cột, tạo migration có version sau khi được duyệt; giữ transaction giữa phiếu điều chỉnh/kiểm kê và ledger nhất quán.

### Phase 3 — Cô lập database và quyền truy cập theo service

#### P3.1 — Chuẩn bị migration framework và cấu hình database riêng
- **Requirements:** REQ-005, REQ-006
- **Design inputs:** `conf/application.conf` của từng service và `docs/database/`.
- **Mô tả:** Chọn cách quản lý migration SQL Server có version và rollback; cấu hình connection riêng theo service thay cho một `DATABASE_URL` chung. Hỗ trợ giai đoạn chuyển đổi có kiểm soát, không đặt credential thật trong repository.

#### P3.2 — Chuyển Auth và Catalog
- **Requirements:** REQ-005, REQ-006, REQ-007
- **Design inputs:** schema `auth.*`, `catalog.*`; Auth/Catalog repositories và migration.
- **Mô tả:** Tạo database riêng, chuyển dữ liệu do Auth/Catalog sở hữu, cấu hình service credential riêng, kiểm tra row counts và API read-back. Không đổi ID hoặc contract trong giai đoạn cutover.

#### P3.3 — Chuyển Inventory và Purchase
- **Requirements:** REQ-002, REQ-005, REQ-006, REQ-007
- **Design inputs:** schema `inventory.*`, `purchase.*`; P2.2 phải hoàn tất trước.
- **Mô tả:** Chuyển dữ liệu mỗi domain sang database riêng; kiểm tra tồn/lô/ledger và phiếu nhập/chi tiết/công nợ bằng API và SQL read-back. Thực hiện Purchase sau khi luồng nhập không còn ghi trực tiếp schema Inventory.

#### P3.4 — Chuyển Sales và Report
- **Requirements:** REQ-003, REQ-005, REQ-006, REQ-007
- **Design inputs:** schema `sales.*`; read model P2.4; API Inventory/Catalog đã chuẩn hóa.
- **Mô tả:** Chuyển Sales sang database riêng; Report đọc từ reporting store thay vì database nghiệp vụ. Xử lý tương thích các khóa tham chiếu, dữ liệu cũ và dữ liệu projection trước khi cutover.

#### P3.5 — Áp least privilege và kiểm tra ranh giới
- **Requirements:** REQ-002, REQ-005, REQ-007
- **Design inputs:** cấu hình production/local của từng service và mapping DB ở P1.1.
- **Mô tả:** Mỗi service chỉ được cấp quyền trên database do nó sở hữu; Report chỉ có quyền đọc projection. Chạy kiểm thử xác nhận credential Purchase không truy cập Inventory DB và tương tự cho mọi cặp service.

### Phase 4 — Tương thích, E2E và gỡ cấu trúc cũ

#### P4.1 — Sửa schema branch ownership và kiểm chứng dữ liệu
- **Requirements:** REQ-006, REQ-007
- **Design inputs:** `sales.Prescriptions`, `sales-service/app/repositories/PrescriptionRepository.java`, `docs/database/06_compare_schema_readonly.sql`.
- **Mô tả:** Chốt cách backfill branch cho prescription cũ từ nguồn đáng tin cậy; không suy ra branch chỉ từ CreatedBy. Áp migration sau backup/approval, cập nhật comparer chỉ đọc để đối chiếu database theo service, xác nhận type/nullability/index/constraint bằng công cụ thích hợp.

#### P4.2 — Chạy bộ nghiệm thu liên service
- **Requirements:** REQ-002, REQ-003, REQ-004, REQ-007
- **Design inputs:** các test module, contract tests và môi trường SQL Server/Consul/Gateway đã được duyệt.
- **Mô tả:** Chạy E2E cho Purchase→Inventory, Sales FEFO/restore/compensation, prescription cross-branch, Report projection/parity và API version compatibility. Bao gồm thiếu token, lỗi upstream, timeout, retry trùng, branch isolation và SQL read-back. Mỗi tầng ghi lệnh, exit code, pass/fail/skip; không dùng script root đã bị xóa làm điều kiện tiên quyết.

#### P4.3 — Gỡ quyền/schema cũ và cập nhật vận hành
- **Requirements:** REQ-002, REQ-004, REQ-005, REQ-006
- **Design inputs:** kết quả P3.5/P4.2 và hướng dẫn hiện có trong `README.md`, `docs/RUN_LOCAL.md`.
- **Mô tả:** Chỉ sau khi log/kiểm thử chứng minh không còn caller, thu hồi quyền chéo, bỏ compatibility view/alias/schema cũ theo từng đợt. Cập nhật hướng dẫn hiện đang trỏ tới các script đã xóa; giữ rollback trong thời hạn vận hành đã duyệt.

## Thứ tự và cổng dừng

Các phase phải chạy tuần tự; không bắt đầu tách database trước khi P2 loại bỏ truy cập chéo. Mỗi phase chỉ đạt khi test và đọc lại dữ liệu tương ứng đạt trên môi trường test được duyệt.

1. **Gate A:** P1 hoàn tất; các quyết định và mã BE thiếu đã được ghi rõ. BE chưa có mô tả không được triển khai.
2. **Gate B:** P2 không còn in-memory repository thuộc phạm vi; các service gọi nhau qua contract đã duyệt.
3. **Gate C:** P3 từng database đã chuyển dữ liệu, read-back đạt, credential bị giới hạn đúng owner.
4. **Gate D:** P4 E2E và rollback đạt; sau đó mới thu hồi quyền/schema cũ.

## Chiến lược kiểm thử

- **appType:** REST API và giao tiếp service-to-service; không có browser UI trong phạm vi.
- **Critical journeys:**
  1. Duyệt phiếu nhập, Inventory tạo lô/cộng tồn/ghi ledger; retry không cộng tồn lần hai.
  2. Inventory unavailable hoặc timeout; Purchase giữ trạng thái có thể đối soát, không báo thành công giả.
  3. Catalog quản lý khách hàng mà không truy vấn trực tiếp database Sales; Sales vẫn đọc được khách hàng và lịch sử theo chính sách đã duyệt.
  4. Report nhận dữ liệu vào read model, kết quả đối soát được với nguồn giao dịch và giữ branch scope.
  5. Sales hoàn tất hóa đơn theo FEFO; lỗi giữa chừng được retry/compensate idempotent.
  6. Mỗi service chạy bằng credential riêng và bị từ chối khi truy cập database service khác.
- **Primary validation stack:** SBT module tests; contract tests HTTP; SQL Server test database thật cho migration/transaction/persistence; Consul + Gateway + service instances cho E2E.
- **Infra tier:** Docker hiện không khả dụng theo lần kiểm tra; không chọn H2 thay SQL Server cho T-SQL-specific behavior. Dùng SQL Server test database được cấp riêng. Nếu không có test database, ghi tầng SQL là `UNVERIFIED`, không hạ cấp thành PASS.
- **Browser tier:** Không áp dụng vì REST API không có UI.
- **Dependencies:** Mỗi module test dùng stub/mock HTTP cho service ngoài; contract test xác nhận giao thức; E2E dùng service thật. Không cần cài broker trước khi ADR xác định có dùng hay không.
- **Test data:** Fixture branch và ID riêng cho mỗi test; tạo bằng seed/test setup; dùng transaction rollback hoặc cleanup; tuyệt đối không dùng database production.
- **PASS:** Lệnh kết thúc exit code 0; ghi pass/fail/skip; write/read-back đúng; retry không nhân đôi; branch isolation đạt; các service không truy cập DB ngoài quyền.
- **Known gaps:** SQL Server test DB, Java/SBT execution và các hợp đồng còn chờ quyết định chưa được xác minh trong lúc lập plan. Không có browser test; không có message broker được chọn.
- **Review:** Xác nhận schema ownership, contract/version, least privilege, migration rollback, consistency model, metrics/log correlation và không còn cross-schema direct access trước khi kết luận SOA target đạt.

## Cấu trúc dự kiến

```text
docs/
  api/openapi/                     # Hợp đồng REST được duyệt
  architecture/decisions/          # ADR ranh giới, outbox, reporting, migration
  database/migrations/<service>/   # Migration có phiên bản theo service
  implementation/
    plan.md                         # Kế hoạch này
    feature-coverage.md             # Ma trận hiện trạng → quyết định → kiểm thử
    checkpoints/
      spec-to-plan.yaml
      plan-to-tasks.yaml
<service>-service/
  conf/application.conf             # Cấu hình riêng theo database/service
  app/                              # Controller/service/repository của bounded context
  test/                             # Unit, SQL integration, contract tests
report-service/
  app/repositories/reports/         # Repository của read model bền vững
```

## Task Breakdown

### Phase 1: Setup và quyết định nền tảng

- [ ] T001 [Plan:1.1] Lập bảng owner→table/schema và danh sách caller đọc/ghi chéo; rà các truy vấn trong `purchase-service/app/repository/PurchaseRepository.java`, `catalog-service/app/repositories/CustomerRepository.java`, `report-service/app/repositories/ReportRepository.java` và các repository service khác. Đối chiếu từng nhóm chức năng trong `docs/api/Business-Functions-Inventory.md` với service owner, route, persistence và quyết định `giữ nguyên/thay đổi/ngừng hỗ trợ/chưa rõ`; lưu ma trận tại `docs/implementation/feature-coverage.md`, không tự biến chức năng hiện trạng thành yêu cầu sản phẩm.
- [ ] T002 [Plan:1.2] Bổ sung mô tả được duyệt cho BE-63–66 và BE-100–101 vào `docs/implementation/feature-spec.md`; không tạo nghiệp vụ hoặc API suy đoán.
- [ ] T003 [Plan:1.3] Tạo `docs/architecture/decisions/ADR-001-interservice-consistency.md` để chốt REST command/event cho Purchase→Inventory, semantics Catalog–Sales và consistency/idempotency/retry/compensation.
- [ ] T004 [Plan:1.3] Tạo `docs/architecture/decisions/ADR-002-reporting-and-database-cutover.md` để chốt Report ingestion và thứ tự tách database; không chốt broker/CDC nếu chưa xác nhận hạ tầng/quyền vận hành.
- [ ] T005 [Plan:1.4] Ghi môi trường SQL Server test, tài khoản, backup/rollback, fixture/cleanup và lệnh test module vào `docs/implementation/testing-environment.md`.

### Phase 2: Hợp đồng và loại bỏ phụ thuộc chéo

- [ ] T006 [Plan:2.1] Chuẩn hóa API versioning/OpenAPI và compatibility policy trong `docs/api/`; đồng bộ Gateway mapping trong `api-gateway/conf/application.conf` và route files mà không bỏ alias đang có.
- [ ] T007 [Plan:2.1] Thêm contract tests cho Gateway→service, Sales→Inventory/Catalog và Purchase→Inventory trong test modules tương ứng.
- [ ] T008 [Plan:2.2] Thêm contract nhận hàng đã duyệt ở `inventory-service/conf/routes`, `inventory-service/app/controllers/` và `inventory-service/app/services/`; đảm bảo Inventory tự ghi lô, tồn, ledger với idempotency key.
- [ ] T009 [Plan:2.2] Chuyển quy trình approve trong `purchase-service/app/repository/PurchaseRepository.java` và service/controller tương ứng sang contract/outbox đã duyệt; loại bỏ SQL ghi `inventory.*` khỏi Purchase.
- [ ] T010 [Plan:2.2] Thêm test cho nhận hàng thành công, retry trùng, timeout, Inventory không khả dụng, reconciliation và SQL read-back trong `purchase-service/test/` và `inventory-service/test/`.
- [ ] T011 [Plan:2.3] Chốt semantics xóa/ngừng hoạt động khách hàng đã được Sales tham chiếu; ghi quyết định trước khi thay đổi hành vi hiện tại.
- [ ] T012 [Plan:2.3] Loại bỏ truy vấn `sales.*` khỏi `catalog-service/app/repositories/CustomerRepository.java`; thêm test Catalog/Sales theo chính sách đã duyệt.
- [ ] T013 [Plan:2.4] Tạo schema và cơ chế cập nhật read model của Report trong `report-service/` và `docs/database/migrations/report/` theo ADR.
- [ ] T014 [Plan:2.4] Thay binding in-memory của Inventory/Expiry/Transfer reports trong `report-service/app/modules/ReportModule.java`; kiểm thử persistence, branch filter và đối soát kết quả.
- [ ] T015 [Plan:2.5] Thay in-memory bindings low-stock alert, adjustment, stocktake bằng JDBC trong `inventory-service/app/repositories/` và module liên quan; thêm migration có version và transaction/read-back tests.

### Phase 3: Database riêng theo service

- [ ] T016 [Plan:3.1] Thiết lập migration có version và connection config per-service trong các `*/conf/application*.conf`; hỗ trợ chạy local/test/production bằng biến cấu hình riêng, không commit secret.
- [ ] T017 [Plan:3.2] Tạo database Auth/Catalog, di chuyển dữ liệu `auth.*` và `catalog.*`, chuyển cấu hình các service, rồi xác minh count/API read-back và rollback.
- [ ] T018 [Plan:3.3] Tạo database Inventory/Purchase và di chuyển dữ liệu sau khi T009 hoàn tất; xác minh tồn, lô, ledger, phiếu nhập, chi tiết và công nợ.
- [ ] T019 [Plan:3.4] Tạo database Sales và di chuyển dữ liệu Sales; xác minh invoice/prescription read-back trước cutover.
- [ ] T020 [Plan:3.4] Tạo reporting database/read store, nạp projection ban đầu và xác minh tính nhất quán với nguồn Sales/Inventory/Purchase.
- [ ] T021 [Plan:3.5] Cấp DB credential riêng theo service, áp least privilege và thêm kiểm thử từ chối truy cập database không thuộc owner.
- [ ] T022 [Plan:3.5] Cập nhật `docs/database/06_compare_schema_readonly.sql` hoặc tạo comparer chỉ đọc theo từng service database; xác minh script chỉ đọc, kiểm tra schema phù hợp và không thay DDL/data.

### Phase 4: Nghiệm thu, rollback và dọn cấu trúc cũ

- [ ] T023 [Plan:4.1] Chốt nguồn backfill branch đã được duyệt, thêm migration cho `sales.Prescriptions.BranchId` và kiểm tra dữ liệu cũ; không suy ra branch từ `CreatedBy`.
- [ ] T024 [Plan:4.2] Thêm và chạy E2E Purchase→Inventory qua Gateway/Consul/SQL Server: approve, retry trùng, timeout/reconciliation, tồn và ledger read-back.
- [ ] T025 [Plan:4.2] Thêm và chạy E2E Sales FEFO/restore/compensation cùng kiểm tra prescription cross-branch trên schema đã migrate.
- [ ] T026 [Plan:4.2] Thêm và chạy E2E Report projection/parity, API version compatibility, branch/role filters và failure/retry cases; đối chiếu từng chức năng được duyệt trong `docs/implementation/feature-coverage.md` với test hồi quy/contract/integration phù hợp, ghi rõ `UNVERIFIED` và xác nhận không route/chức năng nào bị loại bỏ ngoài quyết định đã duyệt.
- [ ] T027 [Plan:4.3] Chỉ sau khi chứng minh không còn caller, thu hồi cross-database grants, bỏ các truy vấn/compatibility objects cũ theo từng service; giữ backup và rollback window.
- [ ] T028 [Plan:4.3] Cập nhật `README.md`, `docs/RUN_LOCAL.md`, `docs/RUN-FULL-DEMO.md`, `docs/ADD_NEW_SERVICE.md` và tài liệu BE liên quan để bỏ hướng dẫn tới các script đã xóa và mô tả cách test/migrate mới.

## Dependencies và thứ tự thực thi

- T001–T005 là nền tảng; T002 chặn mọi triển khai liên quan đến các mã BE chưa mô tả.
- T001 tạo owner map và ma trận chức năng; các quyết định phạm vi chưa rõ phải được phê duyệt trước khi thay đổi hoặc loại bỏ chức năng. Ma trận là đầu vào cho T026.
- T006–T007 phải xong trước khi thay đổi giao tiếp service.
- T008 phải có trước T009; T009–T010 phải đạt trước khi tách database Inventory/Purchase.
- T011 phải được duyệt trước T012.
- T013 phải có trước T014 và T020.
- T016 là prerequisite cho T017–T022. Chuyển database tuần tự từng bounded context; không chạy nhiều cutover cùng lúc.
- T026 chỉ được chạy sau T021–T025 và được phê duyệt rollback.
- T027 hoàn tất sau khi lệnh vận hành/test mới đã chạy thành công.

## Requirement Mapping

| REQ ID | Mô tả | Plan Items | Implementation Evidence |
|---|---|---|---|
| REQ-001 | Quyền sở hữu dữ liệu, chức năng hiện trạng và mã BE còn thiếu | P1.1, P1.2 | Owner map; ma trận feature-coverage; đặc tả được duyệt; không tự suy diễn BE-63–66/100–101 |
| REQ-002 | Loại bỏ truy cập trực tiếp qua schema service khác | P1.1, P1.3, P2.2, P2.3, P3.3, P3.5, P4.2 | Purchase/Inventory contracts, Catalog customer policy, DB permissions và source scan |
| REQ-003 | Report có read model riêng, bền vững | P1.3, P2.4, P3.4, P4.1 | Report projection schema/repository, parity tests và E2E |
| REQ-004 | Hợp đồng API versioned, có Gateway/contract tests | P1.3, P2.1, P4.3 | OpenAPI, route mapping, compatibility và contract tests |
| REQ-005 | Database/credential độc lập theo service | P1.1, P3.1–P3.5 | Database per service, connection config, least-privilege test |
| REQ-006 | Migration có version và rollout expand–migrate–contract | P1.3, P2.5, P3.1–P3.4, P4.1–P4.2 | Migration scripts, branch backfill, comparer và rollback evidence |
| REQ-007 | Kiểm thử module, contract, persistence, feature parity và E2E | P1.4, P2.1–P2.5, P3.2–P3.5, P4.1–P4.2 | Test reports có exit code, SQL read-back, failure/retry/branch coverage và trạng thái từng chức năng được duyệt |
