-- Migration: Create Idempotency Table for Internal API Requests
-- Service: Inventory
-- Date: 2026-12-11
-- Purpose: Đảm bảo idempotency cho các requests từ Purchase Service

-- Mô tả:
-- Bảng này lưu trữ thông tin về các internal API requests để đảm bảo
-- rằng các request trùng lặp (do retry, network issues, etc.) không
-- tạo ra duplicate data hoặc side effects.

USE PharmacyManagementSOA;
GO

-- Check if table already exists
IF NOT EXISTS (SELECT * FROM sys.tables WHERE name = 'InternalRequestIdempotency' AND schema_id = SCHEMA_ID('inventory'))
BEGIN
    CREATE TABLE inventory.InternalRequestIdempotency (
        -- Primary key: idempotency key được gửi từ client
        IdempotencyKey VARCHAR(255) NOT NULL,
        
        -- Endpoint được gọi
        Endpoint VARCHAR(255) NOT NULL,
        
        -- HTTP Method
        HttpMethod VARCHAR(10) NOT NULL,
        
        -- Request body (JSON)
        RequestBody NVARCHAR(MAX) NOT NULL,
        
        -- Response body (JSON) - chỉ lưu khi COMPLETED
        ResponseBody NVARCHAR(MAX) NULL,
        
        -- HTTP status code của response
        ResponseStatusCode INT NULL,
        
        -- Trạng thái xử lý
        -- PROCESSING: Đang xử lý
        -- COMPLETED: Đã hoàn thành thành công
        -- FAILED: Thất bại (có thể retry)
        Status VARCHAR(20) NOT NULL DEFAULT 'PROCESSING',
        CHECK (Status IN ('PROCESSING', 'COMPLETED', 'FAILED')),
        
        -- Error message nếu FAILED
        ErrorMessage NVARCHAR(1000) NULL,
        
        -- Metadata
        CreatedAt DATETIME2 NOT NULL DEFAULT SYSDATETIME(),
        CompletedAt DATETIME2 NULL,
        
        -- TTL: Request sẽ được cleanup sau thời gian này
        -- Default: 24 giờ từ khi tạo
        ExpiresAt DATETIME2 NOT NULL DEFAULT DATEADD(HOUR, 24, SYSDATETIME()),
        
        -- Version cho optimistic locking nếu cần
        Version INT NOT NULL DEFAULT 1,
        
        -- Primary key
        CONSTRAINT PK_InternalRequestIdempotency PRIMARY KEY (IdempotencyKey),
        
        -- Index để cleanup expired records
        INDEX IX_ExpiresAt (ExpiresAt) WHERE Status = 'COMPLETED',
        
        -- Index để query by status
        INDEX IX_Status_CreatedAt (Status, CreatedAt)
    );
    
    PRINT 'Created table inventory.InternalRequestIdempotency';
END
ELSE
BEGIN
    PRINT 'Table inventory.InternalRequestIdempotency already exists';
END
GO

-- Tạo stored procedure để cleanup expired records
IF OBJECT_ID('inventory.CleanupExpiredIdempotencyRecords', 'P') IS NOT NULL
    DROP PROCEDURE inventory.CleanupExpiredIdempotencyRecords;
GO

CREATE PROCEDURE inventory.CleanupExpiredIdempotencyRecords
    @BatchSize INT = 1000
AS
BEGIN
    SET NOCOUNT ON;
    
    DECLARE @DeletedRows INT = @BatchSize;
    DECLARE @TotalDeleted INT = 0;
    
    -- Delete in batches để tránh lock escalation
    WHILE @DeletedRows = @BatchSize
    BEGIN
        DELETE TOP (@BatchSize)
        FROM inventory.InternalRequestIdempotency
        WHERE ExpiresAt < SYSDATETIME()
        AND Status = 'COMPLETED'; -- Chỉ xóa records đã hoàn thành
        
        SET @DeletedRows = @@ROWCOUNT;
        SET @TotalDeleted = @TotalDeleted + @DeletedRows;
        
        -- Tránh blocking quá lâu
        WAITFOR DELAY '00:00:00.100'; -- 100ms
    END
    
    PRINT 'Cleaned up ' + CAST(@TotalDeleted AS VARCHAR(10)) + ' expired idempotency records';
END
GO

-- Grant permissions (adjust according to your security model)
-- GRANT SELECT, INSERT, UPDATE ON inventory.InternalRequestIdempotency TO inventory_service_user;
-- GRANT EXECUTE ON inventory.CleanupExpiredIdempotencyRecords TO inventory_service_user;

PRINT 'Migration 001_create_idempotency_table.sql completed successfully';
GO
