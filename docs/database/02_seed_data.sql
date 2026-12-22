/* PHARMACY MANAGEMENT SOA - DỮ LIỆU MẪU CHO DEV/TEST
   Chạy sau 00_import_schema.sql. Script chỉ thêm dữ liệu mẫu, không tạo/sửa schema.
   Có thể chạy lại: các bản ghi danh mục được nhận diện bằng mã duy nhất.
   Tài khoản demo do Auth Dev Seeder tạo từ các biến SEED_*_PASSWORD; không lưu
   password/hash mẫu trong SQL. Giao dịch mẫu chỉ được tạo khi đã có user demo.
*/
USE PharmacyManagementSOA;
GO
SET NOCOUNT ON;
SET XACT_ABORT ON;
SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET QUOTED_IDENTIFIER ON;
SET NUMERIC_ROUNDABORT OFF;

INSERT INTO auth.Roles(RoleCode, RoleName)
SELECT source.RoleCode, source.RoleName
FROM (VALUES
    ('AD', N'Quản trị viên'),
    ('WH', N'Nhân viên kho'),
    ('SP', N'Bán hàng/Dược sĩ')
) AS source(RoleCode, RoleName)
WHERE NOT EXISTS (
    SELECT 1 FROM auth.Roles target WHERE target.RoleCode = source.RoleCode
);

INSERT INTO auth.Permissions(PermissionCode, PermissionName)
SELECT source.PermissionCode, source.PermissionName
FROM (VALUES
    ('USER_MANAGE', N'Quản lý tài khoản'),
    ('CATALOG_MANAGE', N'Quản lý danh mục'),
    ('PURCHASE_MANAGE', N'Quản lý nhập hàng'),
    ('INVENTORY_MANAGE', N'Quản lý kho'),
    ('SALE_CREATE', N'Tạo hóa đơn'),
    ('REPORT_VIEW', N'Xem báo cáo')
) AS source(PermissionCode, PermissionName)
WHERE NOT EXISTS (
    SELECT 1 FROM auth.Permissions target WHERE target.PermissionCode = source.PermissionCode
);

INSERT INTO auth.RolePermissions(RoleId, PermissionId)
SELECT r.RoleId, p.PermissionId
FROM auth.Roles r
CROSS JOIN auth.Permissions p
WHERE (
       r.RoleCode = 'AD'
    OR (r.RoleCode = 'WH' AND p.PermissionCode IN ('PURCHASE_MANAGE','INVENTORY_MANAGE','REPORT_VIEW'))
    OR (r.RoleCode = 'SP' AND p.PermissionCode IN ('SALE_CREATE','REPORT_VIEW'))
)
AND NOT EXISTS (
    SELECT 1
    FROM auth.RolePermissions existing
    WHERE existing.RoleId = r.RoleId AND existing.PermissionId = p.PermissionId
);

INSERT INTO catalog.Branches(BranchCode, BranchName, Address, Phone, BranchType)
SELECT source.BranchCode, source.BranchName, source.Address, source.Phone, source.BranchType
FROM (VALUES
    ('CN000', N'Kho trung tâm', N'Quy Nhơn, Bình Định', '02563880000', 'CENTRAL_WAREHOUSE'),
    ('CN001', N'Nhà thuốc Quy Nhơn', N'TP. Quy Nhơn, Bình Định', '02563881111', 'PHARMACY'),
    ('CN002', N'Nhà thuốc Tuy Phước', N'Tuy Phước, Bình Định', '02563882222', 'PHARMACY')
) AS source(BranchCode, BranchName, Address, Phone, BranchType)
WHERE NOT EXISTS (
    SELECT 1 FROM catalog.Branches target WHERE target.BranchCode = source.BranchCode
);

INSERT INTO auth.UserBranches(UserId, BranchId)
SELECT userRow.UserId, branch.BranchId
FROM auth.Users userRow
CROSS JOIN catalog.Branches branch
WHERE userRow.Username IN ('admin', 'admin.demo')
  AND NOT EXISTS (
      SELECT 1 FROM auth.UserBranches existing
      WHERE existing.UserId = userRow.UserId AND existing.BranchId = branch.BranchId
  );

INSERT INTO auth.UserBranches(UserId, BranchId)
SELECT userRow.UserId, branch.BranchId
FROM auth.Users userRow
JOIN catalog.Branches branch ON branch.BranchCode IN ('CN000','CN001')
WHERE userRow.Username = 'warehouse.demo'
  AND NOT EXISTS (
      SELECT 1 FROM auth.UserBranches existing
      WHERE existing.UserId = userRow.UserId AND existing.BranchId = branch.BranchId
  );

INSERT INTO auth.UserBranches(UserId, BranchId)
SELECT userRow.UserId, branch.BranchId
FROM auth.Users userRow
JOIN catalog.Branches branch ON branch.BranchCode = 'CN001'
WHERE userRow.Username = 'pharmacist.demo'
  AND NOT EXISTS (
      SELECT 1 FROM auth.UserBranches existing
      WHERE existing.UserId = userRow.UserId AND existing.BranchId = branch.BranchId
  );

INSERT INTO catalog.DrugGroups(GroupCode, GroupName, Description)
SELECT source.GroupCode, source.GroupName, source.Description
FROM (VALUES
    ('GRP001', N'Giảm đau - hạ sốt', N'Thuốc giảm đau, hạ sốt'),
    ('GRP002', N'Vitamin và khoáng chất', N'Bổ sung vitamin và khoáng chất'),
    ('GRP003', N'Tiêu hóa', N'Thuốc hỗ trợ tiêu hóa'),
    ('GRP004', N'Kháng sinh', N'Thuốc kháng sinh'),
    ('GRP005', N'Chống dị ứng', N'Thuốc chống dị ứng mẫu'),
    ('GRP006', N'Hô hấp', N'Thuốc hỗ trợ hô hấp mẫu')
) AS source(GroupCode, GroupName, Description)
WHERE NOT EXISTS (
    SELECT 1 FROM catalog.DrugGroups target
    WHERE target.GroupCode = source.GroupCode OR target.GroupName = source.GroupName
);

INSERT INTO catalog.Manufacturers(ManufacturerName, Country)
SELECT source.ManufacturerName, source.Country
FROM (VALUES
    (N'Dược Hậu Giang', N'Việt Nam'),
    (N'Domesc', N'Việt Nam'),
    (N'Imexpharm', N'Việt Nam'),
    (N'Dược phẩm Sao Việt', N'Việt Nam')
) AS source(ManufacturerName, Country)
WHERE NOT EXISTS (
    SELECT 1 FROM catalog.Manufacturers target
    WHERE target.ManufacturerName = source.ManufacturerName
);

INSERT INTO catalog.Units(UnitName, UnitCode)
SELECT source.UnitName, source.UnitCode
FROM (VALUES
    (N'Viên', 'TAB'),
    (N'Vỉ', 'BLISTER'),
    (N'Hộp', 'BOX'),
    (N'Chai', 'BTL'),
    (N'Gói', 'PCK'),
    (N'Ống', 'AMP')
) AS source(UnitName, UnitCode)
WHERE NOT EXISTS (
    SELECT 1 FROM catalog.Units target
    WHERE target.UnitCode = source.UnitCode OR target.UnitName = source.UnitName
);

INSERT INTO catalog.Suppliers(SupplierCode, SupplierName, Phone, Email, Address, TaxCode)
SELECT source.SupplierCode, source.SupplierName, source.Phone, source.Email, source.Address, source.TaxCode
FROM (VALUES
    ('NCC001', N'Công ty Dược phẩm An Khang', '02830000001', 'ankhang@example.local', N'TP. Hồ Chí Minh', '0310000001'),
    ('NCC002', N'Công ty Dược phẩm Bình Minh', '02830000002', 'binhminh@example.local', N'Đà Nẵng', '0400000002'),
    ('NCC003', N'Công ty Dược phẩm Sao Việt', '02830000003', 'saoviet@example.local', N'TP. Hồ Chí Minh', '0310000003'),
    ('NCC004', N'Công ty Dược phẩm Hòa Bình', '02830000004', 'hoabinh@example.local', N'Đà Nẵng', '0400000004')
) AS source(SupplierCode, SupplierName, Phone, Email, Address, TaxCode)
WHERE NOT EXISTS (
    SELECT 1 FROM catalog.Suppliers target WHERE target.SupplierCode = source.SupplierCode
);

INSERT INTO catalog.Customers(CustomerCode, CustomerName, Phone, Email, LoyaltyPoints)
SELECT source.CustomerCode, source.CustomerName, source.Phone, source.Email, source.LoyaltyPoints
FROM (VALUES
    ('KH0001', N'Nguyễn Văn An', '0911000001', 'an@example.local', 20),
    ('KH0002', N'Trần Thị Bình', '0911000002', 'binh@example.local', 0),
    ('KH0003', N'Lê Minh Châu', '0911000003', 'chau@example.local', 5),
    ('KH0004', N'Phạm Quốc Dũng', '0911000004', 'dung@example.local', 0),
    ('KH0005', N'Hoàng Thu Hà', '0911000005', 'ha@example.local', 12),
    ('KH0006', N'Đỗ Gia Huy', '0911000006', 'huy@example.local', 0)
) AS source(CustomerCode, CustomerName, Phone, Email, LoyaltyPoints)
WHERE NOT EXISTS (
    SELECT 1 FROM catalog.Customers target
    WHERE target.CustomerCode = source.CustomerCode OR target.Phone = source.Phone
);

INSERT INTO catalog.Drugs(
    DrugCode, Barcode, DrugName, ActiveIngredient, DrugGroupId, ManufacturerId, BaseUnitId,
    PrescriptionRequired, ControlledDrug, RegistrationNumber, Description
)
SELECT source.DrugCode, source.Barcode, source.DrugName, source.ActiveIngredient,
       drugGroup.DrugGroupId, manufacturer.ManufacturerId, unitRow.UnitId,
       source.PrescriptionRequired, source.ControlledDrug, source.RegistrationNumber, source.Description
FROM (VALUES
    ('THUOC001', '8930000000001', N'Paracetamol 500mg', N'Paracetamol', 'GRP001', N'Dược Hậu Giang', 'TAB', 0, 0, 'VD-10001', N'Thuốc giảm đau, hạ sốt'),
    ('THUOC002', '8930000000002', N'Vitamin C 500mg', N'Acid ascorbic', 'GRP002', N'Domesc', 'TAB', 0, 0, 'VD-10002', N'Vitamin C'),
    ('THUOC003', '8930000000003', N'Amoxicillin 500mg', N'Amoxicillin', 'GRP004', N'Imexpharm', 'TAB', 1, 0, 'VD-10003', N'Thuốc kê đơn - dữ liệu mô phỏng'),
    ('THUOC004', '8930000000004', N'Cetirizine 10mg mẫu', N'Cetirizine', 'GRP005', N'Dược phẩm Sao Việt', 'TAB', 0, 0, 'VD-DEMO-004', N'Thuốc chống dị ứng mẫu'),
    ('THUOC005', '8930000000005', N'Omeprazole 20mg mẫu', N'Omeprazole', 'GRP003', N'Domesc', 'TAB', 0, 0, 'VD-DEMO-005', N'Thuốc hỗ trợ tiêu hóa mẫu'),
    ('THUOC006', '8930000000006', N'Oresol mẫu', N'Glucose, điện giải', 'GRP003', N'Dược phẩm Sao Việt', 'PCK', 0, 0, 'VD-DEMO-006', N'Gói bù nước điện giải mẫu'),
    ('THUOC007', '8930000000007', N'Salbutamol 2mg mẫu', N'Salbutamol', 'GRP006', N'Imexpharm', 'TAB', 1, 0, 'VD-DEMO-007', N'Thuốc kê đơn mẫu'),
    ('THUOC008', '8930000000008', N'Calcium D3 mẫu', N'Calcium, Vitamin D3', 'GRP002', N'Dược Hậu Giang', 'TAB', 0, 0, 'VD-DEMO-008', N'Bổ sung calcium và vitamin D3 mẫu')
) AS source(DrugCode, Barcode, DrugName, ActiveIngredient, GroupCode, ManufacturerName, UnitCode, PrescriptionRequired, ControlledDrug, RegistrationNumber, Description)
JOIN catalog.DrugGroups drugGroup ON drugGroup.GroupCode = source.GroupCode
JOIN catalog.Manufacturers manufacturer ON manufacturer.ManufacturerName = source.ManufacturerName
JOIN catalog.Units unitRow ON unitRow.UnitCode = source.UnitCode
WHERE NOT EXISTS (
    SELECT 1 FROM catalog.Drugs target
    WHERE target.DrugCode = source.DrugCode OR target.Barcode = source.Barcode
);

INSERT INTO catalog.DrugUnitConversions(DrugId, UnitId, ConversionToBase, IsSaleUnit)
SELECT drug.DrugId, unitRow.UnitId, source.ConversionToBase, 1
FROM (VALUES
    ('THUOC001', 'BLISTER', 10),
    ('THUOC001', 'BOX', 100),
    ('THUOC002', 'BLISTER', 10),
    ('THUOC002', 'BOX', 100),
    ('THUOC003', 'BOX', 100),
    ('THUOC004', 'BOX', 30),
    ('THUOC005', 'BOX', 30),
    ('THUOC006', 'BOX', 20),
    ('THUOC007', 'BOX', 100),
    ('THUOC008', 'BOX', 30)
) AS source(DrugCode, UnitCode, ConversionToBase)
JOIN catalog.Drugs drug ON drug.DrugCode = source.DrugCode
JOIN catalog.Units unitRow ON unitRow.UnitCode = source.UnitCode
WHERE NOT EXISTS (
    SELECT 1 FROM catalog.DrugUnitConversions target
    WHERE target.DrugId = drug.DrugId AND target.UnitId = unitRow.UnitId
);

INSERT INTO catalog.BranchDrugSettings(BranchId, DrugId, MinimumStock, SalePrice, IsAvailable)
SELECT branch.BranchId, drug.DrugId, source.MinimumStock, source.SalePrice, 1
FROM (VALUES
    ('THUOC001', 100, 1200),
    ('THUOC002', 50, 1800),
    ('THUOC003', 30, 2500),
    ('THUOC004', 30, 3200),
    ('THUOC005', 25, 2700),
    ('THUOC006', 20, 3800),
    ('THUOC007', 15, 2000),
    ('THUOC008', 30, 4200)
) AS source(DrugCode, MinimumStock, SalePrice)
JOIN catalog.Branches branch ON branch.BranchCode = 'CN001'
JOIN catalog.Drugs drug ON drug.DrugCode = source.DrugCode
WHERE NOT EXISTS (
    SELECT 1 FROM catalog.BranchDrugSettings target
    WHERE target.BranchId = branch.BranchId AND target.DrugId = drug.DrugId
);

INSERT INTO catalog.DrugPrices(BranchId, DrugId, UnitId, SalePrice, EffectiveFrom)
SELECT NULL, drug.DrugId, unitRow.UnitId, source.ChainPrice, CONVERT(date, GETDATE())
FROM (VALUES
    ('THUOC001', 'TAB', 1000),
    ('THUOC001', 'BLISTER', 10000),
    ('THUOC001', 'BOX', 100000),
    ('THUOC002', 'TAB', 1500),
    ('THUOC002', 'BLISTER', 15000),
    ('THUOC002', 'BOX', 150000),
    ('THUOC003', 'TAB', 2200),
    ('THUOC004', 'TAB', 2800),
    ('THUOC004', 'BOX', 84000),
    ('THUOC005', 'TAB', 2300),
    ('THUOC005', 'BOX', 69000),
    ('THUOC006', 'PCK', 3200),
    ('THUOC006', 'BOX', 64000),
    ('THUOC007', 'TAB', 1700),
    ('THUOC007', 'BOX', 170000),
    ('THUOC008', 'TAB', 3900),
    ('THUOC008', 'BOX', 117000)
) AS source(DrugCode, UnitCode, ChainPrice)
JOIN catalog.Drugs drug ON drug.DrugCode = source.DrugCode
JOIN catalog.Units unitRow ON unitRow.UnitCode = source.UnitCode
WHERE NOT EXISTS (
    SELECT 1 FROM catalog.DrugPrices existing
    WHERE existing.BranchId IS NULL
      AND existing.DrugId = drug.DrugId
      AND existing.UnitId = unitRow.UnitId
);

INSERT INTO catalog.DrugPrices(BranchId, DrugId, UnitId, SalePrice, EffectiveFrom)
SELECT branch.BranchId, drug.DrugId, unitRow.UnitId, source.BranchPrice, CONVERT(date, GETDATE())
FROM (VALUES
    ('THUOC001', 'TAB', 1200),
    ('THUOC001', 'BLISTER', 12000),
    ('THUOC001', 'BOX', 120000),
    ('THUOC002', 'TAB', 1800),
    ('THUOC002', 'BLISTER', 18000),
    ('THUOC002', 'BOX', 180000),
    ('THUOC003', 'TAB', 2500),
    ('THUOC004', 'TAB', 3200),
    ('THUOC004', 'BOX', 96000),
    ('THUOC005', 'TAB', 2700),
    ('THUOC005', 'BOX', 81000),
    ('THUOC006', 'PCK', 3800),
    ('THUOC006', 'BOX', 76000),
    ('THUOC007', 'TAB', 2000),
    ('THUOC007', 'BOX', 200000),
    ('THUOC008', 'TAB', 4200),
    ('THUOC008', 'BOX', 126000)
) AS source(DrugCode, UnitCode, BranchPrice)
JOIN catalog.Branches branch ON branch.BranchCode = 'CN001'
JOIN catalog.Drugs drug ON drug.DrugCode = source.DrugCode
JOIN catalog.Units unitRow ON unitRow.UnitCode = source.UnitCode
WHERE NOT EXISTS (
    SELECT 1 FROM catalog.DrugPrices existing
    WHERE existing.BranchId = branch.BranchId
      AND existing.DrugId = drug.DrugId
      AND existing.UnitId = unitRow.UnitId
);

INSERT INTO catalog.BranchDrugSettings(BranchId, DrugId, MinimumStock, SalePrice, IsAvailable)
SELECT branch.BranchId, drug.DrugId, source.MinimumStock, source.SalePrice, 1
FROM (VALUES
    ('THUOC001', 80, 1250),
    ('THUOC002', 40, 1850),
    ('THUOC003', 20, 2600),
    ('THUOC004', 25, 3300),
    ('THUOC005', 20, 2750),
    ('THUOC006', 20, 3900),
    ('THUOC007', 15, 2050),
    ('THUOC008', 25, 4300)
) AS source(DrugCode, MinimumStock, SalePrice)
JOIN catalog.Branches branch ON branch.BranchCode = 'CN002'
JOIN catalog.Drugs drug ON drug.DrugCode = source.DrugCode
WHERE NOT EXISTS (
    SELECT 1 FROM catalog.BranchDrugSettings target
    WHERE target.BranchId = branch.BranchId AND target.DrugId = drug.DrugId
);

INSERT INTO catalog.DrugPrices(BranchId, DrugId, UnitId, SalePrice, EffectiveFrom)
SELECT branch.BranchId, drug.DrugId, unitRow.UnitId, source.BranchPrice, CONVERT(date, GETDATE())
FROM (VALUES
    ('THUOC001', 'TAB', 1250),
    ('THUOC001', 'BLISTER', 12500),
    ('THUOC001', 'BOX', 125000),
    ('THUOC002', 'TAB', 1850),
    ('THUOC002', 'BLISTER', 18500),
    ('THUOC002', 'BOX', 185000),
    ('THUOC003', 'TAB', 2600),
    ('THUOC004', 'TAB', 3300),
    ('THUOC004', 'BOX', 99000),
    ('THUOC005', 'TAB', 2750),
    ('THUOC005', 'BOX', 82500),
    ('THUOC006', 'PCK', 3900),
    ('THUOC006', 'BOX', 78000),
    ('THUOC007', 'TAB', 2050),
    ('THUOC007', 'BOX', 205000),
    ('THUOC008', 'TAB', 4300),
    ('THUOC008', 'BOX', 129000)
) AS source(DrugCode, UnitCode, BranchPrice)
JOIN catalog.Branches branch ON branch.BranchCode = 'CN002'
JOIN catalog.Drugs drug ON drug.DrugCode = source.DrugCode
JOIN catalog.Units unitRow ON unitRow.UnitCode = source.UnitCode
WHERE NOT EXISTS (
    SELECT 1 FROM catalog.DrugPrices existing
    WHERE existing.BranchId = branch.BranchId
      AND existing.DrugId = drug.DrugId
      AND existing.UnitId = unitRow.UnitId
      AND existing.EffectiveFrom = CONVERT(date, GETDATE())
);

INSERT INTO sales.Promotions(PromotionCode, PromotionName, DiscountPercent, StartDate, EndDate, IsActive)
SELECT 'PROMO-DEMO-10', N'Khuyến mãi mẫu 10%', 10, CONVERT(date, GETDATE()),
       DATEADD(YEAR, 1, CONVERT(date, GETDATE())), 1
WHERE NOT EXISTS (
    SELECT 1 FROM sales.Promotions WHERE PromotionCode = 'PROMO-DEMO-10'
);

INSERT INTO sales.Promotions(PromotionCode, PromotionName, DiscountPercent, StartDate, EndDate, IsActive)
SELECT 'PROMO-DEMO-15', N'Khuyến mãi mẫu 15%', 15, DATEADD(DAY, -30, CONVERT(date, GETDATE())),
       DATEADD(DAY, 90, CONVERT(date, GETDATE())), 1
WHERE NOT EXISTS (
    SELECT 1 FROM sales.Promotions WHERE PromotionCode = 'PROMO-DEMO-15'
);
GO

DECLARE @DemoBranchId INT = (SELECT BranchId FROM catalog.Branches WHERE BranchCode = 'CN001');
DECLARE @WarehouseUserId INT = (SELECT UserId FROM auth.Users WHERE Username = 'warehouse.demo');
DECLARE @PharmacistUserId INT = (SELECT UserId FROM auth.Users WHERE Username = 'pharmacist.demo');
DECLARE @SupplierId INT = (SELECT SupplierId FROM catalog.Suppliers WHERE SupplierCode = 'NCC001');
DECLARE @Drug1 INT = (SELECT DrugId FROM catalog.Drugs WHERE DrugCode = 'THUOC001');
DECLARE @Drug2 INT = (SELECT DrugId FROM catalog.Drugs WHERE DrugCode = 'THUOC002');
DECLARE @Drug3 INT = (SELECT DrugId FROM catalog.Drugs WHERE DrugCode = 'THUOC003');

IF NOT EXISTS (SELECT 1 FROM purchase.PurchaseReceipts WHERE ReceiptCode = 'PN-DEMO-001')
   AND @DemoBranchId IS NOT NULL AND @WarehouseUserId IS NOT NULL AND @SupplierId IS NOT NULL
   AND @Drug1 IS NOT NULL AND @Drug2 IS NOT NULL AND @Drug3 IS NOT NULL
   AND NOT EXISTS (
       SELECT 1 FROM inventory.DrugLots
       WHERE BranchId = @DemoBranchId
         AND LotNumber IN ('LOT-PARA-01','LOT-PARA-02','LOT-VITC-01','LOT-AMOX-01')
   )
BEGIN
    BEGIN TRY
        BEGIN TRANSACTION;

        INSERT INTO purchase.PurchaseReceipts(
            ReceiptCode, SupplierId, BranchId, CreatedBy, ApprovedBy, Status, TotalAmount, Note
        )
        VALUES (
            'PN-DEMO-001', @SupplierId, @DemoBranchId, @WarehouseUserId, @WarehouseUserId,
            'APPROVED', 2195000, N'Phiếu nhập mẫu đã duyệt'
        );
        DECLARE @ReceiptId BIGINT = CONVERT(BIGINT, SCOPE_IDENTITY());

        INSERT INTO purchase.PurchaseReceiptDetails(
            PurchaseReceiptId, DrugId, LotNumber, ExpiryDate, ManufactureDate, QuantityBase, UnitCostBase
        )
        VALUES
            (@ReceiptId, @Drug1, 'LOT-PARA-01', DATEADD(MONTH, 18, CONVERT(date, GETDATE())), DATEADD(MONTH, -2, CONVERT(date, GETDATE())), 1000, 700),
            (@ReceiptId, @Drug1, 'LOT-PARA-02', DATEADD(MONTH, 8, CONVERT(date, GETDATE())), DATEADD(MONTH, -4, CONVERT(date, GETDATE())), 500, 650),
            (@ReceiptId, @Drug2, 'LOT-VITC-01', DATEADD(MONTH, 24, CONVERT(date, GETDATE())), DATEADD(MONTH, -1, CONVERT(date, GETDATE())), 800, 900),
            (@ReceiptId, @Drug3, 'LOT-AMOX-01', DATEADD(MONTH, 12, CONVERT(date, GETDATE())), DATEADD(MONTH, -3, CONVERT(date, GETDATE())), 300, 1500);

        INSERT INTO inventory.DrugLots(
            BranchId, DrugId, PurchaseReceiptDetailId, LotNumber, ManufactureDate, ExpiryDate, UnitCostBase
        )
        SELECT @DemoBranchId, detail.DrugId, detail.PurchaseReceiptDetailId, detail.LotNumber,
               detail.ManufactureDate, detail.ExpiryDate, detail.UnitCostBase
        FROM purchase.PurchaseReceiptDetails detail
        WHERE detail.PurchaseReceiptId = @ReceiptId;

        INSERT INTO inventory.StockByLot(LotId, QuantityBase)
        SELECT lot.LotId, detail.QuantityBase
        FROM inventory.DrugLots lot
        JOIN purchase.PurchaseReceiptDetails detail
          ON detail.PurchaseReceiptDetailId = lot.PurchaseReceiptDetailId
        WHERE detail.PurchaseReceiptId = @ReceiptId;

        INSERT INTO inventory.StockLedger(
            BranchId, DrugId, LotId, TransactionType, ReferenceType, ReferenceId,
            QuantityChange, UnitCostBase, CreatedBy, Note
        )
        SELECT lot.BranchId, lot.DrugId, lot.LotId, 'PURCHASE_IN', 'PURCHASE_RECEIPT',
               @ReceiptId, detail.QuantityBase, lot.UnitCostBase, @WarehouseUserId,
               N'Tồn đầu kỳ từ phiếu nhập mẫu'
        FROM inventory.DrugLots lot
        JOIN purchase.PurchaseReceiptDetails detail
          ON detail.PurchaseReceiptDetailId = lot.PurchaseReceiptDetailId
        WHERE detail.PurchaseReceiptId = @ReceiptId;

        IF @PharmacistUserId IS NOT NULL
           AND NOT EXISTS (
               SELECT 1 FROM sales.Shifts
               WHERE BranchId = @DemoBranchId AND UserId = @PharmacistUserId AND Status = 'OPEN'
           )
        BEGIN
            INSERT INTO sales.Shifts(BranchId, UserId, OpeningCash, Status)
            VALUES (@DemoBranchId, @PharmacistUserId, 500000, 'OPEN');
        END;

        INSERT INTO auth.AuditLogs(UserId, BranchId, ActionCode, EntityName, EntityId, Details)
        VALUES (@WarehouseUserId, @DemoBranchId, 'SEED_DATA', 'PurchaseReceipts', @ReceiptId, N'Tạo dữ liệu mẫu ban đầu');

        COMMIT TRANSACTION;
        PRINT N'Đã thêm giao dịch mẫu nhập kho.';
    END TRY
    BEGIN CATCH
        IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
        THROW;
    END CATCH;
END
ELSE IF @WarehouseUserId IS NULL
BEGIN
    PRINT N'Đã thêm danh mục mẫu; bỏ qua giao dịch mẫu vì chưa có warehouse.demo. Hãy cấu hình Auth Dev Seeder rồi chạy lại script nếu cần.';
END
ELSE
BEGIN
    PRINT N'Đã bỏ qua giao dịch mẫu vì phiếu/lô đã tồn tại hoặc còn thiếu dữ liệu tham chiếu.';
END;
GO

/* Fixture bổ sung tồn kho tại kho trung tâm và chi nhánh CN002.
   Dùng tồn trung tâm để tạo yêu cầu/chuyển kho qua HTTP; nhiều hạn dùng để
   kiểm tra phân bổ FEFO độc lập ở CN002. */
DECLARE @AdminUserId INT = (SELECT TOP 1 UserId FROM auth.Users WHERE Username IN ('admin', 'admin.demo') ORDER BY CASE WHEN Username = 'admin' THEN 0 ELSE 1 END);
DECLARE @FixtureWarehouseUserId INT = (SELECT UserId FROM auth.Users WHERE Username = 'warehouse.demo');
DECLARE @FixtureSupplierId INT = (SELECT SupplierId FROM catalog.Suppliers WHERE SupplierCode = 'NCC001');
DECLARE @FixtureReceipts TABLE (
    PurchaseReceiptId BIGINT NOT NULL,
    ReceiptCode VARCHAR(30) NOT NULL
);
DECLARE @FixtureLines TABLE (
    ReceiptCode VARCHAR(30) NOT NULL,
    DrugCode VARCHAR(30) NOT NULL,
    LotNumber VARCHAR(60) NOT NULL,
    ExpiryMonths INT NOT NULL,
    ManufactureMonthsAgo INT NOT NULL,
    QuantityBase DECIMAL(18,2) NOT NULL,
    UnitCostBase DECIMAL(18,2) NOT NULL,
    IsBlocked BIT NOT NULL
);

INSERT INTO @FixtureLines(
    ReceiptCode, DrugCode, LotNumber, ExpiryMonths, ManufactureMonthsAgo, QuantityBase, UnitCostBase, IsBlocked
)
VALUES
    ('PN-DEMO-CENTRAL-001', 'THUOC001', 'LOT-CENTRAL-PARA-01', 4, 2, 300, 700, 0),
    ('PN-DEMO-CENTRAL-001', 'THUOC001', 'LOT-CENTRAL-PARA-02', 14, 4, 500, 650, 0),
    ('PN-DEMO-CENTRAL-001', 'THUOC002', 'LOT-CENTRAL-VITC-01', 20, 1, 200, 900, 0),
    ('PN-DEMO-CENTRAL-001', 'THUOC004', 'LOT-CENTRAL-CET-01', 14, 2, 300, 1800, 0),
    ('PN-DEMO-CENTRAL-001', 'THUOC005', 'LOT-CENTRAL-OME-01', 16, 3, 200, 1500, 0),
    ('PN-DEMO-CENTRAL-001', 'THUOC006', 'LOT-CENTRAL-ORS-01', 18, 1, 150, 2000, 0),
    ('PN-DEMO-CENTRAL-001', 'THUOC007', 'LOT-CENTRAL-SAL-01', 18, 2, 100, 900, 0),
    ('PN-DEMO-CENTRAL-001', 'THUOC008', 'LOT-CENTRAL-CAL-01', 20, 1, 200, 1400, 0),
    ('PN-DEMO-CN002-001', 'THUOC001', 'LOT-CN002-PARA-01', 3, 2, 200, 700, 0),
    ('PN-DEMO-CN002-001', 'THUOC001', 'LOT-CN002-PARA-02', 11, 4, 400, 650, 0),
    ('PN-DEMO-CN002-001', 'THUOC003', 'LOT-CN002-AMOX-01', 12, 3, 100, 1500, 0),
    ('PN-DEMO-CN002-001', 'THUOC002', 'LOT-CN002-VITC-BLOCKED', 15, 2, 50, 900, 1),
    ('PN-DEMO-CN002-001', 'THUOC004', 'LOT-CN002-CET-01', 12, 2, 150, 1900, 0),
    ('PN-DEMO-CN002-001', 'THUOC005', 'LOT-CN002-OME-01', 15, 3, 150, 1600, 0),
    ('PN-DEMO-CN002-001', 'THUOC006', 'LOT-CN002-ORS-01', 16, 1, 100, 2200, 0),
    ('PN-DEMO-CN002-001', 'THUOC007', 'LOT-CN002-SAL-01', 18, 2, 80, 1000, 0),
    ('PN-DEMO-CN002-001', 'THUOC008', 'LOT-CN002-CAL-01', 18, 1, 150, 1500, 0),
    ('PN-DEMO-CN001-EXP-001', 'THUOC001', 'LOT-CN001-PARA-01', 5, 2, 200, 700, 0),
    ('PN-DEMO-CN001-EXP-001', 'THUOC001', 'LOT-CN001-PARA-02', 13, 4, 300, 650, 0),
    ('PN-DEMO-CN001-EXP-001', 'THUOC002', 'LOT-CN001-VITC-EXPIRED', -1, 5, 20, 900, 0),
    ('PN-DEMO-CN001-EXP-001', 'THUOC007', 'LOT-CN001-SAL-01', 18, 2, 80, 900, 0),
    ('PN-DEMO-CN001-EXP-001', 'THUOC008', 'LOT-CN001-CAL-LOW', 16, 2, 10, 1400, 0);

IF @FixtureSupplierId IS NOT NULL AND @FixtureWarehouseUserId IS NOT NULL AND @AdminUserId IS NOT NULL
   AND EXISTS (SELECT 1 FROM catalog.Branches WHERE BranchCode = 'CN000')
   AND EXISTS (SELECT 1 FROM catalog.Branches WHERE BranchCode = 'CN002')
BEGIN
    BEGIN TRY
        BEGIN TRANSACTION;

        INSERT INTO purchase.PurchaseReceipts(
            ReceiptCode, SupplierId, BranchId, CreatedBy, ApprovedBy, Status, TotalAmount, Note
        )
        OUTPUT inserted.PurchaseReceiptId, inserted.ReceiptCode
            INTO @FixtureReceipts(PurchaseReceiptId, ReceiptCode)
        SELECT source.ReceiptCode, @FixtureSupplierId, branch.BranchId, source.CreatedBy, source.CreatedBy,
               'APPROVED', source.TotalAmount, source.Note
        FROM (VALUES
            ('PN-DEMO-CENTRAL-001', 'CN000', @FixtureWarehouseUserId, 2225000, N'Phiếu nhập mẫu kho trung tâm phục vụ test chuyển kho và FEFO'),
            ('PN-DEMO-CN002-001', 'CN002', @AdminUserId, 1645000, N'Phiếu nhập mẫu CN002 phục vụ test tồn kho, FEFO và lô bị khóa'),
            ('PN-DEMO-CN001-EXP-001', 'CN001', @FixtureWarehouseUserId, 439000, N'Phiếu nhập mẫu CN001 phục vụ test FEFO, cận date, hết hạn và tồn thấp')
        ) AS source(ReceiptCode, BranchCode, CreatedBy, TotalAmount, Note)
        JOIN catalog.Branches branch ON branch.BranchCode = source.BranchCode
        WHERE NOT EXISTS (
            SELECT 1 FROM purchase.PurchaseReceipts existing
            WHERE existing.ReceiptCode = source.ReceiptCode
        );

        INSERT INTO purchase.PurchaseReceiptDetails(
            PurchaseReceiptId, DrugId, LotNumber, ExpiryDate, ManufactureDate, QuantityBase, UnitCostBase
        )
        SELECT receipt.PurchaseReceiptId, drug.DrugId, line.LotNumber,
               DATEADD(MONTH, line.ExpiryMonths, CONVERT(date, GETDATE())),
               DATEADD(MONTH, -line.ManufactureMonthsAgo, CONVERT(date, GETDATE())),
               line.QuantityBase, line.UnitCostBase
        FROM @FixtureReceipts receipt
        JOIN @FixtureLines line ON line.ReceiptCode = receipt.ReceiptCode
        JOIN catalog.Drugs drug ON drug.DrugCode = line.DrugCode;

        INSERT INTO inventory.DrugLots(
            BranchId, DrugId, PurchaseReceiptDetailId, LotNumber, ManufactureDate, ExpiryDate, UnitCostBase, IsBlocked
        )
        SELECT branch.BranchId, detail.DrugId, detail.PurchaseReceiptDetailId, detail.LotNumber,
               detail.ManufactureDate, detail.ExpiryDate, detail.UnitCostBase, line.IsBlocked
        FROM @FixtureReceipts receipt
        JOIN purchase.PurchaseReceiptDetails detail
          ON detail.PurchaseReceiptId = receipt.PurchaseReceiptId
        JOIN purchase.PurchaseReceipts header ON header.PurchaseReceiptId = detail.PurchaseReceiptId
        JOIN catalog.Branches branch ON branch.BranchId = header.BranchId
        JOIN @FixtureLines line
          ON line.ReceiptCode = receipt.ReceiptCode AND line.LotNumber = detail.LotNumber;

        INSERT INTO inventory.StockByLot(LotId, QuantityBase)
        SELECT lot.LotId, detail.QuantityBase
        FROM @FixtureReceipts receipt
        JOIN purchase.PurchaseReceiptDetails detail
          ON detail.PurchaseReceiptId = receipt.PurchaseReceiptId
        JOIN inventory.DrugLots lot
          ON lot.PurchaseReceiptDetailId = detail.PurchaseReceiptDetailId;

        INSERT INTO inventory.StockLedger(
            BranchId, DrugId, LotId, TransactionType, ReferenceType, ReferenceId,
            QuantityChange, UnitCostBase, CreatedBy, Note
        )
        SELECT lot.BranchId, lot.DrugId, lot.LotId, 'PURCHASE_IN', 'PURCHASE_RECEIPT',
               receipt.PurchaseReceiptId, detail.QuantityBase, lot.UnitCostBase,
               header.CreatedBy, N'Tồn mẫu bổ sung phục vụ kiểm thử tích hợp'
        FROM @FixtureReceipts receipt
        JOIN purchase.PurchaseReceipts header ON header.PurchaseReceiptId = receipt.PurchaseReceiptId
        JOIN purchase.PurchaseReceiptDetails detail
          ON detail.PurchaseReceiptId = receipt.PurchaseReceiptId
        JOIN inventory.DrugLots lot
          ON lot.PurchaseReceiptDetailId = detail.PurchaseReceiptDetailId;

        COMMIT TRANSACTION;
        PRINT N'Đã thêm tồn mẫu cho kho trung tâm và CN002.';
    END TRY
    BEGIN CATCH
        IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
        THROW;
    END CATCH;
END
ELSE
BEGIN
    PRINT N'Đã bỏ qua tồn mẫu bổ sung vì thiếu supplier.demo, tài khoản demo hoặc chi nhánh CN000/CN002.';
END;
GO

/* Thêm dữ liệu trạng thái chờ/draft cho Purchase, yêu cầu chuyển kho,
   kiểm kê và hủy hàng. Các bản ghi này không tự trừ/cộng tồn. */
DECLARE @SeedAdminUserId INT = (SELECT TOP 1 UserId FROM auth.Users WHERE Username IN ('admin', 'admin.demo') ORDER BY CASE WHEN Username = 'admin' THEN 0 ELSE 1 END);
DECLARE @SeedWarehouseUserId INT = (SELECT UserId FROM auth.Users WHERE Username = 'warehouse.demo');
DECLARE @SeedPharmacistUserId INT = (SELECT UserId FROM auth.Users WHERE Username = 'pharmacist.demo');
DECLARE @SeedSupplierId INT = (SELECT SupplierId FROM catalog.Suppliers WHERE SupplierCode = 'NCC001');
DECLARE @SeedOrders TABLE (PurchaseOrderId BIGINT NOT NULL, OrderCode VARCHAR(30) NOT NULL);
DECLARE @SeedOrderLines TABLE (
    OrderCode VARCHAR(30) NOT NULL,
    DrugCode VARCHAR(30) NOT NULL,
    QuantityBase DECIMAL(18,2) NOT NULL,
    ExpectedUnitCost DECIMAL(18,2) NOT NULL
);
DECLARE @SeedReceipts TABLE (PurchaseReceiptId BIGINT NOT NULL, ReceiptCode VARCHAR(30) NOT NULL);
DECLARE @SeedReturns TABLE (SupplierReturnId BIGINT NOT NULL, ReturnCode VARCHAR(30) NOT NULL);
DECLARE @SeedRequests TABLE (RequestId BIGINT NOT NULL, RequestCode VARCHAR(30) NOT NULL);
DECLARE @SeedRequestLines TABLE (
    RequestCode VARCHAR(30) NOT NULL,
    DrugCode VARCHAR(30) NOT NULL,
    LotNumber VARCHAR(60) NOT NULL,
    RequestedQuantity DECIMAL(18,2) NOT NULL
);
DECLARE @SeedStocktakes TABLE (StocktakeId BIGINT NOT NULL, StocktakeCode VARCHAR(30) NOT NULL);

INSERT INTO @SeedOrderLines(OrderCode, DrugCode, QuantityBase, ExpectedUnitCost)
VALUES
    ('PO-DEMO-DRAFT-001', 'THUOC001', 300, 700),
    ('PO-DEMO-DRAFT-001', 'THUOC004', 100, 1800),
    ('PO-DEMO-SUBMITTED-001', 'THUOC002', 250, 900),
    ('PO-DEMO-SUBMITTED-001', 'THUOC005', 100, 1500),
    ('PO-DEMO-APPROVED-001', 'THUOC006', 200, 2000),
    ('PO-DEMO-APPROVED-001', 'THUOC008', 100, 1400),
    ('PO-DEMO-CANCELLED-001', 'THUOC003', 100, 1500);

INSERT INTO @SeedRequestLines(RequestCode, DrugCode, LotNumber, RequestedQuantity)
VALUES
    ('TRQ-DEMO-CN001-001', 'THUOC001', 'LOT-CENTRAL-PARA-01', 20),
    ('TRQ-DEMO-CN001-001', 'THUOC002', 'LOT-CENTRAL-VITC-01', 10);

IF @SeedSupplierId IS NOT NULL AND @SeedAdminUserId IS NOT NULL AND @SeedWarehouseUserId IS NOT NULL
   AND (SELECT COUNT(*) FROM catalog.Branches WHERE BranchCode IN ('CN000','CN001','CN002')) = 3
BEGIN
    BEGIN TRY
        BEGIN TRANSACTION;

        IF NOT EXISTS (
            SELECT 1 FROM sales.Shifts
            WHERE UserId = @SeedPharmacistUserId
              AND BranchId = (SELECT BranchId FROM catalog.Branches WHERE BranchCode = 'CN001')
              AND Status = 'OPEN'
        )
        AND @SeedPharmacistUserId IS NOT NULL
        BEGIN
            INSERT INTO sales.Shifts(BranchId, UserId, OpeningCash, Status)
            SELECT BranchId, @SeedPharmacistUserId, 250000, 'OPEN'
            FROM catalog.Branches
            WHERE BranchCode = 'CN001';
        END;

        INSERT INTO purchase.PurchaseOrders(OrderCode, SupplierId, BranchId, CreatedBy, Status, Note)
        OUTPUT inserted.PurchaseOrderId, inserted.OrderCode INTO @SeedOrders(PurchaseOrderId, OrderCode)
        SELECT source.OrderCode, @SeedSupplierId, branch.BranchId, source.CreatedBy, source.Status, source.Note
        FROM (VALUES
            ('PO-DEMO-DRAFT-001', 'CN001', @SeedWarehouseUserId, 'DRAFT', N'Đơn đặt hàng mẫu ở trạng thái nháp'),
            ('PO-DEMO-SUBMITTED-001', 'CN001', @SeedWarehouseUserId, 'SUBMITTED', N'Đơn đặt hàng mẫu chờ duyệt'),
            ('PO-DEMO-APPROVED-001', 'CN002', @SeedAdminUserId, 'APPROVED', N'Đơn đặt hàng mẫu đã duyệt'),
            ('PO-DEMO-CANCELLED-001', 'CN002', @SeedAdminUserId, 'CANCELLED', N'Đơn đặt hàng mẫu đã hủy')
        ) AS source(OrderCode, BranchCode, CreatedBy, Status, Note)
        JOIN catalog.Branches branch ON branch.BranchCode = source.BranchCode
        WHERE NOT EXISTS (
            SELECT 1 FROM purchase.PurchaseOrders existing WHERE existing.OrderCode = source.OrderCode
        );

        INSERT INTO purchase.PurchaseOrderDetails(PurchaseOrderId, DrugId, QuantityBase, ExpectedUnitCost)
        SELECT orders.PurchaseOrderId, drug.DrugId, lines.QuantityBase, lines.ExpectedUnitCost
        FROM @SeedOrders orders
        JOIN @SeedOrderLines lines ON lines.OrderCode = orders.OrderCode
        JOIN catalog.Drugs drug ON drug.DrugCode = lines.DrugCode;

        INSERT INTO purchase.PurchaseReceipts(
            ReceiptCode, PurchaseOrderId, SupplierId, BranchId, CreatedBy, Status, TotalAmount, Note
        )
        OUTPUT inserted.PurchaseReceiptId, inserted.ReceiptCode INTO @SeedReceipts(PurchaseReceiptId, ReceiptCode)
        SELECT 'PN-DEMO-SUBMITTED-001', orders.PurchaseOrderId, @SeedSupplierId, branch.BranchId,
               @SeedWarehouseUserId, 'SUBMITTED', 90000, N'Phiếu nhập mẫu chờ duyệt, chưa sinh tồn kho'
        FROM purchase.PurchaseOrders orders
        JOIN catalog.Branches branch ON branch.BranchCode = 'CN001'
        WHERE orders.OrderCode = 'PO-DEMO-SUBMITTED-001'
          AND NOT EXISTS (
              SELECT 1 FROM purchase.PurchaseReceipts existing
              WHERE existing.ReceiptCode = 'PN-DEMO-SUBMITTED-001'
          );

        INSERT INTO purchase.PurchaseReceiptDetails(
            PurchaseReceiptId, DrugId, LotNumber, ExpiryDate, ManufactureDate, QuantityBase, UnitCostBase
        )
        SELECT receipt.PurchaseReceiptId, drug.DrugId, source.LotNumber,
               DATEADD(MONTH, 12, CONVERT(date, GETDATE())),
               DATEADD(MONTH, -2, CONVERT(date, GETDATE())), source.QuantityBase, source.UnitCostBase
        FROM @SeedReceipts receipt
        JOIN (VALUES
            ('THUOC002', 'LOT-PO-PENDING-VITC', 50, 900),
            ('THUOC005', 'LOT-PO-PENDING-OME', 30, 1500)
        ) AS source(DrugCode, LotNumber, QuantityBase, UnitCostBase) ON 1 = 1
        JOIN catalog.Drugs drug ON drug.DrugCode = source.DrugCode;

        INSERT INTO purchase.SupplierReturns(ReturnCode, SupplierId, BranchId, CreatedBy, Status, Reason)
        OUTPUT inserted.SupplierReturnId, inserted.ReturnCode INTO @SeedReturns(SupplierReturnId, ReturnCode)
        SELECT source.ReturnCode, @SeedSupplierId, branch.BranchId, source.CreatedBy,
               source.Status, source.Reason
        FROM (VALUES
            ('RMA-DEMO-DRAFT-001', 'CN001', @SeedWarehouseUserId, 'DRAFT', N'Bao bì lỗi - phiếu mẫu chờ xử lý'),
            ('RMA-DEMO-CANCELLED-001', 'CN002', @SeedAdminUserId, 'CANCELLED', N'Phiếu trả mẫu đã hủy')
        ) AS source(ReturnCode, BranchCode, CreatedBy, Status, Reason)
        JOIN catalog.Branches branch ON branch.BranchCode = source.BranchCode
        WHERE NOT EXISTS (
            SELECT 1 FROM purchase.SupplierReturns existing WHERE existing.ReturnCode = source.ReturnCode
        );

        INSERT INTO purchase.SupplierReturnDetails(SupplierReturnId, LotId, QuantityBase, UnitCostBase)
        SELECT returns.SupplierReturnId, lot.LotId, 5, lot.UnitCostBase
        FROM @SeedReturns returns
        JOIN inventory.DrugLots lot ON lot.LotNumber = 'LOT-CN001-PARA-01'
        JOIN catalog.Branches branch ON branch.BranchId = lot.BranchId AND branch.BranchCode = 'CN001'
        JOIN inventory.StockByLot stock ON stock.LotId = lot.LotId AND stock.QuantityBase >= 5
        WHERE returns.ReturnCode = 'RMA-DEMO-DRAFT-001';

        INSERT INTO purchase.SupplierReturnDetails(SupplierReturnId, LotId, QuantityBase, UnitCostBase)
        SELECT returns.SupplierReturnId, lot.LotId, 3, lot.UnitCostBase
        FROM @SeedReturns returns
        JOIN inventory.DrugLots lot ON lot.LotNumber = 'LOT-CN002-PARA-01'
        JOIN catalog.Branches branch ON branch.BranchId = lot.BranchId AND branch.BranchCode = 'CN002'
        JOIN inventory.StockByLot stock ON stock.LotId = lot.LotId AND stock.QuantityBase >= 3
        WHERE returns.ReturnCode = 'RMA-DEMO-CANCELLED-001';

        INSERT INTO purchase.SupplierPayments(PaymentCode, SupplierId, BranchId, PaidBy, Amount, PaymentMethod, Note)
        SELECT source.PaymentCode, @SeedSupplierId, branch.BranchId, source.PaidBy,
               source.Amount, source.PaymentMethod, source.Note
        FROM (VALUES
            ('PAY-DEMO-CN001-001', 'CN001', @SeedWarehouseUserId, 150000, 'BANK_TRANSFER', N'Thanh toán mẫu chi nhánh CN001'),
            ('PAY-DEMO-CN002-001', 'CN002', @SeedAdminUserId, 75000, 'CASH', N'Thanh toán mẫu chi nhánh CN002')
        ) AS source(PaymentCode, BranchCode, PaidBy, Amount, PaymentMethod, Note)
        JOIN catalog.Branches branch ON branch.BranchCode = source.BranchCode
        WHERE NOT EXISTS (
            SELECT 1 FROM purchase.SupplierPayments existing WHERE existing.PaymentCode = source.PaymentCode
        );

        INSERT INTO inventory.StockTransferRequests(
            RequestCode, RequestingBranchId, SourceBranchId, Status, Note, CreatedBy
        )
        OUTPUT inserted.RequestId, inserted.RequestCode INTO @SeedRequests(RequestId, RequestCode)
        SELECT 'TRQ-DEMO-CN001-001', requesting.BranchId, source.BranchId, 'REQUESTED',
               N'Yêu cầu mẫu chờ duyệt qua HTTP; nguồn CN000 cấp cho CN001', @SeedWarehouseUserId
        FROM catalog.Branches requesting
        CROSS JOIN catalog.Branches source
        WHERE requesting.BranchCode = 'CN001'
          AND source.BranchCode = 'CN000'
          AND NOT EXISTS (
              SELECT 1 FROM inventory.StockTransferRequests existing
              WHERE existing.RequestCode = 'TRQ-DEMO-CN001-001'
          )
          AND EXISTS (
              SELECT 1 FROM inventory.DrugLots lot
              JOIN inventory.StockByLot stock ON stock.LotId = lot.LotId
              JOIN catalog.Branches branch ON branch.BranchId = lot.BranchId
              WHERE branch.BranchCode = 'CN000'
                AND lot.LotNumber = 'LOT-CENTRAL-PARA-01'
                AND stock.QuantityBase >= 20
          )
          AND EXISTS (
              SELECT 1 FROM inventory.DrugLots lot
              JOIN inventory.StockByLot stock ON stock.LotId = lot.LotId
              JOIN catalog.Branches branch ON branch.BranchId = lot.BranchId
              WHERE branch.BranchCode = 'CN000'
                AND lot.LotNumber = 'LOT-CENTRAL-VITC-01'
                AND stock.QuantityBase >= 10
          );

        INSERT INTO inventory.StockTransferRequestDetails(RequestId, DrugId, RequestedLotId, RequestedQuantity)
        SELECT requests.RequestId, drug.DrugId, lot.LotId, lines.RequestedQuantity
        FROM @SeedRequests requests
        JOIN @SeedRequestLines lines ON lines.RequestCode = requests.RequestCode
        JOIN catalog.Drugs drug ON drug.DrugCode = lines.DrugCode
        JOIN inventory.DrugLots lot ON lot.LotNumber = lines.LotNumber
        JOIN catalog.Branches source ON source.BranchId = lot.BranchId AND source.BranchCode = 'CN000';

        INSERT INTO inventory.Stocktakes(StocktakeCode, BranchId, CreatedBy, Status)
        OUTPUT inserted.StocktakeId, inserted.StocktakeCode INTO @SeedStocktakes(StocktakeId, StocktakeCode)
        SELECT source.StocktakeCode, branch.BranchId, source.CreatedBy, 'DRAFT'
        FROM (VALUES
            ('STK-DEMO-CN001-001', 'CN001', @SeedWarehouseUserId),
            ('STK-DEMO-CN002-001', 'CN002', @SeedAdminUserId)
        ) AS source(StocktakeCode, BranchCode, CreatedBy)
        JOIN catalog.Branches branch ON branch.BranchCode = source.BranchCode
        WHERE NOT EXISTS (
            SELECT 1 FROM inventory.Stocktakes existing
            WHERE existing.StocktakeCode = source.StocktakeCode
        );

        INSERT INTO inventory.StocktakeDetails(StocktakeId, LotId, SystemQuantity, ActualQuantity)
        SELECT stocktakes.StocktakeId, lot.LotId, stock.QuantityBase,
               CASE WHEN stocktakes.StocktakeCode = 'STK-DEMO-CN001-001'
                          AND lot.LotNumber = 'LOT-CN001-VITC-EXPIRED'
                    THEN CASE WHEN stock.QuantityBase >= 2 THEN stock.QuantityBase - 2 ELSE 0 END
                    WHEN stocktakes.StocktakeCode = 'STK-DEMO-CN002-001'
                          AND lot.LotNumber = 'LOT-CN002-VITC-BLOCKED'
                    THEN stock.QuantityBase - 1
                    ELSE stock.QuantityBase
               END
        FROM @SeedStocktakes stocktakes
        JOIN catalog.Branches branch ON branch.BranchCode =
             CASE stocktakes.StocktakeCode
                 WHEN 'STK-DEMO-CN001-001' THEN 'CN001'
                 ELSE 'CN002'
             END
        JOIN inventory.DrugLots lot ON lot.BranchId = branch.BranchId
        JOIN inventory.StockByLot stock ON stock.LotId = lot.LotId;

        INSERT INTO inventory.ExpiryAlertSettings(BranchId, LotId, WarningDays, UpdatedBy)
        SELECT branch.BranchId, lot.LotId, source.WarningDays, source.UpdatedBy
        FROM (VALUES
            ('CN001', 'LOT-CN001-VITC-EXPIRED', 60, @SeedWarehouseUserId),
            ('CN002', 'LOT-CN002-PARA-01', 120, @SeedAdminUserId)
        ) AS source(BranchCode, LotNumber, WarningDays, UpdatedBy)
        JOIN catalog.Branches branch ON branch.BranchCode = source.BranchCode
        JOIN inventory.DrugLots lot ON lot.BranchId = branch.BranchId AND lot.LotNumber = source.LotNumber
        WHERE NOT EXISTS (
            SELECT 1 FROM inventory.ExpiryAlertSettings existing
            WHERE existing.BranchId = branch.BranchId AND existing.LotId = lot.LotId
        );

        INSERT INTO inventory.ExpiryAlerts(
            AlertCode, BranchId, DrugId, DrugName, LotId, LotNumber, ExpiryDate,
            DaysRemaining, RemainingQuantity, Severity, Status, Note, DetectedAt, UpdatedAt
        )
        SELECT source.AlertCode, branch.BranchId, drug.DrugId, drug.DrugName, lot.LotId,
               lot.LotNumber, lot.ExpiryDate, DATEDIFF(DAY, CONVERT(date, GETDATE()), lot.ExpiryDate),
               stock.QuantityBase,
               CASE WHEN lot.ExpiryDate < CONVERT(date, GETDATE()) THEN 'DA_HET_HAN'
                    WHEN DATEDIFF(DAY, CONVERT(date, GETDATE()), lot.ExpiryDate) <= 30 THEN 'KHAN_CAP'
                    ELSE 'SAP_HET_HAN' END,
               'DANG_CANH_BAO', N'Cảnh báo mẫu; có thể xử lý qua API',
               SYSDATETIME(), SYSDATETIME()
        FROM (VALUES
            ('EXP-DEMO-CN001-001', 'CN001', 'LOT-CN001-VITC-EXPIRED'),
            ('EXP-DEMO-CN002-001', 'CN002', 'LOT-CN002-PARA-01')
        ) AS source(AlertCode, BranchCode, LotNumber)
        JOIN catalog.Branches branch ON branch.BranchCode = source.BranchCode
        JOIN inventory.DrugLots lot ON lot.BranchId = branch.BranchId AND lot.LotNumber = source.LotNumber
        JOIN catalog.Drugs drug ON drug.DrugId = lot.DrugId
        JOIN inventory.StockByLot stock ON stock.LotId = lot.LotId AND stock.QuantityBase > 0
        WHERE NOT EXISTS (
            SELECT 1 FROM inventory.ExpiryAlerts existing
            WHERE existing.AlertCode = source.AlertCode
               OR (existing.BranchId = branch.BranchId AND existing.LotId = lot.LotId
                   AND existing.Status = 'DANG_CANH_BAO')
        );

        INSERT INTO inventory.Disposals(DisposalCode, BranchId, CreatedBy, Status, Reason, Note)
        SELECT 'DSP-DEMO-CN001-001', branch.BranchId, @SeedWarehouseUserId, 'DRAFT',
               N'Thuốc hết hạn', N'Phiếu mẫu nháp; chưa trừ tồn kho'
        FROM catalog.Branches branch
        WHERE branch.BranchCode = 'CN001'
          AND NOT EXISTS (
              SELECT 1 FROM inventory.Disposals existing
              WHERE existing.DisposalCode = 'DSP-DEMO-CN001-001'
          );

        INSERT INTO inventory.DisposalDetails(
            DisposalId, LotId, QuantityBase, BeforeQuantity, AfterQuantity, DisposalReason, Note
        )
        SELECT disposal.DisposalId, lot.LotId, 5, stock.QuantityBase, stock.QuantityBase - 5,
               N'THUOC_HET_HAN', N'Số liệu đề xuất; tồn thực tế chỉ thay đổi khi xử lý nghiệp vụ'
        FROM inventory.Disposals disposal
        JOIN catalog.Branches branch ON branch.BranchId = disposal.BranchId AND branch.BranchCode = 'CN001'
        JOIN inventory.DrugLots lot ON lot.BranchId = branch.BranchId AND lot.LotNumber = 'LOT-CN001-VITC-EXPIRED'
        JOIN inventory.StockByLot stock ON stock.LotId = lot.LotId
        WHERE disposal.DisposalCode = 'DSP-DEMO-CN001-001'
          AND stock.QuantityBase >= 5
          AND NOT EXISTS (
              SELECT 1 FROM inventory.DisposalDetails existing
              WHERE existing.DisposalId = disposal.DisposalId
          );

        COMMIT TRANSACTION;
        PRINT N'Đã thêm đơn/phiếu mua mẫu, trả NCC, thanh toán, yêu cầu chuyển kho chờ duyệt, kiểm kê nháp và phiếu hủy nháp.';
    END TRY
    BEGIN CATCH
        IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
        THROW;
    END CATCH;
END
ELSE
BEGIN
    PRINT N'Đã bỏ qua một số giao dịch mẫu vì thiếu tài khoản demo, nhà cung cấp hoặc chi nhánh.';
END;
GO

/* Fixture đơn thuốc cần cột BranchId được bổ sung bởi importer.
   SQL động giúp seed vẫn chạy được trên schema cũ chưa có cột này. */
IF COL_LENGTH(N'sales.Prescriptions', N'BranchId') IS NOT NULL
BEGIN
    DECLARE @RxAdminUsername NVARCHAR(100) = (SELECT TOP 1 Username FROM auth.Users WHERE Username IN ('admin', 'admin.demo') ORDER BY CASE WHEN Username = 'admin' THEN 0 ELSE 1 END);
    EXEC sys.sp_executesql N'
        INSERT INTO sales.Prescriptions(
            PrescriptionCode, CustomerId, BranchId, PrescriberName, FacilityName,
            PrescriptionDate, Notes, CreatedBy
        )
        SELECT source.PrescriptionCode, customer.CustomerId, branch.BranchId,
               source.PrescriberName, source.FacilityName, CONVERT(date, GETDATE()),
               source.Notes, userRow.UserId
        FROM (VALUES
            (''RX-DEMO-CN001'', ''KH0001'', ''CN001'', ''pharmacist.demo'', N''BS. Nguyễn Minh'', N''Phòng khám Quy Nhơn'', N''Fixture đơn thuốc tại CN001''),
            (''RX-DEMO-CN001-002'', ''KH0003'', ''CN001'', ''pharmacist.demo'', N''BS. Lê Minh'', N''Phòng khám Quy Nhơn'', N''Fixture đơn thuốc CN001 mẫu 2''),
            (''RX-DEMO-CN001-003'', ''KH0005'', ''CN001'', ''pharmacist.demo'', N''BS. Hoàng An'', N''Phòng khám Quy Nhơn'', N''Fixture đơn thuốc CN001 mẫu 3''),
            (''RX-DEMO-CN002'', ''KH0002'', ''CN002'', ''admin.demo'', N''BS. Trần Thanh'', N''Phòng khám Tuy Phước'', N''Fixture kiểm tra truy cập đơn thuốc khác chi nhánh''),
            (''RX-DEMO-CN002-002'', ''KH0004'', ''CN002'', ''admin.demo'', N''BS. Phạm Hà'', N''Phòng khám Tuy Phước'', N''Fixture đơn thuốc CN002 mẫu 2''),
            (''RX-DEMO-CN002-003'', ''KH0006'', ''CN002'', ''admin.demo'', N''BS. Nguyễn An'', N''Phòng khám Tuy Phước'', N''Fixture đơn thuốc CN002 mẫu 3'')
        ) AS source(PrescriptionCode, CustomerCode, BranchCode, Username, PrescriberName, FacilityName, Notes)
        JOIN catalog.Customers customer ON customer.CustomerCode = source.CustomerCode
        JOIN catalog.Branches branch ON branch.BranchCode = source.BranchCode
        JOIN auth.Users userRow ON userRow.Username = CASE WHEN source.Username = ''admin.demo'' THEN @AdminUsername ELSE source.Username END
        WHERE NOT EXISTS (
            SELECT 1 FROM sales.Prescriptions existing
            WHERE existing.PrescriptionCode = source.PrescriptionCode
        );',
        N'@AdminUsername NVARCHAR(100)',
        @AdminUsername = @RxAdminUsername;
    PRINT N'Đã thêm fixture đơn thuốc cho CN001 và CN002 (chỉ thông tin đầu đơn, không có bảng chi tiết thuốc kê).';
END
ELSE
BEGIN
    PRINT N'Đã bỏ qua fixture đơn thuốc: thiếu sales.Prescriptions.BranchId; chạy 00_import_schema.sql rồi chạy lại seed.';
END;
GO

/* Hóa đơn nháp có chi tiết để thử mở lại/chỉnh sửa. Không có phân bổ lô,
   không trừ tồn và không ghi nhận thanh toán; các luồng hoàn tất dùng API. */
DECLARE @SeedDraftInvoices TABLE (InvoiceId BIGINT NOT NULL, InvoiceCode VARCHAR(30) NOT NULL);
DECLARE @SeedDraftInvoiceLines TABLE (
    InvoiceCode VARCHAR(30) NOT NULL,
    DrugCode VARCHAR(30) NOT NULL,
    UnitCode VARCHAR(20) NOT NULL,
    Quantity DECIMAL(18,2) NOT NULL,
    QuantityBase DECIMAL(18,2) NOT NULL,
    UnitPrice DECIMAL(18,2) NOT NULL
);

INSERT INTO @SeedDraftInvoiceLines(InvoiceCode, DrugCode, UnitCode, Quantity, QuantityBase, UnitPrice)
VALUES
    ('INV-DEMO-DRAFT-CN001-001', 'THUOC001', 'TAB', 1, 1, 1200),
    ('INV-DEMO-DRAFT-CN002-001', 'THUOC006', 'PCK', 2, 2, 3900);

DECLARE @InvAdminUsername NVARCHAR(100) = (SELECT TOP 1 Username FROM auth.Users WHERE Username IN ('admin', 'admin.demo') ORDER BY CASE WHEN Username = 'admin' THEN 0 ELSE 1 END);
INSERT INTO sales.Invoices(
    InvoiceCode, BranchId, UserId, CustomerId, Status, Subtotal, DiscountAmount, TotalAmount, Note
)
OUTPUT inserted.InvoiceId, inserted.InvoiceCode INTO @SeedDraftInvoices(InvoiceId, InvoiceCode)
SELECT source.InvoiceCode, branch.BranchId, userRow.UserId, customer.CustomerId,
       'DRAFT', source.TotalAmount, 0, source.TotalAmount, source.Note
FROM (VALUES
    ('INV-DEMO-DRAFT-CN001-001', 'CN001', 'pharmacist.demo', 'KH0001', 1200, N'Hóa đơn nháp mẫu tại CN001'),
    ('INV-DEMO-DRAFT-CN002-001', 'CN002', 'admin.demo', 'KH0002', 7800, N'Hóa đơn nháp mẫu tại CN002')
) AS source(InvoiceCode, BranchCode, Username, CustomerCode, TotalAmount, Note)
JOIN catalog.Branches branch ON branch.BranchCode = source.BranchCode
JOIN auth.Users userRow ON userRow.Username = CASE WHEN source.Username = 'admin.demo' THEN @InvAdminUsername ELSE source.Username END
JOIN catalog.Customers customer ON customer.CustomerCode = source.CustomerCode
WHERE NOT EXISTS (
    SELECT 1 FROM sales.Invoices existing WHERE existing.InvoiceCode = source.InvoiceCode
);

INSERT INTO sales.InvoiceDetails(
    InvoiceId, DrugId, UnitId, Quantity, QuantityBase, UnitPrice, DiscountAmount, LineTotal
)
SELECT invoices.InvoiceId, drug.DrugId, unitRow.UnitId, lines.Quantity, lines.QuantityBase,
       lines.UnitPrice, 0, lines.Quantity * lines.UnitPrice
FROM @SeedDraftInvoices invoices
JOIN @SeedDraftInvoiceLines lines ON lines.InvoiceCode = invoices.InvoiceCode
JOIN catalog.Drugs drug ON drug.DrugCode = lines.DrugCode
JOIN catalog.Units unitRow ON unitRow.UnitCode = lines.UnitCode;
GO
