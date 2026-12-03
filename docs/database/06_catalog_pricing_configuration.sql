/* Bổ sung schema cho Catalog BE-54 đến BE-60.
   Chạy sau 01_create_tables.sql, 02_seed_data.sql và 05_catalog_api_extensions.sql.
   Không thay đổi schema nền dùng chung. */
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
