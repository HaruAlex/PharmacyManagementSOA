# Integration report

## Status

Giai đoạn 1 được người dùng duyệt ngày 2026-11-30 kèm các vấn đề tồn đọng
dưới đây. Giai đoạn 2 đang được triển khai. Không dùng Docker/Compose.

## Prefix Catalog

`/api/catalog` là prefix công khai chuẩn. `/catalog` vẫn được giữ như alias
deprecated; không xóa hoặc đổi route cho tới khi người dùng xác nhận không còn
caller. Chi tiết mapping ở [ROUTING.md](./ROUTING.md).

## Vấn đề tồn đọng

### Catalog instance 9012

- Mã thoát được báo cáo ở lần chạy trước: `-1073740791`; chưa xác định được
  nguyên nhân native chính xác. Không tìm thấy `hs_err_pid*.log`.
- Log của một lần khởi chạy lỗi khác ghi
  `sbt.internal.ServerAlreadyBootingException` và lỗi tạo Windows named-pipe
  lock (`error 5`) khi nhiều SBT process dùng chung project directory. Chưa có
  bằng chứng đủ để khẳng định lỗi này giải thích mã thoát native nói trên.
- Workaround trong `scripts/run-local.ps1`: instance phụ dùng build directory
  riêng. Với `-MaxHeapMb 512`, Catalog `9002` và `9012` cùng lên `READY` và
  Consul health passing.

### Gateway 502/504 runtime

- Gateway unit tests xác nhận error envelope 502 `UPSTREAM_FAILURE` và 504
  `UPSTREAM_TIMEOUT`, gồm đúng `success`, `code`, `message`, `requestId`.
- Chưa có bằng chứng tái hiện 502/504 với service/upstream lỗi thật trong
  runtime. Cổng 503 khi không còn healthy instance đã được kiểm tra riêng.
- Sẽ thử kiểm tra runtime an toàn trong quá trình Giai đoạn 2; kết quả sẽ được
  ghi tại đây. Không coi unit test là bằng chứng runtime.

### Sales prescriptions branch scope

- `GET /prescriptions/:id` hiện giới hạn role ở `AD`/`SP`, nhưng truy vấn đơn
  thuốc theo ID không lọc theo branch hoặc người tạo. Vì vậy SP có thể đọc hồ
  sơ chi nhánh khác nếu biết ID; WH bị từ chối theo role.
- Cần bổ sung nguồn branch đáng tin cậy cho prescription và lọc cả truy vấn
  theo ID lẫn danh sách trước khi đóng Giai đoạn 2. Script
  `scripts/test-phase2-gateway.ps1` có probe runtime cho hồ sơ chi nhánh khác
  bằng token SP; cần cung cấp ID fixture hợp lệ. HTTP 200 là bằng chứng tái
  hiện tồn đọng, HTTP 403 cho thấy đã được khắc phục. Chưa ghi nhận kết quả
  runtime trong môi trường hiện tại.

## Cập nhật backlog BE (2026-12-07)

### Đã triển khai ở mức mã nguồn và test module

- **BE-51:** API xóa mềm Role và xóa Permission có điều kiện, audit và test Auth; `sbt -batch test` đạt 88/88.
- **BE-62:** API gợi ý thuốc dưới tồn tối thiểu, yêu cầu branch scope; Purchase đạt 12/12 test. Chưa chạy đối chiếu query trên SQL Server.
- **BE-104/106:** API so sánh chi nhánh và dashboard cùng role policy; Report đạt 29/29, Gateway đạt 3/3 test. Chưa xác minh SQL/runtime.
- **BE-71 (một phần):** Có route approve, branch scope, transaction tạo phiếu/chi tiết theo FEFO và schema request mới; Inventory đạt 120/120 test. Chưa xác minh SQL Server. Các API đọc/gửi/nhận transfer hiện hữu chưa được chứng minh tương thích với transfer sinh từ luồng này, nên chưa kết luận hoàn tất end-to-end.
- **BE-46 (một phần):** Đã tạo Postman collection/environment không chứa credential thật; JSON hợp lệ. Collection chưa chạy trên môi trường tích hợp và không có cleanup tự động.

### Chưa đạt / rủi ro còn mở

- **BE-47 chưa đạt:** Consul, Gateway, các backend và SQL Server chưa được xác minh cùng hoạt động trong lần chạy hiện tại; chưa có bằng chứng HTTP end-to-end hoặc SQL Server write/read-back. Unit test không thay thế được cổng tích hợp.
- Sales `InventoryClient` còn hai đường gọi ném `UnsupportedOperationException`; luồng FEFO Sales–Inventory chưa hoàn tất.
- Một số interface Inventory vẫn bind in-memory (low-stock alert, adjustment, Sales return, FEFO và stocktake); các chức năng đó không bền vững qua restart. Route nhận chuyển kho hiện dùng JDBC nhưng repository còn truy cập tên bảng legacy (`PhieuChuyenKho`, `ChiTietChuyenKho`, `TonKhoLo`, `LoThuoc`) không có trong schema import chuẩn, nên chưa thể coi đã tích hợp với database mới.
- Prescription chưa có branch ownership đáng tin cậy; chưa đóng rủi ro đọc cross-branch qua ID.
- Schema mới BE-71 chỉ được thêm vào `00_import_schema.sql`; chưa chạy trên database hiện hữu. Trước khi áp dụng cần sao lưu và xác minh dữ liệu legacy/request; không chạy script trên DB dùng chung như một phần test này.

### Kết quả kiểm thử và giới hạn

| Thành phần | Lệnh | Kết quả |
|---|---|---|
| Auth | `sbt -batch test` | PASS, 88/88 |
| Purchase | `sbt -batch test` | PASS, 12/12 |
| Report | `sbt -batch test` | PASS, 29/29 |
| API Gateway | `sbt -batch test` | PASS, 3/3 |
| Inventory | `sbt -batch test` | PASS, 120/120 |
| Postman collection | Parse JSON | PASS; chưa gửi request |
| SQL Server/Gateway/Consul E2E | Chưa chạy | UNVERIFIED |

Các kết quả trên là bằng chứng tại tầng module/JSON, không phải xác nhận các tính năng hoạt động trên database hay triển khai runtime.
