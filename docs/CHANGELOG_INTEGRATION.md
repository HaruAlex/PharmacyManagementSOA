# Integration change log

## Giai đoạn 1 — Gateway và Consul

- Added a shared Consul registration module and health-based round-robin
  resolver under `shared/src/main/java/integration/consul`.
- Wired Gateway and the five in-scope services to shared Consul registration,
  container-resolvable addresses, runtime ports, unique default instance IDs,
  configurable health checks, and Play shutdown deregistration.
- Routed Gateway service discovery through the shared resolver and moved
  public service mapping and role policy to `api-gateway/conf/application.conf`.
- Preserved the approved public prefixes: `/api/auth`, `/api/catalog`,
  `/api/purchase`, `/api/inventory`, and `/api/sales`; `/catalog` remains a
  deprecated compatibility alias.
- Added Gateway JWT/role/branch validation, trusted identity forwarding,
  stable request IDs, upstream method/path/query/body/status handling, retry
  exclusion, standard error envelopes, and CORS for the public prefixes.
- Updated Auth-to-Catalog and Sales-to-Inventory clients to resolve healthy
  instances through Consul instead of fixed URLs.
- Đã thêm `.env.example` làm mẫu cấu hình biến môi trường (không commit mật khẩu/secret thật) để chạy trực tiếp toàn bộ hệ thống trên máy local (Consul + SQL Server + Gateway + 5 service). Docker/Compose không thuộc cổng kiểm tra.
- Added focused Gateway and Auth tests, route contract documentation, new
  service instructions, and a smoke-test script.
- At the time of this initial change-log entry, Gateway tests passed, including
  retry/no-instance, CORS preflight, and loading the config-only stub profile;
  Auth tests passed and Catalog, Purchase, Inventory, and Sales compiled. The
  live smoke, multi-instance, and stub results are recorded in the later gate
  section below.

Trạng thái kiểm tra Cổng Giai đoạn 1: người dùng quyết định không sử dụng Docker, chạy kiểm thử trực tiếp trên máy local (Consul v2.1.0 + SQL Server + Play/SBT).

## Ghi nhận Giai đoạn 1 — 2026-11-30

- Đổi `shared/src/main/java/integration/consul/ConsulServiceRegistration.java`
  để không đăng ký/deregister khi chạy test Play, đồng thời vẫn đăng ký thật
  và thêm stop hook trong môi trường runtime.
- Thêm hostname/container address compatibility cho health filter host
  whitelist của Gateway và các service trong phạm vi.
- Sửa compile mismatch trong `sales-service/app/clients/InventoryClient.java`
  bằng cách giữ route lookup/deduct FEFO ở trạng thái `UnsupportedOperationException`
  rõ ràng; implementation FEFO thuộc Giai đoạn 3, không bịa dữ liệu hoặc
  invoice ID giả.
- Cập nhật fixture `tests/gateway-stub/StubService.ps1` để instance ID dùng
  hostname/container address thay cho tên máy cố định.

## Chính sách host và môi trường local

- Commit `fc9aace` đã thay wildcard host policy cũ bằng whitelist environment
  local cụ thể: `localhost`, `127.0.0.1`, và `::1`.
- Việc thắt host này nhằm cho phép Consul gọi `/health` bằng địa chỉ local
  mà không giữ whitelist `"."`/mọi host. Nó không phải là tắt
  `AllowedHostsFilter`.
- Trong môi trường phát triển local, chỉnh `ServiceAddress` theo địa chỉ IPv4
  reachable và thêm address đó vào cấu hình host của từng service nếu nó khác
  `127.0.0.1`; không thêm wildcard cho production.

The historical findings in [`INTEGRATION_AUDIT.md`](./INTEGRATION_AUDIT.md)
are a snapshot from Phase 0. The Auth-Catalog branch lookup path and response
were rechecked for Phase 2 below; Sales-Inventory operations remain a separate
integration item.

## Kiểm kê Gateway và stub — 2026-11-30

- Chỉ có một project Gateway: `api-gateway/`, Play application duy nhất ở cổng
  `9000`. Các file chính là `build.sbt`, `conf/routes`,
  `conf/application.conf`, `conf/application.dev.conf`,
  `conf/application.prod.conf`, `conf/application.stub.conf`, các controller,
  filter, service và test trong `app/` và `test/`.
- Prefix Catalog công khai chuẩn là `/api/catalog`; `/catalog` được giữ làm
  alias deprecated tới khi người dùng xác nhận không còn caller. Không đổi
  code route theo quyết định này.
- Các file bên ngoài project có liên quan trực tiếp: `scripts/run-local.ps1`,
  `scripts/test-phase1-gateway.ps1`, `scripts/smoke-gateway.ps1`,
  `scripts/test-load-balancing.ps1`, `scripts/check-health.ps1`,
  `scripts/status.ps1`, `scripts/start-all.ps1`,
  `scripts/demo-soa-instances.ps1`, `scripts/services.conf`;
  `tests/gateway-stub/StubService.ps1`,
  `tests/gateway-stub/README.md`; và tài liệu
  `docs/ADD_NEW_SERVICE.md`, `docs/CHANGELOG_INTEGRATION.md`,
  `docs/INTEGRATION_AUDIT.md`, `docs/INTEGRATION_PLAN.md`,
  `docs/ROUTING.md`, `docs/RUN_LOCAL.md`, `docs/RUN-FULL-DEMO.md`,
  `docs/TESTING-DEMO.md`, `docs/testing/TEST-ROUND-ROBIN.md`.
- Stub duy nhất là `tests/gateway-stub/StubService.ps1` (cổng `9100`) và
  `tests/gateway-stub/README.md`. Nó chỉ cung cấp `/health` và `/probe`, không
  có logic Gateway, định tuyến hay xác thực.
- `scripts/run-local.ps1` là launcher được dùng cho gate; chỉ cho phép Gateway
  chính ở `9000`, và chỉ bật stub khi có `-StartStub`. Stub được gọi qua route
  cấu hình `/api/stub` trên Gateway chính; không có sửa code Gateway dành riêng
  cho stub. Dừng riêng cổng `9100` deregister đúng Consul service ID; đã xác
  minh registration biến mất và listener stub đóng.
- Các launcher cũ `scripts/start-all.ps1` và `scripts/demo-soa-instances.ps1`
  cũng chỉ gọi cùng project `api-gateway` tại `9000`; chúng không triển khai
  Gateway thứ hai. `scripts/smoke-gateway.ps1`, `scripts/test-load-balancing.ps1`,
  `scripts/check-health.ps1`, `scripts/status.ps1` và `scripts/services.conf`
  là script/cấu hình kiểm tra hoặc khởi động cùng Gateway đó.

## Kết quả gate runtime local — 2026-11-30

- Lệnh khởi động:
  `.\scripts\run-local.ps1 -CatalogPorts @(9002,9012) -InventoryPorts @(9003,9013) -StartStub -MaxHeapMb 512`.
  Consul, Gateway `9000`, Auth `9001`, Catalog `9002/9012`, Inventory
  `9003/9013`, Purchase `9004`, Sales `9005` và stub `9100` đều báo `READY`.
  Consul trả `passing` cho các HTTP health check; mọi address đăng ký là
  `127.0.0.1`. SQL Server `127.0.0.1:1433` reachable.
- `scripts/test-phase1-gateway.ps1 -CheckStub` đạt: `/api/auth`,
  `/api/catalog`, `/api/purchase`, `/api/inventory`, `/api/sales` đều tới đúng
  service theo `X-Served-By`; các request probe nhận upstream 404 chuẩn.
  Không token nhận `401 UNAUTHORIZED`, sai role nhận `403 FORBIDDEN`,
  `X-Branch-Id` chưa gán nhận `403 BRANCH_FORBIDDEN`, route không cấu hình
  nhận `404 ROUTE_NOT_FOUND`; stub nhận HTTP 200 qua Gateway chính.
- `-CheckRoundRobin -ExpectedInstances 2` gửi 10 request thành công và luân
  phiên `inventory-service-9013`, `inventory-service-9003` năm lần mỗi
  instance. Sau `-Stop -StopPort 9013`, 10/10 request tiếp tục thành công
  qua `inventory-service-9003`. Sau khi dừng cả hai instance, script xác nhận
  HTTP 503 `SERVICE_UNAVAILABLE` cùng error envelope chuẩn.
- Gateway unit tests xác nhận 404, 502 `UPSTREAM_FAILURE` và 504
  `UPSTREAM_TIMEOUT`, mỗi lỗi có đúng bốn trường
  `success`, `code`, `message`, `requestId`. 502/504 được kiểm tra bằng unit
  test mô phỏng transport failure/timeout, không tuyên bố đã tái hiện bằng
  một upstream lỗi thật trong runtime.
- Hai Catalog instance `9002/9012` cùng lên `READY` với heap 512 MB; instance
  `9012` không còn lỗi SBT sau khi launcher tạo build directory riêng cho mỗi
  instance phụ. Log của lần khởi chạy lỗi trước ghi
  `ServerAlreadyBootingException` / `Could not create lock for \\.\pipe\...`,
  Windows error 5. Không tìm thấy `hs_err_pid*.log`. Bằng chứng này xác nhận
  lỗi SBT named-pipe contention khi dùng chung project directory và cách
  workaround đã hoạt động; nguyên nhân chính xác gắn với mã thoát lịch sử
  `-1073740791` chưa được chứng minh độc lập, nên không kết luận quá mức.
  Catalog dùng SQL Server `PharmacyManagementSOA`, không có file database/lock
  riêng giữa hai tiến trình; hai instance cùng dùng endpoint SQL Server.

## Host whitelist và database

- Commit `fc9aace` hạ whitelist wildcard `"."` xuống các host cụ thể
  `localhost`, `127.0.0.1`, `::1`; dev config cho thêm đúng
  `${service.address}`, còn prod chỉ cho `${service.address}` bắt buộc. Không
  dùng wildcard. Việc này **tăng** giới hạn host so với wildcard, không làm
  giảm bảo mật; dev cho loopback để Consul health check hoạt động, production
  không tự mở rộng host list.
- Consul đăng ký các service trên `127.0.0.1`, khớp whitelist dev và health
  checks đều `passing`. Cấu hình Giai đoạn 2 hiện yêu cầu năm service dùng
  chung `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`; các URL và
  credential SQL không còn có giá trị mặc định trong application configs.

## Giai đoạn 2 — Bước 1: hợp đồng Auth-Catalog

- Đã đối chiếu cấu hình Auth `catalog.service.activeBranchesPath` với route
  Catalog: cả hai dùng `GET /api/v1/catalog/branches`.
- `BranchRepository.findAll()` chỉ trả các chi nhánh `IsActive = 1`;
  `BranchController.list()` trả `{ "items": [...], "total": n }`, mỗi phần tử
  có `id` dạng số nguyên. `HttpBranchLookupClient` đọc `items[].id`, loại ID
  trùng và từ chối response hoặc ID sai định dạng.
- Auth dùng danh sách này để kiểm tra chi nhánh khi gán quyền và chọn chi
  nhánh; JWT lấy `branch_ids` từ các chi nhánh đã gán cho tài khoản. Không cần
  đổi route hoặc response Catalog, nên các prefix công khai `/api/catalog` và
  alias `/catalog` được giữ nguyên.
- Sửa luồng Auth → Catalog: `HttpBranchLookupClient` dùng Java `HttpClient`
  thật, gửi Bearer JWT gốc và `X-Request-Id`; khi chọn chi nhánh gửi thêm
  `X-Branch-Id` đúng bằng chi nhánh đang chọn. Gán/đổi quyền chi nhánh chỉ
  cho AD và cần danh sách toàn chuỗi nên không gửi branch header.
- Login và refresh không gọi Catalog: chúng lấy `branch_ids` từ Auth database;
  logout cũng không có branch lookup. Các thao tác gán quyền, đổi role có thể
  làm thay đổi branch và chọn chi nhánh mới là các đường gọi Catalog.
- `BranchContext` nay để AD không có `X-Branch-Id` đọc toàn chuỗi kể cả token
  còn `current_branch_id`; có header thì giới hạn đúng chi nhánh đó. WH/SP
  không có chi nhánh hiện hành/header vẫn nhận `403 BRANCH_REQUIRED` khi đọc
  dữ liệu theo chi nhánh. Chọn chi nhánh gửi target branch làm context để
  Catalog xác minh target đó đang hoạt động.
- Bằng chứng kiểm thử: `auth-service` `sbt test` — 69 JUnit 5 tests found,
  69 successful. Kiểm thử riêng `testOnly clients.HttpBranchLookupClientTest`
  không phát hiện test do bộ test JUnit 5 được chạy qua `JupiterTestsTest`;
  vì vậy kết quả suite là bằng chứng dùng ở trên.
- Bổ sung kiểm thử HTTP thật với local HTTP server, không dùng
  `FakeBranchLookupClient`: kiểm tra Bearer JWT, branch header, request ID,
  parsing danh sách, HTTP 503 và dữ liệu sai định dạng. Sau thay đổi Auth có
  80 JUnit 5 tests pass.
- Giới hạn cần giữ rõ: Auth chọn `FakeBranchLookupClient` ở Dev/Test và chỉ
  dùng HTTP/Consul ở Production. Vì vậy kiểm thử này xác nhận hợp đồng client
  qua HTTP thật nhưng chưa phải bằng chứng runtime giữa hai process đang chạy.
  Runtime cổng Giai đoạn 2 vẫn cần được chạy và ghi nhận riêng.

Giai đoạn 1 đã được người dùng duyệt. Giai đoạn 2 đang triển khai; chưa bắt đầu
Giai đoạn 3.

## Giai đoạn 2 — Bước 2: thống nhất JWT và cấu hình môi trường

- Auth tiếp tục là nơi duy nhất phát JWT. Access token mới có `sub` và
  `userId` cùng giá trị, `role` chỉ nhận `AD`/`WH`/`SP`, `branch_ids`,
  `current_branch_id` khi đã chọn, `iat`, `exp`, `jti`, `iss` và `aud`.
- Auth và Gateway xác minh cùng `JWT_SECRET`, `JWT_ISSUER` và
  `JWT_AUDIENCE`; Gateway từ chối token thiếu/không khớp issuer/audience hoặc
  identity claims không hợp lệ. Năm service có cùng cấu hình JWT sẵn cho bước
  middleware tiếp theo.
- Bỏ secret JWT, Play application secret, SQL Server URL/user/password và mật
  khẩu tài khoản seeder mặc định khỏi cấu hình local. `scripts/run-local.ps1`
  kiểm tra các biến môi trường bắt buộc và độ dài secret; `.env.example` chỉ
  chứa placeholder. DB config production cũng dùng chung tên biến
  `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`.
- Token đã phát hành trước thay đổi này thiếu `iss`, `aud` và `userId`; sau
  khi Auth/Gateway được nâng cấp đồng bộ, người dùng cần đăng nhập lại để lấy
  token mới.
- Kiểm tra: `auth-service` `sbt test` — 69 JUnit 5 tests found, 69
  successful. Gateway `sbt test` và `sbt "testOnly suites.JupiterTestsTest"`
  thành công; PowerShell parser xác nhận `run-local.ps1` và
  `test-phase1-gateway.ps1` hợp lệ. Chưa chạy runtime vì bước này đang thiết
  lập hợp đồng/configuration; xác minh runtime thuộc cổng cuối Giai đoạn 2.

## Giai đoạn 2 — Bước 3: xác thực JWT tại service

- Thêm `JwtAuthenticationFilter` và `JwtIdentity` vào mã nguồn chia sẻ; bật
  filter ở Catalog, Purchase, Inventory và Sales. Mọi route ngoài `/health`,
  `/swagger` và `OPTIONS` đòi Bearer JWT hợp lệ theo cùng secret, issuer,
  audience và clock-skew config. Token được kiểm tra cả identity claims và
  `branch_ids`; identity cùng request ID được đưa vào request attributes/
  response header để middleware các bước sau sử dụng.
- Auth không dùng filter chia sẻ này: Auth giữ `JwtTokenService` làm nơi phát
  token và tiếp tục xác thực token tại các endpoint Auth hiện có. Gateway
  tiếp tục xác minh JWT ở biên. Kiểm tra role theo từng endpoint và branch
  scoping chưa thuộc bước này.
- Điều chỉnh Play CSRF protected-header patterns ở Auth, Gateway và các
  business service: Cookie và Basic Authorization vẫn cần CSRF, Bearer
  Authorization không bị nhầm là browser credential tự động gửi. Điều này
  cho phép client API dùng JWT thực hiện request ghi dữ liệu mà không cần
  cookie CSRF; JWT filter vẫn bắt buộc token trên route bảo vệ.
- Bằng chứng kiểm thử: Catalog `sbt test`; Auth `sbt test` — 69/69; Purchase,
  Inventory và Sales `sbt "testOnly controllers.HomeControllerTest"` — mỗi
  service kiểm tra request có JWT hợp lệ được phép và request thiếu token bị
  từ chối; Gateway `sbt test` — 3/3. Đây là test, chưa phải bằng chứng runtime
  trực tiếp.
- Runtime Giai đoạn 2, role matrix, branch scoping, chuyển tiếp token/header
  và audit log vẫn chưa hoàn thành; chưa bắt đầu Giai đoạn 3.

## Giai đoạn 2 — Bước 4a: Catalog branch scope

- Added shared `BranchContext` resolution to the business-service JWT filter.
  At each service, `X-Branch-Id` now takes precedence over
  `current_branch_id`; malformed IDs return 400, and IDs outside the signed
  `branch_ids` return 403 before controller execution.
- Catalog branch list and ID reads now respect the selected branch. AD can
  list all active branches without a selection; WH/SP are restricted to their
  selected branch. Branch metadata writes are AD-only and honor the selected
  branch when one is present.
- Added `GET /api/v1/catalog/branches/transfer-targets` for WH/AD. It exposes
  only `id`, `name`, and `status` for other active branches, excluding the
  selected source branch. Inventory validates target existence, active status,
  and source/target inequality before creating a transfer.
- Catalog verification: `sbt -batch test` — 21 passed, 0 failed.
- Known integration limitation: Auth's production `HttpBranchLookupClient`
  did not forward a Bearer token at this checkpoint. The later Auth-Catalog
  integration change now forwards the caller JWT; see
  `docs/INTEGRATION_REPORT.md` under "Giai đoạn 2 — Bước 1". That fix has an
  HTTP-client unit test using a local HTTP server, not a two-process runtime
  verification.

## Giai đoạn 2 — Bước 4b: Purchase branch scope

- Purchase list and ID endpoints for purchase orders, receipts, supplier
  returns, payments, and supplier debt now apply the selected branch scope.
  Detail reads first verify that the parent record belongs to the selected
  branch before returning child rows.
- Purchase-order, receipt, supplier-return, and supplier-payment writes require
  a branch from the authenticated request context. A supplied body `branchId`
  must match that context; updates do not change an existing record's branch.
- Actor IDs for order/receipt/return creation, receipt approval, supplier
  return confirmation, and payments now come from the authenticated JWT
  identity. A mismatching body actor ID is rejected.
- Supplier debt and payment reads scoped to one branch exclude payments with
  `BranchId IS NULL`; AD requests without a selected branch retain chain-wide
  reads.
- Verification: `purchase-service` `sbt -batch test` — 10 passed, 0 failed.
  Direct runtime checks with branch-specific tokens and the configured SQL
  Server have not yet been run.

## Giai đoạn 2 — Bước 4c: Inventory branch scope

- Inventory stock-lot, stocktake, stock-adjustment, low-stock, stock-ledger,
  stock-transfer, transfer-receive, and sales-stock endpoints now require
  their permitted WH/AD or SP/AD roles and apply the authenticated branch
  scope to list and ID lookups. AD can make chain-wide reads when no branch is
  selected; writes require a selected branch.
- Write requests use the branch and actor from the verified JWT context.
  Supplied `branchId`/`sourceBranchId` and actor IDs are rejected when they
  conflict with the selected branch or authenticated user. Transfer creation
  resolves Catalog through Consul, forwards the original Authorization,
  `X-Branch-Id`, and `X-Request-Id`, and rejects inactive or same-branch
  targets.
- Inventory's SQL-backed lot lookup now filters by `BranchId` and preserves
  `DECIMAL(18,2)` quantities/minimum-stock values instead of truncating
  fractional values during conversion.
- Verification: `inventory-service` `sbt -batch test` — 72 passed, 0 failed.
  Runtime checks against SQL Server/Consul, including branch-specific JWTs and
  transfer receive behavior, are still outstanding.

## Giai đoạn 2 — Bước 4d: Sales branch scope

- Sales invoice, invoice-detail, sales-return, shift, and revenue endpoints now
  enforce the approved AD/SP role matrix. WH is denied Sales operations.
- List and ID reads, updates, and deletes constrain rows to the branch resolved
  from the verified JWT and `X-Branch-Id`. Invoice details and returns inherit
  scope through their parent invoice. AD requests without a selected branch
  retain chain-wide reads; writes require a selected branch.
- Creation/update requests cannot override the authenticated branch or actor
  through `branchId`, `createdBy`, or `userId`. Sales-to-Inventory forwards the
  original Authorization token, the authenticated branch, and `X-Request-Id`.
- Tests cover branch-bound invoice ID lookup, chain-wide AD lookup, body branch
  override rejection, role/branch context, and forwarded HTTP headers.
- Verification: `sales-service` `sbt -batch test` — 34 passed, 0 failed;
  embedded JUnit 5 suite reports 7 found, 7 successful. SQL Server query
  execution and branch-specific runtime requests remain unverified because
  local runtime credentials are not configured in this environment.

## Giai đoạn 2 — Bước 5a: Internal audit write endpoint

- Auth already had an `AuditService` and an AD-only search API, but no
  service-to-service write endpoint. Added `POST /internal/audit`, intentionally
  outside the Gateway route table. It requires both the original user JWT and
  `X-Audit-Service-Token`; service-token comparison uses
  `MessageDigest.isEqual`.
- Actor ID comes only from the verified JWT. Branch comes from the JWT's
  `current_branch_id` or an assigned `X-Branch-Id`; the endpoint rejects
  `userId`/`branchId` in the request body. Responses use the standard
  `{ success, code, message, requestId }` error envelope.
- `AUDIT_SERVICE_TOKEN` is optional at service startup so the endpoint remains
  disabled when unset; it must be configured with a distinct value of at least
  32 bytes to enable internal writes. The example file contains only a
  placeholder, not a usable credential.
- Verification: `auth-service` `sbt -batch test` — 76 JUnit 5 tests found,
  76 successful after adding the shared-client transport tests. Unit coverage
  includes successful writes, missing/wrong service credentials, missing JWT,
  body override rejection, and unauthorized branches. Runtime calls with real
  local JWT/configuration remain outstanding.

## Giai đoạn 2 — Bước 5b: Catalog price audit

- Catalog drug-unit writes now require the AD role at the service boundary.
  Changes to sale prices in `PUT /api/v1/catalog/drugs/:id/units` are sent to
  Auth through the shared `AuditLogClient`, which resolves healthy
  `auth-service` instances from Consul and forwards the user JWT, branch, and
  request ID with the separate service credential.
- The audit event is emitted only after the conversion transaction succeeds
  and only when a unit's sale price actually changes. An unavailable or
  rejecting Auth endpoint is logged by the client and does not undo the
  Catalog write.
- Verification: `catalog-service` `sbt -batch test` — 22 passed, 0 failed.

## Giai đoạn 2 — Bước 5c: Inventory stock-adjustment audit

- Inventory records `STOCK_ADJUSTMENT_CREATED`,
  `STOCK_ADJUSTMENT_APPROVED`, and `STOCK_ADJUSTMENT_CANCELLED` only after the
  corresponding state change succeeds. Events use the authenticated request
  passed to the shared Consul-resolved `AuditLogClient`; the client failure path
  logs and does not change the Inventory response.
- Verification: `inventory-service` `sbt -batch test` — 73 passed, 0 failed;
  the controller test verifies that successful approval emits the audit event.

## Giai đoạn 2 — Bước 5d: Sales invoice-cancellation audit

- Sales records `INVOICE_CANCELLED` through the shared Consul-resolved audit
  client only after Inventory restoration and the invoice state transition both
  succeed. A failed/rejected audit write is logged without changing the Sales
  response.
- Verification: `sales-service` `sbt -batch test` — 34 passed, 0 failed;
  embedded JUnit 5 suite reports 8 found, 8 successful, including the
  successful-cancellation audit assertion.

## Giai đoạn 2 — Bước 6: Purchase service role boundary

- The shared `JwtAuthenticationFilter` now supports optional
  `security.jwt.allowed-roles`; services without that setting preserve the
  existing AD/WH/SP behavior. Purchase sets the allowlist to AD and WH, so an
  authenticated SP is rejected with HTTP 403 before reaching a business route.
- Changed files: `shared/src/main/java/security/JwtAuthenticationFilter.java`
  adds the optional role allowlist; `purchase-service/conf/application.conf`
  configures Purchase for AD/WH; `purchase-service/test/controllers/HomeControllerTest.java`
  verifies that SP is rejected. This closes the gap where Purchase inherited
  the shared filter's default SP permission.
- Verification: `purchase-service` `sbt -batch test` — 11 passed, 0 failed.
  The Phase 2 direct-service runtime probe also returned 403 for SP and 200 for
  the authorized WH request.

## Cổng runtime Giai đoạn 2 — 2026-11-30

- `scripts/run-local.ps1 -Environment dev` started Consul, Gateway, and all
  five services; `/health` returned HTTP 200 on ports 9000–9005. The seeder was
  disabled to preserve branch assignments. The stack was stopped and services
  deregistered after the check.
- `scripts/test-phase2-gateway.ps1` completed with `PASS=62 FAIL=6 SKIP=4`.
  Gateway login/refresh/logout passed for AD/WH/SP; direct missing-token,
  wrong-role, and correct-role probes passed for all five services; expired,
  wrong-issuer, and wrong-audience tokens returned 401. Audit valid/missing/
  invalid secret and Gateway 404 probes passed. WH branch-B denial and body
  branch/actor mismatch rejection passed. Lot 3 quantity remained `800.00`.
- Catalog-dependent checks failed because the current database schema is
  incompatible with Catalog queries: `BranchRepository.findAll` references
  missing `LicenseNumber`, and `DrugRepository.findOne` references missing
  `Concentration`. Auth's real Consul-resolved branch lookup received the
  Catalog HTTP 500. A prior read-only schema check also found missing
  `catalog.DrugUnitConversions.SalePrice`; AD chain-wide/explicit branch and
  sale-price state therefore remain unverified.
- Exact runtime failures:
  1. `Catalog branch fixture list` — HTTP 500; Catalog branch query references
     missing `catalog.Branches.LicenseNumber`.
  2. Initial `Read sale price state` — HTTP 500; Catalog drug query references
     missing `catalog.Drugs.Concentration`.
  3. `Select branch for AD context test` — HTTP 500; Auth's Catalog lookup
     receives the branch-query failure caused by missing `LicenseNumber`.
  4. `AD no X-Branch-Id sees chain; explicit header scopes` — HTTP 500; the
     Catalog branch query fails on missing `LicenseNumber`.
  5. Final `Read sale price state` — HTTP 500; the Catalog drug query fails on
     missing `Concentration`.
  6. `Sale price unchanged/restored` — HTTP 0; dependent verification could
     not read the initial/final price after the preceding Catalog read failed.
  All six are rooted in Catalog schema/query incompatibility; item 6 is a
  downstream assertion failure, not a separate SQL error or HTTP response.
- Added `docs/database/06_compare_schema_readonly.sql` to compare all 40
  repository tables and 299 columns from the base schema and Catalog
  extensions. It reports missing/extra tables or columns and type,
  nullability, or identity differences without modifying the database;
  defaults, keys, constraints, indexes, views, and row data are outside its
  comparison scope.
- Price/adjustment mutations were disabled; no invoice was cancelled. The
  valid audit probe wrote one `PHASE2_RUNTIME_PROBE` row. No price or stock
  quantity was changed. Prescription cross-branch probe was skipped because
  no fixture exists; the known SP cross-branch read gap remains open.
- An initial script attempt received HTTP 200 from login but stopped before
  refresh/logout because the script expected `userInfo` while Auth returns
  `user`. The parser now accepts either property; the final run completed
  login/refresh/logout for all three roles. The initial attempt may leave
  refresh tokens valid until their normal expiry.
- At the time of this initial runtime run, no schema/database repair had been
  applied. Giai đoạn 3 had not started.

## Recheck chọn lọc sau khi schema Catalog khớp — 2026-11-30

- The user-provided output from `docs/database/06_compare_schema_readonly.sql`
  showed only the SQL Server helper table `dbo.sysdiagrams`; no missing or
  divergent repository tables/columns were reported.
- Added `-SchemaRecheckOnly` to `scripts/test-phase2-gateway.ps1` so the rerun
  covers the prior Catalog/schema failures and fixture-backed branch checks
  without repeating the unrelated direct-service/JWT/audit matrix. The final
  run completed with `PASS=35 FAIL=0 SKIP=3`; all six services were stopped and
  deregistered afterward.
- Auth branch selection returned HTTP 200 through the real Catalog lookup.
  AD chain-wide/explicit scope passed; WH and SP were denied branch-B list and
  ID reads with HTTP 403; SP transfer-target access returned HTTP 403.
- Drug 1/unit 2 exists with nullable `SalePrice = NULL`. The probe changed the
  value, verified a `DRUG_SALE_PRICE_UPDATED` audit row, restored it to NULL,
  and confirmed the final value matched. SQL lot 3 remained at `800.00`.
- The first adjustment probe using SQL branch 2/drug 2/lot 3 returned HTTP 400
  before creating an adjustment. Inventory binds
  `StockAdjustmentRepository` to `InMemoryStockAdjustmentRepository`, whose
  seeded lot is branch 2/drug 101/lot 203; the supplied SQL lot is not present
  in that repository. The final targeted run therefore reported adjustment
  audit as `SKIP`; no stock mutation occurred. A DB-backed adjustment
  repository/persistence gap remains.
- Prescription cross-branch and invoice-cancellation probes remain `SKIP`
  because fixtures are unavailable. The Phase 2 runtime gate remains
  incomplete, and Giai đoạn 3 has not started.

