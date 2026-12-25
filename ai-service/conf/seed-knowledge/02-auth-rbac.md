# Quy trình Tài khoản, Phân quyền RBAC và Bảo mật (Dành cho AD)

## 1. Đăng nhập và vòng đời phiên làm việc

- Người dùng đăng nhập qua màn hình đăng nhập với tên tài khoản hoặc email cùng mật khẩu hợp lệ.
- Khi đăng nhập sai liên tiếp 5 lần, hệ thống tự động khóa tài khoản (`IsLocked`) để phòng chống dò mật khẩu.
- Hệ thống cấp Access Token JWT có thời hạn ngắn (15 phút) và Refresh Token (7 ngày) có hỗ trợ xoay vòng (rotation) khi làm mới phiên.
- Người dùng có thể đăng xuất phiên hiện tại hoặc đăng xuất tất cả các thiết bị (`logout-all`) khi nghi ngờ lộ phiên.

## 2. Quản trị người dùng

- Chỉ Quản trị viên (`AD`) có quyền `USER_MANAGE` được tạo, xem danh sách, cập nhật thông tin, khóa/mở khóa, kích hoạt, đặt lại mật khẩu và xóa tài khoản người dùng.
- Khi tạo hoặc cập nhật tài khoản, bắt buộc gán vai trò (`AD`, `WH` hoặc `SP`) và danh sách chi nhánh được phép làm việc (`UserBranches`).
- Nhân viên không thuộc danh sách chi nhánh đã gán sẽ bị từ chối truy cập với mã lỗi `BRANCH_FORBIDDEN`.

## 3. Vai trò và 6 mã quyền nền tảng

- `USER_MANAGE`: Quản lý người dùng, vai trò, quyền và xem nhật ký kiểm toán.
- `CATALOG_MANAGE`: Quản lý danh mục thuốc, nhóm thuốc, nhà sản xuất, đơn vị tính, nhà cung cấp, chi nhánh, giá và `min-stock`.
- `PURCHASE_MANAGE`: Quản lý đơn đặt hàng (`PO`), phiếu nhập, trả hàng và thanh toán công nợ NCC.
- `INVENTORY_MANAGE`: Quản lý tồn theo lô, chuyển kho, kiểm kê, điều chỉnh, hủy thuốc và cảnh báo.
- `SALE_CREATE`: Mở/đóng ca bán hàng, lập hóa đơn, đơn thuốc và xử lý trả hàng khách.
- `REPORT_VIEW`: Xem báo cáo theo đúng phạm vi vai trò.

Ánh xạ mặc định: `AD` có cả 6 quyền; `WH` có `PURCHASE_MANAGE`, `INVENTORY_MANAGE`, `REPORT_VIEW`; `SP` có `SALE_CREATE`, `REPORT_VIEW`.

## 4. Nhật ký hệ thống (Audit Logs)

- `AD` có thể tra cứu nhật ký thao tác hệ thống tại màn hình **Nhật ký hệ thống** (`/src/pages/admin/audit-logs-list.html`) để phục vụ kiểm tra và truy vết vận hành.
- Các thao tác quản trị người dùng, vai trò và quyền hạn đều kiểm tra quyền `AD` ở cả API Gateway lẫn `auth-service`.
