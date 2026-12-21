-- Missing tables for Inventory Service BE-32, BE-33, BE-34, BE-35
-- Run this script after connecting to PharmacyManagementSOA database

-- BE-34: Stock Adjustments (Điều chỉnh tồn kho)
IF OBJECT_ID(N'inventory.StockAdjustments', N'U') IS NULL
BEGIN
CREATE TABLE inventory.StockAdjustments (
    AdjustmentId BIGINT IDENTITY(1,1) PRIMARY KEY,
    AdjustmentCode VARCHAR(30) NOT NULL UNIQUE,
    BranchId INT NOT NULL,
    CreatedBy INT NOT NULL,
    ApprovedBy INT NULL,
    AdjustmentDate DATETIME2(0) NOT NULL CONSTRAINT DF_StockAdjustments_Date DEFAULT SYSDATETIME(),
    Status VARCHAR(20) NOT NULL CONSTRAINT DF_StockAdjustments_Status DEFAULT 'DRAFT',
    Reason NVARCHAR(500) NULL,
    Note NVARCHAR(500) NULL,
    CONSTRAINT FK_StockAdjustments_CreatedBy FOREIGN KEY (CreatedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT FK_StockAdjustments_ApprovedBy FOREIGN KEY (ApprovedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT CK_StockAdjustments_Status CHECK (Status IN ('DRAFT','APPROVED','CANCELLED'))
);
END;
GO

IF OBJECT_ID(N'inventory.StockAdjustmentDetails', N'U') IS NULL
BEGIN
CREATE TABLE inventory.StockAdjustmentDetails (
    AdjustmentDetailId BIGINT IDENTITY(1,1) PRIMARY KEY,
    AdjustmentId BIGINT NOT NULL,
    LotId BIGINT NOT NULL,
    OldQuantity DECIMAL(18,2) NOT NULL,
    NewQuantity DECIMAL(18,2) NOT NULL,
    DeltaQuantity AS (NewQuantity - OldQuantity) PERSISTED,
    Reason NVARCHAR(500) NULL,
    CONSTRAINT FK_StockAdjustmentDetails_Adjustment FOREIGN KEY (AdjustmentId) REFERENCES inventory.StockAdjustments(AdjustmentId),
    CONSTRAINT FK_StockAdjustmentDetails_Lot FOREIGN KEY (LotId) REFERENCES inventory.DrugLots(LotId),
    CONSTRAINT CK_StockAdjustmentDetails_Quantities CHECK (OldQuantity >= 0 AND NewQuantity >= 0)
);
END;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'inventory.StockAdjustments') AND name = N'IX_StockAdjustments_Branch_Date')
BEGIN
CREATE INDEX IX_StockAdjustments_Branch_Date ON inventory.StockAdjustments(BranchId, AdjustmentDate DESC);
END;
GO

-- BE-35: Low Stock Alerts (Cảnh báo tồn tối thiểu)
IF OBJECT_ID(N'inventory.LowStockAlerts', N'U') IS NULL
BEGIN
CREATE TABLE inventory.LowStockAlerts (
    AlertId BIGINT IDENTITY(1,1) PRIMARY KEY,
    AlertCode VARCHAR(30) NOT NULL UNIQUE,
    BranchId INT NOT NULL,
    DrugId INT NOT NULL,
    DrugName NVARCHAR(200) NOT NULL,
    LotId BIGINT NOT NULL,
    LotNumber VARCHAR(60) NOT NULL,
    CurrentQuantity DECIMAL(18,2) NOT NULL,
    MinThreshold DECIMAL(18,2) NOT NULL,
    Severity VARCHAR(20) NOT NULL,
    Status VARCHAR(20) NOT NULL,
    Note NVARCHAR(300) NULL,
    ResolvedBy INT NULL,
    DetectedAt DATETIME2(0) NOT NULL CONSTRAINT DF_LowStockAlerts_Detected DEFAULT SYSDATETIME(),
    UpdatedAt DATETIME2(0) NOT NULL CONSTRAINT DF_LowStockAlerts_Updated DEFAULT SYSDATETIME(),
    ResolvedAt DATETIME2(0) NULL,
    CONSTRAINT FK_LowStockAlerts_Branch FOREIGN KEY (BranchId) REFERENCES catalog.Branches(BranchId),
    CONSTRAINT FK_LowStockAlerts_Drug FOREIGN KEY (DrugId) REFERENCES catalog.Drugs(DrugId),
    CONSTRAINT FK_LowStockAlerts_Lot FOREIGN KEY (LotId) REFERENCES inventory.DrugLots(LotId),
    CONSTRAINT FK_LowStockAlerts_ResolvedBy FOREIGN KEY (ResolvedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT CK_LowStockAlerts_Quantity CHECK (CurrentQuantity >= 0 AND MinThreshold >= 0),
    CONSTRAINT CK_LowStockAlerts_Status CHECK (Status IN ('OPEN','RESOLVED','IGNORED')),
    CONSTRAINT CK_LowStockAlerts_Severity CHECK (Severity IN ('HET_HANG','KHAN_CAP','DUOI_NGUONG'))
);
END;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'inventory.LowStockAlerts') AND name = N'UX_LowStockAlerts_Open_Branch_Lot')
BEGIN
CREATE UNIQUE INDEX UX_LowStockAlerts_Open_Branch_Lot
    ON inventory.LowStockAlerts(BranchId, LotId)
    WHERE Status = 'OPEN';
END;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'inventory.LowStockAlerts') AND name = N'IX_LowStockAlerts_Branch_Status')
BEGIN
CREATE INDEX IX_LowStockAlerts_Branch_Status ON inventory.LowStockAlerts(BranchId, Status, Severity);
END;
GO

IF NOT EXISTS (SELECT 1 FROM sys.sequences WHERE object_id = OBJECT_ID(N'inventory.LowStockAlertSequence'))
BEGIN
CREATE SEQUENCE inventory.LowStockAlertSequence AS BIGINT START WITH 1 INCREMENT BY 1;
END;
GO

-- Index for Stocktakes (already exists but add missing indices if needed)
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'inventory.Stocktakes') AND name = N'IX_Stocktakes_Branch_Status')
BEGIN
CREATE INDEX IX_Stocktakes_Branch_Status ON inventory.Stocktakes(BranchId, Status, StartedAt DESC);
END;
GO

PRINT 'Missing Inventory tables created successfully';
GO
