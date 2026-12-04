# Sales Service: BE-76, BE-77, BE-78, BE-79, BE-83, BE-85

**Ngày:** 2026-12-04
**Branch:** `feat/my/sales-invoice-workflow`


Tài liệu này ghi rõ mã công việc, các file đã sửa hoặc có liên quan, tác dụng và các giới hạn triển khai.

## Công việc và file liên quan

| Mã | File | Thay đổi và tác dụng |
|---|---|---|
| **BE-76 — Bán thuốc theo đơn** | [`SalesPrescriptionController.java`](../sales-service/app/controllers/SalesPrescriptionController.java), [`PrescriptionRepository.java`](../sales-service/app/repositories/PrescriptionRepository.java), [`PrescriptionSalePolicy.java`](../sales-service/app/services/PrescriptionSalePolicy.java), [`InvoiceService.java`](../sales-service/app/services/InvoiceService.java) | Giữ các trường Prescription hiện có; trả lỗi 400 nếu ngày kê sai định dạng; serialize JSON an toàn với ký tự đặc biệt; không giả lập kết quả khi thao tác DB lỗi. Khi hoàn tất hóa đơn, kiểm tra Prescription tồn tại, có bệnh nhân khớp khách hàng trên hóa đơn, bác sĩ, cơ sở khám và ngày kê. |
| **BE-77 — Thuốc kiểm soát đặc biệt** | [`CatalogClient.java`](../sales-service/app/clients/CatalogClient.java), [`PrescriptionSalePolicy.java`](../sales-service/app/services/PrescriptionSalePolicy.java), [`InvoiceService.java`](../sales-service/app/services/InvoiceService.java), [`SalesInvoiceController.java`](../sales-service/app/controllers/SalesInvoiceController.java) | Đọc cờ `PrescriptionRequired` và `ControlledDrug` từ Catalog qua Consul. Thuốc thuộc diện kê đơn/kiểm soát không thể hoàn tất nếu thiếu Prescription hoặc thông tin bệnh nhân không khớp. Endpoint hoàn tất thực hiện kiểm tra trước khi gọi Inventory trừ tồn. |
| **BE-78 — Tạm lưu và mở lại hóa đơn** | [`SalesInvoiceController.java`](../sales-service/app/controllers/SalesInvoiceController.java), [`InvoiceRepository.java`](../sales-service/app/repositories/InvoiceRepository.java), [`InvoiceDetailRepository.java`](../sales-service/app/repositories/InvoiceDetailRepository.java), [`InvoiceDetailService.java`](../sales-service/app/services/InvoiceDetailService.java), [`conf/routes`](../sales-service/conf/routes) | Thêm API liệt kê tối đa 100 hóa đơn `DRAFT` của nhân viên tại chi nhánh hiện hành. Thêm chốt chặn ở service và SQL: chỉ được thêm/sửa/xóa chi tiết khi hóa đơn còn `DRAFT`. Sau thay đổi chi tiết, tính lại subtotal, discount và total. |
| **BE-79 — Xuất hóa đơn PDF** | [`InvoicePdfService.java`](../sales-service/app/services/InvoicePdfService.java), [`SalesInvoiceController.java`](../sales-service/app/controllers/SalesInvoiceController.java), [`conf/routes`](../sales-service/conf/routes), [`build.sbt`](../sales-service/build.sbt), [`application.conf`](../sales-service/conf/application.conf) | Thêm endpoint xuất PDF cho hóa đơn `COMPLETED`, gồm thông tin hóa đơn, tên thuốc, số lượng, giá và tổng tiền. Dùng iText; font Unicode lấy từ `SALES_INVOICE_PDF_FONT_PATH` hoặc font hệ điều hành được hỗ trợ. |
| **BE-83 — Áp dụng khuyến mãi** | [`Promotion.java`](../sales-service/app/models/Promotion.java), [`PromotionRepository.java`](../sales-service/app/repositories/PromotionRepository.java), [`Invoice.java`](../sales-service/app/models/Invoice.java), [`InvoiceRepository.java`](../sales-service/app/repositories/InvoiceRepository.java), [`InvoiceService.java`](../sales-service/app/services/InvoiceService.java), [`SalesInvoiceController.java`](../sales-service/app/controllers/SalesInvoiceController.java), [`conf/routes`](../sales-service/conf/routes), [`01_create_tables.sql`](database/01_create_tables.sql), [`07_sales_invoice_promotion_migration.sql`](database/07_sales_invoice_promotion_migration.sql) | Thêm API áp dụng/thay thế mã khuyến mãi trên hóa đơn nháp. Chỉ nhận chương trình đang hoạt động trong khoảng ngày **bao gồm cả ngày bắt đầu và ngày kết thúc**; một hóa đơn chỉ lưu một mã, không cộng dồn; mức phần trăm áp trên subtotal. Lưu mã và tỷ lệ giảm làm snapshot trên hóa đơn. |
| **BE-85 — Snapshot giá bán/giá vốn** | [`InvoiceDetailRepository.java`](../sales-service/app/repositories/InvoiceDetailRepository.java), [`InvoiceDetailService.java`](../sales-service/app/services/InvoiceDetailService.java); code snapshot hiện có trong [`InvoiceDetailLotRepository.java`](../sales-service/app/repositories/InvoiceDetailLotRepository.java) và [`InvoiceService.java`](../sales-service/app/services/InvoiceService.java) | Snapshot đã được hỗ trợ trước các thay đổi này: `InvoiceDetails.UnitPrice` được lưu khi tạo dòng; giá vốn từ allocations được lưu vào `InvoiceDetailLots.CostBaseAtSale`. Không thêm trường snapshot mới. Thay đổi BE-78 khóa sửa dòng sau khi hóa đơn rời `DRAFT`, bảo vệ dữ liệu đã chốt. |

### File tài liệu và cấu hình liên quan

- [`ROUTING.md`](ROUTING.md): ghi các endpoint Sales mới được truy cập qua Gateway.
- [`build.sbt`](../sales-service/build.sbt): thêm dependency iText dùng để tạo PDF.
- [`application.conf`](../sales-service/conf/application.conf): cấu hình Catalog Service và biến font PDF.
- [`01_create_tables.sql`](database/01_create_tables.sql): cập nhật schema khởi tạo các cột snapshot khuyến mãi trên hóa đơn.
- [`conf/routes`](../sales-service/conf/routes): đăng ký endpoint nháp, khuyến mãi, hoàn tất và PDF.

## API được thêm

Các đường dẫn công khai qua Gateway dùng prefix `/api/sales`; service nhận phần suffix như trong `conf/routes`.

| Method | Đường dẫn qua Gateway | Mục đích |
|---|---|---|
| `GET` | `/api/sales/invoices/drafts` | Liệt kê hóa đơn nháp của nhân viên tại chi nhánh hiện hành. |
| `POST` | `/api/sales/invoices/{id}/promotion` | Áp dụng hoặc thay thế khuyến mãi. Body: `{"promotionCode":"CODE"}`. |
| `POST` | `/api/sales/invoices/{id}/complete` | Kiểm tra đơn thuốc, gọi Inventory trừ tồn và hoàn tất hóa đơn. Body: `{"paymentMethod":"CASH"}`; hỗ trợ `CASH`, `BANK_TRANSFER`, `CARD`. |
| `GET` | `/api/sales/invoices/{id}/pdf` | Tải PDF hóa đơn đã hoàn tất. |

## Test

| File test | Tác dụng |
|---|---|
| [`CatalogClientTest.java`](../sales-service/test/clients/CatalogClientTest.java) | Kiểm tra client Catalog chuyển tiếp `Authorization`, `X-Branch-Id`, `X-Request-Id` và đọc dữ liệu phân loại thuốc. |
| [`PrescriptionSalePolicyTest.java`](../sales-service/test/services/PrescriptionSalePolicyTest.java) | Kiểm tra thuốc kê đơn/kiểm soát bị từ chối khi thiếu dữ liệu, và chấp nhận đơn đầy đủ, đúng bệnh nhân. |
| [`SalesBranchControllerTest.java`](../sales-service/test/controllers/SalesBranchControllerTest.java) | Kiểm tra endpoint hoàn tất từ chối phương thức thanh toán không hợp lệ. |
| [`JupiterTestsTest.java`](../sales-service/test/suites/JupiterTestsTest.java) | Bổ sung package `services` vào bộ khám phá JUnit 5. |

**Kết quả chạy:** `sbt test` — 34 test thành công, 0 thất bại.

## Việc cần làm trước khi chạy với database hiện có

1. Chạy [`07_sales_invoice_promotion_migration.sql`](database/07_sales_invoice_promotion_migration.sql) một lần để thêm `PromotionCode`, `PromotionPercent` và constraint vào `sales.Invoices`.
2. Cấu hình `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`.
3. Nếu máy chạy không có font Unicode ở các đường dẫn mặc định, cấu hình `SALES_INVOICE_PDF_FONT_PATH`.

Trong phiên làm việc này, service đã khởi động nhưng không thể xác minh API cần DB end-to-end vì chưa có `DATABASE_URL`.

## BE-98 và BE-105 đã bổ sung sau

- BE-98: Report Service cung cấp `GET /api/v1/reports/drug-sales?from=YYYY-MM-DD&to=YYYY-MM-DD&branchId=&sort=fast|slow&limit=` để thống kê thuốc bán chạy/bán chậm.
- BE-105: Report Service cung cấp `GET /api/v1/reports/prescription-journal?from=YYYY-MM-DD&to=YYYY-MM-DD&branchId=&limit=` để theo dõi đơn thuốc và số lượng thuốc kê đơn/kiểm soát đã bán.
- Hai endpoint có thể truy cập qua API Gateway bằng `/api/reports/drug-sales` và `/api/reports/prescription-journal`.

## Phạm vi được xác nhận

- Không thêm `BranchId` vào `sales.Prescriptions` và không tạo migration chi nhánh cho Prescription, theo lựa chọn của người dùng.
- Không thêm trường chẩn đoán riêng; BE-76 dùng các trường Prescription hiện có.
- Các thay đổi trên chưa được commit hoặc push.
