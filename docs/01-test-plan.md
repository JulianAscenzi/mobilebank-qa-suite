# Master Test Plan — MobileBank QA Suite

## 1. Objective & Scope

This Test Plan defines the end-to-end quality assurance strategy for **MobileBank**, covering mobile client journeys (Android & iOS), REST/JSON & SOAP/XML backend APIs, SQL Server transactional integrity, and structured server log diagnostics.

### In Scope
- **Mobile E2E & Manual Testing**: Password & biometric authentication (Face ID / Touch ID / Fingerprint), account balance inquiry, privacy masking, and fund transfers (functional, regression, boundary/edge, exploratory).
- **REST & SOAP API Verification**: JWT authentication, JSON Schema validation, HTTP status & SLA latency assertions (`< 2500 ms`), and SOAP 1.1 XML contract & Fault validation.
- **Database & Stored Procedure Integrity**: SQL Server 2022 atomic transfers (`sp_ExecuteTransfer`), balance & daily limit calculation (`sp_GetAccountBalance`), and reconciliation (`sp_VerifyTransactionIntegrity`).
- **Backend Unit & Component Testing**: JUnit 5, Mockito, MockMvc, and Testcontainers (`MSSQLServerContainer`).
- **Server Log Diagnostics**: Correlation ID (`X-Correlation-ID`) tracing, latency percentiles (`p50`, `p95`, `max`), and error-code aggregation.

### Out of Scope
- Third-party payment processor settlement networks outside the simulated SOAP clearing service.
- Native OS hardware biometric sensor drivers beyond Appium/WebdriverIO simulation hooks (`fingerPrint`, `touchId`).

---

## 2. Test Strategy & Automation Pyramid

| Layer | Tools & Frameworks | Execution Trigger | Focus |
|---|---|---|---|
| **Unit & Service** | JUnit 5, Mockito | Every commit / PR | Business rules, boundary checks, error handling |
| **API Web Layer** | Spring MockMvc | Every commit / PR | HTTP serialization, JWT filter, REST & SOAP contracts |
| **DB Integration** | Testcontainers (SQL Server 2022) | CI / `mvnw verify` | Stored procedure locking, rollback, invariant integrity |
| **REST & SOAP Contract** | Postman + Newman (`htmlextra`, `junit`) | CI / Local QA run | End-to-end HTTP flows, schemas, JWT, SOAP XML |
| **Mobile-Viewport E2E** | Playwright (Pixel 7 & iPhone 14) | CI / Local QA run | Full browser mobile UI flows + API consistency |
| **Native Mobile E2E** | Appium + WebdriverIO (UiAutomator2 / XCUITest) | Device Lab / Local Appium | Native accessibility selectors & biometric hardware mocks |
| **DB & Log Diagnostics** | `sqlcmd` + `analyze_logs.py` | Post-test verification | Zero negative balances, audit trail completeness, latency p95 |

---

## 3. Test Environments & Seeded-Defect Mode

- **Clean Mode (`QA_SEEDED_BUGS=false`, default)**: All automated suites must pass 100%.
- **Defect Reproduction Mode (`QA_SEEDED_BUGS=true`)**: Deterministically activates `BUG-001`, `BUG-002`, and `BUG-003` so QA engineers can verify automated failure detection, capture logs/screenshots, and validate regression guards.

---

## 4. Entry & Exit Criteria

### Entry Criteria
- SQL Server 2022 container healthy and initialized (`01_schema.sql`, `02_stored_procedures.sql`, `03_seed_data.sql`).
- MobileBank Spring Boot SUT healthy at `/api/v1/health` (`status: UP`).

### Exit Criteria
- 100% pass rate on JUnit 5, Mockito, MockMvc, Testcontainers, Newman REST/SOAP, and Playwright suites in Clean Mode.
- `dbo.sp_VerifyTransactionIntegrity` returns `IntegrityStatus = 'PASS'` with `NegativeBalanceCount = 0` and `OrphanTransactionCount = 0`.
- Server log analysis report generated with `X-Correlation-ID` traces attached for all documented defects.

---

## 5. Risks & Mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| Concurrent transfers causing race conditions / double spend | High | `SERIALIZABLE` + `UPDLOCK, ROWLOCK` inside `sp_ExecuteTransfer` verified via Testcontainers |
| XML/SOAP contract drift breaking interbank consumers | High | Automated regex & schema assertions in Newman and MockMvc XPath tests |
| Missing physical Android/iOS devices in Linux CI | Medium | Dual strategy: Appium/WebdriverIO POM for device labs + Playwright mobile-viewport E2E in CI |
