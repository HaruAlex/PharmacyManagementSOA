# Đặc tả tính năng: Hoàn thiện BE-51, BE-62, BE-71, BE-104, BE-106, BE-46 và BE-47

**Ngày:** 2026-12-07  
**Nguồn:** `docs/BAO_CAO_RASOAT_CHUC_NANG_2026-12-07.md`, `docs/INTEGRATION_PLAN.md`, `yeu-cau-sprint1.md`, `docs/database/00_import_schema.sql`  
**Trạng thái:** Sẵn sàng làm kế hoạch; một số quyết định API/nghiệp vụ được liệt kê riêng và phải được xác nhận trước khi triển khai.

## 1. Phạm vi và mục tiêu

Hoàn thiện bảy đầu việc backend được nêu (RBAC, gợi ý đặt hàng, duyệt yêu cầu chuyển kho, Postman bán hàng, tích hợp/báo cáo, so sánh chi nhánh và dashboard), đồng thời xử lý các rủi ro có bằng chứng hiện tại:

- Hai hàm FEFO trong `sales-service/app/clients/InventoryClient.java` còn ném `UnsupportedOperationException`.
- Tra cứu yêu cầu chuyển kho theo ID chưa truyền branch scope.
- `PrescriptionRepository.findById` chỉ lọc `PrescriptionId`, trong khi đơn thuốc không có `BranchId` trong schema hiện tại.
- Low-stock alert, stock adjustment, sales return và FEFO của Inventory hiện có repository in-memory.
- BE-71 chưa có handler/route approve và luồng chưa được chứng minh là tạo phiếu chuyển kho.
- SQL Server đang dùng một database `PharmacyManagementSOA`, các service chia schema; không tự đổi database/schema hoặc chuẩn hóa ID.

Không bao gồm triển khai mã trong lượt tạo tài liệu này. Không thêm API contract, payload, KPI, quyền hay trạng thái mới nếu không có bằng chứng hoặc xác nhận. Không đổi nền tảng SQL Server/chia database.

## 2. Bằng chứng hiện hành và quyết định có thể suy ra

1. Auth hiện có list/create/read/update role và permission, cùng `GET/PUT /api/roles/:id/permissions`; chưa có DELETE role/permission trong `auth-service/conf/routes`. `yeu-cau-sprint1.md` quy định role dùng `IsActive` (không xóa vật lý), không vô hiệu hóa role còn user active; permission không xóa khi còn được gán. Schema `auth.Permissions` hiện không có `IsActive`.
2. Purchase hiện có routes cho purchase order/receipt/return/payment. Không có route hoặc logic gợi ý đặt hàng được tìm thấy. Bảng nguồn hiện có: `catalog.BranchDrugSettings.MinimumStock`, `inventory.DrugLots`, `inventory.StockByLot`.
3. Inventory hiện có routes create/list/get/reject cho transfer request; không có route approve. `StockTransferRequestService` có method `approveRequestAndCreateTransfer`, nhưng báo cáo rà soát xác nhận đường API/repository chưa hoàn tất việc tạo phiếu chuyển kho.
4. Schema đã có `inventory.StockTransfers`, `inventory.StockTransferDetails`, `inventory.StockLedger`; sử dụng các bảng đó không đồng nghĩa đã xác minh giao dịch BE-71.
5. Report hiện có doanh thu, lợi nhuận, doanh số thuốc, sổ kê đơn, tồn kho, hết hạn và chuyển kho. Các route cụ thể được liệt kê trong `report-service/conf/routes`; không tìm thấy route BE-104/BE-106.
6. Các bảng/cột có thể làm bằng chứng nguồn dữ liệu gồm `sales.Invoices` (BranchId, InvoiceDate, Status, TotalAmount), `sales.InvoiceDetails` (DrugId, QuantityBase, LineTotal), `sales.InvoiceDetailLots` (CostBaseAtSale, QuantityBase), `inventory.DrugLots` (BranchId, DrugId, ExpiryDate, UnitCostBase), `inventory.StockByLot` (QuantityBase), `purchase.PurchaseReceipts` (BranchId, ReceiptDate, Status, TotalAmount), `catalog.Branches` (BranchId, BranchName, IsActive) và `auth.Users` (UserId, FullName). `sales.vw_InvoiceRevenue` và `inventory.vw_CurrentStock` cũng có trong schema tổng hợp.
7. `sales.Prescriptions` không có `BranchId`; hiện có thể liên hệ hóa đơn qua `sales.Invoices.PrescriptionId` và `BranchId`, nhưng quy tắc sở hữu đơn thuốc chưa được đặc tả.

## 3. Tác nhân và kịch bản

### US1 — Quản trị RBAC (P1)

Là quản trị viên AD, tôi quản lý role, permission và tập permission của role theo chính sách hiện hành; thao tác nguy hiểm bị chặn theo quan hệ user/role/permission, và thay đổi quyền được audit.

**Given** role có người dùng đang hoạt động, **when** AD yêu cầu vô hiệu hóa role, **then** hệ thống từ chối theo quy tắc 409 đã nêu trong backlog; không xóa vật lý role.  
**Given** permission còn được gán cho role, **when** AD yêu cầu xóa permission, **then** hệ thống từ chối; nếu chưa được gán thì cho phép theo chính sách đã chốt.  
**Given** AD thay thế permission của role, **when** dữ liệu được lưu, **then** thay đổi là nguyên tử, role AD vẫn giữ quyền quản trị bắt buộc và thao tác được audit.

### US2 — Gợi ý đặt hàng (P1)

Là nhân viên có quyền ở chi nhánh, tôi xem danh sách thuốc có tồn thấp hơn ngưỡng tối thiểu của chính chi nhánh để có căn cứ lập đơn đặt hàng.

**Given** tồn khả dụng dưới ngưỡng tối thiểu đã cấu hình, **when** người dùng được phép yêu cầu gợi ý, **then** thuốc xuất hiện cùng số tồn và ngưỡng dùng để đối chiếu.  
**Given** tồn bằng hoặc trên ngưỡng, **when** danh sách được tạo, **then** thuốc không được đánh dấu là dưới ngưỡng.  
Gợi ý chỉ đọc và không tự tạo/duyệt purchase order.

### US3 — Duyệt yêu cầu bổ sung và tạo chuyển kho (P1)

Là người có quyền xử lý yêu cầu bổ sung, tôi duyệt yêu cầu hợp lệ và hệ thống tạo phiếu chuyển kho tương ứng; không tạo trùng hoặc duyệt lặp.

**Given** yêu cầu ở trạng thái có thể duyệt và đủ các dòng hàng, **when** duyệt thành công, **then** trạng thái yêu cầu và phiếu chuyển kho có quan hệ truy vết, phiếu có đúng chi nhánh nguồn/đích và dòng hàng yêu cầu.  
**Given** request đã được duyệt hoặc dữ liệu không hợp lệ, **when** gửi lặp/không hợp lệ, **then** không sinh phiếu thứ hai và không để cập nhật một phần.  
**Given** người dùng không có quyền trên chi nhánh của yêu cầu, **when** đọc/duyệt theo ID, **then** dữ liệu không bị lộ và thao tác bị từ chối.

### US4 — Truy cập theo chi nhánh (P1)

Là nhân viên WH/SP, tôi chỉ đọc đơn thuốc hoặc yêu cầu chuyển kho thuộc phạm vi chi nhánh được cấp; AD chỉ được mở rộng phạm vi theo chính sách branch hiện hành.

**Given** ID thuộc chi nhánh khác, **when** nhân viên SP/WH truy vấn theo ID, **then** không trả dữ liệu ngoài phạm vi.  
**Given** ID thuộc branch scope hợp lệ, **when** truy vấn, **then** dữ liệu vẫn đọc được.  
Với đơn thuốc không có `BranchId` riêng, quy tắc ánh xạ sang chi nhánh phải được xác nhận; không suy diễn từ `CreatedBy` nếu chưa được duyệt.

### US5 — Dữ liệu Inventory bền vững và FEFO (P1)

Là nhân viên nghiệp vụ, tôi cần dữ liệu cảnh báo tồn thấp, điều chỉnh, trả hàng và thao tác FEFO có hiệu lực trên cơ sở dữ liệu bền vững, không mất sau khi service khởi động lại.

**Given** nghiệp vụ được chấp nhận, **when** dữ liệu được ghi và service khởi động lại, **then** đọc lại được trạng thái đã commit và ledger/quan hệ liên quan nhất quán.  
**Given** không đủ tồn hoặc lỗi giữa transaction, **when** thao tác FEFO/điều chỉnh/trả hàng thất bại, **then** không có cập nhật một phần hoặc tồn âm.  
**Given** Sales gọi các hàm FEFO đơn thuốc, **when** đường tích hợp được cấu hình hợp lệ, **then** không còn ném `UnsupportedOperationException`; payload/route phải dùng contract đã có hoặc được phê duyệt trước.

### US6 — Báo cáo so sánh chi nhánh và dashboard (P1)

Là người dùng được cấp quyền báo cáo, tôi xem số liệu so sánh chi nhánh hoặc dashboard tổng quan trong phạm vi được phép; mọi chỉ số phải có nguồn dữ liệu và cách tính kiểm chứng được.

**Given** truy vấn báo cáo có khoảng thời gian và phạm vi chi nhánh hợp lệ, **when** dữ liệu được tổng hợp, **then** kết quả chỉ gồm bản ghi đạt trạng thái nghiệp vụ hợp lệ và thuộc phạm vi.  
**Given** có chỉ số hiển thị, **when** đối chiếu báo cáo, **then** tài liệu/kiểm thử chỉ ra bảng, cột, điều kiện trạng thái, khoảng thời gian, công thức và quy tắc branch scope.  
Danh sách KPI, cách xếp hạng “hiệu quả”, quyền xem so sánh liên chi nhánh, route/query/response chưa được xác nhận thì chưa chốt và không được giả định.

### US7 — Kiểm thử và bằng chứng tích hợp (P1)

Là người nghiệm thu, tôi chạy collection Postman và kiểm thử qua Gateway cho các luồng được xác nhận, rồi phân biệt rõ unit-test pass với kiểm chứng SQL Server/Consul/runtime.

**Given** collection Sales, **when** import vào Postman và cấu hình environment hợp lệ, **then** các request dùng route đã tồn tại hoặc route đã được phê duyệt, kiểm tra status/schema và không chứa secret thực.  
**Given** tích hợp được kiểm thử, **when** công bố kết quả, **then** nêu service/route/chi nhánh, kết quả và giới hạn; không đánh dấu hoàn tất chỉ từ unit test.

## 4. Yêu cầu chức năng

### REQ-001 — Hoàn thiện RBAC (BE-51)

**P1.** AD có thể hoàn tất vòng đời Role/Permission/RolePermission theo chính sách backlog. Role bị vô hiệu hóa mềm bằng `auth.Roles.IsActive`, không xóa vật lý; từ chối vô hiệu hóa role đang có user active. Permission chỉ được xóa khi không còn được gán. RoleCode/PermissionCode duy nhất; RoleCode bất biến sau tạo; thay permission là một giao dịch; role AD không mất quyền quản trị thiết yếu. Thay đổi RBAC được audit và cache/token invalidation thực hiện theo convention hiện có.

**Chấp nhận**
- Có phép thử dương/âm cho vô hiệu hóa role, xóa permission đang/không đang gán, trùng code, replace permission, bảo toàn quyền AD, quyền truy cập không phải AD và audit.
- API DELETE cụ thể và mã lỗi ngoài điều đã nêu trong backlog phải được chốt theo convention hiện hành trước triển khai; không xóa/vô hiệu hóa permission nếu chưa xác định semantics.

### REQ-002 — Gợi ý đặt hàng theo tồn tối thiểu (BE-62)

**P1.** Cung cấp gợi ý đọc-only cho thuốc có tồn chi nhánh nhỏ hơn `catalog.BranchDrugSettings.MinimumStock`, đối chiếu với tồn khả dụng từ `inventory.DrugLots` + `inventory.StockByLot`. Không tự tạo đơn mua, không tự chọn nhà cung cấp hoặc số lượng đặt nếu các quy tắc đó chưa được xác nhận.

**Chấp nhận**
- Với fixture có tồn dưới, bằng và trên ngưỡng, kết quả chỉ đánh dấu trường hợp dưới ngưỡng và trả đúng các giá trị nguồn đã thống nhất.
- Mọi truy vấn được branch-scope; thiếu cấu hình ngưỡng/tồn không được âm thầm coi là giá trị mặc định.
- Contract triển khai được chốt theo convention Purchase hiện có: `GET /purchase-orders/recommendations/low-stock` (qua Gateway: `GET /api/purchase/purchase-orders/recommendations/low-stock`), yêu cầu branch đã chọn qua `X-Branch-Id`/branch hiện hành trong token, phản hồi `success` + `data` gồm `branchId`, `drugId`, `drugName`, `availableQuantity`, `minimumStock`. Không phân trang vì kết quả được giới hạn trong một branch; không tính số lượng đề xuất đặt.
- Route kế thừa quyền `AD`/`WH` từ policy Gateway hiện hành cho Purchase. Tồn khả dụng chỉ tính lô không bị khóa, chưa hết hạn; thiếu cấu hình ngưỡng không tự tạo ngưỡng mặc định.

### REQ-003 — Duyệt yêu cầu và tạo phiếu chuyển kho (BE-71)

**P1.** Duyệt một yêu cầu bổ sung hợp lệ phải lưu phiếu chuyển kho và các dòng tương ứng trong `inventory.StockTransfers`/`inventory.StockTransferDetails`, liên kết bằng `inventory.StockTransferRequests.TransferId` để chống xử lý lặp và truy vết. Route nội bộ Inventory là `POST /api/v1/inventory/transfer-requests/:id/approve`; yêu cầu qua Gateway là `POST /api/inventory/transfer-requests/:id/approve`.

**Chấp nhận**
- Chỉ trạng thái nguồn được backlog cho phép mới duyệt; trạng thái yêu cầu/phiếu chuyển và các trường actor/chi nhánh nhất quán.
- Duyệt lặp không tạo phiếu thứ hai; lỗi ghi dữ liệu không để request đã duyệt mà thiếu phiếu hoặc ngược lại.
- Route chỉ cho approver thuộc chi nhánh nguồn; Gateway chỉ cho role `AD`/`WH`. Dòng chuyển được phân bổ theo FEFO từ lô còn hạn, không khóa và còn tồn khả dụng.
- Tạo phiếu, chi tiết và cập nhật request chạy trong cùng transaction SQL Server. Bảng request và chi tiết được khai báo trong `docs/database/00_import_schema.sql`.

### REQ-004 — Branch-scope khi truy vấn transfer request theo ID

**P1.** Bổ sung branch scope vào đường đi controller → service → repository cho `GET /api/v1/inventory/transfer-requests/:id`, không chỉ kiểm tra sự hiện diện của header. Cùng áp dụng branch authorization của convention Inventory cho thao tác duyệt.

**Chấp nhận**
- Được phép đọc trong branch scope trả dữ liệu.
- Yêu cầu thuộc branch khác không trả dữ liệu; dùng kết quả không phân biệt tồn tại/không tồn tại nếu đó là convention bảo vệ hiện có.
- Test chứng minh controller truyền scope và repository lọc cả chi nhánh yêu cầu lẫn chi nhánh nguồn/đích theo quy tắc đã xác nhận.

### REQ-005 — Branch-scope khi truy vấn prescription theo ID

**P1.** Không cho SP truy xuất prescription chỉ bằng `PrescriptionId` mà không áp branch authorization. Ràng buộc branch được kiểm tra ở repository/service, không chỉ ở UI hoặc controller.

**Chấp nhận**
- SP đọc được dữ liệu trong phạm vi được cấp và bị chặn với dữ liệu ngoài phạm vi.
- Kiểm tra đường đọc qua `InvoiceService`/`PrescriptionService` và các consumer khác; không được còn call path SP bỏ qua scope.
- Vì `sales.Prescriptions` không có `BranchId`, quy tắc quyền với prescription độc lập/chưa gắn invoice hoặc gắn hóa đơn nhiều chi nhánh cần xác nhận trước khi chốt query.

### REQ-006 — Persistence cho repository Inventory

**P1.** Thay các binding in-memory đã được xác định cho low-stock alert, stock adjustment, Sales return và FEFO bằng SQL Server persistence phù hợp convention repository JDBC hiện tại. FEFO sử dụng dữ liệu lô/tồn/ledger hiện có; adjustment và low-stock cần xác minh schema trước khi định nghĩa bảng/migration. Sales return phải nhất quán với `sales.SalesReturns`, `sales.SalesReturnDetails` và ledger liên quan.

**Chấp nhận**
- Test với SQL Server chứng minh write → read-back sau khi repository/service được dựng lại; unit tests không được coi là bằng chứng persistence.
- Giao dịch liên quan tồn và ledger nguyên tử, không âm tồn, không ghi ledger trùng khi retry nếu thao tác có idempotency contract.
- `docs/database/00_import_schema.sql` và `06_compare_schema_readonly.sql` phản ánh mọi schema change được duyệt; không chia database/schema mới.

### REQ-007 — Hoàn tất tích hợp FEFO Sales–Inventory

**P1.** Sales FEFO không gọi các hàm còn ném `UnsupportedOperationException`; luồng dùng Inventory service/route và payload đã chứng minh trong repo hoặc được phê duyệt, giữ branch/request/identity theo convention hiện hành.

**Chấp nhận**
- Phân bổ đúng nguyên tắc FEFO theo ngày hết hạn và tồn khả dụng; không bán hàng hết hạn/vượt tồn.
- Lỗi/timeout không để hóa đơn ở trạng thái không nhất quán; hoàn tồn/compensation chỉ triển khai theo contract hiện có hoặc được xác nhận.
- Unit/integration test cho success, không đủ tồn, lỗi downstream và idempotency; xác minh runtime qua Gateway/Consul/SQL Server trước khi kết luận E2E.

### REQ-008 — So sánh hiệu quả chi nhánh (BE-104)

**P1.** Bổ sung khả năng xem dữ liệu so sánh chi nhánh qua `GET /api/v1/reports/branch-comparison?from=YYYY-MM-DD&to=YYYY-MM-DD`. Chỉ AD được xem cross-branch; AD có thể truyền `branchId` để lọc một chi nhánh. Không phát sinh điểm/xếp hạng tổng hợp.

**Chấp nhận**
- Mỗi metric đã duyệt được truy vết tới bảng/cột trong schema hiện có; các ứng viên có bằng chứng gồm doanh thu/số hóa đơn từ `sales.Invoices` (COMPLETED), tồn từ `inventory.DrugLots` + `inventory.StockByLot`, và số liệu nhập từ `purchase.PurchaseReceipts`.
- Không tính lợi nhuận nếu thiếu phân bổ giá vốn đầy đủ; quy tắc này khớp cách Report hiện có kiểm tra giá vốn.
- So sánh cross-branch chỉ trả đúng danh sách chi nhánh được role cho phép; filter thời gian/branch và mẫu số so sánh được test.
- Metric gồm doanh thu hóa đơn COMPLETED, số hóa đơn COMPLETED và số lượng hàng bán trong kỳ; tồn kho cơ sở hiện tại là snapshot không gắn với kỳ. Các chỉ số không tính lợi nhuận, không xếp hạng và không được diễn giải như điểm hiệu quả tổng hợp.

### REQ-009 — Dashboard tổng quan (BE-106)

**P1.** Bổ sung dashboard đọc-only tại `GET /api/v1/reports/dashboard?from=YYYY-MM-DD&to=YYYY-MM-DD`. AD xem toàn chuỗi hoặc lọc một chi nhánh; WH/SP chỉ xem chi nhánh hiện hành/được chọn.

**Chấp nhận**
- Mỗi KPI được ghi nguồn bảng/cột, công thức, trạng thái nghiệp vụ, thời điểm chốt, kỳ và branch scope.
- Nguồn khả dụng trong schema gồm doanh thu/hóa đơn hoàn tất (`sales.Invoices`), số lượng bán (`sales.InvoiceDetails`), giá vốn/lô (`sales.InvoiceDetailLots`), tồn (`inventory.vw_CurrentStock` hoặc bảng gốc) và phiếu nhập (`purchase.PurchaseReceipts`); việc chọn chỉ số cụ thể cần xác nhận.
- Không sử dụng dữ liệu in-memory làm nguồn chính; nếu không có metric/fixture thì trả trạng thái rỗng rõ ràng theo contract đã duyệt.
- Response hiện trả danh sách chi nhánh với doanh thu, số hóa đơn hoàn tất, lượng bán trong kỳ và tồn khả dụng hiện tại; không thêm KPI lợi nhuận/nhập hàng hoặc cache chưa có hợp đồng.

### REQ-010 — Postman luồng bán hàng (BE-46)

**P1.** Tạo Postman collection cho các route Sales–Inventory đã tồn tại/được phê duyệt, tương tự convention collection Auth hiện hành.

**Chấp nhận**
- Environment dùng biến không chứa secret thật; collection kiểm tra phản hồi và có prerequisite/cleanup cho dữ liệu nghiệp vụ.
- Có kịch bản bán hàng/FEFO, branch/auth fail, lỗi tồn và hoàn trả/hủy chỉ khi route/payload có bằng chứng hoặc đã xác nhận.
- Không khai báo route mới trong collection trước khi contract được duyệt; collection không được mô tả là chạy E2E nếu chỉ gọi service giả/unit.
- Collection được tạo tại `sales-service/postman/`; chỉ bao gồm endpoint đã có trong routes. Các request hoàn tất/thu tiền gây thay đổi database và tồn kho, nên chỉ chạy trên dữ liệu kiểm thử được phép; collection hiện chưa có cleanup tự động.

### REQ-011 — Tích hợp và bằng chứng BE-47

**P1.** Xác minh các luồng liên service liên quan bằng test tầng phù hợp và báo cáo rõ kết quả hiện thực. Ít nhất bao gồm BE-71, Sales–Inventory/FEFO, persistence Inventory, branch scope và các report BE-104/BE-106 sau khi contract được chốt.

**Chấp nhận**
- Tách rõ kết quả unit, SQL Server integration, Gateway/runtime và end-to-end.
- Chỉ đánh dấu đạt khi có lệnh, môi trường, exit code, số test pass/fail/skip, dữ liệu fixture/branch và giới hạn.
- Cập nhật `docs/INTEGRATION_REPORT.md` theo nội dung đã nêu trong `docs/INTEGRATION_PLAN.md`: kiến trúc, route, sequence nhập/bán/chuyển, lỗi/gaps, cách chạy và bằng chứng nghiệm thu. Không thay trạng thái gate bằng suy luận từ unit tests.
- Không chạy migration/seed hoặc thao tác ghi lên môi trường dùng chung nếu chưa có xác nhận DB đích/backup; dùng DB kiểm thử được phê duyệt.
- Mục BE-47 chưa thể hoàn thành bằng tài liệu hiện tại: Giai đoạn 2 còn cổng chưa đạt và Giai đoạn 3 chưa hoàn tất theo `docs/INTEGRATION_PLAN.md`.

### REQ-012 — Không tự tạo contract hoặc mở rộng scope

**P1.** Chỉ giữ nguyên routes/payloads có bằng chứng; các route mới và quyết định chưa rõ phải được tách thành câu hỏi chờ phê duyệt. Giữ SQL Server, database `PharmacyManagementSOA` dùng chung và schema sở hữu hiện hành; không chuẩn hóa ID hoặc đổi kiến trúc DB.

**Chấp nhận**
- Đặc tả/kế hoạch không khẳng định route, request/response, KPI, role hoặc schema chưa có căn cứ.
- Mọi TBD có owner/điều kiện chặn implementation được liệt kê ở mục 6.
- Lượt hiện tại chỉ tạo tài liệu trong `docs/implementation/`; không sửa source, route, SQL schema hay Postman collection.

## 5. Đối tượng dữ liệu liên quan

- **Role, Permission, RolePermission:** `auth.Roles`, `auth.Permissions`, `auth.RolePermissions`.
- **Ngưỡng và tồn:** `catalog.BranchDrugSettings`, `inventory.DrugLots`, `inventory.StockByLot`, `inventory.StockLedger`.
- **Yêu cầu và phiếu chuyển:** mô hình yêu cầu hiện có trong Inventory; `inventory.StockTransfers`, `inventory.StockTransferDetails`.
- **Đơn thuốc/hóa đơn:** `sales.Prescriptions`, `sales.Invoices`, `sales.InvoiceDetails`, `sales.InvoiceDetailLots`.
- **Tổng hợp theo chi nhánh:** `catalog.Branches`, phiếu nhập `purchase.PurchaseReceipts` và các bảng/cột liệt kê tại `architecture/current-state.md`.

## 6. Quyết định chưa thể xác định (chặn contract/implementation tương ứng)

1. BE-51: route/method DELETE cụ thể; xử lý permission không được gán (xóa vật lý là hướng phù hợp schema hiện tại nhưng cần xác nhận); mã lỗi và cache/token invalidation chính xác.
2. BE-62: actor/role, route, tiêu chí tồn khả dụng (cách xử lý lô hết hạn/bị khóa), bộ lọc/kết quả/phân trang; có tính số lượng đề xuất hay chỉ cảnh báo.
3. BE-71: route approve, role/branch nào được duyệt, chi nhánh nguồn/đích ưu tiên khi payload và request khác nhau, status transition, dữ liệu liên kết request-transfer và mã lỗi.
4. Prescription branch scope: prescription gắn branch bằng invoice, người tạo, hay quan hệ khác; hành vi khi chưa gắn invoice hoặc nhiều invoice/branch.
5. Persistence: schema nguồn cho low-stock alert và adjustment chưa hiện diện trong schema tổng hợp; xác nhận lifecycle/cách migrate; xác nhận return Inventory và return Sales có cùng định danh/lifecycle hay không. Không tự thêm schema trong bước thiết kế này.
6. BE-104: ý nghĩa “hiệu quả”, danh sách KPI và công thức, kỳ mặc định, thứ tự so sánh, quyền AD/WH/SP và khả năng xem nhiều branch.
7. BE-106: KPI/dashboard layout, scope theo role, khoảng thời gian mặc định, cập nhật/cache, xử lý dữ liệu thiếu.
8. BE-46/47: API/payload nghiệp vụ nào được coi là chuẩn sau khi xác nhận contract; environment/fixture SQL Server và quyền thực thi test runtime.

## 7. Tiêu chí thành công tổng hợp

- 12/12 yêu cầu có ít nhất một plan item và task truy vết được.
- Không còn đọc ID vượt branch scope hoặc đường gọi FEFO ném `UnsupportedOperationException`.
- Bốn nhóm repository Inventory được kiểm chứng persistence trên SQL Server test; các ghi kho/ledger nguyên tử.
- BE-71 tạo liên kết request–transfer đúng, không nhân đôi khi xử lý lại.
- Dashboard/so sánh chỉ dùng metric đã duyệt, có nguồn SQL/công thức và branch scope có thể kiểm toán.
- Collection Postman và kiểm thử BE-47 phân biệt được test module, integration DB và runtime E2E.
- Lượt này dừng ở tài liệu; không triển khai code.

## 8. Checklist chất lượng yêu cầu

- [x] Mỗi yêu cầu có ID REQ-XXX duy nhất, liên tục từ REQ-001 đến REQ-012.
- [x] Tiêu chí chấp nhận kiểm chứng được; mỗi REQ sẽ được map sang plan và task.
- [x] Kịch bản ưu tiên P1; có đường thành công, từ chối/phân quyền và dữ liệu bền vững.
- [x] Các yêu cầu chưa xác định được nêu cụ thể, không được biến thành contract mặc định.
- [x] Bám SQL Server, database/schema và routes hiện có.
- [x] Không có thay đổi mã nguồn hay artifact ngoài `docs/implementation/`.
