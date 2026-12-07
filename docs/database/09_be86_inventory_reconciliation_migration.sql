USE PharmacyManagementSOA;
GO

IF COL_LENGTH(N'sales.Invoices', N'InventoryOperation') IS NULL
BEGIN
	ALTER TABLE sales.Invoices ADD InventoryOperation VARCHAR(20) NOT NULL
		CONSTRAINT DF_Invoices_InventoryOperation DEFAULT 'DEDUCT' WITH VALUES;
END;
GO

IF COL_LENGTH(N'sales.Invoices', N'InventoryAttemptCount') IS NULL
BEGIN
	ALTER TABLE sales.Invoices ADD InventoryAttemptCount INT NOT NULL
		CONSTRAINT DF_Invoices_InventoryAttemptCount DEFAULT 0 WITH VALUES;
END;
GO

IF COL_LENGTH(N'sales.Invoices', N'InventoryLastAttemptAt') IS NULL
	ALTER TABLE sales.Invoices ADD InventoryLastAttemptAt DATETIME2(0) NULL;
GO

IF COL_LENGTH(N'sales.Invoices', N'InventoryLastError') IS NULL
	ALTER TABLE sales.Invoices ADD InventoryLastError NVARCHAR(1000) NULL;
GO

IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = N'CK_Invoices_InventoryOperation')
BEGIN
	ALTER TABLE sales.Invoices ADD CONSTRAINT CK_Invoices_InventoryOperation
		CHECK (InventoryOperation IN ('DEDUCT','RESTORE'));
END;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_Invoices_InventoryReconciliation'
			   AND object_id = OBJECT_ID(N'sales.Invoices'))
BEGIN
	CREATE INDEX IX_Invoices_InventoryReconciliation
		ON sales.Invoices(Status, InventoryLastAttemptAt, InventoryAttemptCount)
		INCLUDE (InvoiceId, BranchId, UserId, InventoryOperation)
		WHERE Status = 'PROCESSING';
END;
GO
