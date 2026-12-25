# Quy trình Quản lý tồn kho, Chuyển kho, Kiểm kê và Cảnh báo

## 1. Tra cứu tồn kho, lô thuốc và thẻ kho (Ledger)

- Nhân viên `WH` và `AD` có thể xem tồn kho tổng hợp theo chi nhánh, chi tiết theo từng lô (`DrugLots`) và khóa/mở khóa lô (`PATCH /api/inventory/drug-lots/:id/status` — đặt `IsBlocked`).
- Lô bị khóa sẽ không được bán tại POS và không được xuất chuyển kho cho đến khi mở khóa lại.
- **Thẻ kho (`Ledger`):** Lưu toàn bộ lịch sử biến động nhập, xuất bán, chuyển kho (`TRANSFER_OUT`/`TRANSFER_IN`), kiểm kê, điều chỉnh, hủy thuốc và hoàn tồn.

## 2. Chuyển kho giữa hai chi nhánh

- Phiếu chuyển kho bắt buộc có **2 chi nhánh khác nhau** (nguồn khác đích), danh sách lô và số lượng dương.
- **Bước xuất kho:** Hệ thống trừ tồn tại chi nhánh nguồn, ghi thẻ kho `TRANSFER_OUT` và chuyển phiếu sang trạng thái `IN_TRANSIT`. Tồn kho chi nhánh đích **chưa tăng** ở bước này.
- **Bước nhận hàng:** Chi nhánh đích xác nhận số lượng thực nhận cho từng dòng. Hệ thống **không cho nhận vượt số lượng đã xuất**.
  - Nhận đủ → trạng thái `RECEIVED`.
  - Nhận thiếu/hỏng → bắt buộc nhập lý do chênh lệch và chuyển trạng thái `RECEIVED_PARTIAL`.
- Hệ thống có chức năng Yêu cầu chuyển kho (`transfer-requests`) để chi nhánh xin bổ sung hàng và chờ phê duyệt (`approve`/`reject`).
- **Lưu ý hiện trạng:** Module nhận chuyển kho hiện còn sử dụng lưu trữ tạm `InMemory` ở một số repository, cần cẩn trọng khi khởi động lại service hoặc chạy nhiều instance.

## 3. Kiểm kê (Stocktake) và Điều chỉnh tồn kho (Adjustment)

- **Kiểm kê:** Tạo phiếu kiểm kê theo danh sách lô tại chi nhánh → nhập số lượng đếm thực tế → hệ thống tính chênh lệch → hoàn tất phiếu để cập nhật tồn kho và ghi thẻ kho. **Không được hoàn tất** nếu còn dòng chưa nhập số đếm thực tế.
- **Điều chỉnh tồn:** Lập phiếu với số lượng tăng/giảm kèm lý do rõ ràng, chờ duyệt để cập nhật tồn và ghi thẻ kho (hoặc hủy khi còn ở trạng thái chờ duyệt). Hệ thống **không cho phép** tồn kho sau điều chỉnh bị âm.
- **Lưu ý hiện trạng:** Một phần repository kiểm kê và điều chỉnh hiện vẫn bind `InMemory`, chưa bảo toàn qua restart.

## 4. Hủy thuốc (Disposal) và Cảnh báo tồn/hạn dùng

- **Hủy thuốc:** Lập phiếu hủy đối với lô hết hạn hoặc hư hỏng để trừ tồn và ghi lịch sử kiểm soát.
- **Cảnh báo hạn dùng:** Phân mức cảnh báo gồm `DA_HET_HAN` (đã hết hạn), `KHAN_CAP` (cận hạn mức khẩn cấp) và `SAP_HET_HAN` (sắp hết hạn).
- **Cảnh báo tồn thấp:** Phát hiện các thuốc có tổng tồn khả dụng thấp hơn ngưỡng `min-stock` để lập kế hoạch nhập hàng hoặc điều chuyển bổ sung.
