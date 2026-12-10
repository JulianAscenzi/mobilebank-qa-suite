IF DB_ID('MobileBankQA') IS NULL
BEGIN
    CREATE DATABASE MobileBankQA;
END
GO

USE MobileBankQA;
GO

SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

IF OBJECT_ID('dbo.AuditLogs', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.AuditLogs (
        AuditId BIGINT IDENTITY(1,1) PRIMARY KEY,
        EventType NVARCHAR(64) NOT NULL,
        EntityType NVARCHAR(32) NOT NULL,
        EntityId NVARCHAR(64) NOT NULL,
        Details NVARCHAR(500) NOT NULL,
        CorrelationId NVARCHAR(64) NOT NULL,
        CreatedAt DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME()
    );
    CREATE INDEX IX_AuditLogs_CorrelationId ON dbo.AuditLogs(CorrelationId);
END
GO

IF OBJECT_ID('dbo.Users', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.Users (
        UserId INT IDENTITY(1,1) PRIMARY KEY,
        Username NVARCHAR(64) NOT NULL UNIQUE,
        PasswordHash NVARCHAR(256) NOT NULL,
        BiometricToken NVARCHAR(256) NOT NULL,
        FullName NVARCHAR(120) NOT NULL,
        IsLocked BIT NOT NULL DEFAULT 0,
        CreatedAt DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME()
    );
END
GO

IF OBJECT_ID('dbo.Accounts', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.Accounts (
        AccountId INT IDENTITY(1,1) PRIMARY KEY,
        UserId INT NOT NULL CONSTRAINT FK_Accounts_Users FOREIGN KEY REFERENCES dbo.Users(UserId),
        AccountNumber NVARCHAR(32) NOT NULL UNIQUE,
        AccountType NVARCHAR(32) NOT NULL,
        Currency CHAR(3) NOT NULL,
        Balance DECIMAL(18,2) NOT NULL,
        DailyTransferLimit DECIMAL(18,2) NOT NULL,
        Status NVARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
        CreatedAt DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME()
    );
END
GO

IF OBJECT_ID('dbo.Transactions', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.Transactions (
        TransactionId UNIQUEIDENTIFIER NOT NULL PRIMARY KEY DEFAULT NEWID(),
        FromAccountId INT NOT NULL CONSTRAINT FK_Transactions_FromAccount FOREIGN KEY REFERENCES dbo.Accounts(AccountId),
        ToAccountId INT NOT NULL CONSTRAINT FK_Transactions_ToAccount FOREIGN KEY REFERENCES dbo.Accounts(AccountId),
        Amount DECIMAL(18,2) NOT NULL,
        Currency CHAR(3) NOT NULL,
        Reference NVARCHAR(140) NULL,
        Status NVARCHAR(20) NOT NULL,
        CorrelationId NVARCHAR(64) NOT NULL,
        IdempotencyKey NVARCHAR(128) NULL,
        CreatedAt DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME()
    );
    CREATE INDEX IX_Transactions_FromAccount_CreatedAt ON dbo.Transactions(FromAccountId, CreatedAt);
    CREATE INDEX IX_Transactions_CorrelationId ON dbo.Transactions(CorrelationId);
    CREATE UNIQUE INDEX UX_Transactions_FromAccount_IdempotencyKey
        ON dbo.Transactions(FromAccountId, IdempotencyKey)
        WHERE IdempotencyKey IS NOT NULL;
END
GO
