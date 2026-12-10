USE MobileBankQA;
GO

-- 1. Account balances snapshot
SELECT u.Username, a.AccountNumber, a.AccountType, a.Currency, a.Balance, a.DailyTransferLimit, a.Status
FROM dbo.Accounts a
INNER JOIN dbo.Users u ON a.UserId = u.UserId
ORDER BY a.AccountNumber;

-- 2. Recent transactions with source & destination account numbers
SELECT TOP 20
    t.TransactionId,
    src.AccountNumber AS FromAccount,
    dst.AccountNumber AS ToAccount,
    t.Amount,
    t.Currency,
    t.Status,
    t.CorrelationId,
    t.CreatedAt
FROM dbo.Transactions t
INNER JOIN dbo.Accounts src ON t.FromAccountId = src.AccountId
INNER JOIN dbo.Accounts dst ON t.ToAccountId = dst.AccountId
ORDER BY t.CreatedAt DESC;

-- 3. Invariant & Audit Trail verification via Stored Procedure
EXEC dbo.sp_VerifyTransactionIntegrity;
GO
