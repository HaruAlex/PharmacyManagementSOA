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
WHERE userRow.Username = 'admin.demo'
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
    ('GRP004', N'Kháng sinh', N'Thuốc kháng sinh')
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
    (N'Imexpharm', N'Việt Nam')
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
    (N'Chai', 'BTL')
) AS source(UnitName, UnitCode)
WHERE NOT EXISTS (
    SELECT 1 FROM catalog.Units target
    WHERE target.UnitCode = source.UnitCode OR target.UnitName = source.UnitName
);

INSERT INTO catalog.Suppliers(SupplierCode, SupplierName, Phone, Email, Address, TaxCode)
SELECT source.SupplierCode, source.SupplierName, source.Phone, source.Email, source.Address, source.TaxCode
FROM (VALUES
    ('NCC001', N'Công ty Dược phẩm An Khang', '02830000001', 'ankhang@example.local', N'TP. Hồ Chí Minh', '0310000001'),
    ('NCC002', N'Công ty Dược phẩm Bình Minh', '02830000002', 'binhminh@example.local', N'Đà Nẵng', '0400000002')
) AS source(SupplierCode, SupplierName, Phone, Email, Address, TaxCode)
WHERE NOT EXISTS (
    SELECT 1 FROM catalog.Suppliers target WHERE target.SupplierCode = source.SupplierCode
);

INSERT INTO catalog.Customers(CustomerCode, CustomerName, Phone, Email, LoyaltyPoints)
SELECT source.CustomerCode, source.CustomerName, source.Phone, source.Email, source.LoyaltyPoints
FROM (VALUES
    ('KH0001', N'Nguyễn Văn An', '0911000001', 'an@example.local', 20),
    ('KH0002', N'Trần Thị Bình', '0911000002', 'binh@example.local', 0)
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
    ('THUOC003', '8930000000003', N'Amoxicillin 500mg', N'Amoxicillin', 'GRP004', N'Imexpharm', 'TAB', 1, 0, 'VD-10003', N'Thuốc kê đơn - dữ liệu mô phỏng')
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
    ('THUOC002', 'BOX', 100)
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
    ('THUOC003', 30, 2500)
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
    ('THUOC003', 'TAB', 2200)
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
    ('THUOC003', 'TAB', 2500)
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
