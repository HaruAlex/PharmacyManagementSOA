# Sales Service: BE-76, BE-77, BE-78, BE-79, BE-82, BE-83, BE-84, BE-85

**Ngày:** 2026-12-04
**Branch:** `feature/my/be82-be84-sales-integration`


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
| **BE-84 — Tra cứu thuốc phục vụ bán hàng** | [`CatalogClient.java`](../sales-service/app/clients/CatalogClient.java), [`SalesDrugController.java`](../sales-service/app/controllers/SalesDrugController.java), [`conf/routes`](../sales-service/conf/routes) | Sales cung cấp facade tìm thuốc, tra barcode và lấy chi tiết qua Catalog Service được khám phá bằng Consul. Truyền tiếp Authorization, branch/request ID; không sao chép dữ liệu thuốc vào database Sales. |
| **BE-82 — LoyaltyPoints** | [`Invoice.java`](../sales-service/app/models/Invoice.java), [`InvoiceRepository.java`](../sales-service/app/repositories/InvoiceRepository.java), [`SalesReturnRepository.java`](../sales-service/app/repositories/SalesReturnRepository.java), [`LoyaltyOutboxRepository.java`](../sales-service/app/repositories/LoyaltyOutboxRepository.java), [`LoyaltyOutboxWorker.java`](../sales-service/app/services/LoyaltyOutboxWorker.java), [`LoyaltyCatalogClient.java`](../sales-service/app/clients/LoyaltyCatalogClient.java), Catalog [`LoyaltyPointsRepository.java`](../catalog-service/app/repositories/LoyaltyPointsRepository.java), [`InternalLoyaltyController.java`](../catalog-service/app/controllers/InternalLoyaltyController.java), [`08_loyalty_points_migration.sql`](database/08_loyalty_points_migration.sql) | Tách xác nhận thanh toán khỏi `COMPLETED`; yêu cầu số tiền thực thu khớp tổng cuối hóa đơn; phát `EARN` qua transactional outbox sau khi đã PAID + COMPLETED. Catalog ghi ledger và số dư atomically, cộng `floor(amountPaid / 1000)` và chống lặp theo event. Phiếu trả lưu chi tiết/lượng/tiền hoàn tính từ snapshot giá; duyệt trả phát `RETURN` để đảo điểm theo tổng tiền hoàn lũy kế. Hủy hóa đơn phát `CANCEL` để đảo toàn bộ điểm còn lại. Customer CRUD không ghi số dư điểm. |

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
| `GET` | `/api/sales/drugs?q=&groupId=&type=&page=1&size=20` | Tìm thuốc qua Catalog; lọc `groupId`, `type` (`OTC`, `RX`, `CONTROLLED`) và phân trang (tối đa 100). |
| `GET` | `/api/sales/drugs/by-barcode/{code}` | Tra cứu thuốc theo barcode; Catalog 404 được giữ nguyên. |
| `GET` | `/api/sales/drugs/{id}` | Lấy chi tiết thuốc và đơn vị quy đổi từ Catalog. |
| `GET` | `/api/sales/invoices/drafts` | Liệt kê hóa đơn nháp của nhân viên tại chi nhánh hiện hành. |
| `POST` | `/api/sales/invoices/{id}/promotion` | Áp dụng hoặc thay thế khuyến mãi. Body: `{"promotionCode":"CODE"}`. |
| `POST` | `/api/sales/invoices/{id}/complete` | Kiểm tra đơn thuốc, gọi Inventory trừ tồn và hoàn tất hóa đơn. Body: `{"paymentMethod":"CASH"}`; hỗ trợ `CASH`, `BANK_TRANSFER`, `CARD`. Đây không phải xác nhận đã thu tiền. |
| `POST` | `/api/sales/invoices/{id}/payment` | Xác nhận đã nhận đúng số tiền cuối sau giảm giá. Body: `{"amountPaid":25999,"paymentMethod":"CASH"}`. Chỉ SP/AD; cho phép xác nhận trước hoặc sau khi Inventory hoàn tất. |
| `GET` | `/api/sales/invoices/{id}/pdf` | Tải PDF hóa đơn đã hoàn tất. |

## Test

| File test | Tác dụng |
|---|---|
| [`CatalogClientTest.java`](../sales-service/test/clients/CatalogClientTest.java) | Kiểm tra client Catalog chuyển tiếp `Authorization`, `X-Branch-Id`, `X-Request-Id`, mã hóa query và đọc dữ liệu phân loại thuốc. |
| [`SalesDrugControllerTest.java`](../sales-service/test/controllers/SalesDrugControllerTest.java) | Kiểm tra phân quyền, xác thực tham số tra cứu và giữ nguyên lỗi upstream Catalog. |
| [`LoyaltyPointsRepositoryTest.java`](../catalog-service/test/repositories/LoyaltyPointsRepositoryTest.java), [`CatalogControllerTest.java`](../catalog-service/test/controllers/CatalogControllerTest.java) | Kiểm tra biên 999/1.000/1.999/2.000 VND, idempotency, conflict, token service và chặn sửa số dư qua Customer API. |
| [`InvoiceLoyaltyPaymentTest.java`](../sales-service/test/services/InvoiceLoyaltyPaymentTest.java), [`SalesReturnLoyaltyTest.java`](../sales-service/test/services/SalesReturnLoyaltyTest.java), [`SalesBranchControllerTest.java`](../sales-service/test/controllers/SalesBranchControllerTest.java) | Kiểm tra xác nhận thanh toán, điều kiện PAID + COMPLETED, hủy hóa đơn tạo reversal outbox, duyệt trả đã thanh toán tạo reversal event và chặn hủy phiếu trả đã duyệt. |
| [`PrescriptionSalePolicyTest.java`](../sales-service/test/services/PrescriptionSalePolicyTest.java) | Kiểm tra thuốc kê đơn/kiểm soát bị từ chối khi thiếu dữ liệu, và chấp nhận đơn đầy đủ, đúng bệnh nhân. |
| [`SalesBranchControllerTest.java`](../sales-service/test/controllers/SalesBranchControllerTest.java) | Kiểm tra endpoint hoàn tất từ chối phương thức thanh toán không hợp lệ. |
| [`JupiterTestsTest.java`](../sales-service/test/suites/JupiterTestsTest.java) | Bổ sung package `services` vào bộ khám phá JUnit 5. |

**Kết quả xác minh gần nhất:** `catalog-service`: `sbt test` — 38 test thành công, 0 thất bại; `sales-service`: `sbt test` — 34 test thành công, 0 thất bại; `api-gateway`: lần kiểm tra BE-84 trước đó — 3 test thành công, 0 thất bại. BE-82 đã có unit/controller coverage, nhưng chưa chạy E2E với SQL Server/Consul.

## Việc cần làm trước khi chạy với database hiện có

1. Chạy [`07_sales_invoice_promotion_migration.sql`](database/07_sales_invoice_promotion_migration.sql) và sau đó [`08_loyalty_points_migration.sql`](database/08_loyalty_points_migration.sql) một lần.
2. Cấu hình `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`.
3. Đặt cùng một secret riêng tư `SALES_CATALOG_LOYALTY_TOKEN` trong Sales và Catalog; không commit giá trị secret.
4. Nếu máy chạy không có font Unicode ở các đường dẫn mặc định, cấu hình `SALES_INVOICE_PDF_FONT_PATH`.

Trong phiên làm việc này, service đã khởi động nhưng không thể xác minh API cần DB end-to-end vì chưa có `DATABASE_URL`.

## BE-82 vận hành và phạm vi xác minh

- Điểm chỉ được cộng khi hóa đơn đã `PAID` và `COMPLETED`, số tiền đã xác nhận bằng tổng cuối sau khuyến mãi; `CASH` tự nó không xác nhận đã thu tiền. Outbox bảo đảm retry và giữ thứ tự event theo hóa đơn; event `EARN`, `RETURN`, `CANCEL` dùng ID ổn định để Catalog xử lý idempotent.
- Trả một phần đảo điểm khi tổng tiền hoàn lũy kế vượt các ngưỡng 1.000 VND; trả nhiều lần không làm trừ trùng. Hủy hóa đơn đảo phần điểm còn lại. Chỉ phiếu `DRAFT` có thể bị hủy/xóa; phiếu đã duyệt không thể bị sửa hoặc hủy sau khi đã phát reversal.
- Lỗi Catalog 4xx không retry mù: outbox được đánh dấu `FAILED`, chặn event tiếp theo của hóa đơn và cần xử lý vận hành. Lỗi tạm thời được retry với exponential backoff.
- Cần chạy [`08_loyalty_points_migration.sql`](database/08_loyalty_points_migration.sql) trước deploy và cấu hình cùng secret service-to-service trong Sales/Catalog. Chưa xác minh E2E với SQL Server/Consul thật; test repository dùng H2 và kiểm thử nghiệp vụ/service/controller.

## BE-98 và BE-105 đã bổ sung sau

- BE-98: Report Service cung cấp `GET /api/v1/reports/drug-sales?from=YYYY-MM-DD&to=YYYY-MM-DD&branchId=&sort=fast|slow&limit=` để thống kê thuốc bán chạy/bán chậm.
- BE-105: Report Service cung cấp `GET /api/v1/reports/prescription-journal?from=YYYY-MM-DD&to=YYYY-MM-DD&branchId=&limit=` để theo dõi đơn thuốc và số lượng thuốc kê đơn/kiểm soát đã bán.
- Hai endpoint có thể truy cập qua API Gateway bằng `/api/reports/drug-sales` và `/api/reports/prescription-journal`.

## Phạm vi được xác nhận

- Không thêm `BranchId` vào `sales.Prescriptions` và không tạo migration chi nhánh cho Prescription, theo lựa chọn của người dùng.
- Không thêm trường chẩn đoán riêng; BE-76 dùng các trường Prescription hiện có.
- BE-84 đã được triển khai và kiểm thử ở mức unit/controller; chưa xác minh end-to-end qua Catalog/Consul/DB thật. BE-82 có unit/repository/controller coverage cho earn, retry, return reversal và cancellation reversal; chưa xác minh end-to-end với SQL Server/Consul. Các thay đổi của nhánh hiện tại chưa được commit hoặc push.
