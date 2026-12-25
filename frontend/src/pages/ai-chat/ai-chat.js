import MainLayout from '../../layouts/MainLayout.js';
import Auth from '../../utils/auth.js';
import { AIAPI } from '../../services/api.js';

const ASHAKA_ICON = '/images/ashaka-icon.png';

function escapeHtml(raw) {
    return String(raw ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function formatContent(raw) {
    let html = escapeHtml(raw);
    html = html.replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>');
    html = html.replace(/`([^`]+)`/g, '<code class="px-1 py-0.5 bg-gray-100 rounded text-xs font-mono">$1</code>');
    html = html.replace(/\n/g, '<br>');
    return html;
}

function formatTime(iso) {
    if (!iso) return '';
    try {
        return new Date(iso).toLocaleString('vi-VN', {
            hour: '2-digit', minute: '2-digit', day: '2-digit', month: '2-digit'
        });
    } catch {
        return '';
    }
}

class AIChatPage {
    constructor() {
        this.layout = new MainLayout();
        this.user = Auth.getCurrentUser();
        this.userId = this.user?.userId || 'anon';
        this.convStorageKey = `ai_widget_conv_${this.userId}`;
        this.conversations = [];
        this.page = 0;
        this.totalPages = 1;
        this.keyword = '';
        this.activeConversation = null;
        this.messages = [];
        this.quickPrompts = [];
        this.isSending = false;
        this.searchTimer = null;
    }

    async init() {
        await this.layout.init();
        this.layout.updateBreadcrumb([{ name: 'Ashaka', url: '/src/pages/ai-chat/index.html' }]);
        this.renderShell();
        this.bindEvents();

        const params = new URLSearchParams(window.location.search);
        const fromUrl = parseInt(params.get('conversationId'), 10);
        const fromSession = parseInt(sessionStorage.getItem(this.convStorageKey), 10);
        const initialId = Number.isFinite(fromUrl) && fromUrl > 0
            ? fromUrl
            : (Number.isFinite(fromSession) && fromSession > 0 ? fromSession : null);

        await Promise.all([
            this.loadConversations(0, false),
            this.loadQuickPrompts()
        ]);

        if (initialId) {
            await this.selectConversation(initialId);
        } else {
            this.renderChatPane();
        }
    }

    renderShell() {
        const container = document.getElementById('page-content');
        if (!container) return;
        const branchId = Auth.getCurrentBranch();
        const scopeLabel = branchId ? `Chi nhánh #${branchId}` : (this.user?.roleCode === 'AD' ? 'Toàn chuỗi' : 'Chưa chọn chi nhánh');

        container.innerHTML = `
            <div class="bg-white rounded-xl shadow-sm border border-gray-200 overflow-hidden grid grid-cols-1 lg:grid-cols-12" style="height: calc(100vh - 140px); min-height: 540px;">
                <!-- Sidebar lịch sử phiên -->
                <aside class="lg:col-span-4 xl:col-span-3 border-r border-gray-200 flex flex-col bg-gray-50 min-h-0">
                    <div class="p-3 border-b border-gray-200 space-y-2.5 bg-white">
                        <button id="ai-new-conv-btn" type="button"
                            class="w-full inline-flex items-center justify-center gap-2 px-3 py-2 bg-purple-600 hover:bg-purple-700 text-white text-sm font-medium rounded-lg transition-colors">
                            <span class="material-symbols-outlined g-icon-18">add_comment</span>
                            <span>Cuộc hội thoại mới</span>
                        </button>
                        <div class="relative">
                            <span class="material-symbols-outlined g-icon-18 text-gray-400 absolute left-2.5 top-1/2 -translate-y-1/2">search</span>
                            <input id="ai-search-conv" type="text" placeholder="Tìm phiên hội thoại..."
                                class="w-full pl-9 pr-3 py-1.5 text-sm border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-purple-500">
                        </div>
                    </div>
                    <div id="ai-conv-list" class="flex-1 overflow-y-auto p-2 space-y-1"></div>
                    <div id="ai-conv-more" class="p-2 border-t border-gray-200 hidden">
                        <button id="ai-load-more-btn" type="button" class="w-full py-1.5 text-xs text-purple-700 hover:bg-purple-50 rounded-lg font-medium">
                            Tải thêm phiên cũ
                        </button>
                    </div>
                </aside>

                <!-- Khung hội thoại chính -->
                <section class="lg:col-span-8 xl:col-span-9 flex flex-col min-h-0 bg-white">
                    <div class="px-5 py-3 border-b border-gray-200 flex items-center justify-between gap-3">
                        <div class="min-w-0">
                            <h1 id="ai-active-title" class="text-base font-bold text-gray-900 truncate">Cuộc hội thoại mới</h1>
                            <p class="text-xs text-gray-500">Vai trò: <strong>${escapeHtml(this.user?.roleCode || '')}</strong> • Phạm vi: <strong>${escapeHtml(scopeLabel)}</strong> • Phase 1: Giải đáp quy trình nghiệp vụ (có trích dẫn)</p>
                        </div>
                    </div>

                    <div id="ai-chat-messages" class="flex-1 overflow-y-auto p-5 space-y-4"></div>

                    <div id="ai-chat-loading" class="hidden px-5 py-2 text-xs text-purple-700 bg-purple-50 border-t border-purple-100 flex items-center gap-2">
                        <span class="inline-block w-2 h-2 rounded-full bg-purple-600 animate-pulse"></span>
                        <span>Ashaka đang tra cứu tài liệu và tạo câu trả lời...</span>
                    </div>

                    <form id="ai-chat-form" class="p-4 border-t border-gray-200 bg-gray-50">
                        <div class="flex items-end gap-3">
                            <div class="flex-1 relative">
                                <textarea id="ai-chat-input" rows="2" maxlength="2000"
                                    placeholder="Hỏi Ashaka về quy trình nghiệp vụ (Enter gửi, Shift+Enter xuống dòng)..."
                                    class="w-full resize-none px-4 py-2.5 text-sm border border-gray-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-purple-500 bg-white"></textarea>
                                <span id="ai-char-counter" class="text-[11px] text-gray-400 absolute right-3 bottom-2">0/2000</span>
                            </div>
                            <button id="ai-chat-send-btn" type="submit"
                                class="px-5 py-2.5 bg-purple-600 hover:bg-purple-700 disabled:opacity-50 text-white text-sm font-medium rounded-xl inline-flex items-center gap-2 shrink-0">
                                <span class="material-symbols-outlined g-icon-18">send</span>
                                <span>Gửi</span>
                            </button>
                        </div>
                    </form>
                </section>
            </div>
        `;
    }

    bindEvents() {
        document.getElementById('ai-new-conv-btn')?.addEventListener('click', () => {
            this.activeConversation = null;
            this.messages = [];
            sessionStorage.removeItem(this.convStorageKey);
            history.replaceState(null, '', '/src/pages/ai-chat/index.html');
            this.renderConversationList();
            this.renderChatPane();
            document.getElementById('ai-chat-input')?.focus();
        });

        document.getElementById('ai-search-conv')?.addEventListener('input', (e) => {
            clearTimeout(this.searchTimer);
            this.searchTimer = setTimeout(() => {
                this.keyword = e.target.value.trim();
                this.loadConversations(0, false);
            }, 300);
        });

        document.getElementById('ai-load-more-btn')?.addEventListener('click', () => {
            if (this.page + 1 < this.totalPages) {
                this.loadConversations(this.page + 1, true);
            }
        });

        const input = document.getElementById('ai-chat-input');
        const counter = document.getElementById('ai-char-counter');
        input?.addEventListener('input', () => {
            if (counter) counter.textContent = `${input.value.length}/2000`;
        });
        input?.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' && !e.shiftKey) {
                e.preventDefault();
                this.sendMessage(input.value);
            }
        });

        document.getElementById('ai-chat-form')?.addEventListener('submit', (e) => {
            e.preventDefault();
            this.sendMessage(input?.value || '');
        });
    }

    async loadQuickPrompts() {
        const res = await AIAPI.getQuickPrompts('ai-chat/index.html');
        if (res.success && Array.isArray(res.data?.prompts)) {
            this.quickPrompts = res.data.prompts;
        }
    }

    async loadConversations(page = 0, append = false) {
        const res = await AIAPI.getConversations({ keyword: this.keyword, page, size: 20 });
        if (!res.success) {
            return;
        }
        const items = res.data?.items || [];
        this.page = res.data?.page ?? page;
        this.totalPages = res.data?.totalPages ?? 1;
        this.conversations = append ? [...this.conversations, ...items] : items;
        this.renderConversationList();
    }

    async selectConversation(id) {
        const res = await AIAPI.getConversation(id, { page: 0, size: 200 });
        if (!res.success) {
            if (res.status === 404) {
                sessionStorage.removeItem(this.convStorageKey);
                this.activeConversation = null;
                this.messages = [];
                this.renderChatPane();
            }
            return;
        }
        this.activeConversation = res.data;
        this.messages = res.data.messagesPage?.items || [];
        sessionStorage.setItem(this.convStorageKey, String(id));
        history.replaceState(null, '', `/src/pages/ai-chat/index.html?conversationId=${id}`);
        this.renderConversationList();
        this.renderChatPane();
    }

    async sendMessage(rawText) {
        const text = (rawText || '').trim();
        if (!text || this.isSending) return;
        this.isSending = true;

        const input = document.getElementById('ai-chat-input');
        const counter = document.getElementById('ai-char-counter');
        if (input) input.value = '';
        if (counter) counter.textContent = '0/2000';
        this.setLoading(true);

        try {
            if (!this.activeConversation) {
                const created = await AIAPI.createConversation({ pageContext: 'ai-chat/index.html' });
                if (!created.success || !created.data?.conversationId) {
                    throw new Error(created.error || 'Không thể tạo phiên hội thoại');
                }
                this.activeConversation = created.data;
                sessionStorage.setItem(this.convStorageKey, String(created.data.conversationId));
                history.replaceState(null, '', `/src/pages/ai-chat/index.html?conversationId=${created.data.conversationId}`);
            }

            const res = await AIAPI.sendMessage(this.activeConversation.conversationId, {
                content: text,
                pageContext: 'ai-chat/index.html'
            });
            if (!res.success || !res.data?.assistantMessage) {
                throw new Error(res.error || 'Ashaka tạm thời không khả dụng, vui lòng thử lại sau ít phút.');
            }
            this.messages.push(res.data.userMessage);
            this.messages.push(res.data.assistantMessage);
            this.activeConversation.title = res.data.conversationTitle || this.activeConversation.title;
            await this.loadConversations(0, false);
        } catch (err) {
            this.messages.push({
                senderRole: 'ERROR',
                content: err.message || 'Đã xảy ra lỗi khi gửi câu hỏi'
            });
        } finally {
            this.isSending = false;
            this.setLoading(false);
            this.renderChatPane();
        }
    }

    setLoading(loading) {
        document.getElementById('ai-chat-loading')?.classList.toggle('hidden', !loading);
        const btn = document.getElementById('ai-chat-send-btn');
        const input = document.getElementById('ai-chat-input');
        if (btn) btn.disabled = loading;
        if (input) input.disabled = loading;
    }

    renderConversationList() {
        const listEl = document.getElementById('ai-conv-list');
        const moreEl = document.getElementById('ai-conv-more');
        if (!listEl) return;

        if (this.conversations.length === 0) {
            listEl.innerHTML = `<div class="text-xs text-gray-400 text-center py-8 px-3">Chưa có phiên hội thoại nào</div>`;
        } else {
            listEl.innerHTML = this.conversations.map(c => {
                const active = this.activeConversation?.conversationId === c.conversationId;
                return `
                    <div data-conv-id="${c.conversationId}"
                        class="group flex items-start justify-between gap-2 px-3 py-2.5 rounded-lg cursor-pointer transition-colors ${active ? 'bg-purple-100 text-purple-900' : 'hover:bg-gray-200/70 text-gray-800'}">
                        <div class="min-w-0 flex-1" data-select-conv="${c.conversationId}">
                            <div class="text-sm font-medium truncate">${escapeHtml(c.title)}</div>
                            <div class="text-[11px] text-gray-500 mt-0.5">${formatTime(c.updatedAt)}</div>
                        </div>
                        <div class="flex items-center gap-0.5 opacity-0 group-hover:opacity-100 transition-opacity shrink-0">
                            <button type="button" data-rename-conv="${c.conversationId}" title="Đổi tên" class="p-1 rounded hover:bg-white text-gray-600">
                                <span class="material-symbols-outlined g-icon-16">edit</span>
                            </button>
                            <button type="button" data-delete-conv="${c.conversationId}" title="Xóa phiên" class="p-1 rounded hover:bg-red-50 text-red-600">
                                <span class="material-symbols-outlined g-icon-16">delete</span>
                            </button>
                        </div>
                    </div>
                `;
            }).join('');

            listEl.querySelectorAll('[data-select-conv]').forEach(el => {
                el.addEventListener('click', () => this.selectConversation(Number(el.getAttribute('data-select-conv'))));
            });
            listEl.querySelectorAll('[data-rename-conv]').forEach(btn => {
                btn.addEventListener('click', async (e) => {
                    e.stopPropagation();
                    const id = Number(btn.getAttribute('data-rename-conv'));
                    const current = this.conversations.find(x => x.conversationId === id);
                    const nextTitle = window.prompt('Nhập tiêu đề mới cho phiên hội thoại:', current?.title || '');
                    if (!nextTitle || !nextTitle.trim()) return;
                    const res = await AIAPI.renameConversation(id, nextTitle.trim());
                    if (res.success) {
                        if (this.activeConversation?.conversationId === id) {
                            this.activeConversation.title = res.data.title;
                            this.renderChatPane();
                        }
                        await this.loadConversations(0, false);
                    } else {
                        window.alert(res.error || 'Không thể đổi tên phiên hội thoại');
                    }
                });
            });
            listEl.querySelectorAll('[data-delete-conv]').forEach(btn => {
                btn.addEventListener('click', async (e) => {
                    e.stopPropagation();
                    const id = Number(btn.getAttribute('data-delete-conv'));
                    if (!window.confirm('Bạn có chắc muốn xóa phiên hội thoại này?')) return;
                    const res = await AIAPI.deleteConversation(id);
                    if (res.success) {
                        if (this.activeConversation?.conversationId === id) {
                            this.activeConversation = null;
                            this.messages = [];
                            sessionStorage.removeItem(this.convStorageKey);
                            history.replaceState(null, '', '/src/pages/ai-chat/index.html');
                            this.renderChatPane();
                        }
                        await this.loadConversations(0, false);
                    } else {
                        window.alert(res.error || 'Không thể xóa phiên hội thoại');
                    }
                });
            });
        }

        if (moreEl) {
            moreEl.classList.toggle('hidden', this.page + 1 >= this.totalPages);
        }
    }

    renderAnswerBadge(answerType) {
        const map = {
            GROUNDED: ['Dựa trên tài liệu', 'bg-emerald-100 text-emerald-800'],
            CLARIFICATION: ['Cần làm rõ', 'bg-amber-100 text-amber-800'],
            FORBIDDEN_ROLE: ['Giới hạn vai trò', 'bg-rose-100 text-rose-800'],
            OUT_OF_SCOPE: ['Ngoài phạm vi', 'bg-gray-200 text-gray-700'],
            NO_INFO: ['Chưa có tài liệu', 'bg-orange-100 text-orange-800']
        };
        const cfg = map[answerType];
        if (!cfg) return '';
        return `<span class="inline-block mb-1.5 px-2 py-0.5 rounded-full text-[11px] font-semibold ${cfg[1]}">${cfg[0]}</span>`;
    }

    renderChatPane() {
        const titleEl = document.getElementById('ai-active-title');
        if (titleEl) titleEl.textContent = this.activeConversation?.title || 'Cuộc hội thoại mới';

        const box = document.getElementById('ai-chat-messages');
        if (!box) return;

        if (this.messages.length === 0) {
            box.innerHTML = `
                <div class="max-w-2xl mx-auto py-10 text-center">
                    <div class="w-16 h-16 mx-auto mb-3 rounded-2xl bg-emerald-50 border border-emerald-200 p-2 flex items-center justify-center">
                        <img src="${ASHAKA_ICON}" alt="Ashaka" class="w-full h-full object-contain">
                    </div>
                    <h2 class="text-lg font-bold text-gray-900">Ashaka — Trợ lý AI hỏi đáp nghiệp vụ</h2>
                    <p class="text-sm text-gray-500 mt-1 mb-6">Giải đáp quy trình và quy định chính thức dựa trên kho tri thức được phân quyền theo vai trò và chi nhánh của bạn.</p>
                    <div class="grid grid-cols-1 md:grid-cols-2 gap-2.5 text-left">
                        ${this.quickPrompts.map(q => `
                            <button type="button" data-quick-prompt="${escapeHtml(q)}"
                                class="p-3 rounded-xl border border-purple-200 bg-purple-50 hover:bg-purple-100 text-sm text-purple-900 transition-colors">
                                ${escapeHtml(q)}
                            </button>
                        `).join('')}
                    </div>
                </div>
            `;
            box.querySelectorAll('[data-quick-prompt]').forEach(btn => {
                btn.addEventListener('click', () => this.sendMessage(btn.getAttribute('data-quick-prompt')));
            });
            return;
        }

        box.innerHTML = this.messages.map(m => {
            if (m.senderRole === 'USER') {
                return `
                    <div class="flex justify-end">
                        <div class="max-w-[75%] bg-purple-600 text-white rounded-2xl rounded-br-sm px-4 py-3 text-sm leading-relaxed">
                            <div>${formatContent(m.content)}</div>
                            <div class="text-[10px] text-purple-200 mt-1 text-right">${formatTime(m.createdAt)}</div>
                        </div>
                    </div>
                `;
            }
            if (m.senderRole === 'ERROR') {
                return `
                    <div class="flex justify-start">
                        <div class="max-w-[80%] bg-red-50 border border-red-200 text-red-700 rounded-2xl rounded-bl-sm px-4 py-3 text-sm">
                            ${escapeHtml(m.content)}
                        </div>
                    </div>
                `;
            }
            const citations = Array.isArray(m.citations) ? m.citations : [];
            return `
                <div class="flex justify-start items-start gap-2.5">
                    <img src="${ASHAKA_ICON}" alt="Ashaka" class="w-7 h-7 rounded-full bg-white border border-emerald-200 p-1 object-contain shrink-0 mt-0.5">
                    <div class="max-w-[78%] bg-gray-100 border border-gray-200 text-gray-800 rounded-2xl rounded-bl-sm px-4 py-3 text-sm leading-relaxed">
                        ${this.renderAnswerBadge(m.answerType)}
                        <div>${formatContent(m.content)}</div>
                        ${citations.length > 0 ? `
                            <div class="mt-3 pt-2 border-t border-gray-200 text-xs text-gray-600 space-y-1">
                                <div class="font-semibold text-gray-700">Nguồn trích dẫn:</div>
                                ${citations.map(c => `<div>• <strong>${escapeHtml(c.documentTitle)}</strong>${c.sectionTitle ? ` — ${escapeHtml(c.sectionTitle)}` : ''}</div>`).join('')}
                            </div>
                        ` : ''}
                        <div class="text-[10px] text-gray-400 mt-1.5">${formatTime(m.createdAt)}${m.latencyMs ? ` • ${(m.latencyMs / 1000).toFixed(1)}s` : ''}</div>
                    </div>
                </div>
            `;
        }).join('');
        box.scrollTop = box.scrollHeight;
    }
}

new AIChatPage().init();
