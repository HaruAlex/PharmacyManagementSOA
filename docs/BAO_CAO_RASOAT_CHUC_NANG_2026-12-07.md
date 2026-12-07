# Báo cáo rà soát chức năng Pharmacy Management SOA

**Ngày rà soát:** 2026-12-07  
**Phạm vi:** Các mã BE được liệt kê trong yêu cầu; bảy backend service, API Gateway, Consul, frontend, tài liệu và các script chạy hệ thống.  
**Kết luận hiện tại:** Các lỗi build/test ban đầu đã được sửa; test cả bảy backend được ghi nhận đạt. Consul local, Auth health/login và nạp seed SQL đã được kiểm chứng riêng. Dự án vẫn chưa hoàn thành vì còn API thiếu, một số repository in-memory và chưa có bằng chứng tích hợp end-to-end toàn hệ thống qua Gateway.

## Cập nhật sau xử lý lỗi — 2026-12-07

Các lỗi build/test và lỗi parser được ghi nhận trong lần rà soát ban đầu đã được sửa. Kết quả dưới đây là kết quả kiểm thử lại và thay thế trạng thái lỗi ban đầu trong phần bằng chứng tương ứng; các thiếu hụt chức năng và giới hạn runtime khác trong báo cáo vẫn còn hiệu lực.

## Cập nhật Consul/Auth và kiểm thử Inventory — 2026-12-07

- Nguyên nhân Consul trước đó không hoạt động: `consul.exe` đã cài nhưng agent chưa được khởi động; chạy Auth riêng bằng `sbt run` không tự bật Consul.
- Bổ sung `-ConsulOnly` và `-Stop -StopPort 8500` cho `scripts/run-local.ps1`; đã kiểm tra cú pháp, khởi động lặp, dừng và khởi động lại. Consul hiện có leader tại `127.0.0.1:8300`; UI trả HTTP 200.
- Sau khi Consul sẵn sàng, Auth đăng ký ở trạng thái `passing`, `/health` trả HTTP 200 và đăng nhập `admin.demo` thành công. Tiến trình Auth chỉ chạy tạm để kiểm chứng rồi đã dừng; Consul vẫn chạy.
- Chạy lại `inventory-service: sbt -batch test`: **120/120 đạt**. Con số này thay thế các số đếm Inventory khác nhau được ghi ở các snapshot kiểm thử cũ bên dưới.
- Database hiện có các bảng Inventory/Sales, gồm `ExpiryAlerts`, `Disposals` và `DisposalDetails`; đã chạy seed dữ liệu dev/test. Chưa xác minh toàn bộ CRUD nghiệp vụ trên SQL Server, các service khác hoặc luồng end-to-end qua Gateway.

## Cập nhật triển khai BE-36 và BE-74

- BE-36 có repository JDBC cho cảnh báo cận date/ngưỡng cảnh báo; BE-74 có API lập/tra cứu phiếu hủy, giới hạn AD/WH + branch, audit, và transaction JDBC ghi phiếu, chi tiết, thẻ kho rồi trừ tồn.
- Inventory `sbt -batch test`: **120/120 đạt**; Gateway `sbt -batch test`: **3/3 đạt**. Gateway route/role policy đã cấu hình và kiểm thử trong suite.
- Đã gộp schema BE-36 và BE-74 vào `docs/database/00_import_schema.sql`, đồng thời cập nhật script so sánh. Các bảng tương ứng hiện có trong SQL Server; **chưa kiểm chứng CRUD/API và transaction của hai BE trên database thật**.
- BE-74 hiện nhận số lượng nguyên; nếu `QuantityBase` đang có phần lẻ thì API từ chối thay vì làm tròn. Phiếu mới được ghi trạng thái `APPROVED` ngay trong transaction; không có bước duyệt riêng.

| Phạm vi | Sửa đổi | Kết quả xác minh |
|---|---|---|
| Gateway | Bỏ rule báo cáo trùng; cấu hình quyền riêng cho doanh thu (`AD`, `SP`) và lợi nhuận (`AD`), giữ quyền đọc báo cáo tổng quát (`AD`, `WH`, `SP`). | `sbt -batch test`: 3/3 đạt. Không đổi endpoint hay schema. |
| Inventory | Truyền `branchId` và `createdBy` từ request vào luồng tạo adjustment; bật `SalesReturnModule` để Guice tìm thấy binding repository BE-75. | `sbt -batch test`: 120/120 đạt khi chạy lại ngày 2026-12-07. Binding BE-75 hiện vẫn dùng repository in-memory, chưa giải quyết lưu trữ bền vững. |
| Sales | Hoàn thiện phần cuối `SalesReturnService`: kiểm tra hóa đơn `COMPLETED` trong branch scope, nạp chi tiết, đếm phiếu theo hóa đơn và chỉ xóa phiếu `DRAFT`; cập nhật test theo constructor hiện hành. | `sbt -batch test`: 34/34 đạt. Không đổi route hoặc schema. |
| Report | Hoàn thiện kiểu dữ liệu, truy vấn doanh thu/lợi nhuận, map kết quả JDBC, kiểm tra branch scope/ngày/limit và hoàn tất controller/repository bị cắt dở. Chỉ đưa lợi nhuận ra báo cáo khi phân bổ giá vốn cho tất cả dòng hóa đơn đầy đủ. | `sbt -batch test`: 27/27 đạt. Không đổi route hay schema; truy vấn chưa được xác minh trên SQL Server thật. |
| Script Windows | Thêm UTF-8 BOM để Windows PowerShell 5.1 đọc đúng nội dung; sửa kiểm tra cổng để phân biệt listener đang chạy và cổng trống. | `Parser::ParseFile` báo 0 lỗi; kiểm thử cổng tạm xác nhận cổng bận/trống lần lượt trả `False`/`True`. |
| Toàn bộ bảy backend | Chạy tuần tự `sbt -batch test` sau sửa đổi. | Gateway 3/3, Auth 83/83 (đã ghi nhận), Catalog 38/38, Inventory 120/120 (chạy lại), Purchase 11/11, Sales 34/34, Report 27/27 — tất cả lệnh exit code 0 theo bằng chứng hiện có. |

Ở snapshot kiểm thử nêu trên, toàn bộ SOA chưa được khởi động: Consul/backend chưa được xác nhận runtime và SQL Server mới được kiểm tra TCP. Cập nhật runtime mới hơn ở phần trước đã xác nhận Consul, Auth và seed SQL riêng lẻ; các backend còn lại, API qua Gateway và luồng nghiệp vụ end-to-end vẫn chưa được kiểm chứng. Frontend vẫn chưa có test thực chất; các BE/API còn thiếu trong bảng bên dưới chưa được bổ sung trong lượt sửa này.

## 1. Tóm tắt kết quả tại lần rà soát ban đầu

- Đã chạy `sbt -batch test` riêng trong cả bảy service:
  - **Đạt:** Auth, Catalog, Purchase.
  - **Không đạt:** API Gateway, Inventory, Sales, Report.
- Auth có **83/83 test thành công**.
- Gateway có **2/3 test thành công**; test còn lại phát hiện cấu hình vai trò báo cáo không thống nhất.
- Frontend trả HTTP 200 cho `/`, `/health`, `/api-config`; tiến trình đã được dừng sau kiểm tra.
- `npm test` trả mã 0 nhưng chỉ in `No tests yet`; hiện không có kiểm thử frontend thực sự.
- SQL Server mở TCP tại `127.0.0.1:1433`, nhưng chưa xác thực đăng nhập, schema hay truy vấn nghiệp vụ.
- Consul `127.0.0.1:8500` và các backend `9000–9006` không phản hồi trong lần rà soát. Vì vậy không thể kiểm chứng API end-to-end.
- `scripts/start-all.ps1` có **8 lỗi cú pháp PowerShell** khi phân tích tĩnh.
- Docker không được cài đặt trong môi trường rà soát.

## 2. Trạng thái hiện tại theo mã BE

Quy ước:

- **Đã có mã / test đạt:** route và xử lý liên quan có trong mã; test module đạt. Không đồng nghĩa đã kiểm thử bằng SQL Server/Consul thật.
- **Có mã, chưa xác minh:** tìm thấy phần triển khai nhưng build/test/runtime hiện không chứng minh được hoạt động.
- **Chưa hoàn thành:** chưa tìm thấy API route hoặc chức năng cần thiết trong phạm vi rà soát.

| Nhóm BE | Đánh giá | Bằng chứng và giới hạn |
|---|---|---|
| **BE-01–BE-08 — Auth nền tảng, SQL/repository, đăng nhập/JWT, khóa tài khoản, refresh/logout, CRUD tài khoản, Postman** | **Đã có mã / test đạt** | Auth có cấu trúc controller/service/repository, các API auth và quản lý tài khoản; bộ test đạt 83/83. Có Postman collection Auth. SQL Server đã được xác nhận bằng seed và đăng nhập demo; smoke test xác nhận login admin, chưa kiểm tra mọi API Auth. |
| **BE-48–BE-50, BE-52–BE-53 — Hồ sơ, đổi mật khẩu, gán role/branch, chọn branch, audit** | **Đã có mã / test đạt** | Các route profile, change-password, role-branches, current-branch và audit hiện có; Auth test đạt. Smoke runtime chỉ kiểm tra health/login cơ bản, chưa kiểm tra riêng các API profile, audit và branch. |
| **BE-51 — CRUD Role/Permission/RolePermission** | **Chưa hoàn thành đầy đủ** | Có list/create/read/update role/permission và API gán permissions cho role, nhưng `auth-service/conf/routes` không khai báo DELETE role hoặc DELETE permission. Phần CRUD vì vậy chưa đầy đủ theo yêu cầu. |
| **BE-09–BE-17, BE-54–BE-60 — Catalog, Excel, quy đổi đơn vị, giá, tồn tối thiểu và cấu hình** | **Đã có mã / test đạt** | Catalog test suite trả mã 0; routes cho CRUD, tìm kiếm, Excel import/export, conversion, pricing và config có trong `catalog-service/conf/routes`. Chưa kiểm tra thao tác CRUD trên SQL Server trong lần này. |
| **BE-61 — Tra cứu tồn thuốc tại chi nhánh khác** | **Có API, lệch service sở hữu** | Route tra cứu tồn nằm ở Inventory (`GET /api/v1/inventory/branches/:branchId/stock`), không phải Catalog. Cần xác nhận đây là phân công chủ ý; runtime hiện không chạy để kiểm chứng. |
| **BE-18–BE-26, BE-67 — Purchase, đơn/phiếu nhập, chi tiết, trạng thái, lô/hạn, trả NCC, thanh toán, tra cứu và duyệt** | **Đã có mã / test đạt** | Các route chính có trong `purchase-service/conf/routes`; `sbt test` trả mã 0. Chưa xác minh SQL Server hoặc chuỗi duyệt/nhập hàng qua Inventory. |
| **BE-62 — Gợi ý đặt hàng từ danh sách dưới tồn tối thiểu** | **Chưa tìm thấy triển khai** | Không tìm thấy endpoint hoặc logic gợi ý đặt hàng trong Purchase Service. |
| **BE-27–BE-35, BE-37, BE-68–BE-70, BE-72, BE-75 — Inventory, tồn/lô/ledger, chuyển/nhận, kiểm kê, cảnh báo, FEFO, yêu cầu bổ sung và hoàn tồn** | **Có mã / test đạt; runtime chưa xác minh** | Inventory đạt 120/120 test khi chạy lại. BE-35, adjustment và Sales return vẫn có repository in-memory, chưa chứng minh lưu bền vững qua khởi động lại. BE-75 đã có Guice binding nhưng repository vẫn in-memory. |
| **BE-34, BE-73 — Điều chỉnh tồn và ghi Stock Ledger** | **Đã sửa lỗi build / test đạt** | `createAdjustmentWithLedger()` truyền `branchId` và `createdBy` từ request vào hàm tạo phiếu. Inventory đạt 120/120 test khi chạy lại; repository mặc định còn in-memory. |
| **BE-36 — Cảnh báo thuốc cận date** | **Đã triển khai mã; chờ xác minh nghiệp vụ runtime** | Đã thêm route, giới hạn AD/WH và branch scope, repository JDBC theo `inventory.DrugLots`/`inventory.StockByLot`, cùng bảng cảnh báo/ngưỡng trong `docs/database/00_import_schema.sql`. Bảng hiện có trong SQL Server; endpoint/query nghiệp vụ chưa được xác minh. |
| **BE-71 — Duyệt yêu cầu và sinh phiếu chuyển kho** | **Chưa hoàn thành API** | Có method nghiệp vụ trong `StockTransferRequestService`, nhưng `StockTransferRequestController` không có handler duyệt và routes chỉ có create/list/get/reject. |
| **BE-74 — Phiếu hủy thuốc hết hạn/hư hỏng** | **Đã có API/JDBC; chờ xác minh nghiệp vụ runtime** | Đã thêm POST/GET, kiểm soát AD/WH + branch, audit, JDBC transaction ghi phiếu/chi tiết/StockLedger và trừ tồn; có test kiểm tra không cập nhật một phần khi phát hiện tồn stale. Bảng hiện có trong SQL Server; endpoint/transaction chưa được kiểm chứng. API hiện chỉ nhận số lượng nguyên. |
| **BE-38–BE-45, BE-76–BE-86 — Sales, hóa đơn, ca, thanh toán, tích hợp Inventory, kê đơn, trả/hủy, PDF, loyalty, promotion, snapshot và bù trừ** | **Một số luồng có mã/test; runtime chưa xác minh** | Sales đạt 34/34 test sau khi hoàn thiện `SalesReturnService`, gồm kiểm tra hóa đơn hoàn tất, branch scope, đếm và xóa phiếu DRAFT. Tuy nhiên hai phương thức FEFO được `SalesPrescriptionController` gọi hiện ném `UnsupportedOperationException`, nên luồng bán theo đơn chưa hoàn chỉnh. BE-86 chưa được xác minh end-to-end với SQL Server/Consul. |
| **BE-46 — Postman luồng bán hàng** | **Chưa hoàn thành** | Không tìm thấy Postman collection Sales; collection hiện có trong repo là cho Auth. |
| **BE-47 — Tích hợp và báo cáo hoạt động các service** | **Chưa hoàn thành** | Có tài liệu audit/plan, nhưng `docs/INTEGRATION_PLAN.md` ghi cổng Giai đoạn 2 chưa đạt và Giai đoạn 3 tích hợp nghiệp vụ chưa bắt đầu. |
| **BE-87–BE-95 — Gateway, JWT/RBAC/branch, Consul, health, round-robin, request ID, error contract** | **Có mã / test đạt; runtime chưa xác minh** | Gateway đạt 3/3 test. Quyền doanh thu `AD/SP`, lợi nhuận `AD` và các báo cáo đọc tổng quát `AD/WH/SP` được tách thành rule cụ thể; chưa xác minh request runtime qua Consul. |
| **BE-96–BE-99, BE-102–BE-103, BE-105, BE-107–BE-108 — Báo cáo doanh thu/lợi nhuận, thuốc bán chạy, tồn, hết hạn, chuyển kho, sổ kê đơn, export và branch filter** | **Có route / test đạt; truy vấn thật chưa xác minh** | Report đạt 27/27 test; controller, SQL builder và mapper JDBC đã được hoàn thiện. Chưa xác minh truy vấn hoặc export trên SQL Server thật. |
| **BE-104 — So sánh hiệu quả chi nhánh** | **Chưa tìm thấy API** | Không tìm thấy route hoặc triển khai báo cáo so sánh chi nhánh. |
| **BE-106 — Dashboard tổng quan** | **Chưa tìm thấy API** | Không tìm thấy route hoặc endpoint dashboard trong Report Service. |

## 3. Lỗi và rủi ro ưu tiên tại lần rà soát ban đầu

### P0 — Chặn build/chạy service

1. **Inventory không biên dịch:** lời gọi sai số tham số tại [StockAdjustmentService.java](../inventory-service/app/services/StockAdjustmentService.java#L181). `createAdjustment()` yêu cầu request, branch ID và actor ID.
2. **Sales không biên dịch:** chuỗi chưa hoàn chỉnh ở cuối [SalesReturnService.java](../sales-service/app/services/SalesReturnService.java#L306).
3. **Report không biên dịch:** `List>` không hợp lệ trong [ReportController.java](../report-service/app/controllers/ReportController.java#L187) và [ReportRepository.java](../report-service/app/repositories/ReportRepository.java#L142); phần SQL kết thúc giữa chuỗi ở [ReportRepository.java](../report-service/app/repositories/ReportRepository.java#L227).

### P1 — Chức năng thiếu hoặc kết quả tích hợp không đáng tin cậy

1. **Gateway role rules cho báo cáo xung đột:** hai rule cùng prefix nằm ở [application.conf](../api-gateway/conf/application.conf#L163) và [application.conf](../api-gateway/conf/application.conf#L171); kiểm thử kỳ vọng ở [GatewayRouteConfigTest.java](../api-gateway/test/services/GatewayRouteConfigTest.java#L71) không khớp kết quả rule được áp dụng.
2. **API Inventory còn thiếu:** BE-71 chưa có handler duyệt. BE-36 và BE-74 đã có route/JDBC nhưng cần áp dụng migration trước khi xác minh runtime. Routes hiện có cho BE-70 chỉ gồm create/list/get/reject tại [conf/routes](../inventory-service/conf/routes#L68).
3. **RBAC chưa đủ CRUD:** thiếu DELETE role/permission tại [auth-service/conf/routes](../auth-service/conf/routes#L40).
4. **BE-62, BE-104, BE-106 chưa tìm thấy triển khai**; BE-46 chưa có Postman collection Sales.
5. **Một số dữ liệu Inventory vẫn dùng in-memory repository**, gồm low-stock alert, stock adjustment và Sales return. BE-36/74 đã có repository JDBC nhưng chưa chạy migration/xác minh DB thật; các luồng in-memory không bền vững khi service khởi động lại.
6. **Đọc yêu cầu chuyển kho theo ID chưa giới hạn branch ở đường gọi:** controller xác thực branch header nhưng gọi `getRequestById(id)` không truyền branch scope tại [StockTransferRequestController.java](../inventory-service/app/controllers/StockTransferRequestController.java#L116). Cần bổ sung kiểm tra quyền chi nhánh trước khi phát hành.
7. **Rủi ro phân quyền đơn thuốc đã được ghi nhận trước đó:** truy vấn theo ID tại [PrescriptionRepository.java](../sales-service/app/repositories/PrescriptionRepository.java#L40) chỉ lọc theo `PrescriptionId`; `docs/INTEGRATION_PLAN.md` cũng ghi nhận chưa xử lý/kiểm chứng truy cập chéo chi nhánh cho SP.
8. **Script khởi động toàn bộ không chạy được:** `scripts/start-all.ps1` phát hiện 8 lỗi cú pháp PowerShell; các vị trí đầu tiên gồm dòng 209, 214, 225, 268 và 329–331.

## 4. Bằng chứng chạy và môi trường tại lần rà soát ban đầu

| Hạng mục | Kết quả |
|---|---|
| `api-gateway` — `sbt -batch test` | **FAIL, exit 1** — 3 test được phát hiện, 2 pass/1 fail; lỗi role policy báo cáo. |
| `auth-service` — `sbt -batch test` | **PASS, exit 0** — 83/83 test thành công. |
| `catalog-service` — `sbt -batch test` | **PASS, exit 0**. |
| `inventory-service` — `sbt -batch test` | **FAIL, exit 1** — lỗi compile trong `StockAdjustmentService`. |
| `purchase-service` — `sbt -batch test` | **PASS, exit 0**. |
| `sales-service` — `sbt -batch test` | **FAIL, exit 1** — lỗi compile trong `SalesReturnService`. |
| `report-service` — `sbt -batch test` | **FAIL, exit 1** — lỗi compile trong `ReportController` và `ReportRepository`. |
| Frontend — `npm test` | **Exit 0 nhưng không có test**; script chỉ in `No tests yet`. |
| Frontend — chạy `node index.js` | `/`, `/health`, `/api-config` đều trả **HTTP 200**; tiến trình được dừng sau kiểm tra. |
| SQL Server | TCP `127.0.0.1:1433` **kết nối được**; chưa xác thực database/schema/CRUD. |
| Consul | `127.0.0.1:8500` **không phản hồi**. |
| Backend | Cổng `9000–9006` **không phản hồi**; không thể chạy smoke/E2E qua Gateway. |
| Docker | Không có lệnh `docker` trong môi trường. |

Không chạy thao tác ghi dữ liệu nghiệp vụ hoặc migration. Việc khởi động Auth service bị bỏ qua vì cấu hình phát triển có thể seed tài khoản vào DB; chưa có bằng chứng về DB đích/backup để cho phép thao tác đó. Không sửa mã nguồn trong lần rà soát này.

## 5. Đề xuất thứ tự xử lý

1. Khôi phục build trước: sửa lỗi compile ở Inventory, Sales, Report; chạy lại test cả ba module.
2. Chốt role policy cho báo cáo, bỏ rule Gateway trùng và làm cho test/ý định phân quyền thống nhất.
3. Hoàn thiện BE-71; triển khai BE-62, BE-104, BE-106; hoàn thiện RBAC DELETE và Postman Sales. BE-36 và BE-74 đã có code nhưng còn chờ migration/runtime.
4. Thay in-memory repository bằng lưu trữ bền vững cho các nghiệp vụ cần giữ dữ liệu sau restart.
5. Sửa giới hạn branch cho truy vấn theo ID, đặc biệt prescription và stock transfer request.
6. Sửa `scripts/start-all.ps1`, khởi động Consul + SQL Server + backend bằng cấu hình đã xác nhận; chạy test qua Gateway cho login, nhập hàng, FEFO/bán hàng, chuyển kho, trả/hủy và báo cáo.
7. Sau cùng cập nhật `docs/INTEGRATION_REPORT.md` bằng bằng chứng mới và chỉ đánh dấu BE hoàn tất khi có kết quả runtime phù hợp, không chỉ có route hoặc unit test.

## 6. Giới hạn rà soát

Đây là snapshot của mã nguồn và môi trường ngày 2026-12-07. Các kết luận “chưa tìm thấy” dựa trên routes/code được rà soát; cần xác nhận với chủ sản phẩm trước khi thay đổi phạm vi. Các test pass ở Auth/Catalog/Purchase không chứng minh tích hợp thật với SQL Server/Consul; các chức năng thuộc module không biên dịch được chưa được kiểm thử runtime.
