# Frontend Source Structure

## 📁 Folder Organization

```
src/
├── assets/              # Static assets
│   ├── images/         # Images, logos
│   ├── icons/          # Icon files
│   └── fonts/          # Custom fonts
│
├── components/          # Reusable UI components
│   ├── common/         # Common components (buttons, inputs, etc)
│   ├── forms/          # Form components
│   ├── tables/         # Table components
│   ├── modals/         # Modal dialogs
│   └── widgets/        # Dashboard widgets
│
├── layouts/            # Page layouts
│   ├── MainLayout.js   # Main app layout (sidebar + header)
│   ├── AuthLayout.js   # Authentication layout
│   └── PrintLayout.js  # Print-friendly layout
│
├── pages/              # Page components (organized by feature)
│   ├── auth/           # Authentication pages
│   ├── dashboard/      # Dashboard pages
│   ├── catalog/        # Catalog management pages
│   ├── purchase/       # Purchase management pages
│   ├── sales/          # Sales management pages
│   ├── inventory/      # Inventory management pages
│   ├── reports/        # Report pages
│   └── admin/          # Admin pages
│
├── routes/             # Routing configuration
│   └── router.js       # Main router
│
├── services/           # API and external services
│   ├── api.js          # API client
│   ├── auth.service.js # Auth service
│   ├── catalog.service.js
│   ├── purchase.service.js
│   ├── sales.service.js
│   ├── inventory.service.js
│   └── report.service.js
│
├── styles/             # Global styles
│   ├── main.css        # Main stylesheet
│   ├── components.css  # Component styles
│   └── utilities.css   # Utility classes
│
└── utils/              # Utility functions
    ├── config.js       # App configuration
    ├── auth.js         # Auth helpers
    ├── utils.js        # Common utilities
    ├── constants.js    # Constants
    └── validators.js   # Validation functions
```

## 🎨 Component Structure

Each component follows this pattern:

```
ComponentName/
├── ComponentName.js    # Component logic
├── ComponentName.css   # Component styles (optional)
└── index.js           # Export file
```

## 📄 Page Structure

Each page follows this pattern:

```html
<!DOCTYPE html>
<html lang="vi">
<head>
    <!-- Meta tags -->
    <title>Page Title</title>
    <script src="https://cdn.tailwindcss.com"></script>
    <link rel="stylesheet" href="/src/styles/main.css">
</head>
<body>
    <!-- Layout component loaded here -->
    <div id="app"></div>
    
    <!-- Scripts -->
    <script src="/src/utils/config.js"></script>
    <script src="/src/utils/utils.js"></script>
    <script src="/src/utils/auth.js"></script>
    <script src="/src/services/api.js"></script>
    <script src="/src/pages/[feature]/[page].js"></script>
</body>
</html>
```

## 🔗 Import Order

1. Config
2. Utils
3. Auth
4. API Services
5. Components
6. Page Logic

## 📋 Naming Conventions

- **Files**: kebab-case (e.g., `drug-list.js`)
- **Components**: PascalCase (e.g., `DrugCard`)
- **Functions**: camelCase (e.g., `getDrugList`)
- **Constants**: UPPER_SNAKE_CASE (e.g., `API_BASE_URL`)

## 🚀 Usage

All pages import from src/:

```javascript
// Import utilities
import { Utils } from '/src/utils/utils.js';

// Import API
import { CatalogAPI } from '/src/services/api.js';

// Import components
import { DataTable } from '/src/components/tables/DataTable.js';
```

## 🔗 API Contract

`src/services/api.js` là API client duy nhất cho frontend và dùng public prefix của API Gateway:

- Auth: `/api/auth`, `/api/users`, `/api/roles`, `/api/permissions`, `/api/audit-logs`
- Catalog: `/api/catalog/api/v1/catalog/...`
- Purchase: `/api/purchase/...`
- Sales: `/api/sales/...`
- Inventory: `/api/inventory/...`
- Reports: `/api/reports/...`

Các method không có route backend sẽ trả lỗi rõ ràng thay vì giả lập thành công. Khi backend bổ sung route, cập nhật đồng thời `api.js`, Gateway mapping và test contract.

