/**
 * Authentication Helper Functions
 */
import CONFIG from './config.js';
import { AuthAPI } from '../services/api.js';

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
        if (branchId === null || branchId === undefined || !/^\d+$/.test(String(branchId)) || Number(branchId) <= 0) {
            localStorage.removeItem(CONFIG.AUTH.BRANCH_KEY);
            return;
        }
        localStorage.setItem(CONFIG.AUTH.BRANCH_KEY, String(branchId));
    },

    /**
     * Login user
     */
    async login(username, password) {
        const response = await AuthAPI.login(username, password);
        
        if (response.success) {
            // Backend trả về: { accessToken, refreshToken, expiresIn, user }
            // API client wrap thành: { success: true, data: { accessToken, ... } }
            const loginData = response.data;
            
            if (loginData && loginData.accessToken && loginData.user) {
                // Store token and user info
                const user = loginData.user;
                localStorage.setItem(CONFIG.AUTH.TOKEN_KEY, loginData.accessToken);
                localStorage.setItem(CONFIG.AUTH.USER_KEY, JSON.stringify(user));
                
                const branchId = user.currentBranchId || (Array.isArray(user.branchIds) ? user.branchIds[0] : null);
                if (branchId != null) {
                    localStorage.setItem(CONFIG.AUTH.BRANCH_KEY, branchId);
                }
                
                return { success: true, user };
            }
            
            // Success but invalid response structure
            console.error('Invalid login response:', loginData);
            return { success: false, error: 'Phản hồi đăng nhập từ máy chủ không hợp lệ' };
        }
        
        // Login failed
        const error = response.error || 'Đăng nhập thất bại';
        return { success: false, error };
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
                window.location.href = '/src/pages/dashboard/index.html';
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

const requireAuth = Auth.requireAuth.bind(Auth);
const getCurrentUser = Auth.getCurrentUser.bind(Auth);
const getCurrentBranch = Auth.getCurrentBranch.bind(Auth);

export { Auth, requireAuth, getCurrentUser, getCurrentBranch };
export default Auth;
