# BE-96, BE-97 và BE-107 — Báo cáo doanh thu, lợi nhuận và xuất tệp

Tài liệu ghi phạm vi, API, tệp code, cách kiểm thử và giới hạn của ba chức năng Report Service.

## Phạm vi triển khai

| Mã | Kết quả |
|---|---|
| BE-96 | Tổng hợp hóa đơn `COMPLETED` theo ngày/tháng/quý/năm, chi nhánh, nhân viên và phương thức thanh toán. |
| BE-97 | Tính doanh thu ròng, giá vốn từ snapshot `InvoiceDetailLots.CostBaseAtSale` và lợi nhuận theo thuốc hoặc nhóm thuốc. |
| BE-107 | Xuất báo cáo doanh thu/lợi nhuận thành `.xlsx` hoặc `.pdf`; dữ liệu Unicode của PDF cần font có hỗ trợ tiếng Việt. |

## API

Các API nội bộ của Report nhận prefix `/api/v1/reports`; Gateway công khai prefix `/api/reports` và rewrite tới Report Service. Tất cả request cần JWT hợp lệ và `X-Branch-Id` phù hợp quyền tài khoản.

| Method | Đường dẫn qua Gateway | Quyền | Ý nghĩa |
|---|---|---|---|
| GET | `/api/reports/revenue?from=2026-12-01&to=2026-12-31&groupBy=month&branchId=2&paymentMethod=CASH` | AD, SP | Báo cáo doanh thu. `groupBy`: `day`, `month`, `quarter`, `year`; lọc thanh toán tùy chọn. SP luôn bị giới hạn vào chi nhánh đang chọn. |
| GET | `/api/reports/profit?from=2026-12-01&to=2026-12-31&branchId=2&groupBy=drug` | AD | Báo cáo lợi nhuận theo thuốc; dùng `groupBy=group` để tổng hợp theo nhóm. AD bỏ `branchId` để xem toàn chuỗi. |
| GET | `/api/reports/export?report=revenue&from=2026-12-01&to=2026-12-31&format=xlsx&groupBy=month` | AD, SP | Tải báo cáo doanh thu dạng Excel hoặc PDF (`format=pdf`). |
| GET | `/api/reports/export?report=profit&from=2026-12-01&to=2026-12-31&format=pdf&groupBy=group` | AD | Tải báo cáo lợi nhuận theo nhóm thuốc. |

`from` và `to` bắt buộc theo `YYYY-MM-DD`; ngày kết thúc không được trước ngày bắt đầu. Response API thường là mảng JSON các dòng dữ liệu. Export trả đúng MIME type và `Content-Disposition` dạng tệp đính kèm.

## Các tệp code/config/test đã thay đổi

| Tệp | Tác dụng |
|---|---|
| `report-service/app/repositories/ReportRepository.java` | Truy vấn SQL Server bằng prepared statement; chỉ lấy hóa đơn hoàn tất; tổng hợp doanh thu và giá vốn theo dữ liệu snapshot. `costComplete` chỉ đúng khi từng dòng có tổng lượng phân bổ lô khớp chính xác lượng bán. |
| `report-service/app/services/ReportService.java` | Kiểm tra ngày, kiểu nhóm kỳ doanh thu/nhóm lợi nhuận và phương thức thanh toán trước khi gọi repository. |
| `report-service/app/services/ReportExportService.java` | Sinh workbook Excel và PDF; ghi số thành ô số và dùng font Unicode nhúng cho PDF. Tìm font từ `REPORT_PDF_FONT_PATH`, rồi thử Arial/DejaVu Sans trên hệ điều hành. |
| `report-service/app/controllers/ReportController.java` | Áp quyền AD/SP, giới hạn chi nhánh theo `BranchContext`, trả JSON/file với status và content type phù hợp. Lợi nhuận chỉ dành cho AD. |
| `report-service/conf/routes` | Đăng ký API doanh thu, lợi nhuận, export. |
| `report-service/conf/application.conf`, `application.dev.conf`, `report-service/build.sbt` | Nạp cấu hình dev cho launcher local, JWT filter, shared security context và thư viện JWT để xác thực trực tiếp tại Report Service, không chỉ dựa vào Gateway. |
| `api-gateway/conf/application.conf` | Thêm `/api/reports` route rewrite và role rule. |
| `api-gateway/test/services/GatewayRouteConfigTest.java` | Kiểm tra route Report tới đúng service/prefix và role. |
| `report-service/test/services/ReportServiceTest.java`, `ReportExportServiceTest.java`, `report-service/test/repositories/ReportRepositoryTest.java` | Kiểm tra validation ngày/nhóm, nội dung Excel/PDF Unicode, và điều kiện SQL bảo đảm tổng lượng phân bổ khớp lượng bán ở từng dòng. |

## Cấu hình font PDF

Nếu không tìm thấy font Unicode ở vị trí mặc định, đặt biến môi trường trước khi chạy Report Service. Ví dụ PowerShell:

```powershell
$env:REPORT_PDF_FONT_PATH = "C:\Windows\Fonts\arial.ttf"
```

Không commit font thương mại hoặc tài nguyên có bản quyền vào repository. Khi không có font phù hợp, export PDF trả lỗi rõ ràng thay vì tạo tệp chữ tiếng Việt bị hỏng.

## Kiểm thử

Chạy trong thư mục service:

```powershell
Set-Location .\report-service
sbt -batch test
```

Kiểm thử Gateway:

```powershell
Set-Location ..\api-gateway
sbt -batch "testOnly services.GatewayRouteConfigTest"
```

Kiểm thử tích hợp qua Postman cần SQL Server có schema, Consul passing, migration/schema gốc và invoice/dòng hàng/lô đã bán thật. Kết quả kiểm thử tự động không thay thế kiểm thử SQL Server thực tế.

## Giới hạn cần biết

- Doanh thu chỉ tính hóa đơn `COMPLETED`; số tiền lấy từ `Invoices.TotalAmount` và giá vốn từ snapshot lô bán. Báo cáo không tự sửa dữ liệu hóa đơn thiếu tổng tiền.
- Lợi nhuận bị trả `cost=null`, `profit=null`, `costComplete=false` khi không có đủ snapshot giá vốn cho tất cả dòng của thuốc/nhóm; cần đối soát dữ liệu trước khi công bố con số đó.
- PDF phụ thuộc font Unicode hệ thống hoặc `REPORT_PDF_FONT_PATH`.
- Phạm vi hiện tại chưa tính điều chỉnh do trả/hủy vào báo cáo lợi nhuận; cần chốt quy tắc kế toán và nguồn sự kiện trả hàng trước khi mở rộng.
- Cần xác minh end-to-end trên SQL Server + Consul thật; không đánh dấu đã chạy nếu mới chỉ qua unit test/build.