# Quy trình Đặt hàng PO, Nhập kho, Trả hàng và Công nợ NCC

## 1. Đơn đặt hàng nhà cung cấp (Purchase Order - PO)

- Vai trò được phép thực hiện: `AD` và `WH`.
- Luồng trạng thái đơn đặt hàng: `DRAFT` → `SUBMITTED` → `APPROVED` (hoặc `CANCELLED`).
- Nhân viên kho có thể xem danh sách gợi ý đặt hàng tồn thấp để tạo PO nhanh cho các thuốc dưới ngưỡng `min-stock`.
- Khi hủy PO, chỉ thực hiện được ở trạng thái hợp lệ trước khi đã nhập kho hoàn tất.

## 2. Phiếu nhập hàng (Purchase Receipt)

- Phiếu nhập hàng có thể gắn với một PO đã duyệt hoặc lập trực tiếp cho nhà cung cấp hợp lệ.
- Luồng trạng thái phiếu nhập: `DRAFT` → `SUBMITTED` → `APPROVED` (hoặc `CANCELLED`).
- **Quy tắc bắt buộc khi nhập lô:** Mỗi dòng hàng phải ghi nhận số lô, hạn sử dụng và số lượng dương. Hệ thống **không cho phép** nhập các lô thuốc đã hết hạn sử dụng.
- Khi phiếu nhập được duyệt (`APPROVED`), hệ thống ghi nhận lô mới và tăng tồn kho tương ứng tại chi nhánh nhập.

## 3. Trả hàng nhà cung cấp (Supplier Return)

- Luồng trạng thái: `DRAFT` → `APPROVED` → `SHIPPED` → `COMPLETED` (hoặc `CANCELLED`).
- Hệ thống kiểm tra lô thuốc trả lại phải thuộc đúng nhà cung cấp và chi nhánh đang thao tác.
- Chỉ được phép hoàn tất trả hàng khi đủ tồn kho khả dụng của lô tương ứng (không làm âm tồn kho).

## 4. Thanh toán và công nợ nhà cung cấp

- Phương thức thanh toán hỗ trợ: Tiền mặt (`CASH`) và Chuyển khoản ngân hàng (`BANK_TRANSFER`).
- Trước khi ghi nhận thanh toán, hệ thống đối chiếu số dư công nợ hiện tại của nhà cung cấp và **chặn mọi khoản thanh toán vượt quá công nợ**.
- Nhân viên `WH` và `AD` có thể theo dõi lịch sử thanh toán và báo cáo công nợ NCC theo phạm vi quyền hạn.
