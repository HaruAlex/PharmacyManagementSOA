/**
 * Application Configuration
 * Pharmacy Management System
 */

const CONFIG = {
    // API Gateway URL
    API_BASE_URL: 'http://localhost:9000',
    
    // Service URLs (through API Gateway)
    SERVICES: {
        AUTH: '/api',
        CATALOG: '/api/v1/catalog',
        PURCHASE: '/purchase',
        SALES: '/sales',
        INVENTORY: '/api/v1/inventory',
        REPORTS: '/api/v1/reports'
    },
    
    // Authentication
    AUTH: {
        TOKEN_KEY: 'pharmacy_token',
        USER_KEY: 'pharmacy_user',
        BRANCH_KEY: 'pharmacy_branch',
        TOKEN_EXPIRY_BUFFER: 5 * 60 * 1000 // 5 minutes before expiry
    },
    
    // Pagination defaults
    PAGINATION: {
        DEFAULT_PAGE: 1,
        DEFAULT_SIZE: 20,
        SIZE_OPTIONS: [10, 20, 50, 100]
    },
    
    // Date formats
    DATE_FORMAT: {
        DISPLAY: 'DD/MM/YYYY',
        DISPLAY_TIME: 'DD/MM/YYYY HH:mm',
        API: 'YYYY-MM-DD',
        API_TIME: 'YYYY-MM-DDTHH:mm:ss'
    },
    
    // Status constants
    STATUS: {
        INVOICE: {
            DRAFT: 'DRAFT',
            COMPLETED: 'COMPLETED',
            CANCELLED: 'CANCELLED',
            PAID: 'PAID'
        },
        RECEIPT: {
            DRAFT: 'DRAFT',
            SUBMITTED: 'SUBMITTED',
            APPROVED: 'APPROVED',
            CANCELLED: 'CANCELLED'
        },
        TRANSFER: {
            IN_TRANSIT: 'IN_TRANSIT',
            RECEIVED: 'RECEIVED',
            CANCELLED: 'CANCELLED'
        },
        STOCKTAKE: {
            IN_PROGRESS: 'DANG_KIEM_KE',
            COMPLETED: 'DA_HOAN_TAT',
            CANCELLED: 'DA_HUY'
        },
        ADJUSTMENT: {
            PENDING: 'CHO_DUYET',
            APPROVED: 'DA_DUYET',
            CANCELLED: 'DA_HUY'
        }
    },
    
    // Alert types
    ALERT: {
        SUCCESS: 'success',
        ERROR: 'error',
        WARNING: 'warning',
        INFO: 'info'
    },
    
    // Local storage keys
    STORAGE: {
        CART: 'pos_cart',
        DRAFT_INVOICE: 'draft_invoice',
        SETTINGS: 'user_settings'
    }
};

window.CONFIG = CONFIG;

// Export for use in other scripts
if (typeof module !== 'undefined' && module.exports) {
    module.exports = CONFIG;
}

export { CONFIG };
export default CONFIG;
