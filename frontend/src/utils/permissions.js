/**
 * Centralized RBAC permission codes, role codes, menu configuration,
 * and route access helpers matching auth-service & API Gateway policies.
 */

const PERMISSIONS = Object.freeze({
    USER_MANAGE: 'USER_MANAGE',
    CATALOG_MANAGE: 'CATALOG_MANAGE',
    PURCHASE_MANAGE: 'PURCHASE_MANAGE',
    INVENTORY_MANAGE: 'INVENTORY_MANAGE',
    SALE_CREATE: 'SALE_CREATE',
    REPORT_VIEW: 'REPORT_VIEW'
});

const ROLES = Object.freeze({
    ADMIN: 'AD',
    WAREHOUSE: 'WH',
    SALES_PHARMACIST: 'SP'
});

const freezeRule = (rule) => {
    if (!rule) return null;
    const frozen = {};
    if (Array.isArray(rule.roles)) {
        frozen.roles = Object.freeze([...rule.roles]);
    }
    if (Array.isArray(rule.allPermissions)) {
        frozen.allPermissions = Object.freeze([...rule.allPermissions]);
    }
    if (Array.isArray(rule.anyPermissions)) {
        frozen.anyPermissions = Object.freeze([...rule.anyPermissions]);
    }
    return Object.freeze(frozen);
};

const freezeItem = (item) => Object.freeze({
    ...item,
    access: freezeRule(item.access)
});

const freezeSection = (section) => Object.freeze({
    ...section,
    items: Object.freeze(section.items.map(freezeItem))
});

const MENU_SECTIONS = Object.freeze([
    freezeSection({
        title: 'Tổng quan',
        icon: 'grid_view',
        items: [
            {
                name: 'Dashboard',
                url: '/src/pages/dashboard/index.html',
                icon: 'dashboard',
                access: null
            },
            {
                name: 'Ashaka',
                url: '/src/pages/ai-chat/index.html',
                icon: 'smart_toy',
                iconUrl: '/images/ashaka-icon.png',
                access: { roles: [ROLES.ADMIN, ROLES.WAREHOUSE, ROLES.SALES_PHARMACIST] }
            }
        ]
    }),
    freezeSection({
        title: 'Bán hàng',
        icon: 'sell',
        items: [
            {
                name: 'POS Bán hàng',
                url: '/src/pages/sales/pos.html',
                icon: 'point_of_sale',
                access: { allPermissions: [PERMISSIONS.SALE_CREATE] }
            },
            {
                name: 'Hóa đơn',
                url: '/src/pages/sales/invoices-list.html',
                icon: 'receipt_long',
                access: { allPermissions: [PERMISSIONS.SALE_CREATE] }
            },
            {
                name: 'Đơn thuốc',
                url: '/src/pages/sales/prescriptions-list.html',
                icon: 'prescriptions',
                access: { allPermissions: [PERMISSIONS.SALE_CREATE] }
            },
            {
                name: 'Trả hàng',
                url: '/src/pages/sales/returns-list.html',
                icon: 'assignment_return',
                access: { allPermissions: [PERMISSIONS.SALE_CREATE] }
            },
            {
                name: 'Ca làm việc',
                url: '/src/pages/sales/shifts-history.html',
                icon: 'schedule',
                access: { allPermissions: [PERMISSIONS.SALE_CREATE] }
            }
        ]
    }),
    freezeSection({
        title: 'Nhập hàng',
        icon: 'shopping_cart',
        items: [
            {
                name: 'Đơn đặt hàng',
                url: '/src/pages/purchase/orders-list.html',
                icon: 'list_alt',
                access: { allPermissions: [PERMISSIONS.PURCHASE_MANAGE] }
            },
            {
                name: 'Phiếu nhập',
                url: '/src/pages/purchase/receipts-list.html',
                icon: 'move_to_inbox',
                access: { allPermissions: [PERMISSIONS.PURCHASE_MANAGE] }
            },
            {
                name: 'Trả hàng NCC',
                url: '/src/pages/purchase/supplier-returns-list.html',
                icon: 'undo',
                access: { allPermissions: [PERMISSIONS.PURCHASE_MANAGE] }
            },
            {
                name: 'Thanh toán NCC',
                url: '/src/pages/purchase/supplier-payments-list.html',
                icon: 'payments',
                access: { allPermissions: [PERMISSIONS.PURCHASE_MANAGE] }
            }
        ]
    }),
    freezeSection({
        title: 'Tồn kho',
        icon: 'inventory_2',
        items: [
            {
                name: 'Tồn kho',
                url: '/src/pages/inventory/stock-list.html',
                icon: 'warehouse',
                access: { allPermissions: [PERMISSIONS.INVENTORY_MANAGE] }
            },
            {
                name: 'Lô thuốc',
                url: '/src/pages/inventory/lots-list.html',
                icon: 'label',
                access: { allPermissions: [PERMISSIONS.INVENTORY_MANAGE] }
            },
            {
                name: 'Chuyển kho',
                url: '/src/pages/inventory/transfers-list.html',
                icon: 'local_shipping',
                access: { allPermissions: [PERMISSIONS.INVENTORY_MANAGE] }
            },
            {
                name: 'Kiểm kê',
                url: '/src/pages/inventory/stocktakes-list.html',
                icon: 'fact_check',
                access: { allPermissions: [PERMISSIONS.INVENTORY_MANAGE] }
            },
            {
                name: 'Điều chỉnh',
                url: '/src/pages/inventory/adjustments-list.html',
                icon: 'tune',
                access: { allPermissions: [PERMISSIONS.INVENTORY_MANAGE] }
            },
            {
                name: 'Cảnh báo tồn thấp',
                url: '/src/pages/inventory/alerts-low-stock.html',
                icon: 'warning',
                access: { allPermissions: [PERMISSIONS.INVENTORY_MANAGE] }
            },
            {
                name: 'Cảnh báo hết hạn',
                url: '/src/pages/inventory/alerts-expiry.html',
                icon: 'event_busy',
                access: { allPermissions: [PERMISSIONS.INVENTORY_MANAGE] }
            },
            {
                name: 'Hủy hàng',
                url: '/src/pages/inventory/disposals-list.html',
                icon: 'delete',
                access: { allPermissions: [PERMISSIONS.INVENTORY_MANAGE] }
            },
            {
                name: 'Thẻ kho',
                url: '/src/pages/inventory/ledger.html',
                icon: 'menu_book',
                access: { allPermissions: [PERMISSIONS.INVENTORY_MANAGE] }
            },
            {
                name: 'Yêu cầu chuyển kho',
                url: '/src/pages/inventory/transfer-requests.html',
                icon: 'forward_to_inbox',
                access: { allPermissions: [PERMISSIONS.INVENTORY_MANAGE] }
            }
        ]
    }),
    freezeSection({
        title: 'Danh mục',
        icon: 'category',
        items: [
            {
                name: 'Thuốc',
                url: '/src/pages/catalog/drugs-list.html',
                icon: 'medication',
                access: { allPermissions: [PERMISSIONS.CATALOG_MANAGE] }
            },
            {
                name: 'Nhà cung cấp',
                url: '/src/pages/catalog/suppliers-list.html',
                icon: 'business',
                access: { allPermissions: [PERMISSIONS.CATALOG_MANAGE] }
            },
            {
                name: 'Khách hàng',
                url: '/src/pages/catalog/customers-list.html',
                icon: 'group',
                access: { allPermissions: [PERMISSIONS.CATALOG_MANAGE] }
            },
            {
                name: 'Chi nhánh',
                url: '/src/pages/catalog/branches-list.html',
                icon: 'storefront',
                access: { allPermissions: [PERMISSIONS.CATALOG_MANAGE] }
            }
        ]
    }),
    freezeSection({
        title: 'Báo cáo',
        icon: 'bar_chart',
        items: [
            {
                name: 'Doanh thu',
                url: '/src/pages/reports/revenue.html',
                icon: 'monetization_on',
                access: { allPermissions: [PERMISSIONS.REPORT_VIEW, PERMISSIONS.SALE_CREATE] }
            },
            {
                name: 'Lợi nhuận',
                url: '/src/pages/reports/profit.html',
                icon: 'trending_up',
                access: { allPermissions: [PERMISSIONS.REPORT_VIEW], roles: [ROLES.ADMIN] }
            },
            {
                name: 'Thuốc bán chạy',
                url: '/src/pages/reports/drug-sales.html',
                icon: 'local_fire_department',
                access: { allPermissions: [PERMISSIONS.REPORT_VIEW] }
            },
            {
                name: 'Báo cáo nhập hàng',
                url: '/src/pages/reports/purchase-report.html',
                icon: 'move_to_inbox',
                access: { allPermissions: [PERMISSIONS.REPORT_VIEW, PERMISSIONS.PURCHASE_MANAGE] }
            },
            {
                name: 'Công nợ NCC',
                url: '/src/pages/reports/supplier-debt.html',
                icon: 'credit_card',
                access: { allPermissions: [PERMISSIONS.REPORT_VIEW, PERMISSIONS.PURCHASE_MANAGE] }
            },
            {
                name: 'Báo cáo tồn kho',
                url: '/src/pages/reports/inventory-report.html',
                icon: 'inventory_2',
                access: { allPermissions: [PERMISSIONS.REPORT_VIEW] }
            },
            {
                name: 'Báo cáo hết hạn',
                url: '/src/pages/reports/extra.html?report=expiry',
                icon: 'event_busy',
                access: { allPermissions: [PERMISSIONS.REPORT_VIEW, PERMISSIONS.INVENTORY_MANAGE] }
            },
            {
                name: 'Báo cáo chuyển kho',
                url: '/src/pages/reports/extra.html?report=transfers',
                icon: 'local_shipping',
                access: { allPermissions: [PERMISSIONS.REPORT_VIEW, PERMISSIONS.INVENTORY_MANAGE] }
            },
            {
                name: 'So sánh chi nhánh',
                url: '/src/pages/reports/extra.html?report=comparison',
                icon: 'compare_arrows',
                access: { allPermissions: [PERMISSIONS.REPORT_VIEW], roles: [ROLES.ADMIN] }
            },
            {
                name: 'Dashboard báo cáo',
                url: '/src/pages/reports/extra.html?report=dashboard',
                icon: 'analytics',
                access: { allPermissions: [PERMISSIONS.REPORT_VIEW] }
            },
            {
                name: 'Sổ đơn thuốc',
                url: '/src/pages/reports/extra.html?report=prescriptions',
                icon: 'prescriptions',
                access: { allPermissions: [PERMISSIONS.REPORT_VIEW, PERMISSIONS.SALE_CREATE] }
            }
        ]
    }),
    freezeSection({
        title: 'Quản trị',
        icon: 'admin_panel_settings',
        items: [
            {
                name: 'Người dùng',
                url: '/src/pages/admin/users-list.html',
                icon: 'person',
                access: { allPermissions: [PERMISSIONS.USER_MANAGE], roles: [ROLES.ADMIN] }
            },
            {
                name: 'Vai trò & Quyền',
                url: '/src/pages/admin/roles-list.html',
                icon: 'verified_user',
                access: { allPermissions: [PERMISSIONS.USER_MANAGE], roles: [ROLES.ADMIN] }
            },
            {
                name: 'Nhật ký hệ thống',
                url: '/src/pages/admin/audit-logs-list.html',
                icon: 'history',
                access: { allPermissions: [PERMISSIONS.USER_MANAGE], roles: [ROLES.ADMIN] }
            },
            {
                name: 'Nhóm thuốc / NSX / ĐVT',
                url: '/src/pages/catalog/references.html',
                icon: 'library_books',
                access: { allPermissions: [PERMISSIONS.CATALOG_MANAGE] }
            },
            {
                name: 'Cấu hình hệ thống',
                url: '/src/pages/admin/system-settings.html',
                icon: 'settings',
                access: { allPermissions: [PERMISSIONS.USER_MANAGE], roles: [ROLES.ADMIN] }
            },
            {
                name: 'Kho tri thức AI',
                url: '/src/pages/admin/ai-knowledge.html',
                icon: 'auto_stories',
                access: { allPermissions: [PERMISSIONS.USER_MANAGE], roles: [ROLES.ADMIN] }
            },
            {
                name: 'Consul UI',
                url: 'http://localhost:8500/ui/',
                icon: 'explore',
                external: true,
                access: { allPermissions: [PERMISSIONS.USER_MANAGE], roles: [ROLES.ADMIN] }
            }
        ]
    })
]);

const EXTRA_ROUTE_RULES = Object.freeze({
    '/src/pages/auth/profile.html': null,
    '/src/pages/auth/change-password.html': null,
    '/src/pages/sales/invoice-detail.html': freezeRule({ allPermissions: [PERMISSIONS.SALE_CREATE] }),
    '/src/pages/sales/prescriptions-form.html': freezeRule({ allPermissions: [PERMISSIONS.SALE_CREATE] }),
    '/src/pages/sales/returns-create.html': freezeRule({ allPermissions: [PERMISSIONS.SALE_CREATE] }),
    '/src/pages/sales/shifts-open.html': freezeRule({ allPermissions: [PERMISSIONS.SALE_CREATE] }),
    '/src/pages/sales/shifts-close.html': freezeRule({ allPermissions: [PERMISSIONS.SALE_CREATE] }),
    '/src/pages/purchase/orders-form.html': freezeRule({ allPermissions: [PERMISSIONS.PURCHASE_MANAGE] }),
    '/src/pages/purchase/receipts-form.html': freezeRule({ allPermissions: [PERMISSIONS.PURCHASE_MANAGE] }),
    '/src/pages/inventory/transfers-form.html': freezeRule({ allPermissions: [PERMISSIONS.INVENTORY_MANAGE] }),
    '/src/pages/inventory/transfer-receive.html': freezeRule({ allPermissions: [PERMISSIONS.INVENTORY_MANAGE] }),
    '/src/pages/inventory/stocktakes-form.html': freezeRule({ allPermissions: [PERMISSIONS.INVENTORY_MANAGE] }),
    '/src/pages/inventory/adjustments-form.html': freezeRule({ allPermissions: [PERMISSIONS.INVENTORY_MANAGE] }),
    '/src/pages/inventory/disposals-form.html': freezeRule({ allPermissions: [PERMISSIONS.INVENTORY_MANAGE] }),
    '/src/pages/catalog/drugs-form.html': freezeRule({ allPermissions: [PERMISSIONS.CATALOG_MANAGE] }),
    '/src/pages/catalog/drugs-detail.html': freezeRule({ allPermissions: [PERMISSIONS.CATALOG_MANAGE] }),
    '/src/pages/catalog/suppliers-form.html': freezeRule({ allPermissions: [PERMISSIONS.CATALOG_MANAGE] }),
    '/src/pages/catalog/customers-form.html': freezeRule({ allPermissions: [PERMISSIONS.CATALOG_MANAGE] }),
    '/src/pages/catalog/branches-form.html': freezeRule({ allPermissions: [PERMISSIONS.CATALOG_MANAGE] }),
    '/src/pages/admin/users-form.html': freezeRule({ allPermissions: [PERMISSIONS.USER_MANAGE], roles: [ROLES.ADMIN] }),
    '/src/pages/admin/roles-form.html': freezeRule({ allPermissions: [PERMISSIONS.USER_MANAGE], roles: [ROLES.ADMIN] })
});

const EXTRA_REPORT_PATH = '/src/pages/reports/extra.html';

function normalizeCode(value) {
    if (typeof value !== 'string') return '';
    return value.trim().toUpperCase();
}

function getUserPermissions(user) {
    const result = new Set();
    if (!user || !Array.isArray(user.permissions)) {
        return result;
    }
    for (const permission of user.permissions) {
        const code = normalizeCode(permission);
        if (code) result.add(code);
    }
    return result;
}

function getUserRoles(user) {
    const result = new Set();
    if (!user) {
        return result;
    }
    if (typeof user.roleCode === 'string') {
        const code = normalizeCode(user.roleCode);
        if (code) result.add(code);
    }
    if (typeof user.role === 'string') {
        const code = normalizeCode(user.role);
        if (code) result.add(code);
    }
    if (Array.isArray(user.roles)) {
        for (const role of user.roles) {
            const code = normalizeCode(role);
            if (code) result.add(code);
        }
    }
    return result;
}

function canAccess(user, accessRule) {
    if (!user) return false;
    if (!accessRule) return true;

    const roles = Array.isArray(accessRule.roles) ? accessRule.roles : [];
    const allPermissions = Array.isArray(accessRule.allPermissions) ? accessRule.allPermissions : [];
    const anyPermissions = Array.isArray(accessRule.anyPermissions) ? accessRule.anyPermissions : [];

    if (roles.length === 0 && allPermissions.length === 0 && anyPermissions.length === 0) {
        return true;
    }

    if (roles.length > 0) {
        const userRoles = getUserRoles(user);
        const roleMatched = roles.some((role) => userRoles.has(normalizeCode(role)));
        if (!roleMatched) return false;
    }

    if (allPermissions.length > 0) {
        const userPermissions = getUserPermissions(user);
        const allMatched = allPermissions.every((perm) => userPermissions.has(normalizeCode(perm)));
        if (!allMatched) return false;
    }

    if (anyPermissions.length > 0) {
        const userPermissions = getUserPermissions(user);
        const anyMatched = anyPermissions.some((perm) => userPermissions.has(normalizeCode(perm)));
        if (!anyMatched) return false;
    }

    return true;
}

function isExternalUrl(value) {
    return typeof value === 'string' && /^https?:\/\//i.test(value.trim());
}

function parseRouteLocation(urlOrPath, search = '', applyExtraReportDefault = false) {
    const raw = typeof urlOrPath === 'string' ? urlOrPath.trim() : '';
    if (!raw) {
        return {
            isExternal: false,
            fullUrl: '',
            pathname: '',
            params: new URLSearchParams(),
            hasQuery: false
        };
    }

    if (isExternalUrl(raw)) {
        return {
            isExternal: true,
            fullUrl: raw,
            pathname: '',
            params: new URLSearchParams(),
            hasQuery: false
        };
    }

    const qIndex = raw.indexOf('?');
    let pathname = qIndex >= 0 ? raw.slice(0, qIndex) : raw;
    const inlineQuery = qIndex >= 0 ? raw.slice(qIndex + 1) : '';
    const extraQuery = typeof search === 'string'
        ? (search.startsWith('?') ? search.slice(1) : search)
        : '';
    const combinedQuery = inlineQuery || extraQuery;

    if (!pathname.startsWith('/')) {
        pathname = '/' + pathname;
    }
    if (pathname.length > 1 && pathname.endsWith('/')) {
        pathname = pathname.slice(0, -1);
    }

    const params = new URLSearchParams(combinedQuery);
    const hasQuery = params.toString().length > 0;

    if (applyExtraReportDefault && (pathname === EXTRA_REPORT_PATH || pathname.endsWith(EXTRA_REPORT_PATH))) {
        if (!params.get('report')) {
            params.set('report', 'expiry');
        }
    }

    return {
        isExternal: false,
        fullUrl: raw,
        pathname,
        params,
        hasQuery
    };
}

function getVisibleMenuSections(user) {
    if (!user) return [];
    const sections = [];
    for (const section of MENU_SECTIONS) {
        const items = section.items.filter((item) => canAccess(user, item.access));
        if (items.length > 0) {
            sections.push({
                ...section,
                items
            });
        }
    }
    return sections;
}

function findRouteAccessRule(urlOrPath, search = '') {
    const target = parseRouteLocation(urlOrPath, search, true);

    for (const section of MENU_SECTIONS) {
        for (const item of section.items) {
            if (item.external || isExternalUrl(item.url)) {
                if (target.isExternal && target.fullUrl === item.url) {
                    return { matched: true, rule: item.access ?? null };
                }
                continue;
            }

            const itemLoc = parseRouteLocation(item.url, '', false);
            if (target.pathname !== itemLoc.pathname) {
                continue;
            }

            if (itemLoc.params.has('report')) {
                if (target.params.get('report') === itemLoc.params.get('report')) {
                    return { matched: true, rule: item.access ?? null };
                }
                continue;
            }

            return { matched: true, rule: item.access ?? null };
        }
    }

    if (!target.isExternal && Object.prototype.hasOwnProperty.call(EXTRA_ROUTE_RULES, target.pathname)) {
        return { matched: true, rule: EXTRA_ROUTE_RULES[target.pathname] ?? null };
    }

    return { matched: false, rule: null };
}

function canAccessUrl(user, urlOrPath, search = '') {
    if (!user) return false;
    const { matched, rule } = findRouteAccessRule(urlOrPath, search);
    if (!matched) return true;
    return canAccess(user, rule);
}

function getFirstAccessibleReportUrl(user) {
    if (!user) return null;
    const reportSection = MENU_SECTIONS.find((section) => section.title === 'Báo cáo');
    if (!reportSection) return null;
    const first = reportSection.items.find((item) => canAccess(user, item.access));
    return first ? first.url : null;
}

function isMenuItemActive(itemUrl, currentPathname, currentSearch = '') {
    if (!itemUrl || isExternalUrl(itemUrl) || !currentPathname) {
        return false;
    }

    const itemLoc = parseRouteLocation(itemUrl, '', false);
    const currentLoc = parseRouteLocation(currentPathname, currentSearch, true);

    if (currentLoc.isExternal || !itemLoc.pathname || !currentLoc.pathname) {
        return false;
    }

    const pathMatches = currentLoc.pathname === itemLoc.pathname
        || currentLoc.pathname.endsWith(itemLoc.pathname);
    if (!pathMatches) {
        return false;
    }

    if (itemLoc.hasQuery) {
        for (const [key, value] of itemLoc.params.entries()) {
            if (currentLoc.params.get(key) !== value) {
                return false;
            }
        }
    }

    return true;
}

export {
    PERMISSIONS,
    ROLES,
    MENU_SECTIONS,
    EXTRA_ROUTE_RULES,
    getUserPermissions,
    getUserRoles,
    canAccess,
    getVisibleMenuSections,
    findRouteAccessRule,
    canAccessUrl,
    getFirstAccessibleReportUrl,
    isMenuItemActive
};
