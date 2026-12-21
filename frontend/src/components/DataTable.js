/**
 * DataTable Component
 * Reusable table with pagination, search, and sorting
 */

class DataTable {
    constructor(options) {
        this.containerId = options.containerId;
        this.columns = options.columns || [];
        this.data = options.data || [];
        this.actions = options.actions || [];
        this.searchable = options.searchable !== false;
        this.pagination = options.pagination !== false;
        this.pageSize = options.pageSize || 20;
        this.currentPage = 1;
        this.onRowClick = options.onRowClick;
    }

    /**
     * Render table
     */
    render() {
        const container = document.getElementById(this.containerId);
        if (!container) return;

        container.innerHTML = `
            ${this.searchable ? this.renderSearch() : ''}
            <div class="bg-white rounded-lg shadow overflow-hidden">
                ${this.renderTable()}
            </div>
            ${this.pagination ? this.renderPagination() : ''}
        `;

        this.attachEventListeners();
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
        return `
            <tr class="hover:bg-gray-50 ${this.onRowClick ? 'cursor-pointer' : ''}" data-row-id="${row.id || ''}">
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
        const value = row[col.field];
        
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
        return this.actions.map(action => `
            <button 
                class="text-${action.color || 'blue'}-600 hover:text-${action.color || 'blue'}-800 mx-1"
                data-action="${action.name}"
                data-row-id="${row.id}">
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
        const totalPages = Math.ceil(this.data.length / this.pageSize);
        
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
                const rowData = this.data.find(d => d.id == rowId);
                const actionConfig = this.actions.find(a => a.name === action);
                if (actionConfig && actionConfig.onClick) {
                    actionConfig.onClick(rowData);
                }
            });
        });

        // Pagination
        document.querySelectorAll(`#${this.containerId} [data-page]`).forEach(btn => {
            btn.addEventListener('click', () => {
                this.currentPage = parseInt(btn.dataset.page);
                this.render();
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
            return this.columns.some(col => {
                const value = row[col.field];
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
        this.currentPage = 1;
        this.render();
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
