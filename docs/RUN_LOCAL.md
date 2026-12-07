# Chạy cổng tích hợp trực tiếp trên Windows

Quy trình này chạy Consul, Gateway và sáu service (bao gồm Report) bằng
PowerShell/SBT trực tiếp trên máy; không cần container runtime.

## 1. Cài đặt điều kiện tiên quyết

### Java và SBT

- Cài JDK 17 trở lên và kiểm tra `java -version`.
- Cài SBT 1.13 trở lên và kiểm tra `sbt --version`.
- Đảm bảo `java.exe`, `sbt.bat` nằm trong `PATH`.

### Consul

1. Tải bản Windows từ [HashiCorp Consul](https://developer.hashicorp.com/consul/install).
2. Giải nén `consul.exe` vào thư mục cố định, ví dụ `C:\tools\consul`.
3. Thêm thư mục đó vào `PATH`, mở PowerShell mới và xác nhận:

   ```powershell
   consul version
   ```

`scripts/run-local.ps1` khởi động `consul agent -dev` tại `127.0.0.1:8500`.
Không dùng `-dev` cho môi trường production.

### SQL Server

1. Cài SQL Server Developer hoặc Express từ
   [Microsoft SQL Server downloads](https://www.microsoft.com/sql-server/sql-server-downloads).
2. Bật TCP/IP trong SQL Server Configuration Manager, cấu hình TCP port `1433`,
   rồi khởi động lại SQL Server. Có thể cài SSMS để quản trị, nhưng SSMS không
   phải dịch vụ cơ sở dữ liệu.
3. Import schema `PharmacyManagementSOA` theo hướng dẫn tại
   [`database/README.md`](database/README.md). Dùng database kiểm thử riêng hoặc
   backup trước khi chạy Auth: cấu hình Auth có thể seed tài khoản development.
4. Kiểm tra kết nối:

   ```powershell
   Test-NetConnection 127.0.0.1 -Port 1433
   ```

Các service dùng cùng database SQL Server theo `DATABASE_URL`,
`DATABASE_USER` và `DATABASE_PASSWORD`; các giá trị này không còn được đặt
sẵn trong cấu hình ứng dụng. Auth dev seeder dùng ba mật khẩu riêng trong
`SEED_*_PASSWORD`. Trước khi chạy, thiết lập chúng cho PowerShell process:

```powershell
$env:DATABASE_URL = "jdbc:sqlserver://127.0.0.1:1433;databaseName=PharmacyManagementSOA;encrypt=false;trustServerCertificate=true"
$env:DATABASE_USER = "sa"
$env:DATABASE_PASSWORD = "<mat-khau-local>"
$env:JWT_SECRET = "<secret-local-it-nhat-32-ky-tu>"
$env:JWT_ISSUER = "auth-service"
$env:JWT_AUDIENCE = "pharmacy-management-soa"
$env:APPLICATION_SECRET = "<secret-ung-dung-local>"
$env:SEED_ADMIN_PASSWORD = "<mat-khau-admin-demo-local>"
$env:SEED_WAREHOUSE_PASSWORD = "<mat-khau-warehouse-demo-local>"
$env:SEED_PHARMACIST_PASSWORD = "<mat-khau-pharmacist-demo-local>"
$env:AUDIT_SERVICE_TOKEN = "<secret-rieng-it-nhat-32-byte>"
$env:SALES_INVENTORY_SERVICE_TOKEN = "<secret-rieng-it-nhat-32-byte>"
```

`scripts/run-local.ps1` từ chối khởi động nếu thiếu JWT secret (tối thiểu 32
byte UTF-8), issuer, audience, application secret (tối thiểu 32 byte UTF-8),
database URL/user/password hoặc mật khẩu seeder dev; hai secret phải khác
nhau. Mọi ứng dụng nhận cùng `JWT_SECRET`, `JWT_ISSUER` và
`JWT_AUDIENCE`; chỉ Auth phát token. Tạo secret ngẫu nhiên cục bộ, không dùng
giá trị minh họa trong `.env.example`, không ghi secret thật vào repo hoặc log.
Profile `prod` còn yêu cầu `SERVICE_ADDRESS` và cấu hình database production.
Các backend còn yêu cầu `SERVICE_BIND_ADDRESS` để bind đúng interface nội bộ.

`AUDIT_SERVICE_TOKEN` là secret riêng cho luồng ghi audit nội bộ, tối thiểu 32
byte UTF-8 và không được dùng lại JWT/application secret. Launcher không bắt
buộc biến này để vẫn cho phép kiểm thử request thiếu secret; Auth từ chối ghi
audit nếu secret server chưa cấu hình. Client nghiệp vụ gửi secret này cùng
JWT gốc. Không ghi giá trị thật vào repo hoặc log.

BE-86 dùng thêm `SALES_INVENTORY_SERVICE_TOKEN` làm bearer credential riêng cho
Sales gọi trực tiếp các endpoint nội bộ Inventory qua Consul; đặt cùng một secret
ngẫu nhiên trong môi trường chạy của cả hai service. Không dùng JWT nhân viên cho
worker đối soát, không đưa token vào request từ Gateway, và không ghi token vào log.
Các bước cài migration, cấu hình retry và kiểm tra BE-86 nằm trong
[docs/BE86_DOI_SOAT_TON_KHO.md](BE86_DOI_SOAT_TON_KHO.md).

Có thể tạo secret ngẫu nhiên ngay trong PowerShell mà không in nó ra:

```powershell
$random = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$secretBytes = New-Object byte[] 48
$random.GetBytes($secretBytes)
$env:AUDIT_SERVICE_TOKEN = [Convert]::ToBase64String($secretBytes)
$random.Dispose()
```

## 2. Host whitelist và Consul address

- Gateway lắng nghe trên mọi interface (vẫn chịu host whitelist); Auth, Catalog,
  Inventory, Purchase, Sales và Report mặc định chỉ bind `127.0.0.1`. Mặc định
  local dùng `http://127.0.0.1:9000`; cổng backend không nhận kết nối từ máy
  khác, còn script tích hợp và lời gọi service-to-service trên cùng máy vẫn
  dùng được.
- `application.conf`/`application.dev.conf` dùng whitelist `localhost`,
  `127.0.0.1`, `::1` và thêm đúng `service.address` được đăng ký Consul.
- Các backend dùng `application.prod.conf` chỉ cho phép `service.address` và
  yêu cầu `SERVICE_ADDRESS` cùng `SERVICE_BIND_ADDRESS`, không có wildcard.
- `run-local.ps1` truyền cùng `-ServiceAddress` làm địa chỉ đăng ký Consul và
  địa chỉ bind cho service.
  Consul health check gọi `http://<ServiceAddress>:<port>/health`, vì vậy địa
  chỉ đăng ký và địa chỉ được whitelist trùng nhau.
- Không dùng địa chỉ bind không phải loopback nếu chưa giới hạn firewall. Khi
  triển khai nhiều host, đặt `SERVICE_BIND_ADDRESS` trên interface nội bộ và
  cấu hình `SERVICE_ADDRESS` phù hợp với từng service; chỉ cho phép Gateway
  và Consul health check qua firewall/security group tới cổng backend.
  Repository hiện không chứa cấu hình firewall.

## 3. Khởi động

Nếu chỉ cần Consul cho service được chạy riêng (không cần khởi động Gateway hay
các backend), dùng:

```powershell
.\scripts\run-local.ps1 -ConsulOnly
```

Chế độ này không yêu cầu cấu hình SQL Server/JWT và không khởi động service
SOA nào. Dừng Consul do launcher quản lý bằng:

```powershell
.\scripts\run-local.ps1 -Stop -StopPort 8500
```

Khởi động backend riêng bằng `sbt run` không tự khởi động Consul. Hãy bật
Consul trước; backend đăng ký service ngay khi khởi tạo và request có thể trả
HTTP 500 nếu Consul chưa sẵn sàng.

Chạy một Gateway duy nhất tại `9000`, cùng sáu service backend mặc định:

```powershell
.\scripts\run-local.ps1
```

| Thành phần | Cổng mặc định |
|---|---:|
| Consul UI/API | 8500 |
| Gateway chính | 9000 |
| Auth | 9001 |
| Catalog | 9002 |
| Inventory | 9003 |
| Purchase | 9004 |
| Sales | 9005 |
| Report | 9006 |

### 3.1 Tự động khởi chạy instance dự phòng

Để giám sát các service backend và tự khởi chạy instance 2 khi instance 1
không còn khỏe mạnh trong Consul:

```powershell
.\scripts\run-local.ps1 -MonitorFailover
```

Lệnh này khởi động stack như bình thường, sau đó giữ cửa sổ PowerShell để
giám sát các service chính được cấu hình trong `services.conf`. Mặc định, cứ
5 giây kiểm tra một lần; sau 2 lần liên tiếp không đồng thời đạt HTTP
`/health` và Consul `passing`, launcher khởi động instance 2 ở cổng instance 1
`+10`.
Instance dự phòng dùng build directory riêng, chờ HTTP health và trạng thái
Consul `passing`; Gateway chỉ nhận các instance khỏe qua Service Resolver.
Sau khi instance 1 hồi phục, instance 2 vẫn chạy và Consul/Gateway tiếp tục
phân phối tới các instance đang khỏe.

Có thể đổi ngưỡng giám sát:

```powershell
.\scripts\run-local.ps1 `
  -MonitorFailover `
  -FailoverPollSeconds 5 `
  -FailoverFailureThreshold 2 `
  -FailoverRetryDelaySeconds 60
```

`Ctrl+C` dừng vòng giám sát, không dừng những service đã khởi chạy; dùng
`.\scripts\run-local.ps1 -Stop` để dừng stack. Nếu cổng dự phòng đã bị một
process khác chiếm, launcher không tự kết thúc process đó. Nếu Consul không
truy cập được, cơ chế failover tạm dừng và cảnh báo thay vì khởi chạy instance
không thể đăng ký.

Đây là failover phản ứng: thời gian khôi phục còn phụ thuộc thời gian biên
dịch và khởi động JVM; request đang xử lý tại thời điểm instance lỗi có thể
thất bại và không được tự phát lại. Muốn giảm thời gian gián đoạn, có thể khởi
chạy cả hai instance từ đầu, ví dụ:

```powershell
.\scripts\run-local.ps1 `
  -AuthPorts @(9001, 9011) `
  -CatalogPorts @(9002, 9012) `
  -InventoryPorts @(9003, 9013) `
  -PurchasePorts @(9004, 9014) `
  -SalesPorts @(9005, 9015) `
  -ReportPorts @(9006, 9016) `
  -MonitorFailover
```

Launcher hiện giám sát sáu backend; Gateway vẫn chỉ có một instance tại
`9000`, còn Consul local chạy chế độ `-dev`. Vì vậy cấu hình này không phải
HA production: Gateway và Consul vẫn là điểm lỗi đơn. Môi trường production
cần Consul server cluster trên nhiều host cùng một bộ điều phối tiến trình
(ví dụ Kubernetes/Nomad hoặc Windows Service Manager); Consul tự kiểm tra
health và discovery, không tự tạo JVM process. Các backend hiện phải build
được trước khi dùng monitor; xem kết quả build/test tại báo cáo rà soát dự án.

Mỗi service bổ sung dùng cổng cách instance đầu `+10`. Ví dụ chạy hai
Inventory:

```powershell
.\scripts\run-local.ps1 -InventoryPorts @(9003, 9013)
```

Catalog instance hai là `9012` (instance đầu `9002`); thử giới hạn heap:

```powershell
.\scripts\run-local.ps1 -CatalogPorts @(9002, 9012) -MaxHeapMb 512
```

Có thể chọn profile và địa chỉ Consul health check:

```powershell
.\scripts\run-local.ps1 -Environment dev -ServiceAddress 192.168.1.25
```

Ví dụ địa chỉ LAN phía trên cũng làm service bind lên địa chỉ đó; chỉ dùng khi
đã giới hạn truy cập các cổng service. Mặc định loopback là cấu hình an toàn
cho chạy local.

Chỉ chạy một Gateway chính tại cổng `9000`; launcher từ chối cấu hình cổng
Gateway khác. Service logs nằm trong `logs\`, PID cục bộ trong `.run-local\`.

Consul UI: <http://127.0.0.1:8500/ui/>. Kiểm tra trạng thái `passing`:

```powershell
Invoke-RestMethod "http://127.0.0.1:8500/v1/health/service/inventory-service?passing=true" |
  ConvertTo-Json -Depth 8
```

## 4. Kiểm tra Gateway, failover và 503

Chạy kiểm tra prefix, xác thực, role, branch và error envelope:

```powershell
.\scripts\test-phase1-gateway.ps1
```

Script ký token kiểm thử ngắn hạn bằng `JWT_SECRET`, `JWT_ISSUER` và
`JWT_AUDIENCE` hiện có trong môi trường; secret không được in ra output. Với
hai Inventory instance, gửi đúng 10 request và kiểm tra luân phiên:

```powershell
.\scripts\test-phase1-gateway.ps1 -CheckRoundRobin -ExpectedInstances 2
```

Sau khi dừng instance `9013`, lặp lại 10 request trên instance `9003`:

```powershell
.\scripts\run-local.ps1 -Stop -StopPort 9013
.\scripts\test-phase1-gateway.ps1 -CheckRoundRobin -ExpectedInstances 1
```

Sau khi dừng instance còn lại, kiểm tra envelope 503:

```powershell
.\scripts\run-local.ps1 -Stop -StopPort 9003
.\scripts\test-phase1-gateway.ps1 -CheckUnavailable
```

Envelope lỗi chuẩn gồm đúng `success`, `code`, `message`, `requestId`. Unit
tests Gateway bao gồm 404, lỗi upstream 502 và timeout 504:

```powershell
Set-Location .\api-gateway
sbt -batch test
```

## 5. Stub tùy chọn

Stub chỉ có `/health` và endpoint đơn giản `/probe`; không chứa định tuyến hay
xác thực. Nó chỉ được khởi động khi truyền `-StartStub`. Khi cần route stub,
khởi động lại stack để Gateway chính nạp profile chỉ thêm route/role:

```powershell
.\scripts\run-local.ps1 -Stop
.\scripts\run-local.ps1 -StartStub
.\scripts\test-phase1-gateway.ps1 -CheckStub
```

Request được gửi tới `http://127.0.0.1:9000/api/stub/probe` qua Gateway chính.
Profile route nằm tại `api-gateway\conf\application.stub.conf`; không có code
Gateway riêng cho stub.

## 6. Kiểm tra audit nội bộ

Giữ stack chạy và trong cùng PowerShell process đã đặt các biến môi trường ở
trên, đăng nhập qua Gateway, không in access token ra console, rồi gọi endpoint
trực tiếp tới Auth (cổng `9001`). Endpoint `/internal/audit` không có route
trong Gateway:

```powershell
$loginBody = @{
  usernameOrEmail = "admin.demo"
  password = $env:SEED_ADMIN_PASSWORD
} | ConvertTo-Json -Compress
$login = Invoke-RestMethod -Method Post `
  -Uri "http://127.0.0.1:9000/api/auth/login" `
  -ContentType "application/json" -Body $loginBody
$jwt = $login.accessToken
if ([string]::IsNullOrWhiteSpace($jwt)) { throw "Login response did not contain accessToken." }
Write-Output "LOGIN=200 accessToken received (value not printed)"

$event = @{
  actionCode = "AUDIT_RUNTIME_PROBE"
  entityName = "AuditProbe"
  entityId = 1
  details = "manual runtime verification"
} | ConvertTo-Json -Compress
$headers = @{
  Authorization = "Bearer $jwt"
  "X-Audit-Service-Token" = $env:AUDIT_SERVICE_TOKEN
  "X-Request-Id" = "audit-runtime-probe"
}
$written = Invoke-RestMethod -Method Post `
  -Uri "http://127.0.0.1:9001/internal/audit" `
  -ContentType "application/json" -Headers $headers -Body $event
Write-Output ("AUDIT_WRITE=200 auditLogId=" + $written.auditLogId)
```

The successful request writes one harmless `AUDIT_RUNTIME_PROBE` row to the
local audit table. To confirm the server rejects a request without the service
secret, omit only `X-Audit-Service-Token`; expect HTTP 401. With a wrong secret,
expect 403. Both return `{ success, code, message, requestId }`:

```powershell
$missingSecretHeaders = @{ Authorization = "Bearer $jwt"; "X-Request-Id" = "audit-no-secret" }
try {
  Invoke-WebRequest -Method Post -Uri "http://127.0.0.1:9001/internal/audit" `
    -ContentType "application/json" -Headers $missingSecretHeaders -Body $event -UseBasicParsing
  throw "Expected the request without service secret to be rejected."
} catch {
  $response = $_.Exception.Response
  if (-not $response) { throw }
  $reader = New-Object System.IO.StreamReader($response.GetResponseStream())
  Write-Output ("MISSING_SECRET_HTTP=" + [int]$response.StatusCode)
  Write-Output $reader.ReadToEnd()
}
```

To confirm the endpoint cannot be reached through Gateway, send the same valid
headers to `http://127.0.0.1:9000/internal/audit`; expect standard HTTP 404
`ROUTE_NOT_FOUND`. The only configured path is direct service-to-service
resolution through Consul.

```powershell
try {
  Invoke-WebRequest -Method Post -Uri "http://127.0.0.1:9000/internal/audit" `
    -ContentType "application/json" -Headers $headers -Body $event -UseBasicParsing
  throw "Expected Gateway to reject the unconfigured route."
} catch {
  $response = $_.Exception.Response
  if (-not $response) { throw }
  $reader = New-Object System.IO.StreamReader($response.GetResponseStream())
  Write-Output ("GATEWAY_INTERNAL_AUDIT_HTTP=" + [int]$response.StatusCode)
  Write-Output $reader.ReadToEnd()
}
```

## 7. Cổng runtime Giai đoạn 2

Để Auth gọi Catalog bằng `HttpBranchLookupClient` thật trong profile Dev, bật
cấu hình tùy chọn dưới đây. Auth vẫn tra đích qua Consul; đặt
`SEED_ENABLE_DEV_ADMIN=false` để seeder không sửa tài khoản/chi nhánh đã có.
Chỉ bật sau khi đã kiểm tra branch assignments:

```powershell
$env:AUTH_CATALOG_BRANCH_LOOKUP_HTTP = "true"
$env:SEED_ENABLE_DEV_ADMIN = "false"
.\scripts\run-local.ps1 -Environment dev
```

Script không ghi token, mật khẩu hay secret ra output; mỗi kiểm tra in `PASS`
hoặc `FAIL` cùng HTTP status. Mặc định nó dùng các tài khoản demo ở phần 1,
cổng trực tiếp `9001`–`9005`, đồng thời in sale price và lot quantity trước/sau.
Lượt đầu không bật mutation:

```powershell
.\scripts\test-phase2-gateway.ps1 `
  -BranchAId 2 -BranchBId 3 `
  -DrugId 1 -SaleUnitId 2 `
  -AdjustmentDrugId 2 -AdjustmentLotId 3
```

Sau khi xem kết quả lượt đầu, lượt hai chỉ bật hai mutation đã được duyệt:

```powershell
.\scripts\test-phase2-gateway.ps1 `
  -BranchAId 2 -BranchBId 3 `
  -DrugId 1 -SaleUnitId 2 `
  -AdjustmentDrugId 2 -AdjustmentLotId 3 `
  -RunPriceAuditProbe -RunAdjustmentAuditProbe
```

Không bật `-RunInvoiceCancelAuditProbe`. Các probe không có fixture prescription
hoặc invoice in `SKIP`, không bị tính là `PASS`. `run-local.ps1` không khởi động
được nếu thiếu biến cấu hình. Khi một kiểm tra thất bại, script in tối đa 25
dòng log liên quan và che Bearer token, mật khẩu, JWT secret cùng audit secret.

Sau khi cập nhật schema, chỉ chạy lại nhóm kiểm tra Catalog đã lỗi và các
probe có fixture bằng chế độ sau:

```powershell
.\scripts\test-phase2-gateway.ps1 `
  -SchemaRecheckOnly `
  -BranchAId 2 -BranchBId 3 `
  -DrugId 1 -SaleUnitId 2 `
  -AdjustmentDrugId 2 -AdjustmentLotId 3 `
  -RunPriceAuditProbe
```

Chế độ này vẫn đăng nhập AD/WH/SP để lấy token; chỉ kiểm tra branch context,
AD chain-wide, cô lập branch Catalog cho WH/SP và sale-price audit. Probe
giá thay đổi giá rồi gửi thao tác khôi phục để xác minh audit. Probe
adjustment bị `SKIP` ở chế độ này vì runtime repository hiện dùng fixture
in-memory không khớp các lot trong SQL database. Không chạy probe hủy hóa đơn;
prescription cross-branch và invoice tiếp tục `SKIP` nếu không có fixture.
Không dùng chế độ này nếu chưa xác nhận fixture và chưa chấp thuận probe giá
có mutation.

## 8. Dừng

Dừng một instance theo cổng, hoặc toàn bộ process do launcher khởi động:

```powershell
.\scripts\run-local.ps1 -Stop -StopPort 9013
.\scripts\run-local.ps1 -Stop -StopPort 9100
.\scripts\run-local.ps1 -Stop
```

Lệnh dừng cổng `9100` cũng deregister đúng `gateway-stub-<ServiceAddress>-9100`
khỏi Consul.

Nếu một service không lên, xem cặp log `logs\<service>-<port>.out.log` và
`logs\<service>-<port>.err.log`. Launcher dừng chờ ngay khi process thoát và
in phần log cuối để tránh nhầm JVM đã crash với timeout HTTP.
