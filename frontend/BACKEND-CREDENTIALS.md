# Backend Credentials Setup

## ❓ Tại sao không có tài khoản mặc định?

Frontend **KHÔNG** có tài khoản hardcoded như `admin/admin123`. 

Thay vào đó, **backend auth-service** tạo tài khoản demo từ **environment variables** khi khởi động ở môi trường dev/test.

## 🔐 Tài Khoản Development/Test

Backend `auth-service` sử dụng **seeder** tự động tạo 3 tài khoản demo:

| Username | Environment Variable | Role | Mô tả |
|----------|---------------------|------|-------|
| `admin.demo` | `SEED_ADMIN_PASSWORD` | Administrator (AD) | Quản trị hệ thống |
| `warehouse.demo` | `SEED_WAREHOUSE_PASSWORD` | Warehouse (WH) | Quản lý kho |
| `pharmacist.demo` | `SEED_PHARMACIST_PASSWORD` | Sales/Pharmacist (SP) | Dược sĩ bán hàng |

## 🚀 Cách Setup Backend

### Bước 1: Set Environment Variables

**PowerShell (Windows):**
```powershell
# Di chuyển đến thư mục auth-service
cd d:\Java\PharmacyManagementSOA\auth-service

# Set các biến môi trường
$env:DATABASE_URL = "jdbc:sqlserver://localhost:1433;databaseName=PharmacyManagementSOA;encrypt=false;trustServerCertificate=true"
$env:DATABASE_USER = "sa"
$env:DATABASE_PASSWORD = "YourSqlServerPassword"
$env:JWT_SECRET = "your-secret-key-at-least-32-bytes-long-random-string"
$env:JWT_ISSUER = "auth-service"
$env:JWT_AUDIENCE = "pharmacy-management-soa"
$env:APPLICATION_SECRET = "another-secret-for-play-framework"

# Set mật khẩu cho tài khoản demo
$env:SEED_ADMIN_PASSWORD = "Admin123!"
$env:SEED_WAREHOUSE_PASSWORD = "Warehouse123!"
$env:SEED_PHARMACIST_PASSWORD = "Pharmacist123!"
```

**Bash (Linux/Mac):**
```bash
export DATABASE_URL="jdbc:sqlserver://localhost:1433;databaseName=PharmacyManagementSOA;encrypt=false;trustServerCertificate=true"
export DATABASE_USER="sa"
export DATABASE_PASSWORD="YourSqlServerPassword"
export JWT_SECRET="your-secret-key-at-least-32-bytes-long-random-string"
export JWT_ISSUER="auth-service"
export JWT_AUDIENCE="pharmacy-management-soa"
export APPLICATION_SECRET="another-secret-for-play-framework"
export SEED_ADMIN_PASSWORD="Admin123!"
export SEED_WAREHOUSE_PASSWORD="Warehouse123!"
export SEED_PHARMACIST_PASSWORD="Pharmacist123!"
```

### Bước 2: Chạy Auth Service

```powershell
# Trong thư mục auth-service
sbt run
```

Auth service sẽ:
1. Kết nối database
2. Tự động tạo/khôi phục 3 tài khoản demo với mật khẩu từ env variables
3. Lắng nghe trên port 9001

### Bước 3: Kiểm Tra

```powershell
# Health check
curl http://localhost:9001/health

# Test login
curl -X POST http://localhost:9001/api/auth/login `
  -H "Content-Type: application/json" `
  -d '{"username":"admin.demo","password":"Admin123!"}'
```

Nếu thành công, bạn sẽ nhận được response với `accessToken`.

## 🔑 Login vào Frontend

Sau khi backend đã chạy với các env variables trên:

1. Mở frontend: `http://localhost:8080`
2. Đăng nhập với:
   - **Username:** `admin.demo`
   - **Password:** `Admin123!` (hoặc giá trị bạn đã set trong `SEED_ADMIN_PASSWORD`)

## 📝 .env File (Tùy chọn)

Thay vì set manual, bạn có thể tạo file `.env` trong thư mục auth-service:

```bash
# .env file
DATABASE_URL=jdbc:sqlserver://localhost:1433;databaseName=PharmacyManagementSOA;encrypt=false;trustServerCertificate=true
DATABASE_USER=sa
DATABASE_PASSWORD=YourSqlServerPassword
JWT_SECRET=your-secret-key-at-least-32-bytes-long-random-string
JWT_ISSUER=auth-service
JWT_AUDIENCE=pharmacy-management-soa
APPLICATION_SECRET=another-secret-for-play-framework
SEED_ADMIN_PASSWORD=Admin123!
SEED_WAREHOUSE_PASSWORD=Warehouse123!
SEED_PHARMACIST_PASSWORD=Pharmacist123!
```

Rồi load bằng `dotenv` hoặc tool tương tự trước khi chạy `sbt run`.

## ⚠️ Lưu Ý Bảo Mật

### Development/Test
- ✅ Dùng mật khẩu đơn giản cho dev (như `Admin123!`)
- ✅ Seeder tự động tạo tài khoản mỗi lần restart
- ✅ Không cần lo về persistence

### Production
- ❌ **KHÔNG dùng** `SEED_*` environment variables
- ❌ **KHÔNG dùng** seeder trong production
- ✅ Tạo tài khoản thực qua Admin UI hoặc SQL scripts
- ✅ Dùng mật khẩu mạnh, encrypted secrets
- ✅ Rotate JWT secrets định kỳ
- ✅ Sử dụng TLS/HTTPS

## 🐛 Troubleshooting

### "Cannot connect to database"
- Kiểm tra SQL Server đang chạy
- Kiểm tra `DATABASE_URL` đúng
- Kiểm tra `DATABASE_USER` và `DATABASE_PASSWORD`

### "Seeder failed"
- Kiểm tra database đã có schema (`00_import_schema.sql`)
- Kiểm tra các env variables `SEED_*` đã được set
- Xem logs auth-service để biết lỗi cụ thể

### "Login failed" ở frontend
- Kiểm tra auth-service đang chạy: `curl http://localhost:9001/health`
- Kiểm tra username đúng là `admin.demo` (không phải `admin`)
- Kiểm tra password khớp với `SEED_ADMIN_PASSWORD`
- Mở DevTools Console để xem lỗi API

### "CORS error"
- Kiểm tra API Gateway đang chạy
- Kiểm tra CORS settings trong auth-service config
- Frontend phải gọi qua API Gateway (`localhost:9000`), không trực tiếp auth-service

## 📚 Tài Liệu Liên Quan

- **Auth Service README:** `auth-service/README.md`
- **Database Setup:** `docs/database/00_import_schema.sql`
- **API Gateway:** Phải chạy để frontend có thể gọi APIs
- **Frontend Config:** `frontend/src/utils/config.js`

## 🎯 Quick Reference

**Backend ports:**
- API Gateway: `9000` ← Frontend gọi vào đây
- Auth Service: `9001`
- Catalog Service: `9002`
- Sales Service: `9003`
- Purchase Service: `9004`
- Inventory Service: `9005`
- Report Service: `9006`

**Frontend:**
- Dev server: `8080` (python http.server)

**Database:**
- SQL Server: `1433`
- Database name: `PharmacyManagementSOA`

---

**Tóm lại:**
1. Backend tạo tài khoản từ ENV variables
2. Không có tài khoản hardcode
3. Mật khẩu do bạn tự set khi start backend
4. Username luôn là `admin.demo`, `warehouse.demo`, `pharmacist.demo`

**Nếu bạn không có quyền setup backend, hãy hỏi người setup backend về mật khẩu được dùng trong `SEED_ADMIN_PASSWORD`!**
