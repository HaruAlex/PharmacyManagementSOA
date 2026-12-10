# Hợp đồng API mục tiêu v1.1 — Đề xuất, chưa chốt

**Ngày tổng hợp:** 2026-12-10
**Mục đích:** Ghi lại các route mục tiêu và quy ước API đã thống nhất trong quá trình rà soát. Đây chưa phải OpenAPI, chưa chứng minh endpoint đã được triển khai hoặc kiểm thử runtime.

> Danh mục route hiện trạng vẫn nằm riêng tại [API-Documentation.md](./API-Documentation.md) và không bị thay thế bởi tài liệu này. Các route, alias hoặc chính sách còn phụ thuộc PO/BA, rà soát code hay kiểm thử được đánh dấu ở mục 7.

## 1. Ranh giới API

| Loại | Đường vào | Xác thực và trách nhiệm |
|---|---|---|
| Public | Client qua Gateway, `/api/v1/...` | Gateway allowlist và policy theo từng method + path template; service vẫn xác thực caller và kiểm tra quyền nghiệp vụ/chi nhánh. |
| Internal | Service gọi service qua Consul, `/internal/v1/...` | Không đi qua Gateway; xác thực service token hoặc mTLS; OpenAPI nội bộ ghi rõ consumer được phép. |
| Legacy trực tiếp | Route service hiện hữu không có mapping Gateway | Chỉ truy cập mạng nội bộ; service bắt buộc xác thực và ghi log caller. Chuyển caller sang API internal rồi gỡ route sau khi log không còn lượt gọi. |

Gateway là edge cho client, không phải ESB. Service-to-service gọi trực tiếp qua Consul. Gateway dùng allowlist sinh từ OpenAPI public; mặc định từ chối route không khai báo. `/internal/**` và các route Inventory legacy nhạy cảm bị chặn tường minh trước proxy. Policy được gắn theo endpoint, thiếu policy thì từ chối.

Alias chỉ tồn tại trong giai đoạn chuyển đổi: alias trong `x-legacy-aliases`, alias không có canonical operation trong `gateway-compat.yaml`. Alias rewrite về canonical path trước khi áp policy canonical; có `Deprecation`, `Sunset` và metric riêng. Quy tắc alias phải ghi rõ method/path cũ, path mới, ánh xạ path/query, xử lý query xung đột; không proxy alias `/api/auth/validate`.

## 2. Quy ước chung

- Public path theo `/api/v1/{domain}/{resource}`, trùng path trong service; Gateway không rewrite canonical route.
- Dùng danh từ số nhiều; action chỉ dùng cho chuyển trạng thái nghiệp vụ. Lọc qua query trên endpoint list.
- Phân trang: `page` bắt đầu từ 0, `size` mặc định 20, tối đa 100. Response list gồm `items`, `page`, `size`, `totalItems`, `totalPages`.
- Sắp xếp: `sort=field,asc|desc`; chỉ chấp nhận field trong whitelist, ngoài whitelist trả 400.
- Path parameter được kiểm tra format/pattern/enum; method phải khớp. Route tĩnh ưu tiên trước route có tham số. `HEAD` chỉ khi đã khai báo `GET`; `OPTIONS` do Gateway xử lý CORS.
- Branch scope lấy từ kết quả xác thực Auth: mọi `branchId` trên path/query phải thuộc phạm vi của caller. List mặc định chỉ trả dữ liệu được phép; tài nguyên ngoài phạm vi trả 404.
- Lỗi dùng `application/problem+json` theo RFC 9457, thêm `code` ổn định. Các mã HTTP thường dùng gồm 200, 201 (kèm `Location`), 204, 400, 401, 403, 404, 405, 409, 410, 413, 415, 422, 428, 429, 503 và 5xx khác khi phù hợp.
- Timestamp ISO 8601 có offset; ngày nghiệp vụ `YYYY-MM-DD`, múi giờ `Asia/Ho_Chi_Minh`. Tiền VND là số nguyên; số lượng tồn dùng đơn vị cơ sở.
- `DELETE` chỉ xóa thật theo quy ước mục tiêu; các route giữ hành vi xóa hiện tại trong v1 là ngoại lệ tương thích, phải được xác minh từ code và ghi rõ.
- Endpoint có side effect về tồn, tiền, điểm hoặc chuyển trạng thái cần idempotency theo hợp đồng endpoint. Thiếu `Idempotency-Key` ở endpoint bắt buộc trả 428.

## 3. API public mục tiêu

Vai trò: `AD` quản trị, `WH` kho, `SP` bán hàng. Đây là ma trận định hướng; policy cuối cùng phải được chốt theo endpoint và branch scope, không kế thừa mù quáng từ prefix.

### 3.1 Auth

| Method | Path | Quyền / ghi chú |
|---|---|---|
| POST | `/api/v1/auth/login` | Public đăng nhập |
| POST | `/api/v1/auth/refresh` | Public làm mới token |
| POST | `/api/v1/auth/logout` | AD/WH/SP; chỉ thu hồi phiên của caller |
| POST | `/api/v1/auth/logout-all` | AD/WH/SP; chỉ thu hồi phiên của caller; xác minh live |
| GET | `/api/v1/auth/me` | AD/WH/SP; thông tin danh tính và hồ sơ |
| PATCH | `/api/v1/auth/me` | AD/WH/SP; cập nhật hồ sơ |
| PUT | `/api/v1/auth/me/current-branch` | AD/WH/SP; chỉ chọn chi nhánh được gán |
| PUT | `/api/v1/auth/me/password` | AD/WH/SP |
| GET | `/api/v1/users` | AD |
| POST | `/api/v1/users` | AD; xác minh live |
| GET, PUT | `/api/v1/users/{id}` | AD; cập nhật/xem tài khoản, xác minh live khi thay đổi |
| PUT | `/api/v1/users/{id}/role-branches` | AD; xác minh live |
| POST | `/api/v1/users/{id}/lock` | AD; xác minh live |
| POST | `/api/v1/users/{id}/unlock` | AD; xác minh live |
| POST | `/api/v1/users/{id}/activate` | AD |
| POST | `/api/v1/users/{id}/deactivate` | AD; thay thế DELETE theo đề xuất |
| POST | `/api/v1/users/{id}/reset-password` | AD; xác minh live |
| GET, POST | `/api/v1/roles` | AD |
| GET, PUT, DELETE | `/api/v1/roles/{id}` | AD; DELETE v1 là ngoại lệ tương thích, chờ xác minh ngữ nghĩa |
| GET, PUT | `/api/v1/roles/{id}/permissions` | AD; thay đổi quyền xác minh live |
| GET, POST | `/api/v1/permissions` | AD; thay đổi danh mục xác minh live |
| GET, PUT, DELETE | `/api/v1/permissions/{id}` | AD; DELETE chỉ khi chưa được gán, nếu không trả 409; xác minh live |
| GET | `/api/v1/audit-logs` | AD; lọc/phân trang |

`/api/v1/auth/validate` không phải public API. Client cần danh tính dùng `/me`; Gateway/service xác minh token dùng API internal. Alias cũ `/api/auth/validate` chỉ bị chặn sau khi hoàn tất rà caller và chuyển đổi.

### 3.2 Catalog

Quyền định hướng: đọc AD/WH/SP; ghi AD, ngoại trừ khách hàng AD/SP. Ownership `min-stock` thuộc Catalog nhưng quyền ghi của WH cần PO xác nhận.

| Method | Path | Query / ghi chú |
|---|---|---|
| GET, POST | `/api/v1/catalog/branches` | Danh sách / tạo |
| GET | `/api/v1/catalog/branches/transfer-targets` | Phải khai báo trước route `{id}` |
| GET, PUT | `/api/v1/catalog/branches/{id}` | Xem / cập nhật |
| PATCH | `/api/v1/catalog/branches/{id}/status` | Trạng thái thuộc tính |
| GET, PUT | `/api/v1/catalog/prices` | Query `branchId`, `drugId`; branch scope |
| GET, PUT | `/api/v1/catalog/min-stock` | Query theo thuốc × chi nhánh; Catalog là nguồn ghi duy nhất sau cutover |
| GET, PUT | `/api/v1/catalog/config` | Cấu hình Catalog; không bao gồm cửa sổ expiry của Inventory |
| GET | `/api/v1/catalog/drugs` | Query `keyword`, `barcode`, `groupId`, `manufacturerId`, `status`; barcode trả list |
| GET | `/api/v1/catalog/drugs/export` | Khai báo trước `/{id}` |
| POST | `/api/v1/catalog/drugs/import` | Nhập theo batch |
| POST | `/api/v1/catalog/drugs` | Tạo thuốc |
| GET, PUT, DELETE | `/api/v1/catalog/drugs/{id}` | DELETE giữ hành vi hiện tại trong v1; ghi nhận là ngoại lệ |
| PUT | `/api/v1/catalog/drugs/{id}/units` | Đơn vị/quy đổi |
| GET, POST | `/api/v1/catalog/drug-groups` | List lọc `parentId` (gốc/nhóm con) / tạo |
| GET, PUT, DELETE | `/api/v1/catalog/drug-groups/{id}` | DELETE thật khi không còn thuốc/nhóm con; nếu đang tham chiếu trả 409 |
| GET, POST | `/api/v1/catalog/manufacturers` | List / tạo |
| GET, PUT, DELETE | `/api/v1/catalog/manufacturers/{id}` | DELETE hiện trạng v1, ngữ nghĩa cần xác minh |
| GET, POST | `/api/v1/catalog/units` | List / tạo |
| GET, PUT, DELETE | `/api/v1/catalog/units/{id}` | DELETE hiện trạng v1, ngữ nghĩa cần xác minh |
| GET, POST | `/api/v1/catalog/suppliers` | List / tạo |
| GET, PUT, DELETE | `/api/v1/catalog/suppliers/{id}` | DELETE hiện trạng v1, ngữ nghĩa cần xác minh |
| GET, POST | `/api/v1/catalog/customers` | List / tạo; tạo cho AD/SP |
| GET, PUT, DELETE | `/api/v1/catalog/customers/{id}` | DELETE hiện trạng v1, ngữ nghĩa cần xác minh |

`GET /api/v1/catalog/drugs/by-barcode/{code}` chỉ là alias có thời hạn cho query `barcode`, không phải canonical route.

### 3.3 Purchase

Quyền định hướng AD/WH; mọi endpoint nghiệp vụ kiểm tra branch scope.

| Method | Path | Ghi chú |
|---|---|---|
| POST, GET | `/api/v1/purchase/orders` | Tạo/list; query `supplierId`, `branchId`, `status`, `from`, `to` |
| GET, PUT | `/api/v1/purchase/orders/{id}` | Xem/cập nhật theo trạng thái cho phép |
| POST | `/api/v1/purchase/orders/{id}/cancel` | Hủy theo trạng thái; ánh xạ tương thích cần ghi rõ |
| GET, POST | `/api/v1/purchase/orders/{id}/items` | Chi tiết đơn |
| PUT, DELETE | `/api/v1/purchase/orders/{id}/items/{itemId}` | Cập nhật/xóa dòng |
| GET | `/api/v1/purchase/reorder-suggestions` | Query `branchId` |
| POST, GET | `/api/v1/purchase/receipts` | Tạo/list; query `supplierId`, `branchId`, `status`, `from`, `to` |
| GET, PUT | `/api/v1/purchase/receipts/{id}` | Chỉnh sửa theo trạng thái cho phép |
| PATCH | `/api/v1/purchase/receipts/{id}/status` | Giữ dạng v1; chuyển trạng thái hợp lệ phải xác minh từ code. Side effect bắt buộc idempotency |
| GET, POST | `/api/v1/purchase/receipts/{id}/items` | Chi tiết phiếu nhập |
| PUT, DELETE | `/api/v1/purchase/receipts/{id}/items/{itemId}` | Cập nhật/xóa dòng |
| POST, GET | `/api/v1/purchase/returns` | Tạo/list trả nhà cung cấp |
| GET | `/api/v1/purchase/returns/{id}` | Chi tiết phiếu |
| GET | `/api/v1/purchase/returns/{id}/items` | Dòng trả |
| POST | `/api/v1/purchase/returns/{id}/confirm` | Idempotent; có thể trừ tồn |
| POST | `/api/v1/purchase/returns/{id}/cancel` | Hủy theo state machine |
| POST, GET | `/api/v1/purchase/payments` | Tạo/list thanh toán; POST idempotent, xác minh live |
| GET | `/api/v1/purchase/payments/{id}` | Chi tiết |
| GET | `/api/v1/purchase/suppliers/{supplierId}/debt` | Công nợ |

Đảo thanh toán (`/payments/{id}/reverse`) không thuộc v1. Chưa chốt quy tắc kế toán và quyền.

### 3.4 Inventory

Prefix public `/api/v1/inventory`; mọi route kiểm tra branch scope. Vai trò định hướng: AD/WH cho thao tác kho; một số truy vấn tồn có thể AD/WH/SP. Route mới mở qua Gateway chỉ sau khi có allowlist và policy riêng.

| Method | Path | Ghi chú |
|---|---|---|
| GET | `/api/v1/inventory/lots` | Query `branchId`, `drugId`, `keyword`, `status`, `expiringBefore`, phân trang |
| GET | `/api/v1/inventory/lots/{lotId}` | Chi tiết lô |
| PATCH | `/api/v1/inventory/lots/{lotId}/status` | Khóa/mở khóa lô |
| GET | `/api/v1/inventory/stock` | Query `branchId`, `drugId` (ít nhất một), phân trang; tồn tổng hợp |
| GET | `/api/v1/inventory/ledger` | Query `drugId`, `lotId`, `branchId`, `type`, `referenceId`, `from`, `to`, phân trang |
| POST, GET | `/api/v1/inventory/transfers` | Tạo/list; POST idempotent nếu giữ/trừ tồn |
| GET | `/api/v1/inventory/transfers/{id}` | Chi tiết |
| POST | `/api/v1/inventory/transfers/{id}/receive` | Idempotent; quyền theo chi nhánh nhận |
| POST, GET | `/api/v1/inventory/transfer-requests` | Tạo/list yêu cầu |
| GET | `/api/v1/inventory/transfer-requests/{id}` | Chi tiết |
| POST | `/api/v1/inventory/transfer-requests/{id}/approve` | Idempotent nếu tạo phiếu chuyển |
| POST | `/api/v1/inventory/transfer-requests/{id}/reject` | Từ chối |
| POST, GET | `/api/v1/inventory/stocktakes` | Tạo/list |
| GET | `/api/v1/inventory/stocktakes/{id}` | Chi tiết |
| PUT | `/api/v1/inventory/stocktakes/{id}/items` | Chỉ khi chưa hoàn tất |
| POST | `/api/v1/inventory/stocktakes/{id}/complete` | Idempotent |
| POST, GET | `/api/v1/inventory/adjustments` | Tạo/list |
| GET | `/api/v1/inventory/adjustments/{id}` | Chi tiết |
| POST | `/api/v1/inventory/adjustments/{id}/approve` | Idempotent; AD, quyền WH chờ chốt |
| POST | `/api/v1/inventory/adjustments/{id}/cancel` | Hủy theo trạng thái |
| POST, GET | `/api/v1/inventory/disposals` | Tạo/list; POST idempotent nếu trừ tồn ngay |
| GET | `/api/v1/inventory/disposals/{id}` | Chi tiết |
| GET | `/api/v1/inventory/alerts/low-stock` | Query `branchId`, `status`, phân trang |
| GET | `/api/v1/inventory/alerts/low-stock/{id}` | Chi tiết cảnh báo |
| POST | `/api/v1/inventory/alerts/low-stock/scan` | Quét cảnh báo |
| POST | `/api/v1/inventory/alerts/low-stock/{id}/resolve` | Xử lý |
| POST | `/api/v1/inventory/alerts/low-stock/{id}/ignore` | Bỏ qua |
| GET | `/api/v1/inventory/alerts/expiry` | Query `branchId`, `status`, phân trang |
| GET | `/api/v1/inventory/alerts/expiry/{id}` | Chi tiết cảnh báo |
| POST | `/api/v1/inventory/alerts/expiry/scan` | Quét cảnh báo |
| POST | `/api/v1/inventory/alerts/expiry/{id}/resolve` | Xử lý |
| POST | `/api/v1/inventory/alerts/expiry/{id}/ignore` | Bỏ qua |
| GET, PUT | `/api/v1/inventory/alerts/expiry/window` | Inventory sở hữu cửa sổ cận date |

Không có API Inventory canonical cho `low-stock/thresholds`; Catalog sở hữu `min-stock`. `cancel` transfers/stocktakes và `approve`/`cancel` disposals không thuộc v1. Các route legacy trừ/hoàn tồn và trả hàng Sales không được public qua Gateway.

### 3.5 Sales

Quyền AD/SP; mọi endpoint kiểm tra branch scope. Route có `userId` còn xác minh caller là chính user đó hoặc có quyền quản lý tại chi nhánh liên quan.

| Method | Path | Ghi chú |
|---|---|---|
| POST | `/api/v1/sales/shifts` | Mở ca |
| POST | `/api/v1/sales/shifts/{shiftId}/close` | Đóng ca |
| GET | `/api/v1/sales/shifts/current` | Ca hiện hành; khai báo trước `/{shiftId}` |
| GET | `/api/v1/sales/shifts` | Query `userId`, `branchId`, `date`, `status`, phân trang |
| GET | `/api/v1/sales/shifts/{shiftId}` | Chi tiết |
| GET | `/api/v1/sales/shifts/{shiftId}/summary` | Doanh thu ca và chênh lệch tiền mặt |
| POST, GET | `/api/v1/sales/invoices` | Tạo/list; query `status`, `branchId`, `date`, `customerId`, `code`, phân trang/sort |
| GET | `/api/v1/sales/invoices/{invoiceId}` | Hóa đơn, tổng tiền, số dòng/trả và `allowedActions` |
| PUT, DELETE | `/api/v1/sales/invoices/{invoiceId}/promotion` | PUT áp dụng/thay mã; DELETE gỡ mã |
| POST | `/api/v1/sales/invoices/{invoiceId}/complete` | Idempotent; FEFO, trừ tồn và cộng điểm qua outbox |
| POST | `/api/v1/sales/invoices/{invoiceId}/payment` | Idempotent |
| POST | `/api/v1/sales/invoices/{invoiceId}/cancel` | Idempotent; hoàn tồn/đảo điểm theo trạng thái |
| GET | `/api/v1/sales/invoices/{invoiceId}/pdf` | PDF |
| GET, POST | `/api/v1/sales/invoices/{invoiceId}/items` | List/thêm dòng; chỉ sửa khi hóa đơn nháp |
| GET, PUT, DELETE | `/api/v1/sales/invoices/{invoiceId}/items/{itemId}` | Xem/cập nhật/xóa dòng; PUT/DELETE chỉ khi nháp |
| DELETE | `/api/v1/sales/invoices/{invoiceId}/items` | Xóa toàn bộ dòng; chỉ khi nháp |
| GET | `/api/v1/sales/invoices/{invoiceId}/items/{itemId}/lots` | Lô phân bổ |
| POST, GET | `/api/v1/sales/returns` | Tạo/list; lọc `code`, `invoiceId`, `userId`, `status` |
| GET | `/api/v1/sales/returns/{id}` | Chi tiết |
| POST | `/api/v1/sales/returns/{id}/approve` | Idempotent; hoàn tồn qua Inventory internal |
| POST | `/api/v1/sales/returns/{id}/cancel` | Hủy |
| DELETE | `/api/v1/sales/returns/{id}` | Chỉ bản nháp; nếu không hợp lệ trả 409 |
| POST, GET | `/api/v1/sales/prescriptions` | Tạo/list; query `code`, `customerId`, `date`, phân trang |
| GET | `/api/v1/sales/prescriptions/{id}` | Chi tiết |
| DELETE | `/api/v1/sales/prescriptions/{id}` | Giữ hành vi hiện tại v1, là ngoại lệ tương thích |

Không có `PUT` prescription trong v1. Các API đọc thuốc từ facade Sales được thay bằng gọi Catalog trực tiếp sau khi caller được chuyển và quyền SP được xác nhận. Báo cáo doanh thu/lợi nhuận không còn thuộc Sales API canonical.

### 3.6 Report

Report sở hữu read model, không sở hữu giao dịch nguồn. Các báo cáo theo kỳ yêu cầu `from`, `to`, tối đa 366 ngày; `limit` mặc định 10, tối đa 100. Branch scope bắt buộc với caller không phải AD.

| Method | Path | Quyền / query |
|---|---|---|
| GET | `/api/v1/reports/revenue` | AD/SP; `from`, `to`, `branchId`, `groupBy=day|week|month|branch|user|paymentMethod`, `paymentMethod`, `sort`, `limit` |
| GET | `/api/v1/reports/profit` | AD; `from`, `to`, `branchId`, `groupBy=drug|group` |
| GET | `/api/v1/reports/drug-sales` | Quyền còn chờ chốt; `from`, `to`, `branchId`, `sort`, `limit` |
| GET | `/api/v1/reports/prescription-journal` | Quyền còn chờ chốt; `from`, `to`, `branchId`, `limit` |
| GET | `/api/v1/reports/branch-comparison` | AD |
| GET | `/api/v1/reports/dashboard` | AD/WH/SP; `branchId`, `date`; SP không thấy lợi nhuận |
| GET | `/api/v1/reports/inventory` | Quyền còn chờ chốt; `branchId`, `drugId`, `keyword`, `date`, `groupByLot` |
| GET | `/api/v1/reports/expiry` | Quyền còn chờ chốt |
| GET | `/api/v1/reports/transfers` | Quyền còn chờ chốt |
| GET | `/api/v1/reports/export` | Áp quyền của loại báo cáo; `report`, `from`, `to`, `format`, `branchId`, `groupBy`, `paymentMethod` |

## 4. API internal

Các API này không được Gateway proxy. Mọi operation phải có OpenAPI nội bộ với `x-consumers`, `x-auth`, `x-idempotency-key` khi áp dụng.

| Service | Method + path | Consumer / mục đích |
|---|---|---|
| Auth | GET `/internal/v1/auth/validate` | Gateway và service cần xác minh; trả trạng thái hợp lệ, `userId`, session, quyền hiện tại, branch scope, `authzVersion`, `policyVersion`, hạn token và actor/scope nếu token exchange |
| Auth | POST `/internal/v1/auth/token-exchange` | Inventory đổi token người dùng cho Catalog; scope được giới hạn theo bảng ủy quyền |
| Auth | POST `/internal/v1/audit-events` | Các service gửi audit event; idempotency theo `eventId` |
| Catalog | POST `/internal/v1/catalog/loyalty/earn` | Sales; theo invoice và operation |
| Catalog | POST `/internal/v1/catalog/loyalty/reverse` | Sales; theo invoice/return và operation |
| Catalog | GET `/internal/v1/catalog/min-stock` | Inventory lấy các trang snapshot theo `snapshotId` và keyset cursor |
| Catalog | POST `/internal/v1/catalog/min-stock/snapshots` | Inventory tạo snapshot nhất quán; trả `snapshotId`, watermark, epoch |
| Catalog | GET `/internal/v1/catalog/min-stock/events` | Inventory pull feed theo `from` hoặc `after`, `limit`, `epoch` |
| Inventory | POST `/internal/v1/inventory/sales-deductions` | Sales trừ tồn; idempotency theo invoice + operation |
| Inventory | POST `/internal/v1/inventory/sales-deductions/{invoiceId}/restore` | Sales hoàn tồn; idempotency theo invoice + operation |
| Inventory | POST `/internal/v1/inventory/sales-returns` | Sales trả hàng; idempotency theo return |

Feed Catalog chỉ trả event đã commit theo `position`; lỗi `CURSOR_EXPIRED`/`EPOCH_CHANGED` trả `application/problem+json`, `currentEpoch` và `snapshotHref`. Nếu cursor bắt buộc dựng lại, Inventory nạp snapshot vào shadow projection rồi replay event từ watermark trước khi chuyển projection.

## 5. Idempotency, xác thực và Gateway

- Key được lưu theo `(scope, idemKey)`; request hash gồm method, route template, path parameter, query chuẩn hóa và body chuẩn hóa RFC 8785. Dùng lại key khác payload trả 422 `IDEMPOTENCY_KEY_REUSED`.
- Cache response của key client giữ 24 giờ; khóa nghiệp vụ/unique constraint tồn tại độc lập. Request đang xử lý trả 409 `IDEMPOTENCY_BUSY` kèm `Retry-After`; retry sau commit phát lại status/body/headers ban đầu.
- SQL Server: app lock theo hash scope+key tuần tự hóa claim, takeover, Tx2 và cleanup; kết quả nghiệp vụ và trạng thái `COMPLETED` ghi trong cùng Tx2. Side effect liên service dùng outbox/inbox và khóa nghiệp vụ.
- Auth validate đọc quyền hiện tại, không dùng claim role/branch trong JWT làm quyết định phân quyền. Auth unavailable trả 503 `AUTH_UNAVAILABLE`, không giả thành 401. Cache kết quả xác thực tối đa 60 giây; authorization được đánh giá lại mỗi request.
- `x-auth-freshness: live` cho thao tác quản trị user/role/permission, reset/lock/unlock/logout-all, các thao tác tài chính nhạy cảm và duyệt điều chỉnh/hủy theo danh sách đã chốt. Khi Auth không khả dụng, thao tác live trả 503.
- Consumer nhận `TokenRevoked`, `UserSessionsRevoked`, `UserLocked`, `UserAuthzChanged`, `PolicyChanged`; cache xác thực được xóa/kiểm soát bằng `sessionId`, `authzVersion`, `policyVersion`. Không cache quyết định authorization.
- Vận hành Gateway phải xác nhận `/internal/**` bị chặn trước proxy/catch-all; test 404 các route deny, test role × endpoint và test method/path template được sinh từ OpenAPI.

## 6. Alias và route legacy cần chuyển

Chưa liệt kê đầy đủ từng alias method + path trong tài liệu này; đây là một trong các điều kiện trước khi chốt v1. Các nhóm đã thống nhất hướng xử lý:

- Auth: route cũ sang `/api/v1/...`; `/api/auth/validate` giữ tạm chỉ cho caller đã rà, rồi chặn 404 sau khi caller máy-máy chuyển internal và client người dùng chuyển `/me`.
- Catalog: alias `/api/catalog/{path}` và `/catalog/{path}` chỉ khi suffix giữ nguyên; barcode cũ là alias sang query `barcode`.
- Purchase, Sales và các route Inventory có đổi tên/cấu trúc: cần bảng ánh xạ chính xác theo method + path, gồm tham số path → query và xử lý xung đột.
- Inventory legacy trực tiếp: `/api/v1/inventory/sales/deduct`, `/sales/restore/{invoiceId}`, `/returns/sales` chuyển caller Sales sang các API internal ở mục 4 rồi gỡ khi log bằng 0.
- Alias không có canonical operation (ví dụ route chuyển caller/chờ bỏ) khai báo trong `gateway-compat.yaml`; không đưa internal API vào allowlist public.
- Chỉ gỡ alias sau ít nhất hai chu kỳ release kể từ khi client chính chuyển xong và log không còn caller.

## 7. Điều kiện còn mở trước khi phát hành v1

1. Rà log hai tuần và lập bảng caller có loại caller cho `/auth/validate`; hoàn tất mapping client/Gateway/service.
2. Hoàn chỉnh alias method + path cho mọi service; quyết định alias low-stock threshold, mặc định 410 nếu không có token exchange sẵn sàng.
3. PO xác nhận Catalog sở hữu `min-stock`, quyền WH có được ghi hay không, và duyệt biên bản đối soát/migration trước cutover.
4. Chốt ma trận quyền báo cáo và quyền duyệt điều chỉnh; mọi endpoint mới mở qua Gateway phải có policy.
5. Xác minh từ code hiện tại ngữ nghĩa các DELETE v1 và toàn bộ chuyển trạng thái phiếu nhập; không suy ra từ tên route.
6. Hoàn tất OpenAPI public/internal, generator allowlist, `x-legacy-aliases`, `gateway-compat.yaml`, kiểm tra CI và contract tests.
7. Xác nhận token exchange sẵn sàng; nếu chưa, compatibility proxy Inventory → Catalog không bật, route cũ trả 410 theo kế hoạch caller.
8. Chạy test SQL Server RCSI bật/tắt cho idempotency, feed, snapshot, epoch và test Gateway role × endpoint.
9. Runbook restore Catalog cần fencing token chống tiến trình cũ sau khi Consul session lock hết hạn; đây là rủi ro vận hành chưa được xác nhận đã xử lý.

**Không khẳng định runtime:** nội dung này là tổng hợp quyết định thiết kế/đề xuất từ trao đổi, không phải bằng chứng tất cả route đã tồn tại, có đúng handler, hay đã qua E2E.
