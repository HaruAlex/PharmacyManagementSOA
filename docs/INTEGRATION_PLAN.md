# Integration Plan

**Trạng thái:** Giai đoạn 0/1 đã hoàn tất; người dùng đã duyệt Giai đoạn 1.
Giai đoạn 2 đang triển khai; cổng runtime Giai đoạn 2 chưa chạy vì môi trường
hiện thiếu cấu hình DB/JWT/seeder. Chưa bắt đầu Giai đoạn 3.

## Giai đoạn 0 — Khảo sát

- [x] Đọc `INTEGRATION_PROMPT.md`, khảo sát repo/cấu hình/routes/logs.
- [x] Chạy Consul, Gateway, Auth, Catalog, Purchase, Inventory, Sales bằng SBT; kiểm tra `/health`, registry Consul và proxy thực tế.
- [x] Ghi lỗi tái hiện, nguyên nhân và các lệch API vào `docs/INTEGRATION_AUDIT.md`.
- [x] Lập checklist này.
- [x] Không sửa code. Auth dev seeder đã chạy với sự cho phép của người dùng.
- [x] **Cổng:** Người dùng đã xác nhận kế hoạch và cho phép bắt đầu Giai đoạn 1.

## Các quyết định cần chốt trước khi triển khai

- [x] **Prefix public:** checklist hiện dùng `/api/auth`, `/api/catalog`,
  `/api/purchase`, `/api/inventory`, `/api/sales`; giữ `/catalog` làm alias
  tương thích ngược.
- [ ] **Database/schema:** hiện năm service cùng dùng `PharmacyManagementSOA`. Chốt phương án tách database riêng hay giữ một database nhưng tách schema; xác nhận tên database/schema và kế hoạch migration/backup trước khi thay đổi.
- [ ] **ID contract:** Auth dùng `Integer`, các service còn lại trộn `Long`/`Integer`/`String`. Chốt kiểu ID chuẩn và cách migrate/serialize; đề xuất dùng số nguyên 64-bit cho ID nghiệp vụ mới và chuyển đổi có tương thích ngược, nhưng không tự áp dụng khi chưa duyệt.
- [ ] **Auth dev seed:** khi chạy `sbt run`, Auth seed tạo/cập nhật demo accounts. Lần khảo sát đã được cho phép; trước các lần chạy có seed sau này, xác nhận DB đích/backup và có thể cấu hình chế độ kiểm thử tách biệt.

## Giai đoạn 1 — Gateway + Consul (ưu tiên cao nhất)

- [x] **Consul registration helper** dùng chung: cấu hình service
  name/address/port/Consul, ID duy nhất theo instance/hostname/port, `/health`,
  interval/timeout, deregister và shutdown lifecycle thật.
- [x] Áp helper cho Gateway và đúng năm service trong phạm vi; dùng
  `ServiceAddress`/runtime port từ cấu hình; health endpoint không yêu cầu JWT.
- [x] **Resolver chung** dùng Consul health API (`passing`), cache TTL ngắn và
  thread-safe round-robin; Gateway cùng Auth/Catalog và Sales/Inventory client
  dùng resolver.
- [x] Đưa service routing và role rules ra cấu hình; hỗ trợ prefix public và
  ghi contract vào `docs/ROUTING.md`.
- [x] Gateway giữ method, path/query, body, headers cần thiết và upstream
  status; retry loại instance đã lỗi; lỗi Gateway có envelope chuẩn.
- [x] Thêm JWT validation tại Gateway (trừ POST login/refresh), role/method
  rules theo cấu hình, branch claim/header validation và identity/request
  header forwarding.
- [x] Chuẩn hóa Gateway errors, cấu hình CORS theo public prefixes, timeout và
  stable request ID.
- [x] Bổ sung focused tests cho failover, no-instance, CORS preflight, resolver
  round-robin, route config (bao gồm profile stub), JWT/branch, và
  method/query/body/status/header forwarding.
- [x] Ghi thay đổi và giới hạn còn lại trong `docs/CHANGELOG_INTEGRATION.md`.
- [x] Thêm fixture stub trong `tests/gateway-stub/` và profile chỉ cấu hình
  route/role; đã gọi fixture qua Gateway chính.
- [x] Tạo commit riêng cho từng nhóm thay đổi độc lập; không gộp commit của
  người khác.

### Cổng kiểm tra runtime Giai đoạn 1 — 2026-11-30

- [x] Chỉ một Gateway chính chạy ở cổng `9000`; stub tùy chọn ở `9100`, không
  có code định tuyến/xác thực stub trong Gateway.
- [x] Consul health `passing` cho Gateway, năm service, Catalog `9012`,
  Inventory `9013` và stub; mọi `ServiceAddress` đăng ký được whitelist.
- [x] Gọi đủ `/api/auth`, `/api/catalog`, `/api/purchase`, `/api/inventory`,
  `/api/sales` qua Gateway; `X-Served-By` xác nhận đúng service.
- [x] Smoke kiểm tra không token `401`, sai role `403`, sai branch `403`, route
  không cấu hình `404`, và stub probe `200`.
- [x] Inventory hai instance: 10 request luân phiên; dừng `9013` vẫn thành
  công 10/10; dừng hết trả `503 SERVICE_UNAVAILABLE` đúng error envelope.
- [x] Error envelope cho route 404 được kiểm tra runtime; các envelope 502 và
  504 được xác nhận bằng Gateway unit tests với lỗi transport/timeout giả lập.
- [x] Endpoint DB của năm service đồng bộ SQL Server
  `localhost:1433/PharmacyManagementSOA`; TCP `1433` reachable.
- [ ] Chưa chứng minh độc lập nguyên nhân native của mã thoát lịch sử Catalog
  `-1073740791`: không tìm thấy `hs_err_pid*.log`. Log lần chạy lỗi có
  `ServerAlreadyBootingException` và lỗi tạo SBT named-pipe lock (Windows
  error 5); tách build directory đã giúp `9002/9012` cùng lên ở heap 512 MB,
  nhưng chưa đủ bằng chứng khẳng định chính lỗi native lịch sử cũng do đó.

**Trạng thái cổng:** người dùng đã duyệt Giai đoạn 1 kèm hai ghi chú về mã
thoát Catalog `9012` và kiểm tra runtime 502/504. Các bằng chứng và giới hạn
được ghi trong `docs/INTEGRATION_REPORT.md`.

Các API contract không khớp của Auth–Catalog và Sales–Inventory vẫn được giữ nguyên trong Giai đoạn 1; việc sửa business routes/payloads thuộc các giai đoạn tích hợp sau.

## Giai đoạn 2 — JWT và phân quyền đồng bộ

- [x] Chốt và cấu hình chung `issuer`, `audience`, key/secret; Auth là nơi duy
  nhất phát hành JWT với claims chuẩn. Bằng chứng test hiện chỉ có unit test;
  runtime chưa xác minh.
- [x] Validate JWT ở từng service nghiệp vụ (trừ health/Swagger); middleware
  chuẩn hóa user/role/branch và kiểm soát dữ liệu theo branch. Bằng chứng hiện
  chỉ có unit test; runtime chưa xác minh.
- [ ] Áp role policy theo endpoint đã nêu; xác nhận mọi route không thể truy cập khi thiếu token hợp lệ.
- [x] Auth→Catalog chuyển tiếp JWT người dùng gốc và `X-Request-Id`; khi
  chọn branch gửi `X-Branch-Id`, khi AD gán branch không gửi branch header.
  Đã test bằng HTTP client thật tới local HTTP server (không dùng Fake); đây
  chỉ có unit test, chưa phải runtime giữa services.
- [x] Các lời gọi service-to-service hiện có chuyển tiếp JWT gốc,
  `X-Branch-Id`, `X-Request-Id`; target qua resolver Consul. Bằng chứng test
  hiện chỉ có unit test; runtime xác nhận còn chờ.
- [x] Thêm internal audit write API và shared client qua resolver; đã nối log
  giá Catalog, điều chỉnh kho Inventory, hủy hóa đơn Sales; Auth tiếp tục log
  đổi quyền qua AuditService. Hiện chỉ có unit test; ghi nhận DB runtime còn
  chờ.
- [ ] Chạy `scripts/test-phase2-gateway.ps1` để xác nhận login/refresh/logout, invalid/expired token, role, branch, request ID và audit qua HTTP runtime.
- [ ] Prescriptions: AD/SP được truy cập, WH bị 403. Ghi nhận tồn đọng: SP hiện có thể đọc hồ sơ đơn thuộc chi nhánh khác nếu biết ID; script có probe cần fixture, chưa xác minh runtime.

### Cổng runtime Giai đoạn 2 — đang chờ chạy thủ công

- [ ] Đặt các biến môi trường và chạy stack theo `docs/RUN_LOCAL.md`.
- [ ] Login qua Gateway; gọi trực tiếp cả năm service: thiếu token → 401, sai role → 403, đúng role → 200.
- [ ] Xác minh branch isolation cho WH/SP và chain-wide read cho AD; kiểm tra body không thể ghi đè branch/actor.
- [ ] Audit: JWT + secret hợp lệ ghi được; thiếu/sai secret bị 401/403; `/internal/audit` qua Gateway trả 404.
- [ ] Audit rows sau thay đổi giá và điều chỉnh kho; invoice-cancel audit là
  `SKIP` theo chỉ thị không hủy hóa đơn.

### Kết quả preflight runtime Giai đoạn 2 — 2026-11-30

- [x] Đọc branch assignment bằng truy vấn chỉ đọc: WH có branch 1/2, SP có
  branch 2; dùng A=2, B=3 thì B không được gán cho WH/SP. Không sửa assignment.
- [x] Fixture tồn kho đọc được: lot 3 thuộc branch 2, drug 2, quantityBase
  `800.00`; chưa có thao tác ghi tồn.
- [ ] Chưa khởi chạy service hay runtime script: các biến môi trường bắt buộc
  không có trong process/User/Machine scope của tiến trình hiện tại.
- [ ] Fixture giá chưa dùng được: truy vấn chỉ đọc `catalog.DrugUnitConversions`
  lỗi SQL Server 207 (`Invalid column name 'SalePrice'`). Không sửa schema/DB
  khi chưa được duyệt; vì vậy chưa chạy price mutation.
- [ ] Không hủy hóa đơn theo chỉ thị người dùng; invoice-cancel audit probe sẽ
  là `SKIP`, không được tính là `PASS`.

Trong phiên kiểm tra hiện tại, `Test-NetConnection 127.0.0.1 -Port 1433` trả
`True`, nhưng biến môi trường DB, JWT, application secret và seed passwords
đều thiếu ở process/User/Machine scope; vì vậy chưa khởi chạy stack hay xác
nhận runtime. Ngoài ra, schema DB hiện tại không có cột `SalePrice` mà Catalog
cần để đọc/đổi giá. Lệnh kiểm tra và output mong đợi nằm trong `docs/RUN_LOCAL.md`.

## Giai đoạn 3 — Tích hợp nghiệp vụ

- [ ] Thêm HTTP client có timeout/retry phù hợp; không retry thao tác ghi nếu chưa idempotent.
- [ ] Purchase/Inventory/Sales lấy thuốc, đơn vị, supplier/customer/branch từ Catalog; validate ID trước khi ghi; ghi nhận riêng các yêu cầu giá/tồn tối thiểu còn thiếu.
- [ ] Purchase receipt được duyệt -> Inventory tạo/cập nhật lô và tồn idempotent; supplier return trừ tồn.
- [ ] Sales invoice -> Inventory FEFO/deduct; lưu lô và giá vốn; xử lý timeout/lỗi/compensation; return/cancel hoàn đúng lô.
- [ ] Đảm bảo chống oversell bằng transaction/conditional update; không bán thuốc hết hạn; validate prescription khi bắt buộc.
- [ ] Hoàn thiện stock transfer xuất/nhận/chênh lệch và quyền theo branch.
- [ ] Inventory lấy ngưỡng cảnh báo từ Catalog/cấu hình.
- [ ] Integration tests cho concurrency, idempotency và compensation.

## Giai đoạn 4 — Chuẩn hóa, kiểm thử, bàn giao

- [ ] Chuẩn hóa JSON camelCase, ngày UTC ISO-8601, ID, pagination, response envelope và HTTP status.
- [ ] Tách database/schema theo phương án đã duyệt; không truy vấn chéo DB.
- [ ] Hoàn thiện `.env.example`, migrations/seeds; không đưa secret vào repo. Không dùng Docker/Compose.
- [ ] Postman collection chạy qua Gateway với biến môi trường và chuỗi nghiệp vụ tối thiểu theo prompt.
- [ ] Thêm smoke test Gateway; thêm stub trong `tests/` chỉ bằng cấu hình, không sửa code Gateway; không tạo Report Service.
- [ ] Xuất `docs/ADD_NEW_SERVICE.md`, `docs/ROUTING.md`, `docs/INTEGRATION_REPORT.md` (sơ đồ, routes, sequence nhập/bán/chuyển, lỗi đã sửa, chạy hệ thống, tồn đọng, sprint sau).
- [ ] Chạy toàn bộ cổng kiểm tra; báo cáo kết quả cuối. Mỗi bước sửa tạo commit riêng, không gộp commit của người khác.

## Điều kiện bắt đầu

- Giai đoạn 0 đã hoàn tất; người dùng đã xác nhận kế hoạch và prefix public.
- Giai đoạn 1 đã được người dùng duyệt; hai vấn đề tồn đọng tiếp tục được theo
  dõi trong `docs/INTEGRATION_REPORT.md`.
- Giai đoạn 2 đang được triển khai theo thứ tự đã yêu cầu.
