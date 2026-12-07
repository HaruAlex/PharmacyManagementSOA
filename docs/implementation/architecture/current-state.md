# Current State — Design Evidence

**Ngày chụp:** 2026-12-07. Đây là ghi chú bằng chứng ngắn phục vụ plan, không phải API contract mới.

## Kiến trúc/dữ liệu

- Bảy backend hiện hữu gồm Gateway, Auth, Catalog, Purchase, Inventory, Sales và Report. Report Service đã có mã/route; không tạo service mới.
- SQL Server dùng chung database `PharmacyManagementSOA`; schema theo service trong `docs/database/00_import_schema.sql`: `auth`, `catalog`, `purchase`, `inventory`, `sales`. Report hiện đọc schema dùng chung và có view `sales.vw_InvoiceRevenue`, `inventory.vw_CurrentStock`.
- Routes là file Play `conf/routes`. Gateway định tuyến qua cấu hình; `docs/INTEGRATION_PLAN.md` xác nhận prefix public đã duyệt `/api/auth`, `/api/catalog`, `/api/purchase`, `/api/inventory`, `/api/sales`, giữ alias Catalog `/catalog`.
- Tài liệu `docs/INTEGRATION_PLAN.md` ghi SQL Server/Consul và test/runtime còn một số hạng mục chưa đạt; chỉ unit-test pass không được xem là xác minh end-to-end.

## Evidence theo hạng mục

| Hạng mục | Bằng chứng hiện có | Giới hạn |
|---|---|---|
| RBAC | `auth-service/conf/routes`; `yeu-cau-sprint1.md` PHASE 6; `auth.Roles`, `auth.Permissions`, `auth.RolePermissions` trong schema tổng hợp | Routes DELETE role/permission chưa có. Role có `IsActive`; Permission hiện không có cột `IsActive`. |
| BE-62 | `purchase-service/conf/routes`; `catalog.BranchDrugSettings` và `inventory.DrugLots`/`StockByLot` | Không thấy recommendation route/logic; hợp đồng kết quả, role và quy tắc gợi ý chưa có. |
| BE-71 | `inventory-service/conf/routes` có create/list/get/reject; `StockTransferRequestService.approveRequestAndCreateTransfer`; bảng `inventory.StockTransfers`/`StockTransferDetails` | Route handler approve không có; báo cáo rà soát nêu repository/service chưa thật sự tạo transfer qua luồng này. |
| Transfer branch scope | `StockTransferRequestController.getRequestById`; `StockTransferRequestService.getRequestById`; `StockTransferRequestRepository.findById` | ID lookup chưa nhận branch scope theo báo cáo rà soát. |
| Prescription branch scope | `sales-service/app/repositories/PrescriptionRepository.java#findById`; `sales.Prescriptions`; `sales.Invoices` | Query chỉ theo PrescriptionId. Schema prescription không có BranchId; branch semantics phải chốt. |
| Inventory persistence | `InMemoryLowStockAlertRepository`, `InMemoryStockAdjustmentRepository`, `InMemorySalesReturnRepository`, `InMemoryFefoRepository`; `docs/INTEGRATION_PLAN.md` ghi BE-75 in-memory | Schema tổng hợp có bảng tồn/lô/ledger/phiếu trả Sales, nhưng không thấy bảng LowStockAlerts/StockAdjustments tương ứng; cần xác minh thiết kế trước khi thêm. |
| FEFO client | `sales-service/app/clients/InventoryClient.java#getStockByLotFefo` và `#deductStock` | Hai method ném `UnsupportedOperationException`; các route Inventory hiện có trong `inventory-service/conf/routes` không tự chứng minh contract của hai method này. |
| Báo cáo | `report-service/conf/routes`, `ReportRepository.java`; các bảng invoice, stock, purchase và branch trong SQL tổng hợp | Đã có revenue/profit/inventory/expiry/transfer/drug-sales, nhưng BE-104/106 không có route. Không có danh sách KPI được xác nhận. |
| Postman/integration | `auth-service/postman/AuthService.postman_collection.json`; `docs/INTEGRATION_PLAN.md`; `docs/BAO_CAO_RASOAT_CHUC_NANG_2026-12-07.md` | Không tìm thấy collection Sales. Giai đoạn 2 còn gate chưa đạt; Giai đoạn 3 chưa hoàn tất. |

## Bảng SQL có thể làm nguồn số liệu — chưa phải phê duyệt metric

| Dữ liệu | Bảng/cột hiện hữu | Ghi chú |
|---|---|---|
| Doanh thu/số hóa đơn | `sales.Invoices.BranchId`, `InvoiceDate`, `Status`, `TotalAmount` | Report hiện lọc `Status='COMPLETED'`; cần thống nhất kỳ và timezone. |
| Số lượng bán | `sales.InvoiceDetails.DrugId`, `QuantityBase`, `LineTotal` | Join theo InvoiceId và lọc hóa đơn hợp lệ. |
| Giá vốn | `sales.InvoiceDetailLots.QuantityBase`, `CostBaseAtSale` | Report hiện không tính profit nếu phân bổ giá vốn không đầy đủ. |
| Tồn hiện tại | `inventory.DrugLots.BranchId`, `DrugId`, `ExpiryDate`, `IsBlocked`; `inventory.StockByLot.QuantityBase` | `inventory.vw_CurrentStock` lọc lot không khóa, chưa hết hạn. |
| Nhập hàng | `purchase.PurchaseReceipts.BranchId`, `ReceiptDate`, `Status`, `TotalAmount` | Chưa xác nhận measure là số phiếu, giá trị hay lượng hàng. |
| Tên/trạng thái chi nhánh | `catalog.Branches.BranchId`, `BranchName`, `IsActive`, `BranchType` | Dùng để hiển thị/giới hạn scope, không mặc định mọi chi nhánh được so sánh. |

Không suy ra các endpoint, JSON schema, KPI dashboard, quy tắc rank, khả năng xem liên chi nhánh hoặc chính sách branch của prescription từ danh sách bảng trên.
