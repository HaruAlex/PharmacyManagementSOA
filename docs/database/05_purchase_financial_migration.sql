/* Purchase debt/payment support for databases created before this change. */
USE PharmacyManagementSOA;
GO
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF COL_LENGTH('purchase.SupplierPayments', 'IdempotencyKey') IS NULL
    ALTER TABLE purchase.SupplierPayments ADD IdempotencyKey VARCHAR(100) NULL;
IF COL_LENGTH('purchase.SupplierPayments', 'RequestHash') IS NULL
    ALTER TABLE purchase.SupplierPayments ADD RequestHash CHAR(64) NULL;

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'UX_PRD_Receipt_Drug_Lot'
      AND object_id = OBJECT_ID('purchase.PurchaseReceiptDetails')
)
    CREATE UNIQUE INDEX UX_PRD_Receipt_Drug_Lot
        ON purchase.PurchaseReceiptDetails(PurchaseReceiptId, DrugId, LotNumber);

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'IX_PRD_Drug_CostHistory'
      AND object_id = OBJECT_ID('purchase.PurchaseReceiptDetails')
)
    CREATE INDEX IX_PRD_Drug_CostHistory
        ON purchase.PurchaseReceiptDetails(DrugId, PurchaseReceiptId)
        INCLUDE (QuantityBase, UnitCostBase);

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'IX_PurchaseReceipts_SupplierBranchDate'
      AND object_id = OBJECT_ID('purchase.PurchaseReceipts')
)
    CREATE INDEX IX_PurchaseReceipts_SupplierBranchDate
        ON purchase.PurchaseReceipts(SupplierId, BranchId, Status, ReceiptDate)
        INCLUDE (TotalAmount);

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'IX_SupplierReturns_SupplierBranchDate'
      AND object_id = OBJECT_ID('purchase.SupplierReturns')
)
    CREATE INDEX IX_SupplierReturns_SupplierBranchDate
        ON purchase.SupplierReturns(SupplierId, BranchId, Status, ReturnDate);

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'IX_SupplierReturnDetails_Return'
      AND object_id = OBJECT_ID('purchase.SupplierReturnDetails')
)
    CREATE INDEX IX_SupplierReturnDetails_Return
        ON purchase.SupplierReturnDetails(SupplierReturnId)
        INCLUDE (QuantityBase, UnitCostBase);

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'IX_SupplierPayments_SupplierDate'
      AND object_id = OBJECT_ID('purchase.SupplierPayments')
)
    CREATE INDEX IX_SupplierPayments_SupplierDate
        ON purchase.SupplierPayments(SupplierId, PaymentDate)
        INCLUDE (BranchId, Amount);

IF OBJECT_ID('purchase.SupplierPaymentAllocations', 'U') IS NULL
BEGIN
    CREATE TABLE purchase.SupplierPaymentAllocations (
        SupplierPaymentId BIGINT NOT NULL,
        BranchId INT NOT NULL,
        Amount DECIMAL(18,2) NOT NULL,
        CONSTRAINT PK_SupplierPaymentAllocations PRIMARY KEY (SupplierPaymentId, BranchId),
        CONSTRAINT FK_SupplierPaymentAllocations_Payments
            FOREIGN KEY (SupplierPaymentId) REFERENCES purchase.SupplierPayments(SupplierPaymentId),
        CONSTRAINT CK_SupplierPaymentAllocations_Amount CHECK (Amount > 0)
    );
    CREATE INDEX IX_SupplierPaymentAllocations_Branch
        ON purchase.SupplierPaymentAllocations(BranchId, SupplierPaymentId);
END;

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'IX_SupplierPaymentAllocations_Branch'
      AND object_id = OBJECT_ID('purchase.SupplierPaymentAllocations')
)
    CREATE INDEX IX_SupplierPaymentAllocations_Branch
        ON purchase.SupplierPaymentAllocations(BranchId, SupplierPaymentId);

INSERT INTO purchase.SupplierPaymentAllocations(SupplierPaymentId, BranchId, Amount)
SELECT p.SupplierPaymentId, p.BranchId, p.Amount
FROM purchase.SupplierPayments p
WHERE p.BranchId IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM purchase.SupplierPaymentAllocations a
      WHERE a.SupplierPaymentId = p.SupplierPaymentId
  );

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'UX_SupplierPayments_IdempotencyKey'
      AND object_id = OBJECT_ID('purchase.SupplierPayments')
)
    CREATE UNIQUE INDEX UX_SupplierPayments_IdempotencyKey
        ON purchase.SupplierPayments(IdempotencyKey) WHERE IdempotencyKey IS NOT NULL;

COMMIT TRANSACTION;

IF EXISTS (
    SELECT 1 FROM purchase.SupplierPayments p
    WHERE p.BranchId IS NULL
      AND NOT EXISTS (
          SELECT 1 FROM purchase.SupplierPaymentAllocations a
          WHERE a.SupplierPaymentId = p.SupplierPaymentId
      )
)
BEGIN
    ;THROW 51000, 'Allocate existing chain-wide supplier payments to branches, then rerun this migration.', 1;
END
GO
