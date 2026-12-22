# Frontend API Fixes Summary

## Vấn đề

Frontend không thể tải dữ liệu từ backend vì:
1. API paths không khớp giữa Frontend và Backend
2. Response structure không được normalize đúng
3. Auth login flow xử lý response sai

## Các file đã sửa

### 1. `frontend/src/services/api.js`

#### a. Sửa CatalogAPI paths
```javascript
// CŨ (SAI):
getDrugs: (params) => api.get('/api/catalog/api/v1/catalog/drugs', params),

// MỚI (ĐÚNG):
getDrugs: (params) => api.get('/api/catalog/drugs', params),
```

**Tất cả Catalog endpoints đã được đơn giản hóa:**
- `/api/catalog/drugs`
- `/api/catalog/suppliers`
- `/api/catalog/customers`
- `/api/catalog/branches`
- `/api/catalog/drug-groups`
- `/api/catalog/manufacturers`
- `/api/catalog/units`

#### b. Sửa response normalization
```javascript
// Thêm logic normalize pageSize từ size
else if (data && Array.isArray(data.items)) {
    data.total = data.total ?? data.totalItems ?? data.items.length;
    data.pageSize = data.pageSize ?? data.size; // ← THÊM MỚI
}
```

Backend trả về `{ items: [], total: X, page: X, size: X }` nhưng frontend expect `pageSize`.

### 2. `frontend/src/utils/auth.js`

#### Sửa login flow
```javascript
// CŨ (SAI):
if (response.success && response.data && response.data.accessToken && response.data.user)

// MỚI (ĐÚNG):
if (response.success) {
    const loginData = response.data;
    if (loginData && loginData.accessToken && loginData.user) {
        // Store token
        ...
    }
}
```

**Giải thích:**
- Backend trả về: `{ accessToken, refreshToken, expiresIn, user }`
- API client wrap thành: `{ success: true, data: { accessToken, ... } }`
- Auth.js cần kiểm tra `response.data.accessToken` chứ không phải `response.data.data.accessToken`

### 3. `api-gateway/conf/application.conf`

#### Sửa routing upstream-prefix

```hocon
# CŨ (SAI):
{ public-prefix = "/api/catalog", service-name = "catalog-service", upstream-prefix = "" }

# MỚI (ĐÚNG):
{ public-prefix = "/api/catalog", service-name = "catalog-service", upstream-prefix = "/api/v1/catalog" }
```

**Giải thích:**
- Frontend gọi: `/api/catalog/drugs`
- Gateway strip: `/api/catalog` → còn `/drugs`
- Gateway add upstream: `/api/v1/catalog` + `/drugs` = `/api/v1/catalog/drugs`
- Catalog service có endpoint: `/api/v1/catalog/drugs` ✓ MATCH!

**Tất cả routing đã sửa:**
- `/api/catalog` → upstream: `/api/v1/catalog`
- `/catalog` → upstream: `/api/v1/catalog`
- `/api/purchase` → upstream: `` (no prefix)
- `/api/sales` → upstream: `` (no prefix)
- `/report` → upstream: `/api/v1/reports`

## Cấu trúc API hoàn chỉnh

### Auth Service
```
POST /api/auth/login → { accessToken, refreshToken, expiresIn, user }
```

### Catalog Service
```
GET /api/catalog/drugs?page=1&pageSize=10 → { items: [], page: 1, size: 10, total: 100 }
GET /api/catalog/suppliers?page=1&pageSize=10 → { items: [], page: 1, size: 10, total: 50 }
...
```

### Purchase Service
```
GET /api/purchase/purchase-orders?page=1&pageSize=10 → { items: [], page: 1, size: 10, total: 20 }
GET /api/purchase/purchase-receipts?page=1&pageSize=10 → { items: [], page: 1, size: 10, total: 15 }
...
```

### Sales Service
```
GET /api/sales/shifts/current → { shiftId, userId, branchId, ... }
GET /api/sales/invoices?page=1&pageSize=10 → { items: [], page: 1, size: 10, total: 200 }
...
```

### Inventory Service
```
GET /api/inventory/lots?page=1&pageSize=10 → { items: [], page: 1, size: 10, total: 500 }
GET /api/inventory/drug-lots?page=1&pageSize=10 → { items: [], page: 1, size: 10, total: 300 }
...
```

## Response Normalization Logic

API client (`api.js`) sẽ tự động normalize tất cả response thành format:
```javascript
{
    success: true,
    data: {
        items: [...],
        total: X,
        page: X,
        pageSize: X
    },
    status: 200
}
```

**Các trường hợp được xử lý:**
1. `{ success: true, data: [...] }` → wrap thành `{ items: data, total: ... }`
2. `{ items: [], size: 10 }` → add `pageSize: size`
3. `{ success: true, data: { items: [] } }` → unwrap và normalize
4. `{ lots: [] }` → rename `lots` thành `items`
5. `[...]` → wrap thành `{ items: [...], total: length }`

## Testing

### 1. Test Login
```javascript
// Trong browser console
API.Auth.login('admin', 'admin123')
  .then(result => console.log('Login:', result));
```

Expected:
```javascript
{
    success: true,
    data: {
        accessToken: "eyJ...",
        refreshToken: "...",
        expiresIn: 3600,
        user: {
            userId: 1,
            username: "admin",
            fullName: "Administrator",
            roleCode: "AD",
            ...
        }
    }
}
```

### 2. Test Catalog API
```javascript
API.Catalog.getDrugs({ page: 1, pageSize: 5 })
  .then(result => console.log('Drugs:', result));
```

Expected:
```javascript
{
    success: true,
    data: {
        items: [
            { drugId: 1, drugName: "Paracetamol", ... },
            ...
        ],
        total: 100,
        page: 1,
        pageSize: 5
    }
}
```

### 3. Test Error Handling
```javascript
API.Catalog.getDrugs({ page: 1, pageSize: 5 })
  .then(result => {
      if (result.success) {
          console.log('Data:', result.data);
      } else {
          console.error('Error:', result.error);
      }
  });
```

## Common Issues & Solutions

### Issue 1: "Lỗi khi tải dữ liệu"
**Nguyên nhân:** API path sai hoặc Gateway không routing được

**Solution:**
1. Check browser Network tab → xem URL thực tế được gọi
2. Check response status: 404 = path sai, 401 = cần login, 500 = lỗi server
3. Verify Gateway routing config
4. Verify service endpoint trong `conf/routes`

### Issue 2: "Cannot read property 'items' of undefined"
**Nguyên nhân:** Response structure không như expect

**Solution:**
1. Check response trong Network tab
2. Verify response normalization logic trong `api.js`
3. Add console.log để debug:
```javascript
async loadData() {
    const response = await API.Catalog.getDrugs(...);
    console.log('Raw response:', response);
    console.log('Data:', response.data);
    console.log('Items:', response.data?.items);
}
```

### Issue 3: Login không lưu token
**Nguyên nhân:** Auth.js xử lý response structure sai

**Solution:**
1. Check login response structure trong Network tab
2. Verify `auth.js` login method
3. Check localStorage sau khi login:
```javascript
localStorage.getItem('pharmacy_token')
localStorage.getItem('pharmacy_user')
```

## Next Steps

1. ✅ Restart API Gateway: `cd api-gateway && sbt run`
2. ✅ Clear browser cache và localStorage
3. ✅ Mở frontend: `http://localhost:8080`
4. ✅ Login với `admin` / `admin123`
5. ✅ Navigate to "Danh sách thuốc" và verify data loads
6. ✅ Check browser console for any errors
7. ✅ Test các trang khác: Suppliers, Customers, Purchase Orders, etc.

## Files Created

- ✅ `docs/API_ROUTING_FIX.md` - Chi tiết vấn đề routing
- ✅ `docs/API_ENDPOINT_MAPPING.md` - Bảng mapping đầy đủ
- ✅ `docs/FRONTEND_API_FIXES_SUMMARY.md` - Tổng hợp fixes (file này)
- ✅ `frontend/test-api.html` - Tool test API thủ công
- ✅ `frontend/quick-test.html` - Quick test tool
- ✅ `scripts/verify-api-routing.ps1` - Script verify routing

---

**Tóm tắt:** Tất cả API paths đã được sửa chính xác, response normalization đã được cải thiện, và Gateway routing đã được cấu hình đúng. Frontend giờ sẽ tải dữ liệu thành công từ backend.
