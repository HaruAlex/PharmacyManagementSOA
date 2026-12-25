# Hướng dẫn Tra cứu và Phân quyền Báo cáo

## 1. Phân quyền truy cập các nhóm báo cáo

- **Báo cáo lợi nhuận (`/reports/profit`)** và **So sánh chi nhánh (`/reports/branch-comparison`):** Chỉ Quản trị viên (`AD`) được phép truy cập. Lợi nhuận được tính dựa trên giá vốn snapshot tại thời điểm bán (`CostBaseAtSale`).
- **Báo cáo doanh thu (`/reports/revenue`)** và **Sổ đơn thuốc:** Dành cho `AD` và `SP`. Doanh thu có thể lọc theo ngày, nhóm thuốc, chi nhánh và phương thức thanh toán.
- **Báo cáo nhập hàng** và **Công nợ nhà cung cấp:** Dành cho `AD` và `WH`, hỗ trợ xuất tệp Excel/CSV/PDF.
- **Báo cáo tồn kho, hạn dùng, chuyển kho, thuốc bán chạy và Dashboard báo cáo:** Hỗ trợ theo phạm vi vai trò và chi nhánh được gán.

## 2. Quy tắc xem dữ liệu theo chi nhánh

- Nhân viên `WH` và `SP` chỉ xem được số liệu báo cáo thuộc chi nhánh hiện hành đã chọn (`X-Branch-Id`).
- `AD` có thể chọn xem tổng hợp toàn chuỗi hoặc lọc theo từng chi nhánh cụ thể.

## 3. Lưu ý hiện trạng dữ liệu báo cáo

- Các báo cáo doanh thu, lợi nhuận, nhập hàng và công nợ NCC đọc trực tiếp từ SQL Server.
- Một số báo cáo phía Inventory (Tồn kho, Hạn dùng, Chuyển kho) trong `ReportModule` hiện còn sử dụng repository `InMemory`; cần đối chiếu trực tiếp với màn hình tồn kho/lô khi kiểm tra số liệu thực tế.
- **Lưu ý phạm vi Chatbot Phase 1:** Trợ lý AI chỉ hướng dẫn cách xem, ý nghĩa và phân quyền các báo cáo — **chưa** truy vấn số liệu doanh thu hoặc tồn kho trực tiếp theo thời gian thực.
