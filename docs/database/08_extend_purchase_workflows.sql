/*
 * Bổ sung workflow trạng thái cho thanh toán NCC và phiếu trả NCC.
 * Chạy một lần trên database hiện hữu trước khi deploy purchase-service mới.
 */
SET XACT_ABORT ON;
GO

IF COL_LENGTH(N'purchase.SupplierPayments', N'Status') IS NULL
BEGIN
    ALTER TABLE purchase.SupplierPayments
        ADD Status VARCHAR(20) NOT NULL
        CONSTRAINT DF_SupplierPayments_Status DEFAULT 'DRAFT';
END;
GO

IF OBJECT_ID(N'purchase.CK_SupplierPayments_Status', N'C') IS NULL
BEGIN
    ALTER TABLE purchase.SupplierPayments
        ADD CONSTRAINT CK_SupplierPayments_Status
        CHECK (Status IN ('DRAFT','APPROVED','PAID','CANCELLED'));
END;
GO

UPDATE purchase.SupplierPayments
SET Status = 'PAID'
WHERE Status = 'DRAFT';
GO

IF OBJECT_ID(N'purchase.CK_SupplierReturns_Status', N'C') IS NOT NULL
BEGIN
    ALTER TABLE purchase.SupplierReturns DROP CONSTRAINT CK_SupplierReturns_Status;
END;
GO

ALTER TABLE purchase.SupplierReturns
    ADD CONSTRAINT CK_SupplierReturns_Status
    CHECK (Status IN ('DRAFT','APPROVED','SHIPPED','COMPLETED','CANCELLED'));
GO
