import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const toDataUrl = (source) =>
    `data:text/javascript;base64,${Buffer.from(source, 'utf8').toString('base64')}`;

const storage = new Map();
globalThis.localStorage = {
    getItem: (key) => (storage.has(key) ? storage.get(key) : null),
    setItem: (key, value) => { storage.set(key, String(value)); },
    removeItem: (key) => { storage.delete(key); },
    clear: () => { storage.clear(); }
};

let meResponse = { success: false, data: null };
globalThis.__testMeHandler = async () => meResponse;
globalThis.__testBranchesHandler = async () => ({ success: true, data: [] });

globalThis.window = {
    CONFIG: {
        API_BASE_URL: 'http://localhost:9000',
        AUTH: {
            TOKEN_KEY: 'pharmacy_token',
            USER_KEY: 'pharmacy_user',
            BRANCH_KEY: 'pharmacy_branch'
        }
    },
    location: {
        pathname: '/src/pages/dashboard/index.html',
        search: '',
        href: 'http://localhost:8080/src/pages/dashboard/index.html'
    }
};

// Load permissions.js directly via data URL
const permissionsSource = readFileSync(
    new URL('../src/utils/permissions.js', import.meta.url),
    'utf8'
);
const permissionsUrl = toDataUrl(permissionsSource);
const permissionsMod = await import(permissionsUrl);
const {
    PERMISSIONS,
    ROLES,
    MENU_SECTIONS,
    canAccess,
    getVisibleMenuSections,
    canAccessUrl,
    getFirstAccessibleReportUrl,
    isMenuItemActive
} = permissionsMod;

// Minimal stub modules for config.js and api.js
const configStubUrl = toDataUrl('export default window.CONFIG;');
const apiStubUrl = toDataUrl(`
    export const AuthAPI = {
        login: async () => ({ success: false }),
        logout: async () => ({ success: true }),
        me: async () => globalThis.__testMeHandler()
    };
    export const CatalogAPI = {
        getBranches: async () => globalThis.__testBranchesHandler()
    };
`);

// Load auth.js with rewritten relative imports
const authSource = readFileSync(
    new URL('../src/utils/auth.js', import.meta.url),
    'utf8'
)
    .replace("import CONFIG from './config.js';", `import CONFIG from '${configStubUrl}';`)
    .replace("import { AuthAPI } from '../services/api.js';", `import { AuthAPI } from '${apiStubUrl}';`)
    .replace("from './permissions.js';", `from '${permissionsUrl}';`);
const authUrl = toDataUrl(authSource);
const { Auth } = await import(authUrl);

// Load MainLayout.js with rewritten relative imports
const layoutSource = readFileSync(
    new URL('../src/layouts/MainLayout.js', import.meta.url),
    'utf8'
)
    .replace("import Auth from '../utils/auth.js';", `import Auth from '${authUrl}';`)
    .replace("import { CatalogAPI } from '../services/api.js';", `import { CatalogAPI } from '${apiStubUrl}';`)
    .replace("from '../utils/permissions.js';", `from '${permissionsUrl}';`);
const { MainLayout } = await import(toDataUrl(layoutSource));

const adminUser = {
    userId: 1,
    username: 'admin.demo',
    fullName: 'Quản trị hệ thống',
    roleCode: ROLES.ADMIN,
    roleName: 'Quản trị viên',
    permissions: [
        PERMISSIONS.USER_MANAGE,
        PERMISSIONS.CATALOG_MANAGE,
        PERMISSIONS.PURCHASE_MANAGE,
        PERMISSIONS.INVENTORY_MANAGE,
        PERMISSIONS.SALE_CREATE,
        PERMISSIONS.REPORT_VIEW
    ]
};

const warehouseUser = {
    userId: 2,
    username: 'warehouse.demo',
    fullName: 'Nhân viên kho',
    roleCode: ROLES.WAREHOUSE,
    roleName: 'Nhân viên kho',
    permissions: [
        PERMISSIONS.PURCHASE_MANAGE,
        PERMISSIONS.INVENTORY_MANAGE,
        PERMISSIONS.REPORT_VIEW
    ]
};

const pharmacistUser = {
    userId: 3,
    username: 'pharmacist.demo',
    fullName: 'Dược sĩ bán hàng',
    roleCode: ROLES.SALES_PHARMACIST,
    roleName: 'Bán hàng/Dược sĩ',
    permissions: [
        PERMISSIONS.SALE_CREATE,
        PERMISSIONS.REPORT_VIEW
    ]
};

const sectionMap = (sections) =>
    Object.fromEntries(sections.map((section) => [section.title, section.items.map((i) => i.url)]));

// 1. AD sees all 7 sections and 41 items
const totalMenuItems = MENU_SECTIONS.reduce((sum, s) => sum + s.items.length, 0);
assert.equal(MENU_SECTIONS.length, 7);
assert.equal(totalMenuItems, 41);

const adSections = getVisibleMenuSections(adminUser);
assert.equal(adSections.length, 7);
assert.equal(adSections.reduce((sum, s) => sum + s.items.length, 0), 41);

// 2. WH sees expected sections and report items
const whSections = getVisibleMenuSections(warehouseUser);
const whMap = sectionMap(whSections);
assert.deepEqual(Object.keys(whMap), ['Tổng quan', 'Nhập hàng', 'Tồn kho', 'Báo cáo']);
assert.equal(whMap['Tổng quan'].length, 1);
assert.equal(whMap['Nhập hàng'].length, 4);
assert.equal(whMap['Tồn kho'].length, 10);
assert.deepEqual(whMap['Báo cáo'], [
    '/src/pages/reports/drug-sales.html',
    '/src/pages/reports/purchase-report.html',
    '/src/pages/reports/supplier-debt.html',
    '/src/pages/reports/inventory-report.html',
    '/src/pages/reports/extra.html?report=expiry',
    '/src/pages/reports/extra.html?report=transfers',
    '/src/pages/reports/extra.html?report=dashboard'
]);
assert.equal(canAccessUrl(warehouseUser, '/src/pages/sales/pos.html'), false);
assert.equal(canAccessUrl(warehouseUser, '/src/pages/catalog/drugs-list.html'), false);
assert.equal(canAccessUrl(warehouseUser, '/src/pages/admin/users-list.html'), false);
assert.equal(canAccessUrl(warehouseUser, '/src/pages/reports/revenue.html'), false);
assert.equal(canAccessUrl(warehouseUser, '/src/pages/reports/profit.html'), false);
assert.equal(canAccessUrl(warehouseUser, '/src/pages/reports/extra.html?report=comparison'), false);
assert.equal(canAccessUrl(warehouseUser, '/src/pages/reports/extra.html?report=prescriptions'), false);

// 3. SP sees expected sections and report items
const spSections = getVisibleMenuSections(pharmacistUser);
const spMap = sectionMap(spSections);
assert.deepEqual(Object.keys(spMap), ['Tổng quan', 'Bán hàng', 'Báo cáo']);
assert.equal(spMap['Tổng quan'].length, 1);
assert.equal(spMap['Bán hàng'].length, 5);
assert.deepEqual(spMap['Báo cáo'], [
    '/src/pages/reports/revenue.html',
    '/src/pages/reports/drug-sales.html',
    '/src/pages/reports/inventory-report.html',
    '/src/pages/reports/extra.html?report=dashboard',
    '/src/pages/reports/extra.html?report=prescriptions'
]);
assert.equal(canAccessUrl(pharmacistUser, '/src/pages/purchase/orders-list.html'), false);
assert.equal(canAccessUrl(pharmacistUser, '/src/pages/inventory/stock-list.html'), false);
assert.equal(canAccessUrl(pharmacistUser, '/src/pages/catalog/drugs-list.html'), false);
assert.equal(canAccessUrl(pharmacistUser, '/src/pages/admin/users-list.html'), false);
assert.equal(canAccessUrl(pharmacistUser, '/src/pages/reports/profit.html'), false);
assert.equal(canAccessUrl(pharmacistUser, '/src/pages/reports/purchase-report.html'), false);
assert.equal(canAccessUrl(pharmacistUser, '/src/pages/reports/supplier-debt.html'), false);
assert.equal(canAccessUrl(pharmacistUser, '/src/pages/reports/extra.html?report=expiry'), false);
assert.equal(canAccessUrl(pharmacistUser, '/src/pages/reports/extra.html?report=transfers'), false);
assert.equal(canAccessUrl(pharmacistUser, '/src/pages/reports/extra.html?report=comparison'), false);

// 4. Revoking REPORT_VIEW from WH removes entire Báo cáo section
const whNoReport = {
    ...warehouseUser,
    permissions: [PERMISSIONS.PURCHASE_MANAGE, PERMISSIONS.INVENTORY_MANAGE]
};
const whNoReportMap = sectionMap(getVisibleMenuSections(whNoReport));
assert.deepEqual(Object.keys(whNoReportMap), ['Tổng quan', 'Nhập hàng', 'Tồn kho']);
assert.equal(getFirstAccessibleReportUrl(whNoReport), null);
assert.equal(getFirstAccessibleReportUrl(warehouseUser), '/src/pages/reports/drug-sales.html');
assert.equal(getFirstAccessibleReportUrl(pharmacistUser), '/src/pages/reports/revenue.html');
assert.equal(getFirstAccessibleReportUrl(adminUser), '/src/pages/reports/revenue.html');

// 5. Empty permissions sees only Tổng quan -> Dashboard
const emptyPermUser = { ...pharmacistUser, permissions: [] };
const emptyPermMap = sectionMap(getVisibleMenuSections(emptyPermUser));
assert.deepEqual(emptyPermMap, { 'Tổng quan': ['/src/pages/dashboard/index.html'] });
assert.equal(canAccess(null, null), false);

// 6. canAccessUrl handles sub-pages, auth pages, and extra.html default report
assert.equal(canAccessUrl(pharmacistUser, '/src/pages/auth/profile.html'), true);
assert.equal(canAccessUrl(pharmacistUser, '/src/pages/auth/change-password.html'), true);
assert.equal(canAccessUrl(pharmacistUser, '/src/pages/sales/invoice-detail.html'), true);
assert.equal(canAccessUrl(pharmacistUser, '/src/pages/sales/shifts-open.html'), true);
assert.equal(canAccessUrl(warehouseUser, '/src/pages/sales/invoice-detail.html'), false);
assert.equal(canAccessUrl(warehouseUser, '/src/pages/purchase/receipts-form.html'), true);
assert.equal(canAccessUrl(warehouseUser, '/src/pages/inventory/transfers-form.html'), true);
assert.equal(canAccessUrl(pharmacistUser, '/src/pages/inventory/transfers-form.html'), false);
assert.equal(canAccessUrl(adminUser, '/src/pages/admin/users-form.html'), true);
assert.equal(canAccessUrl(warehouseUser, '/src/pages/admin/users-form.html'), false);
assert.equal(canAccessUrl(adminUser, '/src/pages/catalog/drugs-detail.html'), true);
assert.equal(canAccessUrl(warehouseUser, '/src/pages/catalog/drugs-detail.html'), false);
// extra.html without query defaults to 'expiry' (requires REPORT_VIEW + INVENTORY_MANAGE)
assert.equal(canAccessUrl(warehouseUser, '/src/pages/reports/extra.html', ''), true);
assert.equal(canAccessUrl(pharmacistUser, '/src/pages/reports/extra.html', ''), false);
assert.equal(canAccessUrl(pharmacistUser, '/src/pages/reports/extra.html', '?report=prescriptions'), true);
assert.equal(canAccessUrl(adminUser, '/src/pages/reports/extra.html', '?report=comparison'), true);
assert.equal(canAccessUrl(warehouseUser, '/src/pages/reports/extra.html', '?report=comparison'), false);

// 7. isMenuItemActive matches query-string report URLs and rejects external links
assert.equal(
    isMenuItemActive('/src/pages/reports/extra.html?report=expiry', '/src/pages/reports/extra.html', ''),
    true
);
assert.equal(
    isMenuItemActive('/src/pages/reports/extra.html?report=transfers', '/src/pages/reports/extra.html', '?report=transfers'),
    true
);
assert.equal(
    isMenuItemActive('/src/pages/reports/extra.html?report=expiry', '/src/pages/reports/extra.html', '?report=transfers'),
    false
);
assert.equal(
    isMenuItemActive('http://localhost:8500/ui/', '/src/pages/dashboard/index.html', ''),
    false
);

// 8. Auth helpers and refreshCurrentUser
localStorage.setItem('pharmacy_token', 'test-token');
localStorage.setItem('pharmacy_user', JSON.stringify(warehouseUser));
assert.equal(Auth.hasRole('WH'), true);
assert.equal(Auth.hasRole('wh'), true);
assert.equal(Auth.hasRole('AD'), false);
assert.equal(Auth.hasAnyRole(['AD', 'WH']), true);
assert.equal(Auth.hasPermission('INVENTORY_MANAGE'), true);
assert.equal(Auth.hasPermission('SALE_CREATE'), false);
assert.equal(Auth.hasAllPermissions(['PURCHASE_MANAGE', 'INVENTORY_MANAGE']), true);
assert.equal(Auth.hasAllPermissions(['PURCHASE_MANAGE', 'SALE_CREATE']), false);
assert.equal(Auth.hasAnyPermission(['SALE_CREATE', 'REPORT_VIEW']), true);
assert.equal(Auth.hasAnyPermission(['SALE_CREATE', 'USER_MANAGE']), false);

meResponse = {
    success: true,
    data: {
        userId: 2,
        username: 'warehouse.demo',
        fullName: 'Nhân viên kho',
        roleCode: ROLES.WAREHOUSE,
        roleName: 'Nhân viên kho',
        currentBranchId: 2,
        permissions: [PERMISSIONS.PURCHASE_MANAGE, PERMISSIONS.INVENTORY_MANAGE]
    }
};
const refreshChanged = await Auth.refreshCurrentUser();
assert.equal(refreshChanged.updated, true);
assert.equal(refreshChanged.changed, true);
assert.equal(Auth.hasPermission('REPORT_VIEW'), false);
assert.equal(localStorage.getItem('pharmacy_branch'), '2');

const refreshSame = await Auth.refreshCurrentUser();
assert.equal(refreshSame.updated, true);
assert.equal(refreshSame.changed, false);

// 9. MainLayout HTML output for AD, WH, SP and forbidden URL guard
window.location.pathname = '/src/pages/dashboard/index.html';
window.location.search = '';

const adLayout = new MainLayout(adminUser);
const adHtml = adLayout.render('<div>Admin Page</div>');
assert.match(adHtml, /http:\/\/localhost:8500\/ui\/"[^>]*target="_blank"/);
assert.match(adHtml, /id="header-user-role"[^>]*>Quản trị viên</);
assert.match(adHtml, /href="\/src\/pages\/admin\/users-list\.html"/);
assert.match(adHtml, /id="access-denied-view" class="hidden"/);
assert.match(adHtml, /id="page-content" class=""/);

const whLayout = new MainLayout(warehouseUser);
const whSidebar = whLayout.renderSidebar();
assert.match(whSidebar, /href="\/src\/pages\/purchase\/orders-list\.html"/);
assert.match(whSidebar, /href="\/src\/pages\/inventory\/stock-list\.html"/);
assert.match(whSidebar, /href="\/src\/pages\/reports\/purchase-report\.html"/);
assert.doesNotMatch(whSidebar, />Bán hàng</);
assert.doesNotMatch(whSidebar, />Danh mục</);
assert.doesNotMatch(whSidebar, />Quản trị</);
assert.doesNotMatch(whSidebar, /href="\/src\/pages\/reports\/revenue\.html"/);
assert.doesNotMatch(whSidebar, /href="\/src\/pages\/reports\/profit\.html"/);

const spLayout = new MainLayout(pharmacistUser);
const spSidebar = spLayout.renderSidebar();
assert.match(spSidebar, /href="\/src\/pages\/sales\/pos\.html"/);
assert.match(spSidebar, /href="\/src\/pages\/reports\/revenue\.html"/);
assert.match(spSidebar, /href="\/src\/pages\/reports\/extra\.html\?report=prescriptions"/);
assert.doesNotMatch(spSidebar, />Nhập hàng</);
assert.doesNotMatch(spSidebar, />Tồn kho</);
assert.doesNotMatch(spSidebar, />Danh mục</);
assert.doesNotMatch(spSidebar, />Quản trị</);
assert.doesNotMatch(spSidebar, /href="\/src\/pages\/reports\/profit\.html"/);
assert.doesNotMatch(spSidebar, /href="\/src\/pages\/reports\/supplier-debt\.html"/);

// Visiting a forbidden page shows access-denied-view and hides page-content (preserving DOM node)
window.location.pathname = '/src/pages/admin/users-list.html';
window.location.search = '';
const blockedHtml = whLayout.render('<button id="mustStayInDom">X</button>');
assert.match(blockedHtml, /id="access-denied-view" class=""/);
assert.match(blockedHtml, /Không có quyền truy cập/);
assert.match(blockedHtml, /id="page-content" class="hidden" aria-hidden="true"/);
assert.match(blockedHtml, /id="mustStayInDom"/);

// Stale user without permissions array does not prematurely flash access-denied before sync
const staleUser = { userId: 9, username: 'legacy', roleCode: ROLES.WAREHOUSE };
const staleLayout = new MainLayout(staleUser);
const staleHtml = staleLayout.render('<div>Legacy</div>');
assert.match(staleHtml, /id="access-denied-view" class="hidden"/);
assert.match(staleHtml, /id="page-content" class=""/);

console.log('Frontend menu permission tests passed');
