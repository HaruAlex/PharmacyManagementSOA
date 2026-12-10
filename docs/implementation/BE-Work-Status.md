# Trạng thái 108 công việc Backend — Pharmacy Management SOA

**Ngày rà soát:** 2026-12-10  
**Cách đánh dấu:** `[x]` nghĩa là đã tìm thấy triển khai mã nguồn/route phù hợp với kết quả công việc khi rà soát tĩnh. **Không đồng nghĩa** đã build, chạy thử, nghiệm thu SQL Server hoặc xác minh end-to-end.  
`[ ]` nghĩa là còn thiếu, mới đáp ứng một phần, có giới hạn quan trọng hoặc chưa tìm thấy bằng chứng đủ để xác nhận hoàn thành.

## 1. Auth Service — 14 công việc

- [x] **BE-01** — Xây dựng cấu trúc Auth Service. Kết quả: Project chạy được. *(Có cấu trúc project; chưa xác minh chạy runtime.)*
- [x] **BE-02** — Kết nối SQL Server, tạo Repository. Kết quả: Truy vấn bảng auth.
- [x] **BE-03** — API đăng nhập, kiểm tra tài khoản (FR-AU-01). Kết quả: `POST /api/auth/login`.
- [x] **BE-04** — Tạo và xác thực JWT (FR-AU-01). Kết quả: JWT chứa UserId, Role, BranchIds.
- [x] **BE-05** — Khóa tài khoản khi đăng nhập sai nhiều lần (FR-AU-02). Kết quả: Kiểm soát đăng nhập.
- [x] **BE-06** — API làm mới token, đăng xuất (FR-AU-03). Kết quả: Refresh / Logout.
- [x] **BE-07** — API quản lý tài khoản (FR-AU-05). Kết quả: CRUD tài khoản.
- [x] **BE-08** — Kiểm thử Auth API. Kết quả: Postman Collection.
- [x] **BE-48** — API cập nhật hồ sơ cá nhân (FR-AU-04). Kết quả: Cập nhật thông tin hồ sơ.
- [x] **BE-49** — API đổi mật khẩu (FR-AU-04). Kết quả: Đổi mật khẩu an toàn.
- [x] **BE-50** — API gán vai trò và chi nhánh cho tài khoản (FR-AU-06). Kết quả: Cập nhật Role và Branches.
- [x] **BE-51** — Quản lý vai trò và quyền RBAC (FR-AU-07). Kết quả: CRUD Role / Permission / RolePermission.
- [x] **BE-52** — API chọn chi nhánh làm việc (FR-AU-08). Kết quả: Lưu chi nhánh hiện hành.
- [x] **BE-53** — Ghi nhật ký thao tác nhạy cảm (FR-AU-09). Kết quả: Audit Logs.

## 2. Catalog Service — 17 công việc

- [x] **BE-09** — Xây dựng cấu trúc Catalog Service. Kết quả: Project chạy được. *(Có cấu trúc project; chưa xác minh chạy runtime.)*
- [x] **BE-10** — API quản lý nhóm thuốc (FR-DM-02). Kết quả: CRUD DrugGroups.
- [x] **BE-11** — API quản lý nhà sản xuất (FR-DM-01). Kết quả: CRUD Manufacturers.
- [x] **BE-12** — API quản lý đơn vị tính (FR-DM-03). Kết quả: CRUD Units.
- [x] **BE-13** — API quản lý thuốc (FR-DM-01). Kết quả: CRUD Drugs.
- [x] **BE-14** — API quản lý nhà cung cấp (FR-DM-04). Kết quả: CRUD Suppliers.
- [x] **BE-15** — API quản lý khách hàng (FR-DM-05). Kết quả: CRUD Customers.
- [x] **BE-16** — API tìm kiếm thuốc (FR-DM-06). Kết quả: Tìm theo tên, hoạt chất, mã vạch.
- [x] **BE-17** — API quản lý chi nhánh (FR-CN-01). Kết quả: CRUD Branches.
- [x] **BE-54** — Quản lý quy đổi đơn vị thuốc (FR-DM-03). Kết quả: DrugUnitConversions.
- [x] **BE-55** — Nhập danh mục thuốc từ Excel (FR-DM-07). Kết quả: Import Excel.
- [x] **BE-56** — Xuất danh mục thuốc ra Excel (FR-DM-07). Kết quả: Export Excel.
- [x] **BE-57** — Thiết lập giá bán mặc định toàn chuỗi (FR-CN-02). Kết quả: Giá bán mặc định.
- [x] **BE-58** — Ghi đè giá bán theo chi nhánh (FR-CN-02). Kết quả: Giá bán theo Branch.
- [x] **BE-59** — Thiết lập tồn kho tối thiểu theo chi nhánh (FR-CN-03). Kết quả: BranchDrugSettings.MinimumStock. *(Có ở Catalog; đồng bộ projection với Inventory chưa hoàn tất.)*
- [x] **BE-60** — Cấu hình hệ thống toàn chuỗi và từng chi nhánh (FR-CN-04). Kết quả: API cấu hình.
- [x] **BE-61** — Tra cứu tồn thuốc ở chi nhánh khác (FR-CN-05). Kết quả: API tra cứu tồn liên chi nhánh.

## 3. Purchase Service — 15 công việc

- [x] **BE-18** — Xây dựng cấu trúc Purchase Service. Kết quả: Project chạy được. *(Có cấu trúc project; chưa xác minh chạy runtime.)*
- [x] **BE-19** — API quản lý đơn đặt hàng (FR-NH-05). Kết quả: Purchase Orders.
- [x] **BE-20** — API tạo phiếu nhập (FR-NH-01). Kết quả: Purchase Receipts.
- [x] **BE-21** — API quản lý chi tiết phiếu nhập (FR-NH-01). Kết quả: Purchase Receipt Details.
- [x] **BE-22** — Xử lý trạng thái phiếu nhập (FR-NH-04). Kết quả: Draft, Submitted, Approved, Cancelled.
- [x] **BE-23** — Kiểm tra số lô, hạn sử dụng (FR-NH-03). Kết quả: Validate dữ liệu nhập.
- [x] **BE-24** — API trả hàng nhà cung cấp (FR-NH-06). Kết quả: Supplier Returns.
- [x] **BE-25** — API thanh toán công nợ (FR-NH-08). Kết quả: Supplier Payments.
- [x] **BE-26** — API tra cứu phiếu nhập (FR-NH-09). Kết quả: Tìm theo ngày, nhà cung cấp, trạng thái.
- [x] **BE-62** — Gợi ý đặt hàng từ danh sách thuốc dưới tồn tối thiểu (FR-NH-05). Kết quả: Danh sách đề xuất đặt hàng.
- [x] **BE-63** — Theo dõi công nợ nhà cung cấp toàn chuỗi (FR-NH-07). Kết quả: Báo cáo công nợ. *(Có API công nợ; quyền và chế độ xem toàn chuỗi chưa được E2E xác minh.)*
- [x] **BE-64** — Tra cứu công nợ theo chi nhánh (FR-NH-07). Kết quả: Công nợ theo Branch. *(API công nợ áp dụng branch scope.)*
- [x] **BE-65** — Quản lý phiếu chi thanh toán công nợ (FR-NH-08). Kết quả: Supplier Payments + lịch sử.
- [ ] **BE-66** — Kiểm tra giá nhập chênh lệch bất thường (FR-NH-03). Kết quả: Validate giá nhập. *(Chưa tìm thấy kiểm tra chênh lệch giá nhập trong mã nguồn.)*
- [ ] **BE-67** — Hoàn thiện quy trình duyệt phiếu nhập (FR-NH-04). Kết quả: Phân quyền và chuyển trạng thái. *(Có chuyển trạng thái; chưa xác nhận đầy đủ phân quyền duyệt và kiểm thử.)*

## 4. Inventory Service — 19 công việc

- [x] **BE-27** — Xây dựng cấu trúc Inventory Service. Kết quả: Project chạy được. *(Có cấu trúc project; chưa xác minh chạy runtime.)*
- [x] **BE-28** — API xem tồn kho (FR-KH-01). Kết quả: Stock By Lot.
- [x] **BE-29** — API quản lý lô thuốc (FR-KH-02). Kết quả: Drug Lots.
- [x] **BE-30** — API ghi nhận biến động kho (FR-KH-03). Kết quả: Stock Ledger.
- [x] **BE-31** — API chuyển kho (FR-KH-04). Kết quả: Stock Transfers.
- [ ] **BE-32** — API xác nhận nhận hàng (FR-KH-05). Kết quả: Transfer Receive. *(Có route/logic nhưng repository in-memory, chưa đạt persistence bền vững.)*
- [ ] **BE-33** — API kiểm kê kho (FR-KH-07). Kết quả: Stocktakes. *(Có route/logic nhưng repository in-memory.)*
- [ ] **BE-34** — API điều chỉnh tồn kho (FR-KH-08). Kết quả: Stock Adjustment. *(Có route/logic nhưng repository in-memory.)*
- [ ] **BE-35** — API cảnh báo tồn tối thiểu (FR-KH-10). Kết quả: Low Stock Alert. *(Repository in-memory; ngưỡng tồn còn trùng lặp với Catalog.)*
- [x] **BE-36** — API cảnh báo thuốc cận date (FR-KH-09). Kết quả: Expiry Alert. *(Có triển khai JDBC; chưa xác minh runtime.)*
- [x] **BE-37** — API trừ tồn theo FEFO và hoàn tồn (FR-KH-12). Kết quả: API cho Sales Service.
- [x] **BE-68** — Hoàn thiện thẻ kho và truy vết biến động (FR-KH-03). Kết quả: Tra cứu Stock Ledger.
- [ ] **BE-69** — Ghi nhận chênh lệch khi nhận hàng chuyển kho (FR-KH-05). Kết quả: Số thực nhận, thiếu/hỏng, lý do. *(Có xử lý nhận/chênh lệch nhưng repository in-memory.)*
- [x] **BE-70** — API yêu cầu bổ sung hàng (FR-KH-06). Kết quả: Stock Transfer Requests.
- [ ] **BE-71** — Duyệt yêu cầu và sinh phiếu chuyển kho (FR-KH-06). Kết quả: Luồng duyệt yêu cầu. *(Có code SQL nhưng chưa xác minh SQL read-back/E2E và schema triển khai.)*
- [ ] **BE-72** — Hoàn thiện kiểm kê và so sánh tồn thực tế (FR-KH-07). Kết quả: So sánh SystemQuantity / ActualQuantity. *(Có logic nhưng repository in-memory.)*
- [ ] **BE-73** — Phiếu điều chỉnh tồn có lý do và lưu vết (FR-KH-08). Kết quả: Adjustment record + Stock Ledger. *(Có logic nhưng repository in-memory.)*
- [x] **BE-74** — Phiếu hủy thuốc hết hạn hoặc hư hỏng (FR-KH-11). Kết quả: Disposals / DisposalDetails. *(Có repository JDBC; chưa xác minh runtime.)*
- [x] **BE-75** — Hoàn thiện xử lý hoàn tồn cho Sales (FR-KH-12). Kết quả: API hoàn tồn và ghi Stock Ledger. *(Có API/repository; cần E2E để nghiệm thu tích hợp.)*

## 5. Sales Service + Tích hợp — 21 công việc

- [x] **BE-38** — Xây dựng cấu trúc Sales Service. Kết quả: Project chạy được. *(Có cấu trúc project; chưa xác minh chạy runtime.)*
- [x] **BE-39** — API mở ca, đóng ca (FR-BH-12). Kết quả: Shifts.
- [x] **BE-40** — API lập hóa đơn (FR-BH-01). Kết quả: Invoices.
- [x] **BE-41** — API quản lý chi tiết hóa đơn (FR-BH-01). Kết quả: Invoice Details.
- [x] **BE-42** — Tính tiền, chiết khấu, thanh toán (FR-BH-01). Kết quả: Xử lý nghiệp vụ.
- [ ] **BE-43** — Tích hợp Inventory API (FR-BH-02). Kết quả: Trừ tồn theo FEFO. *(Còn hàm trong InventoryClient chưa triển khai; luồng Sales–Inventory chưa hoàn tất E2E.)*
- [x] **BE-44** — API trả hàng, hủy hóa đơn (FR-BH-07, FR-BH-08). Kết quả: Sales Returns / Cancel Invoice.
- [x] **BE-45** — API tra cứu hóa đơn (FR-BH-09). Kết quả: Tìm kiếm hóa đơn.
- [x] **BE-46** — Kiểm thử luồng bán hàng. Kết quả: Postman Collection. *(Có collection; chưa khẳng định collection đã được chạy đạt.)*
- [ ] **BE-47** — Tích hợp và kiểm tra hoạt động các Service. Kết quả: Báo cáo tích hợp. *(Chưa xác minh HTTP E2E qua SQL Server, Consul, Gateway và các backend.)*
- [x] **BE-76** — Bán thuốc theo đơn thuốc (FR-BH-03). Kết quả: Prescriptions và liên kết hóa đơn.
- [x] **BE-77** — Quản lý thuốc kiểm soát đặc biệt khi bán (FR-BH-04). Kết quả: Kiểm tra và lưu thông tin bắt buộc.
- [x] **BE-78** — Tạm lưu và mở lại hóa đơn (FR-BH-05). Kết quả: Draft invoice.
- [x] **BE-79** — Xuất hóa đơn PDF, hỗ trợ in hóa đơn (FR-BH-06). Kết quả: PDF / dữ liệu in.
- [ ] **BE-80** — Hoàn thiện quy trình trả hàng, đổi hàng (FR-BH-07). Kết quả: Đối chiếu hóa đơn gốc, hoàn tiền, hoàn tồn. *(Có quy trình trả hàng; chưa xác nhận đầy đủ luồng đổi hàng và chênh lệch tiền.)*
- [x] **BE-81** — Hủy hóa đơn có kiểm tra quyền và ghi nhật ký (FR-BH-08). Kết quả: Kiểm tra quyền + Audit Log.
- [x] **BE-82** — Tích điểm khách hàng (FR-BH-10). Kết quả: Cập nhật LoyaltyPoints.
- [x] **BE-83** — Áp dụng khuyến mãi (FR-BH-10). Kết quả: Promotions.
- [x] **BE-84** — Tra cứu thông tin thuốc phục vụ bán hàng (FR-BH-11). Kết quả: API tra cứu thông tin thuốc.
- [x] **BE-85** — Lưu giá bán và giá vốn tại thời điểm giao dịch (FR-BH-13). Kết quả: InvoiceDetails / InvoiceDetailLots.
- [ ] **BE-86** — Xử lý lỗi liên dịch vụ và hoàn tồn (FR-BH-14). Kết quả: Luồng xử lý lỗi / bù trừ tồn kho. *(Có một phần xử lý bù trừ; chưa xác minh đầy đủ các nhánh lỗi và E2E.)*

## 6. API Gateway — 7 công việc

- [x] **BE-87** — Xây dựng API Gateway (FR-GW-01). Kết quả: Gateway là điểm vào duy nhất.
- [x] **BE-88** — Xác thực JWT tại Gateway (FR-GW-01). Kết quả: Chặn request không hợp lệ.
- [x] **BE-89** — Kiểm tra quyền truy cập theo Role và đường dẫn (FR-GW-02). Kết quả: Route authorization.
- [x] **BE-90** — Kiểm tra X-Branch-Id (FR-GW-02). Kết quả: Kiểm tra chi nhánh thuộc token.
- [x] **BE-93** — Định tuyến và cân bằng tải Round Robin (FR-GW-03). Kết quả: Routing / load balancing.
- [x] **BE-94** — Gắn X-Request-Id (FR-GW-05). Kết quả: Trace request liên dịch vụ.
- [ ] **BE-95** — Chuẩn hóa phản hồi lỗi (FR-GW-06). Kết quả: Mã lỗi và thông điệp thống nhất. *(Cấu trúc lỗi giữa các service chưa đồng nhất.)*

## 7. Service Discovery — 2 công việc

- [x] **BE-91** — Tích hợp Consul Service Discovery (FR-GW-03). Kết quả: Tra cứu service đang hoạt động.
- [x] **BE-92** — Đăng ký Service và Health Check (FR-GW-04). Kết quả: Đăng ký Consul, GET `/health`. *(Có cấu hình/mã đăng ký; chưa xác minh E2E.)*

## 8. Report Service — 13 công việc

- [x] **BE-96** — Báo cáo doanh thu (FR-BC-01). Kết quả: Theo ngày/tháng/quý/năm, nhân viên, thanh toán.
- [x] **BE-97** — Báo cáo lợi nhuận (FR-BC-02). Kết quả: Doanh thu trừ giá vốn.
- [x] **BE-98** — Thống kê thuốc bán chạy, bán chậm (FR-BC-03). Kết quả: Top / slow-moving drugs.
- [ ] **BE-99** — Báo cáo tồn kho (FR-BC-04). Kết quả: Tồn đầu kỳ, nhập, xuất, tồn cuối kỳ. *(Có route/logic nhưng repository đang in-memory.)*
- [ ] **BE-100** — Báo cáo nhập hàng (FR-BC-05). Kết quả: Theo nhà cung cấp và thời gian. *(Chưa tìm thấy endpoint/báo cáo tương ứng trong Report Service.)*
- [ ] **BE-101** — Báo cáo công nợ nhà cung cấp (FR-BC-06). Kết quả: Tổng hợp công nợ. *(Chưa tìm thấy endpoint/báo cáo tương ứng trong Report Service.)*
- [ ] **BE-102** — Báo cáo thuốc hết hạn, cận date (FR-BC-07). Kết quả: Danh sách và giá trị tổn thất. *(Có route/logic nhưng repository đang in-memory.)*
- [ ] **BE-103** — Báo cáo chuyển kho (FR-BC-08). Kết quả: Phiếu, hàng đang chuyển, chênh lệch. *(Có route/logic nhưng repository đang in-memory.)*
- [ ] **BE-104** — So sánh hiệu quả giữa các chi nhánh (FR-BC-09). Kết quả: Doanh thu, lợi nhuận, tồn kho, hết hạn. *(Có API so sánh nhưng dữ liệu hiện tại chưa bao gồm đầy đủ lợi nhuận và hết hạn.)*
- [x] **BE-105** — Sổ theo dõi thuốc kê đơn, thuốc kiểm soát đặc biệt (FR-BC-10). Kết quả: Báo cáo theo dõi thuốc.
- [x] **BE-106** — Dashboard tổng quan (FR-BC-11). Kết quả: API dữ liệu dashboard. *(Có API; chưa xác minh đầy đủ dữ liệu và phân quyền runtime.)*
- [ ] **BE-107** — Xuất báo cáo Excel/PDF (FR-BC-12). Kết quả: Export báo cáo. *(Export hiện chỉ hỗ trợ doanh thu/lợi nhuận, chưa bao phủ các loại báo cáo.)*
- [x] **BE-108** — Bộ lọc chi nhánh và chế độ toàn chuỗi (FR-BC-13). Kết quả: Branch filter / chain-wide view. *(Có tham số lọc chi nhánh/toàn chuỗi; chưa nghiệm thu phân quyền runtime.)*

## Tổng kết

- **86/108** công việc được đánh dấu có triển khai mã nguồn phù hợp ở mức rà soát tĩnh.
- **22/108** công việc chưa được đánh dấu hoàn thành do thiếu triển khai, chỉ đáp ứng một phần, có giới hạn persistence hoặc chưa có bằng chứng đủ.
- Chưa chạy build/test, chưa kết nối SQL Server/Consul, chưa chạy HTTP E2E. Các dấu tick không phải biên bản nghiệm thu hoạt động thực tế.
- Nguồn đối chiếu: [Danh mục chức năng hiện có](../api/Business-Functions-Inventory.md), [Báo cáo đối chiếu nghiệp vụ v1.1](../api/Business-Rules-v1.1-Code-Assessment.md), routes và mã nguồn các service.
