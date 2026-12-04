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
