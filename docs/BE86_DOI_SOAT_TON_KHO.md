# BE-86: Xử lý lỗi Sales–Inventory và đối soát tồn kho

## 1. Mục tiêu và luồng nghiệp vụ

Sales sở hữu trạng thái hóa đơn; Inventory sở hữu số lượng tồn và sổ giao dịch trừ/hoàn tồn. Sales tìm Inventory qua Consul, chỉ gọi API và không truy vấn/ghi trực tiếp database của Inventory.

- `POST /api/v1/inventory/internal/sales/deduct`: trừ tồn FEFO nguyên tử cho toàn hóa đơn.
- `POST /api/v1/inventory/internal/sales/restore/{invoiceId}`: hoàn tồn theo hóa đơn, idempotent (gọi lặp không hoàn thêm).
- Cả hai API chỉ chấp nhận token service-to-service dùng chung, được cấu hình riêng ở Sales và Inventory. Đây là route nội bộ, không công khai qua Gateway.
- Toàn bộ dòng hàng trừ trong cùng transaction. Thiếu tồn ở một dòng sẽ rollback mọi dòng trước đó; hiện không tạo trạng thái trừ tồn một phần.
- Sổ tồn theo invoice là khóa idempotency. Retry trừ tồn trả allocation cũ, retry hoàn tồn không làm thay đổi tồn lần nữa.

Sales đổi invoice sang `PROCESSING` trước khi gọi Inventory. Lỗi nghiệp vụ xác định được (như thiếu tồn) hủy invoice. Timeout, mất kết nối hoặc kết quả chưa rõ giữ invoice `PROCESSING`; nhân viên không được thu tiền/gửi lại yêu cầu như một giao dịch mới. Nếu Inventory đã trừ nhưng Sales không lưu allocation/không hoàn tất được invoice, Sales ghi ý định `RESTORE`; worker thử hoàn tồn trước khi hủy. Worker giành quyền bằng cập nhật timestamp nguyên tử để các Sales instance không xử lý đồng thời một invoice. Loyalty BE-82 chỉ được enqueue khi invoice chuyển thành công từ `PROCESSING` sang `COMPLETED`.

## 2. Ghi chú code theo tệp

Ghi chú dưới đây bao gồm các tệp code, cấu hình, kiểm thử và migration được thêm/sửa cho BE-86. Tệp IDE/Bloop/Metals có sẵn và không liên quan đã được giữ nguyên, không phải thay đổi tính năng.

### Inventory Service

| Tệp | Tác dụng và ý nghĩa |
|---|---|
| `inventory-service/app/controllers/InternalSalesStockController.java` | API nội bộ Sales: xác thực bearer token bằng so sánh an toàn; kiểm tra JSON/ID/dòng thuốc; trả allocations hoặc lỗi có cấu trúc (`OUT_OF_STOCK`, conflict, lỗi giao dịch). |
| `inventory-service/app/models/OutOfStockException.java` | Ngoại lệ nghiệp vụ giữ `drugId` và số tồn khả dụng để API trả dữ liệu máy đọc được, không phải phân tích chuỗi thông báo. |
| `inventory-service/app/controllers/SalesStockController.java` | Luồng bán hàng JWT hiện hữu cũng trả mã lỗi `OUT_OF_STOCK`; chuyển `userId` thao tác xuống service/repository để ledger lưu người thực hiện. |
| `inventory-service/app/services/SalesStockService.java` | Kiểm tra ID, số lượng, dòng trùng trước DB; overload cũ vẫn hoạt động khi không truyền `userId` để giữ tương thích. |
| `inventory-service/app/repositories/SalesStockRepository.java` | Trừ/hoàn trong transaction; khóa theo invoice; phân bổ FEFO; cập nhật tồn và ghi ledger. Thiếu tồn gây rollback. Ledger giúp retry idempotent và phát hiện cùng invoice nhưng payload dòng/số lượng khác. |
| `inventory-service/conf/routes` | Đăng ký hai endpoint nội bộ, giữ nguyên routes bán hàng hiện hữu. |
| `inventory-service/conf/application.conf` | JWT filter bỏ qua JWT chỉ với đúng hai route nội bộ; controller vẫn bắt buộc service token. Nạp token từ môi trường. |
| `inventory-service/conf/application.prod.conf` | Nạp service token cho profile production, không lưu bí mật trong mã nguồn. |
| `inventory-service/test/controllers/InternalSalesStockControllerTest.java` | Xác nhận thiếu token bị chặn trước khi gọi service; thiếu tồn trả HTTP 409 và chi tiết `drugId`/số lượng khả dụng. |

### Sales Service

| Tệp | Tác dụng và ý nghĩa |
|---|---|
| `sales-service/app/clients/InventoryClient.java` | Tìm Inventory khỏe mạnh qua Consul; tạo payload invoice; gọi API nội bộ với service token, branch, request ID, timeout; chuyển lỗi HTTP/network/timeout thành exception có status. Client JWT cũ vẫn được giữ cho luồng chưa chuyển đổi. |
| `sales-service/app/controllers/SalesInvoiceController.java` | Chạy hoàn tất invoice trên executor để không chặn luồng nhận request khi chờ JDBC/HTTP. Trả `503` khi đang chờ đối soát; phân biệt trường hợp tồn đã được hoàn và invoice đã hủy. Upstream 5xx không bị coi là kết quả nghiệp vụ dứt khoát. |
| `sales-service/app/models/Invoice.java` | Thêm ý định thao tác Inventory (`DEDUCT`/`RESTORE`) và bộ đếm retry; giữ ý nghĩa `COMPLETED` là xử lý tồn xong, không đồng nghĩa đã thu tiền. |
| `sales-service/app/repositories/InvoiceRepository.java` | Đặt invoice vào `PROCESSING`, reset metadata retry, ghi lỗi/thời điểm; tìm invoice cũ; claim một lần đối soát bằng UPDATE có điều kiện; chỉ hoàn tất khi status còn `PROCESSING`. Loyalty outbox chỉ enqueue trong transaction khi trạng thái chuyển hoàn tất hợp lệ. |
| `sales-service/app/services/InvoiceService.java` | Điều phối trừ tồn; xác thực allocation trước khi ghi; phân loại lỗi xác định/lỗi chưa rõ; bù hoàn tồn nếu lưu allocation hoặc hoàn tất Sales thất bại sau khi Inventory đã trừ. Chỉ hủy sau khi Inventory xác nhận hoàn; retry theo `DEDUCT` hay `RESTORE`; hủy invoice hoàn tất cũng dùng service credential. |
| `sales-service/app/services/InventoryPendingException.java` | Biểu diễn hóa đơn cần đợi đối soát; giúp controller trả lỗi chờ thay vì cho người dùng gửi lại thanh toán. |
| `sales-service/app/services/InvoiceCompletionCancelledException.java` | Phân biệt hoàn tất thất bại nhưng tồn đã hoàn và invoice đã hủy, tránh phản hồi thành công sai. |
| `sales-service/app/services/InventoryReconciliationWorker.java` | Chạy lịch nền theo cấu hình, xử lý batch invoice cũ; kiểm tra cấu hình dương; dừng executor theo lifecycle Play để tránh poll DB sau shutdown. |
| `sales-service/app/modules/StartupModule.java` | Khởi tạo worker cùng Sales service để invoice pending được tự động đối soát. |
| `sales-service/conf/application.conf` | Cấu hình service name/prefix Inventory, token, timeout 1500 ms và chu kỳ/stale/max retry/batch cho local/dev. |
| `sales-service/conf/application.prod.conf` | Nạp service token từ môi trường production thay vì hard-code. |
| `sales-service/test/clients/InventoryClientTest.java` | Kiểm tra token, request ID, branch và actor trên request nội bộ; giữ kiểm thử client JWT cũ. |
| `sales-service/test/controllers/SalesBranchControllerTest.java` | Chờ action bất đồng bộ hoàn tất trước khi kiểm tra kết quả controller. |
| `sales-service/test/services/InvoiceLoyaltyPaymentTest.java` | Kiểm tra hủy invoice paid dùng API hoàn tồn nội bộ có service credential. |
| `sales-service/test/services/InvoiceInventoryWorkflowTest.java` | Kiểm tra Inventory unavailable để invoice pending; thiếu tồn để invoice cancelled; worker không gọi Inventory khi không claim được invoice. |

### Database, cấu hình chạy và tài liệu

| Tệp | Tác dụng và ý nghĩa |
|---|---|
| `docs/database/09_be86_inventory_reconciliation_migration.sql` | Thêm `InventoryOperation`, số lần/thời điểm/lỗi retry và filtered index cho invoice `PROCESSING`; kiểm tra trước khi thêm để chạy migration lặp không tạo trùng. |
| `.env.example` | Ghi tên biến token và mục đích cấu hình; chỉ chứa giá trị mẫu, không phải secret dùng thật. |
| `scripts/run-local.ps1` | Chặn khởi động nếu token BE-86 thiếu, ngắn hơn 32 byte hoặc trùng JWT/application/audit secret để phát hiện cấu hình sai sớm. |
| `docs/RUN_LOCAL.md` | Nêu biến môi trường token và liên kết hướng dẫn BE-86. |
| `docs/BE86_DOI_SOAT_TON_KHO.md` | Tài liệu này: mô tả luồng, mục đích từng tệp, migration, bảo mật, cấu hình, kiểm thử và giới hạn. |

## 3. Migration database

Chạy [`database/09_be86_inventory_reconciliation_migration.sql`](database/09_be86_inventory_reconciliation_migration.sql) trên database ứng dụng trước khi triển khai service đã sửa. Migration thêm cột ý định thao tác, số lần/thời điểm/lỗi retry và filtered index để tìm invoice cần đối soát. Hãy sao lưu hoặc thử trên môi trường không production trước; kiểm thử tự động không thực thi migration SQL Server.

Invoice `PROCESSING` đang tồn tại khi chạy migration nhận mặc định `InventoryOperation='DEDUCT'`. Worker sẽ gọi lại phép trừ idempotent để xác định kết quả. Chỉ đổi thủ công thành `RESTORE` sau khi đối chiếu ledger Inventory và xác nhận cần hoàn kho.

## 4. Cấu hình và bảo mật

Đặt cùng một secret riêng `SALES_INVENTORY_SERVICE_TOKEN` trong môi trường Sales và Inventory. Tạo secret ngẫu nhiên đủ mạnh, khác JWT/application/audit secret; không ghi giá trị thật vào `.env.example`, mã nguồn hoặc log. Sales tìm `inventory-service` qua Consul; timeout kết nối và đọc mặc định 1500 ms.

| Cấu hình Sales | Mặc định | Ý nghĩa |
|---|---:|---|
| `inventory.reconciliation.interval-seconds` | 15 | Khoảng thời gian giữa các lượt chạy worker |
| `inventory.reconciliation.stale-seconds` | 30 | Invoice phải cũ hơn ngưỡng này mới được claim xử lý lại |
| `inventory.reconciliation.max-attempts` | 12 | Giới hạn retry tự động; vượt ngưỡng cần người vận hành kiểm tra |
| `inventory.reconciliation.batch-size` | 25 | Số invoice tối đa lấy trong mỗi lượt |

Hai route nội bộ không nằm trong Gateway route công khai. JWT filter Inventory chỉ miễn JWT với đúng hai route; controller vẫn xác thực bearer token service. API hướng tới người dùng tiếp tục dùng JWT và phân quyền hiện hành.

## 5. Kiểm thử cục bộ với dữ liệu thật

Làm theo [`RUN_LOCAL.md`](RUN_LOCAL.md) để khởi động SQL Server, Consul, Inventory và Sales. Trước khi chạy, đặt token local ngẫu nhiên trong PowerShell:

```powershell
$env:SALES_INVENTORY_SERVICE_TOKEN = "<secret-ngau-nhien-local>"
```

Áp dụng migration, xác nhận hai service healthy trên Consul. Tạo invoice từ dữ liệu SQL Server local và bảo đảm chi nhánh có lô thuốc hợp lệ. Kiểm tra:

1. Hoàn tất invoice đủ tồn: status `COMPLETED`, allocation được lưu, kho chỉ giảm một lần.
2. Gửi lại yêu cầu hoàn tất: kho không bị trừ lần hai.
3. Yêu cầu vượt số tồn: invoice bị hủy, kho không đổi do transaction rollback.
4. Tắt Inventory/tạo timeout: Sales trả `503` với `INVENTORY_UNAVAILABLE`/`INVENTORY_PENDING`, invoice giữ `PROCESSING`, không yêu cầu thanh toán lại.
5. Bật Inventory trở lại: sau ngưỡng stale, worker đối soát và chỉ hoàn tất một lần.
6. Làm bước lưu allocation/hoàn tất Sales thất bại sau khi Inventory đã trừ: thao tác thành `RESTORE`, worker hoàn tồn trước khi hủy invoice.
7. Hủy invoice hoàn tất: Sales chỉ đổi trạng thái sau khi Inventory xác nhận hoàn tồn.
8. Token sai/thiếu: Inventory từ chối, không sửa tồn.

Kiểm thử tự động dùng mock HTTP/repository hoặc DB in-memory. Chúng không chứng minh khóa SQL Server, failover Consul hay giao tiếp liên service thực tế; trước khi phát hành vẫn cần chạy kiểm thử tích hợp local ở trên. Khi quá số retry, kiểm tra `InventoryLastError`, `InventoryAttemptCount` và ledger theo invoice; không gửi lại khoản thanh toán mù quáng hoặc sửa trực tiếp bảng tồn.

## 6. Kết quả kiểm thử

- Inventory: `cd inventory-service; sbt test` — 78 kiểm thử đạt, 0 lỗi.
- Sales: `cd sales-service; sbt test` — 34 kiểm thử đạt, 0 lỗi.
- `git diff --check` đạt; script `scripts/run-local.ps1` đã qua kiểm tra cú pháp PowerShell.
- Chưa chạy end-to-end trên SQL Server và Consul thật; cần thực hiện mục 5 trước khi phát hành.

## 7. Quy ước tài liệu cho toàn dự án

Tài liệu mới và phần tài liệu được cập nhật trong dự án phải viết bằng tiếng Việt. Mỗi thay đổi code cần ghi trong tài liệu liên quan: tệp/phạm vi đổi, mục đích, ý nghĩa nghiệp vụ/kỹ thuật, ảnh hưởng API/cấu hình/database, cách kiểm thử và giới hạn còn lại. Tên symbol, endpoint, trường dữ liệu, thông báo giao thức và lệnh chạy có thể giữ nguyên tiếng Anh để khớp mã nguồn; phần diễn giải phải bằng tiếng Việt.