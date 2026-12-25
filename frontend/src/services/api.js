/**
 * API Client for Pharmacy Management System
 * Handles all HTTP requests to backend services through API Gateway
 */

import CONFIG from '../utils/config.js';

function buildQueryString(params) {
    if (!params) return '';
    const raw = new URLSearchParams();
    if (typeof params === 'string') {
        const trimmed = params.startsWith('?') ? params.slice(1) : params;
        new URLSearchParams(trimmed).forEach((value, key) => {
            if (value !== null && value !== undefined && value !== '' && value !== 'null' && value !== 'undefined') {
                raw.append(key, value);
            }
        });
    } else if (params instanceof URLSearchParams) {
        params.forEach((value, key) => {
            if (value !== null && value !== undefined && value !== '' && value !== 'null' && value !== 'undefined') {
                raw.append(key, value);
            }
        });
    } else if (typeof params === 'object') {
        Object.entries(params).forEach(([key, value]) => {
            if (value !== null && value !== undefined && value !== '' && value !== 'null' && value !== 'undefined') {
                raw.append(key, String(value));
            }
        });
    }
    return raw.toString();
}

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
    getAuthHeaders(options = {}) {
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
        
        const shouldOmitBranch = options.omitBranchHeader
            || (options.forAllBranchesIfAdmin && user.roleCode === 'AD');
        if (!shouldOmitBranch && branchId && /^\d+$/.test(String(branchId)) && Number(branchId) > 0) {
            headers['X-Branch-Id'] = String(branchId);
        }
        
        return headers;
    }

    /**
     * Make HTTP request
     */
    async request(endpoint, options = {}) {
        const { omitBranchHeader, forAllBranchesIfAdmin, ...fetchOptions } = options;
        const url = `${this.baseURL}${endpoint}`;
        const config = {
            ...fetchOptions,
            headers: {
                ...this.getAuthHeaders({ omitBranchHeader, forAllBranchesIfAdmin }),
                ...fetchOptions.headers
            }
        };

        try {
            const response = await fetch(url, config);
            
            // Handle 401 Unauthorized - redirect to login
            if (response.status === 401) {
                localStorage.clear();
                window.location.href = '/index.html';
                const err = new Error('Phiên đăng nhập đã hết hạn');
                err.status = 401;
                err.code = 'UNAUTHORIZED';
                throw err;
            }

            if (response.status === 204) {
                return { success: true, data: null, status: 204 };
            }

            // Try to parse JSON response (cũng dùng cho 403/413/415/422/429/5xx để giữ nguyên code & message)
            const contentType = response.headers.get('content-type');
            let data;

            if (contentType && contentType.includes('application/json')) {
                data = await response.json();
            } else {
                const text = await response.text();
                const trimmed = text.trim();
                if (trimmed && (trimmed.startsWith('{') || trimmed.startsWith('['))) {
                    try {
                        data = JSON.parse(trimmed);
                    } catch {
                        data = text;
                    }
                } else {
                    data = text;
                }
            }

            if (!response.ok) {
                const defaultMsg = response.status === 403
                    ? 'Bạn không có quyền thực hiện thao tác này'
                    : `HTTP ${response.status}: ${response.statusText}`;
                const err = new Error((data && typeof data === 'object' && (data.message || data.error)) || defaultMsg);
                err.status = response.status;
                err.code = (data && typeof data === 'object' && data.code) || null;
                throw err;
            }

            // Normalize response structure to { items: [], total: X, page: X, pageSize: X }
            if (data && data.success === true && Array.isArray(data.data)
                    && !Array.isArray(data.items)) {
                // Case: { success: true, data: [...] }
                data = {
                    ...data,
                    items: data.data,
                    total: data.total ?? data.totalItems ?? data.data.length,
                    page: data.page,
                    pageSize: data.pageSize ?? data.size
                };
            } else if (data && Array.isArray(data.items)) {
                // Case: { items: [...], total: X, page: X, size: X } - Backend trả về trực tiếp
                data.total = data.total ?? data.totalItems ?? data.items.length;
                data.pageSize = data.pageSize ?? data.size;
            } else if (data && data.success === true && data.data
                    && Array.isArray(data.data.items)) {
                // Case: { success: true, data: { items: [...] } }
                data = {
                    ...data,
                    ...data.data,
                    total: data.data.total ?? data.data.totalItems
                        ?? data.data.items.length,
                    pageSize: data.data.pageSize ?? data.data.size
                };
            } else if (data && Array.isArray(data.lots)) {
                // Case: { lots: [...] } - inventory lots
                data = {
                    ...data,
                    items: data.lots,
                    total: data.lotCount ?? data.lots.length
                };
            } else if (data && data.data && Array.isArray(data.data.lots)) {
                // Case: { data: { lots: [...] } }
                data = {
                    ...data,
                    ...data.data,
                    items: data.data.lots,
                    total: data.data.lotCount ?? data.data.lots.length
                };
            } else if (Array.isArray(data)) {
                // Case: [...] - direct array
                data = { items: data, total: data.length };
            }
            
            return { success: true, data, status: response.status };
            
        } catch (error) {
            console.error('API Error:', error);
            return {
                success: false,
                error: error.message || 'Có lỗi xảy ra khi kết nối đến server',
                code: error.code || null,
                status: error.status || 500
            };
        }
    }

    /**
     * GET request
     */
    async get(endpoint, params = {}, options = {}) {
        const queryString = buildQueryString(params);
        const url = queryString ? `${endpoint}?${queryString}` : endpoint;
        return this.request(url, { method: 'GET', ...options });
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
     * Multipart FormData upload (để trình duyệt tự gắn Content-Type kèm boundary)
     */
    async upload(endpoint, formData, method = 'POST', options = {}) {
        const headers = this.getAuthHeaders(options);
        delete headers['Content-Type'];
        return this.request(endpoint, {
            ...options,
            method,
            headers: {
                ...headers,
                ...(options.headers || {})
            },
            body: formData
        });
    }

    /**
     * Download file (Excel, PDF, etc)
     */
    async download(endpoint, params = {}, filename = 'download.xlsx') {
        const queryString = buildQueryString(params);
        const url = queryString ? `${this.baseURL}${endpoint}?${queryString}` : `${this.baseURL}${endpoint}`;
        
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

    async downloadPost(endpoint, data = {}, filename = 'download.pdf') {
        try {
            const response = await fetch(`${this.baseURL}${endpoint}`, {
                method: 'POST',
                headers: this.getAuthHeaders(),
                body: JSON.stringify(data)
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
            console.error('Download Post Error:', error);
            return { success: false, error: error.message };
        }
    }
}

// Create singleton instance
const api = new APIClient();

const printEntity = async (title, getter) => {
    const response = await getter();
    if (!response?.success) {
        throw new Error(response?.error || `Không thể tải dữ liệu ${title}`);
    }
    const row = response.data?.data ?? response.data;
    return api.downloadPost('/api/reports/print', {
        title,
        format: 'pdf',
        rows: [row]
    }, `${title}.pdf`);
};

/**
 * Auth API
 */
const AuthAPI = {
    login: (username, password) => 
        api.post('/api/auth/login', { usernameOrEmail: username, password }),
    
    logout: () => 
        api.post('/api/auth/logout'),

    logoutAll: () =>
        api.post('/api/auth/logout-all'),

    refresh: (refreshToken) =>
        api.post('/api/auth/refresh', { refreshToken }),

    validate: () =>
        api.get('/api/auth/validate'),
    
    me: () => 
        api.get('/api/auth/me'),
    
    changePassword: (oldPassword, newPassword) => 
        api.put('/api/auth/change-password', { oldPassword, newPassword }),
    
    updateProfile: (profile) => 
        api.put('/api/auth/profile', profile),

    getProfile: () =>
        api.get('/api/auth/profile'),

    getUsers: (params) =>
        api.get('/api/users', params),

    getUserById: (id) =>
        api.get(`/api/users/${id}`),

    createUser: (user) =>
        api.post('/api/users', user),

    updateUser: (id, user) =>
        api.put(`/api/users/${id}`, user),

    deleteUser: (id) =>
        api.delete(`/api/users/${id}`),

    getRoles: (params) =>
        api.get('/api/roles', params),

    getRoleById: (id) =>
        api.get(`/api/roles/${id}`),

    createRole: (role) =>
        api.post('/api/roles', role),

    updateRole: (id, role) =>
        api.put(`/api/roles/${id}`, role),

    deleteRole: (id) =>
        api.delete(`/api/roles/${id}`),

    getPermissions: (params) =>
        api.get('/api/permissions', params),

    getAuditLogs: (params) =>
        api.get('/api/audit-logs', params),

    selectCurrentBranch: (branchId) =>
        api.put('/api/auth/current-branch', { branchId }),

    updateRoleBranches: (id, roleBranches) =>
        api.put(`/api/users/${id}/role-branches`, roleBranches),

    lockUser: (id) => api.post(`/api/users/${id}/lock`),
    unlockUser: (id) => api.post(`/api/users/${id}/unlock`),
    activateUser: (id) => api.post(`/api/users/${id}/activate`),
    resetUserPassword: (id, password) =>
        api.post(`/api/users/${id}/reset-password`, { password })
};

/**
 * Catalog API
 */
const CatalogAPI = {
    // Drugs
    getDrugs: (params) => 
        api.get('/api/catalog/drugs', params),
    
    getDrug: (id) => 
        api.get(`/api/catalog/drugs/${id}`),
    
    getDrugByBarcode: (barcode) => 
        api.get(`/api/catalog/drugs/by-barcode/${barcode}`),
    
    createDrug: (drug) => 
        api.post('/api/catalog/drugs', drug),
    
    updateDrug: (id, drug) => 
        api.put(`/api/catalog/drugs/${id}`, drug),
    
    deleteDrug: (id) => 
        api.delete(`/api/catalog/drugs/${id}`),
    
    // Suppliers
    getSuppliers: (params) => 
        api.get('/api/catalog/suppliers', params),
    
    getSupplier: (id) => 
        api.get(`/api/catalog/suppliers/${id}`),
    
    createSupplier: (supplier) => 
        api.post('/api/catalog/suppliers', supplier),
    
    updateSupplier: (id, supplier) => 
        api.put(`/api/catalog/suppliers/${id}`, supplier),

    deleteSupplier: (id) =>
        api.delete(`/api/catalog/suppliers/${id}`),
    
    // Customers
    getCustomers: (params) => 
        api.get('/api/catalog/customers', params),
    
    getCustomer: (id) => 
        api.get(`/api/catalog/customers/${id}`),
    
    createCustomer: (customer) => 
        api.post('/api/catalog/customers', customer),
    
    updateCustomer: (id, customer) => 
        api.put(`/api/catalog/customers/${id}`, customer),

    deleteCustomer: (id) =>
        api.delete(`/api/catalog/customers/${id}`),
    
    // Branches
    getBranches: (params) =>
        api.get('/api/catalog/branches', params, { forAllBranchesIfAdmin: true }),
    
    getBranch: (id) => 
        api.get(`/api/catalog/branches/${id}`),

    createBranch: (branch) =>
        api.post('/api/catalog/branches', branch),

    updateBranch: (id, branch) =>
        api.put(`/api/catalog/branches/${id}`, branch),

    deleteBranch: (id) =>
        api.patch(`/api/catalog/branches/${id}/status`, { status: 'INACTIVE' }),
    
    // Drug Groups
    getDrugGroups: () => 
        api.get('/api/catalog/drug-groups'),
    
    // Manufacturers
    getManufacturers: () => 
        api.get('/api/catalog/manufacturers'),
    
    // Units
    getUnits: () => 
        api.get('/api/catalog/units'),

    getDrugGroup: (id) =>
        api.get(`/api/catalog/drug-groups/${id}`),
    createDrugGroup: (data) =>
        api.post('/api/catalog/drug-groups', data),
    updateDrugGroup: (id, data) =>
        api.put(`/api/catalog/drug-groups/${id}`, data),
    deleteDrugGroup: (id) =>
        api.delete(`/api/catalog/drug-groups/${id}`),

    getManufacturer: (id) =>
        api.get(`/api/catalog/manufacturers/${id}`),
    createManufacturer: (data) =>
        api.post('/api/catalog/manufacturers', data),
    updateManufacturer: (id, data) =>
        api.put(`/api/catalog/manufacturers/${id}`, data),
    deleteManufacturer: (id) =>
        api.delete(`/api/catalog/manufacturers/${id}`),

    getUnit: (id) =>
        api.get(`/api/catalog/units/${id}`),
    createUnit: (data) =>
        api.post('/api/catalog/units', data),
    updateUnit: (id, data) =>
        api.put(`/api/catalog/units/${id}`, data),
    deleteUnit: (id) =>
        api.delete(`/api/catalog/units/${id}`),

    getDrugById: (id) => CatalogAPI.getDrug(id),
    getSupplierById: (id) => CatalogAPI.getSupplier(id),
    getCustomerById: (id) => CatalogAPI.getCustomer(id),
    getBranchById: (id) => CatalogAPI.getBranch(id)
};

/**
 * Purchase API
 */
const PurchaseAPI = {
    // Purchase Orders
    getOrders: (params) => 
        api.get('/api/purchase/purchase-orders', params),
    
    getOrder: (id) => 
        api.get(`/api/purchase/purchase-orders/${id}`),
    
    createOrder: (order) => 
        api.post('/api/purchase/purchase-orders', order),
    
    updateOrder: (id, order) => 
        api.put(`/api/purchase/purchase-orders/${id}`, order),

    deleteOrder: (id) =>
        api.delete(`/api/purchase/purchase-orders/${id}`),
    
    getLowStockRecommendations: () => 
        api.get('/api/purchase/purchase-orders/recommendations/low-stock'),
    
    // Purchase Receipts
    getReceipts: (params) => 
        api.get('/api/purchase/purchase-receipts', params),
    
    getReceipt: (id) => 
        api.get(`/api/purchase/purchase-receipts/${id}`),
    
    createReceipt: (receipt) => 
        api.post('/api/purchase/purchase-receipts', receipt),
    
    updateReceipt: (id, receipt) => 
        api.put(`/api/purchase/purchase-receipts/${id}`, receipt),

    deleteReceipt: (id) =>
        api.delete(`/api/purchase/purchase-receipts/${id}`),
    
    transitionReceipt: (id, status) => 
        api.patch(`/api/purchase/purchase-receipts/${id}/status`, { status }),
    
    // Supplier Payments
    getPayments: (params) => 
        api.get('/api/purchase/supplier-payments', params),
    
    getPayment: (id) =>
        api.get(`/api/purchase/supplier-payments/${id}`),
    
    createPayment: (payment) => 
        api.post('/api/purchase/supplier-payments', payment),
    
    getSupplierDebt: (supplierId) => 
        api.get(`/api/purchase/supplier-debt/${supplierId}`),
    
    // Supplier Returns
    getSupplierReturns: (params) =>
        api.get('/api/purchase/supplier-returns', params),
    
    getSupplierReturn: (id) =>
        api.get(`/api/purchase/supplier-returns/${id}`),
    
    createSupplierReturn: (returnData) =>
        api.post('/api/purchase/supplier-returns', returnData),
    
    confirmSupplierReturn: (id) =>
        api.post(`/api/purchase/supplier-returns/${id}/confirm`),
    
    cancelSupplierReturn: (id) =>
        api.post(`/api/purchase/supplier-returns/${id}/cancel`),
    
    shipSupplierReturn: (id) =>
        api.post(`/api/purchase/supplier-returns/${id}/ship`),
    
    completeSupplierReturn: (id) =>
        api.post(`/api/purchase/supplier-returns/${id}/complete`),

    getOrderById: (id) => PurchaseAPI.getOrder(id),
    getReceiptById: (id) => PurchaseAPI.getReceipt(id),
    getPaymentById: (id) => PurchaseAPI.getPayment(id),
    getSupplierReturnById: (id) => PurchaseAPI.getSupplierReturn(id)
};

/**
 * Sales API
 */
const SalesAPI = {
    // Shifts
    openShift: (data) => 
        api.post('/api/sales/shifts/open', data),
    
    closeShift: async (shiftIdOrData, data) => {
        if (data) {
            return api.post(`/api/sales/shifts/${shiftIdOrData}/close`, data);
        }

        const current = await SalesAPI.getCurrentShift();
        const shiftId = current.data?.shiftId ?? current.data?.id;
        if (!shiftId) {
            throw new Error('Không tìm thấy ca làm việc đang mở');
        }
        return api.post(`/api/sales/shifts/${shiftId}/close`, shiftIdOrData);
    },
    
    getCurrentShift: () => 
        api.get('/api/sales/shifts/current'),
    
    getShift: (shiftId) => 
        api.get(`/api/sales/shifts/${shiftId}`),
    
    getShifts: (params) =>
        api.get('/api/sales/shifts', params),
    
    // Invoices
    getDraftInvoices: () => 
        api.get('/api/sales/invoices/drafts'),
    
    createInvoice: (invoice) => 
        api.post('/api/sales/invoices/create', invoice),
    
    getInvoice: (id) => 
        api.get(`/api/sales/invoices/${id}`),
    
    getInvoices: (params) => {
        const status = params?.status;
        if (status) {
            return api.get(`/api/sales/invoices/status/${encodeURIComponent(status)}/list`, params);
        }
        return api.get('/api/sales/invoices', params);
    },
    
    completeInvoice: (id, data) => 
        api.post(`/api/sales/invoices/${id}/complete`, data),
    
    confirmPayment: (id, payment) => 
        api.post(`/api/sales/invoices/${id}/payment`, payment),
    
    cancelInvoice: (id, reason) => 
        api.post(`/api/sales/invoices/${id}/cancel`, { reason }),
    
    getInvoicePdf: (id) => 
        api.download(`/api/sales/invoices/${id}/pdf`, {}, `invoice-${id}.pdf`),
    
    // Drugs (Sales search)
    searchDrugs: (params) => {
        if (params && typeof params === 'object' && !(params instanceof URLSearchParams)) {
            const { keyword, ...rest } = params;
            const normalized = { ...rest };
            if (normalized.q === undefined && keyword !== undefined) {
                normalized.q = keyword;
            }
            return api.get('/api/sales/drugs', normalized);
        }
        return api.get('/api/sales/drugs', params);
    },
    
    getDrugByBarcode: (barcode) => 
        api.get(`/api/sales/drugs/by-barcode/${barcode}`),
    
    getDrugDetails: (drugId) =>
        api.get(`/api/sales/drugs/${drugId}`),
    
    // Returns
    createReturn: (returnData) => 
        api.post('/api/sales/returns/create', returnData),
    
    getReturns: (params) => 
        api.get('/api/sales/returns', params),
    
    getReturn: (id) =>
        api.get(`/api/sales/returns/${id}`),
    
    updateReturn: (id, returnData) =>
        api.put(`/api/sales/returns/${id}`, returnData),
    
    approveReturn: (id) =>
        api.post(`/api/sales/returns/${id}/approve`),
    
    cancelReturn: (id) =>
        api.post(`/api/sales/returns/${id}/cancel`),
    
    completeReturn: (id) =>
        api.post(`/api/sales/returns/${id}/complete`),
    
    deleteReturn: (id) =>
        api.delete(`/api/sales/returns/${id}`),
    
    // Prescriptions
    createPrescription: (prescription) => 
        api.post('/api/sales/prescriptions/create', prescription),
    
    getPrescriptions: (params) =>
        api.get('/api/sales/prescriptions', params),
    
    getPrescription: (id) =>
        api.get(`/api/sales/prescriptions/${id}`),
    
    updatePrescription: (id, prescription) =>
        api.put(`/api/sales/prescriptions/${id}`, prescription),
    
    approvePrescription: (id) =>
        api.post(`/api/sales/prescriptions/${id}/approve`),
    
    dispensePrescription: (id) =>
        api.post(`/api/sales/prescriptions/${id}/dispense`),
    
    cancelPrescription: (id) =>
        api.post(`/api/sales/prescriptions/${id}/cancel`),
    
    deletePrescription: (id) =>
        api.delete(`/api/sales/prescriptions/${id}`),
    
    // Revenue
    getDailyRevenue: (branchId, date) => 
        api.get(`/api/sales/revenue/daily/branch/${branchId}/date/${date}`),
    
    getDailyProfit: (branchId, date) =>
        api.get(`/api/sales/revenue/daily-profit/branch/${branchId}/date/${date}`),
    
    getWeeklyRevenue: (branchId, startDate) =>
        api.get(`/api/sales/revenue/weekly/branch/${branchId}/start-date/${startDate}`),
    
    getMonthlyRevenue: (branchId, year, month) =>
        api.get(`/api/sales/revenue/monthly/branch/${branchId}/year/${year}/month/${month}`),
    
    getRevenueByDateRange: (branchId, startDate, endDate) =>
        api.get(`/api/sales/revenue/range/branch/${branchId}/from/${startDate}/to/${endDate}`),

    getInvoiceById: (id) => SalesAPI.getInvoice(id),
    getReturnById: (id) => SalesAPI.getReturn(id),
    getPrescriptionById: (id) => SalesAPI.getPrescription(id)
};

/**
 * Inventory API
 */
const InventoryAPI = {
    // Stock
    getStockByLots: (params) => 
        api.get('/api/inventory/lots', params),
    
    getBranchDrugStock: (branchId, drugId) => 
        api.get(`/api/inventory/branches/${branchId}/stock`, { drugId }),
    
    // Drug Lots (backend uses 0-indexed page and size)
    getLots: async (params) => {
        let query = params;
        if (params && typeof params === 'object' && !(params instanceof URLSearchParams)) {
            const { page, pageSize, ...rest } = params;
            query = { ...rest };
            if (page !== undefined && page !== null && page !== '') {
                query.page = Math.max(0, Number(page) - 1);
            }
            if (pageSize !== undefined && pageSize !== null && pageSize !== '') {
                query.size = query.size ?? pageSize;
            }
        }
        const res = await api.get('/api/inventory/drug-lots', query);
        if (res.success && res.data && typeof res.data.page === 'number') {
            res.data.page = res.data.page + 1;
        }
        return res;
    },
    
    getLot: (id) => 
        api.get(`/api/inventory/drug-lots/${id}`),

    changeLotBlockedStatus: (id, blocked) =>
        api.patch(`/api/inventory/drug-lots/${id}/status`, { blocked }),
    
    // Stock Ledger
    getLedger: (params) => 
        api.get('/api/inventory/ledger', params),
    
    // Transfers
    getTransfers: (params) => 
        api.get('/api/inventory/transfers', params),
    
    getTransfer: (id) => 
        api.get(`/api/inventory/transfers/${id}`),
    
    createTransfer: (transfer) => 
        api.post('/api/inventory/transfers', transfer),
    
    receiveTransfer: (id, data) => 
        api.post(`/api/inventory/transfers/${id}/receive`, data),

    getTransferRequests: (params) =>
        api.get('/api/inventory/transfer-requests', params),
    getTransferRequest: (id) =>
        api.get(`/api/inventory/transfer-requests/${id}`),
    createTransferRequest: (data) =>
        api.post('/api/inventory/transfer-requests', data),
    approveTransferRequest: (id, data) =>
        api.post(`/api/inventory/transfer-requests/${id}/approve`, data),
    rejectTransferRequest: (id, data) =>
        api.post(`/api/inventory/transfer-requests/${id}/reject`, data),
    
    // Stocktakes
    getStocktakes: (params) => 
        api.get('/api/inventory/stocktakes', params),
    
    getStocktake: (id) => 
        api.get(`/api/inventory/stocktakes/${id}`),
    
    createStocktake: (stocktake) => 
        api.post('/api/inventory/stocktakes', stocktake),
    
    updateStocktakeItems: (id, items) => 
        api.put(`/api/inventory/stocktakes/${id}/items`, { items }),
    
    completeStocktake: (id, data) => 
        api.post(`/api/inventory/stocktakes/${id}/complete`, data),
    
    // Adjustments
    getAdjustments: (params) => 
        api.get('/api/inventory/adjustments', params),
    
    getAdjustment: (id) => 
        api.get(`/api/inventory/adjustments/${id}`),
    
    createAdjustment: (adjustment) => 
        api.post('/api/inventory/adjustments', adjustment),
    
    approveAdjustment: (id, data) => 
        api.post(`/api/inventory/adjustments/${id}/approve`, data),
    
    cancelAdjustment: (id, reason) => 
        api.post(`/api/inventory/adjustments/${id}/cancel`, { reason }),
    
    // Alerts
    getLowStockAlerts: (params) => 
        api.get('/api/inventory/alerts/low-stock', params),
    
    scanLowStock: (branchId) => 
        api.post('/api/inventory/alerts/low-stock/scan', { branchId }),
    
    resolveAlert: (id, note) => 
        api.post(`/api/inventory/alerts/low-stock/${id}/resolve`, { note }),
    
    getExpiryAlerts: (params) => 
        api.get('/api/inventory/alerts/expiry', params),
    
    scanExpiry: (branchId) => 
        api.post('/api/inventory/alerts/expiry/scan', { branchId }),
    
    // Disposals
    getDisposals: (params) => 
        api.get('/api/inventory/disposals', params),
    
    createDisposal: (disposal) => 
        api.post('/api/inventory/disposals', disposal),

    getDisposal: (id) =>
        api.get(`/api/inventory/disposals/${id}`),
    approveDisposal: (id) =>
        api.post(`/api/inventory/disposals/${id}/approve`),
    rejectDisposal: (id) =>
        api.post(`/api/inventory/disposals/${id}/reject`),
    completeDisposal: (id) =>
        api.post(`/api/inventory/disposals/${id}/complete`),

    getStock: (params) => InventoryAPI.getStockByLots(params),
    getTransferById: (id) => InventoryAPI.getTransfer(id),
    updateTransfer: (id, transfer) =>
        api.put(`/api/inventory/transfers/${id}`, {
            note: transfer.reason ?? transfer.note
        }),
    deleteTransfer: (id) =>
        api.delete(`/api/inventory/transfers/${id}`),
    getStocktakeById: (id) => InventoryAPI.getStocktake(id),
    updateStocktake: (id, stocktake) =>
        api.put(`/api/inventory/stocktakes/${id}/items`, stocktake.items || stocktake),
    checkLowStockAlerts: (params) => InventoryAPI.scanLowStock(params?.branchId),
    ignoreAlert: (id) => api.post(`/api/inventory/alerts/low-stock/${id}/ignore`)
};

/**
 * Report API
 */
const ReportAPI = {
    // Revenue & Profit
    getRevenue: (params) => 
        api.get('/api/reports/revenue', params),
    
    getProfit: (params) => 
        api.get('/api/reports/profit', params),
    
    // Drug Sales
    getDrugSales: (params) => 
        api.get('/api/reports/drug-sales', params),
    
    // Purchase Report (NEW)
    getPurchaseReport: (params) => 
        api.get('/api/reports/purchase', params),
    
    exportPurchaseReport: (params, format = 'xlsx') => 
        api.download('/api/reports/purchase/export', { ...params, format }, `purchase-report.${format}`),
    
    // Supplier Debt (NEW)
    getSupplierDebtReport: (params) => 
        api.get('/api/reports/supplier-debt', params),
    
    exportSupplierDebtReport: (params, format = 'xlsx') => 
        api.download('/api/reports/supplier-debt/export', { ...params, format }, `supplier-debt.${format}`),
    
    // Inventory Report
    getInventoryReport: (params) => 
        api.get('/api/reports/inventory', params),
    
    // Expiry Report
    getExpiryReport: (params) => 
        api.get('/api/reports/expiry', params),
    
    // Transfer Report
    getTransferReport: (params) => 
        api.get('/api/reports/transfers', params),
    
    // Branch Comparison
    getBranchComparison: (params) => 
        api.get('/api/reports/branch-comparison', params),
    
    // Dashboard
    getDashboard: (params) => 
        api.get('/api/reports/dashboard', params),
    
    // Prescription Journal
    getPrescriptionJournal: (params) => 
        api.get('/api/reports/prescription-journal', params),
    
    // Generic Export
    exportReport: (report, params, format = 'xlsx') => 
        api.download('/api/reports/export', { report, ...params, format }, `${report}-report.${format}`),

    getRevenueReport: (params) => ReportAPI.getRevenue(params),
    getProfitReport: (params) => ReportAPI.getProfit(params),
    getDrugSalesReport: (params) => ReportAPI.getDrugSales(params)
};

const API = {
    Auth: AuthAPI,
    Catalog: CatalogAPI,
    Purchase: PurchaseAPI,
    Sales: SalesAPI,
    Inventory: InventoryAPI,
    Report: ReportAPI
};

Object.assign(api, {
    admin: {
        settings: {
            getAll: () => api.get('/api/catalog/config'),
            get: () => api.get('/api/catalog/config'),
            update: (settings) => api.put('/api/catalog/config', settings)
        }
    },
    catalog: {
        branches: {
            list: (params) => api.get('/api/catalog/branches', params, { forAllBranchesIfAdmin: true })
        },
        drugs: {
            list: (params) => api.get('/api/catalog/drugs', params)
        },
        suppliers: {
            list: (params) => api.get('/api/catalog/suppliers', params)
        },
        drugGroups: {
            list: () => api.get('/api/catalog/drug-groups'),
            create: (data) => api.post('/api/catalog/drug-groups', data),
            update: (id, data) =>
                api.put(`/api/catalog/drug-groups/${id}`, data),
            delete: (id) =>
                api.delete(`/api/catalog/drug-groups/${id}`)
        },
        manufacturers: {
            list: () => api.get('/api/catalog/manufacturers'),
            create: (data) =>
                api.post('/api/catalog/manufacturers', data),
            update: (id, data) =>
                api.put(`/api/catalog/manufacturers/${id}`, data),
            delete: (id) =>
                api.delete(`/api/catalog/manufacturers/${id}`)
        },
        units: {
            list: () => api.get('/api/catalog/units'),
            create: (data) => api.post('/api/catalog/units', data),
            update: (id, data) =>
                api.put(`/api/catalog/units/${id}`, data),
            delete: (id) =>
                api.delete(`/api/catalog/units/${id}`)
        }
    },
    inventory: {
        ledger: {
            list: (params) => api.get('/api/inventory/ledger', params)
        },
        transferRequests: {
            list: (params) => api.get('/api/inventory/transfer-requests', params),
            getById: (id) => api.get(`/api/inventory/transfer-requests/${id}`),
            create: (data) => api.post('/api/inventory/transfer-requests', data),
            approve: (id, data) =>
                api.post(`/api/inventory/transfer-requests/${id}/approve`, data),
            reject: (id, data) =>
                api.post(`/api/inventory/transfer-requests/${id}/reject`, data)
        },
        adjustments: {
            list: (params) => api.get('/api/inventory/adjustments', params),
            getById: (id) => api.get(`/api/inventory/adjustments/${id}`),
            create: (data) => api.post('/api/inventory/adjustments', data),
            approve: (id) => api.post(`/api/inventory/adjustments/${id}/approve`),
            reject: (id) => api.post(`/api/inventory/adjustments/${id}/cancel`, { reason: 'Rejected from frontend' }),
            print: (id) => printEntity(
                'Phiếu điều chỉnh',
                () => api.get(`/api/inventory/adjustments/${id}`))
        },
        disposals: {
            list: (params) => api.get('/api/inventory/disposals', params),
            create: (data) => api.post('/api/inventory/disposals', data),
            approve: (id) => api.post(`/api/inventory/disposals/${id}/approve`),
            reject: (id) => api.post(`/api/inventory/disposals/${id}/reject`),
            markDisposed: (id) => api.post(`/api/inventory/disposals/${id}/complete`),
            getById: (id) => api.get(`/api/inventory/disposals/${id}`),
            print: (id) => printEntity(
                'Phiếu hủy',
                () => api.get(`/api/inventory/disposals/${id}`))
        }
    },
    purchase: {
        suppliers: {
            getDebt: (supplierId) => api.get(`/api/purchase/supplier-debt/${supplierId}`)
        },
        supplierPayments: {
            list: (params) => api.get('/api/purchase/supplier-payments', params),
            create: (payment) => api.post('/api/purchase/supplier-payments', payment),
            getById: (id) => api.get(`/api/purchase/supplier-payments/${id}`),
            approve: (id) => api.post(`/api/purchase/supplier-payments/${id}/approve`),
            cancel: (id) => api.post(`/api/purchase/supplier-payments/${id}/cancel`),
            markPaid: (id) => api.post(`/api/purchase/supplier-payments/${id}/pay`),
            print: (id) => printEntity(
                'Phiếu thanh toán NCC',
                () => api.get(`/api/purchase/supplier-payments/${id}`))
        },
        supplierReturns: {
            list: (params) => api.get('/api/purchase/supplier-returns', params),
            getById: (id) => api.get(`/api/purchase/supplier-returns/${id}`),
            approve: (id) => api.post(`/api/purchase/supplier-returns/${id}/confirm`),
            reject: (id) => api.post(`/api/purchase/supplier-returns/${id}/cancel`),
            markShipped: (id) => api.post(`/api/purchase/supplier-returns/${id}/ship`),
            complete: (id) => api.post(`/api/purchase/supplier-returns/${id}/complete`),
            print: (id) => printEntity(
                'Phiếu trả NCC',
                () => api.get(`/api/purchase/supplier-returns/${id}`))
        }
    },
    reports: {
        inventory: {
            getSummary: (params) => api.get('/api/reports/inventory', params),
            export: (params) => api.download(
                '/api/reports/inventory/export', params, 'inventory-report.xlsx')
        },
        purchase: {
            getSummary: (params) => api.get('/api/reports/purchase', params),
            export: (params) => api.download('/api/reports/purchase/export', params, 'purchase-report.xlsx')
        },
        supplierDebt: {
            getSummary: (params) => api.get('/api/reports/supplier-debt', params),
            export: (params) => api.download('/api/reports/supplier-debt/export', params, 'supplier-debt.xlsx')
        }
    },
    sales: {
        invoices: {
            search: (keyword) => api.get('/api/sales/drugs', { q: keyword }),
            getById: (id) => api.get(`/api/sales/invoices/${id}`),
            complete: (id, data) =>
                api.post(`/api/sales/invoices/${id}/complete`, data),
            payment: (id, data) =>
                api.post(`/api/sales/invoices/${id}/payment`, data),
            pdf: (id) => api.get(`/api/sales/invoices/${id}/pdf`)
        },
        prescriptions: {
            list: (params) => api.get('/api/sales/prescriptions', params),
            getById: (id) => api.get(`/api/sales/prescriptions/${id}`),
            update: (id, prescription) =>
                api.put(`/api/sales/prescriptions/${id}`, prescription),
            create: (prescription) => api.post('/api/sales/prescriptions/create', prescription),
            approve: (id) => api.post(`/api/sales/prescriptions/${id}/approve`),
            dispense: (id) => api.post(`/api/sales/prescriptions/${id}/dispense`),
            cancel: (id) => api.post(`/api/sales/prescriptions/${id}/cancel`),
            print: (id) => printEntity(
                'Đơn thuốc',
                () => api.get(`/api/sales/prescriptions/${id}`))
        },
        returns: {
            list: (params) => api.get('/api/sales/returns', params),
            getById: (id) => api.get(`/api/sales/returns/${id}`),
            update: (id, returnData) =>
                api.put(`/api/sales/returns/${id}`, returnData),
            create: (returnData) => api.post('/api/sales/returns/create', returnData),
            approve: (id) => api.post(`/api/sales/returns/${id}/approve`),
            reject: (id) => api.post(`/api/sales/returns/${id}/cancel`),
            complete: (id) => api.post(`/api/sales/returns/${id}/complete`),
            print: (id) => printEntity(
                'Phiếu trả hàng',
                () => api.get(`/api/sales/returns/${id}`))
        }
    }
});

api.reports.print = (title, rows, format = 'pdf') =>
    api.downloadPost('/api/reports/print', { title, rows, format }, `${title}.${format}`);

/**
 * AI Chat & Knowledge Base API (qua API Gateway /api/ai)
 */
const AIAPI = {
    getQuickPrompts: (page = '') => api.get('/api/ai/quick-prompts', { page }),
    getConversations: (params = {}) => api.get('/api/ai/conversations', params),
    createConversation: (payload = {}) => api.post('/api/ai/conversations', payload),
    getConversation: (id, params = {}) => api.get(`/api/ai/conversations/${id}`, params),
    renameConversation: (id, title) => api.patch(`/api/ai/conversations/${id}`, { title }),
    deleteConversation: (id) => api.delete(`/api/ai/conversations/${id}`),
    sendMessage: (conversationId, payload) => api.post(`/api/ai/conversations/${conversationId}/messages`, payload),

    getKnowledgeDocuments: (params = {}) => api.get('/api/ai/knowledge/documents', params),
    uploadKnowledgeDocument: (formData) => api.upload('/api/ai/knowledge/documents', formData, 'POST'),
    getKnowledgeDocument: (id) => api.get(`/api/ai/knowledge/documents/${id}`),
    updateKnowledgeDocument: (id, payloadOrFormData) => (
        payloadOrFormData instanceof FormData
            ? api.upload(`/api/ai/knowledge/documents/${id}`, payloadOrFormData, 'PUT')
            : api.put(`/api/ai/knowledge/documents/${id}`, payloadOrFormData)
    ),
    toggleKnowledgeDocumentStatus: (id, isActive) => api.patch(`/api/ai/knowledge/documents/${id}/status`, { isActive }),
    reindexKnowledgeDocument: (id) => api.post(`/api/ai/knowledge/documents/${id}/reindex`, {}),
    deleteKnowledgeDocument: (id) => api.delete(`/api/ai/knowledge/documents/${id}`)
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
    window.AIAPI = AIAPI;
    window.API = API;
}

export { api, API, AuthAPI, CatalogAPI, PurchaseAPI, SalesAPI, InventoryAPI, ReportAPI, AIAPI };
