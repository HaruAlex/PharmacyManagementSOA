-- BE-86: Add idempotency key support to Invoices table
-- Purpose: Prevent duplicate invoice processing due to network retries or client errors
-- Date: 2026-12-21

USE PharmacyManagementSOA;
GO

-- Check if column already exists
IF COL_LENGTH('sales.Invoices', 'IdempotencyKey') IS NULL
BEGIN
    -- Add IdempotencyKey column (nullable for backward compatibility)
    ALTER TABLE sales.Invoices 
    ADD IdempotencyKey VARCHAR(100) NULL;
    
    PRINT 'Added IdempotencyKey column to sales.Invoices';
END
ELSE
BEGIN
    PRINT 'IdempotencyKey column already exists in sales.Invoices';
END;
GO

-- Create unique index on IdempotencyKey (filtered to exclude NULLs)
IF NOT EXISTS (SELECT 1 FROM sys.indexes 
               WHERE name = 'UX_Invoices_IdempotencyKey' 
               AND object_id = OBJECT_ID('sales.Invoices'))
BEGIN
    CREATE UNIQUE NONCLUSTERED INDEX UX_Invoices_IdempotencyKey
    ON sales.Invoices(IdempotencyKey)
    WHERE IdempotencyKey IS NOT NULL;
    
    PRINT 'Created unique index UX_Invoices_IdempotencyKey';
END
ELSE
BEGIN
    PRINT 'Index UX_Invoices_IdempotencyKey already exists';
END;
GO

-- Add check constraint for IdempotencyKey format (optional but recommended)
-- Format: alphanumeric, dash, underscore (e.g., "pos-001-20261221-uuid")
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints 
               WHERE name = 'CK_Invoices_IdempotencyKey')
BEGIN
    ALTER TABLE sales.Invoices
    ADD CONSTRAINT CK_Invoices_IdempotencyKey
    CHECK (IdempotencyKey IS NULL 
           OR (LEN(IdempotencyKey) BETWEEN 1 AND 100 
               AND IdempotencyKey NOT LIKE '%[^A-Za-z0-9_-]%'));
    
    PRINT 'Added check constraint CK_Invoices_IdempotencyKey';
END
ELSE
BEGIN
    PRINT 'Check constraint CK_Invoices_IdempotencyKey already exists';
END;
GO

-- Document column usage
EXEC sys.sp_addextendedproperty 
    @name = N'MS_Description', 
    @value = N'BE-86: Unique key for deduplication of invoice creation requests. Used to prevent duplicate invoices when clients retry failed requests. Format: alphanumeric with dash/underscore, max 100 chars. Example: pos-001-20261221-a1b2c3d4', 
    @level0type = N'SCHEMA', @level0name = N'sales',
    @level1type = N'TABLE',  @level1name = N'Invoices',
    @level2type = N'COLUMN', @level2name = N'IdempotencyKey';
GO

PRINT 'BE-86 migration completed successfully';
GO

/*
Usage Example:
--------------
-- Frontend/POS generates idempotency key on invoice creation
POST /api/sales/invoices
Headers:
  X-Idempotency-Key: pos-001-20261221-a1b2c3d4-e5f6-7890

-- If request fails and client retries with same key:
POST /api/sales/invoices
Headers:
  X-Idempotency-Key: pos-001-20261221-a1b2c3d4-e5f6-7890
  
-- Backend checks for existing invoice with this key
-- If found: Return existing invoice (HTTP 200)
-- If not found: Create new invoice

Benefits:
---------
1. Network retry safety: Same request can be sent multiple times
2. Client-side error handling: Frontend can retry without fear of duplicates
3. Idempotent API: POST operations become idempotent for 24-48 hours
4. Audit trail: Track which requests were retries

Cleanup Strategy:
-----------------
-- Optional: Clean up old idempotency keys after 48 hours
-- This allows reuse of keys and prevents table bloat
UPDATE sales.Invoices
SET IdempotencyKey = NULL
WHERE IdempotencyKey IS NOT NULL
  AND InvoiceDate < DATEADD(HOUR, -48, GETDATE());
*/
