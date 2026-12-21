/*
 * Bổ sung workflow trạng thái cho đơn thuốc và phiếu trả bán hàng.
 * Chạy một lần trên database hiện hữu trước khi deploy sales-service mới.
 */
SET XACT_ABORT ON;
GO

IF COL_LENGTH(N'sales.Prescriptions', N'Status') IS NULL
BEGIN
    ALTER TABLE sales.Prescriptions
        ADD Status VARCHAR(20) NOT NULL
        CONSTRAINT DF_Prescriptions_Status DEFAULT 'DRAFT';
END;
GO

IF OBJECT_ID(N'sales.CK_Prescriptions_Status', N'C') IS NULL
BEGIN
    ALTER TABLE sales.Prescriptions
        ADD CONSTRAINT CK_Prescriptions_Status
        CHECK (Status IN ('DRAFT','APPROVED','DISPENSED','CANCELLED'));
END;
GO

IF OBJECT_ID(N'sales.CK_SalesReturns_Status', N'C') IS NOT NULL
BEGIN
    ALTER TABLE sales.SalesReturns DROP CONSTRAINT CK_SalesReturns_Status;
END;
GO

ALTER TABLE sales.SalesReturns
    ADD CONSTRAINT CK_SalesReturns_Status
    CHECK (Status IN ('DRAFT','APPROVED','COMPLETED','CANCELLED','REJECTED'));
GO
