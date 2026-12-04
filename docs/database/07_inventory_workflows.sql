/* Additive inventory workflow tables.
   Apply after 01_create_tables.sql and 02_seed_data.sql.
   This migration does not alter the base schema or seed data. */
USE PharmacyManagementSOA;
GO
SET XACT_ABORT ON;
GO

IF OBJECT_ID(N'inventory.StockTransferRequests', N'U') IS NULL
BEGIN
    CREATE TABLE inventory.StockTransferRequests (
        RequestId BIGINT IDENTITY(1,1) PRIMARY KEY,
        RequestCode VARCHAR(30) NOT NULL UNIQUE,
        RequestingBranchId INT NOT NULL,
        SourceBranchId INT NULL,
        Status VARCHAR(20) NOT NULL
            CONSTRAINT DF_StockTransferRequests_Status DEFAULT 'REQUESTED',
        CreatedBy INT NOT NULL,
        ApprovedBy INT NULL,
        CreatedAt DATETIME2(0) NOT NULL
            CONSTRAINT DF_StockTransferRequests_CreatedAt DEFAULT SYSDATETIME(),
        DecidedAt DATETIME2(0) NULL,
        Note NVARCHAR(300) NULL,
        DecisionNote NVARCHAR(300) NULL,
        CONSTRAINT FK_StockTransferRequests_CreatedBy
            FOREIGN KEY (CreatedBy) REFERENCES auth.Users(UserId),
        CONSTRAINT FK_StockTransferRequests_ApprovedBy
            FOREIGN KEY (ApprovedBy) REFERENCES auth.Users(UserId),
        CONSTRAINT CK_StockTransferRequests_Branches
            CHECK (SourceBranchId IS NULL OR SourceBranchId <> RequestingBranchId),
        CONSTRAINT CK_StockTransferRequests_Status
            CHECK (Status IN ('REQUESTED', 'APPROVED', 'REJECTED', 'CANCELLED'))
    );
END;

IF OBJECT_ID(N'inventory.StockTransferRequestDetails', N'U') IS NULL
BEGIN
    CREATE TABLE inventory.StockTransferRequestDetails (
        RequestDetailId BIGINT IDENTITY(1,1) PRIMARY KEY,
        RequestId BIGINT NOT NULL,
        DrugId INT NOT NULL,
        PreferredLotId BIGINT NULL,
        RequestedQuantity DECIMAL(18,2) NOT NULL,
        ApprovedQuantity DECIMAL(18,2) NULL,
        CONSTRAINT FK_StockTransferRequestDetails_Request
            FOREIGN KEY (RequestId)
            REFERENCES inventory.StockTransferRequests(RequestId),
        CONSTRAINT FK_StockTransferRequestDetails_PreferredLot
            FOREIGN KEY (PreferredLotId) REFERENCES inventory.DrugLots(LotId),
        CONSTRAINT CK_StockTransferRequestDetails_Quantity
            CHECK (RequestedQuantity > 0
                AND (ApprovedQuantity IS NULL OR ApprovedQuantity > 0))
    );
END;

IF OBJECT_ID(N'inventory.StockAdjustments', N'U') IS NULL
BEGIN
    CREATE TABLE inventory.StockAdjustments (
        AdjustmentId BIGINT IDENTITY(1,1) PRIMARY KEY,
        AdjustmentCode VARCHAR(30) NOT NULL UNIQUE,
        BranchId INT NOT NULL,
        Status VARCHAR(20) NOT NULL
            CONSTRAINT DF_StockAdjustments_Status DEFAULT 'PENDING',
        Reason NVARCHAR(300) NOT NULL,
        Note NVARCHAR(300) NULL,
        CreatedBy INT NOT NULL,
        ApprovedBy INT NULL,
        CreatedAt DATETIME2(0) NOT NULL
            CONSTRAINT DF_StockAdjustments_CreatedAt DEFAULT SYSDATETIME(),
        ApprovedAt DATETIME2(0) NULL,
        CONSTRAINT FK_StockAdjustments_CreatedBy
            FOREIGN KEY (CreatedBy) REFERENCES auth.Users(UserId),
        CONSTRAINT FK_StockAdjustments_ApprovedBy
            FOREIGN KEY (ApprovedBy) REFERENCES auth.Users(UserId),
        CONSTRAINT CK_StockAdjustments_Status
            CHECK (Status IN ('PENDING', 'APPROVED', 'CANCELLED'))
    );
END;

IF OBJECT_ID(N'inventory.StockAdjustmentDetails', N'U') IS NULL
BEGIN
    CREATE TABLE inventory.StockAdjustmentDetails (
        AdjustmentDetailId BIGINT IDENTITY(1,1) PRIMARY KEY,
        AdjustmentId BIGINT NOT NULL,
        DrugId INT NOT NULL,
        LotId BIGINT NOT NULL,
        BeforeQuantity DECIMAL(18,2) NOT NULL,
        DeltaQuantity DECIMAL(18,2) NOT NULL,
        AfterQuantity DECIMAL(18,2) NOT NULL,
        Reason NVARCHAR(300) NULL,
        CONSTRAINT FK_StockAdjustmentDetails_Adjustment
            FOREIGN KEY (AdjustmentId)
            REFERENCES inventory.StockAdjustments(AdjustmentId),
        CONSTRAINT FK_StockAdjustmentDetails_Lot
            FOREIGN KEY (LotId) REFERENCES inventory.DrugLots(LotId),
        CONSTRAINT CK_StockAdjustmentDetails_Quantities
            CHECK (BeforeQuantity >= 0
                AND DeltaQuantity <> 0
                AND AfterQuantity >= 0
                AND AfterQuantity = BeforeQuantity + DeltaQuantity)
    );
END;

IF COL_LENGTH(N'inventory.StockTransferDetails', N'QuantityMissing') IS NULL
    ALTER TABLE inventory.StockTransferDetails
        ADD QuantityMissing DECIMAL(18,2) NOT NULL
            CONSTRAINT DF_StockTransferDetails_QuantityMissing DEFAULT 0;

IF COL_LENGTH(N'inventory.StockTransferDetails', N'QuantityDamaged') IS NULL
    ALTER TABLE inventory.StockTransferDetails
        ADD QuantityDamaged DECIMAL(18,2) NOT NULL
            CONSTRAINT DF_StockTransferDetails_QuantityDamaged DEFAULT 0;

IF COL_LENGTH(N'inventory.StockTransferDetails', N'DiscrepancyReason') IS NULL
    ALTER TABLE inventory.StockTransferDetails
        ADD DiscrepancyReason NVARCHAR(300) NULL;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = N'CK_StockTransferDetails_ReceiptDiscrepancy'
)
    ALTER TABLE inventory.StockTransferDetails
        ADD CONSTRAINT CK_StockTransferDetails_ReceiptDiscrepancy
        CHECK (
            QuantityReceived IS NULL
            OR (QuantityReceived + QuantityMissing + QuantityDamaged = QuantitySent
                AND QuantityReceived >= 0
                AND QuantityMissing >= 0
                AND QuantityDamaged >= 0)
        );
GO

IF COL_LENGTH(N'inventory.Stocktakes', N'CompletedBy') IS NULL
    ALTER TABLE inventory.Stocktakes ADD CompletedBy INT NULL;

IF COL_LENGTH(N'inventory.Stocktakes', N'Note') IS NULL
    ALTER TABLE inventory.Stocktakes ADD Note NVARCHAR(300) NULL;

IF NOT EXISTS (
    SELECT 1 FROM sys.foreign_keys
    WHERE name = N'FK_Stocktakes_CompletedBy'
)
    ALTER TABLE inventory.Stocktakes
        ADD CONSTRAINT FK_Stocktakes_CompletedBy
        FOREIGN KEY (CompletedBy) REFERENCES auth.Users(UserId);

IF COL_LENGTH(N'inventory.StocktakeDetails', N'Reason') IS NULL
    ALTER TABLE inventory.StocktakeDetails ADD Reason NVARCHAR(300) NULL;

IF COL_LENGTH(N'inventory.Disposals', N'Note') IS NULL
    ALTER TABLE inventory.Disposals ADD Note NVARCHAR(300) NULL;

IF COL_LENGTH(N'inventory.DisposalDetails', N'BeforeQuantity') IS NULL
    ALTER TABLE inventory.DisposalDetails ADD BeforeQuantity DECIMAL(18,2) NULL;

IF COL_LENGTH(N'inventory.DisposalDetails', N'AfterQuantity') IS NULL
    ALTER TABLE inventory.DisposalDetails ADD AfterQuantity DECIMAL(18,2) NULL;

IF COL_LENGTH(N'inventory.DisposalDetails', N'LineReason') IS NULL
    ALTER TABLE inventory.DisposalDetails ADD LineReason NVARCHAR(300) NULL;

IF COL_LENGTH(N'inventory.DisposalDetails', N'Note') IS NULL
    ALTER TABLE inventory.DisposalDetails ADD Note NVARCHAR(300) NULL;

IF EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = N'CK_StockLedger_Type'
      AND parent_object_id = OBJECT_ID(N'inventory.StockLedger')
)
    ALTER TABLE inventory.StockLedger DROP CONSTRAINT CK_StockLedger_Type;

ALTER TABLE inventory.StockLedger
    ADD CONSTRAINT CK_StockLedger_Type
    CHECK (TransactionType IN (
        'PURCHASE_IN', 'SALE_OUT', 'SALE_RETURN', 'SUPPLIER_RETURN',
        'TRANSFER_OUT', 'TRANSFER_IN', 'STOCKTAKE', 'DISPOSAL', 'ADJUSTMENT'
    ));

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_StockTransferRequests_Branch_Status_Created'
      AND object_id = OBJECT_ID(N'inventory.StockTransferRequests')
)
    CREATE INDEX IX_StockTransferRequests_Branch_Status_Created
        ON inventory.StockTransferRequests(RequestingBranchId, Status, CreatedAt);

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_StockAdjustments_Branch_Status_Created'
      AND object_id = OBJECT_ID(N'inventory.StockAdjustments')
)
    CREATE INDEX IX_StockAdjustments_Branch_Status_Created
        ON inventory.StockAdjustments(BranchId, Status, CreatedAt);
GO