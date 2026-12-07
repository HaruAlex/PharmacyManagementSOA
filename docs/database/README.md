# Hướng dẫn import cơ sở dữ liệu

## Mục đích và phạm vi

`00_import_schema.sql` là script schema tổng hợp, thay cho việc chạy lần lượt
các script khởi tạo và migration rời. Script tạo database `PharmacyManagementSOA`
nếu chưa có, tạo schema còn thiếu, tạo bảng/index/sequence còn thiếu và áp dụng
các migration `05`–`11`. Schema Inventory bao gồm `StockTransferRequests` và
`StockTransferRequestDetails` cho luồng duyệt yêu cầu và sinh phiếu chuyển kho.

Script có thể chạy lại và không xóa bảng, index hoặc dữ liệu. Tuy vậy, một số
migration có thể bổ sung/chuyển đổi dữ liệu đã có hoặc thay thế constraint đã
được định nghĩa trong migration. Hãy sao lưu database trước khi chạy trên môi
trường có dữ liệu cần giữ. Đây là script tạo/cập nhật schema, không thay thế quy
trình backup/restore dữ liệu nghiệp vụ.

Importer bổ sung các cột được quản lý bởi migration, nhưng không tự sửa mọi
khác biệt tùy ý trong bảng đã tồn tại, chẳng hạn kiểu dữ liệu hoặc constraint
khác với mã nguồn. Sau khi import, dùng `06_compare_schema_readonly.sql` để
phát hiện thiếu/thừa bảng, cột và khác biệt kiểu dữ liệu/nullability/identity;
các khác biệt còn lại cần được xem xét và xử lý riêng.

## Khôi phục khi mất database

Ứng dụng hiện dùng **một database SQL Server** tên `PharmacyManagementSOA`;
mỗi service sở hữu schema riêng (`auth`, `catalog`, `purchase`, `inventory`,
`sales`). Vì vậy không cần tạo một database riêng cho từng service.

### Có file backup `.bak`

Khôi phục file `.bak` bằng SSMS **Restore Database** để lấy lại dữ liệu thật
(tài khoản, thuốc, phiếu nhập, tồn kho, hóa đơn và lịch sử). Sau khi restore,
có thể chạy `00_import_schema.sql` để bổ sung schema theo phiên bản mã nguồn,
rồi chạy `06_compare_schema_readonly.sql`. Trước khi chạy importer trên database
đã restore, hãy sao lưu lại: một số migration có thể chuyển đổi dữ liệu hiện có
hoặc thay constraint.

### Không có file backup

Chạy `00_import_schema.sql` để tạo database và cấu trúc hiện có trong repository.
Đây chỉ là **schema rỗng**, không thể phục hồi dữ liệu nghiệp vụ đã mất. Nếu cần
dữ liệu minh họa cho dev/test, chạy thêm `02_seed_data.sql`; không dùng seed này
thay cho dữ liệu thật hoặc trên production.

## Lệnh chạy trên SQL Server

Mở PowerShell tại thư mục gốc repository và dùng `sqlcmd` với Windows
Authentication. Thay `.\SQLEXPRESS` bằng đúng instance SQL Server trên máy:

```powershell
sqlcmd -S .\SQLEXPRESS -E -d master -b -i docs\database\00_import_schema.sql
sqlcmd -S .\SQLEXPRESS -E -d PharmacyManagementSOA -b -i docs\database\02_seed_data.sql
sqlcmd -S .\SQLEXPRESS -E -d PharmacyManagementSOA -b -i docs\database\06_compare_schema_readonly.sql
```

Nếu không muốn dữ liệu mẫu, bỏ qua lệnh thứ hai. Có thể chạy các file bằng SSMS;
chạy `00_import_schema.sql` từ kết nối có quyền tạo database. Đây là T-SQL cho
SQL Server, có `USE`, `GO`, `IDENTITY`, `sys.*` và kiểu dữ liệu SQL Server.
Schema importer và data seeder chủ động đặt các SQL Server session option cần
cho thao tác với filtered index, không phụ thuộc mặc định kết nối của SSMS hoặc
`sqlcmd`.
Với SQL Authentication, dùng thông tin đăng nhập được cấp cho `sqlcmd`; không
ghi mật khẩu vào script hoặc commit vào repository.

Nếu bước so sánh báo khác biệt, không bỏ qua kết quả. Script so sánh chỉ đọc,
không thay đổi database.

## Dữ liệu mẫu tùy chọn

`02_seed_data.sql` tách riêng dữ liệu dev/test khỏi schema. Script thêm vai trò,
quyền, chi nhánh, danh mục và giá mẫu; các bản ghi được kiểm tra theo mã định
danh để có thể chạy lại mà không tạo trùng. Script không chứa tài khoản/mật khẩu
hoặc hash giả.

Auth Dev Seeder tạo tài khoản demo bằng các biến môi trường
`SEED_ADMIN_PASSWORD`, `SEED_WAREHOUSE_PASSWORD` và
`SEED_PHARMACIST_PASSWORD`. Nếu cần phiếu nhập, tồn kho và ca bán hàng mẫu,
hãy cấu hình các biến này, khởi động Auth để tạo user, rồi chạy lại
`02_seed_data.sql`; phần giao dịch mẫu sẽ được bỏ qua có thông báo nếu chưa có
`warehouse.demo`.

Không chạy dữ liệu mẫu này trên production. Dữ liệu phát sinh qua API nghiệp vụ
hoặc từ backup của hệ thống thật cần được quản lý riêng.

## Các file còn lại

`00_import_schema.sql` là file schema duy nhất cần chạy để tạo/cập nhật cấu trúc.
`06_compare_schema_readonly.sql` cũng đối chiếu hai bảng yêu cầu chuyển kho mới.
Các script khởi tạo và migration rời đã được gộp vào file này và xóa để tránh
nhầm thứ tự chạy. `02_seed_data.sql` chỉ dành cho dữ liệu mẫu;
`03_test_crud.sql`, `04_test_business.sql` và `06_compare_schema_readonly.sql`
là các script kiểm thử/đối chiếu riêng.
