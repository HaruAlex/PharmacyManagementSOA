USE PharmacyManagementSOA;
GO

IF EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_PurchaseOrders_Users')
    ALTER TABLE purchase.PurchaseOrders DROP CONSTRAINT FK_PurchaseOrders_Users;
IF EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_Receipts_CreatedBy')
    ALTER TABLE purchase.PurchaseReceipts DROP CONSTRAINT FK_Receipts_CreatedBy;
IF EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_Receipts_ApprovedBy')
    ALTER TABLE purchase.PurchaseReceipts DROP CONSTRAINT FK_Receipts_ApprovedBy;
IF EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_SupplierReturns_Users')
    ALTER TABLE purchase.SupplierReturns DROP CONSTRAINT FK_SupplierReturns_Users;
IF EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_SupplierPayments_Users')
    ALTER TABLE purchase.SupplierPayments DROP CONSTRAINT FK_SupplierPayments_Users;
IF EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_DrugLots_ReceiptDetail')
    ALTER TABLE inventory.DrugLots DROP CONSTRAINT FK_DrugLots_ReceiptDetail;
IF EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_StockLedger_Users')
    ALTER TABLE inventory.StockLedger DROP CONSTRAINT FK_StockLedger_Users;
GO

IF EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = N'CK_Receipts_Status'
           AND parent_object_id = OBJECT_ID(N'purchase.PurchaseReceipts'))
    ALTER TABLE purchase.PurchaseReceipts DROP CONSTRAINT CK_Receipts_Status;
ALTER TABLE purchase.PurchaseReceipts ADD CONSTRAINT CK_Receipts_Status
    CHECK (Status IN ('DRAFT','SUBMITTED','APPROVAL_PENDING','APPROVED','CANCELLED'));

IF EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = N'CK_SupplierReturns_Status'
           AND parent_object_id = OBJECT_ID(N'purchase.SupplierReturns'))
    ALTER TABLE purchase.SupplierReturns DROP CONSTRAINT CK_SupplierReturns_Status;
ALTER TABLE purchase.SupplierReturns ADD CONSTRAINT CK_SupplierReturns_Status
    CHECK (Status IN ('DRAFT','CONFIRMATION_PENDING','APPROVED','CANCELLED'));
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_StockLedger_Reference'
               AND object_id = OBJECT_ID(N'inventory.StockLedger'))
    CREATE INDEX IX_StockLedger_Reference
        ON inventory.StockLedger(ReferenceType, ReferenceId, TransactionType, LotId);
GO
