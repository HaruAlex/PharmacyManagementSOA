/* Thêm URL ảnh tùy chọn cho thuốc vào database đã được tạo trước đó. */
IF DB_ID(N'PharmacyManagementSOA') IS NULL
BEGIN
    THROW 51000, 'Database PharmacyManagementSOA does not exist.', 1;
END;
GO

USE [PharmacyManagementSOA];
GO

IF OBJECT_ID(N'catalog.Drugs', N'U') IS NULL
BEGIN
    THROW 51001, 'Table catalog.Drugs does not exist.', 1;
END;
GO

IF COL_LENGTH(N'catalog.Drugs', N'ImageUrl') IS NULL
BEGIN
    ALTER TABLE catalog.Drugs ADD ImageUrl NVARCHAR(2048) NULL;
END;
GO
