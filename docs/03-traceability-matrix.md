# Requirements Traceability Matrix (RTM)

| Requirement ID | Requirement Description | Test Case IDs | Automated Coverage | Linked Defects |
|---|---|---|---|---|
| **REQ-AUTH-01** | Users can authenticate with username/password and receive a signed HS256 JWT | `TC-API-002`, `TC-API-005` | `AuthServiceTest`, `AuthControllerMockMvcTest`, Newman (`01 - Authentication`) | — |
| **REQ-AUTH-02** | Mobile clients support biometric authentication and block locked user accounts | `TC-MOB-001`, `TC-MOB-002`, `TC-MOB-003`, `TC-API-003`, `TC-API-004` | `AuthServiceTest`, `AuthControllerMockMvcTest`, Playwright (`biometric-login.spec.ts`), Appium (`biometric-login.spec.ts`), Newman | **BUG-003** |
| **REQ-ACC-01** | Authenticated users query only their own real-time balances and limits (BOLA protected) | `TC-MOB-004`, `TC-API-006`, `TC-API-007`, `TC-API-008`, `TC-API-013` | `AccountControllerMockMvcTest`, `MobileBankE2EIntegrationIT`, Playwright, Appium, Newman (`02 - Accounts`) | **BUG-003** (indirect auth bypass) |
| **REQ-TX-01** | Fund transfers execute atomically via `sp_ExecuteTransfer` with concurrency & `Idempotency-Key` guards | `TC-MOB-005`..`TC-MOB-007`, `TC-E2E-007`, `TC-API-009`..`TC-API-014`, `TC-SQL-001`..`TC-SQL-004` | `TransferServiceTest`, `TransferControllerMockMvcTest`, `SqlServerStoredProcedureIT`, `MobileBankE2EIntegrationIT`, Playwright, Appium, Newman | **BUG-001** |
| **REQ-SOAP-01** | Interbank SOAP 1.1 service validates against `accounts.xsd`/`accounts.wsdl` and enforces ISO-4217 currency | `TC-SOAP-001`..`TC-SOAP-004` | `AccountSoapControllerMockMvcTest`, Newman (`04 - Interbank Validation`) | **BUG-002** |
| **REQ-OBS-01** | Every API request propagates `X-Correlation-ID` and logs latency/errors for diagnostics | `TC-API-001`, `TC-API-009`, `TC-LOG-001` | `CorrelationLoggingFilter`, Newman global tests, `logs-analysis/analyze_logs.py` | — |
