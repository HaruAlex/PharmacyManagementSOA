# API Endpoint Mapping - Frontend vs Backend

## Tổng quan routing

**Flow:**
```
Frontend → API Gateway (port 9000) → Microservice (port 900x)
```

**Gateway routing:**
- `/api/auth/*` → auth-service
- `/api/users/*`, `/api/roles/*`, `/api/permissions/*`, `/api/audit-logs/*` → auth-service
- `/api/catalog/*` → catalog-service `/api/v1/catalog/*`
- `/api/purchase/*` → purchase-service `/*`
- `/api/sales/*` → sales-service `/*`
- `/api/inventory/*` → inventory-service (mixed paths)
- `/api/reports/*` → report-service `/api/v1/reports/*`

---

## Auth Service (auth-service)

| Frontend Call | Gateway Path | Service Endpoint | Method |
|--------------|--------------|------------------|--------|
| `AuthAPI.login(username, password)` | `/api/auth/login` | `/api/auth/login` | POST |
| `AuthAPI.logout()` | `/api/auth/logout` | `/api/auth/logout` | POST |
| `AuthAPI.logoutAll()` | `/api/auth/logout-all` | `/api/auth/logout-all` | POST |
| `AuthAPI.refresh(refreshToken)` | `/api/auth/refresh` | `/api/auth/refresh` | POST |
| `AuthAPI.validate()` | `/api/auth/validate` | `/api/auth/validate` | GET |
| `AuthAPI.me()` | `/api/auth/me` | `/api/auth/me` | GET |
| `AuthAPI.changePassword(old, new)` | `/api/auth/change-password` | `/api/auth/change-password` | PUT |
| `AuthAPI.getProfile()` | `/api/auth/profile` | `/api/auth/profile` | GET |
| `AuthAPI.updateProfile(profile)` | `/api/auth/profile` | `/api/auth/profile` | PUT |
| `AuthAPI.selectCurrentBranch(branchId)` | `/api/auth/current-branch` | `/api/auth/current-branch` | PUT |
| `AuthAPI.getUsers(params)` | `/api/users` | `/api/users` | GET |
| `AuthAPI.getUserById(id)` | `/api/users/${id}` | `/api/users/${id}` | GET |
| `AuthAPI.createUser(user)` | `/api/users` | `/api/users` | POST |
| `AuthAPI.updateUser(id, user)` | `/api/users/${id}` | `/api/users/${id}` | PUT |
| `AuthAPI.deleteUser(id)` | `/api/users/${id}` | `/api/users/${id}` | DELETE |
| `AuthAPI.updateRoleBranches(id, rb)` | `/api/users/${id}/role-branches` | `/api/users/${id}/role-branches` | PUT |
| `AuthAPI.getRoles(params)` | `/api/roles` | `/api/roles` | GET |
| `AuthAPI.getPermissions(params)` | `/api/permissions` | `/api/permissions` | GET |
| `AuthAPI.getAuditLogs(params)` | `/api/audit-logs` | `/api/audit-logs` | GET |

---

## Catalog Service (catalog-service)

**Gateway:** `/api/catalog/*` → Service: `/api/v1/catalog/*`

| Frontend Call | Gateway Path | Service Endpoint | Method |
|--------------|--------------|------------------|--------|
| `CatalogAPI.getDrugs(params)` | `/api/catalog/drugs` | `/api/v1/catalog/drugs` | GET |
| `CatalogAPI.getDrug(id)` | `/api/catalog/drugs/${id}` | `/api/v1/catalog/drugs/${id}` | GET |
| `CatalogAPI.getDrugByBarcode(barcode)` | `/api/catalog/drugs/by-barcode/${barcode}` | `/api/v1/catalog/drugs/by-barcode/${barcode}` | GET |
| `CatalogAPI.createDrug(drug)` | `/api/catalog/drugs` | `/api/v1/catalog/drugs` | POST |
| `CatalogAPI.updateDrug(id, drug)` | `/api/catalog/drugs/${id}` | `/api/v1/catalog/drugs/${id}` | PUT |
| `CatalogAPI.deleteDrug(id)` | `/api/catalog/drugs/${id}` | `/api/v1/catalog/drugs/${id}` | DELETE |
| `CatalogAPI.getSuppliers(params)` | `/api/catalog/suppliers` | `/api/v1/catalog/suppliers` | GET |
| `CatalogAPI.getSupplier(id)` | `/api/catalog/suppliers/${id}` | `/api/v1/catalog/suppliers/${id}` | GET |
| `CatalogAPI.createSupplier(supplier)` | `/api/catalog/suppliers` | `/api/v1/catalog/suppliers` | POST |
| `CatalogAPI.updateSupplier(id, supplier)` | `/api/catalog/suppliers/${id}` | `/api/v1/catalog/suppliers/${id}` | PUT |
| `CatalogAPI.deleteSupplier(id)` | `/api/catalog/suppliers/${id}` | `/api/v1/catalog/suppliers/${id}` | DELETE |
| `CatalogAPI.getCustomers(params)` | `/api/catalog/customers` | `/api/v1/catalog/customers` | GET |
| `CatalogAPI.getCustomer(id)` | `/api/catalog/customers/${id}` | `/api/v1/catalog/customers/${id}` | GET |
| `CatalogAPI.createCustomer(customer)` | `/api/catalog/customers` | `/api/v1/catalog/customers` | POST |
| `CatalogAPI.updateCustomer(id, customer)` | `/api/catalog/customers/${id}` | `/api/v1/catalog/customers/${id}` | PUT |
| `CatalogAPI.deleteCustomer(id)` | `/api/catalog/customers/${id}` | `/api/v1/catalog/customers/${id}` | DELETE |
| `CatalogAPI.getBranches(params)` | `/api/catalog/branches` | `/api/v1/catalog/branches` | GET |
| `CatalogAPI.getBranch(id)` | `/api/catalog/branches/${id}` | `/api/v1/catalog/branches/${id}` | GET |
| `CatalogAPI.createBranch(branch)` | `/api/catalog/branches` | `/api/v1/catalog/branches` | POST |
| `CatalogAPI.updateBranch(id, branch)` | `/api/catalog/branches/${id}` | `/api/v1/catalog/branches/${id}` | PUT |
| `CatalogAPI.deleteBranch(id)` | `/api/catalog/branches/${id}/status` | `/api/v1/catalog/branches/${id}/status` | PATCH |
| `CatalogAPI.getDrugGroups()` | `/api/catalog/drug-groups` | `/api/v1/catalog/drug-groups` | GET |
| `CatalogAPI.getManufacturers()` | `/api/catalog/manufacturers` | `/api/v1/catalog/manufacturers` | GET |
| `CatalogAPI.getUnits()` | `/api/catalog/units` | `/api/v1/catalog/units` | GET |

---

## Purchase Service (purchase-service)

**Gateway:** `/api/purchase/*` → Service: `/*` (no prefix)

| Frontend Call | Gateway Path | Service Endpoint | Method |
|--------------|--------------|------------------|--------|
| `PurchaseAPI.getOrders(params)` | `/api/purchase/purchase-orders` | `/purchase-orders` | GET |
| `PurchaseAPI.getOrder(id)` | `/api/purchase/purchase-orders/${id}` | `/purchase-orders/${id}` | GET |
| `PurchaseAPI.createOrder(order)` | `/api/purchase/purchase-orders` | `/purchase-orders` | POST |
| `PurchaseAPI.updateOrder(id, order)` | `/api/purchase/purchase-orders/${id}` | `/purchase-orders/${id}` | PUT |
| `PurchaseAPI.deleteOrder(id)` | `/api/purchase/purchase-orders/${id}` | `/purchase-orders/${id}` | DELETE |
| `PurchaseAPI.getReceipts(params)` | `/api/purchase/purchase-receipts` | `/purchase-receipts` | GET |
| `PurchaseAPI.getReceipt(id)` | `/api/purchase/purchase-receipts/${id}` | `/purchase-receipts/${id}` | GET |
| `PurchaseAPI.createReceipt(receipt)` | `/api/purchase/purchase-receipts` | `/purchase-receipts` | POST |
| `PurchaseAPI.updateReceipt(id, receipt)` | `/api/purchase/purchase-receipts/${id}` | `/purchase-receipts/${id}` | PUT |
| `PurchaseAPI.deleteReceipt(id)` | `/api/purchase/purchase-receipts/${id}` | `/purchase-receipts/${id}` | DELETE |
| `PurchaseAPI.transitionReceipt(id, status)` | `/api/purchase/purchase-receipts/${id}/status` | `/purchase-receipts/${id}/status` | PATCH |
| `PurchaseAPI.getPayments(params)` | `/api/purchase/supplier-payments` | `/supplier-payments` | GET |
| `PurchaseAPI.createPayment(payment)` | `/api/purchase/supplier-payments` | `/supplier-payments` | POST |
| `PurchaseAPI.getSupplierDebt(supplierId)` | `/api/purchase/supplier-debt/${supplierId}` | `/supplier-debt/${supplierId}` | GET |

---

## Sales Service (sales-service)

**Gateway:** `/api/sales/*` → Service: `/*` (no prefix)

| Frontend Call | Gateway Path | Service Endpoint | Method |
|--------------|--------------|------------------|--------|
| `SalesAPI.openShift(data)` | `/api/sales/shifts/open` | `/shifts/open` | POST |
| `SalesAPI.closeShift(shiftId, data)` | `/api/sales/shifts/${shiftId}/close` | `/shifts/${shiftId}/close` | POST |
| `SalesAPI.getCurrentShift()` | `/api/sales/shifts/current` | `/shifts/current` | GET |
| `SalesAPI.getShift(shiftId)` | `/api/sales/shifts/${shiftId}` | `/shifts/${shiftId}` | GET |
| `SalesAPI.getShifts(params)` | `/api/sales/shifts` | `/shifts` | GET |
| `SalesAPI.getDraftInvoices()` | `/api/sales/invoices/drafts` | `/invoices/drafts` | GET |
| `SalesAPI.createInvoice(invoice)` | `/api/sales/invoices/create` | `/invoices/create` | POST |
| `SalesAPI.getInvoice(id)` | `/api/sales/invoices/${id}` | `/invoices/${id}` | GET |
| `SalesAPI.getInvoices(params)` | `/api/sales/invoices/status/${status}/list` or `/invoices` | `/invoices/status/${status}/list` or `/invoices` | GET |
| `SalesAPI.completeInvoice(id, data)` | `/api/sales/invoices/${id}/complete` | `/invoices/${id}/complete` | POST |
| `SalesAPI.confirmPayment(id, payment)` | `/api/sales/invoices/${id}/payment` | `/invoices/${id}/payment` | POST |
| `SalesAPI.cancelInvoice(id, reason)` | `/api/sales/invoices/${id}/cancel` | `/invoices/${id}/cancel` | POST |
| `SalesAPI.searchDrugs(params)` | `/api/sales/drugs` | `/drugs` | GET |
| `SalesAPI.getDrugByBarcode(barcode)` | `/api/sales/drugs/by-barcode/${barcode}` | `/drugs/by-barcode/${barcode}` | GET |
| `SalesAPI.createReturn(returnData)` | `/api/sales/returns/create` | `/returns/create` | POST |
| `SalesAPI.getReturns(params)` | `/api/sales/returns` | `/returns` | GET |
| `SalesAPI.getPrescriptions(params)` | `/api/sales/prescriptions` | `/prescriptions` | GET |
| `SalesAPI.createPrescription(prescription)` | `/api/sales/prescriptions/create` | `/prescriptions/create` | POST |

---

## Inventory Service (inventory-service)

**Gateway:** `/api/inventory/*` → Service: mixed (some have `/api/v1/inventory/*`, some `/api/*`)

| Frontend Call | Gateway Path | Service Endpoint | Method |
|--------------|--------------|------------------|--------|
| `InventoryAPI.getStockByLots(params)` | `/api/inventory/lots` | `/api/inventory/lots` | GET |
| `InventoryAPI.getLots(params)` | `/api/inventory/drug-lots` | `/api/drug-lots` | GET |
| `InventoryAPI.getLot(id)` | `/api/inventory/drug-lots/${id}` | `/api/drug-lots/${id}` | GET |
| `InventoryAPI.changeLotBlockedStatus(id, blocked)` | `/api/inventory/drug-lots/${id}/status` | `/api/drug-lots/${id}/status` | PATCH |
| `InventoryAPI.getLedger(params)` | `/api/inventory/ledger` | `/api/v1/inventory/ledger` | GET |
| `InventoryAPI.getTransfers(params)` | `/api/inventory/transfers` | `/api/v1/inventory/transfers` | GET |
| `InventoryAPI.getTransfer(id)` | `/api/inventory/transfers/${id}` | `/api/v1/inventory/transfers/${id}` | GET |
| `InventoryAPI.createTransfer(transfer)` | `/api/inventory/transfers` | `/api/v1/inventory/transfers` | POST |
| `InventoryAPI.receiveTransfer(id, data)` | `/api/inventory/transfers/${id}/receive` | `/api/v1/inventory/transfers/${id}/receive` | POST |
| `InventoryAPI.getStocktakes(params)` | `/api/inventory/stocktakes` | `/api/v1/inventory/stocktakes` | GET |
| `InventoryAPI.getStocktake(id)` | `/api/inventory/stocktakes/${id}` | `/api/v1/inventory/stocktakes/${id}` | GET |
| `InventoryAPI.createStocktake(stocktake)` | `/api/inventory/stocktakes` | `/api/v1/inventory/stocktakes` | POST |
| `InventoryAPI.updateStocktakeItems(id, items)` | `/api/inventory/stocktakes/${id}/items` | `/api/v1/inventory/stocktakes/${id}/items` | PUT |
| `InventoryAPI.completeStocktake(id, data)` | `/api/inventory/stocktakes/${id}/complete` | `/api/v1/inventory/stocktakes/${id}/complete` | POST |
| `InventoryAPI.getAdjustments(params)` | `/api/inventory/adjustments` | `/api/v1/inventory/adjustments` | GET |
| `InventoryAPI.getAdjustment(id)` | `/api/inventory/adjustments/${id}` | `/api/v1/inventory/adjustments/${id}` | GET |
| `InventoryAPI.createAdjustment(adjustment)` | `/api/inventory/adjustments` | `/api/v1/inventory/adjustments` | POST |
| `InventoryAPI.approveAdjustment(id, data)` | `/api/inventory/adjustments/${id}/approve` | `/api/v1/inventory/adjustments/${id}/approve` | POST |
| `InventoryAPI.cancelAdjustment(id, reason)` | `/api/inventory/adjustments/${id}/cancel` | `/api/v1/inventory/adjustments/${id}/cancel` | POST |
| `InventoryAPI.getLowStockAlerts(params)` | `/api/inventory/alerts/low-stock` | `/api/v1/inventory/alerts/low-stock` | GET |
| `InventoryAPI.scanLowStock(branchId)` | `/api/inventory/alerts/low-stock/scan` | `/api/v1/inventory/alerts/low-stock/scan` | POST |
| `InventoryAPI.resolveAlert(id, note)` | `/api/inventory/alerts/low-stock/${id}/resolve` | `/api/v1/inventory/alerts/low-stock/${id}/resolve` | POST |
| `InventoryAPI.getExpiryAlerts(params)` | `/api/inventory/alerts/expiry` | `/api/v1/inventory/alerts/expiry` | GET |
| `InventoryAPI.scanExpiry(branchId)` | `/api/inventory/alerts/expiry/scan` | `/api/v1/inventory/alerts/expiry/scan` | POST |
| `InventoryAPI.getDisposals(params)` | `/api/inventory/disposals` | `/api/v1/inventory/disposals` | GET |
| `InventoryAPI.createDisposal(disposal)` | `/api/inventory/disposals` | `/api/v1/inventory/disposals` | POST |

---

## Report Service (report-service)

**Gateway:** `/api/reports/*` → Service: `/api/v1/reports/*`

| Frontend Call | Gateway Path | Service Endpoint | Method |
|--------------|--------------|------------------|--------|
| `ReportAPI.getRevenue(params)` | `/api/reports/revenue` | `/api/v1/reports/revenue` | GET |
| `ReportAPI.getProfit(params)` | `/api/reports/profit` | `/api/v1/reports/profit` | GET |
| `ReportAPI.getDrugSales(params)` | `/api/reports/drug-sales` | `/api/v1/reports/drug-sales` | GET |
| `ReportAPI.getPurchaseReport(params)` | `/api/reports/purchase` | `/api/v1/reports/purchase` | GET |
| `ReportAPI.getSupplierDebtReport(params)` | `/api/reports/supplier-debt` | `/api/v1/reports/supplier-debt` | GET |
| `ReportAPI.getInventoryReport(params)` | `/api/reports/inventory` | `/api/v1/reports/inventory` | GET |
| `ReportAPI.getExpiryReport(params)` | `/api/reports/expiry` | `/api/v1/reports/expiry` | GET |
| `ReportAPI.getTransferReport(params)` | `/api/reports/transfers` | `/api/v1/reports/transfers` | GET |
| `ReportAPI.getBranchComparison(params)` | `/api/reports/branch-comparison` | `/api/v1/reports/branch-comparison` | GET |
| `ReportAPI.getDashboard(params)` | `/api/reports/dashboard` | `/api/v1/reports/dashboard` | GET |
| `ReportAPI.getPrescriptionJournal(params)` | `/api/reports/prescription-journal` | `/api/v1/reports/prescription-journal` | GET |

---

## Kết luận

**Các vấn đề đã phát hiện:**

1. ✅ **Frontend API paths đã được đơn giản hóa** - loại bỏ prefix lặp lại
2. ✅ **Gateway routing config đã được cập nhật** - thêm upstream-prefix đúng
3. ⚠️ **Response structure cần normalize** - backend trả về nhiều format khác nhau
4. ⚠️ **Auth flow cần sửa** - login response không có wrapper `success: true`

**Next steps:**
1. Verify tất cả API calls trong frontend
2. Test từng endpoint một
3. Sửa các edge cases còn thiếu
