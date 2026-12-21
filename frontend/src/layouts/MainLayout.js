import Auth from '../utils/auth.js';
import { CatalogAPI } from '../services/api.js';

/**
 * Main Application Layout
 * Includes sidebar navigation and top header
 */

class MainLayout {
    constructor() {
        this.currentUser = Auth.getCurrentUser();
        this.currentBranch = Auth.getCurrentBranch();
    }

    /**
     * Render the complete layout
     */
    render(content = '') {
        return `
            <div class="min-h-screen bg-gray-100">
                <!-- Sidebar -->
                ${this.renderSidebar()}
                
                <!-- Main Content -->
                <div class="lg:ml-64">
                    <!-- Top Header -->
                    ${this.renderHeader()}
                    
                    <!-- Page Content -->
                    <main class="p-6">
                        <div id="page-content">${content}</div>
                    </main>
                </div>
            </div>
        `;
    }

    /**
     * Render sidebar navigation
     */
    renderSidebar() {
        const menuItems = [
            {
                title: 'Tổng quan',
                icon: '📊',
                items: [
                    { name: 'Dashboard', url: '/src/pages/dashboard/index.html', icon: '🏠' }
                ]
            },
            {
                title: 'Bán hàng',
                icon: '💰',
                items: [
                    { name: 'POS Bán hàng', url: '/src/pages/sales/pos.html', icon: '🛒' },
                    { name: 'Hóa đơn', url: '/src/pages/sales/invoices-list.html', icon: '📄' },
                    { name: 'Đơn thuốc', url: '/src/pages/sales/prescriptions-list.html', icon: '📋' },
                    { name: 'Trả hàng', url: '/src/pages/sales/returns-list.html', icon: '↩️' },
                    { name: 'Ca làm việc', url: '/src/pages/sales/shifts-history.html', icon: '⏰' }
                ]
            },
            {
                title: 'Nhập hàng',
                icon: '🛒',
                items: [
                    { name: 'Đơn đặt hàng', url: '/src/pages/purchase/orders-list.html', icon: '📝' },
                    { name: 'Phiếu nhập', url: '/src/pages/purchase/receipts-list.html', icon: '📥' },
                    { name: 'Trả hàng NCC', url: '/src/pages/purchase/supplier-returns-list.html', icon: '↩️' },
                    { name: 'Thanh toán NCC', url: '/src/pages/purchase/supplier-payments-list.html', icon: '💵' }
                ]
            },
            {
                title: 'Tồn kho',
                icon: '📦',
                items: [
                    { name: 'Tồn kho', url: '/src/pages/inventory/stock-list.html', icon: '📊' },
                    { name: 'Lô thuốc', url: '/src/pages/inventory/lots-list.html', icon: '🏷️' },
                    { name: 'Chuyển kho', url: '/src/pages/inventory/transfers-list.html', icon: '🚚' },
                    { name: 'Kiểm kê', url: '/src/pages/inventory/stocktakes-list.html', icon: '📝' },
                    { name: 'Điều chỉnh', url: '/src/pages/inventory/adjustments-list.html', icon: '⚙️' },
                    { name: 'Cảnh báo tồn thấp', url: '/src/pages/inventory/alerts-low-stock.html', icon: '⚠️' },
                    { name: 'Cảnh báo hết hạn', url: '/src/pages/inventory/alerts-expiry.html', icon: '📅' },
                    { name: 'Hủy hàng', url: '/src/pages/inventory/disposals-list.html', icon: '🗑️' },
                    { name: 'Thẻ kho', url: '/src/pages/inventory/ledger.html', icon: '📒' },
                    { name: 'Yêu cầu chuyển kho', url: '/src/pages/inventory/transfer-requests.html', icon: '📨' }
                ]
            },
            {
                title: 'Danh mục',
                icon: '📚',
                items: [
                    { name: 'Thuốc', url: '/src/pages/catalog/drugs-list.html', icon: '💊' },
                    { name: 'Nhà cung cấp', url: '/src/pages/catalog/suppliers-list.html', icon: '🏢' },
                    { name: 'Khách hàng', url: '/src/pages/catalog/customers-list.html', icon: '👥' },
                    { name: 'Chi nhánh', url: '/src/pages/catalog/branches-list.html', icon: '🏪' }
                ]
            },
            {
                title: 'Báo cáo',
                icon: '📈',
                items: [
                    { name: 'Doanh thu', url: '/src/pages/reports/revenue.html', icon: '💰' },
                    { name: 'Lợi nhuận', url: '/src/pages/reports/profit.html', icon: '📈' },
                    { name: 'Thuốc bán chạy', url: '/src/pages/reports/drug-sales.html', icon: '🔥' },
                    { name: 'Báo cáo nhập hàng', url: '/src/pages/reports/purchase-report.html', icon: '📥' },
                    { name: 'Công nợ NCC', url: '/src/pages/reports/supplier-debt.html', icon: '💳' },
                    { name: 'Báo cáo tồn kho', url: '/src/pages/reports/inventory-report.html', icon: '📦' },
                    { name: 'Báo cáo hết hạn', url: '/src/pages/reports/extra.html?report=expiry', icon: '📅' },
                    { name: 'Báo cáo chuyển kho', url: '/src/pages/reports/extra.html?report=transfers', icon: '🚚' },
                    { name: 'So sánh chi nhánh', url: '/src/pages/reports/extra.html?report=comparison', icon: '🏪' },
                    { name: 'Dashboard báo cáo', url: '/src/pages/reports/extra.html?report=dashboard', icon: '📊' },
                    { name: 'Sổ đơn thuốc', url: '/src/pages/reports/extra.html?report=prescriptions', icon: '📋' }
                ]
            },
            {
                title: 'Quản trị',
                icon: '⚙️',
                items: [
                    { name: 'Người dùng', url: '/src/pages/admin/users-list.html', icon: '👤' },
                    { name: 'Vai trò & Quyền', url: '/src/pages/admin/roles-list.html', icon: '🔐' },
                    { name: 'Nhật ký hệ thống', url: '/src/pages/admin/audit-logs-list.html', icon: '📋' },
                    { name: 'Nhóm thuốc / NSX / ĐVT', url: '/src/pages/catalog/references.html', icon: '📚' },
                    { name: 'Cấu hình hệ thống', url: '/src/pages/admin/system-settings.html', icon: '⚙️' },
                    { name: 'Consul UI', url: 'http://localhost:8500/ui/', icon: '🧭' }
                ]
            }
        ];

        return `
            <aside class="fixed left-0 top-0 h-screen w-64 bg-gradient-to-b from-purple-800 to-purple-900 text-white overflow-y-auto z-40 hidden lg:block">
                <!-- Logo -->
                <div class="p-4 border-b border-purple-700">
                    <div class="flex items-center gap-3">
                        <div class="text-4xl">🏥</div>
                        <div>
                            <h1 class="font-bold text-lg">Pharmacy MS</h1>
                            <p class="text-xs text-purple-300">Quản lý nhà thuốc</p>
                        </div>
                    </div>
                </div>

                <!-- Navigation -->
                <nav class="p-4">
                    ${menuItems.map(section => `
                        <div class="mb-6">
                            <div class="flex items-center gap-2 text-purple-300 text-sm font-semibold mb-2 px-2">
                                <span>${section.icon}</span>
                                <span>${section.title}</span>
                            </div>
                            <ul class="space-y-1">
                                ${section.items.map(item => `
                                    <li>
                                        <a href="${item.url}" 
                                           class="flex items-center gap-3 px-3 py-2 rounded-lg hover:bg-purple-700 transition-colors ${
                                               window.location.pathname.includes(item.url) ? 'bg-purple-700' : ''
                                           }">
                                            <span>${item.icon}</span>
                                            <span class="text-sm">${item.name}</span>
                                        </a>
                                    </li>
                                `).join('')}
                            </ul>
                        </div>
                    `).join('')}
                </nav>
            </aside>
        `;
    }

    /**
     * Render top header
     */
    renderHeader() {
        return `
            <header class="bg-white shadow-sm sticky top-0 z-30">
                <div class="flex items-center justify-between px-6 py-4">
                    <!-- Mobile Menu Button -->
                    <button id="mobile-menu-btn" class="lg:hidden text-gray-600 hover:text-gray-900">
                        <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                            <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 6h16M4 12h16M4 18h16"></path>
                        </svg>
                    </button>

                    <!-- Breadcrumb -->
                    <div id="breadcrumb" class="text-sm text-gray-600">
                        <a href="/dashboard.html" class="hover:text-purple-600">Trang chủ</a>
                    </div>

                    <!-- Right Section -->
                    <div class="flex items-center gap-4">
                        <!-- Branch Selector -->
                        <div class="hidden md:block">
                            <select id="branch-selector" class="px-4 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-purple-500 focus:border-transparent">
                                <option value="">Chọn chi nhánh...</option>
                            </select>
                        </div>

                        <!-- Notifications -->
                        <button class="relative text-gray-600 hover:text-gray-900">
                            <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 17h5l-1.405-1.405A2.032 2.032 0 0118 14.158V11a6.002 6.002 0 00-4-5.659V5a2 2 0 10-4 0v.341C7.67 6.165 6 8.388 6 11v3.159c0 .538-.214 1.055-.595 1.436L4 17h5m6 0v1a3 3 0 11-6 0v-1m6 0H9"></path>
                            </svg>
                            <span class="absolute top-0 right-0 w-2 h-2 bg-red-500 rounded-full"></span>
                        </button>

                        <!-- User Menu -->
                        <div class="relative" id="user-menu">
                            <button id="user-menu-btn" class="flex items-center gap-2 hover:bg-gray-100 rounded-lg px-3 py-2">
                                <div class="w-8 h-8 bg-purple-600 rounded-full flex items-center justify-center text-white font-semibold">
                                    ${this.currentUser?.username?.charAt(0).toUpperCase() || 'U'}
                                </div>
                                <div class="hidden md:block text-left">
                                    <div class="text-sm font-semibold">${this.currentUser?.username || 'User'}</div>
                                    <div class="text-xs text-gray-500">${this.currentUser?.role || 'Staff'}</div>
                                </div>
                                <svg class="w-4 h-4 text-gray-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 9l-7 7-7-7"></path>
                                </svg>
                            </button>

                            <!-- Dropdown Menu -->
                            <div id="user-menu-dropdown" class="hidden absolute right-0 mt-2 w-48 bg-white rounded-lg shadow-lg py-2 z-50">
                                <a href="/src/pages/auth/profile.html" class="block px-4 py-2 text-sm hover:bg-gray-100">
                                    👤 Hồ sơ cá nhân
                                </a>
                                <a href="/src/pages/auth/change-password.html" class="block px-4 py-2 text-sm hover:bg-gray-100">
                                    🔒 Đổi mật khẩu
                                </a>
                                <hr class="my-2">
                                <button id="logout-btn" class="w-full text-left px-4 py-2 text-sm text-red-600 hover:bg-red-50">
                                    🚪 Đăng xuất
                                </button>
                            </div>
                        </div>
                    </div>
                </div>
            </header>
        `;
    }

    /**
     * Initialize layout
     */
    async init() {
        // Check authentication
        if (!Auth.requireAuth()) return;

        // Render layout
        document.getElementById('app').innerHTML = this.render();

        // Setup event listeners
        this.setupEventListeners();

        // Load branches
        await this.loadBranches();
    }

    /**
     * Setup event listeners
     */
    setupEventListeners() {
        // User menu toggle
        const userMenuBtn = document.getElementById('user-menu-btn');
        const userMenuDropdown = document.getElementById('user-menu-dropdown');
        
        if (userMenuBtn) {
            userMenuBtn.addEventListener('click', () => {
                userMenuDropdown.classList.toggle('hidden');
            });
        }

        // Close dropdown when clicking outside
        document.addEventListener('click', (e) => {
            if (!document.getElementById('user-menu').contains(e.target)) {
                userMenuDropdown?.classList.add('hidden');
            }
        });

        // Logout button
        document.getElementById('logout-btn')?.addEventListener('click', async () => {
            if (await Utils.confirm('Bạn có chắc muốn đăng xuất?', 'Đăng xuất')) {
                await Auth.logout();
            }
        });

        // Branch selector
        document.getElementById('branch-selector')?.addEventListener('change', (e) => {
            Auth.setCurrentBranch(e.target.value);
            window.location.reload();
        });
    }

    /**
     * Load branches for selector
     */
    async loadBranches() {
        const selector = document.getElementById('branch-selector');
        if (!selector) return;

        const response = await CatalogAPI.getBranches();
        if (response.success && response.data) {
            selector.innerHTML = response.data.map(branch => 
                `<option value="${branch.id}" ${branch.id == this.currentBranch ? 'selected' : ''}>
                    ${branch.name}
                </option>`
            ).join('');
        }
    }

    /**
     * Update breadcrumb
     */
    updateBreadcrumb(items) {
        const breadcrumb = document.getElementById('breadcrumb');
        if (!breadcrumb) return;

        breadcrumb.innerHTML = `
            <a href="/dashboard.html" class="hover:text-purple-600">Trang chủ</a>
            ${items.map((item, index) => `
                <span class="mx-2">›</span>
                ${index === items.length - 1 
                    ? `<span class="text-gray-900 font-medium">${item.name || item.label}</span>`
                    : `<a href="${item.url}" class="hover:text-purple-600">${item.name || item.label}</a>`
                }
            `).join('')}
        `;
    }
}

// Export
if (typeof window !== 'undefined') {
    window.MainLayout = MainLayout;
}

export { MainLayout };
export default MainLayout;
