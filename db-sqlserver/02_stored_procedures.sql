USE MobileBankQA;
GO

SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

CREATE OR ALTER PROCEDURE dbo.sp_GetAccountBalance
    @AccountNumber NVARCHAR(32),
    @UserId INT
AS
BEGIN
    SET NOCOUNT ON;

    DECLARE @AccountId INT;
    SELECT @AccountId = AccountId
    FROM dbo.Accounts
    WHERE AccountNumber = @AccountNumber AND UserId = @UserId;

    IF @AccountId IS NULL
    BEGIN
        THROW 50002, 'Account not found or not owned by user', 1;
    END

    DECLARE @TodayStart DATETIME2 = CAST(CAST(SYSUTCDATETIME() AS DATE) AS DATETIME2);
    DECLARE @UsedToday DECIMAL(18,2);

    SELECT @UsedToday = ISNULL(SUM(Amount), 0.00)
    FROM dbo.Transactions
    WHERE FromAccountId = @AccountId
      AND Status = 'COMPLETED'
      AND CreatedAt >= @TodayStart;

    SELECT
        a.AccountNumber,
        a.AccountType,
        a.Currency,
        a.Balance,
        a.DailyTransferLimit,
        @UsedToday AS UsedToday,
        CASE
            WHEN a.DailyTransferLimit - @UsedToday < 0 THEN CAST(0.00 AS DECIMAL(18,2))
            ELSE a.DailyTransferLimit - @UsedToday
        END AS RemainingDailyLimit,
        a.Status
    FROM dbo.Accounts a
    WHERE a.AccountId = @AccountId;
END
GO

CREATE OR ALTER PROCEDURE dbo.sp_ExecuteTransfer
    @FromAccountNumber NVARCHAR(32),
    @ToAccountNumber NVARCHAR(32),
    @UserId INT,
    @Amount DECIMAL(18,2),
    @Reference NVARCHAR(140),
    @CorrelationId NVARCHAR(64),
    @BypassDailyLimitCheck BIT = 0,
    @IdempotencyKey NVARCHAR(128) = NULL
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    IF @Amount IS NULL OR @Amount <= 0
    BEGIN
        THROW 50001, 'Transfer amount must be greater than zero', 1;
    END

    IF @FromAccountNumber = @ToAccountNumber
    BEGIN
        THROW 50003, 'Source and destination accounts must differ', 1;
    END

    BEGIN TRY
        SET TRANSACTION ISOLATION LEVEL SERIALIZABLE;
        BEGIN TRANSACTION;

        DECLARE @FromAccountId INT, @FromUserId INT, @FromCurrency CHAR(3), @FromBalance DECIMAL(18,2), @DailyLimit DECIMAL(18,2), @FromStatus NVARCHAR(20);
        DECLARE @ToAccountId INT, @ToCurrency CHAR(3), @ToStatus NVARCHAR(20);

        SELECT
            @FromAccountId = AccountId,
            @FromUserId = UserId,
            @FromCurrency = Currency,
            @FromBalance = Balance,
            @DailyLimit = DailyTransferLimit,
            @FromStatus = Status
        FROM dbo.Accounts WITH (UPDLOCK, ROWLOCK)
        WHERE AccountNumber = @FromAccountNumber;

        IF @FromAccountId IS NULL OR @FromUserId <> @UserId
        BEGIN
            THROW 50002, 'Source account not found or unauthorized', 1;
        END

        IF @FromStatus <> 'ACTIVE'
        BEGIN
            THROW 50006, 'Source account is not active', 1;
        END

        DECLARE @NormalizedIdempotencyKey NVARCHAR(128) = NULLIF(LTRIM(RTRIM(@IdempotencyKey)), '');
        IF @NormalizedIdempotencyKey IS NOT NULL
        BEGIN
            DECLARE @ExistingTxId UNIQUEIDENTIFIER,
                    @ExistingAmount DECIMAL(18,2),
                    @ExistingCurrency CHAR(3),
                    @ExistingCorrelationId NVARCHAR(64),
                    @ExistingCreatedAt DATETIME2,
                    @ExistingToAccountNumber NVARCHAR(32);

            SELECT
                @ExistingTxId = t.TransactionId,
                @ExistingAmount = t.Amount,
                @ExistingCurrency = t.Currency,
                @ExistingCorrelationId = t.CorrelationId,
                @ExistingCreatedAt = t.CreatedAt,
                @ExistingToAccountNumber = dst.AccountNumber
            FROM dbo.Transactions t
            INNER JOIN dbo.Accounts dst ON dst.AccountId = t.ToAccountId
            WHERE t.FromAccountId = @FromAccountId
              AND t.IdempotencyKey = @NormalizedIdempotencyKey
              AND t.Status = 'COMPLETED';

            IF @ExistingTxId IS NOT NULL
            BEGIN
                COMMIT TRANSACTION;
                SELECT
                    @ExistingTxId AS TransactionId,
                    'COMPLETED' AS Status,
                    @FromAccountNumber AS FromAccountNumber,
                    @ExistingToAccountNumber AS ToAccountNumber,
                    @ExistingAmount AS Amount,
                    @ExistingCurrency AS Currency,
                    @FromBalance AS NewSourceBalance,
                    @ExistingCorrelationId AS CorrelationId,
                    @ExistingCreatedAt AS CreatedAt;
                RETURN;
            END
        END

        SELECT
            @ToAccountId = AccountId,
            @ToCurrency = Currency,
            @ToStatus = Status
        FROM dbo.Accounts WITH (UPDLOCK, ROWLOCK)
        WHERE AccountNumber = @ToAccountNumber;

        IF @ToAccountId IS NULL
        BEGIN
            THROW 50002, 'Destination account not found', 1;
        END

        IF @ToStatus <> 'ACTIVE'
        BEGIN
            THROW 50006, 'Destination account is not active', 1;
        END

        IF @FromCurrency <> @ToCurrency
        BEGIN
            THROW 50007, 'Currency mismatch between accounts', 1;
        END

        IF @FromBalance < @Amount
        BEGIN
            THROW 50004, 'Insufficient funds', 1;
        END

        DECLARE @TodayStart DATETIME2 = CAST(CAST(SYSUTCDATETIME() AS DATE) AS DATETIME2);
        DECLARE @UsedToday DECIMAL(18,2);

        SELECT @UsedToday = ISNULL(SUM(Amount), 0.00)
        FROM dbo.Transactions
        WHERE FromAccountId = @FromAccountId
          AND Status = 'COMPLETED'
          AND CreatedAt >= @TodayStart;

        IF @BypassDailyLimitCheck = 0 AND (@UsedToday + @Amount > @DailyLimit)
        BEGIN
            THROW 50005, 'Daily transfer limit exceeded', 1;
        END

        UPDATE dbo.Accounts
        SET Balance = Balance - @Amount
        WHERE AccountId = @FromAccountId;

        UPDATE dbo.Accounts
        SET Balance = Balance + @Amount
        WHERE AccountId = @ToAccountId;

        DECLARE @TransactionId UNIQUEIDENTIFIER = NEWID();
        DECLARE @CreatedAt DATETIME2 = SYSUTCDATETIME();

        INSERT INTO dbo.Transactions (TransactionId, FromAccountId, ToAccountId, Amount, Currency, Reference, Status, CorrelationId, IdempotencyKey, CreatedAt)
        VALUES (@TransactionId, @FromAccountId, @ToAccountId, @Amount, @FromCurrency, @Reference, 'COMPLETED', @CorrelationId, @NormalizedIdempotencyKey, @CreatedAt);

        INSERT INTO dbo.AuditLogs (EventType, EntityType, EntityId, Details, CorrelationId, CreatedAt)
        VALUES (
            'TRANSFER_COMPLETED',
            'TRANSACTION',
            CAST(@TransactionId AS NVARCHAR(64)),
            CONCAT('Transferred ', CAST(@Amount AS NVARCHAR(32)), ' ', @FromCurrency, ' from ', @FromAccountNumber, ' to ', @ToAccountNumber),
            @CorrelationId,
            @CreatedAt
        );

        COMMIT TRANSACTION;

        SELECT
            @TransactionId AS TransactionId,
            'COMPLETED' AS Status,
            @FromAccountNumber AS FromAccountNumber,
            @ToAccountNumber AS ToAccountNumber,
            @Amount AS Amount,
            @FromCurrency AS Currency,
            (@FromBalance - @Amount) AS NewSourceBalance,
            @CorrelationId AS CorrelationId,
            @CreatedAt AS CreatedAt;
    END TRY
    BEGIN CATCH
        IF @@TRANCOUNT > 0
            ROLLBACK TRANSACTION;
        THROW;
    END CATCH
END
GO

CREATE OR ALTER PROCEDURE dbo.sp_VerifyTransactionIntegrity
AS
BEGIN
    SET NOCOUNT ON;

    DECLARE @NegativeBalances INT;
    DECLARE @OrphanTransactions INT;
    DECLARE @TotalSystemBalance DECIMAL(18,2);
    DECLARE @CompletedTransfers INT;

    SELECT @NegativeBalances = COUNT(*)
    FROM dbo.Accounts
    WHERE Balance < 0;

    SELECT @OrphanTransactions = COUNT(*)
    FROM dbo.Transactions t
    LEFT JOIN dbo.AuditLogs a
        ON a.EntityId = CAST(t.TransactionId AS NVARCHAR(64))
       AND a.CorrelationId = t.CorrelationId
    WHERE t.Status = 'COMPLETED'
      AND a.AuditId IS NULL;

    SELECT @TotalSystemBalance = ISNULL(SUM(Balance), 0.00)
    FROM dbo.Accounts;

    SELECT @CompletedTransfers = COUNT(*)
    FROM dbo.Transactions
    WHERE Status = 'COMPLETED';

    SELECT
        CASE WHEN @NegativeBalances = 0 AND @OrphanTransactions = 0 THEN 'PASS' ELSE 'FAIL' END AS IntegrityStatus,
        @TotalSystemBalance AS TotalSystemBalance,
        @NegativeBalances AS NegativeBalanceCount,
        @OrphanTransactions AS OrphanTransactionCount,
        @CompletedTransfers AS CompletedTransferCount;
END
GO
