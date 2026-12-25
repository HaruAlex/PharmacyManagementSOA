/* ============================================================================
   PHARMACY MANAGEMENT SOA - SQL SERVER / T-SQL MIGRATION
   001_create_ai_schema.sql
   Database: PharmacyManagementSOA
   Schema: ai (owned by ai-service)
   Muc dich: Tao schema va 5 bang luu tru tai lieu tri thuc RAG, vector embedding,
             phien hoi thoai va tin nhan Chatbot AI (Phase 1 - Read-only RAG).
   Ghi chu: Script idempotent - co the chay lai nhieu lan an toan, khong DROP bang.
            Khong tao FK cung sang auth/catalog de giu ranh gioi doc lap SOA.
   ============================================================================ */
SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET QUOTED_IDENTIFIER ON;
SET NUMERIC_ROUNDABORT OFF;
GO

USE PharmacyManagementSOA;
GO

IF NOT EXISTS (SELECT 1 FROM sys.schemas WHERE name = N'ai')
    EXEC(N'CREATE SCHEMA ai');
GO

/* 1. Bang tai lieu tri thuc (Knowledge Documents) */
IF OBJECT_ID(N'ai.KnowledgeDocuments', N'U') IS NULL
BEGIN
CREATE TABLE ai.KnowledgeDocuments (
    DocumentId       INT IDENTITY(1,1) PRIMARY KEY,
    DocCode          VARCHAR(100)  NULL,
    Title            NVARCHAR(200) NOT NULL,
    Category         VARCHAR(30)   NOT NULL,
    SourceType       VARCHAR(15)   NOT NULL,
    FileType         VARCHAR(10)   NOT NULL,
    OriginalFileName NVARCHAR(255) NOT NULL,
    StoredFilePath   NVARCHAR(500) NOT NULL,
    FileSizeBytes    BIGINT        NOT NULL,
    ContentHash      CHAR(64)      NULL,
    BranchId         INT           NULL,
    IsActive         BIT           NOT NULL CONSTRAINT DF_KnowledgeDocuments_IsActive DEFAULT 1,
    IndexStatus      VARCHAR(20)   NOT NULL CONSTRAINT DF_KnowledgeDocuments_IndexStatus DEFAULT 'PENDING',
    ChunkCount       INT           NOT NULL CONSTRAINT DF_KnowledgeDocuments_ChunkCount DEFAULT 0,
    LastError        NVARCHAR(500) NULL,
    LastIndexedAt    DATETIME2(0)  NULL,
    CreatedBy        INT           NOT NULL,
    UpdatedBy        INT           NULL,
    CreatedAt        DATETIME2(0)  NOT NULL CONSTRAINT DF_KnowledgeDocuments_CreatedAt DEFAULT SYSDATETIME(),
    UpdatedAt        DATETIME2(0)  NULL,
    CONSTRAINT CK_KnowledgeDocuments_Category CHECK (Category IN ('AUTH','CATALOG','PURCHASE','SALES','INVENTORY','REPORT','GENERAL')),
    CONSTRAINT CK_KnowledgeDocuments_SourceType CHECK (SourceType IN ('SEED','UPLOAD')),
    CONSTRAINT CK_KnowledgeDocuments_FileType CHECK (FileType IN ('MD','PDF','DOCX')),
    CONSTRAINT CK_KnowledgeDocuments_IndexStatus CHECK (IndexStatus IN ('PENDING','INDEXING','INDEXED','FAILED')),
    CONSTRAINT CK_KnowledgeDocuments_FileSize CHECK (FileSizeBytes >= 0),
    CONSTRAINT CK_KnowledgeDocuments_ChunkCount CHECK (ChunkCount >= 0)
);
END;
GO

/* Filtered unique index cho DocCode (SQL Server cho phep nhieu gia tri NULL) */
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'UX_KnowledgeDocuments_DocCode'
      AND object_id = OBJECT_ID(N'ai.KnowledgeDocuments')
)
BEGIN
CREATE UNIQUE NONCLUSTERED INDEX UX_KnowledgeDocuments_DocCode
    ON ai.KnowledgeDocuments (DocCode)
    WHERE DocCode IS NOT NULL;
END;
GO

/* 2. Bang phan quyen vai tro theo tai lieu */
IF OBJECT_ID(N'ai.KnowledgeDocumentRoles', N'U') IS NULL
BEGIN
CREATE TABLE ai.KnowledgeDocumentRoles (
    DocumentId INT         NOT NULL,
    RoleCode   VARCHAR(20) NOT NULL,
    CONSTRAINT PK_KnowledgeDocumentRoles PRIMARY KEY (DocumentId, RoleCode),
    CONSTRAINT FK_KnowledgeDocumentRoles_Documents FOREIGN KEY (DocumentId)
        REFERENCES ai.KnowledgeDocuments(DocumentId) ON DELETE CASCADE,
    CONSTRAINT CK_KnowledgeDocumentRoles_RoleCode CHECK (RoleCode IN ('AD','WH','SP'))
);
END;
GO

/* 3. Bang cac doan van ban va vector embedding */
IF OBJECT_ID(N'ai.DocumentChunks', N'U') IS NULL
BEGIN
CREATE TABLE ai.DocumentChunks (
    ChunkId            INT IDENTITY(1,1) PRIMARY KEY,
    DocumentId         INT            NOT NULL,
    ChunkOrder         INT            NOT NULL,
    SectionTitle       NVARCHAR(300)  NULL,
    Content            NVARCHAR(MAX)  NOT NULL,
    NormalizedKeywords NVARCHAR(MAX)  NULL,
    TokenEstimate      INT            NOT NULL CONSTRAINT DF_DocumentChunks_TokenEstimate DEFAULT 0,
    EmbeddingModel     VARCHAR(60)    NOT NULL,
    EmbeddingDim       INT            NOT NULL,
    EmbeddingVector    VARBINARY(MAX) NOT NULL,
    CreatedAt          DATETIME2(0)   NOT NULL CONSTRAINT DF_DocumentChunks_CreatedAt DEFAULT SYSDATETIME(),
    CONSTRAINT FK_DocumentChunks_Documents FOREIGN KEY (DocumentId)
        REFERENCES ai.KnowledgeDocuments(DocumentId) ON DELETE CASCADE,
    CONSTRAINT CK_DocumentChunks_EmbeddingDim CHECK (EmbeddingDim > 0)
);
END;
GO

/* 4. Bang phien hoi thoai */
IF OBJECT_ID(N'ai.Conversations', N'U') IS NULL
BEGIN
CREATE TABLE ai.Conversations (
    ConversationId INT IDENTITY(1,1) PRIMARY KEY,
    UserId         INT           NOT NULL,
    RoleCode       VARCHAR(20)   NOT NULL,
    BranchId       INT           NULL,
    Title          NVARCHAR(150) NOT NULL,
    PageContext    VARCHAR(150)  NULL,
    MessageCount   INT           NOT NULL CONSTRAINT DF_Conversations_MessageCount DEFAULT 0,
    CreatedAt      DATETIME2(0)  NOT NULL CONSTRAINT DF_Conversations_CreatedAt DEFAULT SYSDATETIME(),
    UpdatedAt      DATETIME2(0)  NOT NULL CONSTRAINT DF_Conversations_UpdatedAt DEFAULT SYSDATETIME(),
    CONSTRAINT CK_Conversations_RoleCode CHECK (RoleCode IN ('AD','WH','SP')),
    CONSTRAINT CK_Conversations_MessageCount CHECK (MessageCount >= 0)
);
END;
GO

/* 5. Bang tin nhan trong phien */
IF OBJECT_ID(N'ai.Messages', N'U') IS NULL
BEGIN
CREATE TABLE ai.Messages (
    MessageId        INT IDENTITY(1,1) PRIMARY KEY,
    ConversationId   INT           NOT NULL,
    SenderRole       VARCHAR(15)   NOT NULL,
    Content          NVARCHAR(MAX) NOT NULL,
    AnswerType       VARCHAR(25)   NULL,
    CitationsJson    NVARCHAR(MAX) NULL,
    PageContext      VARCHAR(150)  NULL,
    BranchId         INT           NULL,
    LatencyMs        INT           NULL,
    PromptTokens     INT           NULL,
    CompletionTokens INT           NULL,
    CreatedAt        DATETIME2(0)  NOT NULL CONSTRAINT DF_Messages_CreatedAt DEFAULT SYSDATETIME(),
    CONSTRAINT FK_Messages_Conversations FOREIGN KEY (ConversationId)
        REFERENCES ai.Conversations(ConversationId) ON DELETE CASCADE,
    CONSTRAINT CK_Messages_SenderRole CHECK (SenderRole IN ('USER','ASSISTANT')),
    CONSTRAINT CK_Messages_AnswerType CHECK (
        AnswerType IS NULL OR AnswerType IN ('GROUNDED','CLARIFICATION','OUT_OF_SCOPE','FORBIDDEN_ROLE','NO_INFO')
    )
);
END;
GO

/* Indexes ho tro pre-filter RAG va lich su hoi thoai */
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_KnowledgeDocuments_Filter'
      AND object_id = OBJECT_ID(N'ai.KnowledgeDocuments')
)
BEGIN
CREATE NONCLUSTERED INDEX IX_KnowledgeDocuments_Filter
    ON ai.KnowledgeDocuments (IsActive, IndexStatus, BranchId, Category);
END;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_KnowledgeDocumentRoles_Role'
      AND object_id = OBJECT_ID(N'ai.KnowledgeDocumentRoles')
)
BEGIN
CREATE NONCLUSTERED INDEX IX_KnowledgeDocumentRoles_Role
    ON ai.KnowledgeDocumentRoles (RoleCode, DocumentId);
END;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_DocumentChunks_DocumentId'
      AND object_id = OBJECT_ID(N'ai.DocumentChunks')
)
BEGIN
CREATE NONCLUSTERED INDEX IX_DocumentChunks_DocumentId
    ON ai.DocumentChunks (DocumentId, ChunkOrder);
END;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_Conversations_UserUpdated'
      AND object_id = OBJECT_ID(N'ai.Conversations')
)
BEGIN
CREATE NONCLUSTERED INDEX IX_Conversations_UserUpdated
    ON ai.Conversations (UserId, UpdatedAt DESC);
END;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_Messages_ConversationCreated'
      AND object_id = OBJECT_ID(N'ai.Messages')
)
BEGIN
CREATE NONCLUSTERED INDEX IX_Messages_ConversationCreated
    ON ai.Messages (ConversationId, CreatedAt ASC);
END;
GO
