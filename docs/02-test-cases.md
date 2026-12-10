# Test Cases Catalog — MobileBank QA Suite

## 1. Mobile & UI E2E Test Cases (Functional, Regression & Boundary)

| Test ID | Type | Title | Preconditions | Steps | Expected Result |
|---|---|---|---|---|---|
| **TC-MOB-001** | Functional | Valid Biometric Login | User `qa_primary` active; biometric enrolled | 1. Open app<br>2. Enter `qa_primary`<br>3. Tap biometric login & simulate valid scan | Redirects to dashboard; badge displays `BIOMETRIC`; user name shown |
| **TC-MOB-002** | Negative | Failed Biometric Prompt | User `qa_primary` active | 1. Tap biometric login<br>2. Simulate failed hardware scan | Remains on login screen; error banner shows `ERR_BIOMETRIC_INVALID` |
| **TC-MOB-003** | Boundary / Security | Biometric Login on Locked Account | User `qa_locked` has `IsLocked = 1` | 1. Enter `qa_locked`<br>2. Simulate valid biometric scan | Access denied (`423`); error banner displays `ERR_ACCOUNT_LOCKED` |
| **TC-MOB-004** | Regression | Balance Inquiry & Privacy Mask Toggle | Authenticated as `qa_primary` | 1. Observe formatted `USD` balance<br>2. Tap `Hide`<br>3. Tap `Show`<br>4. Switch to savings `MB-1001-0002` | Balance masks to `••••••`, restores on `Show`, updates to `USD 10,000.00` |
| **TC-MOB-005** | Functional | Fund Transfer & Receipt Verification | `qa_primary` balance >= `15.00` | 1. Enter destination `MB-2001-0001`<br>2. Amount `15.00`<br>3. Submit transfer | Receipt displays `Transfer COMPLETED`, `TxID`, `CID`, and debited balance |
| **TC-MOB-006** | Boundary | Overdraft Transfer Rejected | `qa_low_balance` balance `15.00` | 1. Login as `qa_low_balance`<br>2. Attempt transfer of `500.00` | Transfer blocked; error displays `ERR_INSUFFICIENT_FUNDS`; balance unchanged |
| **TC-E2E-007** | Integration | UI Transfer Matches REST Balance | Authenticated in UI & API | 1. Read balance via `GET /balance`<br>2. Transfer `10.00` via UI<br>3. Re-read `GET /balance` | API balance decreases by exactly `10.00` |

---

## 2. REST & SOAP API Test Cases (Postman / Newman & MockMvc)

| Test ID | Protocol | Title | Input / Payload | Expected HTTP & Assertions |
|---|---|---|---|---|
| **TC-API-001** | REST | Health Endpoint | `GET /api/v1/health` | `200 OK`; `status == "UP"`; `X-Correlation-ID` header present |
| **TC-API-002** | REST | Password Login & JWT Schema | `POST /api/v1/auth/login` (`qa_primary`) | `200 OK`; valid 3-segment JWT; matches `AuthResponse` JSON schema |
| **TC-API-003** | REST | Biometric Login Token Exchange | `POST /api/v1/auth/biometric` | `200 OK`; `authMethod == "BIOMETRIC"`; JWT issued |
| **TC-API-004** | REST | Locked Account Biometric Rejection | `POST /api/v1/auth/biometric` (`qa_locked`) | `423 Locked`; `errorCode == "ERR_ACCOUNT_LOCKED"` |
| **TC-API-005** | REST | Invalid Password Rejection | `POST /api/v1/auth/login` (wrong password) | `401 Unauthorized`; `errorCode == "ERR_INVALID_CREDENTIALS"` |
| **TC-API-006** | REST | List Accounts JSON Schema | `GET /api/v1/accounts` + Bearer JWT | `200 OK`; non-empty array; `currency` matches `^[A-Z]{3}$` |
| **TC-API-007** | REST | Account Balance Inquiry | `GET /api/v1/accounts/MB-1001-0001/balance` | `200 OK`; `balance >= 0`; `remainingDailyLimit >= 0` |
| **TC-API-008** | REST | Missing JWT Guard | `GET /api/v1/accounts/MB-1001-0001/balance` (no header) | `401 Unauthorized`; `errorCode == "ERR_MISSING_JWT"` |
| **TC-API-009** | REST | Valid Transfer & Correlation Echo | `POST /api/v1/transfers` (`25.00`) | `201 Created`; `status == "COMPLETED"`; echoes `X-Correlation-ID` |
| **TC-API-010** | REST | Boundary: Zero Amount Transfer | `POST /api/v1/transfers` (`0.00`) | `400 Bad Request`; `ERR_VALIDATION` or `ERR_INVALID_AMOUNT` |
| **TC-API-011** | REST | Boundary: Daily Limit Exceeded | `POST /api/v1/transfers` (`2500.00`, limit `2000.00`) | `422 Unprocessable Entity`; `errorCode == "ERR_DAILY_LIMIT_EXCEEDED"` |
| **TC-API-012** | REST | Negative: Insufficient Funds | `POST /api/v1/transfers` (`99999.00`) | `422 Unprocessable Entity`; `errorCode == "ERR_INSUFFICIENT_FUNDS"` |
| **TC-API-013** | REST / Security | Horizontal Authorization (BOLA/IDOR) | `qa_secondary` JWT querying `MB-1001-0001` | `404 Not Found`; `errorCode == "ERR_ACCOUNT_NOT_FOUND"` |
| **TC-API-014** | REST | Idempotent Transfer Retry | Duplicate `POST /api/v1/transfers` with same `Idempotency-Key` | `201 Created`; identical `transactionId`; single debit only |
| **TC-SOAP-001** | SOAP | ValidateAccount Contract | `<acc:ValidateAccountRequest>` (`MB-1001-0001`) | `200 OK`; `text/xml`; `<acc:valid>true</acc:valid>`; `<acc:currency>` matches `^[A-Z]{3}$` |
| **TC-SOAP-002** | SOAP | GetClearingStatus Contract | `<acc:GetClearingStatusRequest>` (`MB-2001-0001`) | `200 OK`; `clearingNetwork == "ACH-INSTANT"`; `eligible == true` |
| **TC-SOAP-003** | SOAP | Unknown Account SOAP Fault | `<acc:ValidateAccountRequest>` (`MB-9999-9999`) | `500 Internal Server Error`; `<faultcode>soap:Server</faultcode>` |
| **TC-SOAP-004** | SOAP | XSD & WSDL Contract Enforcement | `GET /ws/accounts.wsdl` & invalid `<accountNumber>12</accountNumber>` | WSDL `200 OK`; XSD violation returns `soap:Client` Fault |

---

## 3. SQL Server Stored Procedures & Log Diagnostics Test Cases

| Test ID | Layer | Title | Verification Method | Expected Result |
|---|---|---|---|---|
| **TC-SQL-001** | SQL Server | Atomic Debit/Credit & Audit Log | `SqlServerStoredProcedureIT` + `sp_ExecuteTransfer` | Source debited, destination credited, `Transactions` & `AuditLogs` rows share `CorrelationId` |
| **TC-SQL-002** | SQL Server | Rollback on Daily Limit Breach | `SqlServerStoredProcedureIT` (`2500.00` > `2000.00`) | Throws SQL error `50005`; balances unchanged |
| **TC-SQL-003** | SQL Server | System Reconciliation Invariant | `EXEC dbo.sp_VerifyTransactionIntegrity` | `IntegrityStatus = 'PASS'`, `NegativeBalanceCount = 0`, `OrphanTransactionCount = 0` |
| **TC-SQL-004** | SQL Server | Parallel Transfer Concurrency Safety | `MobileBankE2EIntegrationIT` (6 concurrent threads) | `SERIALIZABLE` + `UPDLOCK` blocks limit/balance race conditions; integrity `PASS` |
| **TC-LOG-001** | Server Logs | Latency & Error Traceability | `python3 logs-analysis/analyze_logs.py` | Parses all requests, computes `p50`/`p95`/`max` ms, groups error codes with `X-Correlation-ID` |

---

## 4. Exploratory Testing Charters
- **Charter EXP-01**: Rapidly toggle account selector and balance mask while submitting concurrent transfers on slow network throttling to verify UI state consistency and SQL `UPDLOCK` serialization.
- **Charter EXP-02**: Send malformed XML / XXE doctype payloads to `/ws/accounts` to confirm secure XML parser rejection (`soap:Client` Fault) without leaking stack traces.
