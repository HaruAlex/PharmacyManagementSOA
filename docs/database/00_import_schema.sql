/* PHARMACY MANAGEMENT SOA - SQL SERVER / T-SQL IMPORT SCHEMA
   Script hợp nhất schema nền và các migration đã được rà soát.
   Tạo/cập nhật cấu trúc database; không khôi phục dữ liệu nghiệp vụ đã mất.
   Có thể chạy lại: không DROP bảng/index hay xóa dữ liệu; chỉ tạo object còn thiếu,
   thêm cột, thay thế constraint đã nêu và thực hiện chuyển đổi dữ liệu trong migration.
   Hãy sao lưu trước khi chạy trên database đang sử dụng.
   Chạy trong SSMS hoặc sqlcmd; script sử dụng batch GO.
*/
SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET QUOTED_IDENTIFIER ON;
SET NUMERIC_ROUNDABORT OFF;
GO

/* =========================================================
   PHARMACY MANAGEMENT SOA - SQL SERVER
   01_create_tables.sql
   Database: PharmacyManagementSOA
   Logical ownership: auth, catalog, purchase, inventory, sales
   Note: A single SQL Server database is used for the student
   project; each service owns its schema and tables.
   ========================================================= */

IF DB_ID(N'PharmacyManagementSOA') IS NULL
    CREATE DATABASE PharmacyManagementSOA;
GO
USE PharmacyManagementSOA;
GO

IF NOT EXISTS (SELECT 1 FROM sys.schemas WHERE name = N'auth') EXEC(N'CREATE SCHEMA auth');
IF NOT EXISTS (SELECT 1 FROM sys.schemas WHERE name = N'catalog') EXEC(N'CREATE SCHEMA catalog');
IF NOT EXISTS (SELECT 1 FROM sys.schemas WHERE name = N'purchase') EXEC(N'CREATE SCHEMA purchase');
IF NOT EXISTS (SELECT 1 FROM sys.schemas WHERE name = N'inventory') EXEC(N'CREATE SCHEMA inventory');
IF NOT EXISTS (SELECT 1 FROM sys.schemas WHERE name = N'sales') EXEC(N'CREATE SCHEMA sales');
GO

/* ============================== AUTH SERVICE ============================== */

IF OBJECT_ID(N'auth.Roles', N'U') IS NULL
BEGIN
CREATE TABLE auth.Roles (
    RoleId INT IDENTITY(1,1) PRIMARY KEY,
    RoleCode VARCHAR(20) NOT NULL UNIQUE,
    RoleName NVARCHAR(100) NOT NULL,
    IsActive BIT NOT NULL CONSTRAINT DF_Roles_IsActive DEFAULT 1
);
END;
GO

IF OBJECT_ID(N'auth.Permissions', N'U') IS NULL
BEGIN
CREATE TABLE auth.Permissions (
    PermissionId INT IDENTITY(1,1) PRIMARY KEY,
    PermissionCode VARCHAR(60) NOT NULL UNIQUE,
    PermissionName NVARCHAR(150) NOT NULL
);
END;
GO

IF OBJECT_ID(N'auth.RolePermissions', N'U') IS NULL
BEGIN
CREATE TABLE auth.RolePermissions (
    RoleId INT NOT NULL,
    PermissionId INT NOT NULL,
    CONSTRAINT PK_RolePermissions PRIMARY KEY (RoleId, PermissionId),
    CONSTRAINT FK_RolePermissions_Roles FOREIGN KEY (RoleId) REFERENCES auth.Roles(RoleId),
    CONSTRAINT FK_RolePermissions_Permissions FOREIGN KEY (PermissionId) REFERENCES auth.Permissions(PermissionId)
);
END;
GO

IF OBJECT_ID(N'auth.Users', N'U') IS NULL
BEGIN
CREATE TABLE auth.Users (
    UserId INT IDENTITY(1,1) PRIMARY KEY,
    RoleId INT NOT NULL,
    Username VARCHAR(50) NOT NULL UNIQUE,
    PasswordHash VARCHAR(255) NOT NULL,
    FullName NVARCHAR(150) NOT NULL,
    Phone VARCHAR(20) NULL,
    Email VARCHAR(150) NULL,
    IsLocked BIT NOT NULL CONSTRAINT DF_Users_IsLocked DEFAULT 0,
    FailedLoginCount INT NOT NULL CONSTRAINT DF_Users_FailedLogin DEFAULT 0,
    IsActive BIT NOT NULL CONSTRAINT DF_Users_IsActive DEFAULT 1,
    CreatedAt DATETIME2(0) NOT NULL CONSTRAINT DF_Users_CreatedAt DEFAULT SYSDATETIME(),
    UpdatedAt DATETIME2(0) NULL,
    CONSTRAINT FK_Users_Roles FOREIGN KEY (RoleId) REFERENCES auth.Roles(RoleId),
    CONSTRAINT CK_Users_FailedLogin CHECK (FailedLoginCount >= 0)
);
END;
GO

IF OBJECT_ID(N'auth.UserBranches', N'U') IS NULL
BEGIN
CREATE TABLE auth.UserBranches (
    UserId INT NOT NULL,
    BranchId INT NOT NULL,
    CONSTRAINT PK_UserBranches PRIMARY KEY (UserId, BranchId),
    CONSTRAINT FK_UserBranches_Users FOREIGN KEY (UserId) REFERENCES auth.Users(UserId)
    /* BranchId is resolved by Catalog Service through API; no cross-service FK. */
);
END;
GO

IF OBJECT_ID(N'auth.RefreshTokens', N'U') IS NULL
BEGIN
CREATE TABLE auth.RefreshTokens (
    RefreshTokenId BIGINT IDENTITY(1,1) PRIMARY KEY,
    UserId INT NOT NULL,
    TokenHash VARCHAR(255) NOT NULL UNIQUE,
    ExpiresAt DATETIME2(0) NOT NULL,
    RevokedAt DATETIME2(0) NULL,
    CreatedAt DATETIME2(0) NOT NULL CONSTRAINT DF_RefreshTokens_CreatedAt DEFAULT SYSDATETIME(),
    CONSTRAINT FK_RefreshTokens_Users FOREIGN KEY (UserId) REFERENCES auth.Users(UserId)
);
END;
GO

IF OBJECT_ID(N'auth.AuditLogs', N'U') IS NULL
BEGIN
CREATE TABLE auth.AuditLogs (
    AuditLogId BIGINT IDENTITY(1,1) PRIMARY KEY,
    UserId INT NULL,
    BranchId INT NULL,
    ActionCode VARCHAR(80) NOT NULL,
    EntityName VARCHAR(80) NULL,
    EntityId BIGINT NULL,
    Details NVARCHAR(1000) NULL,
    CreatedAt DATETIME2(0) NOT NULL CONSTRAINT DF_AuditLogs_CreatedAt DEFAULT SYSDATETIME(),
    CONSTRAINT FK_AuditLogs_Users FOREIGN KEY (UserId) REFERENCES auth.Users(UserId)
);
END;
GO

/* ============================= CATALOG SERVICE ============================ */

IF OBJECT_ID(N'catalog.Branches', N'U') IS NULL
BEGIN
CREATE TABLE catalog.Branches (
    BranchId INT IDENTITY(1,1) PRIMARY KEY,
    BranchCode VARCHAR(20) NOT NULL UNIQUE,
    BranchName NVARCHAR(150) NOT NULL,
    Address NVARCHAR(250) NULL,
    Phone VARCHAR(20) NULL,
    BranchType VARCHAR(20) NOT NULL, -- CENTRAL_WAREHOUSE / PHARMACY
    IsActive BIT NOT NULL CONSTRAINT DF_Branches_IsActive DEFAULT 1,
    CreatedAt DATETIME2(0) NOT NULL CONSTRAINT DF_Branches_CreatedAt DEFAULT SYSDATETIME(),
    CONSTRAINT CK_Branches_Type CHECK (BranchType IN ('CENTRAL_WAREHOUSE','PHARMACY'))
);
END;
GO

IF OBJECT_ID(N'catalog.DrugGroups', N'U') IS NULL
BEGIN
CREATE TABLE catalog.DrugGroups (
    DrugGroupId INT IDENTITY(1,1) PRIMARY KEY,
    GroupName NVARCHAR(120) NOT NULL UNIQUE,
    Description NVARCHAR(300) NULL,
    IsActive BIT NOT NULL CONSTRAINT DF_DrugGroups_IsActive DEFAULT 1
);
END;
GO

IF OBJECT_ID(N'catalog.Manufacturers', N'U') IS NULL
BEGIN
CREATE TABLE catalog.Manufacturers (
    ManufacturerId INT IDENTITY(1,1) PRIMARY KEY,
    ManufacturerName NVARCHAR(150) NOT NULL UNIQUE,
    Country NVARCHAR(80) NULL,
    IsActive BIT NOT NULL CONSTRAINT DF_Manufacturers_IsActive DEFAULT 1
);
END;
GO

IF OBJECT_ID(N'catalog.Units', N'U') IS NULL
BEGIN
CREATE TABLE catalog.Units (
    UnitId INT IDENTITY(1,1) PRIMARY KEY,
    UnitName NVARCHAR(50) NOT NULL UNIQUE,
    UnitCode VARCHAR(20) NOT NULL UNIQUE
);
END;
GO

IF OBJECT_ID(N'catalog.Drugs', N'U') IS NULL
BEGIN
CREATE TABLE catalog.Drugs (
    DrugId INT IDENTITY(1,1) PRIMARY KEY,
    DrugCode VARCHAR(30) NOT NULL UNIQUE,
    Barcode VARCHAR(50) NULL,
    DrugName NVARCHAR(200) NOT NULL,
    ActiveIngredient NVARCHAR(200) NULL,
    DrugGroupId INT NOT NULL,
    ManufacturerId INT NOT NULL,
    BaseUnitId INT NOT NULL,
    PrescriptionRequired BIT NOT NULL CONSTRAINT DF_Drugs_Prescription DEFAULT 0,
    ControlledDrug BIT NOT NULL CONSTRAINT DF_Drugs_Controlled DEFAULT 0,
    RegistrationNumber VARCHAR(60) NULL,
    Description NVARCHAR(500) NULL,
    ImageUrl NVARCHAR(2048) NULL,
    IsActive BIT NOT NULL CONSTRAINT DF_Drugs_IsActive DEFAULT 1,
    CreatedAt DATETIME2(0) NOT NULL CONSTRAINT DF_Drugs_CreatedAt DEFAULT SYSDATETIME(),
    CONSTRAINT FK_Drugs_Groups FOREIGN KEY (DrugGroupId) REFERENCES catalog.DrugGroups(DrugGroupId),
    CONSTRAINT FK_Drugs_Manufacturers FOREIGN KEY (ManufacturerId) REFERENCES catalog.Manufacturers(ManufacturerId),
    CONSTRAINT FK_Drugs_BaseUnits FOREIGN KEY (BaseUnitId) REFERENCES catalog.Units(UnitId)
);
END;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'catalog.Drugs') AND name = N'UX_Drugs_Barcode')
BEGIN
CREATE UNIQUE INDEX UX_Drugs_Barcode ON catalog.Drugs(Barcode) WHERE Barcode IS NOT NULL;
END;
GO

IF OBJECT_ID(N'catalog.DrugUnitConversions', N'U') IS NULL
BEGIN
CREATE TABLE catalog.DrugUnitConversions (
    ConversionId INT IDENTITY(1,1) PRIMARY KEY,
    DrugId INT NOT NULL,
    UnitId INT NOT NULL,
    ConversionToBase DECIMAL(18,4) NOT NULL,
    IsSaleUnit BIT NOT NULL CONSTRAINT DF_Conversions_IsSaleUnit DEFAULT 1,
    CONSTRAINT FK_Conversions_Drugs FOREIGN KEY (DrugId) REFERENCES catalog.Drugs(DrugId),
    CONSTRAINT FK_Conversions_Units FOREIGN KEY (UnitId) REFERENCES catalog.Units(UnitId),
    CONSTRAINT UQ_Conversions_Drug_Unit UNIQUE (DrugId, UnitId),
    CONSTRAINT CK_Conversions_Factor CHECK (ConversionToBase > 0)
);
END;
GO

IF OBJECT_ID(N'catalog.Suppliers', N'U') IS NULL
BEGIN
CREATE TABLE catalog.Suppliers (
    SupplierId INT IDENTITY(1,1) PRIMARY KEY,
    SupplierCode VARCHAR(30) NOT NULL UNIQUE,
    SupplierName NVARCHAR(180) NOT NULL,
    Phone VARCHAR(20) NULL,
    Email VARCHAR(150) NULL,
    Address NVARCHAR(250) NULL,
    TaxCode VARCHAR(30) NULL,
    IsActive BIT NOT NULL CONSTRAINT DF_Suppliers_IsActive DEFAULT 1
);
END;
GO

IF OBJECT_ID(N'catalog.Customers', N'U') IS NULL
BEGIN
CREATE TABLE catalog.Customers (
    CustomerId INT IDENTITY(1,1) PRIMARY KEY,
    CustomerCode VARCHAR(30) NOT NULL UNIQUE,
    CustomerName NVARCHAR(150) NOT NULL,
    Phone VARCHAR(20) NULL,
    Email VARCHAR(150) NULL,
    LoyaltyPoints INT NOT NULL CONSTRAINT DF_Customers_Points DEFAULT 0,
    CreatedAt DATETIME2(0) NOT NULL CONSTRAINT DF_Customers_CreatedAt DEFAULT SYSDATETIME(),
    CONSTRAINT CK_Customers_Points CHECK (LoyaltyPoints >= 0)
);
END;
GO

IF OBJECT_ID(N'catalog.BranchDrugSettings', N'U') IS NULL
BEGIN
CREATE TABLE catalog.BranchDrugSettings (
    BranchId INT NOT NULL,
    DrugId INT NOT NULL,
    MinimumStock DECIMAL(18,2) NOT NULL CONSTRAINT DF_BranchDrug_Min DEFAULT 0,
    SalePrice DECIMAL(18,2) NOT NULL,
    IsAvailable BIT NOT NULL CONSTRAINT DF_BranchDrug_Available DEFAULT 1,
    CONSTRAINT PK_BranchDrugSettings PRIMARY KEY (BranchId, DrugId),
    CONSTRAINT FK_BranchDrug_Drugs FOREIGN KEY (DrugId) REFERENCES catalog.Drugs(DrugId),
    CONSTRAINT CK_BranchDrug_Min CHECK (MinimumStock >= 0),
    CONSTRAINT CK_BranchDrug_Price CHECK (SalePrice >= 0)
    /* BranchId belongs to Catalog itself; checked by service/application. */
);
END;
GO

/* ============================ PURCHASE SERVICE ============================ */

IF OBJECT_ID(N'purchase.PurchaseOrders', N'U') IS NULL
BEGIN
CREATE TABLE purchase.PurchaseOrders (
    PurchaseOrderId BIGINT IDENTITY(1,1) PRIMARY KEY,
    OrderCode VARCHAR(30) NOT NULL UNIQUE,
    SupplierId INT NOT NULL,
    BranchId INT NOT NULL,
    CreatedBy INT NOT NULL,
    OrderDate DATETIME2(0) NOT NULL CONSTRAINT DF_PurchaseOrders_Date DEFAULT SYSDATETIME(),
    Status VARCHAR(20) NOT NULL CONSTRAINT DF_PurchaseOrders_Status DEFAULT 'DRAFT',
    Note NVARCHAR(500) NULL,
    CONSTRAINT FK_PurchaseOrders_Users FOREIGN KEY (CreatedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT CK_PurchaseOrders_Status CHECK (Status IN ('DRAFT','SUBMITTED','APPROVED','CANCELLED'))
);
END;
GO

IF OBJECT_ID(N'purchase.PurchaseOrderDetails', N'U') IS NULL
BEGIN
CREATE TABLE purchase.PurchaseOrderDetails (
    PurchaseOrderDetailId BIGINT IDENTITY(1,1) PRIMARY KEY,
    PurchaseOrderId BIGINT NOT NULL,
    DrugId INT NOT NULL,
    QuantityBase DECIMAL(18,2) NOT NULL,
    ExpectedUnitCost DECIMAL(18,2) NOT NULL,
    CONSTRAINT FK_POD_Order FOREIGN KEY (PurchaseOrderId) REFERENCES purchase.PurchaseOrders(PurchaseOrderId),
    CONSTRAINT CK_POD_Quantity CHECK (QuantityBase > 0),
    CONSTRAINT CK_POD_Cost CHECK (ExpectedUnitCost >= 0)
);
END;
GO

IF OBJECT_ID(N'purchase.PurchaseReceipts', N'U') IS NULL
BEGIN
CREATE TABLE purchase.PurchaseReceipts (
    PurchaseReceiptId BIGINT IDENTITY(1,1) PRIMARY KEY,
    ReceiptCode VARCHAR(30) NOT NULL UNIQUE,
    PurchaseOrderId BIGINT NULL,
    SupplierId INT NOT NULL,
    BranchId INT NOT NULL,
    CreatedBy INT NOT NULL,
    ApprovedBy INT NULL,
    ReceiptDate DATETIME2(0) NOT NULL CONSTRAINT DF_PurchaseReceipts_Date DEFAULT SYSDATETIME(),
    Status VARCHAR(20) NOT NULL CONSTRAINT DF_PurchaseReceipts_Status DEFAULT 'DRAFT',
    TotalAmount DECIMAL(18,2) NOT NULL CONSTRAINT DF_PurchaseReceipts_Total DEFAULT 0,
    Note NVARCHAR(500) NULL,
    CONSTRAINT FK_Receipts_Order FOREIGN KEY (PurchaseOrderId) REFERENCES purchase.PurchaseOrders(PurchaseOrderId),
    CONSTRAINT FK_Receipts_CreatedBy FOREIGN KEY (CreatedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT FK_Receipts_ApprovedBy FOREIGN KEY (ApprovedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT CK_Receipts_Status CHECK (Status IN ('DRAFT','SUBMITTED','APPROVED','CANCELLED')),
    CONSTRAINT CK_Receipts_Total CHECK (TotalAmount >= 0)
);
END;
GO

IF OBJECT_ID(N'purchase.PurchaseReceiptDetails', N'U') IS NULL
BEGIN
CREATE TABLE purchase.PurchaseReceiptDetails (
    PurchaseReceiptDetailId BIGINT IDENTITY(1,1) PRIMARY KEY,
    PurchaseReceiptId BIGINT NOT NULL,
    DrugId INT NOT NULL,
    LotNumber VARCHAR(60) NOT NULL,
    ExpiryDate DATE NOT NULL,
    ManufactureDate DATE NULL,
    QuantityBase DECIMAL(18,2) NOT NULL,
    UnitCostBase DECIMAL(18,2) NOT NULL,
    CONSTRAINT FK_PRD_Receipt FOREIGN KEY (PurchaseReceiptId) REFERENCES purchase.PurchaseReceipts(PurchaseReceiptId),
    CONSTRAINT CK_PRD_Quantity CHECK (QuantityBase > 0),
    CONSTRAINT CK_PRD_Cost CHECK (UnitCostBase >= 0),
    CONSTRAINT CK_PRD_Expiry CHECK (ManufactureDate IS NULL OR ExpiryDate > ManufactureDate)
);
END;
GO

IF OBJECT_ID(N'purchase.SupplierReturns', N'U') IS NULL
BEGIN
CREATE TABLE purchase.SupplierReturns (
    SupplierReturnId BIGINT IDENTITY(1,1) PRIMARY KEY,
    ReturnCode VARCHAR(30) NOT NULL UNIQUE,
    SupplierId INT NOT NULL,
    BranchId INT NOT NULL,
    CreatedBy INT NOT NULL,
    ReturnDate DATETIME2(0) NOT NULL CONSTRAINT DF_SupplierReturns_Date DEFAULT SYSDATETIME(),
    Status VARCHAR(20) NOT NULL CONSTRAINT DF_SupplierReturns_Status DEFAULT 'DRAFT',
    Reason NVARCHAR(300) NULL,
    CONSTRAINT FK_SupplierReturns_Users FOREIGN KEY (CreatedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT CK_SupplierReturns_Status CHECK (Status IN ('DRAFT','APPROVED','SHIPPED','COMPLETED','CANCELLED'))
);
END;
GO

IF OBJECT_ID(N'purchase.SupplierReturnDetails', N'U') IS NULL
BEGIN
CREATE TABLE purchase.SupplierReturnDetails (
    SupplierReturnDetailId BIGINT IDENTITY(1,1) PRIMARY KEY,
    SupplierReturnId BIGINT NOT NULL,
    LotId BIGINT NOT NULL,
    QuantityBase DECIMAL(18,2) NOT NULL,
    UnitCostBase DECIMAL(18,2) NOT NULL,
    CONSTRAINT FK_SupplierReturnDetails_Return FOREIGN KEY (SupplierReturnId) REFERENCES purchase.SupplierReturns(SupplierReturnId),
    CONSTRAINT CK_SupplierReturnDetails_Qty CHECK (QuantityBase > 0),
    CONSTRAINT CK_SupplierReturnDetails_Cost CHECK (UnitCostBase >= 0)
);
END;
GO

IF OBJECT_ID(N'purchase.SupplierPayments', N'U') IS NULL
BEGIN
CREATE TABLE purchase.SupplierPayments (
    SupplierPaymentId BIGINT IDENTITY(1,1) PRIMARY KEY,
    PaymentCode VARCHAR(30) NOT NULL UNIQUE,
    SupplierId INT NOT NULL,
    BranchId INT NULL,
    PaidBy INT NOT NULL,
    PaymentDate DATETIME2(0) NOT NULL CONSTRAINT DF_SupplierPayments_Date DEFAULT SYSDATETIME(),
    Amount DECIMAL(18,2) NOT NULL,
    PaymentMethod VARCHAR(20) NOT NULL,
    Status VARCHAR(20) NOT NULL CONSTRAINT DF_SupplierPayments_Status DEFAULT 'DRAFT',
    Note NVARCHAR(300) NULL,
    CONSTRAINT FK_SupplierPayments_Users FOREIGN KEY (PaidBy) REFERENCES auth.Users(UserId),
    CONSTRAINT CK_SupplierPayments_Amount CHECK (Amount > 0),
    CONSTRAINT CK_SupplierPayments_Method CHECK (PaymentMethod IN ('CASH','BANK_TRANSFER')),
    CONSTRAINT CK_SupplierPayments_Status CHECK (Status IN ('DRAFT','APPROVED','PAID','CANCELLED'))
);
END;
GO

/* ============================ INVENTORY SERVICE ============================ */

IF OBJECT_ID(N'inventory.DrugLots', N'U') IS NULL
BEGIN
CREATE TABLE inventory.DrugLots (
    LotId BIGINT IDENTITY(1,1) PRIMARY KEY,
    BranchId INT NOT NULL,
    DrugId INT NOT NULL,
    PurchaseReceiptDetailId BIGINT NULL,
    LotNumber VARCHAR(60) NOT NULL,
    ManufactureDate DATE NULL,
    ExpiryDate DATE NOT NULL,
    UnitCostBase DECIMAL(18,2) NOT NULL,
    ReceivedAt DATETIME2(0) NOT NULL CONSTRAINT DF_DrugLots_ReceivedAt DEFAULT SYSDATETIME(),
    IsBlocked BIT NOT NULL CONSTRAINT DF_DrugLots_Blocked DEFAULT 0,
    CONSTRAINT FK_DrugLots_ReceiptDetail FOREIGN KEY (PurchaseReceiptDetailId) REFERENCES purchase.PurchaseReceiptDetails(PurchaseReceiptDetailId),
    CONSTRAINT UQ_DrugLots_Branch_Drug_Lot UNIQUE (BranchId, DrugId, LotNumber),
    CONSTRAINT CK_DrugLots_Cost CHECK (UnitCostBase >= 0),
    CONSTRAINT CK_DrugLots_Expiry CHECK (ManufactureDate IS NULL OR ExpiryDate > ManufactureDate)
);
END;
GO

IF OBJECT_ID(N'inventory.ExpiryAlertSettings', N'U') IS NULL
BEGIN
CREATE TABLE inventory.ExpiryAlertSettings (
    BranchId INT NOT NULL,
    LotId BIGINT NOT NULL,
    WarningDays INT NOT NULL,
    UpdatedBy INT NOT NULL,
    UpdatedAt DATETIME2(0) NOT NULL CONSTRAINT DF_ExpiryAlertSettings_Updated DEFAULT SYSDATETIME(),
    CONSTRAINT PK_ExpiryAlertSettings PRIMARY KEY (BranchId, LotId),
    CONSTRAINT FK_ExpiryAlertSettings_Branch FOREIGN KEY (BranchId) REFERENCES catalog.Branches(BranchId),
    CONSTRAINT FK_ExpiryAlertSettings_Lot FOREIGN KEY (LotId) REFERENCES inventory.DrugLots(LotId),
    CONSTRAINT FK_ExpiryAlertSettings_User FOREIGN KEY (UpdatedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT CK_ExpiryAlertSettings_WarningDays CHECK (WarningDays > 0)
);
END;
GO

IF OBJECT_ID(N'inventory.StockByLot', N'U') IS NULL
BEGIN
CREATE TABLE inventory.StockByLot (
    LotId BIGINT PRIMARY KEY,
    QuantityBase DECIMAL(18,2) NOT NULL CONSTRAINT DF_StockByLot_Qty DEFAULT 0,
    UpdatedAt DATETIME2(0) NOT NULL CONSTRAINT DF_StockByLot_Updated DEFAULT SYSDATETIME(),
    CONSTRAINT FK_StockByLot_Lots FOREIGN KEY (LotId) REFERENCES inventory.DrugLots(LotId),
    CONSTRAINT CK_StockByLot_Qty CHECK (QuantityBase >= 0)
);
END;
GO

IF OBJECT_ID(N'inventory.StockLedger', N'U') IS NULL
BEGIN
CREATE TABLE inventory.StockLedger (
    StockLedgerId BIGINT IDENTITY(1,1) PRIMARY KEY,
    BranchId INT NOT NULL,
    DrugId INT NOT NULL,
    LotId BIGINT NOT NULL,
    TransactionType VARCHAR(25) NOT NULL,
    ReferenceType VARCHAR(25) NOT NULL,
    ReferenceId BIGINT NOT NULL,
    QuantityChange DECIMAL(18,2) NOT NULL,
    UnitCostBase DECIMAL(18,2) NULL,
    CreatedBy INT NULL,
    CreatedAt DATETIME2(0) NOT NULL CONSTRAINT DF_StockLedger_Created DEFAULT SYSDATETIME(),
    Note NVARCHAR(300) NULL,
    CONSTRAINT FK_StockLedger_Lots FOREIGN KEY (LotId) REFERENCES inventory.DrugLots(LotId),
    CONSTRAINT FK_StockLedger_Users FOREIGN KEY (CreatedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT CK_StockLedger_Type CHECK (TransactionType IN ('PURCHASE_IN','SALE_OUT','SALE_RETURN','SUPPLIER_RETURN','TRANSFER_OUT','TRANSFER_IN','STOCKTAKE','DISPOSAL')),
    CONSTRAINT CK_StockLedger_Quantity CHECK (QuantityChange <> 0)
);
END;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'inventory.StockLedger') AND name = N'IX_StockLedger_Branch_Drug_Date')
BEGIN
CREATE INDEX IX_StockLedger_Branch_Drug_Date ON inventory.StockLedger(BranchId, DrugId, CreatedAt);
END;
GO

IF OBJECT_ID(N'inventory.StockTransfers', N'U') IS NULL
BEGIN
CREATE TABLE inventory.StockTransfers (
    TransferId BIGINT IDENTITY(1,1) PRIMARY KEY,
    TransferCode VARCHAR(30) NOT NULL UNIQUE,
    FromBranchId INT NOT NULL,
    ToBranchId INT NOT NULL,
    CreatedBy INT NOT NULL,
    ApprovedBy INT NULL,
    SentAt DATETIME2(0) NULL,
    ReceivedAt DATETIME2(0) NULL,
    Status VARCHAR(20) NOT NULL CONSTRAINT DF_StockTransfers_Status DEFAULT 'DRAFT',
    Note NVARCHAR(300) NULL,
    CONSTRAINT FK_StockTransfers_CreatedBy FOREIGN KEY (CreatedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT FK_StockTransfers_ApprovedBy FOREIGN KEY (ApprovedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT CK_StockTransfers_Branches CHECK (FromBranchId <> ToBranchId),
    CONSTRAINT CK_StockTransfers_Status CHECK (Status IN ('DRAFT','APPROVED','IN_TRANSIT','RECEIVED','CANCELLED'))
);
END;
GO

IF OBJECT_ID(N'inventory.StockTransferDetails', N'U') IS NULL
BEGIN
CREATE TABLE inventory.StockTransferDetails (
    TransferDetailId BIGINT IDENTITY(1,1) PRIMARY KEY,
    TransferId BIGINT NOT NULL,
    FromLotId BIGINT NOT NULL,
    QuantitySent DECIMAL(18,2) NOT NULL,
    QuantityReceived DECIMAL(18,2) NULL,
    QuantityMissing DECIMAL(18,2) NULL,
    QuantityDamaged DECIMAL(18,2) NULL,
    DiscrepancyReason NVARCHAR(300) NULL,
    ToLotId BIGINT NULL,
    CONSTRAINT FK_TransferDetails_Transfer FOREIGN KEY (TransferId) REFERENCES inventory.StockTransfers(TransferId),
    CONSTRAINT FK_TransferDetails_FromLot FOREIGN KEY (FromLotId) REFERENCES inventory.DrugLots(LotId),
    CONSTRAINT FK_TransferDetails_ToLot FOREIGN KEY (ToLotId) REFERENCES inventory.DrugLots(LotId),
    CONSTRAINT CK_TransferDetails_Sent CHECK (QuantitySent > 0),
    CONSTRAINT CK_TransferDetails_Received CHECK (QuantityReceived IS NULL OR (QuantityReceived >= 0 AND QuantityReceived <= QuantitySent)),
    CONSTRAINT CK_TransferDetails_Discrepancy CHECK (
        QuantityMissing IS NULL OR (
            QuantityReceived IS NOT NULL AND QuantityDamaged IS NOT NULL
            AND QuantityMissing >= 0 AND QuantityDamaged >= 0
            AND QuantityReceived + QuantityMissing + QuantityDamaged = QuantitySent
            AND ((QuantityMissing = 0 AND QuantityDamaged = 0)
                 OR (DiscrepancyReason IS NOT NULL
                     AND LEN(LTRIM(RTRIM(DiscrepancyReason))) > 0))
        )
    )
);
END;
GO

IF COL_LENGTH(N'inventory.StockTransferDetails', N'QuantityMissing') IS NULL
    ALTER TABLE inventory.StockTransferDetails ADD QuantityMissing DECIMAL(18,2) NULL;
IF COL_LENGTH(N'inventory.StockTransferDetails', N'QuantityDamaged') IS NULL
    ALTER TABLE inventory.StockTransferDetails ADD QuantityDamaged DECIMAL(18,2) NULL;
IF COL_LENGTH(N'inventory.StockTransferDetails', N'DiscrepancyReason') IS NULL
    ALTER TABLE inventory.StockTransferDetails ADD DiscrepancyReason NVARCHAR(300) NULL;
IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = N'CK_TransferDetails_Discrepancy'
      AND parent_object_id = OBJECT_ID(N'inventory.StockTransferDetails')
)
    EXEC sys.sp_executesql N'ALTER TABLE inventory.StockTransferDetails ADD CONSTRAINT CK_TransferDetails_Discrepancy CHECK (
        QuantityMissing IS NULL OR (
            QuantityReceived IS NOT NULL AND QuantityDamaged IS NOT NULL
            AND QuantityMissing >= 0 AND QuantityDamaged >= 0
            AND QuantityReceived + QuantityMissing + QuantityDamaged = QuantitySent
            AND ((QuantityMissing = 0 AND QuantityDamaged = 0)
                 OR (DiscrepancyReason IS NOT NULL AND LEN(LTRIM(RTRIM(DiscrepancyReason))) > 0))
        )
    )';
GO

IF OBJECT_ID(N'inventory.StockTransferRequests', N'U') IS NULL
BEGIN
CREATE TABLE inventory.StockTransferRequests (
    RequestId BIGINT IDENTITY(1,1) PRIMARY KEY,
    RequestCode VARCHAR(30) NOT NULL UNIQUE,
    RequestingBranchId INT NOT NULL,
    SourceBranchId INT NULL,
    Status VARCHAR(20) NOT NULL CONSTRAINT DF_StockTransferRequests_Status DEFAULT 'REQUESTED',
    Note NVARCHAR(300) NULL,
    CreatedBy INT NOT NULL,
    CreatedAt DATETIME2(0) NOT NULL CONSTRAINT DF_StockTransferRequests_CreatedAt DEFAULT SYSDATETIME(),
    ApprovedBy INT NULL,
    ApprovedAt DATETIME2(0) NULL,
    TransferId BIGINT NULL,
    CONSTRAINT FK_StockTransferRequests_RequestingBranch FOREIGN KEY (RequestingBranchId) REFERENCES catalog.Branches(BranchId),
    CONSTRAINT FK_StockTransferRequests_SourceBranch FOREIGN KEY (SourceBranchId) REFERENCES catalog.Branches(BranchId),
    CONSTRAINT FK_StockTransferRequests_CreatedBy FOREIGN KEY (CreatedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT FK_StockTransferRequests_ApprovedBy FOREIGN KEY (ApprovedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT FK_StockTransferRequests_Transfer FOREIGN KEY (TransferId) REFERENCES inventory.StockTransfers(TransferId),
    CONSTRAINT CK_StockTransferRequests_Branches CHECK (SourceBranchId IS NULL OR SourceBranchId <> RequestingBranchId),
    CONSTRAINT CK_StockTransferRequests_Status CHECK (Status IN ('REQUESTED', 'APPROVED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT CK_StockTransferRequests_Approval CHECK (
        (Status = 'APPROVED' AND ApprovedBy IS NOT NULL AND ApprovedAt IS NOT NULL AND TransferId IS NOT NULL)
        OR (Status <> 'APPROVED' AND ApprovedBy IS NULL AND ApprovedAt IS NULL AND TransferId IS NULL)
    )
);
END;
GO

IF NOT EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'inventory.StockTransferRequests')
      AND name = N'UX_StockTransferRequests_TransferId'
)
    CREATE UNIQUE INDEX UX_StockTransferRequests_TransferId
        ON inventory.StockTransferRequests(TransferId)
        WHERE TransferId IS NOT NULL;
GO

IF OBJECT_ID(N'inventory.StockTransferRequestDetails', N'U') IS NULL
BEGIN
CREATE TABLE inventory.StockTransferRequestDetails (
    RequestDetailId BIGINT IDENTITY(1,1) PRIMARY KEY,
    RequestId BIGINT NOT NULL,
    DrugId INT NOT NULL,
    RequestedLotId BIGINT NULL,
    RequestedQuantity DECIMAL(18,2) NOT NULL,
    CONSTRAINT FK_StockTransferRequestDetails_Request FOREIGN KEY (RequestId) REFERENCES inventory.StockTransferRequests(RequestId),
    CONSTRAINT FK_StockTransferRequestDetails_Drug FOREIGN KEY (DrugId) REFERENCES catalog.Drugs(DrugId),
    CONSTRAINT FK_StockTransferRequestDetails_Lot FOREIGN KEY (RequestedLotId) REFERENCES inventory.DrugLots(LotId),
    CONSTRAINT CK_StockTransferRequestDetails_Quantity CHECK (RequestedQuantity > 0)
);
END;
GO

IF OBJECT_ID(N'inventory.Stocktakes', N'U') IS NULL
BEGIN
CREATE TABLE inventory.Stocktakes (
    StocktakeId BIGINT IDENTITY(1,1) PRIMARY KEY,
    StocktakeCode VARCHAR(30) NOT NULL UNIQUE,
    BranchId INT NOT NULL,
    CreatedBy INT NOT NULL,
    ApprovedBy INT NULL,
    StartedAt DATETIME2(0) NOT NULL CONSTRAINT DF_Stocktakes_Started DEFAULT SYSDATETIME(),
    CompletedAt DATETIME2(0) NULL,
    Status VARCHAR(20) NOT NULL CONSTRAINT DF_Stocktakes_Status DEFAULT 'DRAFT',
    CONSTRAINT FK_Stocktakes_CreatedBy FOREIGN KEY (CreatedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT FK_Stocktakes_ApprovedBy FOREIGN KEY (ApprovedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT CK_Stocktakes_Status CHECK (Status IN ('DRAFT','COMPLETED','APPROVED','CANCELLED'))
);
END;
GO

IF OBJECT_ID(N'inventory.StocktakeDetails', N'U') IS NULL
BEGIN
CREATE TABLE inventory.StocktakeDetails (
    StocktakeDetailId BIGINT IDENTITY(1,1) PRIMARY KEY,
    StocktakeId BIGINT NOT NULL,
    LotId BIGINT NOT NULL,
    SystemQuantity DECIMAL(18,2) NOT NULL,
    ActualQuantity DECIMAL(18,2) NULL,
    CONSTRAINT FK_StocktakeDetails_Stocktake FOREIGN KEY (StocktakeId) REFERENCES inventory.Stocktakes(StocktakeId),
    CONSTRAINT FK_StocktakeDetails_Lot FOREIGN KEY (LotId) REFERENCES inventory.DrugLots(LotId),
    CONSTRAINT CK_StocktakeDetails_Qty CHECK (SystemQuantity >= 0 AND (ActualQuantity IS NULL OR ActualQuantity >= 0))
);
END;
GO

IF OBJECT_ID(N'inventory.Disposals', N'U') IS NULL
BEGIN
CREATE TABLE inventory.Disposals (
    DisposalId BIGINT IDENTITY(1,1) PRIMARY KEY,
    DisposalCode VARCHAR(30) NOT NULL UNIQUE,
    BranchId INT NOT NULL,
    CreatedBy INT NOT NULL,
    ApprovedBy INT NULL,
    DisposalDate DATETIME2(0) NOT NULL CONSTRAINT DF_Disposals_Date DEFAULT SYSDATETIME(),
    Status VARCHAR(20) NOT NULL CONSTRAINT DF_Disposals_Status DEFAULT 'DRAFT',
    Reason NVARCHAR(300) NOT NULL,
    Note NVARCHAR(300) NULL,
    CONSTRAINT FK_Disposals_CreatedBy FOREIGN KEY (CreatedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT FK_Disposals_ApprovedBy FOREIGN KEY (ApprovedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT CK_Disposals_Status CHECK (Status IN ('DRAFT','APPROVED','COMPLETED','CANCELLED'))
);
END;
GO

IF OBJECT_ID(N'inventory.DisposalDetails', N'U') IS NULL
BEGIN
CREATE TABLE inventory.DisposalDetails (
    DisposalDetailId BIGINT IDENTITY(1,1) PRIMARY KEY,
    DisposalId BIGINT NOT NULL,
    LotId BIGINT NOT NULL,
    QuantityBase DECIMAL(18,2) NOT NULL,
    BeforeQuantity DECIMAL(18,2) NULL,
    AfterQuantity DECIMAL(18,2) NULL,
    DisposalReason NVARCHAR(300) NOT NULL CONSTRAINT DF_DisposalDetails_Reason DEFAULT 'LEGACY',
    Note NVARCHAR(300) NULL,
    CreatedAt DATETIME2(0) NOT NULL CONSTRAINT DF_DisposalDetails_Created DEFAULT SYSDATETIME(),
    CONSTRAINT FK_DisposalDetails_Disposal FOREIGN KEY (DisposalId) REFERENCES inventory.Disposals(DisposalId),
    CONSTRAINT FK_DisposalDetails_Lot FOREIGN KEY (LotId) REFERENCES inventory.DrugLots(LotId),
    CONSTRAINT CK_DisposalDetails_Qty CHECK (QuantityBase > 0),
    CONSTRAINT CK_DisposalDetails_Balance CHECK (
        BeforeQuantity IS NULL OR
        (BeforeQuantity >= QuantityBase AND AfterQuantity >= 0 AND BeforeQuantity - QuantityBase = AfterQuantity)
    )
);
END;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'inventory.Disposals') AND name = N'IX_Disposals_Branch_Date')
BEGIN
CREATE INDEX IX_Disposals_Branch_Date ON inventory.Disposals(BranchId, DisposalDate DESC);
END;
GO

IF OBJECT_ID(N'inventory.ExpiryAlerts', N'U') IS NULL
BEGIN
CREATE TABLE inventory.ExpiryAlerts (
    AlertId BIGINT IDENTITY(1,1) PRIMARY KEY,
    AlertCode VARCHAR(30) NOT NULL UNIQUE,
    BranchId INT NOT NULL,
    DrugId INT NOT NULL,
    DrugName NVARCHAR(200) NOT NULL,
    LotId BIGINT NOT NULL,
    LotNumber VARCHAR(60) NOT NULL,
    ExpiryDate DATE NOT NULL,
    DaysRemaining INT NOT NULL,
    RemainingQuantity DECIMAL(18,2) NOT NULL,
    Severity VARCHAR(20) NOT NULL,
    Status VARCHAR(20) NOT NULL,
    Note NVARCHAR(300) NULL,
    ResolvedBy INT NULL,
    DetectedAt DATETIME2(0) NOT NULL,
    UpdatedAt DATETIME2(0) NOT NULL,
    ResolvedAt DATETIME2(0) NULL,
    CONSTRAINT FK_ExpiryAlerts_Branch FOREIGN KEY (BranchId) REFERENCES catalog.Branches(BranchId),
    CONSTRAINT FK_ExpiryAlerts_Drug FOREIGN KEY (DrugId) REFERENCES catalog.Drugs(DrugId),
    CONSTRAINT FK_ExpiryAlerts_Lot FOREIGN KEY (LotId) REFERENCES inventory.DrugLots(LotId),
    CONSTRAINT FK_ExpiryAlerts_ResolvedBy FOREIGN KEY (ResolvedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT CK_ExpiryAlerts_Quantity CHECK (RemainingQuantity >= 0),
    CONSTRAINT CK_ExpiryAlerts_Status CHECK (Status IN ('DANG_CANH_BAO','DA_XU_LY','BO_QUA')),
    CONSTRAINT CK_ExpiryAlerts_Severity CHECK (Severity IN ('DA_HET_HAN','KHAN_CAP','SAP_HET_HAN'))
);
END;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'inventory.ExpiryAlerts') AND name = N'UX_ExpiryAlerts_Open_Branch_Lot')
BEGIN
CREATE UNIQUE INDEX UX_ExpiryAlerts_Open_Branch_Lot
    ON inventory.ExpiryAlerts(BranchId, LotId)
    WHERE Status = 'DANG_CANH_BAO';
END;
GO

IF NOT EXISTS (SELECT 1 FROM sys.sequences WHERE object_id = OBJECT_ID(N'inventory.ExpiryAlertSequence'))
BEGIN
CREATE SEQUENCE inventory.ExpiryAlertSequence AS BIGINT START WITH 1 INCREMENT BY 1;
END;
GO

/* ============================== SALES SERVICE ============================== */

IF OBJECT_ID(N'sales.Shifts', N'U') IS NULL
BEGIN
CREATE TABLE sales.Shifts (
    ShiftId BIGINT IDENTITY(1,1) PRIMARY KEY,
    BranchId INT NOT NULL,
    UserId INT NOT NULL,
    OpenedAt DATETIME2(0) NOT NULL CONSTRAINT DF_Shifts_Opened DEFAULT SYSDATETIME(),
    ClosedAt DATETIME2(0) NULL,
    OpeningCash DECIMAL(18,2) NOT NULL CONSTRAINT DF_Shifts_OpeningCash DEFAULT 0,
    ActualClosingCash DECIMAL(18,2) NULL,
    Status VARCHAR(15) NOT NULL CONSTRAINT DF_Shifts_Status DEFAULT 'OPEN',
    CONSTRAINT FK_Shifts_Users FOREIGN KEY (UserId) REFERENCES auth.Users(UserId),
    CONSTRAINT CK_Shifts_Status CHECK (Status IN ('OPEN','CLOSED')),
    CONSTRAINT CK_Shifts_Cash CHECK (OpeningCash >= 0 AND (ActualClosingCash IS NULL OR ActualClosingCash >= 0))
);
END;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'sales.Shifts') AND name = N'UX_Shifts_OneOpenPerUserBranch')
BEGIN
CREATE UNIQUE INDEX UX_Shifts_OneOpenPerUserBranch ON sales.Shifts(UserId, BranchId) WHERE Status = 'OPEN';
END;
GO

IF OBJECT_ID(N'sales.Prescriptions', N'U') IS NULL
BEGIN
CREATE TABLE sales.Prescriptions (
    PrescriptionId BIGINT IDENTITY(1,1) PRIMARY KEY,
    PrescriptionCode VARCHAR(40) NOT NULL UNIQUE,
    CustomerId INT NULL,
    BranchId INT NULL,
    PrescriberName NVARCHAR(150) NOT NULL,
    FacilityName NVARCHAR(150) NULL,
    PrescriptionDate DATE NOT NULL,
    Notes NVARCHAR(500) NULL,
    CreatedBy INT NOT NULL,
    CreatedAt DATETIME2(0) NOT NULL CONSTRAINT DF_Prescriptions_Created DEFAULT SYSDATETIME(),
    Status VARCHAR(20) NOT NULL CONSTRAINT DF_Prescriptions_Status DEFAULT 'DRAFT',
    CONSTRAINT FK_Prescriptions_CreatedBy FOREIGN KEY (CreatedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT FK_Prescriptions_Branch FOREIGN KEY (BranchId) REFERENCES catalog.Branches(BranchId),
    CONSTRAINT CK_Prescriptions_Status CHECK (Status IN ('DRAFT','APPROVED','DISPENSED','CANCELLED'))
);
END;
GO

IF COL_LENGTH(N'sales.Prescriptions', N'BranchId') IS NULL
BEGIN
    ALTER TABLE sales.Prescriptions ADD BranchId INT NULL;
END;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.foreign_keys
    WHERE parent_object_id = OBJECT_ID(N'sales.Prescriptions')
      AND name = N'FK_Prescriptions_Branch'
)
BEGIN
    ALTER TABLE sales.Prescriptions
        ADD CONSTRAINT FK_Prescriptions_Branch
        FOREIGN KEY (BranchId) REFERENCES catalog.Branches(BranchId);
END;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'sales.Prescriptions')
      AND name = N'IX_Prescriptions_Branch_Date'
)
BEGIN
    CREATE INDEX IX_Prescriptions_Branch_Date
        ON sales.Prescriptions(BranchId, PrescriptionDate DESC, CreatedAt DESC);
END;
GO

IF OBJECT_ID(N'sales.Invoices', N'U') IS NULL
BEGIN
CREATE TABLE sales.Invoices (
    InvoiceId BIGINT IDENTITY(1,1) PRIMARY KEY,
    InvoiceCode VARCHAR(30) NOT NULL UNIQUE,
    BranchId INT NOT NULL,
    UserId INT NOT NULL,
    ShiftId BIGINT NULL,
    CustomerId INT NULL,
    PrescriptionId BIGINT NULL,
    InvoiceDate DATETIME2(0) NOT NULL CONSTRAINT DF_Invoices_Date DEFAULT SYSDATETIME(),
    Status VARCHAR(20) NOT NULL CONSTRAINT DF_Invoices_Status DEFAULT 'PROCESSING',
    Subtotal DECIMAL(18,2) NOT NULL CONSTRAINT DF_Invoices_Subtotal DEFAULT 0,
    DiscountAmount DECIMAL(18,2) NOT NULL CONSTRAINT DF_Invoices_Discount DEFAULT 0,
    TotalAmount DECIMAL(18,2) NOT NULL CONSTRAINT DF_Invoices_Total DEFAULT 0,
    PromotionCode VARCHAR(30) NULL,
    PromotionPercent DECIMAL(5,2) NULL,
    PaymentMethod VARCHAR(20) NULL,
    Note NVARCHAR(300) NULL,
    CONSTRAINT FK_Invoices_Users FOREIGN KEY (UserId) REFERENCES auth.Users(UserId),
    CONSTRAINT FK_Invoices_Shifts FOREIGN KEY (ShiftId) REFERENCES sales.Shifts(ShiftId),
    CONSTRAINT FK_Invoices_Prescriptions FOREIGN KEY (PrescriptionId) REFERENCES sales.Prescriptions(PrescriptionId),
    CONSTRAINT CK_Invoices_Status CHECK (Status IN ('DRAFT','PROCESSING','COMPLETED','CANCELLED')),
    CONSTRAINT CK_Invoices_Amounts CHECK (Subtotal >= 0 AND DiscountAmount >= 0 AND TotalAmount >= 0 AND DiscountAmount <= Subtotal),
    CONSTRAINT CK_Invoices_Promotion CHECK (
        (PromotionCode IS NULL AND PromotionPercent IS NULL) OR
        (PromotionCode IS NOT NULL AND PromotionPercent BETWEEN 0 AND 100)
    ),
    CONSTRAINT CK_Invoices_Payment CHECK (PaymentMethod IS NULL OR PaymentMethod IN ('CASH','BANK_TRANSFER','CARD'))
);
END;
GO

IF OBJECT_ID(N'sales.InvoiceDetails', N'U') IS NULL
BEGIN
CREATE TABLE sales.InvoiceDetails (
    InvoiceDetailId BIGINT IDENTITY(1,1) PRIMARY KEY,
    InvoiceId BIGINT NOT NULL,
    DrugId INT NOT NULL,
    UnitId INT NOT NULL,
    Quantity DECIMAL(18,2) NOT NULL,
    QuantityBase DECIMAL(18,2) NOT NULL,
    UnitPrice DECIMAL(18,2) NOT NULL,
    DiscountAmount DECIMAL(18,2) NOT NULL CONSTRAINT DF_InvoiceDetails_Discount DEFAULT 0,
    LineTotal DECIMAL(18,2) NOT NULL,
    CONSTRAINT FK_InvoiceDetails_Invoice FOREIGN KEY (InvoiceId) REFERENCES sales.Invoices(InvoiceId),
    CONSTRAINT FK_InvoiceDetails_Unit FOREIGN KEY (UnitId) REFERENCES catalog.Units(UnitId),
    CONSTRAINT CK_InvoiceDetails_Qty CHECK (Quantity > 0 AND QuantityBase > 0),
    CONSTRAINT CK_InvoiceDetails_Amounts CHECK (UnitPrice >= 0 AND DiscountAmount >= 0 AND LineTotal >= 0)
);
END;
GO

IF OBJECT_ID(N'sales.InvoiceDetailLots', N'U') IS NULL
BEGIN
CREATE TABLE sales.InvoiceDetailLots (
    InvoiceDetailLotId BIGINT IDENTITY(1,1) PRIMARY KEY,
    InvoiceDetailId BIGINT NOT NULL,
    LotId BIGINT NOT NULL,
    QuantityBase DECIMAL(18,2) NOT NULL,
    CostBaseAtSale DECIMAL(18,2) NOT NULL,
    CONSTRAINT FK_InvoiceDetailLots_Detail FOREIGN KEY (InvoiceDetailId) REFERENCES sales.InvoiceDetails(InvoiceDetailId),
    CONSTRAINT FK_InvoiceDetailLots_Lot FOREIGN KEY (LotId) REFERENCES inventory.DrugLots(LotId),
    CONSTRAINT CK_InvoiceDetailLots_Qty CHECK (QuantityBase > 0),
    CONSTRAINT CK_InvoiceDetailLots_Cost CHECK (CostBaseAtSale >= 0)
);
END;
GO

IF OBJECT_ID(N'sales.SalesReturns', N'U') IS NULL
BEGIN
CREATE TABLE sales.SalesReturns (
    SalesReturnId BIGINT IDENTITY(1,1) PRIMARY KEY,
    ReturnCode VARCHAR(30) NOT NULL UNIQUE,
    InvoiceId BIGINT NOT NULL,
    CreatedBy INT NOT NULL,
    ReturnDate DATETIME2(0) NOT NULL CONSTRAINT DF_SalesReturns_Date DEFAULT SYSDATETIME(),
    Reason NVARCHAR(300) NOT NULL,
    Status VARCHAR(20) NOT NULL CONSTRAINT DF_SalesReturns_Status DEFAULT 'APPROVED',
    CONSTRAINT FK_SalesReturns_Invoice FOREIGN KEY (InvoiceId) REFERENCES sales.Invoices(InvoiceId),
    CONSTRAINT FK_SalesReturns_User FOREIGN KEY (CreatedBy) REFERENCES auth.Users(UserId),
    CONSTRAINT CK_SalesReturns_Status CHECK (Status IN ('DRAFT','APPROVED','COMPLETED','CANCELLED','REJECTED'))
);
END;
GO

IF OBJECT_ID(N'sales.SalesReturnDetails', N'U') IS NULL
BEGIN
CREATE TABLE sales.SalesReturnDetails (
    SalesReturnDetailId BIGINT IDENTITY(1,1) PRIMARY KEY,
    SalesReturnId BIGINT NOT NULL,
    InvoiceDetailLotId BIGINT NOT NULL,
    QuantityBase DECIMAL(18,2) NOT NULL,
    RefundAmount DECIMAL(18,2) NOT NULL,
    CONSTRAINT FK_SalesReturnDetails_Return FOREIGN KEY (SalesReturnId) REFERENCES sales.SalesReturns(SalesReturnId),
    CONSTRAINT FK_SalesReturnDetails_InvoiceLot FOREIGN KEY (InvoiceDetailLotId) REFERENCES sales.InvoiceDetailLots(InvoiceDetailLotId),
    CONSTRAINT CK_SalesReturnDetails_Values CHECK (QuantityBase > 0 AND RefundAmount >= 0)
);
END;
GO

IF OBJECT_ID(N'sales.Promotions', N'U') IS NULL
BEGIN
CREATE TABLE sales.Promotions (
    PromotionId INT IDENTITY(1,1) PRIMARY KEY,
    PromotionCode VARCHAR(30) NOT NULL UNIQUE,
    PromotionName NVARCHAR(150) NOT NULL,
    DiscountPercent DECIMAL(5,2) NOT NULL,
    StartDate DATE NOT NULL,
    EndDate DATE NOT NULL,
    IsActive BIT NOT NULL CONSTRAINT DF_Promotions_Active DEFAULT 1,
    CONSTRAINT CK_Promotions_Discount CHECK (DiscountPercent BETWEEN 0 AND 100),
    CONSTRAINT CK_Promotions_Dates CHECK (EndDate >= StartDate)
);
END;
GO
GO

/* Common indexes used by lookup/report queries. */

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'catalog.Drugs') AND name = N'IX_Drugs_Name')
BEGIN
CREATE INDEX IX_Drugs_Name ON catalog.Drugs(DrugName);
END;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'inventory.DrugLots') AND name = N'IX_DrugLots_FEFO')
BEGIN
CREATE INDEX IX_DrugLots_FEFO ON inventory.DrugLots(BranchId, DrugId, ExpiryDate) INCLUDE (LotNumber, UnitCostBase);
END;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'sales.Invoices') AND name = N'IX_Invoices_Branch_Date')
BEGIN
CREATE INDEX IX_Invoices_Branch_Date ON sales.Invoices(BranchId, InvoiceDate, Status);
END;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'purchase.PurchaseReceipts') AND name = N'IX_PurchaseReceipts_Branch_Date')
BEGIN
CREATE INDEX IX_PurchaseReceipts_Branch_Date ON purchase.PurchaseReceipts(BranchId, ReceiptDate, Status);
END;
GO
GO

/* Report Service: read-only views over service-owned data. */
CREATE OR ALTER VIEW sales.vw_InvoiceRevenue
AS
SELECT BranchId, CAST(InvoiceDate AS DATE) AS RevenueDate,
       COUNT_BIG(*) AS InvoiceCount, SUM(TotalAmount) AS Revenue
FROM sales.Invoices
WHERE Status = 'COMPLETED'
GROUP BY BranchId, CAST(InvoiceDate AS DATE);
GO

CREATE OR ALTER VIEW inventory.vw_CurrentStock
AS
SELECT l.BranchId, l.DrugId, SUM(s.QuantityBase) AS QuantityBase
FROM inventory.DrugLots l
JOIN inventory.StockByLot s ON s.LotId = l.LotId
WHERE l.IsBlocked = 0 AND l.ExpiryDate >= CAST(GETDATE() AS DATE)
GROUP BY l.BranchId, l.DrugId;
GO


/* ===== Gộp từ 05_catalog_api_extensions.sql ===== */
/* Additive fields used by Catalog BE-09 through BE-17.
   Thành phần của bộ import tổng hợp; khi chạy riêng, áp dụng sau schema nền.
   Migration bổ sung cột và chuyển đổi các giá trị đã có. */
USE PharmacyManagementSOA;
GO

/* Branch licensing information. */
IF COL_LENGTH(N'catalog.Branches', N'LicenseNumber') IS NULL
    ALTER TABLE catalog.Branches ADD LicenseNumber NVARCHAR(100) NULL;
IF COL_LENGTH(N'catalog.Branches', N'LicenseExpiry') IS NULL
    ALTER TABLE catalog.Branches ADD LicenseExpiry DATE NULL;
GO

/* Drug-group hierarchy and stable codes required by the Catalog screens. */
IF COL_LENGTH(N'catalog.DrugGroups', N'GroupCode') IS NULL
    ALTER TABLE catalog.DrugGroups ADD GroupCode VARCHAR(30) NULL;
IF COL_LENGTH(N'catalog.DrugGroups', N'ParentDrugGroupId') IS NULL
    ALTER TABLE catalog.DrugGroups ADD ParentDrugGroupId INT NULL;
IF COL_LENGTH(N'catalog.DrugGroups', N'Level') IS NULL
    ALTER TABLE catalog.DrugGroups ADD Level INT NOT NULL
        CONSTRAINT DF_CatalogDrugGroups_Level DEFAULT 0;
IF COL_LENGTH(N'catalog.DrugGroups', N'Path') IS NULL
    ALTER TABLE catalog.DrugGroups ADD Path NVARCHAR(500) NULL;
IF COL_LENGTH(N'catalog.DrugGroups', N'DisplayOrder') IS NULL
    ALTER TABLE catalog.DrugGroups ADD DisplayOrder INT NOT NULL
        CONSTRAINT DF_CatalogDrugGroups_DisplayOrder DEFAULT 0;
GO

UPDATE catalog.DrugGroups
SET GroupCode = CONCAT('GRP', RIGHT(CONCAT('000000', DrugGroupId), 6))
WHERE GroupCode IS NULL;
UPDATE catalog.DrugGroups
SET Path = CONCAT('/', DrugGroupId, '/')
WHERE Path IS NULL AND ParentDrugGroupId IS NULL;
IF EXISTS (SELECT 1 FROM catalog.DrugGroups WHERE GroupCode IS NULL)
    THROW 51002, 'Unable to assign a code to every drug group.', 1;
ALTER TABLE catalog.DrugGroups ALTER COLUMN GroupCode VARCHAR(30) NOT NULL;

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'catalog.DrugGroups') AND name = N'UX_CatalogDrugGroups_GroupCode'
)
    CREATE UNIQUE INDEX UX_CatalogDrugGroups_GroupCode ON catalog.DrugGroups(GroupCode);
IF NOT EXISTS (
    SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_CatalogDrugGroups_Parent'
)
    ALTER TABLE catalog.DrugGroups ADD CONSTRAINT FK_CatalogDrugGroups_Parent
        FOREIGN KEY (ParentDrugGroupId) REFERENCES catalog.DrugGroups(DrugGroupId);
GO

/* Units need lifecycle and optional display text; referenced units are retained. */
IF COL_LENGTH(N'catalog.Units', N'Description') IS NULL
    ALTER TABLE catalog.Units ADD Description NVARCHAR(300) NULL;
IF COL_LENGTH(N'catalog.Units', N'IsActive') IS NULL
    ALTER TABLE catalog.Units ADD IsActive BIT NOT NULL
        CONSTRAINT DF_CatalogUnits_IsActive DEFAULT 1;
GO

/* Drug attributes not represented in the shared base schema. */
IF COL_LENGTH(N'catalog.Drugs', N'Concentration') IS NULL
    ALTER TABLE catalog.Drugs ADD Concentration NVARCHAR(100) NULL;
IF COL_LENGTH(N'catalog.Drugs', N'DosageForm') IS NULL
    ALTER TABLE catalog.Drugs ADD DosageForm NVARCHAR(100) NULL;
IF COL_LENGTH(N'catalog.Drugs', N'StorageCondition') IS NULL
    ALTER TABLE catalog.Drugs ADD StorageCondition NVARCHAR(500) NULL;
IF COL_LENGTH(N'catalog.Drugs', N'ImageUrl') IS NULL
    ALTER TABLE catalog.Drugs ADD ImageUrl NVARCHAR(2048) NULL;
IF COL_LENGTH(N'catalog.Drugs', N'DrugType') IS NULL
    ALTER TABLE catalog.Drugs ADD DrugType VARCHAR(20) NOT NULL
        CONSTRAINT DF_CatalogDrugs_DrugType DEFAULT 'OTC';
GO
UPDATE catalog.Drugs
SET DrugType = CASE
    WHEN ControlledDrug = 1 THEN 'CONTROLLED'
    WHEN PrescriptionRequired = 1 THEN 'RX'
    ELSE 'OTC'
END;
GO

/* Per-drug unit prices are stored alongside the existing conversion factor. */
IF COL_LENGTH(N'catalog.DrugUnitConversions', N'SalePrice') IS NULL
    ALTER TABLE catalog.DrugUnitConversions ADD SalePrice DECIMAL(18,2) NULL;
IF COL_LENGTH(N'catalog.DrugUnitConversions', N'IsDefault') IS NULL
    ALTER TABLE catalog.DrugUnitConversions ADD IsDefault BIT NOT NULL
        CONSTRAINT DF_CatalogConversions_IsDefault DEFAULT 0;
GO

/* Supplier contact and payment terms used by purchase/catalog screens. */
IF COL_LENGTH(N'catalog.Suppliers', N'ContactPerson') IS NULL
    ALTER TABLE catalog.Suppliers ADD ContactPerson NVARCHAR(100) NULL;
IF COL_LENGTH(N'catalog.Suppliers', N'ContactPhone') IS NULL
    ALTER TABLE catalog.Suppliers ADD ContactPhone NVARCHAR(30) NULL;
IF COL_LENGTH(N'catalog.Suppliers', N'PaymentTermDays') IS NULL
    ALTER TABLE catalog.Suppliers ADD PaymentTermDays INT NOT NULL
        CONSTRAINT DF_CatalogSuppliers_PaymentTermDays DEFAULT 0;
GO

/* Customer health profile and soft-delete support. */
IF COL_LENGTH(N'catalog.Customers', N'Allergies') IS NULL
    ALTER TABLE catalog.Customers ADD Allergies NVARCHAR(1000) NULL;
IF COL_LENGTH(N'catalog.Customers', N'IsActive') IS NULL
    ALTER TABLE catalog.Customers ADD IsActive BIT NOT NULL
        CONSTRAINT DF_CatalogCustomers_IsActive DEFAULT 1;
GO

/* Enforce one customer per supplied phone number after detecting bad legacy rows. */
IF EXISTS (
    SELECT Phone FROM catalog.Customers
    WHERE Phone IS NOT NULL
    GROUP BY Phone
    HAVING COUNT(*) > 1
)
    THROW 51001, 'Duplicate customer phone numbers must be resolved before Catalog migration.', 1;
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'catalog.Customers') AND name = N'UX_CatalogCustomers_Phone'
)
    CREATE UNIQUE INDEX UX_CatalogCustomers_Phone
        ON catalog.Customers(Phone) WHERE Phone IS NOT NULL;
GO


/* ===== Gộp từ 06_catalog_pricing_configuration.sql ===== */
/* Bổ sung schema cho Catalog BE-54 đến BE-60.
   Thành phần của bộ import tổng hợp; khi chạy riêng, áp dụng sau schema nền và
   Catalog extensions. Migration giữ lại cấu hình giá đã có. */
USE PharmacyManagementSOA;
GO

/* Giá được lưu theo ngày hiệu lực và đơn vị thuốc. BranchId NULL là giá mặc định toàn chuỗi. */
IF OBJECT_ID(N'catalog.DrugPrices', N'U') IS NULL
BEGIN
    CREATE TABLE catalog.DrugPrices (
        DrugPriceId BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
        BranchId INT NULL,
        DrugId INT NOT NULL,
        UnitId INT NOT NULL,
        SalePrice DECIMAL(18,2) NULL,
        EffectiveFrom DATE NOT NULL,
        CreatedAt DATETIME2(0) NOT NULL
            CONSTRAINT DF_CatalogDrugPrices_CreatedAt DEFAULT SYSDATETIME(),
        CONSTRAINT FK_CatalogDrugPrices_Branches
            FOREIGN KEY (BranchId) REFERENCES catalog.Branches(BranchId),
        CONSTRAINT FK_CatalogDrugPrices_Drugs
            FOREIGN KEY (DrugId) REFERENCES catalog.Drugs(DrugId),
        CONSTRAINT FK_CatalogDrugPrices_Units
            FOREIGN KEY (UnitId) REFERENCES catalog.Units(UnitId),
        CONSTRAINT CK_CatalogDrugPrices_SalePrice CHECK (SalePrice IS NULL OR SalePrice >= 0)
    );
END;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'catalog.DrugPrices')
      AND name = N'UX_CatalogDrugPrices_Chain'
)
    CREATE UNIQUE INDEX UX_CatalogDrugPrices_Chain
        ON catalog.DrugPrices(DrugId, UnitId, EffectiveFrom)
        WHERE BranchId IS NULL;

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'catalog.DrugPrices')
      AND name = N'UX_CatalogDrugPrices_Branch'
)
    CREATE UNIQUE INDEX UX_CatalogDrugPrices_Branch
        ON catalog.DrugPrices(BranchId, DrugId, UnitId, EffectiveFrom)
        WHERE BranchId IS NOT NULL;
GO

/* Giữ lại các giá đã cấu hình trước migration này. BranchDrugSettings hiện có
   được xem là giá ghi đè cũ của đơn vị cơ sở tại từng chi nhánh. */
INSERT INTO catalog.DrugPrices (BranchId, DrugId, UnitId, SalePrice, EffectiveFrom)
SELECT NULL, c.DrugId, c.UnitId, c.SalePrice, CONVERT(date, SYSDATETIME())
FROM catalog.DrugUnitConversions c
WHERE c.SalePrice IS NOT NULL
  AND NOT EXISTS (
      SELECT 1
      FROM catalog.DrugPrices p
      WHERE p.BranchId IS NULL AND p.DrugId = c.DrugId AND p.UnitId = c.UnitId
  );

INSERT INTO catalog.DrugPrices (BranchId, DrugId, UnitId, SalePrice, EffectiveFrom)
SELECT s.BranchId, s.DrugId, d.BaseUnitId, s.SalePrice, CONVERT(date, SYSDATETIME())
FROM catalog.BranchDrugSettings s
JOIN catalog.Drugs d ON d.DrugId = s.DrugId
WHERE NOT EXISTS (
    SELECT 1
    FROM catalog.DrugPrices p
    WHERE p.BranchId = s.BranchId
      AND p.DrugId = s.DrugId
      AND p.UnitId = d.BaseUnitId
);
GO

/* Lưu riêng cấu hình toàn chuỗi và cấu hình từng chi nhánh để giá trị chi nhánh
   có thể ghi đè khi đọc mà không thay thế cấu hình toàn chuỗi. */
IF OBJECT_ID(N'catalog.SystemConfigs', N'U') IS NULL
BEGIN
    CREATE TABLE catalog.SystemConfigs (
        SystemConfigId BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
        BranchId INT NULL,
        ConfigKey VARCHAR(80) NOT NULL,
        ConfigValue NVARCHAR(MAX) NOT NULL,
        UpdatedAt DATETIME2(0) NOT NULL
            CONSTRAINT DF_CatalogSystemConfigs_UpdatedAt DEFAULT SYSDATETIME(),
        CONSTRAINT FK_CatalogSystemConfigs_Branches
            FOREIGN KEY (BranchId) REFERENCES catalog.Branches(BranchId)
    );
END;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'catalog.SystemConfigs')
      AND name = N'UX_CatalogSystemConfigs_Chain'
)
    CREATE UNIQUE INDEX UX_CatalogSystemConfigs_Chain
        ON catalog.SystemConfigs(ConfigKey)
        WHERE BranchId IS NULL;

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'catalog.SystemConfigs')
      AND name = N'UX_CatalogSystemConfigs_Branch'
)
    CREATE UNIQUE INDEX UX_CatalogSystemConfigs_Branch
        ON catalog.SystemConfigs(BranchId, ConfigKey)
        WHERE BranchId IS NOT NULL;
GO


/* ===== Gộp từ 07_sales_invoice_promotion_migration.sql ===== */
/* Run once against an existing PharmacyManagement database. */
IF COL_LENGTH('sales.Invoices', 'PromotionCode') IS NULL
BEGIN
    ALTER TABLE sales.Invoices ADD PromotionCode VARCHAR(30) NULL;
END;
GO

IF COL_LENGTH('sales.Invoices', 'PromotionPercent') IS NULL
BEGIN
    ALTER TABLE sales.Invoices ADD PromotionPercent DECIMAL(5,2) NULL;
END;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = 'CK_Invoices_Promotion' AND parent_object_id = OBJECT_ID('sales.Invoices')
)
BEGIN
    ALTER TABLE sales.Invoices ADD CONSTRAINT CK_Invoices_Promotion CHECK (
        (PromotionCode IS NULL AND PromotionPercent IS NULL) OR
        (PromotionCode IS NOT NULL AND PromotionPercent BETWEEN 0 AND 100)
    );
END;
GO


/* ===== Gộp từ 08_loyalty_points_migration.sql ===== */
USE PharmacyManagementSOA;
GO

IF COL_LENGTH(N'sales.Invoices', N'PaymentStatus') IS NULL
BEGIN
	ALTER TABLE sales.Invoices
		ADD PaymentStatus VARCHAR(20) NOT NULL
			CONSTRAINT DF_Invoices_PaymentStatus DEFAULT 'PENDING' WITH VALUES;
END;
GO

IF COL_LENGTH(N'sales.Invoices', N'AmountPaid') IS NULL
	ALTER TABLE sales.Invoices ADD AmountPaid DECIMAL(18,2) NULL;
GO

IF COL_LENGTH(N'sales.Invoices', N'PaidAt') IS NULL
	ALTER TABLE sales.Invoices ADD PaidAt DATETIME2(0) NULL;
GO

IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = N'CK_Invoices_PaymentStatus')
BEGIN
	ALTER TABLE sales.Invoices ADD CONSTRAINT CK_Invoices_PaymentStatus
		CHECK (PaymentStatus IN ('PENDING','PAID'));
END;
GO

IF COL_LENGTH(N'sales.SalesReturns', N'ReturnReasonCode') IS NULL
    ALTER TABLE sales.SalesReturns ADD ReturnReasonCode VARCHAR(30) NULL;
GO
IF COL_LENGTH(N'sales.SalesReturns', N'Note') IS NULL
    ALTER TABLE sales.SalesReturns ADD Note NVARCHAR(500) NULL;
GO
IF EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = N'CK_SalesReturns_Status')
    ALTER TABLE sales.SalesReturns DROP CONSTRAINT CK_SalesReturns_Status;
GO
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = N'CK_SalesReturns_Status')
    ALTER TABLE sales.SalesReturns ADD CONSTRAINT CK_SalesReturns_Status
        CHECK (Status IN ('DRAFT','APPROVED','COMPLETED','CANCELLED','REJECTED'));
GO

IF OBJECT_ID(N'sales.LoyaltyOutbox', N'U') IS NULL
BEGIN
	CREATE TABLE sales.LoyaltyOutbox (
		OutboxId BIGINT IDENTITY(1,1) PRIMARY KEY,
		EventId VARCHAR(128) NOT NULL UNIQUE,
		EventType VARCHAR(20) NOT NULL,
		InvoiceId BIGINT NOT NULL,
		CustomerId INT NOT NULL,
		AmountPaid DECIMAL(18,2) NOT NULL,
		RequestId VARCHAR(128) NOT NULL UNIQUE,
		Status VARCHAR(20) NOT NULL CONSTRAINT DF_LoyaltyOutbox_Status DEFAULT 'PENDING',
		Attempts INT NOT NULL CONSTRAINT DF_LoyaltyOutbox_Attempts DEFAULT 0,
		NextAttemptAt DATETIME2(0) NOT NULL CONSTRAINT DF_LoyaltyOutbox_NextAttempt DEFAULT SYSUTCDATETIME(),
		LockedUntil DATETIME2(0) NULL,
		LastError NVARCHAR(1000) NULL,
		CreatedAt DATETIME2(0) NOT NULL CONSTRAINT DF_LoyaltyOutbox_Created DEFAULT SYSUTCDATETIME(),
		SentAt DATETIME2(0) NULL,
		CONSTRAINT CK_LoyaltyOutbox_Amount CHECK (AmountPaid >= 0),
		CONSTRAINT CK_LoyaltyOutbox_EventType CHECK (EventType IN ('EARN','RETURN','CANCEL')),
		CONSTRAINT CK_LoyaltyOutbox_Status CHECK (Status IN ('PENDING','PROCESSING','SENT','FAILED'))
	);
END;
GO

IF NOT EXISTS (
	SELECT 1 FROM sys.indexes
	WHERE object_id = OBJECT_ID(N'sales.LoyaltyOutbox') AND name = N'IX_LoyaltyOutbox_Pending'
)
	CREATE INDEX IX_LoyaltyOutbox_Pending
		ON sales.LoyaltyOutbox(Status, NextAttemptAt, LockedUntil)
		INCLUDE (EventId, EventType, InvoiceId, CustomerId, AmountPaid, RequestId);
GO

IF OBJECT_ID(N'catalog.LoyaltyPointLedger', N'U') IS NULL
BEGIN
	CREATE TABLE catalog.LoyaltyPointLedger (
		LoyaltyPointLedgerId BIGINT IDENTITY(1,1) PRIMARY KEY,
		EventId VARCHAR(128) NOT NULL,
		TransactionType VARCHAR(20) NOT NULL,
		CustomerId INT NOT NULL,
		InvoiceId BIGINT NOT NULL,
		AmountPaid DECIMAL(18,2) NOT NULL,
		PointsDelta INT NOT NULL,
		BalanceAfter INT NOT NULL,
		CreatedAt DATETIME2(0) NOT NULL CONSTRAINT DF_LoyaltyLedger_Created DEFAULT SYSUTCDATETIME(),
		CONSTRAINT FK_LoyaltyLedger_Customer FOREIGN KEY (CustomerId) REFERENCES catalog.Customers(CustomerId),
		CONSTRAINT CK_LoyaltyLedger_Type CHECK (TransactionType IN ('EARN','RETURN','CANCEL')),
		CONSTRAINT CK_LoyaltyLedger_Amount CHECK (AmountPaid >= 0),
		CONSTRAINT CK_LoyaltyLedger_Points CHECK (BalanceAfter >= 0)
	);
END;
GO

IF NOT EXISTS (
	SELECT 1 FROM sys.indexes
	WHERE object_id = OBJECT_ID(N'catalog.LoyaltyPointLedger') AND name = N'UX_LoyaltyLedger_EventId'
)
	CREATE UNIQUE INDEX UX_LoyaltyLedger_EventId ON catalog.LoyaltyPointLedger(EventId);

IF NOT EXISTS (
	SELECT 1 FROM sys.indexes
	WHERE object_id = OBJECT_ID(N'catalog.LoyaltyPointLedger') AND name = N'UX_LoyaltyLedger_InvoiceEarn'
)
	CREATE UNIQUE INDEX UX_LoyaltyLedger_InvoiceEarn
		ON catalog.LoyaltyPointLedger(InvoiceId) WHERE TransactionType = 'EARN';

IF NOT EXISTS (
	SELECT 1 FROM sys.indexes
	WHERE object_id = OBJECT_ID(N'catalog.LoyaltyPointLedger') AND name = N'IX_LoyaltyLedger_CustomerCreated'
)
	CREATE INDEX IX_LoyaltyLedger_CustomerCreated
		ON catalog.LoyaltyPointLedger(CustomerId, CreatedAt DESC);
GO


/* ===== Gộp từ 09_be86_inventory_reconciliation_migration.sql ===== */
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


/* ===== Gộp từ 10_inventory_expiry_alerts_migration.sql ===== */
USE [PharmacyManagementSOA];
GO

IF OBJECT_ID(N'inventory.ExpiryAlertSettings', N'U') IS NULL
BEGIN
    CREATE TABLE inventory.ExpiryAlertSettings (
        BranchId INT NOT NULL,
        LotId BIGINT NOT NULL,
        WarningDays INT NOT NULL,
        UpdatedBy INT NOT NULL,
        UpdatedAt DATETIME2(0) NOT NULL
            CONSTRAINT DF_ExpiryAlertSettings_Updated DEFAULT SYSDATETIME(),
        CONSTRAINT PK_ExpiryAlertSettings PRIMARY KEY (BranchId, LotId),
        CONSTRAINT FK_ExpiryAlertSettings_Branch
            FOREIGN KEY (BranchId) REFERENCES catalog.Branches(BranchId),
        CONSTRAINT FK_ExpiryAlertSettings_Lot
            FOREIGN KEY (LotId) REFERENCES inventory.DrugLots(LotId),
        CONSTRAINT FK_ExpiryAlertSettings_User
            FOREIGN KEY (UpdatedBy) REFERENCES auth.Users(UserId),
        CONSTRAINT CK_ExpiryAlertSettings_WarningDays CHECK (WarningDays > 0)
    );
END;
GO

IF OBJECT_ID(N'inventory.ExpiryAlerts', N'U') IS NULL
BEGIN
    CREATE TABLE inventory.ExpiryAlerts (
        AlertId BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
        AlertCode VARCHAR(30) NOT NULL UNIQUE,
        BranchId INT NOT NULL,
        DrugId INT NOT NULL,
        DrugName NVARCHAR(200) NOT NULL,
        LotId BIGINT NOT NULL,
        LotNumber VARCHAR(60) NOT NULL,
        ExpiryDate DATE NOT NULL,
        DaysRemaining INT NOT NULL,
        RemainingQuantity DECIMAL(18,2) NOT NULL,
        Severity VARCHAR(20) NOT NULL,
        Status VARCHAR(20) NOT NULL,
        Note NVARCHAR(300) NULL,
        ResolvedBy INT NULL,
        DetectedAt DATETIME2(0) NOT NULL,
        UpdatedAt DATETIME2(0) NOT NULL,
        ResolvedAt DATETIME2(0) NULL,
        CONSTRAINT FK_ExpiryAlerts_Branch
            FOREIGN KEY (BranchId) REFERENCES catalog.Branches(BranchId),
        CONSTRAINT FK_ExpiryAlerts_Drug
            FOREIGN KEY (DrugId) REFERENCES catalog.Drugs(DrugId),
        CONSTRAINT FK_ExpiryAlerts_Lot
            FOREIGN KEY (LotId) REFERENCES inventory.DrugLots(LotId),
        CONSTRAINT FK_ExpiryAlerts_ResolvedBy
            FOREIGN KEY (ResolvedBy) REFERENCES auth.Users(UserId),
        CONSTRAINT CK_ExpiryAlerts_Quantity CHECK (RemainingQuantity >= 0),
        CONSTRAINT CK_ExpiryAlerts_Status
            CHECK (Status IN ('DANG_CANH_BAO','DA_XU_LY','BO_QUA')),
        CONSTRAINT CK_ExpiryAlerts_Severity
            CHECK (Severity IN ('DA_HET_HAN','KHAN_CAP','SAP_HET_HAN'))
    );
END;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'inventory.ExpiryAlerts')
      AND name = N'UX_ExpiryAlerts_Open_Branch_Lot'
)
BEGIN
    CREATE UNIQUE INDEX UX_ExpiryAlerts_Open_Branch_Lot
        ON inventory.ExpiryAlerts(BranchId, LotId)
        WHERE Status = 'DANG_CANH_BAO';
END;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.sequences
    WHERE object_id = OBJECT_ID(N'inventory.ExpiryAlertSequence')
)
BEGIN
    CREATE SEQUENCE inventory.ExpiryAlertSequence AS BIGINT START WITH 1 INCREMENT BY 1;
END;
GO


/* ===== Gộp từ 11_inventory_disposals_migration.sql ===== */
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF OBJECT_ID(N'inventory.Disposals', N'U') IS NULL
    THROW 51100, 'inventory.Disposals must exist before applying this migration.', 1;
IF OBJECT_ID(N'inventory.DisposalDetails', N'U') IS NULL
    THROW 51101, 'inventory.DisposalDetails must exist before applying this migration.', 1;

IF COL_LENGTH(N'inventory.Disposals', N'Note') IS NULL
    ALTER TABLE inventory.Disposals ADD Note NVARCHAR(300) NULL;

IF COL_LENGTH(N'inventory.DisposalDetails', N'BeforeQuantity') IS NULL
    ALTER TABLE inventory.DisposalDetails ADD BeforeQuantity DECIMAL(18,2) NULL;
IF COL_LENGTH(N'inventory.DisposalDetails', N'AfterQuantity') IS NULL
    ALTER TABLE inventory.DisposalDetails ADD AfterQuantity DECIMAL(18,2) NULL;
IF COL_LENGTH(N'inventory.DisposalDetails', N'DisposalReason') IS NULL
BEGIN
    ALTER TABLE inventory.DisposalDetails
        ADD DisposalReason NVARCHAR(300) NOT NULL
            CONSTRAINT DF_DisposalDetails_Reason DEFAULT N'LEGACY';
END;
IF COL_LENGTH(N'inventory.DisposalDetails', N'Note') IS NULL
    ALTER TABLE inventory.DisposalDetails ADD Note NVARCHAR(300) NULL;
IF COL_LENGTH(N'inventory.DisposalDetails', N'CreatedAt') IS NULL
BEGIN
    ALTER TABLE inventory.DisposalDetails
        ADD CreatedAt DATETIME2(0) NOT NULL
            CONSTRAINT DF_DisposalDetails_Created DEFAULT SYSDATETIME();
END;

IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = N'CK_DisposalDetails_Balance'
      AND parent_object_id = OBJECT_ID(N'inventory.DisposalDetails')
)
BEGIN
    ALTER TABLE inventory.DisposalDetails WITH CHECK
        ADD CONSTRAINT CK_DisposalDetails_Balance CHECK (
            BeforeQuantity IS NULL OR
            (BeforeQuantity >= QuantityBase AND AfterQuantity >= 0
                AND BeforeQuantity - QuantityBase = AfterQuantity)
        );
END;

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_Disposals_Branch_Date'
      AND object_id = OBJECT_ID(N'inventory.Disposals')
)
    CREATE INDEX IX_Disposals_Branch_Date
        ON inventory.Disposals(BranchId, DisposalDate DESC);

COMMIT TRANSACTION;


PRINT N'Hoàn tất import schema. Chạy 06_compare_schema_readonly.sql để kiểm tra các bảng/cột.';
GO
