/**
 * DataTable Component
 * Reusable table with pagination, search, and sorting
 */

class DataTable {
    constructor(options) {
        this.containerId = options.containerId || 'tableContainer';
        this.columns = options.columns || [];
        this.data = options.data || [];
        this.actions = options.actions || [];
        this.total = options.total ?? this.data.length;
        this.searchable = options.searchable !== false;
        this.pagination = options.pagination !== false;
        this.pageSize = options.pageSize || 20;
        this.currentPage = options.page || 1;
        this.onRowClick = options.onRowClick;
        this.onPageChange = options.onPageChange;
        this.onPageSizeChange = options.onPageSizeChange;
    }

    /**
     * Render table
     */
    render() {
        const container = document.getElementById(this.containerId);
        const html = `
            ${this.searchable ? this.renderSearch() : ''}
            <div class="bg-white rounded-lg shadow overflow-hidden">
                ${this.renderTable()}
            </div>
            ${this.pagination ? this.renderPagination() : ''}
        `;

        if (container) {
            container.innerHTML = html;
        }

        this.attachEventListeners();
        return html;
    }

    /**
     * Render search bar
     */
    renderSearch() {
        return `
            <div class="mb-4 flex gap-3">
                <div class="flex-1">
                    <input 
                        type="text" 
                        id="${this.containerId}-search"
                        placeholder="Tìm kiếm..."
                        class="w-full px-4 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-purple-500 focus:border-transparent"
                    >
                </div>
                <button 
                    id="${this.containerId}-search-btn"
                    class="px-6 py-2 bg-purple-600 text-white rounded-lg hover:bg-purple-700">
                    🔍 Tìm kiếm
                </button>
            </div>
        `;
    }

    /**
     * Render table
     */
    renderTable() {
        return `
            <table class="min-w-full divide-y divide-gray-200">
                <thead class="bg-gray-50">
                    <tr>
                        ${this.columns.map(col => `
                            <th class="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">
                                ${col.label}
                            </th>
                        `).join('')}
                        ${this.actions.length > 0 ? '<th class="px-6 py-3 text-right text-xs font-medium text-gray-500 uppercase">Thao tác</th>' : ''}
                    </tr>
                </thead>
                <tbody class="bg-white divide-y divide-gray-200">
                    ${this.data.length === 0 ? this.renderEmptyState() : this.data.map(row => this.renderRow(row)).join('')}
                </tbody>
            </table>
        `;
    }

    /**
     * Render table row
     */
    renderRow(row) {
        row = this.normalizeRow(row);
        const rowId = row.id ?? row.transferId ?? row.lotId ?? row.invoiceId;
        return `
            <tr class="hover:bg-gray-50 ${this.onRowClick ? 'cursor-pointer' : ''}" data-row-id="${rowId ?? ''}">
                ${this.columns.map(col => `
                    <td class="px-6 py-4 whitespace-nowrap text-sm">
                        ${this.renderCell(row, col)}
                    </td>
                `).join('')}
                ${this.actions.length > 0 ? `
                    <td class="px-6 py-4 whitespace-nowrap text-right text-sm">
                        ${this.renderActions(row)}
                    </td>
                ` : ''}
            </tr>
        `;
    }

    /**
     * Render cell content
     */
    renderCell(row, col) {
        row = this.normalizeRow(row);
        const value = row[col.field ?? col.key];
        
        if (col.render) {
            return col.render(value, row);
        }

        if (col.type === 'currency') {
            return Utils.formatCurrency(value);
        }

        if (col.type === 'number') {
            return Utils.formatNumber(value);
        }

        if (col.type === 'date') {
            return Utils.formatDate(value);
        }

        if (col.type === 'datetime') {
            return Utils.formatDate(value, true);
        }

        if (col.type === 'status') {
            return Utils.getStatusBadge(value);
        }

        return value || '-';
    }

    /**
     * Render action buttons
     */
    renderActions(row) {
        row = this.normalizeRow(row);
        const rowId = row.id ?? row.transferId ?? row.lotId ?? row.invoiceId;
        return this.actions.map(action => `
            <button 
                class="text-${action.color || 'blue'}-600 hover:text-${action.color || 'blue'}-800 mx-1"
                data-action="${action.name || action.label}"
                data-row-id="${rowId}">
                ${action.icon} ${action.label || ''}
            </button>
        `).join('');
    }

    /**
     * Render empty state
     */
    renderEmptyState() {
        return `
            <tr>
                <td colspan="${this.columns.length + (this.actions.length > 0 ? 1 : 0)}" class="px-6 py-12 text-center text-gray-500">
                    <div class="text-4xl mb-2">📭</div>
                    <p>Không có dữ liệu</p>
                </td>
            </tr>
        `;
    }

    /**
     * Render pagination
     */
    renderPagination() {
        const totalPages = Math.max(1, Math.ceil(this.total / this.pageSize));
        
        return `
            <div class="bg-white px-4 py-3 flex items-center justify-between border-t border-gray-200 sm:px-6 mt-4 rounded-lg">
                <div class="flex-1 flex justify-between sm:hidden">
                    <button class="relative inline-flex items-center px-4 py-2 border border-gray-300 text-sm font-medium rounded-md text-gray-700 bg-white hover:bg-gray-50">
                        Trước
                    </button>
                    <button class="ml-3 relative inline-flex items-center px-4 py-2 border border-gray-300 text-sm font-medium rounded-md text-gray-700 bg-white hover:bg-gray-50">
                        Sau
                    </button>
                </div>
                <div class="hidden sm:flex-1 sm:flex sm:items-center sm:justify-between">
                    <div>
                        <p class="text-sm text-gray-700">
                            Hiển thị <span class="font-medium">${(this.currentPage - 1) * this.pageSize + 1}</span> đến 
                            <span class="font-medium">${Math.min(this.currentPage * this.pageSize, this.data.length)}</span> trong tổng số 
                            <span class="font-medium">${this.data.length}</span> kết quả
                        </p>
                    </div>
                    <div>
                        <nav class="relative z-0 inline-flex rounded-md shadow-sm -space-x-px">
                            ${this.renderPaginationButtons(totalPages)}
                        </nav>
                    </div>
                </div>
            </div>
        `;
    }

    /**
     * Render pagination buttons
     */
    renderPaginationButtons(totalPages) {
        let buttons = '';
        
        // Previous button
        buttons += `
            <button 
                class="relative inline-flex items-center px-2 py-2 rounded-l-md border border-gray-300 bg-white text-sm font-medium text-gray-500 hover:bg-gray-50 ${this.currentPage === 1 ? 'cursor-not-allowed opacity-50' : ''}"
                ${this.currentPage === 1 ? 'disabled' : ''}
                data-page="${this.currentPage - 1}">
                ‹
            </button>
        `;
        
        // Page numbers
        for (let i = 1; i <= totalPages; i++) {
            if (i === 1 || i === totalPages || (i >= this.currentPage - 1 && i <= this.currentPage + 1)) {
                buttons += `
                    <button 
                        class="relative inline-flex items-center px-4 py-2 border border-gray-300 text-sm font-medium ${i === this.currentPage ? 'bg-purple-600 text-white' : 'bg-white text-gray-700 hover:bg-gray-50'}"
                        data-page="${i}">
                        ${i}
                    </button>
                `;
            } else if (i === this.currentPage - 2 || i === this.currentPage + 2) {
                buttons += `<span class="relative inline-flex items-center px-4 py-2 border border-gray-300 bg-white text-sm font-medium text-gray-700">...</span>`;
            }
        }
        
        // Next button
        buttons += `
            <button 
                class="relative inline-flex items-center px-2 py-2 rounded-r-md border border-gray-300 bg-white text-sm font-medium text-gray-500 hover:bg-gray-50 ${this.currentPage === totalPages ? 'cursor-not-allowed opacity-50' : ''}"
                ${this.currentPage === totalPages ? 'disabled' : ''}
                data-page="${this.currentPage + 1}">
                ›
            </button>
        `;
        
        return buttons;
    }

    /**
     * Attach event listeners
     */
    attachEventListeners() {
        // Search
        const searchBtn = document.getElementById(`${this.containerId}-search-btn`);
        if (searchBtn) {
            searchBtn.addEventListener('click', () => this.handleSearch());
        }

        const searchInput = document.getElementById(`${this.containerId}-search`);
        if (searchInput) {
            searchInput.addEventListener('keypress', (e) => {
                if (e.key === 'Enter') this.handleSearch();
            });
        }

        // Row click
        if (this.onRowClick) {
            document.querySelectorAll(`#${this.containerId} tbody tr`).forEach(row => {
                row.addEventListener('click', (e) => {
                    if (!e.target.closest('button')) {
                        const rowId = row.dataset.rowId;
                        const rowData = this.data.find(d => d.id == rowId);
                        this.onRowClick(rowData);
                    }
                });
            });
        }

        // Action buttons
        document.querySelectorAll(`#${this.containerId} [data-action]`).forEach(btn => {
            btn.addEventListener('click', (e) => {
                e.stopPropagation();
                const action = btn.dataset.action;
                const rowId = btn.dataset.rowId;
                const rowData = this.data.find(d =>
                    (d.id ?? d.transferId ?? d.lotId ?? d.invoiceId) == rowId);
                const actionConfig = this.actions.find(
                    a => a.name === action || a.label === action);
                if (actionConfig && actionConfig.onClick) {
                    actionConfig.onClick(this.normalizeRow(rowData));
                }
            });
        });

        // Pagination
        document.querySelectorAll(`#${this.containerId} [data-page]`).forEach(btn => {
            btn.addEventListener('click', () => {
                const page = parseInt(btn.dataset.page);
                if (this.onPageChange) {
                    this.onPageChange(page);
                } else {
                    this.currentPage = page;
                    this.render();
                }
            });
        });
    }

    /**
     * Handle search
     */
    handleSearch() {
        const searchInput = document.getElementById(`${this.containerId}-search`);
        const query = searchInput?.value.toLowerCase();
        
        if (!query) {
            this.render();
            return;
        }

        // Filter data based on search query
        const filtered = this.data.filter(row => {
            row = this.normalizeRow(row);
            return this.columns.some(col => {
                const value = row[col.field ?? col.key];
                return value && value.toString().toLowerCase().includes(query);
            });
        });

        const originalData = this.data;
        this.data = filtered;
        this.render();
        this.data = originalData;
    }

    /**
     * Update data
     */
    updateData(newData) {
        this.data = newData;
        this.total = newData.length;
        this.currentPage = 1;
        this.render();
    }

    normalizeRow(row) {
        if (!row || typeof row !== 'object') return row;
        const normalized = { ...row };
        const id = row.id ?? row.branchId ?? row.drugId ?? row.supplierId
            ?? row.customerId ?? row.orderId ?? row.purchaseOrderId
            ?? row.receiptId ?? row.purchaseReceiptId ?? row.invoiceId
            ?? row.transferId ?? row.stocktakeId ?? row.adjustmentId
            ?? row.disposalId ?? row.prescriptionId ?? row.returnId
            ?? row.userId ?? row.roleId;
        const code = row.code ?? row.branchCode ?? row.drugCode
            ?? row.supplierCode ?? row.customerCode ?? row.orderCode
            ?? row.receiptCode ?? row.invoiceCode;
        const name = row.name ?? row.branchName ?? row.drugName
            ?? row.supplierName ?? row.customerName ?? row.fullName
            ?? row.roleName;

        const prefixes = [
            'branch', 'drug', 'supplier', 'customer', 'order', 'receipt',
            'invoice', 'transfer', 'stocktake', 'adjustment', 'disposal',
            'prescription', 'return', 'user', 'role'
        ];
        for (const prefix of prefixes) {
            const idKey = `${prefix}Id`;
            const codeKey = `${prefix}Code`;
            const nameKey = `${prefix}Name`;
            if (normalized[idKey] == null && id != null) normalized[idKey] = id;
            if (normalized[codeKey] == null && code != null) normalized[codeKey] = code;
            if (normalized[nameKey] == null && name != null) normalized[nameKey] = name;
        }

        if (normalized.status == null && normalized.isActive != null) {
            normalized.status = normalized.isActive ? 'ACTIVE' : 'INACTIVE';
        }
        if (normalized.status == null && normalized.isLocked != null) {
            normalized.status = normalized.isLocked ? 'LOCKED' : 'ACTIVE';
        }
        if (normalized.supplierName == null && normalized.supplierId != null) {
            normalized.supplierName = normalized.supplierId;
        }
        if (normalized.groupName == null && normalized.groupId != null) {
            normalized.groupName = normalized.groupId;
        }
        if (normalized.manufacturerName == null && normalized.manufacturerId != null) {
            normalized.manufacturerName = normalized.manufacturerId;
        }
        if (normalized.unitName == null && normalized.primaryUnitId != null) {
            normalized.unitName = normalized.primaryUnitId;
        }
        return normalized;
    }

    /**
     * Reload table
     */
    reload() {
        this.render();
    }
}

// Export
if (typeof window !== 'undefined') {
    window.DataTable = DataTable;
}

export { DataTable };
export default DataTable;
