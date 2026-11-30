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
