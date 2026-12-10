# BUG-001: Daily Transfer Limit Bypassed During Transfer Execution

- **Severity**: Critical
- **Priority**: P1 (Immediate Fix)
- **Component**: `TransferService` / `dbo.sp_ExecuteTransfer`
- **Requirement**: `REQ-TX-01` (`TC-API-011`)
- **Environment**: `MobileBank SUT` with `QA_SEEDED_BUGS=true`

## Summary
When `QA_SEEDED_BUGS=true`, `TransferService.executeTransfer()` passes `bypassDailyLimitCheck = true` to `dbo.sp_ExecuteTransfer`, allowing transfers exceeding the configured `DailyTransferLimit` (`USD 2,000.00` on account `MB-1001-0001`) to succeed with `201 Created` instead of `422 Unprocessable Entity` (`ERR_DAILY_LIMIT_EXCEEDED`).

## Steps to Reproduce
1. Start the SUT with `QA_SEEDED_BUGS=true`.
2. Authenticate as `qa_primary` via `POST /api/v1/auth/login`.
3. Send a transfer exceeding the daily limit of `2000.00`:
   ```json
   POST /api/v1/transfers
   {
     "fromAccountNumber": "MB-1001-0001",
     "toAccountNumber": "MB-2001-0001",
     "amount": 2500.00,
     "reference": "Exceeds 2000 daily limit"
   }
   ```

## Expected Result
- HTTP `422 Unprocessable Entity`
- JSON payload contains `"errorCode": "ERR_DAILY_LIMIT_EXCEEDED"`.

## Actual Result
- HTTP `201 Created` with `"status": "COMPLETED"` and source account debited by `2500.00`.

## SQL Verification Evidence
```sql
SELECT AccountNumber, DailyTransferLimit, Balance FROM dbo.Accounts WHERE AccountNumber = 'MB-1001-0001';
-- DailyTransferLimit = 2000.00, yet sp_ExecuteTransfer recorded a 2500.00 COMPLETED transaction.
```

## Log Evidence
Captured in `logs/seeded-bugs.log` during `QA_SEEDED_BUGS=true` execution:
```json
{"timestamp":"2026-12-09T23:48:59.642347805Z","level":"INFO","correlationId":"newman-1796860139626-9575","method":"POST","path":"/api/v1/transfers","status":201,"durationMs":7,"errorCode":"NONE","seededBugs":true}
```
Detected automatically by Newman assertion `Boundary: Daily Limit Exceeded (422 - BUG-001 Guard)`.
