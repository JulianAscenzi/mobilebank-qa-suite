USE MobileBankQA;
GO

IF NOT EXISTS (SELECT 1 FROM dbo.Users WHERE Username = 'qa_primary')
BEGIN
    INSERT INTO dbo.Users (Username, PasswordHash, BiometricToken, FullName, IsLocked)
    VALUES
        ('qa_primary', '$2a$10$seaTyqBS4JO6X1VTsMeaC.kr.QOjyUpN8A7QvmfWCGDVyNsrIKaYy', 'bio-token-primary-001', 'Julian Ascenzi', 0),
        ('qa_secondary', '$2a$10$seaTyqBS4JO6X1VTsMeaC.kr.QOjyUpN8A7QvmfWCGDVyNsrIKaYy', 'bio-token-secondary-002', 'Sofia Martinez', 0),
        ('qa_low_balance', '$2a$10$seaTyqBS4JO6X1VTsMeaC.kr.QOjyUpN8A7QvmfWCGDVyNsrIKaYy', 'bio-token-low-003', 'Lucas Fernandez', 0),
        ('qa_locked', '$2a$10$seaTyqBS4JO6X1VTsMeaC.kr.QOjyUpN8A7QvmfWCGDVyNsrIKaYy', 'bio-token-locked-004', 'Locked QA User', 1);
END
GO

IF NOT EXISTS (SELECT 1 FROM dbo.Accounts WHERE AccountNumber = 'MB-1001-0001')
BEGIN
    DECLARE @PrimaryId INT = (SELECT UserId FROM dbo.Users WHERE Username = 'qa_primary');
    DECLARE @SecondaryId INT = (SELECT UserId FROM dbo.Users WHERE Username = 'qa_secondary');
    DECLARE @LowId INT = (SELECT UserId FROM dbo.Users WHERE Username = 'qa_low_balance');
    DECLARE @LockedId INT = (SELECT UserId FROM dbo.Users WHERE Username = 'qa_locked');

    INSERT INTO dbo.Accounts (UserId, AccountNumber, AccountType, Currency, Balance, DailyTransferLimit, Status)
    VALUES
        (@PrimaryId, 'MB-1001-0001', 'CHECKING', 'USD', 5000.00, 2000.00, 'ACTIVE'),
        (@PrimaryId, 'MB-1001-0002', 'SAVINGS', 'USD', 10000.00, 5000.00, 'ACTIVE'),
        (@SecondaryId, 'MB-2001-0001', 'CHECKING', 'USD', 1200.00, 1500.00, 'ACTIVE'),
        (@LowId, 'MB-3001-0001', 'CHECKING', 'USD', 15.00, 500.00, 'ACTIVE'),
        (@LockedId, 'MB-4001-0001', 'CHECKING', 'USD', 800.00, 500.00, 'LOCKED');
END
GO
