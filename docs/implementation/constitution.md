# Constitution — Hoàn thiện BE-51/62/71/104/106/46/47

**Phiên bản:** tối giản, dựa trên hiện trạng và convention có bằng chứng  
**Phạm vi:** định hướng cho plan/task trong `docs/implementation/`; không thay thế quyết định sản phẩm.

## Nguyên tắc bắt buộc

1. **Giữ kiến trúc hiện tại.** Đây là các bổ sung cho SOA hiện có, không viết lại service, không thay framework, không tạo Report Service mới.
2. **Không tự đổi database.** SQL Server, database dùng chung `PharmacyManagementSOA` và schema sở hữu `auth`, `catalog`, `purchase`, `inventory`, `sales` được giữ nguyên. Không truy vấn chéo sang database khác hoặc đổi kiểu ID khi chưa được duyệt.
3. **Đặt branch scope tại biên dữ liệu.** Controller/service phải truyền scope đến repository; đọc theo ID cũng phải áp chính sách. AD/WH/SP tuân theo role policy và branch semantics hiện hành; thiếu đặc tả thì phải hỏi, không nới quyền.
4. **Dữ liệu nghiệp vụ cần bền vững.** Không dùng repository in-memory làm implementation mặc định cho tồn, audit, yêu cầu/chuyển kho, điều chỉnh hay trả hàng. Dùng JDBC/SQL Server theo convention hiện có; mọi thay đổi schema phải được đưa vào schema tổng hợp và kiểm tra so sánh.
5. **Giữ tính nguyên tử và có thể truy vết.** Cập nhật trạng thái và ghi phiếu/ledger phải cùng transaction khi cùng một nghiệp vụ; thao tác có thể retry phải chống tạo trùng theo contract đã duyệt. Không để tồn âm hoặc cập nhật một phần.
6. **Không bịa API/KPI.** Routes hiện tại là nguồn chuẩn. API mới, quyền, payload, trạng thái, KPI và công thức phải được xác nhận trước khi chốt; báo cáo chỉ hiển thị chỉ số truy nguyên được về bảng/cột SQL.
7. **Bằng chứng kiểm thử theo tầng.** Unit test không thay cho xác minh SQL Server, Gateway/Consul hoặc E2E. Báo rõ command, exit code, số pass/fail/skip, môi trường và phần chưa kiểm chứng.
8. **Thay đổi tối thiểu, không đưa secret vào artifact.** Giữ quy ước cấu hình, casing/routes hiện có; collection/test dùng biến môi trường và dữ liệu kiểm thử, không lưu token/password thật.
9. **Tài liệu và implementation phải trace.** Mỗi REQ có plan item, task và kiểm thử/evidence tương ứng. Chỉ làm scope được xác nhận; nội dung TBD là blocker, không phải ủy quyền tự quyết.

## Cổng tuân thủ

- [x] Kế hoạch giữ shared SQL Server database và các schema hiện hữu.
- [x] Không yêu cầu thay đổi source code trong giai đoạn tạo artifact.
- [x] API mới/KPI còn thiếu bằng chứng được đánh dấu chờ xác nhận.
- [x] Branch scope, persistence, transaction và kiểm thử runtime được đưa thành yêu cầu/cổng rõ ràng.
