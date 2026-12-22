import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

globalThis.window = {
    CONFIG: {
        API_BASE_URL: 'http://localhost:9000',
        AUTH: {
            TOKEN_KEY: 'pharmacy_token',
            USER_KEY: 'pharmacy_user',
            BRANCH_KEY: 'pharmacy_branch'
        }
    }
};
globalThis.localStorage = {
    getItem: () => null,
    setItem: () => {},
    removeItem: () => {},
    clear: () => {}
};

const source = readFileSync(new URL('../src/services/api.js', import.meta.url), 'utf8')
    .replace("import CONFIG from '../utils/config.js';", 'const CONFIG = window.CONFIG;');
const { api, API } = await import(`data:text/javascript;base64,${Buffer.from(source).toString('base64')}`);

const requests = [];
const originalRequest = api.request.bind(api);
globalThis.fetch = async () => ({
    status: 200,
    ok: true,
    headers: { get: () => 'application/json' },
    json: async () => ({
        success: true,
        data: [{ id: 1, code: 'A', name: 'N' }]
    })
});
const normalized = await originalRequest('/shape-test');
assert.deepEqual(normalized.data.items, [{ id: 1, code: 'A', name: 'N' }]);
assert.equal(normalized.data.total, 1);

globalThis.fetch = async () => ({
    status: 200,
    ok: true,
    headers: { get: () => 'application/json' },
    json: async () => ({
        status: 'success',
        lotCount: 1,
        lots: [{ lotId: 9, lotNumber: 'LOT-9' }]
    })
});
const lotsNormalized = await originalRequest('/lots-test');
assert.deepEqual(lotsNormalized.data.items, [{ lotId: 9, lotNumber: 'LOT-9' }]);
assert.equal(lotsNormalized.data.total, 1);

const tableSource = readFileSync(
    new URL('../src/components/DataTable.js', import.meta.url), 'utf8');
const { DataTable } = await import(
    `data:text/javascript;base64,${Buffer.from(tableSource).toString('base64')}`);
const table = new DataTable({ columns: [] });
const wrappedTable = new DataTable({ columns: [], data: { items: [{ id: 1, name: 'Test' }] } });
assert.equal(wrappedTable.data.length, 1);
const normalizedRow = table.normalizeRow({ id: 7, code: 'D001', name: 'Paracetamol' });
assert.equal(normalizedRow.drugId, 7);
assert.equal(normalizedRow.drugCode, 'D001');
assert.equal(normalizedRow.drugName, 'Paracetamol');
const supplierRow = table.normalizeRow({ supplierId: 4 });
assert.equal(supplierRow.supplierName, 4);
const drugRow = table.normalizeRow({ id: 2, groupId: 3, manufacturerId: 4, primaryUnitId: 5 });
assert.equal(drugRow.groupName, 3);
assert.equal(drugRow.manufacturerName, 4);
assert.equal(drugRow.unitName, 5);

globalThis.fetch = async () => ({
    status: 204,
    ok: true,
    headers: { get: () => null },
    text: async () => ''
});
const noContent = await originalRequest('/no-content-test');
assert.deepEqual(noContent, { success: true, data: null, status: 204 });

let lastRequestedUrl = '';
globalThis.fetch = async (url) => {
    lastRequestedUrl = url;
    return {
        status: 200,
        ok: true,
        headers: { get: () => 'application/json' },
        json: async () => ({ items: [] })
    };
};
await api.get('/filter-test', { branchId: null, keyword: '', empty: undefined, page: 1 });
assert.equal(lastRequestedUrl, 'http://localhost:9000/filter-test?page=1');

api.request = async (endpoint, options = {}) => {
    requests.push({ endpoint, method: options.method || 'GET' });
    return { success: true, data: {} };
};

api.download = async (endpoint) => {
    requests.push({ endpoint, method: 'DOWNLOAD' });
    return { success: true };
};

api.downloadPost = async (endpoint) => {
    requests.push({ endpoint, method: 'POST_DOWNLOAD' });
    return { success: true };
};

await API.Catalog.getDrugs();
await API.Purchase.getOrders();
await API.Sales.searchDrugs();
await API.Inventory.getStocktakes();
await API.Report.getRevenue();
await api.catalog.branches.list();
await API.Inventory.changeLotBlockedStatus(9, true);
await API.Purchase.deleteReceipt(1);
await api.purchase.supplierPayments.approve(1);
await api.purchase.supplierReturns.markShipped(1);
await API.Sales.getInvoices();
await API.Sales.getPrescriptions();
await API.Sales.getShifts();
await api.sales.prescriptions.update(1, {});
await api.sales.prescriptions.approve(1);
await api.sales.returns.list();
await api.sales.returns.update(1, {});
await api.sales.returns.complete(1);
await API.Inventory.updateTransfer(1, { reason: 'test' });
await API.Inventory.deleteTransfer(1);
await API.Inventory.updateStocktake(1, { items: [] });
await api.inventory.disposals.approve(1);
await api.inventory.disposals.reject(1);
await api.inventory.disposals.markDisposed(1);
await api.reports.inventory.export({});
await api.reports.print('Test', []);
await API.Auth.selectCurrentBranch(2);
await api.admin.settings.getAll();
await api.catalog.drugGroups.list();
await api.catalog.manufacturers.list();
await api.catalog.units.list();
await api.inventory.ledger.list();
await api.inventory.transferRequests.list();
await api.inventory.adjustments.create({});
await api.inventory.disposals.create({});
await API.Sales.completeInvoice(1, { paymentMethod: 'CASH' });
await API.Sales.confirmPayment(1, { amountPaid: 100, paymentMethod: 'CASH' });
await API.Sales.getInvoicePdf(1);
await API.Report.getExpiryReport({});
await API.Report.getTransferReport({});
await API.Report.getBranchComparison({});
await API.Report.getDashboard({});
await API.Report.getPrescriptionJournal({});

assert.deepEqual(requests.map(({ endpoint }) => endpoint), [
    '/api/catalog/drugs',
    '/api/purchase/purchase-orders',
    '/api/sales/drugs',
    '/api/inventory/stocktakes',
    '/api/reports/revenue',
    '/api/catalog/branches',
    '/api/inventory/drug-lots/9/status',
    '/api/purchase/purchase-receipts/1',
    '/api/purchase/supplier-payments/1/approve',
    '/api/purchase/supplier-returns/1/ship',
    '/api/sales/invoices',
    '/api/sales/prescriptions',
    '/api/sales/shifts',
    '/api/sales/prescriptions/1',
    '/api/sales/prescriptions/1/approve',
    '/api/sales/returns',
    '/api/sales/returns/1',
    '/api/sales/returns/1/complete',
    '/api/inventory/transfers/1',
    '/api/inventory/transfers/1',
    '/api/inventory/stocktakes/1/items',
    '/api/inventory/disposals/1/approve',
    '/api/inventory/disposals/1/reject',
    '/api/inventory/disposals/1/complete',
    '/api/reports/inventory/export',
    '/api/reports/print',
    '/api/auth/current-branch',
    '/api/catalog/config',
    '/api/catalog/drug-groups',
    '/api/catalog/manufacturers',
    '/api/catalog/units',
    '/api/inventory/ledger',
    '/api/inventory/transfer-requests',
    '/api/inventory/adjustments',
    '/api/inventory/disposals',
    '/api/sales/invoices/1/complete',
    '/api/sales/invoices/1/payment',
    '/api/sales/invoices/1/pdf',
    '/api/reports/expiry',
    '/api/reports/transfers',
    '/api/reports/branch-comparison',
    '/api/reports/dashboard',
    '/api/reports/prescription-journal'
]);

console.log('Frontend API contract test passed');
