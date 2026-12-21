/**
 * FormBuilder Component
 * Dynamic form generator with validation
 */

class FormBuilder {
    constructor(options) {
        this.containerId = options.containerId;
        this.fields = options.fields || [];
        this.onSubmit = options.onSubmit;
        this.submitLabel = options.submitLabel || 'Lưu';
        this.cancelLabel = options.cancelLabel || 'Hủy';
        this.onCancel = options.onCancel;
        this.data = options.data || {};
    }

    /**
     * Render form
     */
    render() {
        const container = document.getElementById(this.containerId);
        if (!container) return;

        container.innerHTML = `
            <form id="${this.containerId}-form" class="space-y-6">
                ${this.fields.map(field => this.renderField(field)).join('')}
                
                <div class="flex justify-end gap-3 pt-6 border-t">
                    ${this.onCancel ? `
                        <button 
                            type="button" 
                            id="${this.containerId}-cancel"
                            class="px-6 py-2 border border-gray-300 rounded-lg hover:bg-gray-50">
                            ${this.cancelLabel}
                        </button>
                    ` : ''}
                    <button 
                        type="submit"
                        id="${this.containerId}-submit"
                        class="px-6 py-2 bg-purple-600 text-white rounded-lg hover:bg-purple-700">
                        ${this.submitLabel}
                    </button>
                </div>
            </form>
        `;

        this.attachEventListeners();
        this.populateData();
    }

    /**
     * Render field based on type
     */
    renderField(field) {
        const value = this.data[field.name] || field.defaultValue || '';
        
        switch (field.type) {
            case 'text':
            case 'email':
            case 'password':
            case 'number':
                return this.renderInput(field, value);
            case 'textarea':
                return this.renderTextarea(field, value);
            case 'select':
                return this.renderSelect(field, value);
            case 'date':
                return this.renderDateInput(field, value);
            case 'checkbox':
                return this.renderCheckbox(field, value);
            case 'radio':
                return this.renderRadio(field, value);
            default:
                return '';
        }
    }

    /**
     * Render input field
     */
    renderInput(field, value) {
        return `
            <div>
                <label class="block text-sm font-medium text-gray-700 mb-2">
                    ${field.label}
                    ${field.required ? '<span class="text-red-500">*</span>' : ''}
                </label>
                <input 
                    type="${field.type}" 
                    name="${field.name}"
                    id="${this.containerId}-${field.name}"
                    value="${value}"
                    ${field.required ? 'required' : ''}
                    ${field.disabled ? 'disabled' : ''}
                    ${field.min !== undefined ? `min="${field.min}"` : ''}
                    ${field.max !== undefined ? `max="${field.max}"` : ''}
                    placeholder="${field.placeholder || ''}"
                    class="w-full px-4 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-purple-500 focus:border-transparent ${field.disabled ? 'bg-gray-100' : ''}"
                >
                ${field.hint ? `<p class="mt-1 text-sm text-gray-500">${field.hint}</p>` : ''}
            </div>
        `;
    }

    /**
     * Render textarea
     */
    renderTextarea(field, value) {
        return `
            <div>
                <label class="block text-sm font-medium text-gray-700 mb-2">
                    ${field.label}
                    ${field.required ? '<span class="text-red-500">*</span>' : ''}
                </label>
                <textarea 
                    name="${field.name}"
                    id="${this.containerId}-${field.name}"
                    rows="${field.rows || 4}"
                    ${field.required ? 'required' : ''}
                    ${field.disabled ? 'disabled' : ''}
                    placeholder="${field.placeholder || ''}"
                    class="w-full px-4 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-purple-500 focus:border-transparent ${field.disabled ? 'bg-gray-100' : ''}"
                >${value}</textarea>
                ${field.hint ? `<p class="mt-1 text-sm text-gray-500">${field.hint}</p>` : ''}
            </div>
        `;
    }

    /**
     * Render select dropdown
     */
    renderSelect(field, value) {
        return `
            <div>
                <label class="block text-sm font-medium text-gray-700 mb-2">
                    ${field.label}
                    ${field.required ? '<span class="text-red-500">*</span>' : ''}
                </label>
                <select 
                    name="${field.name}"
                    id="${this.containerId}-${field.name}"
                    ${field.required ? 'required' : ''}
                    ${field.disabled ? 'disabled' : ''}
                    class="w-full px-4 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-purple-500 focus:border-transparent ${field.disabled ? 'bg-gray-100' : ''}">
                    ${field.placeholder ? `<option value="">${field.placeholder}</option>` : ''}
                    ${(field.options || []).map(opt => `
                        <option value="${opt.value}" ${opt.value == value ? 'selected' : ''}>
                            ${opt.label}
                        </option>
                    `).join('')}
                </select>
                ${field.hint ? `<p class="mt-1 text-sm text-gray-500">${field.hint}</p>` : ''}
            </div>
        `;
    }

    /**
     * Render date input
     */
    renderDateInput(field, value) {
        return `
            <div>
                <label class="block text-sm font-medium text-gray-700 mb-2">
                    ${field.label}
                    ${field.required ? '<span class="text-red-500">*</span>' : ''}
                </label>
                <input 
                    type="date" 
                    name="${field.name}"
                    id="${this.containerId}-${field.name}"
                    value="${value}"
                    ${field.required ? 'required' : ''}
                    ${field.disabled ? 'disabled' : ''}
                    class="w-full px-4 py-2 border border-gray-300 rounded-lg focus:ring-2 focus:ring-purple-500 focus:border-transparent ${field.disabled ? 'bg-gray-100' : ''}"
                >
                ${field.hint ? `<p class="mt-1 text-sm text-gray-500">${field.hint}</p>` : ''}
            </div>
        `;
    }

    /**
     * Render checkbox
     */
    renderCheckbox(field, value) {
        return `
            <div class="flex items-center">
                <input 
                    type="checkbox" 
                    name="${field.name}"
                    id="${this.containerId}-${field.name}"
                    ${value ? 'checked' : ''}
                    ${field.disabled ? 'disabled' : ''}
                    class="w-4 h-4 text-purple-600 border-gray-300 rounded focus:ring-purple-500"
                >
                <label class="ml-2 text-sm text-gray-700">
                    ${field.label}
                </label>
            </div>
        `;
    }

    /**
     * Render radio buttons
     */
    renderRadio(field, value) {
        return `
            <div>
                <label class="block text-sm font-medium text-gray-700 mb-2">
                    ${field.label}
                    ${field.required ? '<span class="text-red-500">*</span>' : ''}
                </label>
                <div class="space-y-2">
                    ${(field.options || []).map(opt => `
                        <div class="flex items-center">
                            <input 
                                type="radio" 
                                name="${field.name}"
                                id="${this.containerId}-${field.name}-${opt.value}"
                                value="${opt.value}"
                                ${opt.value == value ? 'checked' : ''}
                                ${field.disabled ? 'disabled' : ''}
                                class="w-4 h-4 text-purple-600 border-gray-300 focus:ring-purple-500"
                            >
                            <label for="${this.containerId}-${field.name}-${opt.value}" class="ml-2 text-sm text-gray-700">
                                ${opt.label}
                            </label>
                        </div>
                    `).join('')}
                </div>
            </div>
        `;
    }

    /**
     * Attach event listeners
     */
    attachEventListeners() {
        const form = document.getElementById(`${this.containerId}-form`);
        if (form) {
            form.addEventListener('submit', async (e) => {
                e.preventDefault();
                await this.handleSubmit();
            });
        }

        const cancelBtn = document.getElementById(`${this.containerId}-cancel`);
        if (cancelBtn && this.onCancel) {
            cancelBtn.addEventListener('click', this.onCancel);
        }
    }

    /**
     * Populate form with data
     */
    populateData() {
        if (!this.data) return;

        Object.keys(this.data).forEach(key => {
            const input = document.getElementById(`${this.containerId}-${key}`);
            if (input) {
                if (input.type === 'checkbox') {
                    input.checked = !!this.data[key];
                } else {
                    input.value = this.data[key] || '';
                }
            }
        });
    }

    /**
     * Get form data
     */
    getData() {
        const form = document.getElementById(`${this.containerId}-form`);
        if (!form) return {};

        const formData = new FormData(form);
        const data = {};

        this.fields.forEach(field => {
            if (field.type === 'checkbox') {
                const input = document.getElementById(`${this.containerId}-${field.name}`);
                data[field.name] = input?.checked || false;
            } else if (field.type === 'number') {
                data[field.name] = parseFloat(formData.get(field.name)) || 0;
            } else {
                data[field.name] = formData.get(field.name);
            }
        });

        return data;
    }

    /**
     * Validate form
     */
    validate() {
        const form = document.getElementById(`${this.containerId}-form`);
        if (!form) return false;

        return form.checkValidity();
    }

    /**
     * Handle form submission
     */
    async handleSubmit() {
        if (!this.validate()) {
            Utils.showToast('Vui lòng điền đầy đủ thông tin', 'error');
            return;
        }

        const submitBtn = document.getElementById(`${this.containerId}-submit`);
        Utils.showLoading(submitBtn);

        try {
            const data = this.getData();
            if (this.onSubmit) {
                await this.onSubmit(data);
            }
        } catch (error) {
            console.error('Form submission error:', error);
            Utils.showToast(error.message || 'Có lỗi xảy ra', 'error');
        } finally {
            Utils.hideLoading(submitBtn);
        }
    }

    /**
     * Reset form
     */
    reset() {
        const form = document.getElementById(`${this.containerId}-form`);
        if (form) {
            form.reset();
        }
    }
}

// Export
if (typeof window !== 'undefined') {
    window.FormBuilder = FormBuilder;
}

export { FormBuilder };
export default FormBuilder;
