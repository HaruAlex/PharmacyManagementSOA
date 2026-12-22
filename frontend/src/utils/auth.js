/**
 * Authentication Helper Functions
 */
import CONFIG from './config.js';
import { AuthAPI } from '../services/api.js';
import {
    canAccess as canAccessRule,
    canAccessUrl as canAccessUrlRule,
    getUserPermissions,
    getUserRoles
} from './permissions.js';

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
        if (!permission) return false;
        return getUserPermissions(this.getCurrentUser()).has(String(permission).trim().toUpperCase());
    },

    /**
     * Check if user has any of the given permissions
     */
    hasAnyPermission(permissions) {
        if (!Array.isArray(permissions) || permissions.length === 0) return false;
        const userPermissions = getUserPermissions(this.getCurrentUser());
        return permissions.some((permission) =>
            permission && userPermissions.has(String(permission).trim().toUpperCase()));
    },

    /**
     * Check if user has all of the given permissions
     */
    hasAllPermissions(permissions) {
        if (!Array.isArray(permissions) || permissions.length === 0) return false;
        const userPermissions = getUserPermissions(this.getCurrentUser());
        return permissions.every((permission) =>
            permission && userPermissions.has(String(permission).trim().toUpperCase()));
    },

    /**
     * Check role
     */
    hasRole(role) {
        if (!role) return false;
        return getUserRoles(this.getCurrentUser()).has(String(role).trim().toUpperCase());
    },

    /**
     * Check if user has any of the given roles
     */
    hasAnyRole(roles) {
        if (!Array.isArray(roles) || roles.length === 0) return false;
        const userRoles = getUserRoles(this.getCurrentUser());
        return roles.some((role) =>
            role && userRoles.has(String(role).trim().toUpperCase()));
    },

    /**
     * Check access rule against current user
     */
    canAccess(accessRule) {
        return canAccessRule(this.getCurrentUser(), accessRule);
    },

    /**
     * Check if current user can access a URL/route
     */
    canAccessUrl(urlOrPath, search = '') {
        return canAccessUrlRule(this.getCurrentUser(), urlOrPath, search);
    },

    /**
     * Refresh current user info & permissions from /api/auth/me
     */
    async refreshCurrentUser() {
        if (!this.isLoggedIn()) {
            return { updated: false, changed: false, user: null };
        }

        try {
            const response = await AuthAPI.me();
            if (!response?.success || !response.data || typeof response.data !== 'object') {
                return { updated: false, changed: false, user: this.getCurrentUser() };
            }

            const prevUser = this.getCurrentUser() || {};
            const incoming = response.data;
            const nextUser = {
                ...prevUser,
                ...incoming,
                permissions: Array.isArray(incoming.permissions)
                    ? incoming.permissions
                    : (Array.isArray(prevUser.permissions) ? prevUser.permissions : [])
            };

            const normalizePerms = (list) => Array.isArray(list)
                ? [...new Set(list.map((p) => String(p).trim().toUpperCase()).filter(Boolean))].sort().join(',')
                : '';

            const changed = prevUser.roleCode !== nextUser.roleCode
                || prevUser.roleName !== nextUser.roleName
                || normalizePerms(prevUser.permissions) !== normalizePerms(nextUser.permissions);

            localStorage.setItem(CONFIG.AUTH.USER_KEY, JSON.stringify(nextUser));

            if (!this.getCurrentBranch() && nextUser.currentBranchId != null) {
                this.setCurrentBranch(nextUser.currentBranchId);
            }

            return { updated: true, changed, user: nextUser };
        } catch (error) {
            console.error('Refresh current user error:', error);
            return { updated: false, changed: false, user: this.getCurrentUser() };
        }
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
            window.Utils?.showToast?.('Bạn không có quyền truy cập chức năng này', 'error');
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
const hasPermission = Auth.hasPermission.bind(Auth);
const hasRole = Auth.hasRole.bind(Auth);
const canAccess = Auth.canAccess.bind(Auth);

export { Auth, requireAuth, getCurrentUser, getCurrentBranch, hasPermission, hasRole, canAccess };
export default Auth;
