import Auth from '../utils/auth.js';
import { AIAPI } from '../services/api.js';

const ASHAKA_ICON = '/images/ashaka-icon.png';

/**
 * Floating Chat Widget nhúng toàn cục qua MainLayout.js.
 * Giữ phiên hội thoại đang mở qua sessionStorage khi chuyển giữa 56 trang HTML MPA.
 */
class AIChatWidget {
    constructor(user = null) {
        this.user = user || Auth.getCurrentUser();
        this.userId = this.user?.userId || 'anon';
        this.roleCode = this.user?.roleCode || this.user?.role || '';
        this.convStorageKey = `ai_widget_conv_${this.userId}`;
        this.openStorageKey = `ai_widget_open_${this.userId}`;
        this.conversationId = this.readSessionInt(this.convStorageKey);
        this.isOpen = sessionStorage.getItem(this.openStorageKey) === 'true';
        this.messages = [];
        this.quickPrompts = [];
        this.isLoading = false;
        this.lastFailedPrompt = null;
        this.root = null;
    }

    readSessionInt(key) {
        try {
            const val = parseInt(sessionStorage.getItem(key), 10);
            return Number.isFinite(val) && val > 0 ? val : null;
        } catch {
            return null;
        }
    }

    getPageContext() {
        const path = window.location?.pathname || '';
        const marker = '/src/pages/';
        const idx = path.indexOf(marker);
        return idx >= 0 ? path.slice(idx + marker.length) : path;
    }

    getBranchLabel() {
        const branchId = Auth.getCurrentBranch();
        if (branchId) return `Chi nhánh #${branchId}`;
        return this.roleCode === 'AD' ? 'Toàn chuỗi' : 'Chưa chọn chi nhánh';
    }

    escapeHtml(raw) {
        return String(raw ?? '')
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    formatContent(raw) {
        let html = this.escapeHtml(raw);
        html = html.replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>');
        html = html.replace(/`([^`]+)`/g, '<code class="px-1 py-0.5 bg-gray-100 rounded text-[11px] font-mono">$1</code>');
        html = html.replace(/\n/g, '<br>');
        return html;
    }

    mount() {
        if (document.getElementById('ai-chat-widget-root')) return;
        const container = document.createElement('div');
        container.id = 'ai-chat-widget-root';
        // Trên POS giữ bottom-5 right-5 gọn, z-40 để không đè modal quan trọng (z-50)
        container.className = 'fixed bottom-5 right-5 z-40 flex flex-col items-end gap-3';
        document.body.appendChild(container);
        this.root = container;
        this.render();
        if (this.isOpen) {
            this.hydrateOnOpen();
        }
    }

    async hydrateOnOpen() {
        const tasks = [];
        if (this.conversationId) {
            tasks.push(this.loadConversation(this.conversationId));
        }
        tasks.push(this.loadQuickPrompts());
        await Promise.all(tasks);
        this.renderMessages();
    }

    async loadQuickPrompts() {
        const res = await AIAPI.getQuickPrompts(this.getPageContext());
        if (res.success && Array.isArray(res.data?.prompts)) {
            this.quickPrompts = res.data.prompts;
            this.renderQuickPrompts();
        }
    }

    async loadConversation(id) {
        const res = await AIAPI.getConversation(id, { page: 0, size: 100 });
        if (res.success && res.data) {
            this.messages = res.data.messagesPage?.items || [];
        } else if (res.status === 404) {
            this.conversationId = null;
            this.messages = [];
            sessionStorage.removeItem(this.convStorageKey);
        }
    }

    setOpen(open) {
        this.isOpen = open;
        sessionStorage.setItem(this.openStorageKey, open ? 'true' : 'false');
        this.render();
        if (open) {
            this.hydrateOnOpen();
            setTimeout(() => document.getElementById('ai-widget-input')?.focus(), 50);
        }
    }

    startNewConversation() {
        this.conversationId = null;
        this.messages = [];
        this.lastFailedPrompt = null;
        sessionStorage.removeItem(this.convStorageKey);
        this.render();
        this.loadQuickPrompts();
    }

    async sendQuestion(rawText) {
        const text = (rawText || '').trim();
        if (!text || this.isLoading) return;
        this.isLoading = true;
        this.lastFailedPrompt = null;

        const input = document.getElementById('ai-widget-input');
        if (input) input.value = '';
        this.updateLoadingUI();

        try {
            if (!this.conversationId) {
                const createRes = await AIAPI.createConversation({
                    pageContext: this.getPageContext()
                });
                if (!createRes.success || !createRes.data?.conversationId) {
                    throw new Error(createRes.error || 'Không thể khởi tạo phiên hội thoại mới');
                }
                this.conversationId = createRes.data.conversationId;
                sessionStorage.setItem(this.convStorageKey, String(this.conversationId));
                this.updateExpandLink();
            }

            const sendRes = await AIAPI.sendMessage(this.conversationId, {
                content: text,
                pageContext: this.getPageContext()
            });
            if (!sendRes.success || !sendRes.data?.assistantMessage) {
                throw new Error(sendRes.error || 'Ashaka tạm thời không khả dụng, vui lòng thử lại sau.');
            }

            this.messages.push(sendRes.data.userMessage);
            this.messages.push(sendRes.data.assistantMessage);
        } catch (err) {
            this.lastFailedPrompt = text;
            this.messages.push({
                senderRole: 'ERROR',
                content: err.message || 'Ashaka tạm thời bận hoặc không khả dụng, vui lòng thử lại sau ít phút.'
            });
        } finally {
            this.isLoading = false;
            this.updateLoadingUI();
            this.renderMessages();
        }
    }

    updateExpandLink() {
        const link = document.getElementById('ai-widget-expand-link');
        if (!link) return;
        link.href = this.conversationId
            ? `/src/pages/ai-chat/index.html?conversationId=${this.conversationId}`
            : '/src/pages/ai-chat/index.html';
    }

    updateLoadingUI() {
        const sendBtn = document.getElementById('ai-widget-send-btn');
        const input = document.getElementById('ai-widget-input');
        const indicator = document.getElementById('ai-widget-loading');
        if (sendBtn) sendBtn.disabled = this.isLoading;
        if (input) input.disabled = this.isLoading;
        if (indicator) indicator.classList.toggle('hidden', !this.isLoading);
    }

    renderQuickPrompts() {
        const el = document.getElementById('ai-widget-quick-prompts');
        if (!el) return;
        if (this.messages.length > 0 || this.quickPrompts.length === 0) {
            el.innerHTML = '';
            return;
        }
        el.innerHTML = `
            <div class="text-xs font-medium text-gray-500 mb-2">Gợi ý câu hỏi nhanh</div>
            <div class="flex flex-col gap-1.5">
                ${this.quickPrompts.map(q => `
                    <button type="button" data-quick-prompt="${this.escapeHtml(q)}"
                        class="text-left text-xs px-3 py-2 rounded-lg border border-purple-200 bg-purple-50 hover:bg-purple-100 text-purple-800 transition-colors">
                        ${this.escapeHtml(q)}
                    </button>
                `).join('')}
            </div>
        `;
        el.querySelectorAll('[data-quick-prompt]').forEach(btn => {
            btn.addEventListener('click', () => this.sendQuestion(btn.getAttribute('data-quick-prompt')));
        });
    }

    renderAnswerBadge(answerType) {
        const map = {
            CLARIFICATION: ['Cần làm rõ', 'bg-amber-100 text-amber-800'],
            FORBIDDEN_ROLE: ['Giới hạn vai trò', 'bg-rose-100 text-rose-800'],
            OUT_OF_SCOPE: ['Ngoài phạm vi', 'bg-gray-200 text-gray-700'],
            NO_INFO: ['Chưa có tài liệu', 'bg-orange-100 text-orange-800']
        };
        const cfg = map[answerType];
        if (!cfg) return '';
        return `<span class="inline-block mb-1 px-2 py-0.5 rounded text-[10px] font-semibold ${cfg[1]}">${cfg[0]}</span>`;
    }

    renderMessages() {
        const box = document.getElementById('ai-widget-messages');
        if (!box) return;

        if (this.messages.length === 0) {
            box.innerHTML = `
                <div class="text-center py-4 px-2">
                    <div class="w-12 h-12 mx-auto mb-2 rounded-full bg-emerald-50 border border-emerald-200 p-1.5 flex items-center justify-center">
                        <img src="${ASHAKA_ICON}" alt="Ashaka" class="w-full h-full object-contain">
                    </div>
                    <p class="text-sm font-semibold text-gray-800">Xin chào! Tôi là Ashaka</p>
                    <p class="text-xs text-gray-500 mt-1">Hỏi tôi về quy trình, quy định và thao tác nghiệp vụ trong phạm vi quyền của bạn.</p>
                </div>
                <div id="ai-widget-quick-prompts" class="mt-2"></div>
            `;
            this.renderQuickPrompts();
            return;
        }

        box.innerHTML = this.messages.map((m) => {
            if (m.senderRole === 'USER') {
                return `
                    <div class="flex justify-end">
                        <div class="max-w-[85%] bg-purple-600 text-white rounded-2xl rounded-br-sm px-3 py-2 text-xs leading-relaxed">
                            ${this.formatContent(m.content)}
                        </div>
                    </div>
                `;
            }
            if (m.senderRole === 'ERROR') {
                return `
                    <div class="flex justify-start">
                        <div class="max-w-[90%] bg-red-50 border border-red-200 text-red-700 rounded-2xl rounded-bl-sm px-3 py-2 text-xs leading-relaxed">
                            <p>${this.escapeHtml(m.content)}</p>
                            ${this.lastFailedPrompt ? `<button type="button" data-retry-last class="mt-1.5 underline font-medium text-red-800">Thử lại</button>` : ''}
                        </div>
                    </div>
                `;
            }
            const citations = Array.isArray(m.citations) ? m.citations : [];
            return `
                <div class="flex justify-start items-start gap-2">
                    <img src="${ASHAKA_ICON}" alt="Ashaka" class="w-6 h-6 rounded-full bg-white border border-emerald-200 p-0.5 object-contain shrink-0 mt-0.5">
                    <div class="max-w-[84%] bg-gray-100 text-gray-800 rounded-2xl rounded-bl-sm px-3 py-2 text-xs leading-relaxed">
                        ${this.renderAnswerBadge(m.answerType)}
                        <div>${this.formatContent(m.content)}</div>
                        ${citations.length > 0 ? `
                            <div class="mt-2 pt-1.5 border-t border-gray-200 text-[10px] text-gray-600 space-y-0.5">
                                <div class="font-semibold text-gray-700">Nguồn trích dẫn:</div>
                                ${citations.map(c => `<div>• ${this.escapeHtml(c.documentTitle)}${c.sectionTitle ? ` — ${this.escapeHtml(c.sectionTitle)}` : ''}</div>`).join('')}
                            </div>
                        ` : ''}
                    </div>
                </div>
            `;
        }).join('');

        box.querySelector('[data-retry-last]')?.addEventListener('click', () => {
            if (this.lastFailedPrompt) {
                const retryText = this.lastFailedPrompt;
                this.messages = this.messages.filter(x => x.senderRole !== 'ERROR');
                this.sendQuestion(retryText);
            }
        });
        box.scrollTop = box.scrollHeight;
    }

    render() {
        if (!this.root) return;
        const expandUrl = this.conversationId
            ? `/src/pages/ai-chat/index.html?conversationId=${this.conversationId}`
            : '/src/pages/ai-chat/index.html';

        this.root.innerHTML = `
            ${this.isOpen ? `
                <div class="w-[380px] max-w-[calc(100vw-2rem)] h-[540px] max-h-[75vh] bg-white rounded-2xl shadow-2xl border border-gray-200 flex flex-col overflow-hidden">
                    <div class="bg-gradient-to-r from-purple-700 to-purple-900 text-white px-4 py-3 flex items-center justify-between gap-2">
                        <div class="flex items-center gap-2.5 min-w-0">
                            <img src="${ASHAKA_ICON}" alt="Ashaka" class="w-7 h-7 rounded-full bg-white p-0.5 object-contain shrink-0">
                            <div class="min-w-0">
                                <div class="text-sm font-semibold truncate">Ashaka</div>
                                <div class="text-[10px] text-purple-200 truncate">${this.escapeHtml(this.roleCode)} • ${this.escapeHtml(this.getBranchLabel())}</div>
                            </div>
                        </div>
                        <div class="flex items-center gap-1 shrink-0">
                            <button id="ai-widget-new-btn" type="button" title="Phiên mới" class="p-1.5 rounded-lg hover:bg-white/15">
                                <span class="material-symbols-outlined g-icon-18">add_comment</span>
                            </button>
                            <a id="ai-widget-expand-link" href="${expandUrl}" title="Mở toàn màn hình" class="p-1.5 rounded-lg hover:bg-white/15">
                                <span class="material-symbols-outlined g-icon-18">open_in_full</span>
                            </a>
                            <button id="ai-widget-close-btn" type="button" title="Thu gọn" class="p-1.5 rounded-lg hover:bg-white/15">
                                <span class="material-symbols-outlined g-icon-18">close</span>
                            </button>
                        </div>
                    </div>

                    <div id="ai-widget-messages" class="flex-1 overflow-y-auto p-3 space-y-2.5 bg-white"></div>

                    <div id="ai-widget-loading" class="hidden px-4 py-1.5 text-[11px] text-purple-700 bg-purple-50 border-t border-purple-100 flex items-center gap-2">
                        <span class="inline-block w-2 h-2 rounded-full bg-purple-600 animate-pulse"></span>
                        <span>Ashaka đang tra cứu quy định và soạn câu trả lời...</span>
                    </div>

                    <form id="ai-widget-form" class="p-2.5 border-t border-gray-200 bg-gray-50 flex items-end gap-2">
                        <textarea id="ai-widget-input" rows="2" maxlength="2000"
                            placeholder="Hỏi Ashaka về quy trình nghiệp vụ..."
                            class="flex-1 resize-none px-3 py-2 text-xs border border-gray-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-purple-500 bg-white"></textarea>
                        <button id="ai-widget-send-btn" type="submit" title="Gửi câu hỏi"
                            class="px-3 py-2 bg-purple-600 hover:bg-purple-700 disabled:opacity-50 text-white rounded-xl inline-flex items-center justify-center shrink-0">
                            <span class="material-symbols-outlined g-icon-18">send</span>
                        </button>
                    </form>
                </div>
            ` : ''}

            <button id="ai-widget-toggle-btn" type="button" title="Ashaka — Trợ lý nghiệp vụ AI"
                class="w-14 h-14 p-2 rounded-full bg-white hover:bg-emerald-50 border-2 border-emerald-400 shadow-xl flex items-center justify-center transition-transform hover:scale-105">
                <img src="${ASHAKA_ICON}" alt="Ashaka" class="w-8 h-8 object-contain">
            </button>
        `;

        document.getElementById('ai-widget-toggle-btn')?.addEventListener('click', () => this.setOpen(!this.isOpen));
        document.getElementById('ai-widget-close-btn')?.addEventListener('click', () => this.setOpen(false));
        document.getElementById('ai-widget-new-btn')?.addEventListener('click', () => this.startNewConversation());

        const form = document.getElementById('ai-widget-form');
        const input = document.getElementById('ai-widget-input');
        form?.addEventListener('submit', (e) => {
            e.preventDefault();
            this.sendQuestion(input?.value || '');
        });
        input?.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' && !e.shiftKey) {
                e.preventDefault();
                this.sendQuestion(input.value);
            }
        });

        if (this.isOpen) {
            this.renderMessages();
        }
    }
}

export { AIChatWidget };
export default AIChatWidget;
