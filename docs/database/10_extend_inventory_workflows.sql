/*
 * Bổ sung workflow trạng thái cho phiếu hủy thuốc.
 * Chạy một lần trên database hiện hữu trước khi deploy inventory-service mới.
 */
SET XACT_ABORT ON;
GO

IF OBJECT_ID(N'inventory.CK_Disposals_Status', N'C') IS NOT NULL
BEGIN
    ALTER TABLE inventory.Disposals DROP CONSTRAINT CK_Disposals_Status;
END;
GO

ALTER TABLE inventory.Disposals
    ADD CONSTRAINT CK_Disposals_Status
    CHECK (Status IN ('DRAFT','APPROVED','COMPLETED','CANCELLED'));
GO
