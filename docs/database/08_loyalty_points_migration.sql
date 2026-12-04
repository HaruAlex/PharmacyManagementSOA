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
        CHECK (Status IN ('DRAFT','APPROVED','CANCELLED','REJECTED'));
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
	CREATE INDEX IX_LoyaltyOutbox_Pending
		ON sales.LoyaltyOutbox(Status, NextAttemptAt, LockedUntil)
		INCLUDE (EventId, EventType, InvoiceId, CustomerId, AmountPaid, RequestId);
END;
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
	CREATE UNIQUE INDEX UX_LoyaltyLedger_EventId ON catalog.LoyaltyPointLedger(EventId);
	CREATE UNIQUE INDEX UX_LoyaltyLedger_InvoiceEarn
		ON catalog.LoyaltyPointLedger(InvoiceId) WHERE TransactionType = 'EARN';
	CREATE INDEX IX_LoyaltyLedger_CustomerCreated
		ON catalog.LoyaltyPointLedger(CustomerId, CreatedAt DESC);
END;
GO
