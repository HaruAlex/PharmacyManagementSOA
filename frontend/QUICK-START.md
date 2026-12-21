# Quick Start Guide

## 🚀 Get Started in 5 Minutes

### Prerequisites
- ✅ **Backend services running** on `http://localhost:9000`
  - ⚠️ **IMPORTANT:** Backend phải có env variables set (xem [BACKEND-CREDENTIALS.md](BACKEND-CREDENTIALS.md))
  - Auth service phải chạy với `SEED_ADMIN_PASSWORD` đã được set
- ✅ Modern web browser (Chrome, Firefox, Edge, Safari)
- ✅ No installation needed!

### Before You Start: Backend Credentials

**⚠️ Bạn CẦN biết mật khẩu backend!**

Frontend không có tài khoản mặc định. Bạn cần:
1. Hỏi người setup backend về giá trị `SEED_ADMIN_PASSWORD`
2. Hoặc tự setup backend theo [BACKEND-CREDENTIALS.md](BACKEND-CREDENTIALS.md)

**Username luôn là:** `admin.demo`, `warehouse.demo`, hoặc `pharmacist.demo`  
**Password là:** Giá trị từ environment variable tương ứng

### Step 1: Start the Frontend

**Option A: Using Python** (Recommended)
```bash
cd frontend
python -m http.server 8080
```

**Option B: Using Node.js**
```bash
cd frontend
npx http-server -p 8080
```

**Option C: Using PHP**
```bash
cd frontend
php -S localhost:8080
```

### Step 2: Open Your Browser

Navigate to: **http://localhost:8080**

### Step 3: Login

**Development/Test Credentials:**

Backend sử dụng seeded accounts từ environment variables. Kiểm tra file `.env` hoặc hỏi admin về mật khẩu:

```
Username: admin.demo
Password: [Giá trị từ SEED_ADMIN_PASSWORD trong .env]

Hoặc:
Username: warehouse.demo
Password: [Giá trị từ SEED_WAREHOUSE_PASSWORD]

Hoặc:
Username: pharmacist.demo  
Password: [Giá trị từ SEED_PHARMACIST_PASSWORD]
```

**Lưu ý:** Backend auth-service phải đang chạy với các biến môi trường này được set.

### Step 4: Start Using!

You'll see the main dashboard. Navigate using the sidebar menu.

## 📱 Main Features

### 1. Point of Sale (POS)
**Location:** Bán hàng → POS

**Quick Actions:**
1. Click "Mở ca làm việc" to start a shift
2. Search for drugs using the search box
3. Add items to cart
4. Enter customer info (optional)
5. Click "Thanh toán" to complete sale

**Tips:**
- Press Enter in search box for quick search
- Use barcode scanner for faster checkout
- Discount can be applied before payment

### 2. Drug Management
**Location:** Danh mục → Thuốc

**Quick Actions:**
- View all drugs: Click "Thuốc" in sidebar
- Add new drug: Click "Thêm mới" button
- Edit drug: Click edit icon in table row
- Search: Use search box at top

### 3. Inventory Check
**Location:** Tồn kho → Tồn kho

**Quick Actions:**
- View stock levels across branches
- Check low stock items
- Monitor expiry dates

### 4. Reports
**Location:** Báo cáo → Doanh thu

**Quick Actions:**
- Select date range
- Choose branch (or all)
- Click "Xem báo cáo"
- Export to Excel (coming soon)

## 🎮 Navigation

### Sidebar Menu Structure
```
📊 Tổng quan (Dashboard)
├─ 🛒 Bán hàng (Sales)
│  ├─ POS
│  ├─ Hóa đơn
│  ├─ Đơn thuốc
│  └─ Ca làm việc
├─ 📦 Nhập hàng (Purchase)
│  ├─ Đơn đặt hàng
│  ├─ Phiếu nhập
│  └─ Trả hàng NCC
├─ 📊 Tồn kho (Inventory)
│  ├─ Tồn kho
│  ├─ Lô thuốc
│  ├─ Chuyển kho
│  └─ Kiểm kê
├─ 📋 Danh mục (Catalog)
│  ├─ Thuốc
│  ├─ Nhà cung cấp
│  ├─ Khách hàng
│  └─ Chi nhánh
├─ 📈 Báo cáo (Reports)
│  └─ Doanh thu
└─ ⚙️ Quản trị (Admin)
   ├─ Người dùng
   ├─ Vai trò
   └─ Nhật ký hệ thống
```

## 🔧 Configuration

### Change API Endpoint

If your backend is not on `localhost:9000`, edit:

**File:** `src/utils/config.js`
```javascript
export const API_BASE_URL = 'http://your-server:port';
```

### Customize Settings

All settings in `src/utils/config.js`:
- API endpoints
- Page sizes
- Timeouts
- Constants

## 💡 Tips & Tricks

### Keyboard Shortcuts
- **Enter**: Submit search/form
- **Esc**: Close modal/dialog
- **Tab**: Navigate form fields

### Search Features
- **Drug search**: Search by name, code, or active ingredient
- **Barcode**: Type barcode number or scan
- **Filters**: Use dropdown filters for specific results

### Data Tables
- **Sort**: Click column headers
- **Pagination**: Change page size (10, 25, 50, 100)
- **Actions**: Hover over row for quick actions
- **Search**: Real-time search as you type

### Forms
- **Required fields**: Marked with red asterisk (*)
- **Validation**: Automatic validation on submit
- **Auto-save**: Draft saved in browser (coming soon)

## 🐛 Troubleshooting

### Can't Login?
1. Check backend is running: `http://localhost:9000/health`
2. Clear browser cache: Ctrl+Shift+Delete
3. Clear localStorage: Console → `localStorage.clear()`
4. Try different browser

### API Errors?
1. Open DevTools (F12)
2. Check Console tab for errors
3. Check Network tab for failed requests
4. Verify API endpoint in config.js

### Page Not Loading?
1. Check browser console for errors
2. Ensure all CDN resources loaded (TailwindCSS, Font Awesome, Chart.js)
3. Clear browser cache
4. Hard refresh: Ctrl+F5

### CORS Issues?
Backend must have CORS enabled for frontend origin. Contact backend administrator.

## 📚 Common Tasks

### How to Create a Sale?
1. Navigate to: Bán hàng → POS
2. If no shift is open, click "Mở ca làm việc"
3. Search and add drugs to cart
4. Optionally select customer
5. Enter amount received
6. Click "Thanh toán"
7. Print invoice (optional)

### How to Add New Drug?
1. Navigate to: Danh mục → Thuốc
2. Click "Thêm mới"
3. Fill in required fields:
   - Mã thuốc (Drug code)
   - Tên thuốc (Drug name)
   - Nhóm thuốc (Drug group)
   - Đơn vị (Unit)
   - Giá (Prices)
4. Click "Thêm mới"

### How to Check Stock?
1. Navigate to: Tồn kho → Tồn kho
2. Use search to find specific drug
3. View available quantity by branch
4. Check expiry dates in "Lô thuốc"

### How to View Reports?
1. Navigate to: Báo cáo → Doanh thu
2. Select date range (from/to)
3. Choose branch or "Tất cả"
4. Click "Xem báo cáo"
5. View charts and detailed table

### How to Manage Users?
1. Navigate to: Quản trị → Người dùng
2. View all users in table
3. Click "Thêm mới" to create user
4. Click edit icon to modify user
5. Assign roles and permissions

## 🔐 Security

### Best Practices
- ✅ Change default password immediately
- ✅ Use strong passwords (8+ chars, mixed case, numbers, symbols)
- ✅ Logout when done: Click user menu → Đăng xuất
- ✅ Don't share credentials
- ✅ Monitor audit logs regularly

### Permissions
Different roles have different access:
- **Admin**: Full access to all features
- **Manager**: Sales, inventory, reports
- **Cashier**: POS, invoice viewing only
- **Warehouse**: Inventory, stock management

## 📱 Mobile Usage

### Responsive Design
Works on all devices:
- 📱 Mobile phones (320px+)
- 📱 Tablets (768px+)
- 💻 Laptops (1024px+)
- 🖥️ Desktops (1920px+)

### Mobile Tips
- Use landscape mode for tables
- Swipe left/right to see more columns
- Tap hamburger menu (☰) to open sidebar
- Forms stack vertically on mobile

## 🎯 Next Steps

### Learn More
- Read `README.md` for detailed documentation
- Check `PAGES-STATUS.md` for feature list
- Review `IMPLEMENTATION-SUMMARY.md` for technical details

### Get Help
- Check troubleshooting section above
- Review browser console for errors
- Contact system administrator
- Refer to user manual (coming soon)

### Customize
- Modify `src/utils/config.js` for settings
- Edit `src/styles/main.css` for styling
- Create custom reports in Reports section

## 🎉 You're Ready!

Start with these common workflows:
1. ✅ Login to system
2. ✅ Open a work shift
3. ✅ Create a sale using POS
4. ✅ Check inventory levels
5. ✅ View sales reports

**Need help?** Check the troubleshooting section or contact support.

---

**Version:** 1.0.0  
**Last Updated:** 2024  
**Status:** Production Ready (Core Features)
