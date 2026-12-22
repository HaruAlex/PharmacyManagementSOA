# Sửa lỗi Frontend không đổ được dữ liệu

## Vấn đề

Frontend không thể lấy dữ liệu từ backend vì routing path không khớp giữa Frontend, API Gateway, và các microservices.

### Chi tiết vấn đề

**Trước khi sửa:**

1. **Frontend (api.js)** - Path lặp lại không cần thiết:
   ```javascript
   getDrugs: (params) => 
       api.get('/api/catalog/api/v1/catalog/drugs', params)
   ```
   → Gọi: `http://localhost:9000/api/catalog/api/v1/catalog/drugs`

2. **API Gateway (application.conf)** - Upstream prefix sai:
   ```hocon
   { public-prefix = "/api/catalog", service-name = "catalog-service", upstream-prefix = "" }
   ```
   → Gateway nhận: `/api/catalog/api/v1/catalog/drugs`
   → Strip prefix: `/api/catalog`
   → Gọi catalog-service với path: `/api/v1/catalog/drugs` ❌ SAI!
   → Catalog thực tế mong đợi: `/api/v1/catalog/drugs` ✓

3. **Catalog Service (routes)** - Có endpoint:
   ```
   GET /api/v1/catalog/drugs
   ```

**Vấn đề:** Gateway strip `/api/catalog` nhưng không add lại prefix `/api/v1/catalog` nên service nhận sai path!

## Giải pháp

### 1. Sửa Frontend API client (api.js)

**Loại bỏ path lặp lại**, đơn giản hóa các API calls:

```javascript
// CŨ (SAI):
getDrugs: (params) => 
    api.get('/api/catalog/api/v1/catalog/drugs', params),

// MỚI (ĐÚNG):
getDrugs: (params) => 
    api.get('/api/catalog/drugs', params),
```

**Các endpoint đã sửa:**
- ✓ Catalog API: `/api/catalog/drugs`, `/api/catalog/suppliers`, `/api/catalog/customers`, etc.
- ✓ Cấu hình admin: `/api/catalog/config`
- ✓ Drug groups, manufacturers, units đều bỏ prefix lặp lại

### 2. Sửa API Gateway routing (application.conf)

**Thêm upstream-prefix đúng** cho catalog service:

```hocon
# CŨ (SAI):
{ public-prefix = "/api/catalog", service-name = "catalog-service", upstream-prefix = "" }

# MỚI (ĐÚNG):
{ public-prefix = "/api/catalog", service-name = "catalog-service", upstream-prefix = "/api/v1/catalog" }
```

**Luồng hoạt động sau khi sửa:**
1. Frontend gọi: `http://localhost:9000/api/catalog/drugs`
2. Gateway nhận: `/api/catalog/drugs`
3. Gateway strip `/api/catalog` → còn `/drugs`
4. Gateway add upstream prefix: `/api/v1/catalog` + `/drugs` = `/api/v1/catalog/drugs`
5. Gateway gọi catalog-service: `http://catalog-service/api/v1/catalog/drugs` ✓ ĐÚNG!

**Các routing đã sửa:**

| Public Prefix | Service | Upstream Prefix | Lý do |
|--------------|---------|-----------------|-------|
| `/api/catalog` | catalog-service | `/api/v1/catalog` | Catalog có endpoint `/api/v1/catalog/*` |
| `/catalog` | catalog-service | `/api/v1/catalog` | Alias cho catalog |
| `/api/purchase` | purchase-service | `` (empty) | Purchase có endpoint `/*` trực tiếp |
| `/api/sales` | sales-service | `` (empty) | Sales có endpoint `/*` trực tiếp |
| `/report` | report-service | `/api/v1/reports` | Report có endpoint `/api/v1/reports/*` |

### 3. Các service không cần sửa

**Purchase Service (routes):**
```
POST /purchase-orders
GET  /purchase-receipts
...
```
→ Không có prefix, Gateway chuyển tiếp trực tiếp ✓

**Sales Service (routes):**
```
POST /shifts/open
GET  /invoices
...
```
→ Không có prefix, Gateway chuyển tiếp trực tiếp ✓

## Kiểm tra sau khi sửa

### 1. Restart API Gateway
```bash
cd api-gateway
sbt run
```

### 2. Mở browser console và test API
```javascript
// Trong browser console
API.Catalog.getDrugs({ page: 1, pageSize: 10 })
  .then(result => console.log('Success:', result))
  .catch(error => console.error('Error:', error));
```

### 3. Kiểm tra Network tab trong DevTools
- URL phải là: `http://localhost:9000/api/catalog/drugs?page=1&pageSize=10`
- Response status phải là: `200 OK`
- Response body phải có dữ liệu thuốc

### 4. Test các service khác
```javascript
// Purchase
API.Purchase.getOrders({ page: 1, pageSize: 10 });

// Sales
API.Sales.getInvoices({ page: 1, pageSize: 10 });

// Reports
API.Report.getRevenue({ startDate: '2024-01-01', endDate: '2024-12-31' });
```

## Tóm tắt thay đổi

| File | Thay đổi | Mục đích |
|------|----------|----------|
| `frontend/src/services/api.js` | Đơn giản hóa path từ `/api/catalog/api/v1/catalog/*` thành `/api/catalog/*` | Loại bỏ lặp lại không cần thiết |
| `api-gateway/conf/application.conf` | Thêm `upstream-prefix = "/api/v1/catalog"` cho catalog | Gateway tự động add prefix khi gọi service |

## Nguyên tắc routing

**Rule 1:** Frontend gọi Gateway với path ngắn gọn:
```
/api/{service-name}/{resource}
```

**Rule 2:** Gateway routing config:
- `public-prefix`: Path mà frontend gọi
- `upstream-prefix`: Prefix cần add trước khi gọi service
- Gateway sẽ: strip `public-prefix` → add `upstream-prefix` → gọi service

**Rule 3:** Service routes:
- Mỗi service tự định nghĩa endpoint path của mình
- Gateway phải biết upstream-prefix để map đúng

**Ví dụ:**
```
Frontend:    /api/catalog/drugs
Gateway:     public-prefix="/api/catalog", upstream-prefix="/api/v1/catalog"
→ Strip:     /drugs
→ Add:       /api/v1/catalog/drugs
Service:     GET /api/v1/catalog/drugs ✓ MATCH!
```

## Troubleshooting

### Nếu vẫn còn lỗi 404

1. Kiểm tra Gateway logs:
   ```bash
   tail -f api-gateway/logs/application.log
   ```

2. Kiểm tra service logs:
   ```bash
   tail -f catalog-service/logs/application.log
   ```

3. Verify endpoint thực tế của service:
   ```bash
   # Test trực tiếp vào service (bypass Gateway)
   curl http://localhost:9001/api/v1/catalog/drugs
   ```

4. Kiểm tra Consul UI:
   ```
   http://localhost:8500/ui/
   ```
   → Xem các service đã register chưa

### Nếu lỗi CORS

Kiểm tra `api-gateway/conf/application.conf`:
```hocon
play.filters.cors {
  allowedOrigins = ["http://localhost:3000", "http://localhost:8080"]
  allowedHttpHeaders = ["Accept", "Content-Type", "Authorization", "X-Request-Id", "X-Branch-Id"]
}
```

Frontend phải chạy ở port 8080 hoặc 3000.

---

**Updated:** 2024-01-XX
**Author:** Kiro AI Assistant
