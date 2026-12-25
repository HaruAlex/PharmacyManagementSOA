import MainLayout from '../../layouts/MainLayout.js';
import { AIAPI, CatalogAPI } from '../../services/api.js';

const CATEGORIES = [
    ['GENERAL', 'Chung / Tổng quan'],
    ['AUTH', 'Tài khoản & Phân quyền'],
    ['CATALOG', 'Danh mục thuốc & Giá'],
    ['PURCHASE', 'Nhập hàng & Công nợ NCC'],
    ['SALES', 'Bán hàng & Đơn thuốc'],
    ['INVENTORY', 'Tồn kho & Chuyển kho'],
    ['REPORT', 'Báo cáo']
];

const MAX_FILE_BYTES = 10 * 1024 * 1024;
const ALLOWED_EXTS = ['md', 'pdf', 'docx'];

function escapeHtml(raw) {
    return String(raw ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function formatBytes(bytes) {
    if (!bytes) return '0 B';
    if (bytes < 1024) return `${bytes} B`;
    if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
    return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

class AIKnowledgePage {
    constructor() {
        this.layout = new MainLayout();
        this.branches = [];
        this.documents = [];
        this.page = 0;
        this.totalPages = 1;
        this.totalItems = 0;
        this.editingDoc = null;
        this.filters = {
            keyword: '',
            category: '',
            roleCode: '',
            branchId: '',
            isActive: '',
            indexStatus: ''
        };
    }

    async init() {
        await this.layout.init();
        this.layout.updateBreadcrumb([
            { name: 'Quản trị', url: '/src/pages/admin/users-list.html' },
            { name: 'Kho tri thức AI', url: '/src/pages/admin/ai-knowledge.html' }
        ]);
        if (!this.layout.hasPageAccess()) return;

        this.renderShell();
        this.bindEvents();
        await this.loadBranches();
        await this.loadDocuments(0);
    }

    renderShell() {
        const container = document.getElementById('page-content');
        if (!container) return;

        container.innerHTML = `
            <div class="mb-6 flex flex-wrap justify-between items-center gap-3">
                <div>
                    <h1 class="text-2xl font-bold text-gray-900">Kho tri thức AI</h1>
                    <p class="text-sm text-gray-600 mt-1">Quản lý tài liệu nghiệp vụ (MD, PDF, DOCX ≤ 10MB), phân quyền vai trò/chi nhánh và đánh chỉ mục RAG.</p>
                </div>
                <button id="kb-open-upload-btn" type="button"
                    class="inline-flex items-center gap-2 px-4 py-2.5 bg-purple-600 hover:bg-purple-700 text-white text-sm font-medium rounded-lg">
                    <span class="material-symbols-outlined g-icon-18">upload_file</span>
                    <span>Tải lên tài liệu</span>
                </button>
            </div>

            <div id="kb-alert" class="hidden mb-4 px-4 py-3 rounded-lg text-sm"></div>

            <!-- Bộ lọc -->
            <div class="bg-white rounded-xl shadow-sm border border-gray-200 p-4 mb-5">
                <div class="grid grid-cols-1 md:grid-cols-3 lg:grid-cols-6 gap-3">
                    <input id="kb-filter-keyword" type="text" placeholder="Tên tài liệu / file..."
                        class="px-3 py-2 text-sm border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-purple-500">
                    <select id="kb-filter-category" class="px-3 py-2 text-sm border border-gray-300 rounded-lg">
                        <option value="">Tất cả nhóm</option>
                        ${CATEGORIES.map(([v, l]) => `<option value="${v}">${l}</option>`).join('')}
                    </select>
                    <select id="kb-filter-role" class="px-3 py-2 text-sm border border-gray-300 rounded-lg">
                        <option value="">Tất cả vai trò</option>
                        <option value="AD">AD</option>
                        <option value="WH">WH</option>
                        <option value="SP">SP</option>
                    </select>
                    <select id="kb-filter-branch" class="px-3 py-2 text-sm border border-gray-300 rounded-lg">
                        <option value="">Mọi phạm vi</option>
                        <option value="GLOBAL">Toàn chuỗi</option>
                    </select>
                    <select id="kb-filter-active" class="px-3 py-2 text-sm border border-gray-300 rounded-lg">
                        <option value="">Tất cả trạng thái</option>
                        <option value="true">Đang bật</option>
                        <option value="false">Đã tắt</option>
                    </select>
                    <select id="kb-filter-index" class="px-3 py-2 text-sm border border-gray-300 rounded-lg">
                        <option value="">Tất cả Index</option>
                        <option value="INDEXED">INDEXED</option>
                        <option value="PENDING">PENDING</option>
                        <option value="INDEXING">INDEXING</option>
                        <option value="FAILED">FAILED</option>
                    </select>
                </div>
                <div class="mt-3 flex gap-2">
                    <button id="kb-search-btn" type="button" class="px-4 py-1.5 bg-purple-600 hover:bg-purple-700 text-white text-sm rounded-lg">Lọc</button>
                    <button id="kb-reset-btn" type="button" class="px-4 py-1.5 bg-gray-100 hover:bg-gray-200 text-gray-700 text-sm rounded-lg">Đặt lại</button>
                </div>
            </div>

            <!-- Bảng tài liệu -->
            <div class="bg-white rounded-xl shadow-sm border border-gray-200 overflow-hidden">
                <div class="overflow-x-auto">
                    <table class="min-w-full text-sm">
                        <thead class="bg-gray-50 text-gray-600 uppercase text-xs">
                            <tr>
                                <th class="px-4 py-3 text-left">Tài liệu</th>
                                <th class="px-4 py-3 text-left">Nhóm</th>
                                <th class="px-4 py-3 text-left">Vai trò</th>
                                <th class="px-4 py-3 text-left">Chi nhánh</th>
                                <th class="px-4 py-3 text-center">Bật</th>
                                <th class="px-4 py-3 text-left">Index</th>
                                <th class="px-4 py-3 text-right">Thao tác</th>
                            </tr>
                        </thead>
                        <tbody id="kb-table-body" class="divide-y divide-gray-100"></tbody>
                    </table>
                </div>
                <div id="kb-pagination" class="px-4 py-3 border-t border-gray-200 flex items-center justify-between text-xs text-gray-600"></div>
            </div>

            <!-- Modal Upload / Sửa -->
            <div id="kb-modal" class="hidden fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
                <div class="bg-white rounded-2xl shadow-xl w-full max-w-lg overflow-hidden">
                    <div class="px-5 py-4 border-b border-gray-200 flex items-center justify-between">
                        <h2 id="kb-modal-title" class="text-lg font-bold text-gray-900">Tải lên tài liệu mới</h2>
                        <button id="kb-modal-close" type="button" class="text-gray-500 hover:text-gray-800">
                            <span class="material-symbols-outlined">close</span>
                        </button>
                    </div>
                    <form id="kb-form" class="p-5 space-y-4">
                        <div id="kb-modal-error" class="hidden px-3 py-2 rounded-lg bg-red-50 border border-red-200 text-red-700 text-xs"></div>
                        <div>
                            <label class="block text-sm font-medium text-gray-700 mb-1">Tiêu đề tài liệu *</label>
                            <input id="kb-input-title" type="text" maxlength="200" required
                                class="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-purple-500">
                        </div>
                        <div class="grid grid-cols-1 md:grid-cols-2 gap-3">
                            <div>
                                <label class="block text-sm font-medium text-gray-700 mb-1">Nhóm nghiệp vụ *</label>
                                <select id="kb-input-category" class="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg">
                                    ${CATEGORIES.map(([v, l]) => `<option value="${v}">${l}</option>`).join('')}
                                </select>
                            </div>
                            <div>
                                <label class="block text-sm font-medium text-gray-700 mb-1">Phạm vi chi nhánh</label>
                                <select id="kb-input-branch" class="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg">
                                    <option value="">Toàn chuỗi</option>
                                </select>
                            </div>
                        </div>
                        <div>
                            <label class="block text-sm font-medium text-gray-700 mb-1">Vai trò được phép xem *</label>
                            <div class="flex items-center gap-5 pt-1">
                                <label class="inline-flex items-center gap-2 text-sm"><input type="checkbox" name="kb-roles" value="AD" checked class="rounded text-purple-600"> AD (Quản trị)</label>
                                <label class="inline-flex items-center gap-2 text-sm"><input type="checkbox" name="kb-roles" value="WH" class="rounded text-purple-600"> WH (Kho)</label>
                                <label class="inline-flex items-center gap-2 text-sm"><input type="checkbox" name="kb-roles" value="SP" class="rounded text-purple-600"> SP (Bán hàng)</label>
                            </div>
                        </div>
                        <div>
                            <label class="block text-sm font-medium text-gray-700 mb-1">
                                Tệp tài liệu (<span class="font-normal text-gray-500">MD, PDF có lớp text, DOCX — tối đa 10MB</span>)
                            </label>
                            <input id="kb-input-file" type="file" accept=".md,.pdf,.docx"
                                class="w-full text-sm text-gray-600 file:mr-3 file:py-1.5 file:px-3 file:rounded-lg file:border-0 file:bg-purple-50 file:text-purple-700 hover:file:bg-purple-100">
                            <p id="kb-file-hint" class="text-[11px] text-gray-500 mt-1"></p>
                        </div>
                        <label class="inline-flex items-center gap-2 text-sm">
                            <input id="kb-input-active" type="checkbox" checked class="rounded text-purple-600">
                            <span>Bật sử dụng ngay cho Chatbot AI</span>
                        </label>
                        <div class="pt-3 border-t border-gray-200 flex justify-end gap-2">
                            <button id="kb-modal-cancel" type="button" class="px-4 py-2 text-sm bg-gray-100 hover:bg-gray-200 rounded-lg">Hủy</button>
                            <button id="kb-submit-btn" type="submit" class="px-4 py-2 text-sm bg-purple-600 hover:bg-purple-700 disabled:opacity-50 text-white font-medium rounded-lg">
                                Lưu & Đánh chỉ mục
                            </button>
                        </div>
                    </form>
                </div>
            </div>
        `;
    }

    bindEvents() {
        document.getElementById('kb-open-upload-btn')?.addEventListener('click', () => this.openModal(null));
        document.getElementById('kb-modal-close')?.addEventListener('click', () => this.closeModal());
        document.getElementById('kb-modal-cancel')?.addEventListener('click', () => this.closeModal());
        document.getElementById('kb-search-btn')?.addEventListener('click', () => {
            this.filters.keyword = document.getElementById('kb-filter-keyword').value.trim();
            this.filters.category = document.getElementById('kb-filter-category').value;
            this.filters.roleCode = document.getElementById('kb-filter-role').value;
            this.filters.branchId = document.getElementById('kb-filter-branch').value;
            this.filters.isActive = document.getElementById('kb-filter-active').value;
            this.filters.indexStatus = document.getElementById('kb-filter-index').value;
            this.loadDocuments(0);
        });
        document.getElementById('kb-reset-btn')?.addEventListener('click', () => {
            ['kb-filter-keyword', 'kb-filter-category', 'kb-filter-role', 'kb-filter-branch', 'kb-filter-active', 'kb-filter-index']
                .forEach(id => { const el = document.getElementById(id); if (el) el.value = ''; });
            this.filters = { keyword: '', category: '', roleCode: '', branchId: '', isActive: '', indexStatus: '' };
            this.loadDocuments(0);
        });
        document.getElementById('kb-form')?.addEventListener('submit', (e) => {
            e.preventDefault();
            this.handleSave();
        });
    }

    async loadBranches() {
        const res = await CatalogAPI.getBranches();
        if (!res.success) return;
        this.branches = Array.isArray(res.data) ? res.data : (res.data?.items || []);
        const filterSel = document.getElementById('kb-filter-branch');
        const inputSel = document.getElementById('kb-input-branch');
        const opts = this.branches.map(b => {
            const id = b.id ?? b.branchId;
            const name = b.name ?? b.branchName;
            return `<option value="${id}">${escapeHtml(name)}</option>`;
        }).join('');
        if (filterSel) filterSel.innerHTML = `<option value="">Mọi phạm vi</option><option value="GLOBAL">Toàn chuỗi</option>${opts}`;
        if (inputSel) inputSel.innerHTML = `<option value="">Toàn chuỗi</option>${opts}`;
    }

    showAlert(message, isError = false) {
        const el = document.getElementById('kb-alert');
        if (!el) return;
        el.className = `mb-4 px-4 py-3 rounded-lg text-sm border ${isError ? 'bg-red-50 border-red-200 text-red-700' : 'bg-emerald-50 border-emerald-200 text-emerald-700'}`;
        el.textContent = message;
        el.classList.remove('hidden');
    }

    branchName(branchId) {
        if (!branchId) return 'Toàn chuỗi';
        const found = this.branches.find(b => (b.id ?? b.branchId) == branchId);
        return found ? (found.name ?? found.branchName) : `Chi nhánh #${branchId}`;
    }

    async loadDocuments(page = 0) {
        const res = await AIAPI.getKnowledgeDocuments({ ...this.filters, page, size: 15 });
        if (!res.success) {
            this.showAlert(res.error || 'Không thể tải danh sách tài liệu', true);
            return;
        }
        this.documents = res.data?.items || [];
        this.page = res.data?.page ?? page;
        this.totalPages = res.data?.totalPages ?? 1;
        this.totalItems = res.data?.totalItems ?? this.documents.length;
        this.renderTable();
    }

    renderIndexBadge(doc) {
        const styles = {
            INDEXED: 'bg-emerald-100 text-emerald-800',
            PENDING: 'bg-gray-100 text-gray-700',
            INDEXING: 'bg-blue-100 text-blue-800',
            FAILED: 'bg-red-100 text-red-700'
        };
        const cls = styles[doc.indexStatus] || 'bg-gray-100 text-gray-700';
        return `
            <div class="space-y-0.5">
                <span class="inline-block px-2 py-0.5 rounded-full text-[11px] font-semibold ${cls}" title="${escapeHtml(doc.lastError || '')}">${escapeHtml(doc.indexStatus)}</span>
                <div class="text-[11px] text-gray-500">${doc.chunkCount || 0} chunks</div>
                ${doc.indexStatus === 'FAILED' && doc.lastError ? `<div class="text-[10px] text-red-600 max-w-[180px] truncate" title="${escapeHtml(doc.lastError)}">${escapeHtml(doc.lastError)}</div>` : ''}
            </div>
        `;
    }

    renderTable() {
        const tbody = document.getElementById('kb-table-body');
        if (!tbody) return;

        if (this.documents.length === 0) {
            tbody.innerHTML = `<tr><td colspan="7" class="px-4 py-10 text-center text-gray-400">Không có tài liệu nào phù hợp</td></tr>`;
        } else {
            tbody.innerHTML = this.documents.map(doc => `
                <tr class="hover:bg-gray-50">
                    <td class="px-4 py-3">
                        <div class="font-semibold text-gray-900">${escapeHtml(doc.title)}</div>
                        <div class="text-xs text-gray-500">${escapeHtml(doc.originalFileName)} • ${escapeHtml(doc.fileType)} • ${formatBytes(doc.fileSizeBytes)}</div>
                    </td>
                    <td class="px-4 py-3 text-xs font-medium text-gray-700">${escapeHtml(doc.category)}</td>
                    <td class="px-4 py-3">
                        <div class="flex flex-wrap gap-1">
                            ${(doc.roles || []).map(r => `<span class="px-1.5 py-0.5 rounded bg-purple-100 text-purple-800 text-[11px] font-semibold">${escapeHtml(r)}</span>`).join('')}
                        </div>
                    </td>
                    <td class="px-4 py-3 text-xs text-gray-700">${escapeHtml(this.branchName(doc.branchId))}</td>
                    <td class="px-4 py-3 text-center">
                        <input type="checkbox" data-toggle-id="${doc.documentId}" ${doc.isActive ? 'checked' : ''}
                            class="w-4 h-4 accent-purple-600 cursor-pointer" title="Bật/tắt sử dụng cho RAG">
                    </td>
                    <td class="px-4 py-3">${this.renderIndexBadge(doc)}</td>
                    <td class="px-4 py-3 text-right whitespace-nowrap space-x-1">
                        <button type="button" data-edit-id="${doc.documentId}" class="px-2 py-1 text-xs rounded bg-gray-100 hover:bg-gray-200 text-gray-700">Sửa</button>
                        <button type="button" data-reindex-id="${doc.documentId}" class="px-2 py-1 text-xs rounded bg-purple-50 hover:bg-purple-100 text-purple-700">Re-index</button>
                        <button type="button" data-delete-id="${doc.documentId}" class="px-2 py-1 text-xs rounded bg-red-50 hover:bg-red-100 text-red-700">Xóa</button>
                    </td>
                </tr>
            `).join('');

            tbody.querySelectorAll('[data-toggle-id]').forEach(cb => {
                cb.addEventListener('change', async () => {
                    const id = Number(cb.getAttribute('data-toggle-id'));
                    const res = await AIAPI.toggleKnowledgeDocumentStatus(id, cb.checked);
                    if (!res.success) {
                        cb.checked = !cb.checked;
                        this.showAlert(res.error || 'Không thể cập nhật trạng thái', true);
                    } else {
                        this.showAlert(`Đã ${cb.checked ? 'bật' : 'tắt'} tài liệu #${id}`);
                    }
                });
            });
            tbody.querySelectorAll('[data-edit-id]').forEach(btn => {
                btn.addEventListener('click', () => {
                    const doc = this.documents.find(d => d.documentId === Number(btn.getAttribute('data-edit-id')));
                    if (doc) this.openModal(doc);
                });
            });
            tbody.querySelectorAll('[data-reindex-id]').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const id = Number(btn.getAttribute('data-reindex-id'));
                    btn.disabled = true;
                    btn.textContent = 'Đang chạy...';
                    const res = await AIAPI.reindexKnowledgeDocument(id);
                    if (res.success) {
                        this.showAlert(`Đã đánh chỉ mục lại tài liệu #${id} (${res.data?.chunkCount || 0} chunks).`);
                    } else {
                        this.showAlert(res.error || 'Đánh chỉ mục thất bại', true);
                    }
                    await this.loadDocuments(this.page);
                });
            });
            tbody.querySelectorAll('[data-delete-id]').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const id = Number(btn.getAttribute('data-delete-id'));
                    if (!window.confirm('Xóa tài liệu này cùng toàn bộ chunks embedding?')) return;
                    const res = await AIAPI.deleteKnowledgeDocument(id);
                    if (res.success) {
                        this.showAlert(`Đã xóa tài liệu #${id}`);
                        await this.loadDocuments(this.page);
                    } else {
                        this.showAlert(res.error || 'Không thể xóa tài liệu', true);
                    }
                });
            });
        }

        const pag = document.getElementById('kb-pagination');
        if (pag) {
            pag.innerHTML = `
                <span>Tổng cộng ${this.totalItems} tài liệu • Trang ${this.page + 1}/${Math.max(1, this.totalPages)}</span>
                <div class="flex gap-2">
                    <button id="kb-prev" type="button" ${this.page <= 0 ? 'disabled' : ''} class="px-3 py-1 rounded border disabled:opacity-40">Trước</button>
                    <button id="kb-next" type="button" ${this.page + 1 >= this.totalPages ? 'disabled' : ''} class="px-3 py-1 rounded border disabled:opacity-40">Sau</button>
                </div>
            `;
            document.getElementById('kb-prev')?.addEventListener('click', () => this.loadDocuments(this.page - 1));
            document.getElementById('kb-next')?.addEventListener('click', () => this.loadDocuments(this.page + 1));
        }
    }

    openModal(doc = null) {
        this.editingDoc = doc;
        document.getElementById('kb-modal-title').textContent = doc ? `Cập nhật tài liệu #${doc.documentId}` : 'Tải lên tài liệu mới';
        document.getElementById('kb-input-title').value = doc?.title || '';
        document.getElementById('kb-input-category').value = doc?.category || 'GENERAL';
        document.getElementById('kb-input-branch').value = doc?.branchId ? String(doc.branchId) : '';
        document.getElementById('kb-input-active').checked = doc ? Boolean(doc.isActive) : true;
        document.getElementById('kb-input-file').value = '';
        document.getElementById('kb-file-hint').textContent = doc
            ? `File hiện tại: ${doc.originalFileName}. Bỏ trống nếu chỉ muốn cập nhật metadata.`
            : 'Bắt buộc chọn tệp .md, .pdf hoặc .docx (≤ 10MB).';
        const roles = doc?.roles || ['AD'];
        document.querySelectorAll('input[name="kb-roles"]').forEach(cb => {
            cb.checked = roles.includes(cb.value);
        });
        document.getElementById('kb-modal-error').classList.add('hidden');
        document.getElementById('kb-modal').classList.remove('hidden');
    }

    closeModal() {
        document.getElementById('kb-modal')?.classList.add('hidden');
        this.editingDoc = null;
    }

    showModalError(msg) {
        const el = document.getElementById('kb-modal-error');
        if (!el) return;
        el.textContent = msg;
        el.classList.remove('hidden');
    }

    async handleSave() {
        const title = document.getElementById('kb-input-title').value.trim();
        const category = document.getElementById('kb-input-category').value;
        const branchId = document.getElementById('kb-input-branch').value;
        const isActive = document.getElementById('kb-input-active').checked;
        const roles = Array.from(document.querySelectorAll('input[name="kb-roles"]:checked')).map(cb => cb.value);
        const fileInput = document.getElementById('kb-input-file');
        const file = fileInput?.files?.[0] || null;

        if (!title) return this.showModalError('Tiêu đề tài liệu không được để trống');
        if (roles.length === 0) return this.showModalError('Vui lòng chọn ít nhất 1 vai trò được phép xem');
        if (!this.editingDoc && !file) return this.showModalError('Vui lòng chọn tệp tài liệu để tải lên');

        if (file) {
            const ext = (file.name.split('.').pop() || '').toLowerCase();
            if (!ALLOWED_EXTS.includes(ext)) {
                return this.showModalError('Chỉ hỗ trợ định dạng MD, PDF hoặc DOCX');
            }
            if (file.size > MAX_FILE_BYTES) {
                return this.showModalError('Dung lượng tệp vượt quá giới hạn 10 MB');
            }
        }

        const btn = document.getElementById('kb-submit-btn');
        btn.disabled = true;
        btn.textContent = 'Đang xử lý...';

        try {
            let res;
            if (!this.editingDoc || file) {
                const fd = new FormData();
                fd.append('title', title);
                fd.append('category', category);
                fd.append('roles', roles.join(','));
                if (branchId) fd.append('branchId', branchId);
                fd.append('isActive', String(isActive));
                if (file) fd.append('file', file);
                res = this.editingDoc
                    ? await AIAPI.updateKnowledgeDocument(this.editingDoc.documentId, fd)
                    : await AIAPI.uploadKnowledgeDocument(fd);
            } else {
                res = await AIAPI.updateKnowledgeDocument(this.editingDoc.documentId, {
                    title,
                    category,
                    roles,
                    branchId: branchId ? Number(branchId) : null,
                    isActive
                });
            }

            if (!res.success) {
                this.showModalError(res.error || 'Không thể lưu tài liệu');
                return;
            }
            this.closeModal();
            this.showAlert(this.editingDoc
                ? 'Đã cập nhật tài liệu thành công.'
                : `Đã tải lên và đánh chỉ mục tài liệu "${res.data?.title || title}" (${res.data?.chunkCount || 0} chunks).`);
            await this.loadDocuments(0);
        } finally {
            btn.disabled = false;
            btn.textContent = 'Lưu & Đánh chỉ mục';
        }
    }
}

new AIKnowledgePage().init();
