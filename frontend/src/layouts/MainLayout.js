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
        this._eventsBound = false;
        this._branchesLoaded = false;
        this.ensureGoogleIconsLoaded();
    }

    /**
     * Ensure Google Material Symbols Outlined stylesheet is loaded before Tailwind CSS
     * and lock icon dimensions immediately to prevent layout shift before font load
     */
    ensureGoogleIconsLoaded() {
        if (typeof document === 'undefined' || !document.head) return;

        const preconnectGoogleApis = 'https://fonts.googleapis.com';
        if (!document.head.querySelector(`link[rel="preconnect"][href="${preconnectGoogleApis}"]`)) {
            const pc1 = document.createElement('link');
            pc1.rel = 'preconnect';
            pc1.href = preconnectGoogleApis;
            document.head.insertBefore(pc1, document.head.firstChild);
        }

        const preconnectGstatic = 'https://fonts.gstatic.com';
        if (!document.head.querySelector(`link[rel="preconnect"][href="${preconnectGstatic}"]`)) {
            const pc2 = document.createElement('link');
            pc2.rel = 'preconnect';
            pc2.href = preconnectGstatic;
            pc2.setAttribute('crossorigin', '');
            document.head.insertBefore(pc2, document.head.firstChild);
        }

        const fontHref = 'https://fonts.googleapis.com/css2?family=Material+Symbols+Outlined:opsz,wght,FILL,GRAD@24,400,0,0&display=block';
        let link = document.head.querySelector('link[href*="Material+Symbols+Outlined"]');
        if (!link) {
            link = document.createElement('link');
            link.rel = 'stylesheet';
            link.href = fontHref;
            link.setAttribute('data-google-icons', 'material-symbols-outlined');
            document.head.insertBefore(link, document.head.firstChild);
        }

        if (!document.head.querySelector('style[data-google-icons-style]')) {
            const style = document.createElement('style');
            style.setAttribute('data-google-icons-style', 'true');
            style.textContent = `
                .material-symbols-outlined {
                    font-family: 'Material Symbols Outlined';
                    font-weight: normal;
                    font-style: normal;
                    font-size: 24px;
                    line-height: 1;
                    letter-spacing: normal;
                    text-transform: none;
                    display: inline-flex;
                    align-items: center;
                    justify-content: center;
                    width: 1em;
                    height: 1em;
                    min-width: 1em;
                    min-height: 1em;
                    overflow: hidden;
                    white-space: nowrap;
                    word-wrap: normal;
                    direction: ltr;
                    flex-shrink: 0;
                    vertical-align: middle;
                    user-select: none;
                    font-variation-settings: 'FILL' 0, 'wght' 400, 'GRAD' 0, 'opsz' 24;
                    -webkit-font-feature-settings: 'liga';
                    font-feature-settings: 'liga';
                    -webkit-font-smoothing: antialiased;
                    transition: opacity 0.12s ease-out;
                }
                .material-symbols-outlined.g-icon-14 { font-size: 14px; }
                .material-symbols-outlined.g-icon-16 { font-size: 16px; }
                .material-symbols-outlined.g-icon-18 { font-size: 18px; }
                .material-symbols-outlined.g-icon-20 { font-size: 20px; }
                .material-symbols-outlined.g-icon-24 { font-size: 24px; }
                .material-symbols-outlined.g-icon-30 { font-size: 30px; }
                html:not(.g-icons-ready) .material-symbols-outlined {
                    opacity: 0;
                }
            `;
            document.head.insertBefore(style, link.nextSibling || null);
        }

        this.watchGoogleIconsReady(link);
    }

    /**
     * Reveal Google Icons once Material Symbols Outlined font is ready (with fallback timer)
     */
    watchGoogleIconsReady(link) {
        if (typeof document === 'undefined' || !document.documentElement) return;
        const root = document.documentElement;
        if (root.classList.contains('g-icons-ready') || root.dataset?.gIconsWatching === 'true') {
            return;
        }
        if (root.dataset) {
            root.dataset.gIconsWatching = 'true';
        }

        let fallbackTimer = null;
        const markReady = () => {
            if (fallbackTimer !== null) {
                clearTimeout(fallbackTimer);
                fallbackTimer = null;
            }
            root.classList.add('g-icons-ready');
        };

        if (document.fonts && typeof document.fonts.check === 'function' &&
            document.fonts.check('24px "Material Symbols Outlined"')) {
            markReady();
            return;
        }

        fallbackTimer = setTimeout(markReady, 1500);

        const waitForFont = () => {
            if (document.fonts && typeof document.fonts.load === 'function') {
                if (document.fonts.check('24px "Material Symbols Outlined"')) {
                    markReady();
                    return;
                }
                document.fonts.load('24px "Material Symbols Outlined"', 'dashboard')
                    .then((faces) => {
                        if (faces && faces.length > 0) {
                            markReady();
                        } else if (document.fonts.ready) {
                            document.fonts.ready.then(markReady).catch(markReady);
                        } else {
                            markReady();
                        }
                    })
                    .catch(() => {
                        if (document.fonts.ready) {
                            document.fonts.ready.then(markReady).catch(markReady);
                        } else {
                            markReady();
                        }
                    });
            } else {
                markReady();
            }
        };

        if (link && link.sheet) {
            waitForFont();
        } else if (link && typeof link.addEventListener === 'function') {
            link.addEventListener('load', waitForFont, { once: true });
            link.addEventListener('error', markReady, { once: true });
        } else {
            waitForFont();
        }
    }

    /**
     * Render a decorative Google Material Symbols Outlined icon
     */
    renderIcon(name, className = '') {
        return `<span class="material-symbols-outlined ${className}" aria-hidden="true">${name}</span>`;
    }

    /**
     * Render the complete layout
     */
    render(content = '') {
        this.ensureGoogleIconsLoaded();
        setTimeout(() => this.mount(), 0);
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
                icon: 'grid_view',
                items: [
                    { name: 'Dashboard', url: '/src/pages/dashboard/index.html', icon: 'dashboard' }
                ]
            },
            {
                title: 'Bán hàng',
                icon: 'sell',
                items: [
                    { name: 'POS Bán hàng', url: '/src/pages/sales/pos.html', icon: 'point_of_sale' },
                    { name: 'Hóa đơn', url: '/src/pages/sales/invoices-list.html', icon: 'receipt_long' },
                    { name: 'Đơn thuốc', url: '/src/pages/sales/prescriptions-list.html', icon: 'prescriptions' },
                    { name: 'Trả hàng', url: '/src/pages/sales/returns-list.html', icon: 'assignment_return' },
                    { name: 'Ca làm việc', url: '/src/pages/sales/shifts-history.html', icon: 'schedule' }
                ]
            },
            {
                title: 'Nhập hàng',
                icon: 'shopping_cart',
                items: [
                    { name: 'Đơn đặt hàng', url: '/src/pages/purchase/orders-list.html', icon: 'list_alt' },
                    { name: 'Phiếu nhập', url: '/src/pages/purchase/receipts-list.html', icon: 'move_to_inbox' },
                    { name: 'Trả hàng NCC', url: '/src/pages/purchase/supplier-returns-list.html', icon: 'undo' },
                    { name: 'Thanh toán NCC', url: '/src/pages/purchase/supplier-payments-list.html', icon: 'payments' }
                ]
            },
            {
                title: 'Tồn kho',
                icon: 'inventory_2',
                items: [
                    { name: 'Tồn kho', url: '/src/pages/inventory/stock-list.html', icon: 'warehouse' },
                    { name: 'Lô thuốc', url: '/src/pages/inventory/lots-list.html', icon: 'label' },
                    { name: 'Chuyển kho', url: '/src/pages/inventory/transfers-list.html', icon: 'local_shipping' },
                    { name: 'Kiểm kê', url: '/src/pages/inventory/stocktakes-list.html', icon: 'fact_check' },
                    { name: 'Điều chỉnh', url: '/src/pages/inventory/adjustments-list.html', icon: 'tune' },
                    { name: 'Cảnh báo tồn thấp', url: '/src/pages/inventory/alerts-low-stock.html', icon: 'warning' },
                    { name: 'Cảnh báo hết hạn', url: '/src/pages/inventory/alerts-expiry.html', icon: 'event_busy' },
                    { name: 'Hủy hàng', url: '/src/pages/inventory/disposals-list.html', icon: 'delete' },
                    { name: 'Thẻ kho', url: '/src/pages/inventory/ledger.html', icon: 'menu_book' },
                    { name: 'Yêu cầu chuyển kho', url: '/src/pages/inventory/transfer-requests.html', icon: 'forward_to_inbox' }
                ]
            },
            {
                title: 'Danh mục',
                icon: 'category',
                items: [
                    { name: 'Thuốc', url: '/src/pages/catalog/drugs-list.html', icon: 'medication' },
                    { name: 'Nhà cung cấp', url: '/src/pages/catalog/suppliers-list.html', icon: 'business' },
                    { name: 'Khách hàng', url: '/src/pages/catalog/customers-list.html', icon: 'group' },
                    { name: 'Chi nhánh', url: '/src/pages/catalog/branches-list.html', icon: 'storefront' }
                ]
            },
            {
                title: 'Báo cáo',
                icon: 'bar_chart',
                items: [
                    { name: 'Doanh thu', url: '/src/pages/reports/revenue.html', icon: 'monetization_on' },
                    { name: 'Lợi nhuận', url: '/src/pages/reports/profit.html', icon: 'trending_up' },
                    { name: 'Thuốc bán chạy', url: '/src/pages/reports/drug-sales.html', icon: 'local_fire_department' },
                    { name: 'Báo cáo nhập hàng', url: '/src/pages/reports/purchase-report.html', icon: 'move_to_inbox' },
                    { name: 'Công nợ NCC', url: '/src/pages/reports/supplier-debt.html', icon: 'credit_card' },
                    { name: 'Báo cáo tồn kho', url: '/src/pages/reports/inventory-report.html', icon: 'inventory_2' },
                    { name: 'Báo cáo hết hạn', url: '/src/pages/reports/extra.html?report=expiry', icon: 'event_busy' },
                    { name: 'Báo cáo chuyển kho', url: '/src/pages/reports/extra.html?report=transfers', icon: 'local_shipping' },
                    { name: 'So sánh chi nhánh', url: '/src/pages/reports/extra.html?report=comparison', icon: 'compare_arrows' },
                    { name: 'Dashboard báo cáo', url: '/src/pages/reports/extra.html?report=dashboard', icon: 'analytics' },
                    { name: 'Sổ đơn thuốc', url: '/src/pages/reports/extra.html?report=prescriptions', icon: 'prescriptions' }
                ]
            },
            {
                title: 'Quản trị',
                icon: 'admin_panel_settings',
                items: [
                    { name: 'Người dùng', url: '/src/pages/admin/users-list.html', icon: 'person' },
                    { name: 'Vai trò & Quyền', url: '/src/pages/admin/roles-list.html', icon: 'verified_user' },
                    { name: 'Nhật ký hệ thống', url: '/src/pages/admin/audit-logs-list.html', icon: 'history' },
                    { name: 'Nhóm thuốc / NSX / ĐVT', url: '/src/pages/catalog/references.html', icon: 'library_books' },
                    { name: 'Cấu hình hệ thống', url: '/src/pages/admin/system-settings.html', icon: 'settings' },
                    { name: 'Consul UI', url: 'http://localhost:8500/ui/', icon: 'explore' }
                ]
            }
        ];

        return `
            <aside class="fixed left-0 top-0 h-screen w-64 bg-gradient-to-b from-purple-800 to-purple-900 text-white overflow-y-auto z-40 hidden lg:block">
                <!-- Logo -->
                <div class="p-4 border-b border-purple-700">
                    <div class="flex items-center gap-3">
                        <div class="w-10 h-10 rounded-xl bg-white/15 flex items-center justify-center shrink-0">
                            ${this.renderIcon('local_pharmacy', 'g-icon-24 text-2xl text-white')}
                        </div>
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
                                ${this.renderIcon(section.icon, 'g-icon-16 text-base shrink-0')}
                                <span>${section.title}</span>
                            </div>
                            <ul class="space-y-1">
                                ${section.items.map(item => `
                                    <li>
                                        <a href="${item.url}" 
                                           class="flex items-center gap-3 px-3 py-2 rounded-lg hover:bg-purple-700 transition-colors ${
                                               window.location.pathname.includes(item.url) ? 'bg-purple-700' : ''
                                           }">
                                            ${this.renderIcon(item.icon, 'g-icon-20 text-[20px] shrink-0 text-purple-200')}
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
                    <button id="mobile-menu-btn" class="lg:hidden inline-flex items-center justify-center text-gray-600 hover:text-gray-900">
                        ${this.renderIcon('menu', 'g-icon-24 text-2xl')}
                    </button>

                    <!-- Breadcrumb -->
                    <div id="breadcrumb" class="text-sm text-gray-600 inline-flex items-center flex-wrap">
                        <a href="/src/pages/dashboard/index.html" class="hover:text-purple-600">Trang chủ</a>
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
                        <button class="relative inline-flex items-center justify-center text-gray-600 hover:text-gray-900">
                            ${this.renderIcon('notifications', 'g-icon-24 text-2xl')}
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
                                ${this.renderIcon('expand_more', 'g-icon-20 text-xl text-gray-600')}
                            </button>

                            <!-- Dropdown Menu -->
                            <div id="user-menu-dropdown" class="hidden absolute right-0 mt-2 w-48 bg-white rounded-lg shadow-lg py-2 z-50">
                                <a href="/src/pages/auth/profile.html" class="flex items-center gap-2 px-4 py-2 text-sm text-gray-700 hover:bg-gray-100">
                                    ${this.renderIcon('person', 'g-icon-18 text-lg text-gray-500')}
                                    <span>Hồ sơ cá nhân</span>
                                </a>
                                <a href="/src/pages/auth/change-password.html" class="flex items-center gap-2 px-4 py-2 text-sm text-gray-700 hover:bg-gray-100">
                                    ${this.renderIcon('lock', 'g-icon-18 text-lg text-gray-500')}
                                    <span>Đổi mật khẩu</span>
                                </a>
                                <hr class="my-2">
                                <button id="logout-btn" class="w-full flex items-center gap-2 text-left px-4 py-2 text-sm text-red-600 hover:bg-red-50">
                                    ${this.renderIcon('logout', 'g-icon-18 text-lg')}
                                    <span>Đăng xuất</span>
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

        await this.mount();
    }

    async mount() {
        if (!this._eventsBound) {
            this.setupEventListeners();
        }
        if (!this._branchesLoaded) {
            await this.loadBranches();
        }
    }

    /**
     * Setup event listeners
     */
    setupEventListeners() {
        if (this._eventsBound) return;
        const userMenuBtn = document.getElementById('user-menu-btn');
        const userMenuDropdown = document.getElementById('user-menu-dropdown');
        if (!userMenuBtn && !document.getElementById('branch-selector')) return;
        this._eventsBound = true;
        
        if (userMenuBtn) {
            userMenuBtn.addEventListener('click', () => {
                userMenuDropdown?.classList.toggle('hidden');
            });
        }

        // Close dropdown when clicking outside
        document.addEventListener('click', (e) => {
            if (!document.getElementById('user-menu')?.contains(e.target)) {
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
        if (!selector || this._branchesLoaded) return;
        this._branchesLoaded = true;

        try {
            const response = await CatalogAPI.getBranches();
            const branches = Array.isArray(response.data)
                ? response.data
                : (response.data?.items || []);
            if (response.success) {
                const isAdmin = this.currentUser?.roleCode === 'AD';
                const allOption = isAdmin ? '<option value="">Tất cả chi nhánh</option>' : '';
                selector.innerHTML = allOption + branches.map(branch => {
                    const id = branch.id ?? branch.branchId;
                    const name = branch.name ?? branch.branchName;
                    return `<option value="${id}" ${id == this.currentBranch ? 'selected' : ''}>${name}</option>`;
                }).join('');
            }
        } catch (error) {
            console.error('Error loading branches:', error);
            this._branchesLoaded = false;
        }
    }

    /**
     * Update breadcrumb
     */
    updateBreadcrumb(items) {
        const breadcrumb = document.getElementById('breadcrumb');
        if (!breadcrumb) return;

        breadcrumb.innerHTML = `
            <a href="/src/pages/dashboard/index.html" class="hover:text-purple-600">Trang chủ</a>
            ${items.map((item, index) => `
                ${this.renderIcon('chevron_right', 'g-icon-16 text-base text-gray-400 mx-1')}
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
