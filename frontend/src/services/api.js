/**
 * API Client for Pharmacy Management System
 * Handles all HTTP requests to backend services through API Gateway
 */

class APIClient {
    constructor() {
        this.baseURL = CONFIG.API_BASE_URL;
        this.defaultHeaders = {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        };
    }

    /**
     * Get authorization headers with JWT token
     */
    getAuthHeaders() {
        const token = localStorage.getItem(CONFIG.AUTH.TOKEN_KEY);
        const user = JSON.parse(localStorage.getItem(CONFIG.AUTH.USER_KEY) || '{}');
        const branchId = localStorage.getItem(CONFIG.AUTH.BRANCH_KEY);
        
        const headers = { ...this.defaultHeaders };
        
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }
        
        if (user.userId) {
            headers['X-User-Id'] = user.userId;
        }
        
        if (branchId) {
            headers['X-Branch-Id'] = branchId;
        }
        
        return headers;
    }

    /**
     * Make HTTP request
     */
    async request(endpoint, options = {}) {
        const url = `${this.baseURL}${endpoint}`;
        const config = {
            ...options,
            headers: {
                ...this.getAuthHeaders(),
                ...options.headers
            }
        };

        try {
            const response = await fetch(url, config);
            
            // Handle 401 Unauthorized - redirect to login
            if (response.status === 401) {
                localStorage.clear();
                window.location.href = '/index.html';
                throw new Error('Phiên đăng nhập đã hết hạn');
            }
            
            // Handle 403 Forbidden
            if (response.status === 403) {
                throw new Error('Bạn không có quyền thực hiện thao tác này');
            }
            
            // Try to parse JSON response
            const contentType = response.headers.get('content-type');
            let data;
            
            if (contentType && contentType.includes('application/json')) {
                data = await response.json();
            } else {
                data = await response.text();
            }
            
            if (!response.ok) {
                throw new Error(data.message || data.error || `HTTP ${response.status}: ${response.statusText}`);
            }
            
            return { success: true, data, status: response.status };
            
        } catch (error) {
            console.error('API Error:', error);
            return { 
                success: false, 
                error: error.message || 'Có lỗi xảy ra khi kết nối đến server',
                status: error.status || 500
            };
        }
    }

    /**
     * GET request
     */
    async get(endpoint, params = {}) {
        const queryString = new URLSearchParams(params).toString();
        const url = queryString ? `${endpoint}?${queryString}` : endpoint;
        return this.request(url, { method: 'GET' });
    }

    /**
     * POST request
     */
    async post(endpoint, data = {}) {
        return this.request(endpoint, {
            method: 'POST',
            body: JSON.stringify(data)
        });
    }

    /**
     * PUT request
     */
    async put(endpoint, data = {}) {
        return this.request(endpoint, {
            method: 'PUT',
            body: JSON.stringify(data)
        });
    }

    /**
     * PATCH request
     */
    async patch(endpoint, data = {}) {
        return this.request(endpoint, {
            method: 'PATCH',
            body: JSON.stringify(data)
        });
    }

    /**
     * DELETE request
     */
    async delete(endpoint) {
        return this.request(endpoint, { method: 'DELETE' });
    }

    /**
     * Download file (Excel, PDF, etc)
     */
    async download(endpoint, params = {}, filename = 'download.xlsx') {
        const queryString = new URLSearchParams(params).toString();
        const url = `${this.baseURL}${endpoint}?${queryString}`;
        
        try {
            const response = await fetch(url, {
                method: 'GET',
                headers: this.getAuthHeaders()
            });
            
            if (!response.ok) {
                throw new Error('Không thể tải file');
            }
            
            const blob = await response.blob();
            const downloadUrl = window.URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = downloadUrl;
            a.download = filename;
            document.body.appendChild(a);
            a.click();
            a.remove();
            window.URL.revokeObjectURL(downloadUrl);
            
            return { success: true };
            
        } catch (error) {
            console.error('Download Error:', error);
            return { success: false, error: error.message };
        }
    }
}

// Create singleton instance
const api = new APIClient();

/**
 * Auth API
 */
const AuthAPI = {
    login: (username, password) => 
        api.post('/api/auth/login', { usernameOrEmail: username, password }),
    
    logout: () => 
        api.post('/api/auth/logout'),
    
    me: () => 
        api.get('/api/auth/me'),
    
    changePassword: (oldPassword, newPassword) => 
        api.put('/api/auth/change-password', { oldPassword, newPassword }),
    
    updateProfile: (profile) => 
        api.put('/api/auth/profile', profile)
};

/**
 * Catalog API
 */
const CatalogAPI = {
    // Drugs
    getDrugs: (params) => 
        api.get('/api/v1/catalog/drugs', params),
    
    getDrug: (id) => 
        api.get(`/api/v1/catalog/drugs/${id}`),
    
    getDrugByBarcode: (barcode) => 
        api.get(`/api/v1/catalog/drugs/by-barcode/${barcode}`),
    
    createDrug: (drug) => 
        api.post('/api/v1/catalog/drugs', drug),
    
    updateDrug: (id, drug) => 
        api.put(`/api/v1/catalog/drugs/${id}`, drug),
    
    deleteDrug: (id) => 
        api.delete(`/api/v1/catalog/drugs/${id}`),
    
    // Suppliers
    getSuppliers: (params) => 
        api.get('/api/v1/catalog/suppliers', params),
    
    getSupplier: (id) => 
        api.get(`/api/v1/catalog/suppliers/${id}`),
    
    createSupplier: (supplier) => 
        api.post('/api/v1/catalog/suppliers', supplier),
    
    updateSupplier: (id, supplier) => 
        api.put(`/api/v1/catalog/suppliers/${id}`, supplier),
    
    // Customers
    getCustomers: (params) => 
        api.get('/api/v1/catalog/customers', params),
    
    getCustomer: (id) => 
        api.get(`/api/v1/catalog/customers/${id}`),
    
    createCustomer: (customer) => 
        api.post('/api/v1/catalog/customers', customer),
    
    updateCustomer: (id, customer) => 
        api.put(`/api/v1/catalog/customers/${id}`, customer),
    
    // Branches
    getBranches: () => 
        api.get('/api/v1/catalog/branches'),
    
    getBranch: (id) => 
        api.get(`/api/v1/catalog/branches/${id}`),
    
    // Drug Groups
    getDrugGroups: () => 
        api.get('/api/v1/catalog/drug-groups'),
    
    // Manufacturers
    getManufacturers: () => 
        api.get('/api/v1/catalog/manufacturers'),
    
    // Units
    getUnits: () => 
        api.get('/api/v1/catalog/units')
};

/**
 * Purchase API
 */
const PurchaseAPI = {
    // Purchase Orders
    getOrders: (params) => 
        api.get('/purchase-orders', params),
    
    getOrder: (id) => 
        api.get(`/purchase-orders/${id}`),
    
    createOrder: (order) => 
        api.post('/purchase-orders', order),
    
    updateOrder: (id, order) => 
        api.put(`/purchase-orders/${id}`, order),
    
    getLowStockRecommendations: () => 
        api.get('/purchase-orders/recommendations/low-stock'),
    
    // Purchase Receipts
    getReceipts: (params) => 
        api.get('/purchase-receipts', params),
    
    getReceipt: (id) => 
        api.get(`/purchase-receipts/${id}`),
    
    createReceipt: (receipt) => 
        api.post('/purchase-receipts', receipt),
    
    updateReceipt: (id, receipt) => 
        api.put(`/purchase-receipts/${id}`, receipt),
    
    transitionReceipt: (id, status) => 
        api.patch(`/purchase-receipts/${id}/status`, { status }),
    
    // Supplier Payments
    getPayments: (params) => 
        api.get('/supplier-payments', params),
    
    createPayment: (payment) => 
        api.post('/supplier-payments', payment),
    
    getSupplierDebt: (supplierId) => 
        api.get(`/supplier-debt/${supplierId}`)
};

/**
 * Sales API
 */
const SalesAPI = {
    // Shifts
    openShift: (data) => 
        api.post('/shifts/open', data),
    
    closeShift: (shiftId, data) => 
        api.post(`/shifts/${shiftId}/close`, data),
    
    getCurrentShift: () => 
        api.get('/shifts/current'),
    
    getShift: (shiftId) => 
        api.get(`/shifts/${shiftId}`),
    
    // Invoices
    getDraftInvoices: () => 
        api.get('/invoices/drafts'),
    
    createInvoice: (invoice) => 
        api.post('/invoices/create', invoice),
    
    getInvoice: (id) => 
        api.get(`/invoices/${id}`),
    
    completeInvoice: (id, data) => 
        api.post(`/invoices/${id}/complete`, data),
    
    confirmPayment: (id, payment) => 
        api.post(`/invoices/${id}/payment`, payment),
    
    cancelInvoice: (id, reason) => 
        api.post(`/invoices/${id}/cancel`, { reason }),
    
    getInvoicePdf: (id) => 
        api.get(`/invoices/${id}/pdf`),
    
    // Drugs (Sales search)
    searchDrugs: (params) => 
        api.get('/drugs', params),
    
    getDrugByBarcode: (barcode) => 
        api.get(`/drugs/by-barcode/${barcode}`),
    
    // Returns
    createReturn: (returnData) => 
        api.post('/returns/create', returnData),
    
    getReturns: (invoiceId) => 
        api.get(`/returns/by-invoice/${invoiceId}`),
    
    // Prescriptions
    createPrescription: (prescription) => 
        api.post('/prescriptions/create', prescription),
    
    getPrescriptions: (params) => 
        api.get('/prescriptions', params),
    
    // Revenue
    getDailyRevenue: (branchId, date) => 
        api.get(`/revenue/daily/branch/${branchId}/date/${date}`)
};

/**
 * Inventory API
 */
const InventoryAPI = {
    // Stock
    getStockByLots: (params) => 
        api.get('/api/inventory/lots', params),
    
    getBranchDrugStock: (branchId, drugId) => 
        api.get(`/api/v1/inventory/branches/${branchId}/stock`, { drugId }),
    
    // Drug Lots
    getLots: (params) => 
        api.get('/api/drug-lots', params),
    
    getLot: (id) => 
        api.get(`/api/drug-lots/${id}`),
    
    // Stock Ledger
    getLedger: (params) => 
        api.get('/api/v1/inventory/ledger', params),
    
    // Transfers
    getTransfers: (params) => 
        api.get('/api/v1/inventory/transfers', params),
    
    getTransfer: (id) => 
        api.get(`/api/v1/inventory/transfers/${id}`),
    
    createTransfer: (transfer) => 
        api.post('/api/v1/inventory/transfers', transfer),
    
    receiveTransfer: (id, data) => 
        api.post(`/api/v1/inventory/transfers/${id}/receive`, data),
    
    // Stocktakes
    getStocktakes: (params) => 
        api.get('/api/v1/inventory/stocktakes', params),
    
    getStocktake: (id) => 
        api.get(`/api/v1/inventory/stocktakes/${id}`),
    
    createStocktake: (stocktake) => 
        api.post('/api/v1/inventory/stocktakes', stocktake),
    
    updateStocktakeItems: (id, items) => 
        api.put(`/api/v1/inventory/stocktakes/${id}/items`, { items }),
    
    completeStocktake: (id, data) => 
        api.post(`/api/v1/inventory/stocktakes/${id}/complete`, data),
    
    // Adjustments
    getAdjustments: (params) => 
        api.get('/api/v1/inventory/adjustments', params),
    
    getAdjustment: (id) => 
        api.get(`/api/v1/inventory/adjustments/${id}`),
    
    createAdjustment: (adjustment) => 
        api.post('/api/v1/inventory/adjustments', adjustment),
    
    approveAdjustment: (id, data) => 
        api.post(`/api/v1/inventory/adjustments/${id}/approve`, data),
    
    cancelAdjustment: (id, reason) => 
        api.post(`/api/v1/inventory/adjustments/${id}/cancel`, { reason }),
    
    // Alerts
    getLowStockAlerts: (params) => 
        api.get('/api/v1/inventory/alerts/low-stock', params),
    
    scanLowStock: (branchId) => 
        api.post('/api/v1/inventory/alerts/low-stock/scan', { branchId }),
    
    resolveAlert: (id, note) => 
        api.post(`/api/v1/inventory/alerts/low-stock/${id}/resolve`, { note }),
    
    getExpiryAlerts: (params) => 
        api.get('/api/v1/inventory/alerts/expiry', params),
    
    scanExpiry: (branchId) => 
        api.post('/api/v1/inventory/alerts/expiry/scan', { branchId }),
    
    // Disposals
    getDisposals: (params) => 
        api.get('/api/v1/inventory/disposals', params),
    
    createDisposal: (disposal) => 
        api.post('/api/v1/inventory/disposals', disposal)
};

/**
 * Report API
 */
const ReportAPI = {
    // Revenue & Profit
    getRevenue: (params) => 
        api.get('/api/v1/reports/revenue', params),
    
    getProfit: (params) => 
        api.get('/api/v1/reports/profit', params),
    
    // Drug Sales
    getDrugSales: (params) => 
        api.get('/api/v1/reports/drug-sales', params),
    
    // Purchase Report (NEW)
    getPurchaseReport: (params) => 
        api.get('/api/v1/reports/purchase', params),
    
    exportPurchaseReport: (params, format = 'xlsx') => 
        api.download('/api/v1/reports/purchase/export', { ...params, format }, `purchase-report.${format}`),
    
    // Supplier Debt (NEW)
    getSupplierDebtReport: (params) => 
        api.get('/api/v1/reports/supplier-debt', params),
    
    exportSupplierDebtReport: (params, format = 'xlsx') => 
        api.download('/api/v1/reports/supplier-debt/export', { ...params, format }, `supplier-debt.${format}`),
    
    // Inventory Report
    getInventoryReport: (params) => 
        api.get('/api/v1/reports/inventory', params),
    
    // Expiry Report
    getExpiryReport: (params) => 
        api.get('/api/v1/reports/expiry', params),
    
    // Transfer Report
    getTransferReport: (params) => 
        api.get('/api/v1/reports/transfers', params),
    
    // Branch Comparison
    getBranchComparison: (params) => 
        api.get('/api/v1/reports/branch-comparison', params),
    
    // Dashboard
    getDashboard: (params) => 
        api.get('/api/v1/reports/dashboard', params),
    
    // Prescription Journal
    getPrescriptionJournal: (params) => 
        api.get('/api/v1/reports/prescription-journal', params),
    
    // Generic Export
    exportReport: (report, params, format = 'xlsx') => 
        api.download('/api/v1/reports/export', { report, ...params, format }, `${report}-report.${format}`)
};

// Export APIs
if (typeof window !== 'undefined') {
    window.api = api;
    window.AuthAPI = AuthAPI;
    window.CatalogAPI = CatalogAPI;
    window.PurchaseAPI = PurchaseAPI;
    window.SalesAPI = SalesAPI;
    window.InventoryAPI = InventoryAPI;
    window.ReportAPI = ReportAPI;
}
