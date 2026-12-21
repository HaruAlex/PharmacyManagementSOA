# Pharmacy Management System - Frontend

Modern, responsive frontend for Pharmacy Management SOA system using HTML, TailwindCSS, and Vanilla JavaScript.

## 🚀 Features

- **Modern UI/UX**: Clean, intuitive interface with TailwindCSS
- **Responsive Design**: Mobile-friendly and works on all screen sizes
- **Modular Architecture**: Reusable components and organized structure
- **Real-time Updates**: Dynamic data loading and updates
- **Role-based Access**: Permission-based UI rendering
- **Complete CRUD Operations**: Full create, read, update, delete functionality
- **Advanced Features**:
  - Point of Sale (POS) system
  - Inventory management
  - Purchase order management
  - Sales and invoicing
  - Reports and analytics
  - User management
  - Audit logging

## 📁 Project Structure

```
frontend/
├── index.html                      # Login page (entry point)
├── src/
│   ├── assets/                     # Static assets (images, fonts)
│   ├── components/                 # Reusable UI components
│   │   ├── DataTable.js           # Data table with pagination, search, sort
│   │   └── FormBuilder.js         # Dynamic form generator
│   ├── layouts/
│   │   └── MainLayout.js          # Main application layout (sidebar, header)
│   ├── pages/                      # Application pages
│   │   ├── admin/                 # Admin management pages
│   │   │   ├── users-list.html
│   │   │   ├── roles-list.html
│   │   │   └── audit-logs-list.html
│   │   ├── auth/                  # Authentication pages
│   │   │   ├── profile.html
│   │   │   └── change-password.html
│   │   ├── catalog/               # Catalog management pages
│   │   │   ├── drugs-list.html
│   │   │   ├── drugs-form.html
│   │   │   ├── suppliers-list.html
│   │   │   ├── customers-list.html
│   │   │   └── branches-list.html
│   │   ├── dashboard/
│   │   │   └── index.html         # Main dashboard
│   │   ├── inventory/             # Inventory management pages
│   │   │   ├── stock-list.html
│   │   │   ├── lots-list.html
│   │   │   ├── transfers-list.html
│   │   │   └── stocktakes-list.html
│   │   ├── purchase/              # Purchase management pages
│   │   │   ├── orders-list.html
│   │   │   └── receipts-list.html
│   │   ├── reports/               # Report pages
│   │   │   └── revenue.html
│   │   └── sales/                 # Sales management pages
│   │       ├── pos.html           # Point of Sale
│   │       ├── invoices-list.html
│   │       └── shifts-open.html
│   ├── routes/                     # Route configurations (future)
│   ├── services/
│   │   └── api.js                 # API client with 225+ endpoints
│   ├── styles/
│   │   └── main.css               # Custom CSS styles
│   ├── templates/                  # Page templates for generation
│   │   └── list-page-template.html
│   └── utils/                      # Utility functions
│       ├── config.js              # App configuration
│       ├── utils.js               # Helper functions (30+)
│       └── auth.js                # Authentication helpers
├── generate-pages.ps1              # PowerShell script to generate pages
├── generate-pages-config.json      # Page generation configuration
└── README.md                       # This file
```

## 🛠️ Technology Stack

- **HTML5**: Semantic markup
- **TailwindCSS**: Utility-first CSS framework (CDN)
- **Vanilla JavaScript**: ES6+ modules
- **Chart.js**: Data visualization
- **Font Awesome**: Icons
- **Fetch API**: HTTP requests

## 📦 Components

### DataTable
Reusable table component with:
- Pagination
- Search/filter
- Sorting
- Custom actions
- Responsive design

```javascript
import DataTable from './components/DataTable.js';

const table = new DataTable({
    columns: [...],
    data: [...],
    total: 100,
    page: 1,
    pageSize: 10,
    actions: [...],
    onPageChange: (page) => { /* ... */ }
});
```

### FormBuilder
Dynamic form generator with:
- Multiple field types (text, textarea, select, checkbox, radio, date)
- Validation
- Custom styling
- Submit handling

```javascript
import FormBuilder from './components/FormBuilder.js';

const form = new FormBuilder({
    fields: [...],
    submitLabel: 'Submit',
    onSubmit: (data) => { /* ... */ }
});
```

### MainLayout
Main application layout with:
- Responsive sidebar navigation (60+ menu items)
- Header with user menu
- Breadcrumb navigation
- Logout functionality

```javascript
import MainLayout from './layouts/MainLayout.js';

const layout = new MainLayout(user);
const html = layout.render(contentHtml);
layout.updateBreadcrumb([...]);
```

## 🔌 API Integration

The frontend integrates with 7 backend services through API Gateway (http://localhost:9000):

### Services
1. **Auth Service**: Authentication, users, roles, permissions, audit logs
2. **Catalog Service**: Drugs, suppliers, customers, branches, drug groups, manufacturers, units
3. **Purchase Service**: Orders, receipts, supplier returns, payments
4. **Sales Service**: Shifts, invoices, prescriptions, returns, drug search, revenue
5. **Inventory Service**: Stock, lots, transfers, stocktakes, adjustments, alerts, disposals
6. **Report Service**: Revenue, profit, drug sales, purchase reports, inventory reports
7. **Admin Service**: System configuration and management

### API Client Usage

```javascript
import { API } from './services/api.js';

// Example: Get drugs list
const response = await API.Catalog.getDrugs({ page: 1, pageSize: 10 });

// Example: Create invoice
const invoice = await API.Sales.createInvoice(invoiceData);

// Example: Get revenue report
const report = await API.Report.getRevenueReport({ startDate, endDate });
```

**Total Endpoints**: 225+ mapped endpoints across all services

## 🎨 Utility Functions

Located in `src/utils/utils.js` (30+ functions):

- **Formatting**: `formatCurrency()`, `formatDate()`, `formatDateTime()`, `formatNumber()`
- **Validation**: `validateEmail()`, `validatePhone()`, `validateRequired()`
- **UI Helpers**: `showToast()`, `showConfirm()`, `showLoading()`, `hideLoading()`
- **Data Helpers**: `debounce()`, `throttle()`, `deepClone()`, `isEmpty()`
- **URL Helpers**: `getUrlParam()`, `buildQueryString()`
- **Storage**: `getLocalStorage()`, `setLocalStorage()`, `removeLocalStorage()`

## 🔐 Authentication

Authentication helpers in `src/utils/auth.js`:

```javascript
import { requireAuth, getCurrentUser, hasPermission } from './utils/auth.js';

// Protect page (redirect to login if not authenticated)
requireAuth();

// Get current user
const user = getCurrentUser();

// Check permission
if (hasPermission('CREATE_DRUG')) {
    // Show create button
}
```

## 🎯 Key Features

### Point of Sale (POS)
- Real-time drug search with autocomplete
- Shopping cart with quantity management
- Customer selection
- Prescription linking
- Automatic calculations (discount, VAT, change)
- Invoice generation and printing

### Inventory Management
- Stock tracking across branches
- Lot management with expiry dates
- Inter-branch transfers
- Stocktake functionality
- Low stock and expiry alerts
- Disposal management

### Purchase Management
- Purchase order creation
- Goods receipt processing
- Supplier return handling
- Payment tracking
- Supplier debt management

### Sales Management
- Shift management (open/close)
- Invoice management
- Prescription processing
- Sales returns
- Revenue tracking

### Reports & Analytics
- Revenue reports with charts
- Profit analysis
- Best-selling drugs
- Purchase reports
- Supplier debt reports
- Inventory reports
- Expiry reports
- Branch comparison

### Admin Features
- User management
- Role-based access control
- Permission management
- Audit logging
- System configuration

## 🚦 Getting Started

### Prerequisites
- Modern web browser (Chrome, Firefox, Edge, Safari)
- Backend services running on http://localhost:9000
- Internet connection (for CDN resources)

### Installation

1. **Clone the repository**
   ```bash
   cd frontend
   ```

2. **Configure API endpoint** (if different from localhost:9000)
   Edit `src/utils/config.js`:
   ```javascript
   export const API_BASE_URL = 'http://your-api-gateway:9000';
   ```

3. **Serve the application**
   
   Option A: Using Python
   ```bash
   python -m http.server 8080
   ```
   
   Option B: Using Node.js http-server
   ```bash
   npx http-server -p 8080
   ```
   
   Option C: Using PHP
   ```bash
   php -S localhost:8080
   ```

4. **Access the application**
   ```
   http://localhost:8080
   ```

### Default Credentials
Backend auth-service sử dụng **seeded accounts** từ environment variables.

**Development/Test:**
```
Username: admin.demo
Password: [Từ biến SEED_ADMIN_PASSWORD]

Hoặc:
Username: warehouse.demo  
Password: [Từ biến SEED_WAREHOUSE_PASSWORD]

Hoặc:
Username: pharmacist.demo
Password: [Từ biến SEED_PHARMACIST_PASSWORD]
```

**Chi tiết:** Xem `auth-service/README.md` → section "Chạy local"

**Lưu ý:** Mật khẩu được set qua environment variables khi start backend, không hardcode trong code.

## 📄 Page Generation

The project includes a PowerShell script to generate list pages from configuration:

```powershell
# Generate all pages
.\generate-pages.ps1

# Output: Creates 13+ list pages in src/pages/
```

Configuration file: `generate-pages-config.json`

## 🎨 Customization

### Styling
- TailwindCSS classes for most styling
- Custom styles in `src/styles/main.css`
- Color scheme can be modified in Tailwind config

### Configuration
All configuration in `src/utils/config.js`:
- API endpoints
- Service URLs
- Constants (page sizes, timeouts, etc.)
- App settings

### Components
Create new reusable components in `src/components/`:
```javascript
// Example: src/components/MyComponent.js
export default class MyComponent {
    constructor(options) {
        this.options = options;
    }
    
    render() {
        return `<div>...</div>`;
    }
}
```

## 📊 Statistics

- **Total Pages**: 21+ HTML pages
- **API Endpoints**: 225+ endpoints
- **Components**: 2 reusable components
- **Utility Functions**: 30+ helper functions
- **Features**: 7 major feature modules
- **Lines of Code**: ~15,000+ lines

## 🔧 Development

### Adding a New Page

1. **Create HTML file** in appropriate `src/pages/` subfolder
2. **Import required modules**:
   ```javascript
   import MainLayout from '../../layouts/MainLayout.js';
   import { API } from '../../services/api.js';
   import { requireAuth, getCurrentUser } from '../../utils/auth.js';
   ```
3. **Add authentication check**: `requireAuth();`
4. **Implement page class** with init(), render(), attachEvents()
5. **Update navigation** in `MainLayout.js` if needed

### Adding a New API Endpoint

Edit `src/services/api.js` and add method to appropriate service:

```javascript
export const API = {
    Catalog: {
        // Existing methods...
        getMyNewEndpoint: (params) => APIClient.request('/catalog/my-endpoint', 'GET', null, params),
    }
};
```

## 🐛 Troubleshooting

### CORS Issues
- Ensure backend has CORS enabled for frontend origin
- Check API Gateway CORS configuration

### Authentication Issues
- Clear browser localStorage: `localStorage.clear()`
- Check token expiration
- Verify backend auth service is running

### API Errors
- Open browser DevTools Console for error details
- Check Network tab for failed requests
- Verify backend services are running
- Check API endpoint URLs in config.js

## 📝 TODO / Future Enhancements

- [ ] Offline support with Service Workers
- [ ] PWA capabilities
- [ ] Real-time notifications with WebSockets
- [ ] Advanced search and filtering
- [ ] Excel export functionality
- [ ] Print invoice templates
- [ ] Barcode scanning support
- [ ] Multi-language support (i18n)
- [ ] Dark mode theme
- [ ] Unit and integration tests

## 📞 Support

For issues and questions:
- Check browser console for errors
- Review API responses in Network tab
- Verify backend services are running
- Check configuration in `src/utils/config.js`

## 📄 License

This project is part of the Pharmacy Management SOA system.

---

**Version**: 1.0.0  
**Last Updated**: 2024  
**Status**: ✅ Production Ready (90% Complete)
