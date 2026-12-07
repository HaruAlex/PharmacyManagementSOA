# Gateway routing contract

The public routes and authorization rules are configured in
[`api-gateway/conf/application.conf`](../api-gateway/conf/application.conf).
The Play routes only dispatch supported HTTP methods to the generic proxy;
service names and path rewrites are not selected in controller code.
The canonical public Catalog prefix is `/api/catalog`, as confirmed by the
user. `/catalog` is a deprecated compatibility alias and must remain configured
until the user confirms that no callers depend on it.

## Public route mapping

| Public prefix | Consul service | Upstream prefix | Notes |
|---|---|---|---|
| `/api/auth` | `auth-service` | unchanged suffix | Includes public login/refresh and protected Auth endpoints. |
| `/api/users`, `/api/roles`, `/api/permissions`, `/api/audit-logs` | `auth-service` | unchanged suffix | Existing Auth API paths. |
| `/api/catalog` | `catalog-service` | unchanged suffix | Canonical public prefix. For example, `/api/catalog/api/v1/catalog/drugs` forwards to `/api/v1/catalog/drugs`. |
| `/catalog` | `catalog-service` | unchanged suffix | Deprecated alias; retained until the user confirms no callers depend on it. |
| `/api/purchase` | `purchase-service` | unchanged suffix | For example, `/api/purchase/purchase-orders` forwards to `/purchase-orders`. |
| `/api/inventory` | `inventory-service` | `/api/inventory` | Covers the existing lots API. |
| `/api/inventory/ledger` | `inventory-service` | `/api/v1/inventory/ledger` | Specific route takes precedence over `/api/inventory`. |
| `/api/inventory/transfers` | `inventory-service` | `/api/v1/inventory/transfers` | Specific route takes precedence over `/api/inventory`. |
| `/api/inventory/drug-lots` | `inventory-service` | `/api/drug-lots` | Specific route takes precedence over `/api/inventory`. |
| `/api/inventory/alerts/expiry` | `inventory-service` | `/api/v1/inventory/alerts/expiry` | API BE-36; service further limits access to AD/WH and enforces branch scope. |
| `/api/inventory/disposals` | `inventory-service` | `/api/v1/inventory/disposals` | BE-74; service giới hạn AD/WH và áp dụng branch scope. |
| `/api/sales` | `sales-service` | unchanged suffix | For example, `/api/sales/invoices/create` forwards to `/invoices/create`. |
| `/api/reports` | `report-service` | `/api/v1/reports` | Các API doanh thu, lợi nhuận và xuất báo cáo được chuyển tới Report Service. |
| `/report` | `report-service` | unchanged suffix | Alias cũ được giữ tương thích; yêu cầu phải có token hợp lệ. |

Sales endpoints are available through the existing `/api/sales` mapping. BE-84
exposes `GET /api/sales/drugs` (search),
`GET /api/sales/drugs/by-barcode/{code}`, and `GET /api/sales/drugs/{id}` as a
Catalog-backed facade. Search filters and pagination are forwarded to Catalog;
Catalog errors, including barcode 404, are not converted into successful empty results.
Invoice workflow endpoints include `GET /api/sales/invoices/drafts`,
`POST /api/sales/invoices/{id}/promotion`,
`POST /api/sales/invoices/{id}/complete`, and `GET /api/sales/invoices/{id}/pdf`.

The resolver queries only passing Consul instances, caches results for the
configured short TTL, and selects instances round-robin. Network failures and
upstream 502/503/504 responses exclude that instance for the remainder of the
request's retries. If no eligible instance remains, the Gateway returns 503.

## Authentication and route roles

Only exact `POST /api/auth/login` and `POST /api/auth/refresh` paths are public.
Other configured routes require a valid HS256 Bearer token. Auth issues tokens
with `sub` and matching `userId`, `role`, `branch_ids`, `exp`, `iss`, and `aud`.
Gateway verifies the shared `JWT_SECRET`, `JWT_ISSUER`, and `JWT_AUDIENCE`;
these values must be supplied through the environment and have no source
fallback.

The configured policy uses Auth role codes:

| Path | Methods | Roles |
|---|---|---|
| `/api/auth` | GET, HEAD, POST, PUT, PATCH, DELETE | AD, WH, SP |
| `/api/users`, `/api/roles`, `/api/permissions` | GET, HEAD, POST, PUT, PATCH, DELETE | AD |
| `/api/audit-logs` | GET, HEAD, POST | AD |
| `/api/purchase` | GET, HEAD, POST, PUT, PATCH, DELETE | AD, WH |
| `/api/inventory` | GET, HEAD | AD, WH, SP |
| `/api/inventory` | POST, PUT, PATCH, DELETE | AD, WH |
| `/api/sales` | GET, HEAD, POST, PUT, PATCH, DELETE | AD, SP |
| `/api/reports` | GET, HEAD | AD, SP (Report Service giới hạn lợi nhuận cho AD) |
| `/api/catalog`, `/catalog` | GET, HEAD | AD, WH, SP |
| `/api/catalog`, `/catalog` | POST, PUT, PATCH, DELETE | AD |
| `/api/catalog/api/v1/catalog/customers`, `/catalog/api/v1/catalog/customers` | POST, PUT, DELETE | AD, SP |
| `/report` | GET, HEAD, POST, PUT, PATCH, DELETE | AD, WH, SP |

Most-specific path rules take precedence. A protected request with no matching
method policy is denied rather than implicitly allowed. `X-Branch-Id`, when
provided, must be a positive integer present in the token's `branch_ids`.
The Gateway forwards the original `Authorization` header and trusted
`X-User-Id`, `X-User-Role`, `X-Branch-Id`, and `X-Request-Id` values.

Catalog, Purchase, Inventory, and Sales also validate the shared JWT directly,
so calling a service without going through Gateway does not bypass token
validation. `/health`, `/swagger` and `OPTIONS` remain public. Auth keeps using
its own token validation and remains the only token issuer. Service-level
endpoint role checks and branch scoping are being implemented in Phase 2.

In the local configuration, the Gateway binds to all interfaces while backend
services bind to `127.0.0.1` by default. For multi-host deployments, configure
each backend's `SERVICE_BIND_ADDRESS` on a private interface and use network
firewall rules to permit only the Gateway and Consul health checks to reach
backend ports. This repository does not include firewall or deployment
manifests, so network isolation outside the local default must be enforced by
the deployment environment.

## Branch context

Business services derive the selected branch from `X-Branch-Id`, falling back
to the JWT `current_branch_id` when the header is absent. A supplied branch
must be in the JWT `branch_ids`; invalid IDs return 400 and unassigned IDs
return 403. WH/SP reads are scoped to the selected branch. AD reads are scoped
when a branch is selected and can span all branches when none is selected.
Writes that require a branch must use the authenticated context; a body
`branchId` cannot select or override it.

Catalog's internal route
`GET /api/v1/catalog/branches/transfer-targets` returns only `id`, `name`, and
`status` for active destination branches, excluding the selected source branch.
It is intended for WH/AD transfer selection; transfer creation must still
validate that the target exists, is active, and differs from the source.

## Response behavior

Successful upstream status/body/content type and end-to-end headers are
preserved; hop-by-hop headers are removed. Gateway-generated errors and
upstream 400/401/403/404 errors use:

```json
{
  "success": false,
  "code": "UNAUTHORIZED",
  "message": "A valid Bearer token is required",
  "requestId": "..."
}
```

The same request ID is logged, forwarded, returned in the JSON envelope, and
exposed as `X-Request-Id`. CORS is enabled for `/api` (including the legacy `/catalog` alias).

## API cảnh báo thuốc cận date (BE-36)

Inventory phục vụ các route nội bộ sau; Gateway công khai chúng dưới tiền tố
`/api/inventory/alerts/expiry` và chuyển tiếp tới
`/api/v1/inventory/alerts/expiry`:

| Method | Đường dẫn nội bộ | Ý nghĩa |
|---|---|---|
| GET | `/api/v1/inventory/alerts/expiry` | Tra cứu cảnh báo theo chi nhánh, trạng thái và mức độ |
| GET | `/api/v1/inventory/alerts/expiry/:id` | Xem cảnh báo trong phạm vi chi nhánh được cấp |
| POST | `/api/v1/inventory/alerts/expiry/scan` | Quét lô còn tồn để tạo/cập nhật cảnh báo |
| PUT | `/api/v1/inventory/alerts/expiry/window` | Cập nhật số ngày cảnh báo của một lô |
| POST | `/api/v1/inventory/alerts/expiry/:id/resolve` | Đánh dấu cảnh báo đã xử lý |
| POST | `/api/v1/inventory/alerts/expiry/:id/ignore` | Bỏ qua cảnh báo |

Các API này yêu cầu JWT hợp lệ, chỉ cho phép vai trò AD/WH, lấy người thao tác
và chi nhánh từ ngữ cảnh đã xác thực thay vì tin giá trị actor do client gửi.
Thông tin cảnh báo và ngưỡng theo lô được lưu trong SQL Server qua các bảng
`inventory.ExpiryAlerts` và `inventory.ExpiryAlertSettings`; cần chạy
[`00_import_schema.sql`](database/00_import_schema.sql) để tạo/cập nhật schema
trước khi chạy API.

## API phiếu hủy thuốc (BE-74)

Inventory phục vụ các route nội bộ sau; Gateway công khai chúng dưới tiền tố
`/api/inventory/disposals` và chuyển tiếp tới
`/api/v1/inventory/disposals`:

| Method | Đường dẫn nội bộ | Ý nghĩa |
|---|---|---|
| POST | `/api/v1/inventory/disposals` | Tạo phiếu hủy thuốc hết hạn/hư hỏng và trừ tồn |
| GET | `/api/v1/inventory/disposals` | Tra cứu danh sách phiếu theo phạm vi chi nhánh |
| GET | `/api/v1/inventory/disposals/:id` | Tra cứu phiếu và chi tiết trong phạm vi chi nhánh |

Tạo phiếu hoàn tất ngay ở trạng thái `APPROVED`: trong một transaction SQL,
Inventory khóa các lô theo thứ tự ID, kiểm tra tồn trước/sau, ghi `Disposals`,
`DisposalDetails` và `StockLedger`, rồi mới trừ `StockByLot`. Nếu một bước
không thành công, transaction rollback. Chỉ AD/WH được gọi; branch và actor
được lấy từ JWT/branch context, không tin các giá trị do body gửi. Thao tác
tạo phiếu được gửi tới Audit Service.

Trước khi chạy API trên database hiện hữu, cần chạy
[`00_import_schema.sql`](database/00_import_schema.sql). Số lượng hủy hiện nhận
đơn vị nguyên theo kiểu model hiện hành; dữ liệu tồn có phần lẻ không thể
được hủy bằng endpoint này. Chưa có kiểm chứng runtime với SQL Server thật.
