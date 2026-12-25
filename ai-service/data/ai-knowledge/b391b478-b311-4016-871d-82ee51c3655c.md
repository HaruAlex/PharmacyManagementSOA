# Quy trình Danh mục thuốc, Giá bán và Ngưỡng tồn tối thiểu

## 1. Tra cứu và quản lý thông tin thuốc

- Tất cả vai trò (`AD`, `WH`, `SP`) có thể tra cứu thông tin thuốc theo từ khóa, mã vạch, nhóm thuốc hoặc phân loại (`OTC`, `RX`, `CONTROLLED`).
- Chỉ `AD` được tạo mới, cập nhật thông tin, ngừng kinh doanh thuốc, cấu hình đơn vị quy đổi và thực hiện import/export Excel danh mục thuốc.
- Mỗi thuốc phải thuộc nhóm thuốc, nhà sản xuất và đơn vị tính cơ sở hợp lệ; mã thuốc và mã vạch không được trùng lặp.

## 2. Quy đổi đơn vị tính

- Hệ thống hỗ trợ khai báo đơn vị quy đổi (ví dụ: Hộp → Vỉ → Viên) dựa trên đơn vị cơ sở (`DrugUnitConversions`).
- Tồn kho và xuất nhập kho được quy đổi và kiểm soát nhất quán theo đơn vị cơ sở nhằm tránh lệch số lượng giữa bán lẻ và nhập buôn.

## 3. Giá bán và chi nhánh

- Giá thuốc (`DrugPrices`) được quản lý theo hiệu lực thời gian và phạm vi chuỗi hoặc chi nhánh cụ thể.
- Chi nhánh được phân loại thành kho tổng (`CENTRAL_WAREHOUSE`) hoặc nhà thuốc (`PHARMACY`), có trạng thái `ACTIVE`/`INACTIVE`.
- Khi chuyển kho, danh sách chi nhánh đích chỉ bao gồm các chi nhánh đang hoạt động (`ACTIVE`).

## 4. Ngưỡng tồn tối thiểu (min-stock)

- `min-stock` xác định mức tồn an toàn cho từng thuốc tại mỗi chi nhánh (`BranchDrugSettings`). Giá trị cấu hình phải không âm.
- Chỉ `AD` được cập nhật `min-stock` tại phân hệ Danh mục; khi tồn kho giảm xuống dưới ngưỡng này, hệ thống phát cảnh báo tồn thấp để `WH`/`AD` lập kế hoạch đặt hàng.
- **Lưu ý hiện trạng:** Hiện vẫn còn endpoint threshold riêng bên Inventory song song với `min-stock` bên Catalog; cần ưu tiên quản lý thống nhất tại Catalog.

## 5. Khách hàng và tích điểm

- Khách hàng được tìm kiếm và quản lý theo số điện thoại (không trùng lặp), ghi nhận thông tin dị ứng và điểm tích lũy (`LoyaltyPoints`).
- Nhân viên `SP` và `AD` có thể tạo/cập nhật thông tin khách hàng khi phục vụ bán hàng tại quầy.
- Điểm thưởng được cộng tự động sau khi hoàn tất hóa đơn hợp lệ và bị đảo ngược khi hoàn/hủy hóa đơn.
