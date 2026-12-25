# Tổng quan hệ thống PharmacyManagementSOA và Thuật ngữ nghiệp vụ

## 1. Giới thiệu chung

PharmacyManagementSOA là hệ thống quản lý chuỗi nhà thuốc theo kiến trúc hướng dịch vụ (SOA), hỗ trợ vận hành đa chi nhánh gồm: xác thực & phân quyền (Auth), danh mục dùng chung (Catalog), nhập hàng & công nợ nhà cung cấp (Purchase), bán hàng tại quầy (Sales), quản lý tồn kho theo lô (Inventory) và báo cáo tổng hợp (Report).

## 2. Ba vai trò người dùng trong hệ thống

- **AD (Quản trị viên):** Toàn quyền quản lý hệ thống, người dùng, vai trò/quyền, danh mục, giá bán, ngưỡng tồn tối thiểu (`min-stock`), cấu hình hệ thống, xem lợi nhuận/so sánh chi nhánh và quản trị kho tri thức AI.
- **WH (Nhân viên kho):** Thực hiện các nghiệp vụ đặt hàng nhà cung cấp (`PO`), phiếu nhập hàng, trả hàng NCC, thanh toán công nợ NCC, theo dõi tồn kho theo lô, chuyển kho, kiểm kê, điều chỉnh tồn, hủy thuốc và theo dõi cảnh báo hạn dùng/tồn thấp trong chi nhánh được gán.
- **SP (Nhân viên bán hàng / Dược sĩ):** Mở/đóng ca bán hàng, bán thuốc tại POS, lập hóa đơn, quản lý đơn thuốc kê đơn (`RX`, `CONTROLLED`), xử lý trả hàng khách và xem báo cáo doanh thu thuộc chi nhánh được gán.

## 3. Phân loại thuốc và thuật ngữ cốt lõi

- **OTC:** Thuốc không kê đơn, có thể bán trực tiếp tại quầy mà không bắt buộc gắn đơn thuốc.
- **RX:** Thuốc kê đơn, bắt buộc gắn đơn thuốc hợp lệ khi hoàn tất hóa đơn bán hàng.
- **CONTROLLED:** Thuốc kiểm soát đặc biệt, bắt buộc gắn đơn thuốc hợp lệ và tuân thủ quy trình kiểm soát chặt chẽ.
- **FEFO (First Expired, First Out):** Nguyên tắc xuất lô có hạn sử dụng gần nhất trước, tự động bỏ qua các lô đã hết hạn hoặc đang bị khóa (`IsBlocked`).
- **PO (Purchase Order):** Đơn đặt hàng gửi nhà cung cấp trước khi lập phiếu nhập hàng.
- **Stocktake (Kiểm kê):** Quy trình đếm thực tế tồn kho theo lô tại chi nhánh để đối chiếu với số liệu sổ sách.
- **Ledger (Thẻ kho):** Nhật ký biến động nhập, xuất, chuyển, hủy, điều chỉnh và hoàn tồn theo từng thuốc và lô.
- **min-stock:** Ngưỡng tồn kho tối thiểu của từng thuốc tại mỗi chi nhánh để phát cảnh báo đặt thêm hàng.

## 4. Quy tắc làm việc đa chi nhánh

- Mỗi tài khoản được gán danh sách chi nhánh cụ thể (`branch_ids`).
- Nhân viên `WH` và `SP` bắt buộc phải chọn chi nhánh làm việc trước khi truy cập dữ liệu theo chi nhánh.
- Quản trị viên `AD` có thể chọn xem toàn chuỗi hoặc lọc theo một chi nhánh cụ thể.
