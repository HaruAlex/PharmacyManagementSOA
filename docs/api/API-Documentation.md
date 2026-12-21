# Danh mục API hiện có

**Ngày rà soát:** 2026-12-10
**Mục đích:** Liệt kê các route API khai báo trong từng service và cách Gateway ánh xạ chúng. Đây là danh mục route để thống nhất hợp đồng ở bước tiếp theo; **không phải xác nhận tất cả endpoint đã chạy hoặc đã được kiểm thử runtime**.

## Cách đọc danh mục

- `:id`, `:branchId`, `:invoiceId` là tham số đường dẫn theo cú pháp Play Framework.
- “Route service” là đường dẫn khai báo trong `conf/routes`.
- “Public qua Gateway” là đường dẫn hình thành theo cấu hình hiện tại; một route service không có mapping Gateway rõ ràng được đánh dấu để cần xác nhận, không mặc định là public.
- Các tham số query/body, response schema, mã lỗi chi tiết và tiêu chí phân quyền theo từng endpoint **chưa được chuẩn hóa đầy đủ trong tài liệu này**.
- Không liệt kê trang chủ `/`, tài nguyên tĩnh `/assets/*file` hoặc API quản trị của Consul vì không phải API nghiệp vụ của các service.

## Gateway và quy tắc truy cập

Gateway mặc định chạy tại `http://localhost:9000`. Các route tổng quát của Gateway nhận request rồi proxy theo prefix cấu hình trong [`api-gateway/conf/application.conf`](../../api-gateway/conf/application.conf); chúng không thay thế danh sách endpoint nghiệp vụ phía dưới.

| Prefix bên ngoài | Service đích | Đường dẫn upstream | Ghi chú |
|---|---|---|---|
| `/api/auth`, `/api/users`, `/api/roles`, `/api/permissions`, `/api/audit-logs` | Auth | Giữ nguyên | Chỉ `POST /api/auth/login` và `POST /api/auth/refresh` được khai báo public; các API khác cần token. |
| `/api/catalog` | Catalog | Bỏ prefix `/api/catalog`, giữ suffix | Ví dụ route service `/api/v1/catalog/drugs` được gọi qua `/api/catalog/api/v1/catalog/drugs`. |
| `/catalog` | Catalog | Bỏ prefix `/catalog`, giữ suffix | Alias tương thích cho Catalog. |
| `/api/purchase` | Purchase | Bỏ prefix `/api/purchase`, giữ suffix | Ví dụ `/api/purchase/purchase-orders`. |
| `/api/inventory/ledger` | Inventory | Ánh xạ sang `/api/v1/inventory/ledger` | Bao gồm route tra cứu ledger theo reference. |
| `/api/inventory/transfers` | Inventory | Ánh xạ sang `/api/v1/inventory/transfers` | Bao gồm chi tiết và nhận transfer. |
| `/api/inventory/drug-lots` | Inventory | Ánh xạ sang `/api/drug-lots` | API quản lý lô hiện có. |
| `/api/inventory/alerts/expiry` | Inventory | Ánh xạ sang `/api/v1/inventory/alerts/expiry` | API cảnh báo cận date. |
| `/api/inventory/disposals` | Inventory | Ánh xạ sang `/api/v1/inventory/disposals` | API phiếu hủy. |
| `/api/inventory/transfer-requests` | Inventory | Ánh xạ sang `/api/v1/inventory/transfer-requests` | Yêu cầu bổ sung và duyệt chuyển kho. |
| `/api/inventory/branches` | Inventory | Ánh xạ sang `/api/v1/inventory/branches` | Route tra cứu tồn theo chi nhánh. |
| `/api/inventory` | Inventory | Ánh xạ sang `/api/inventory` | Dùng cho các route truy vấn tồn khai báo cùng prefix này. Các route `/api/v1/inventory/...` khác cần mapping cụ thể để chắc chắn đi qua Gateway đúng path. |
| `/api/sales` | Sales | Bỏ prefix `/api/sales`, giữ suffix | Ví dụ `/api/sales/invoices/create`. |
| `/api/reports` | Report | Ánh xạ sang `/api/v1/reports` | Prefix public chuẩn cho báo cáo. |
| `/report` | Report | Bỏ prefix `/report`, giữ suffix | Alias tương thích; route service `/reports/...` tương ứng với `/report/reports/...`. |

### Phân quyền Gateway ở mức prefix

Các quy tắc dưới đây tóm tắt cấu hình hiện tại; service vẫn có thể áp dụng kiểm tra chi tiết hơn. “Đọc” gồm GET/HEAD; “ghi” gồm các method thay đổi dữ liệu.

| Nhóm route | Quy tắc vai trò khai báo |
|---|---|
| Auth | `/api/auth`: AD, WH, SP; quản lý users/roles/permissions: AD; audit logs: AD. |
| Catalog | Đọc: AD, WH, SP; ghi: AD, ngoại trừ thao tác khách hàng cho AD/SP; config: AD. |
| Purchase | AD, WH. |
| Inventory | Đọc chung: AD, WH, SP; ghi chung: AD, WH. Một số prefix expiry/disposal/drug-lots có rule riêng AD/WH. |
| Sales | AD, SP. |
| Reports | Revenue: AD/SP; profit và branch comparison: AD; dashboard: AD/WH/SP. |

## Health, Gateway và vận hành

| Method | Route | Nơi phục vụ | Truy cập |
|---|---|---|---|
| GET | `/health` | Gateway và từng backend | Public health check. |
| GET | `/health/detailed` | Backend services có khai báo route này | Health chi tiết. |
| GET | `/healthz` | Gateway | Public health check. |
| GET | `/metrics` | Gateway | Metrics. |
| GET, POST, PUT, PATCH, DELETE, HEAD, OPTIONS | `/api/*path` | Gateway | Proxy theo cấu hình service prefix. |
| GET, POST, PUT, PATCH, DELETE, HEAD, OPTIONS | `/catalog/*path` | Gateway | Proxy alias Catalog. |
| GET, POST, PUT, PATCH, DELETE, HEAD, OPTIONS | `/report/*path` | Gateway | Proxy alias Report. |
| GET, POST, PUT, PATCH, DELETE, HEAD, OPTIONS | `/*path` | Gateway | Trả lỗi chuẩn cho route không khớp. |

## Auth Service

Nguồn route: [`auth-service/conf/routes`](../../auth-service/conf/routes). Các đường dẫn `/api/...` được giữ nguyên khi đi qua Gateway.

| Method | Route service / public | Chức năng |
|---|---|---|
| POST | `/api/auth/login` | Đăng nhập, cấp token. |
| POST | `/api/auth/refresh` | Làm mới token. |
| POST | `/api/auth/logout` | Đăng xuất phiên hiện tại. |
| POST | `/api/auth/logout-all` | Thu hồi các phiên của tài khoản. |
| GET | `/api/auth/validate` | Kiểm tra token. |
| GET | `/api/auth/me` | Lấy thông tin người dùng hiện hành. |
| PUT | `/api/auth/current-branch` | Chọn chi nhánh hiện hành. |
| GET | `/api/auth/profile` | Xem hồ sơ cá nhân. |
| PUT | `/api/auth/profile` | Cập nhật hồ sơ cá nhân. |
| PUT | `/api/auth/change-password` | Đổi mật khẩu. |
| GET | `/api/users` | Liệt kê tài khoản. |
| POST | `/api/users` | Tạo tài khoản. |
| GET | `/api/users/:id` | Xem tài khoản. |
| PUT | `/api/users/:id` | Cập nhật tài khoản. |
| PUT | `/api/users/:id/role-branches` | Gán vai trò và chi nhánh. |
| POST | `/api/users/:id/lock` | Khóa tài khoản. |
| POST | `/api/users/:id/unlock` | Mở khóa tài khoản. |
| POST | `/api/users/:id/activate` | Kích hoạt tài khoản. |
| POST | `/api/users/:id/reset-password` | Đặt lại mật khẩu. |
| DELETE | `/api/users/:id` | Xóa tài khoản theo quy tắc service. |
| GET | `/api/roles` | Liệt kê vai trò. |
| POST | `/api/roles` | Tạo vai trò. |
| GET | `/api/roles/:id` | Xem vai trò. |
| PUT | `/api/roles/:id` | Cập nhật vai trò. |
| DELETE | `/api/roles/:id` | Xóa/vô hiệu hóa vai trò theo quy tắc service. |
| GET | `/api/roles/:id/permissions` | Lấy quyền của vai trò. |
| PUT | `/api/roles/:id/permissions` | Cập nhật quyền của vai trò. |
| GET | `/api/permissions` | Liệt kê quyền. |
| POST | `/api/permissions` | Tạo quyền. |
| GET | `/api/permissions/:id` | Xem quyền. |
| PUT | `/api/permissions/:id` | Cập nhật quyền. |
| DELETE | `/api/permissions/:id` | Xóa quyền theo điều kiện service. |
| GET | `/api/audit-logs` | Tra cứu audit log. |
| POST | `/internal/audit` | Ghi audit từ service nội bộ; không có mapping public qua Gateway. |

## Catalog Service

Nguồn route: [`catalog-service/conf/routes`](../../catalog-service/conf/routes). Public path theo cấu hình hiện tại là `/api/catalog` + route service; alias là `/catalog` + route service.

| Method | Route service | Chức năng / ghi chú |
|---|---|---|
| GET | `/health` | Health check. |
| GET | `/health/detailed` | Health chi tiết. |
| GET | `/api/v1/catalog/branches` | Liệt kê chi nhánh. |
| GET | `/api/v1/catalog/branches/transfer-targets` | Liệt kê chi nhánh có thể nhận transfer. |
| GET | `/api/v1/catalog/branches/:id` | Xem chi nhánh. |
| POST | `/api/v1/catalog/branches` | Tạo chi nhánh. |
| PUT | `/api/v1/catalog/branches/:id` | Cập nhật chi nhánh. |
| PATCH | `/api/v1/catalog/branches/:id/status` | Đổi trạng thái chi nhánh. |
| GET | `/api/v1/catalog/prices` | Tra cứu giá thuốc. |
| PUT | `/api/v1/catalog/prices` | Thiết lập giá. |
| GET | `/api/v1/catalog/min-stock` | Tra cứu tồn tối thiểu. |
| PUT | `/api/v1/catalog/min-stock` | Thiết lập tồn tối thiểu. |
| GET | `/api/v1/catalog/config` | Đọc cấu hình hệ thống. |
| PUT | `/api/v1/catalog/config` | Cập nhật cấu hình hệ thống. |
| GET | `/api/v1/catalog/drugs` | Tìm kiếm thuốc. |
| GET | `/api/v1/catalog/drugs/by-barcode/:code` | Tra thuốc bằng barcode. |
| GET | `/api/v1/catalog/drugs/:id` | Xem thuốc. |
| POST | `/api/v1/catalog/drugs` | Tạo thuốc. |
| PUT | `/api/v1/catalog/drugs/:id` | Cập nhật thuốc. |
| PUT | `/api/v1/catalog/drugs/:id/units` | Thiết lập đơn vị/quy đổi của thuốc. |
| DELETE | `/api/v1/catalog/drugs/:id` | Ngừng kinh doanh thuốc. |
| GET | `/api/v1/catalog/drugs/export` | Xuất danh mục thuốc. |
| POST | `/api/v1/catalog/drugs/import` | Nhập danh mục thuốc. |

`Drug` có trường tùy chọn `imageUrl` (tối đa 2048 ký tự) để giao diện hiển thị ảnh. Catalog chỉ lưu và trả về URL, không tải ảnh từ URL. Chấp nhận URL `https://` hoặc đường dẫn gốc nội bộ an toàn dạng `/...`; từ chối HTTP thường, URL protocol-relative (`//...`), scheme khác và đường dẫn traversal. Gửi `imageUrl: null` khi cập nhật sẽ xóa URL; bỏ trường này khỏi `PUT` sẽ giữ nguyên giá trị.

Trường được lưu tại `catalog.Drugs.ImageUrl`. Schema mới có cột này trong [00_import_schema.sql](../database/00_import_schema.sql); với database đã tạo, chạy [07_add_drug_image_url.sql](../database/07_add_drug_image_url.sql). Thay đổi mã nguồn chỉ thuộc Catalog; không yêu cầu cấu hình mới và không sửa các service khác. Catalog kiểm tra định dạng URL/path nhưng không kiểm tra tài nguyên có tồn tại hoặc thực sự là ảnh. Import/export Excel hiện chưa đưa trường ảnh vào workbook.

Kiểm thử liên quan, chạy từ thư mục `catalog-service`:

```powershell
sbt "testOnly controllers.CatalogControllerTest repositories.CatalogRepositoryTest"
```

| GET | `/api/v1/catalog/drug-groups` | Liệt kê nhóm thuốc. |
| GET | `/api/v1/catalog/drug-groups/roots` | Liệt kê nhóm gốc. |
| GET | `/api/v1/catalog/drug-groups/:id/children` | Liệt kê nhóm con. |
| GET | `/api/v1/catalog/drug-groups/:id` | Xem nhóm thuốc. |
| POST | `/api/v1/catalog/drug-groups` | Tạo nhóm thuốc. |
| PUT | `/api/v1/catalog/drug-groups/:id` | Cập nhật nhóm thuốc. |
| DELETE | `/api/v1/catalog/drug-groups/:id` | Xóa nhóm thuốc theo quy tắc service. |
| GET | `/api/v1/catalog/manufacturers` | Liệt kê nhà sản xuất. |
| GET | `/api/v1/catalog/manufacturers/:id` | Xem nhà sản xuất. |
| POST | `/api/v1/catalog/manufacturers` | Tạo nhà sản xuất. |
| PUT | `/api/v1/catalog/manufacturers/:id` | Cập nhật nhà sản xuất. |
| DELETE | `/api/v1/catalog/manufacturers/:id` | Xóa/ngừng nhà sản xuất theo quy tắc service. |
| GET | `/api/v1/catalog/units` | Liệt kê đơn vị tính. |
| GET | `/api/v1/catalog/units/:id` | Xem đơn vị tính. |
| POST | `/api/v1/catalog/units` | Tạo đơn vị tính. |
| PUT | `/api/v1/catalog/units/:id` | Cập nhật đơn vị tính. |
| DELETE | `/api/v1/catalog/units/:id` | Xóa/ngừng đơn vị tính theo quy tắc service. |
| GET | `/api/v1/catalog/suppliers` | Liệt kê/tìm nhà cung cấp. |
| GET | `/api/v1/catalog/suppliers/:id` | Xem nhà cung cấp. |
| POST | `/api/v1/catalog/suppliers` | Tạo nhà cung cấp. |
| PUT | `/api/v1/catalog/suppliers/:id` | Cập nhật nhà cung cấp. |
| DELETE | `/api/v1/catalog/suppliers/:id` | Xóa/ngừng nhà cung cấp theo quy tắc service. |
| GET | `/api/v1/catalog/customers` | Tìm kiếm khách hàng. |
| GET | `/api/v1/catalog/customers/:id` | Xem khách hàng. |
| POST | `/api/v1/catalog/customers` | Tạo khách hàng. |
| PUT | `/api/v1/catalog/customers/:id` | Cập nhật khách hàng. |
| DELETE | `/api/v1/catalog/customers/:id` | Xóa/ngừng khách hàng theo quy tắc service. |
| POST | `/internal/loyalty/earn` | Cộng điểm từ Sales; service-to-service, không có mapping public qua Gateway. |
| POST | `/internal/loyalty/reverse` | Đảo điểm từ Sales; service-to-service, không có mapping public qua Gateway. |

## Purchase Service

Nguồn route: [`purchase-service/conf/routes`](../../purchase-service/conf/routes). Public path là `/api/purchase` + route service.

| Method | Route service | Chức năng |
|---|---|---|
| GET | `/health` | Health check. |
| GET | `/health/detailed` | Health chi tiết. |
| POST | `/purchase-orders` | Tạo đơn đặt hàng. |
| GET | `/purchase-orders` | Liệt kê đơn đặt hàng. |
| GET | `/purchase-orders/recommendations/low-stock` | Gợi ý thuốc dưới tồn tối thiểu. |
| GET | `/purchase-orders/:id` | Xem đơn đặt hàng. |
| PUT | `/purchase-orders/:id` | Cập nhật đơn đặt hàng. |
| DELETE | `/purchase-orders/:id` | Hủy đơn đặt hàng. |
| GET | `/purchase-orders/:id/details` | Lấy chi tiết đơn đặt hàng. |
| POST | `/purchase-orders/:id/details` | Thêm chi tiết đơn đặt hàng. |
| PUT | `/purchase-orders/:id/details/:detailId` | Cập nhật chi tiết đơn đặt hàng. |
| DELETE | `/purchase-orders/:id/details/:detailId` | Xóa chi tiết đơn đặt hàng. |
| POST | `/purchase-receipts` | Tạo phiếu nhập. |
| GET | `/purchase-receipts` | Liệt kê phiếu nhập. |
| GET | `/purchase-receipts/:id` | Xem phiếu nhập. |
| PUT | `/purchase-receipts/:id` | Cập nhật phiếu nhập. |
| DELETE | `/purchase-receipts/:id` | Xóa phiếu nhập DRAFT. |
| PATCH | `/purchase-receipts/:id/status` | Chuyển trạng thái phiếu nhập. |
| GET | `/purchase-receipts/:receiptId/details` | Lấy chi tiết phiếu nhập. |
| POST | `/purchase-receipts/:receiptId/details` | Thêm chi tiết phiếu nhập. |
| PUT | `/purchase-receipts/:receiptId/details/:detailId` | Cập nhật chi tiết phiếu nhập. |
| DELETE | `/purchase-receipts/:receiptId/details/:detailId` | Xóa chi tiết phiếu nhập. |
| POST | `/supplier-returns` | Tạo phiếu trả nhà cung cấp. |
| GET | `/supplier-returns` | Liệt kê phiếu trả nhà cung cấp. |
| GET | `/supplier-returns/:id` | Xem phiếu trả nhà cung cấp. |
| GET | `/supplier-returns/:id/details` | Lấy chi tiết phiếu trả. |
| POST | `/supplier-returns/:id/confirm` | Xác nhận phiếu trả. |
| POST | `/supplier-returns/:id/cancel` | Hủy phiếu trả. |
| POST | `/supplier-returns/:id/ship` | Chuyển phiếu trả sang SHIPPED. |
| POST | `/supplier-returns/:id/complete` | Chuyển phiếu trả sang COMPLETED. |
| POST | `/supplier-payments` | Tạo thanh toán nhà cung cấp. |
| GET | `/supplier-payments` | Liệt kê thanh toán. |
| GET | `/supplier-payments/:id` | Xem thanh toán. |
| POST | `/supplier-payments/:id/approve` | Duyệt thanh toán DRAFT. |
| POST | `/supplier-payments/:id/cancel` | Hủy thanh toán DRAFT/APPROVED. |
| POST | `/supplier-payments/:id/pay` | Đánh dấu thanh toán đã PAID. |
| GET | `/supplier-debt/:supplierId` | Tra cứu công nợ nhà cung cấp. |

## Inventory Service

Nguồn route: [`inventory-service/conf/routes`](../../inventory-service/conf/routes). Một số route có mapping public cụ thể; các route khác cần đối chiếu cấu hình Gateway trước khi dùng làm API public.

| Method | Route service | Public qua Gateway / ghi chú |
|---|---|---|
| GET | `/health` | Health check. |
| GET | `/health/detailed` | Health chi tiết. |
| GET | `/api/inventory/lots` | `/api/inventory/lots`; tham số `keyword` tùy chọn. |
| GET | `/api/inventory/lots/:medicineId` | `/api/inventory/lots/:medicineId`. |
| GET | `/api/v1/inventory/branches/:branchId/stock` | `/api/inventory/branches/:branchId/stock`; cần `drugId`. |
| GET | `/api/drug-lots` | `/api/inventory/drug-lots`; lọc theo `keyword`, `drugId`, `status`, `blocked` và phân trang/sắp xếp. |
| GET | `/api/drug-lots/:id` | `/api/inventory/drug-lots/:id`. |
| PATCH | `/api/drug-lots/:id/status` | `/api/inventory/drug-lots/:id/status`; khóa/mở lô bằng body `{ "blocked": true|false }`. |
| GET | `/api/v1/inventory/ledger` | `/api/inventory/ledger`; lọc theo drug, lot, loại giao dịch, khoảng ngày và phân trang. |
| GET | `/api/v1/inventory/ledger/reference/:referenceId` | `/api/inventory/ledger/reference/:referenceId`. |
| POST | `/api/v1/inventory/sales/deduct` | `/api/inventory/sales/deduct`; trừ tồn FEFO cho Sales. |
| POST | `/api/v1/inventory/sales/restore/:invoiceId` | `/api/inventory/sales/restore/:invoiceId`; hoàn tồn theo phân bổ FEFO. |
| POST | `/api/v1/inventory/internal/sales/deduct` | Nội bộ Sales→Inventory; không public qua Gateway. |
| POST | `/api/v1/inventory/internal/sales/restore/:invoiceId` | Nội bộ Sales→Inventory; không public qua Gateway. |
| POST | `/api/v1/inventory/transfers` | `/api/inventory/transfers`. |
| GET | `/api/v1/inventory/transfers` | `/api/inventory/transfers`; hỗ trợ lọc branch/status và phân trang. |
| GET | `/api/v1/inventory/transfers/:id` | `/api/inventory/transfers/:id`. |
| PUT | `/api/v1/inventory/transfers/:id` | `/api/inventory/transfers/:id`; cập nhật ghi chú phiếu đang vận chuyển. |
| DELETE | `/api/v1/inventory/transfers/:id` | `/api/inventory/transfers/:id`; hủy và hoàn tồn phiếu đang vận chuyển. |
| POST | `/api/v1/inventory/transfers/:id/receive` | `/api/inventory/transfers/:id/receive`. |
| POST | `/api/v1/inventory/stocktakes` | `/api/inventory/stocktakes`. |
| GET | `/api/v1/inventory/stocktakes` | `/api/inventory/stocktakes`. |
| GET | `/api/v1/inventory/stocktakes/:id` | `/api/inventory/stocktakes/:id`. |
| PUT | `/api/v1/inventory/stocktakes/:id/items` | `/api/inventory/stocktakes/:id/items`. |
| POST | `/api/v1/inventory/stocktakes/:id/complete` | `/api/inventory/stocktakes/:id/complete`. |
| POST | `/api/v1/inventory/adjustments` | `/api/inventory/adjustments`. |
| GET | `/api/v1/inventory/adjustments` | `/api/inventory/adjustments`. |
| GET | `/api/v1/inventory/adjustments/:id` | `/api/inventory/adjustments/:id`. |
| POST | `/api/v1/inventory/adjustments/:id/approve` | `/api/inventory/adjustments/:id/approve`. |
| POST | `/api/v1/inventory/adjustments/:id/cancel` | `/api/inventory/adjustments/:id/cancel`. |
| GET | `/api/v1/inventory/alerts/low-stock` | `/api/inventory/alerts/low-stock`. |
| GET | `/api/v1/inventory/alerts/low-stock/:id` | `/api/inventory/alerts/low-stock/:id`. |
| POST | `/api/v1/inventory/alerts/low-stock/scan` | `/api/inventory/alerts/low-stock/scan`. |
| PUT | `/api/v1/inventory/alerts/low-stock/thresholds` | `/api/inventory/alerts/low-stock/thresholds`. |
| POST | `/api/v1/inventory/alerts/low-stock/:id/resolve` | `/api/inventory/alerts/low-stock/:id/resolve`. |
| POST | `/api/v1/inventory/alerts/low-stock/:id/ignore` | `/api/inventory/alerts/low-stock/:id/ignore`. |
| GET | `/api/v1/inventory/alerts/expiry` | `/api/inventory/alerts/expiry`. |
| GET | `/api/v1/inventory/alerts/expiry/:id` | `/api/inventory/alerts/expiry/:id`. |
| POST | `/api/v1/inventory/alerts/expiry/scan` | `/api/inventory/alerts/expiry/scan`. |
| PUT | `/api/v1/inventory/alerts/expiry/window` | `/api/inventory/alerts/expiry/window`. |
| POST | `/api/v1/inventory/alerts/expiry/:id/resolve` | `/api/inventory/alerts/expiry/:id/resolve`. |
| POST | `/api/v1/inventory/alerts/expiry/:id/ignore` | `/api/inventory/alerts/expiry/:id/ignore`. |
| POST | `/api/v1/inventory/disposals` | `/api/inventory/disposals`. |
| GET | `/api/v1/inventory/disposals` | `/api/inventory/disposals`. |
| GET | `/api/v1/inventory/disposals/:id` | `/api/inventory/disposals/:id`. |
| POST | `/api/v1/inventory/disposals/:id/approve` | `/api/inventory/disposals/:id/approve`; xác nhận phiếu đã duyệt. |
| POST | `/api/v1/inventory/disposals/:id/reject` | `/api/inventory/disposals/:id/reject`; hủy và hoàn tồn. |
| POST | `/api/v1/inventory/disposals/:id/complete` | `/api/inventory/disposals/:id/complete`; đánh dấu đã hủy kho. |
| POST | `/api/v1/inventory/transfer-requests` | `/api/inventory/transfer-requests`. |
| GET | `/api/v1/inventory/transfer-requests` | `/api/inventory/transfer-requests`; lọc source branch/status và phân trang. |
| GET | `/api/v1/inventory/transfer-requests/:id` | `/api/inventory/transfer-requests/:id`. |
| POST | `/api/v1/inventory/transfer-requests/:id/approve` | `/api/inventory/transfer-requests/:id/approve`. |
| POST | `/api/v1/inventory/transfer-requests/:id/reject` | `/api/inventory/transfer-requests/:id/reject`. |
| POST | `/api/v1/inventory/returns/sales` | Route service; chưa thấy mapping rewrite riêng qua Gateway. |

FEFO runtime: `/api/v1/inventory/sales/deduct` và `/api/v1/inventory/internal/sales/deduct` dùng `SalesStockRepository` để chọn lô chưa khóa, còn hạn, sắp theo `ExpiryDate`, `ReceivedAt`, `LotId`, rồi trừ tồn và ghi ledger trong transaction. Luồng hủy hóa đơn hoàn tồn theo các phân bổ FEFO đã lưu.

## Sales Service

Nguồn route: [`sales-service/conf/routes`](../../sales-service/conf/routes). Public path là `/api/sales` + route service.

| Method | Route service | Chức năng |
|---|---|---|
| GET | `/health` | Health check. |
| GET | `/health/detailed` | Health chi tiết. |
| POST | `/shifts/open` | Mở ca. |
| POST | `/shifts/:shiftId/close` | Đóng ca. |
| GET | `/shifts/current` | Ca hiện hành. |
| GET | `/shifts/:shiftId` | Chi tiết ca. |
| GET | `/shifts/:shiftId/cash-difference` | Chênh lệch tiền mặt. |
| GET | `/shifts/user/:userId` | Lịch sử ca của nhân viên. |
| GET | `/shifts` | Lịch sử ca của người dùng hiện hành. |
| GET | `/shifts/branch/:branchId/open` | Ca đang mở tại chi nhánh. |
| GET | `/shifts/branch/:branchId/date` | Ca theo chi nhánh/ngày. |
| GET | `/invoice-details/:id/lots` | Các lô đã phân bổ cho dòng hóa đơn. |
| POST | `/invoice-details/create` | Thêm dòng hóa đơn. |
| PUT | `/invoice-details/:id` | Cập nhật dòng hóa đơn. |
| GET | `/invoice-details/:id` | Xem dòng hóa đơn. |
| DELETE | `/invoice-details/:id` | Xóa dòng hóa đơn. |
| GET | `/invoice-details/by-invoice/:invoiceId` | Danh sách dòng theo hóa đơn. |
| GET | `/invoice-details/total/:invoiceId` | Tổng tiền chi tiết hóa đơn. |
| GET | `/invoice-details/count/:invoiceId` | Số dòng hóa đơn. |
| DELETE | `/invoice-details/all/:invoiceId` | Xóa toàn bộ dòng hóa đơn. |
| POST | `/returns/create` | Tạo phiếu trả hàng. |
| GET | `/returns/:id` | Xem phiếu trả. |
| GET | `/returns/by-code/:code` | Tra phiếu trả theo mã. |
| POST | `/returns/:id/approve` | Duyệt phiếu trả. |
| POST | `/returns/:id/cancel` | Hủy phiếu trả. |
| POST | `/returns/:id/complete` | Hoàn tất phiếu trả đã duyệt. |
| GET | `/returns` | Danh sách phiếu trả. |
| PUT | `/returns/:id` | Cập nhật phiếu trả DRAFT. |
| DELETE | `/returns/:id` | Xóa phiếu trả theo quy tắc service. |
| GET | `/returns/by-invoice/:invoiceId` | Phiếu trả theo hóa đơn. |
| GET | `/returns/by-user/:userId` | Phiếu trả theo nhân viên. |
| GET | `/returns/draft/all` | Phiếu trả nháp. |
| GET | `/returns/count/:invoiceId` | Số phiếu trả của hóa đơn. |
| POST | `/prescriptions/create` | Tạo đơn thuốc. |
| GET | `/prescriptions` | Danh sách đơn thuốc. |
| PUT | `/prescriptions/:id` | Cập nhật đơn thuốc DRAFT. |
| POST | `/prescriptions/:id/approve` | Duyệt đơn thuốc. |
| POST | `/prescriptions/:id/dispense` | Đánh dấu đơn thuốc đã phát. |
| POST | `/prescriptions/:id/cancel` | Hủy đơn thuốc. |
| GET | `/prescriptions/:id` | Xem đơn thuốc. |
| GET | `/prescriptions/by-code/:code` | Tra đơn thuốc theo mã. |
| GET | `/prescriptions/by-customer/:customerId` | Đơn thuốc theo khách hàng. |
| GET | `/prescriptions/by-date/:date` | Đơn thuốc theo ngày. |
| DELETE | `/prescriptions/:id` | Xóa đơn thuốc theo quy tắc service. |
| GET | `/prescriptions/count/:customerId` | Đếm đơn thuốc của khách hàng. |
| GET | `/drugs` | Tìm thuốc qua facade Catalog. |
| GET | `/drugs/by-barcode/:code` | Tra thuốc theo barcode qua Catalog. |
| GET | `/drugs/:drugId` | Chi tiết thuốc qua Catalog. |
| GET | `/invoices/drafts` | Hóa đơn nháp có thể tiếp tục. |
| GET | `/invoices` | Danh sách hóa đơn theo chi nhánh. |
| POST | `/invoices/create` | Tạo hóa đơn. |
| POST | `/invoices/:invoiceId/promotion` | Áp dụng/thay mã khuyến mãi. |
| POST | `/invoices/:invoiceId/complete` | Hoàn tất hóa đơn và xử lý tồn. |
| POST | `/invoices/:invoiceId/payment` | Xác nhận tiền thực thu. |
| GET | `/invoices/:invoiceId` | Xem hóa đơn. |
| GET | `/invoices/:invoiceId/pdf` | Xuất PDF hóa đơn. |
| GET | `/invoices/code/:code` | Tra hóa đơn theo mã. |
| GET | `/invoices/by-customer/:customerId` | Lịch sử hóa đơn của khách hàng. |
| GET | `/invoices/by-status/:status` | Hóa đơn theo trạng thái. |
| GET | `/invoices/by-branch/:branchId/date/:date` | Hóa đơn theo chi nhánh/ngày. |
| POST | `/invoices/:invoiceId/cancel` | Hủy hóa đơn. |
| GET | `/invoices/:invoiceId/can-cancel` | Kiểm tra khả năng hủy. |
| GET | `/invoices/:invoiceId/can-return` | Kiểm tra khả năng trả hàng. |
| GET | `/invoices/branch/:branchId/revenue/date/:date` | Doanh thu chi nhánh/ngày. |
| GET | `/invoices/status/:status/list` | Hóa đơn phân trang theo trạng thái. |
| GET | `/revenue/daily/branch/:branchId/date/:date` | Doanh thu ngày. |
| GET | `/revenue/daily-profit/branch/:branchId/date/:date` | Lợi nhuận ngày. |
| GET | `/revenue/weekly/branch/:branchId/start-date/:date` | Doanh thu tuần. |
| GET | `/revenue/monthly/branch/:branchId/year/:year/month/:month` | Doanh thu tháng. |
| GET | `/revenue/range/branch/:branchId/from/:startDate/to/:endDate` | Doanh thu theo khoảng ngày. |
| GET | `/revenue/user/:userId/date/:date` | Doanh thu theo nhân viên/ngày. |
| GET | `/revenue/shift/:shiftId` | Doanh thu theo ca. |
| GET | `/revenue/margin/branch/:branchId/date/:date` | Biên lợi nhuận ngày. |
| GET | `/revenue/top-users/branch/:branchId/date/:date` | Nhân viên có doanh thu cao. |
| GET | `/revenue/snapshot/branch/:branchId/date/:date` | Snapshot doanh thu ngày. |

## Report Service

Nguồn route: [`report-service/conf/routes`](../../report-service/conf/routes). Public path chính là `/api/reports/{suffix}` và được ánh xạ tới `/api/v1/reports/{suffix}`.

| Method | Route service chuẩn | Public qua Gateway | Chức năng |
|---|---|---|---|
| GET | `/api/v1/reports/drug-sales` | `/api/reports/drug-sales` | Thuốc bán nhanh/chậm; query `from`, `to`, `branchId`, `sort`, `limit`. |
| GET | `/api/v1/reports/prescription-journal` | `/api/reports/prescription-journal` | Sổ đơn thuốc; query `from`, `to`, `branchId`, `limit`. |
| GET | `/api/v1/reports/revenue` | `/api/reports/revenue` | Doanh thu theo kỳ, chi nhánh, nhân viên/phương thức thanh toán; query `from`, `to`, `groupBy`, `branchId`, `paymentMethod`. |
| GET | `/api/v1/reports/profit` | `/api/reports/profit` | Lợi nhuận theo thuốc/nhóm; query `from`, `to`, `branchId`, `groupBy`. |
| GET | `/api/v1/reports/export` | `/api/reports/export` | Xuất báo cáo; query `report`, `from`, `to`, `format`, `branchId`, `groupBy`, `paymentMethod`. |
| GET | `/api/v1/reports/branch-comparison` | `/api/reports/branch-comparison` | So sánh chi nhánh. |
| GET | `/api/v1/reports/dashboard` | `/api/reports/dashboard` | Dashboard. |
| GET | `/api/v1/reports/inventory` | `/api/reports/inventory` | Báo cáo tồn; query branch/drug/keyword/date/groupByLot. |
| GET | `/api/v1/reports/inventory/export` | `/api/reports/inventory/export` | Xuất báo cáo tồn xlsx/pdf. |
| GET | `/api/v1/reports/expiry` | `/api/reports/expiry` | Báo cáo hết hạn/cận date. |
| GET | `/api/v1/reports/transfers` | `/api/reports/transfers` | Báo cáo chuyển kho/chênh lệch. |
| POST | `/api/v1/reports/print` | `/api/reports/print` | Tạo PDF/xlsx từ rows JSON. |
| GET | `/reports/drug-sales` | `/report/reports/drug-sales` | Alias service cũ. |
| GET | `/reports/prescription-journal` | `/report/reports/prescription-journal` | Alias service cũ. |
| GET | `/reports/branch-comparison` | `/report/reports/branch-comparison` | Alias service cũ. |
| GET | `/reports/dashboard` | `/report/reports/dashboard` | Alias service cũ. |

## API nội bộ không công khai qua Gateway

| Service | Method và route | Mục đích |
|---|---|---|
| Auth | `POST /internal/audit` | Nhận audit event từ service. |
| Catalog | `POST /internal/loyalty/earn` | Cộng điểm từ Sales. |
| Catalog | `POST /internal/loyalty/reverse` | Đảo điểm từ Sales. |
| Inventory | `POST /api/v1/inventory/internal/sales/deduct` | Sales yêu cầu trừ tồn bằng service token. |
| Inventory | `POST /api/v1/inventory/internal/sales/restore/:invoiceId` | Sales yêu cầu hoàn tồn bằng service token. |

Các route nội bộ phải được gọi trên mạng/service discovery nội bộ và xác thực theo cấu hình service; không đưa chúng vào danh sách API client công khai.

## Ghi chú để chuẩn hóa hợp đồng

1. Danh mục được trích từ `conf/routes` và Gateway config; route tồn tại không chứng minh handler đã đạt runtime.
2. Prefix Catalog hiện tạo public path dài dạng `/api/catalog/api/v1/catalog/...`; cần quyết định canonical path ở bước chuẩn hóa, đồng thời giữ alias trong giai đoạn chuyển đổi.
3. Inventory có một số route `/api/v1/inventory/...` chưa thấy rewrite tương ứng trong Gateway config. Cần xác nhận endpoint nào là public, endpoint nào chỉ gọi trực tiếp trong mạng nội bộ, rồi cập nhật mapping/auth policy.
4. Các route Sales revenue và Report revenue/profit có vùng chức năng chồng lấn; cần chốt API canonical và deprecation plan.
5. Bước tiếp theo là bổ sung OpenAPI/request-response schema, query/body constraints, status/error codes, role/branch rules và contract tests; không suy ra schema JSON chỉ từ khai báo route.