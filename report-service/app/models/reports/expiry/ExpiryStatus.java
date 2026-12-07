package models.reports.expiry;

/**
 * Trang thai han su dung cua lo thuoc trong bao cao BE-102:
 * - EXPIRED: Da het han su dung tai thoi diem bao cao
 * - NEAR_EXPIRY: Can date (sap het han trong nguong nearExpiryDays)
 * - SAFE: Con han an toan, chua vao nguong canh bao
 */
public enum ExpiryStatus {
    EXPIRED,
    NEAR_EXPIRY,
    SAFE
}