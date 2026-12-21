/**
 * Authentication Helper Functions
 */
const Auth = {
    /**
     * Check if user is logged in
     */
    isLoggedIn() {
        const token = localStorage.getItem(CONFIG.AUTH.TOKEN_KEY);
        const user = localStorage.getItem(CONFIG.AUTH.USER_KEY);
        return !!(token && user);
    },

    /**
     * Get current user
     */
    getCurrentUser() {
        const userJson = localStorage.getItem(CONFIG.AUTH.USER_KEY);
        return userJson ? JSON.parse(userJson) : null;
    },

    /**
     * Get current branch
     */
    getCurrentBranch() {
        return localStorage.getItem(CONFIG.AUTH.BRANCH_KEY);
    },

    /**
     * Set current branch
     */
    setCurrentBranch(branchId) {
        localStorage.setItem(CONFIG.AUTH.BRANCH_KEY, branchId);
    },

    /**
     * Login user
     */
    async login(username, password) {
        const response = await AuthAPI.login(username, password);
        
        if (response.success && response.data) {
            // Store token and user info
            localStorage.setItem(CONFIG.AUTH.TOKEN_KEY, response.data.token);
            localStorage.setItem(CONFIG.AUTH.USER_KEY, JSON.stringify(response.data.user));
            
            // Store first branch as current if available
            if (response.data.user.branches && response.data.user.branches.length > 0) {
                localStorage.setItem(CONFIG.AUTH.BRANCH_KEY, response.data.user.branches[0].id);
            }
            
            return { success: true, user: response.data.user };
        }
        
        return { success: false, error: response.error || 'Đăng nhập thất bại' };
    },

    /**
     * Logout user
     */
    async logout() {
        try {
            await AuthAPI.logout();
        } catch (error) {
            console.error('Logout error:', error);
        } finally {
            // Clear local storage
            localStorage.removeItem(CONFIG.AUTH.TOKEN_KEY);
            localStorage.removeItem(CONFIG.AUTH.USER_KEY);
            localStorage.removeItem(CONFIG.AUTH.BRANCH_KEY);
            
            // Redirect to login
            window.location.href = '/index.html';
        }
    },

    /**
     * Check permissions
     */
    hasPermission(permission) {
        const user = this.getCurrentUser();
        if (!user || !user.permissions) return false;
        return user.permissions.includes(permission);
    },

    /**
     * Check role
     */
    hasRole(role) {
        const user = this.getCurrentUser();
        if (!user || !user.roles) return false;
        return user.roles.includes(role);
    },

    /**
     * Require authentication (call on page load)
     */
    requireAuth() {
        if (!this.isLoggedIn()) {
            window.location.href = '/index.html';
            return false;
        }
        return true;
    },

    /**
     * Require permission
     */
    requirePermission(permission) {
        if (!this.hasPermission(permission)) {
            Utils.showToast('Bạn không có quyền truy cập chức năng này', 'error');
            setTimeout(() => {
                window.location.href = '/dashboard.html';
            }, 2000);
            return false;
        }
        return true;
    }
};

// Export for use
if (typeof window !== 'undefined') {
    window.Auth = Auth;
}
