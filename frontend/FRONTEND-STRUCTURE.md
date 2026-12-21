# Frontend Structure - Pharmacy Management System

Dựa trên Backend APIs đã có (97/108 tasks working)

---

## 📁 Cấu Trúc Thư Mục

```
frontend/
├── index.html                 # Login page ✅ DONE
├── dashboard.html             # Dashboard chính
├── js/
│   ├── api.js                 # API client + base URL config
│   ├── auth.js                # Authentication utilities
│   ├── utils.js               # Common utilities
│   └── config.js              # App configuration
├── css/
│   └── style.css              # Custom styles
│
├── auth/                      # Authentication pages
│   ├── login.html            ✅ DONE (index.html)
│   ├── profile.html          # User profile
│   └── change-password.html  # Change password
│
├── catalog/                   # Catalog Management
│   ├── drugs/
│   │   ├── list.html         # Danh sách thuốc
│   │   ├── form.html         # Thêm/sửa thuốc
│   │   └── detail.html       # Chi tiết thuốc
│   ├── suppliers/
│   │   ├── list.html         # Danh sách NCC
│   │   ├── form.html         # Thêm/sửa NCC
│   │   └── debt.html         # Công nợ NCC
│   ├── customers/
│   │   ├── list.html         # Danh sách khách hàng
│   │   ├── form.html         # Thêm/sửa KH
│   │   └── detail.html       # Chi tiết KH + lịch sử
│   ├── branches/
│   │   ├── list.html         # Danh sách chi nhánh
│   │   └── form.html         # Thêm/sửa chi nhánh
│   ├── drug-groups.html      # Quản lý nhóm thuốc
│   ├── manufacturers.html    # Quản lý NSX
│   └── units.html            # Quản lý đơn vị tính
│
├── purchase/                  # Purchase Management
│   ├── orders/
│   │   ├── list.html         # Danh sách đơn đặt hàng
│   │   ├── form.html         # Tạo/sửa đơn đặt
│   │   └── detail.html       # Chi tiết đơn
│   ├── receipts/
│   │   ├── list.html         # Danh sách phiếu nhập
│   │   ├── form.html         # Tạo phiếu nhập
│   │   └── detail.html       # Chi tiết phiếu nhập
│   ├── supplier-returns/
│   │   ├── list.html         # Danh sách trả hàng NCC
│   │   └── form.html         # Tạo phiếu trả
│   ├── supplier-payments/
│   │   ├── list.html         # Danh sách thanh toán NCC
│   │   └── form.html         # Tạo phiếu chi
│   └── recommendations.html  # Đề xuất đặt hàng (low stock)
│
├── sales/                     # Sales Management
│   ├── pos.html              # POS bán hàng (màn hình chính)
│   ├── shifts/
│   │   ├── open.html         # Mở ca
│   │   ├── close.html        # Đóng ca
│   │   └── history.html      # Lịch sử ca
│   ├── invoices/
│   │   ├── list.html         # Danh sách hóa đơn
│   │   ├── detail.html       # Chi tiết hóa đơn
│   │   └── print.html        # In hóa đơn
│   ├── returns/
│   │   ├── list.html         # Danh sách trả hàng
│   │   └── form.html         # Tạo phiếu trả
│   ├── prescriptions/
│   │   ├── list.html         # Danh sách đơn thuốc
│   │   ├── form.html         # Lập đơn thuốc
│   │   └── detail.html       # Chi tiết đơn
│   └── revenue.html          # Doanh thu theo ca/ngày
│
├── inventory/                 # Inventory Management
│   ├── stock/
│   │   ├── list.html         # Tồn kho theo lô
│   │   ├── by-drug.html      # Tồn kho theo thuốc
│   │   └── by-branch.html    # Tồn kho theo chi nhánh
│   ├── lots/
│   │   ├── list.html         # Danh sách lô thuốc
│   │   └── detail.html       # Chi tiết lô
│   ├── transfers/
│   │   ├── list.html         # Danh sách chuyển kho
│   │   ├── form.html         # Tạo phiếu chuyển
│   │   ├── receive.html      # Nhận hàng
│   │   └── requests.html     # Yêu cầu bổ sung hàng
│   ├── stocktakes/
│   │   ├── list.html         # Danh sách kiểm kê
│   │   ├── form.html         # Tạo phiếu kiểm kê
│   │   ├── count.html        # Nhập số đếm
│   │   └── complete.html     # Hoàn tất kiểm kê
│   ├── adjustments/
│   │   ├── list.html         # Danh sách điều chỉnh
│   │   ├── form.html         # Tạo phiếu điều chỉnh
│   │   └── approve.html      # Duyệt điều chỉnh
│   ├── alerts/
│   │   ├── low-stock.html    # Cảnh báo tồn thấp
│   │   └── expiry.html       # Cảnh báo hết hạn
│   ├── disposals/
│   │   ├── list.html         # Danh sách hủy hàng
│   │   └── form.html         # Tạo phiếu hủy
│   └── ledger.html           # Thẻ kho (Stock Ledger)
│
├── reports/                   # Reports (Phase A - NEW)
│   ├── revenue.html          # Báo cáo doanh thu
│   ├── profit.html           # Báo cáo lợi nhuận
│   ├── drug-sales.html       # Thuốc bán chạy/chậm
│   ├── purchase.html         # Báo cáo nhập hàng (NEW)
│   ├── supplier-debt.html    # Báo cáo công nợ NCC (NEW)
│   ├── inventory.html        # Báo cáo tồn kho
│   ├── expiry.html           # Báo cáo hết hạn
│   ├── transfers.html        # Báo cáo chuyển kho
│   ├── branch-comparison.html # So sánh chi nhánh
│   ├── prescription-journal.html # Sổ theo dõi đơn thuốc
│   └── dashboard.html        # Dashboard báo cáo tổng hợp
│
└── admin/                     # Admin pages
    ├── users/
    │   ├── list.html         # Quản lý user
    │   └── form.html         # Thêm/sửa user
    ├── roles/
    │   ├── list.html         # Quản lý role
    │   └── permissions.html  # Gán quyền cho role
    └── audit-logs.html       # Nhật ký hệ thống
```

---

## 🎯 Các Trang Chính (Priority)

### Level 1: Core Features (Must Have)
1. ✅ **Login** (index.html) - DONE
2. **Dashboard** (dashboard.html) - Tổng quan hệ thống
3. **POS Bán Hàng** (sales/pos.html) - Màn hình bán hàng chính
4. **Quản lý thuốc** (catalog/drugs/list.html)
5. **Tồn kho** (inventory/stock/list.html)

### Level 2: Operations (Should Have)
6. **Phiếu nhập** (purchase/receipts/form.html)
7. **Hóa đơn** (sales/invoices/list.html)
8. **Chuyển kho** (inventory/transfers/list.html)
9. **Mở/Đóng ca** (sales/shifts/open.html, close.html)
10. **Khách hàng** (catalog/customers/list.html)

### Level 3: Advanced (Nice to Have)
11. **Kiểm kê** (inventory/stocktakes/list.html)
12. **Báo cáo doanh thu** (reports/revenue.html)
13. **Báo cáo nhập hàng** (reports/purchase.html) - NEW
14. **Cảnh báo tồn thấp** (inventory/alerts/low-stock.html)
15. **Quản lý user** (admin/users/list.html)

---

## 📊 Backend APIs Available

### Auth Service (14 endpoints)
✅ POST /api/auth/login
✅ POST /api/auth/logout
✅ GET /api/auth/me
✅ PUT /api/auth/profile
✅ PUT /api/auth/change-password
✅ GET /api/users
✅ POST /api/users
✅ GET /api/roles
✅ GET /api/permissions
✅ GET /api/audit-logs

### Catalog Service (40+ endpoints)
✅ GET /api/v1/catalog/drugs (search)
✅ GET /api/v1/catalog/drugs/:id
✅ POST /api/v1/catalog/drugs
✅ PUT /api/v1/catalog/drugs/:id
✅ GET /api/v1/catalog/suppliers
✅ GET /api/v1/catalog/customers
✅ GET /api/v1/catalog/branches
✅ GET /api/v1/catalog/drug-groups
✅ GET /api/v1/catalog/manufacturers
✅ GET /api/v1/catalog/units

### Purchase Service (30+ endpoints)
✅ GET /purchase-orders
✅ POST /purchase-orders
✅ GET /purchase-orders/:id
✅ POST /purchase-receipts
✅ GET /purchase-receipts
✅ POST /supplier-returns
✅ POST /supplier-payments
✅ GET /supplier-debt/:supplierId
✅ GET /purchase-orders/recommendations/low-stock

### Sales Service (60+ endpoints)
✅ POST /shifts/open
✅ POST /shifts/:id/close
✅ GET /shifts/current
✅ POST /invoices/create
✅ GET /invoices/:id
✅ POST /invoices/:id/complete
✅ POST /invoices/:id/payment
✅ POST /invoices/:id/cancel
✅ GET /invoices/drafts
✅ POST /prescriptions/create
✅ GET /prescriptions/:id
✅ POST /returns/create
✅ GET /revenue/daily/branch/:branchId/date/:date
✅ GET /drugs (Sales drug search)

### Inventory Service (50+ endpoints)
✅ GET /api/inventory/lots
✅ GET /api/drug-lots
✅ GET /api/v1/inventory/ledger
✅ POST /api/v1/inventory/transfers
✅ GET /api/v1/inventory/transfers
✅ POST /api/v1/inventory/transfers/:id/receive
✅ POST /api/v1/inventory/stocktakes
✅ GET /api/v1/inventory/stocktakes
✅ PUT /api/v1/inventory/stocktakes/:id/items
✅ POST /api/v1/inventory/stocktakes/:id/complete
✅ POST /api/v1/inventory/adjustments
✅ POST /api/v1/inventory/adjustments/:id/approve
✅ GET /api/v1/inventory/alerts/low-stock
✅ POST /api/v1/inventory/alerts/low-stock/scan
✅ GET /api/v1/inventory/alerts/expiry
✅ POST /api/v1/inventory/disposals
✅ POST /api/v1/inventory/transfer-requests

### Report Service (20+ endpoints) ⭐ NEW
✅ GET /api/v1/reports/revenue
✅ GET /api/v1/reports/profit
✅ GET /api/v1/reports/drug-sales
✅ GET /api/v1/reports/purchase (NEW)
✅ GET /api/v1/reports/purchase/export (NEW - Excel/CSV/PDF)
✅ GET /api/v1/reports/supplier-debt (NEW)
✅ GET /api/v1/reports/supplier-debt/export (NEW)
✅ GET /api/v1/reports/inventory
✅ GET /api/v1/reports/expiry
✅ GET /api/v1/reports/transfers
✅ GET /api/v1/reports/branch-comparison
✅ GET /api/v1/reports/dashboard
✅ GET /api/v1/reports/prescription-journal
✅ GET /api/v1/reports/export

---

## 🛠️ Technical Stack

### Core
- **HTML5** - Structure
- **TailwindCSS** (CDN) - Styling
- **Vanilla JavaScript** - Logic
- **Fetch API** - HTTP requests

### Libraries (Optional CDN)
- **Chart.js** - Graphs cho reports
- **DataTables** - Tables với pagination/search
- **Date-fns** - Date formatting
- **jsPDF** - Export PDF client-side
- **xlsx.js** - Excel handling

### API Integration
- Base URL: `http://localhost:9000` (API Gateway)
- Authentication: JWT Bearer token
- Headers: `X-Branch-Id`, `X-User-Id` (from token)

---

## 📋 Workflow Examples

### 1. Bán Hàng (POS)
```
sales/pos.html
  ↓
1. Scan barcode / Search drug
2. Add to cart
3. Apply discount/promotion
4. Complete invoice (trừ tồn FEFO)
5. Print invoice
```

### 2. Nhập Hàng
```
purchase/receipts/form.html
  ↓
1. Select supplier
2. Add items (drug, lot, quantity, price)
3. Submit receipt (DRAFT)
4. Approve receipt (tăng tồn)
```

### 3. Chuyển Kho
```
inventory/transfers/form.html
  ↓
1. Select source/target branch
2. Add items (drug, lot, quantity)
3. Create transfer (trừ tồn source)
4. Ship transfer
5. Receive at target (tăng tồn target)
```

### 4. Kiểm Kê
```
inventory/stocktakes/form.html
  ↓
1. Create stocktake
2. Count items (inventory/stocktakes/count.html)
3. Complete stocktake (compare system vs actual)
4. Auto-generate adjustment if discrepancy
```

---

## 🎨 UI Components Needed

### Common Components
- **Navigation** - Sidebar + top bar
- **Breadcrumb** - Current page path
- **Data Table** - List with pagination
- **Form** - Add/Edit với validation
- **Modal** - Popups
- **Search Bar** - Autocomplete
- **Date Range Picker**
- **Status Badge** - Color-coded status
- **Loading Spinner**
- **Toast Notification** - Success/error messages
- **Confirmation Dialog** - Delete/cancel actions

### Specific Components
- **Drug Selector** - Search + select drug với stock info
- **Cart** - POS cart với line items
- **Invoice Printer** - Format hóa đơn
- **Chart** - Revenue/profit graphs
- **Calendar** - Shift/appointment scheduling
- **Barcode Scanner** - Input barcode

---

## 🚀 Implementation Priority

### Phase 1: Core Pages (1-2 weeks)
1. ✅ Login (DONE)
2. Dashboard
3. POS Bán hàng
4. Quản lý thuốc (list + search)
5. Tồn kho (view by drug/lot)

### Phase 2: Operations (1-2 weeks)
6. Phiếu nhập (create + list)
7. Hóa đơn (list + detail)
8. Khách hàng (CRUD)
9. Mở/Đóng ca
10. Chuyển kho (create + list)

### Phase 3: Advanced (1-2 weeks)
11. Kiểm kê
12. Điều chỉnh tồn
13. Báo cáo (revenue, purchase, debt)
14. Cảnh báo (low stock, expiry)
15. User management

---

## 📝 Notes

- **90% APIs working** - Frontend có thể integrate ngay
- **10% test specs** - BE-32,33,35,69-73 (Inventory E2E) cần thêm service methods
- **Phase A complete** - Report Service 100% working (purchase, debt, export)
- **Responsive design** - Mobile-friendly với TailwindCSS
- **No build step** - Pure HTML/CSS/JS, deploy bằng static hosting

---

**BẠN MUỐN TÔI BẮT ĐẦU TẠO CÁI NÀO TRƯỚC?**

Khuyến nghị:
1. **Dashboard** (tổng quan)
2. **POS** (màn hình bán hàng)
3. **Quản lý thuốc** (catalog/drugs/list.html)

