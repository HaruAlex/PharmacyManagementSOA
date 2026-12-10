# Danh mục nghiệp vụ và chức năng hiện có

**Ngày rà soát:** 2026-12-10
**Phạm vi:** Chức năng hiện diện trong mã nguồn và route hiện tại của PharmacyManagementSOA; không phải đặc tả mục tiêu hay xác nhận đã nghiệm thu production.

Tài liệu này mô tả hệ thống **đang có gì**, theo từng service và quy trình nghiệp vụ. Các tài liệu [Business-Rules-v1.1-proposal.md](./Business-Rules-v1.1-proposal.md) và [API-Contract-v1.1-proposal.md](./API-Contract-v1.1-proposal.md) mô tả hướng thiết kế đề xuất; không dùng chúng để suy ra chức năng đã được triển khai.

## 1. Cách đọc và trạng thái triển khai

- **Có xử lý nghiệp vụ:** route có controller/service thực hiện kiểm tra hoặc thay đổi nghiệp vụ.
- **Có route, giới hạn persistence:** endpoint hoạt động theo code nhưng repository đang giữ dữ liệu trong bộ nhớ; khởi động lại hoặc chạy nhiều instance có thể làm mất/không đồng nhất dữ liệu.
- **Tích hợp liên service:** chức năng gọi service khác qua HTTP hoặc ghi dữ liệu liên service trực tiếp. Cần phân biệt API đã gọi được với ranh giới ownership đúng.
- **Chưa xác nhận runtime:** tài liệu được tổng hợp từ source, routes và binding; chưa chạy E2E cho các luồng trong tài liệu này.

Nguồn xác định endpoint hiện trạng là các route service: [Auth](../../auth-service/conf/routes), [Catalog](../../catalog-service/conf/routes), [Inventory](../../inventory-service/conf/routes), [Purchase](../../purchase-service/conf/routes), [Sales](../../sales-service/conf/routes), [Report](../../report-service/conf/routes), [Gateway](../../api-gateway/conf/routes). Danh mục API cũ có thể không phản ánh các route mới nhất.

## 2. Bản đồ service và dữ liệu nghiệp vụ

| Service | Chức năng chính hiện có |
|---|---|
| API Gateway | Điểm vào HTTP, định tuyến tới service, xác thực JWT/role ở edge, health và metrics. |
| Auth | Tài khoản, đăng nhập/phiên, profile, role/permission, phạm vi chi nhánh, audit. |
| Catalog | Thuốc và danh mục tham chiếu, chi nhánh, khách hàng, nhà cung cấp, giá, ngưỡng tồn tối thiểu, cấu hình hệ thống. |
| Inventory | Tra cứu tồn theo lô, ledger, xuất/nhận chuyển kho, FEFO cho bán hàng, kiểm kê, điều chỉnh, cảnh báo, hủy và hoàn tồn. |
| Purchase | Đơn đặt hàng, phiếu nhập, trả nhà cung cấp, thanh toán và công nợ. |
| Sales | Ca bán hàng, hóa đơn và dòng hàng, đơn thuốc, trả hàng, tra cứu thuốc và báo cáo doanh thu/lợi nhuận. |
| Report | Báo cáo doanh thu/lợi nhuận, dashboard, so sánh chi nhánh, thuốc bán, sổ đơn thuốc, tồn kho, hạn dùng và chuyển kho. |
| Frontend | Trang demo/kiểm thử hạ tầng và API; không phải giao diện nghiệp vụ đầy đủ để thực hiện các luồng bán/nhập/kho. |

Các vai trò thấy trong cấu hình hiện tại gồm `AD` (quản trị), `WH` (nhân viên kho) và `SP` (nhân viên bán hàng). Quyền thực tế còn do Gateway và kiểm tra trong từng service quyết định; không nên hiểu bảng vai trò là ma trận phân quyền hoàn chỉnh.

## 3. API Gateway và frontend

### 3.1 Gateway

- Chuyển tiếp request theo nhóm Auth, Catalog, Purchase, Inventory, Sales và Report; cấu hình service name và upstream prefix tại [application.conf](../../api-gateway/conf/application.conf).
- Resolve service qua Consul; hỗ trợ timeout, số lần thử lại và các module resilience như circuit breaker/bulkhead.
- Xác minh JWT và áp dụng một số role rule theo path prefix. Login và refresh là các route public được khai báo rõ.
- Có endpoint `GET /health`, `GET /healthz`, `GET /metrics`; health có thể cung cấp trạng thái gateway/service tùy nội dung controller.
- Có cơ chế cache response idempotency tại Gateway, nhưng binding hiện dùng `InMemoryIdempotencyCache`; đây không phải kho idempotency bền vững dùng chung giữa nhiều instance.
- Các rule route/role hiện tại là cấu hình vận hành, không thay thế authorization và branch-scope validation trong service đích.

### 3.2 Frontend demo

`frontend/public/index.html` cung cấp trang giới thiệu/demo hạ tầng: kiểm tra health, xem trạng thái service, gọi GET API tùy endpoint, chạy thử load balancing, xem metrics và mở Consul UI. `frontend/server.js` phục vụ static assets, cung cấp `/health` và `/api/config`.

**Giới hạn:** frontend hiện khảo sát được là API test console, không có bộ màn hình nghiệp vụ hoàn chỉnh cho bán hàng, nhập hàng, quản lý kho hay báo cáo. Chức năng thật chủ yếu được cung cấp dưới dạng API.

## 4. Auth — tài khoản, đăng nhập và phân quyền

### 4.1 Quy trình đăng nhập và phiên

1. Người dùng gửi username/email và mật khẩu đến `POST /api/auth/login`.
2. Auth kiểm tra tài khoản, mật khẩu, trạng thái và rate limit; khi thành công trả access token cùng refresh token.
3. Client dùng access token gọi API; `POST /api/auth/refresh` xoay vòng refresh token và phát cặp token mới.
4. Người dùng có thể đăng xuất phiên hiện tại (`POST /api/auth/logout`) hoặc thu hồi các refresh session của chính mình (`POST /api/auth/logout-all`).
5. `GET /api/auth/validate` kiểm tra token; `GET /api/auth/me` trả danh tính hiện hành; `PUT /api/auth/current-branch` đổi chi nhánh đang chọn trong phạm vi được gán.

Token và phiên dùng ở đây là cách triển khai hiện hành; xem [README Auth](../../auth-service/README.md) để biết thời hạn và giới hạn cache/rate limiter.

### 4.2 Profile và mật khẩu

- `GET/PUT /api/auth/profile`: xem/cập nhật profile của caller.
- `PUT /api/auth/change-password`: đổi mật khẩu của caller; endpoint có rate limit theo cấu hình Auth.

### 4.3 Quản trị người dùng

Các endpoint `/api/users` cho phép tạo, liệt kê, xem và cập nhật người dùng; gán role/chi nhánh; khóa/mở khóa; kích hoạt; đặt lại mật khẩu; và xóa tài khoản. README yêu cầu quyền `AD` + `USER_MANAGE` cho nhóm quản trị này.

### 4.4 Role, permission và audit

- `/api/roles`: tạo, đọc, cập nhật, xóa role và đọc/cập nhật permissions của role.
- `/api/permissions`: tạo, đọc, cập nhật, xóa permission.
- `GET /api/audit-logs`: tìm kiếm audit log; `POST /internal/audit` nhận bản ghi audit nội bộ.
- Các thao tác quản trị role/permission/user có kiểm tra quyền quản trị trong controller/service.

**Trạng thái và giới hạn:** Auth có JWT, refresh rotation và kiểm tra trạng thái user; cache trạng thái/quyền và rate limit cục bộ từng instance theo README. Validate hiện tại là `/api/auth/validate`; chưa đồng nghĩa với validate tập trung theo hợp đồng v1.1.

## 5. Catalog — danh mục dùng chung

### 5.1 Thuốc

- Tìm kiếm/phân trang theo từ khóa, nhóm hoặc loại thuốc; xem chi tiết theo ID hoặc mã vạch.
- Tạo/cập nhật thuốc, cập nhật đơn vị quy đổi, ngừng kinh doanh thuốc.
- Kiểm tra mã thuốc/mã vạch trùng và tính hợp lệ của nhóm, nhà sản xuất, đơn vị tham chiếu.
- Import workbook và export danh mục thuốc qua Excel.
- Routes: `/api/v1/catalog/drugs`, `/by-barcode/:code`, `/:id`, `/:id/units`, `/import`, `/export`.

### 5.2 Nhóm thuốc, nhà sản xuất và đơn vị

- Nhóm thuốc có danh sách, nhóm gốc, nhóm con, chi tiết, tạo/cập nhật/xóa.
- Nhà sản xuất và đơn vị tính có CRUD.
- Đây là dữ liệu tham chiếu để tạo và kiểm tra thuốc.

### 5.3 Chi nhánh

- Liệt kê/tra cứu chi nhánh, tạo/cập nhật thông tin, đổi trạng thái `ACTIVE`/`INACTIVE`.
- `GET /api/v1/catalog/branches/transfer-targets` trả danh sách chi nhánh đang hoạt động có thể làm đích chuyển kho; WH/AD được phép theo controller.
- Dữ liệu chi nhánh được dùng để giới hạn nghiệp vụ theo branch.

### 5.4 Nhà cung cấp và khách hàng

- Nhà cung cấp có CRUD để dùng trong đơn đặt hàng, phiếu nhập và giao dịch với nhà cung cấp.
- Khách hàng có tìm kiếm, xem, tạo, cập nhật, xóa; Sales tra cứu khách hàng phục vụ hóa đơn và lịch sử bán.
- Catalog hiện có truy vấn Sales trong một số kiểm tra lịch sử khách hàng; xem [CustomerRepository.java](../../catalog-service/app/repositories/CustomerRepository.java).

### 5.5 Giá, `min-stock` và cấu hình

- `/api/v1/catalog/prices`: đọc giá và cập nhật giá thuốc.
- `/api/v1/catalog/min-stock`: đọc/cập nhật ngưỡng tồn tối thiểu theo thuốc và chi nhánh. Giá trị không âm; ghi yêu cầu AD theo controller.
- `/api/v1/catalog/config`: đọc/cập nhật cấu hình hệ thống; Gateway cấu hình route này cho AD.
- `min-stock` được quản lý ở Catalog, nhưng Inventory cũng còn endpoint threshold riêng; đồng bộ hai nơi chưa hoàn tất.

### 5.6 Tích điểm nội bộ

- `POST /internal/loyalty/earn` ghi nhận điểm phát sinh từ giao dịch bán.
- `POST /internal/loyalty/reverse` đảo điểm khi hoàn/hủy theo nghiệp vụ liên quan.
- Sales có outbox cho một phần luồng loyalty; endpoint nội bộ được bảo vệ bằng service token. Đây là tích hợp hiện hữu riêng cho loyalty, không đại diện cho outbox chung toàn hệ thống.

## 6. Inventory — tồn kho và vận hành kho

### 6.1 Tra cứu tồn và lô

- `GET /api/inventory/lots` tìm tồn theo lô; `GET /api/inventory/lots/:medicineId` tra theo thuốc.
- `GET /api/v1/inventory/branches/:branchId/stock` đọc tồn tổng hợp thuốc ở chi nhánh.
- `/api/drug-lots` liệt kê lô có phân trang/lọc theo thuốc, trạng thái hoặc blocked; `/:id` xem chi tiết; `PATCH /:id/status` khóa/bỏ khóa lô.
- `GET /api/v1/inventory/ledger` tra lịch sử biến động theo thuốc/lô/loại/khoảng thời gian, có phân trang/sắp xếp.

### 6.2 Bán hàng trừ tồn và hoàn tồn

- Sales gửi invoice ID, branch, người thực hiện và danh sách dòng hàng; Inventory phân bổ lô, trừ tồn theo FEFO và ghi ledger.
- Có API nội bộ để trừ (`POST /api/v1/inventory/internal/sales/deduct`) và hoàn tồn theo invoice (`.../restore/:invoiceId`); route khác cũng khai báo cho sales stock.
- Thao tác được tổ chức theo invoice để tránh trừ lặp trong một số trường hợp retry; Sales đánh dấu invoice đang xử lý/hoàn tất dựa trên kết quả Inventory.
- Khi hủy hóa đơn đã hoàn tất, Sales gọi Inventory để khôi phục tồn; không hủy thành công nếu Inventory không xác nhận.
- Các luồng vẫn là tích hợp phân tán; chi tiết trạng thái lỗi/khôi phục cần xem [InvoiceService.java](../../sales-service/app/services/InvoiceService.java) và [SalesStockRepository.java](../../inventory-service/app/repositories/SalesStockRepository.java).

### 6.3 Chuyển kho và nhận hàng

- Tạo phiếu chuyển giữa hai chi nhánh với các lô/số lượng; phải có hàng hóa, khác chi nhánh và số lượng dương.
- Khi xuất, Inventory trừ tồn nguồn, ghi ledger `TRANSFER_OUT`, tạo phiếu trạng thái `IN_TRANSIT`; tồn chi nhánh đích chỉ tăng khi nhận.
- Tra cứu danh sách/chi tiết phiếu chuyển theo chi nhánh, trạng thái và trang.
- `POST /api/v1/inventory/transfers/:id/receive` xác nhận số lượng thực nhận theo từng dòng. Không cho nhận vượt số xuất; nếu nhận thiếu thì cần lý do và trạng thái thành `RECEIVED_PARTIAL`; nhận đủ thành `RECEIVED`.
- Có thêm `/api/v1/inventory/transfer-requests`: tạo/list/get/yêu cầu bổ sung hàng, rồi approve/reject.
- **Giới hạn quan trọng:** `TransferReceiveRepository` hiện bind tới InMemory repository; không được xem số liệu nhận/chênh lệch là persistence bền vững.

### 6.4 Kiểm kê và điều chỉnh

- Stocktake: tạo phiếu (chọn lô hoặc lấy các lô tại chi nhánh), nhập số đếm thực tế, tính chênh lệch, hoàn tất để cập nhật tồn và ghi ledger. Không hoàn tất nếu còn dòng chưa đếm.
- Adjustment: tạo phiếu với số lượng điều chỉnh dương/âm và lý do, duyệt để cập nhật tồn/ledger, hoặc hủy khi còn pending. Không cho tồn sau điều chỉnh âm.
- **Giới hạn quan trọng:** `StocktakeRepository` và `StockAdjustmentRepository` hiện dùng InMemory implementations. Route và logic có tồn tại nhưng không đảm bảo lưu qua restart hay nhất quán giữa nhiều instance.

### 6.5 Cảnh báo tồn thấp

- Quét theo chi nhánh để mở/cập nhật cảnh báo khi `currentQuantity < minThreshold`.
- Mức độ phân loại gồm hết hàng, khẩn cấp và dưới ngưỡng; khi tồn đạt/vượt ngưỡng, cảnh báo đang mở tự chuyển đã xử lý.
- Có danh sách/chi tiết, chạy scan, cập nhật ngưỡng, resolve hoặc ignore cảnh báo.
- **Giới hạn quan trọng:** repository đang bind in-memory; Inventory threshold này tồn tại song song với Catalog `min-stock`.

### 6.6 Cảnh báo hạn dùng

- Quét các lô còn hàng có hạn trong warning window; cảnh báo mang ngày hết hạn, số ngày còn lại, số lượng, mức severity.
- Có list/get, scan, cập nhật warning window theo lô, resolve/ignore cảnh báo.
- Logic coi hạn đến ngày hiện tại là hết hạn cho severity; timezone nghiệp vụ chưa được chuẩn hóa rõ trong code.
- Interface mặc định trỏ tới JDBC repository; cần xác nhận cấu hình/runtime DB khi triển khai.

### 6.7 Hủy thuốc và hoàn hàng bán

- Disposal: lập/tra cứu phiếu hủy thuốc; nghiệp vụ ghi nhận lô, số lượng, lý do và biến động hủy trong Inventory.
- Sales return: internal endpoint nhận yêu cầu hoàn tồn theo invoice/return, ghi ledger và cung cấp tra cứu ledger theo reference.
- Disposal repository mặc định là JDBC. Sales return có repository JDBC/idempotency theo luồng riêng; cần E2E để xác nhận đồng bộ với trạng thái phiếu trả bên Sales.

## 7. Purchase — mua hàng và công nợ

### 7.1 Đơn đặt hàng

- Tạo đơn đặt hàng theo nhà cung cấp, chi nhánh, ngày, ghi chú và ít nhất một dòng thuốc/số lượng/giá dự kiến.
- Liệt kê/tìm đơn theo từ khóa, nhà cung cấp, trạng thái, phạm vi chi nhánh; xem đơn và chi tiết.
- Thêm/sửa/xóa dòng và sửa thông tin đơn khi `DRAFT`.
- Trạng thái đơn hỗ trợ các mốc `DRAFT`, `SUBMITTED`, `APPROVED`, `CANCELLED`; các chuyển hợp lệ được kiểm tra bởi service. Có hủy đơn draft.
- `GET /purchase-orders/recommendations/low-stock` đưa gợi ý đặt hàng theo tồn thấp của chi nhánh.

### 7.2 Phiếu nhập

- Tạo phiếu nhập độc lập hoặc gắn với đơn đặt hàng; nhà cung cấp phải khớp đơn nếu có liên kết.
- Phiếu phải có dòng hàng; dòng nhập có thông tin thuốc/lô/số lượng/giá và hạn dùng.
- Xem/tìm theo ngày, nhà cung cấp, trạng thái; sửa phiếu và dòng khi `DRAFT`.
- Chuyển trạng thái sang `SUBMITTED`, `APPROVED` hoặc `CANCELLED`; trước submit/approve phải có chi tiết và ngày hết hạn chưa qua.
- Khi approve, hiện tại Purchase ghi trực tiếp lô/tồn/ledger Inventory trong repository. Đây là luồng nghiệp vụ có code nhưng vi phạm ranh giới ownership mục tiêu và cần tách sang API/event Inventory.

### 7.3 Trả nhà cung cấp

- Tạo phiếu trả có nhà cung cấp, chi nhánh, lý do và các dòng lô/số lượng/giá.
- Kiểm tra lô tồn tại và thuộc đúng nhà cung cấp/chi nhánh.
- Tra cứu phiếu/dòng; xác nhận hoặc hủy phiếu. Hủy chỉ áp dụng phiếu draft.
- Khi xác nhận, repository cập nhật tồn/ledger Inventory trực tiếp; đây là một trường hợp ghi chéo cần xử lý cùng luồng nhận hàng.

### 7.4 Thanh toán và công nợ

- Ghi nhận khoản thanh toán theo nhà cung cấp, chi nhánh, người trả, số tiền dương và phương thức `CASH` hoặc `BANK_TRANSFER`.
- Từ chối thanh toán vượt công nợ còn lại.
- Tra cứu danh sách/chi tiết thanh toán và công nợ theo nhà cung cấp.
- Nghiệp vụ công nợ được tính từ dữ liệu Purchase và các giao dịch liên quan theo repository; chưa có kiểm thử đối soát với dữ liệu thực trong lần rà soát này.

## 8. Sales — bán hàng

### 8.1 Ca làm việc

- Mở ca với nhân viên, chi nhánh và tiền đầu ca; một nhân viên không được có hai ca đang mở cùng chi nhánh theo ràng buộc hiện tại.
- Xem ca hiện tại, chi tiết, lịch sử theo nhân viên, ca mở theo chi nhánh, ca theo ngày.
- Chốt ca bằng tiền mặt thực tế; hệ thống lưu thời gian đóng và tính chênh lệch so với tiền mở ca.

### 8.2 Tra cứu thuốc

- Sales cung cấp facade tìm thuốc, tra barcode và lấy chi tiết thuốc thông qua Catalog client.
- Mục đích là để màn hình bán hàng tra cứu thông tin thuốc mà không cần gọi trực tiếp Catalog từ client.

### 8.3 Hóa đơn và dòng thuốc

1. Tạo hóa đơn ở trạng thái nháp; nhân viên có thể tìm lại hóa đơn draft.
2. Thêm/sửa/xóa dòng hàng; xem dòng, các lô đã phân bổ, tổng tiền và số dòng.
3. Áp dụng/thay thế promotion cho hóa đơn nháp.
4. Hoàn tất invoice: kiểm tra dòng hàng và yêu cầu đơn thuốc, bắt đầu xử lý tồn; gọi Inventory để khấu trừ FEFO, lưu phân bổ lô và chuyển hóa đơn sang hoàn tất.
5. Xác nhận khoản thanh toán riêng sau khi hoàn tất hàng; phần tích điểm sử dụng Sales outbox.
6. Tra cứu hóa đơn theo ID/mã khách hàng/trạng thái/chi nhánh-ngày; xuất PDF.
7. Kiểm tra khả năng hủy/trả; hủy hóa đơn hoàn tất sẽ gọi Inventory hoàn tồn.

**Lưu ý nghiệp vụ:** trong code, hoàn tất hóa đơn và xác nhận đã thu tiền là hai thao tác riêng; hoàn tất không tự nó chứng minh đã thanh toán.

### 8.4 Đơn thuốc

- Tạo đơn thuốc với mã duy nhất, người kê, ngày, người tạo, chi nhánh và thông tin khách/ghi chú theo model.
- Tra cứu theo ID/mã/khách hàng/ngày, đếm theo khách hàng và xóa nếu nghiệp vụ cho phép.
- Đơn thuốc được dùng để xác nhận yêu cầu thuốc kê đơn khi hoàn tất invoice.
- Có branch scope ở repository cho một số thao tác đọc/ghi; cần test phân quyền cross-branch trong runtime.

### 8.5 Trả hàng khách

- Tạo phiếu trả gắn với hóa đơn gốc đã `COMPLETED`, đúng chi nhánh, có ít nhất một dòng.
- Tra cứu theo ID/mã/hóa đơn/người tạo; xem danh sách draft/count.
- Duyệt phiếu draft: kiểm tra hóa đơn và dòng, gọi Inventory để hoàn tồn; đồng thời đảo điểm loyalty ở Catalog theo luồng hiện tại.
- Có hủy/xóa phiếu; service ngăn duyệt lại sai trạng thái.
- Service mô tả tính tiền hoàn theo số lượng cơ sở và giá bán thực tế; khác tiền khi đổi hàng là một phần logic trả/đổi.

### 8.6 Doanh thu và lợi nhuận tại Sales

Sales vẫn cung cấp API truy vấn doanh thu/lợi nhuận: theo ngày, tuần, tháng, khoảng ngày, nhân viên, ca, margin, top users và daily snapshot. Ngoài ra có endpoint doanh thu hóa đơn theo ngày/chi nhánh.

Đây là các route đang có; Report Service cũng cung cấp nhóm báo cáo tương tự. Dữ liệu hai bên cần được đối chiếu trước khi xem một bên là nguồn thay thế hoàn toàn cho bên kia.

## 9. Report — báo cáo và thống kê

- **Drug sales:** tổng hợp thuốc bán trong khoảng ngày, có lọc chi nhánh, sắp xếp và giới hạn số kết quả.
- **Prescription journal:** sổ đơn thuốc theo kỳ, chi nhánh và giới hạn kết quả.
- **Revenue:** doanh thu trong khoảng ngày, nhóm theo ngày/kỳ và lọc chi nhánh/phương thức thanh toán.
- **Profit:** lợi nhuận theo thuốc/nhóm, dùng giá vốn snapshot tại thời điểm bán; Gateway giới hạn route profit cho AD.
- **Branch comparison:** so sánh hoạt động giữa các chi nhánh.
- **Dashboard:** tổng hợp số liệu phục vụ màn hình tổng quan theo kỳ/chi nhánh.
- **Export:** xuất report dạng Excel hoặc PDF tùy report/format được hỗ trợ.
- **Inventory report:** lọc theo chi nhánh, thuốc, từ khóa, khoảng ngày; có thể nhóm theo lô.
- **Expiry report:** lọc theo ngày tham chiếu, số ngày cận hạn, trạng thái, thuốc và chi nhánh.
- **Transfer report:** lọc theo ngày/trạng thái/thuốc/chi nhánh; hỗ trợ chỉ xem chênh lệch.

**Giới hạn quan trọng:** Inventory, Expiry và Transfer report hiện được bind tới InMemory repositories theo [ReportModule.java](../../report-service/app/modules/ReportModule.java). Một số báo cáo khác truy vấn trực tiếp schema nghiệp vụ thay vì dùng read model độc lập. Kết quả hiện tại không nên mặc định là dữ liệu production đã đầy đủ/chính xác.

## 10. Các chức năng dùng chung và vận hành

- Mỗi service khai báo health endpoint; Auth, Catalog, Inventory, Purchase, Sales và Report có `/health` cùng `/health/detailed`.
- Consul đăng ký/khám phá service và dùng health checks; hỗ trợ nhiều instance theo cấu hình triển khai.
- Gateway cung cấp health/metrics và định tuyến theo service prefix; frontend demo cho phép xem trạng thái các service và chạy thử cân bằng tải.
- Audit được ghi từ Auth và có internal audit endpoint cho các service tích hợp.
- Branch context được truyền qua request/header/token theo từng service; các API liên quan chi nhánh thường lọc hoặc kiểm tra quyền trước khi xử lý.
- Các tính năng của phiên bản API đề xuất như min-stock event feed/snapshot/epoch, Auth policyVersion, token exchange đầy đủ, pipeline restore fail-closed và báo cáo read model đồng bộ chưa được xác nhận là đã triển khai.

## 11. Những điểm cần lưu ý khi sử dụng danh mục

1. Có route/controller không đồng nghĩa chức năng đã được kiểm thử qua Gateway, SQL Server và Consul.
2. Các repository in-memory đã nêu đặc biệt ảnh hưởng đến Inventory stocktake, adjustment, low-stock, transfer receive và các báo cáo Inventory/Expiry/Transfer.
3. Purchase hiện sở hữu giao diện đơn nhập/trả/thanh toán nhưng còn thao tác trực tiếp dữ liệu Inventory khi nhận/trả hàng.
4. Gateway có policy theo path prefix; quyền service-to-service và branch scope cần được xác nhận ở từng controller.
5. Chưa thực hiện E2E, test RCSI, kiểm thử nhiều instance, phục hồi sau restart hoặc đối soát dữ liệu trong lúc viết tài liệu này.
6. Đây là inventory theo source/routes trong working tree tại ngày rà soát; thay đổi code sau ngày này có thể làm nội dung lệch hiện trạng.

## 12. Tệp nguồn tham chiếu chính

- Routes: [Auth](../../auth-service/conf/routes), [Catalog](../../catalog-service/conf/routes), [Inventory](../../inventory-service/conf/routes), [Purchase](../../purchase-service/conf/routes), [Sales](../../sales-service/conf/routes), [Report](../../report-service/conf/routes), [Gateway](../../api-gateway/conf/routes).
- Auth và role/config: [README Auth](../../auth-service/README.md), [Gateway application.conf](../../api-gateway/conf/application.conf).
- FEFO và hóa đơn: [InvoiceService.java](../../sales-service/app/services/InvoiceService.java), [SalesStockRepository.java](../../inventory-service/app/repositories/SalesStockRepository.java).
- Kiểm kê/chuyển nhận: [StocktakeService.java](../../inventory-service/app/services/StocktakeService.java), [TransferReceiveService.java](../../inventory-service/app/services/TransferReceiveService.java).
- Báo cáo: [ReportModule.java](../../report-service/app/modules/ReportModule.java), [ReportRepository.java](../../report-service/app/repositories/ReportRepository.java).
- Đánh giá so với nghiệp vụ mục tiêu: [Business-Rules-v1.1-Code-Assessment.md](./Business-Rules-v1.1-Code-Assessment.md).
