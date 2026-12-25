# Quy trình Bán hàng, FEFO, Đơn thuốc và Đổi trả khách hàng

## 1. Mở và đóng ca bán hàng (Shifts)

- Vai trò được phép thực hiện: `SP` và `AD`.
- Trước khi bán hàng tại quầy POS, nhân viên phải mở ca làm việc (`OPEN`) tại đúng chi nhánh đang chọn.
- **Quy tắc:** Mỗi nhân viên chỉ được có tối đa **1 ca `OPEN`** tại một thời điểm trên một chi nhánh.
- Khi kết thúc ca, nhân viên thực hiện đóng ca và nhập tiền mặt kiểm đếm thực tế để hệ thống tự tính chênh lệch so với doanh thu tiền mặt ghi nhận.

## 2. Quy tắc phân bổ lô FEFO khi bán hàng

- Khi hoàn tất hóa đơn bán hàng, hệ thống gọi Inventory để phân bổ và trừ tồn theo nguyên tắc **FEFO (First Expired, First Out)** — ưu tiên lô có hạn sử dụng gần nhất còn hiệu lực.
- Các lô đã **hết hạn** hoặc đang bị **khóa (`IsBlocked`)** sẽ bị tự động loại khỏi quá trình phân bổ bán hàng.
- Nếu tổng tồn khả dụng của các lô hợp lệ không đủ số lượng yêu cầu, giao dịch trừ tồn sẽ bị từ chối và hóa đơn không được hoàn tất.

## 3. Quy định bán thuốc kê đơn (RX / CONTROLLED)

- Đối với thuốc phân loại **`OTC`**, nhân viên có thể lập và hoàn tất hóa đơn trực tiếp.
- Đối với thuốc phân loại **`RX`** hoặc **`CONTROLLED`**, hệ thống **bắt buộc** hóa đơn phải được gắn với đơn thuốc hợp lệ trước khi hoàn tất và trừ tồn kho FEFO.
- Luồng trạng thái đơn thuốc: `DRAFT` → `APPROVED` → `DISPENSED` (hoặc `CANCELLED`).

## 4. Lập, thanh toán và hủy hóa đơn

- Luồng trạng thái hóa đơn: `DRAFT` → `PROCESSING` → `COMPLETED` (hoặc `CANCELLED`).
- Khi hoàn tất, hóa đơn lưu snapshot giá vốn (`CostBaseAtSale`) để phục vụ tính lợi nhuận chính xác về sau.
- Trạng thái thanh toán được tách riêng (`PENDING` → `PAID`) hỗ trợ các phương thức `CASH`, `BANK_TRANSFER`, `CARD`.
- **Hủy hóa đơn đã hoàn tất:** Hệ thống gọi Inventory để khôi phục tồn kho (`restore`). Hóa đơn chỉ được hủy thành công khi Inventory xác nhận đã hoàn tồn xong.

## 5. Trả hàng khách (Sales Return)

- Chỉ cho phép tạo phiếu trả hàng dựa trên hóa đơn đã **`COMPLETED`** thuộc **cùng chi nhánh**.
- Khi duyệt phiếu trả hàng, hệ thống hoàn tồn kho qua Inventory và tự động đảo ngược điểm tích lũy khách hàng (Loyalty) tương ứng.
