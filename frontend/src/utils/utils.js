/**
 * Utility Functions
 * Common helper functions for the application
 */

const Utils = {
    /**
     * Format number as currency (VND)
     */
    formatCurrency(amount) {
        if (amount === null || amount === undefined || amount === '' || Number.isNaN(Number(amount))) {
            return '0 ₫';
        }
        return new Intl.NumberFormat('vi-VN', {
            style: 'currency',
            currency: 'VND'
        }).format(Number(amount));
    },

    /**
     * Format number with thousand separators
     */
    formatNumber(number) {
        if (number === null || number === undefined || number === '' || Number.isNaN(Number(number))) {
            return '0';
        }
        return new Intl.NumberFormat('vi-VN').format(Number(number));
    },

    /**
     * Format date to display format
     */
    formatDate(date, includeTime = false) {
        if (!date) return '';
        
        const d = new Date(date);
        if (isNaN(d.getTime())) return '';
        
        const day = String(d.getDate()).padStart(2, '0');
        const month = String(d.getMonth() + 1).padStart(2, '0');
        const year = d.getFullYear();
        
        if (!includeTime) {
            return `${day}/${month}/${year}`;
        }
        
        const hours = String(d.getHours()).padStart(2, '0');
        const minutes = String(d.getMinutes()).padStart(2, '0');
        return `${day}/${month}/${year} ${hours}:${minutes}`;
    },

    /**
     * Format date to API format (YYYY-MM-DD)
     */
    formatDateForAPI(date) {
        if (!date) return '';
        
        const d = new Date(date);
        if (isNaN(d.getTime())) return '';
        
        const year = d.getFullYear();
        const month = String(d.getMonth() + 1).padStart(2, '0');
        const day = String(d.getDate()).padStart(2, '0');
        
        return `${year}-${month}-${day}`;
    },

    /**
     * Get today's date in API format
     */
    getTodayForAPI() {
        return this.formatDateForAPI(new Date());
    },

    /**
     * Get date range (last N days)
     */
    getDateRange(days) {
        const end = new Date();
        const start = new Date();
        start.setDate(start.getDate() - days);
        
        return {
            startDate: this.formatDateForAPI(start),
            endDate: this.formatDateForAPI(end)
        };
    },

    /**
     * Parse date from string
     */
    parseDate(dateString) {
        if (!dateString) return null;
        return new Date(dateString);
    },

    /**
     * Check if date is expired
     */
    isExpired(expiryDate) {
        if (!expiryDate) return false;
        const today = new Date();
        const expiry = new Date(expiryDate);
        return expiry < today;
    },

    /**
     * Get days until expiry
     */
    getDaysUntilExpiry(expiryDate) {
        if (!expiryDate) return null;
        const today = new Date();
        const expiry = new Date(expiryDate);
        const diffTime = expiry - today;
        const diffDays = Math.ceil(diffTime / (1000 * 60 * 60 * 24));
        return diffDays;
    },

    /**
     * Debounce function
     */
    debounce(func, wait) {
        let timeout;
        return function executedFunction(...args) {
            const later = () => {
                clearTimeout(timeout);
                func(...args);
            };
            clearTimeout(timeout);
            timeout = setTimeout(later, wait);
        };
    },

    /**
     * Show loading spinner
     */
    showLoading(element) {
        if (!element) return;
        element.disabled = true;
        element.dataset.originalText = element.innerHTML;
        element.innerHTML = '<span class="inline-block animate-spin mr-2">⏳</span> Đang xử lý...';
    },

    /**
     * Hide loading spinner
     */
    hideLoading(element) {
        if (!element) return;
        element.disabled = false;
        if (element.dataset.originalText) {
            element.innerHTML = element.dataset.originalText;
            delete element.dataset.originalText;
        }
    },

    /**
     * Show toast notification
     */
    showToast(message, type = 'success') {
        const toast = document.createElement('div');
        toast.className = `fixed top-4 right-4 z-50 px-6 py-4 rounded-lg shadow-lg text-white transform transition-all duration-300 translate-x-full`;
        
        const colors = {
            success: 'bg-green-500',
            error: 'bg-red-500',
            warning: 'bg-yellow-500',
            info: 'bg-blue-500'
        };
        
        toast.classList.add(colors[type] || colors.info);
        
        const icons = {
            success: '✓',
            error: '✕',
            warning: '⚠',
            info: 'ℹ'
        };
        
        toast.innerHTML = `
            <div class="flex items-center gap-3">
                <span class="text-2xl">${icons[type] || icons.info}</span>
                <span class="font-medium">${message}</span>
            </div>
        `;
        
        document.body.appendChild(toast);
        
        // Animate in
        setTimeout(() => {
            toast.classList.remove('translate-x-full');
        }, 100);
        
        // Auto dismiss after 3 seconds
        setTimeout(() => {
            toast.classList.add('translate-x-full');
            setTimeout(() => {
                document.body.removeChild(toast);
            }, 300);
        }, 3000);
    },

    /**
     * Show confirmation dialog
     */
    async confirm(message, title = 'Xác nhận') {
        return new Promise((resolve) => {
            const modal = document.createElement('div');
            modal.className = 'fixed inset-0 z-50 flex items-center justify-center bg-black bg-opacity-50';
            modal.innerHTML = `
                <div class="bg-white rounded-lg shadow-xl max-w-md w-full mx-4 p-6">
                    <h3 class="text-xl font-bold mb-4">${title}</h3>
                    <p class="text-gray-600 mb-6">${message}</p>
                    <div class="flex justify-end gap-3">
                        <button id="cancelBtn" class="px-4 py-2 bg-gray-200 hover:bg-gray-300 rounded-lg font-medium">
                            Hủy
                        </button>
                        <button id="confirmBtn" class="px-4 py-2 bg-red-600 hover:bg-red-700 text-white rounded-lg font-medium">
                            Xác nhận
                        </button>
                    </div>
                </div>
            `;
            
            document.body.appendChild(modal);
            
            modal.querySelector('#confirmBtn').addEventListener('click', () => {
                document.body.removeChild(modal);
                resolve(true);
            });
            
            modal.querySelector('#cancelBtn').addEventListener('click', () => {
                document.body.removeChild(modal);
                resolve(false);
            });
            
            modal.addEventListener('click', (e) => {
                if (e.target === modal) {
                    document.body.removeChild(modal);
                    resolve(false);
                }
            });
        });
    },

    /**
     * Get query parameters from URL
     */
    getQueryParams() {
        const params = new URLSearchParams(window.location.search);
        const result = {};
        for (const [key, value] of params) {
            result[key] = value;
        }
        return result;
    },

    /**
     * Update URL with query parameters
     */
    updateQueryParams(params) {
        const url = new URL(window.location);
        Object.entries(params).forEach(([key, value]) => {
            if (value === null || value === undefined || value === '') {
                url.searchParams.delete(key);
            } else {
                url.searchParams.set(key, value);
            }
        });
        window.history.pushState({}, '', url);
    },

    /**
     * Generate unique ID
     */
    generateId() {
        return Date.now().toString(36) + Math.random().toString(36).substr(2);
    },

    /**
     * Validate email
     */
    isValidEmail(email) {
        const re = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
        return re.test(email);
    },

    /**
     * Validate phone number (Vietnam)
     */
    isValidPhone(phone) {
        const re = /^(0|\+84)[0-9]{9}$/;
        return re.test(phone.replace(/\s/g, ''));
    },

    /**
     * Format phone number
     */
    formatPhone(phone) {
        if (!phone) return '';
        const cleaned = phone.replace(/\D/g, '');
        const match = cleaned.match(/^(\d{3})(\d{3})(\d{4})$/);
        if (match) {
            return `${match[1]} ${match[2]} ${match[3]}`;
        }
        return phone;
    },

    /**
     * Truncate text
     */
    truncate(text, length = 50) {
        if (!text) return '';
        if (text.length <= length) return text;
        return text.substring(0, length) + '...';
    },

    /**
     * Get status badge HTML
     */
    getStatusBadge(status) {
        const statusConfig = {
            'DRAFT': { text: 'Nháp', class: 'bg-gray-100 text-gray-800' },
            'PENDING': { text: 'Chờ duyệt', class: 'bg-yellow-100 text-yellow-800' },
            'APPROVED': { text: 'Đã duyệt', class: 'bg-green-100 text-green-800' },
            'COMPLETED': { text: 'Hoàn thành', class: 'bg-blue-100 text-blue-800' },
            'CANCELLED': { text: 'Đã hủy', class: 'bg-red-100 text-red-800' },
            'PAID': { text: 'Đã thanh toán', class: 'bg-green-100 text-green-800' },
            'IN_TRANSIT': { text: 'Đang chuyển', class: 'bg-blue-100 text-blue-800' },
            'RECEIVED': { text: 'Đã nhận', class: 'bg-green-100 text-green-800' },
            'DANG_KIEM_KE': { text: 'Đang kiểm kê', class: 'bg-yellow-100 text-yellow-800' },
            'DA_HOAN_TAT': { text: 'Đã hoàn tất', class: 'bg-green-100 text-green-800' },
            'DA_HUY': { text: 'Đã hủy', class: 'bg-red-100 text-red-800' },
            'CHO_DUYET': { text: 'Chờ duyệt', class: 'bg-yellow-100 text-yellow-800' },
            'DA_DUYET': { text: 'Đã duyệt', class: 'bg-green-100 text-green-800' }
        };
        
        const config = statusConfig[status] || { text: status, class: 'bg-gray-100 text-gray-800' };
        return `<span class="px-3 py-1 rounded-full text-xs font-semibold ${config.class}">${config.text}</span>`;
    },

    /**
     * Calculate percentage
     */
    calculatePercentage(value, total) {
        if (!total || total === 0) return 0;
        return ((value / total) * 100).toFixed(2);
    },

    /**
     * Calculate discount
     */
    calculateDiscount(originalPrice, discountPercent) {
        if (!discountPercent) return 0;
        return (originalPrice * discountPercent) / 100;
    },

    /**
     * Export to CSV
     */
    exportToCSV(data, filename = 'export.csv') {
        if (!data || !data.length) return;
        
        const headers = Object.keys(data[0]);
        const csv = [
            headers.join(','),
            ...data.map(row => 
                headers.map(header => {
                    const value = row[header];
                    // Escape quotes and wrap in quotes if contains comma
                    const escaped = String(value).replace(/"/g, '""');
                    return escaped.includes(',') ? `"${escaped}"` : escaped;
                }).join(',')
            )
        ].join('\n');
        
        const blob = new Blob(['\uFEFF' + csv], { type: 'text/csv;charset=utf-8;' });
        const link = document.createElement('a');
        link.href = URL.createObjectURL(blob);
        link.download = filename;
        link.click();
        URL.revokeObjectURL(link.href);
    },

    /**
     * Print element
     */
    printElement(elementId) {
        const element = document.getElementById(elementId);
        if (!element) return;
        
        const printWindow = window.open('', '_blank');
        printWindow.document.write(`
            <html>
                <head>
                    <title>Print</title>
                    <style>
                        body { font-family: Arial, sans-serif; }
                        @media print {
                            body { margin: 0; padding: 20px; }
                        }
                    </style>
                </head>
                <body>
                    ${element.innerHTML}
                </body>
            </html>
        `);
        printWindow.document.close();
        printWindow.focus();
        setTimeout(() => {
            printWindow.print();
            printWindow.close();
        }, 250);
    }
};

// Export for use in other scripts
if (typeof window !== 'undefined') {
    window.Utils = Utils;
}

const formatCurrency = Utils.formatCurrency.bind(Utils);
const formatNumber = Utils.formatNumber.bind(Utils);
const formatDate = Utils.formatDate.bind(Utils);
const formatDateTime = (date) => Utils.formatDate(date, true);
const showToast = Utils.showToast.bind(Utils);
const showConfirm = Utils.confirm.bind(Utils);
const getUrlParam = (name) => new URLSearchParams(window.location.search).get(name);

export {
    Utils,
    formatCurrency,
    formatNumber,
    formatDate,
    formatDateTime,
    showToast,
    showConfirm,
    getUrlParam
};

export default Utils;
