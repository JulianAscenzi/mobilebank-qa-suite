# MobileBank QA Suite — End-to-End Mobile, API, SQL & Diagnostics

[![QA Suite CI](https://github.com/JulianAscenzi/mobilebank-qa-suite/actions/workflows/qa-suite.yml/badge.svg)](https://github.com/JulianAscenzi/mobilebank-qa-suite/actions/workflows/qa-suite.yml)

**MobileBank QA Suite** is an end-to-end Quality Assurance & Test Automation portfolio project built around a runnable simulated banking System Under Test (**Spring Boot 3 + Java 21 + SQL Server 2022 + Mobile-first Web UI**).

![MobileBank QA Suite demo (10s): Pixel 7 & iPhone 14 Playwright E2E flows](evidence/mobilebank-demo.gif)

It demonstrates multi-layer testing across **Mobile E2E (Appium + WebdriverIO & Playwright)**, **REST & SOAP APIs (Postman / Newman + MockMvc)**, **Java Unit & Integration Testing (JUnit 5, Mockito, Testcontainers)**, **SQL Server Stored Procedure Validation**, **Structured Server Log Diagnostics**, and **Traceable Defect Management**.

---

## Architecture

```mermaid
flowchart TB
    subgraph QA_Suites["QA Automation & Testing Layers"]
        APPIUM["Appium + WebdriverIO\n(Android UiAutomator2 / iOS XCUITest)"]
        PW["Playwright E2E\n(Pixel 7 & iPhone 14)"]
        NEWMAN["Postman / Newman\n(REST JSON + SOAP XML)"]
        JUNIT["JUnit 5 + Mockito +\nMockMvc + Testcontainers"]
        SQLQA["T-SQL Integrity Checks &\nPython Log Analyzer"]
    end

    subgraph SUT["Simulated MobileBank SUT"]
        UI["Mobile Web / Hybrid UI\n(Biometric, Balances, Transfers)"]
        API["Spring Boot 3 API (Java 21)\nREST + JWT + SOAP /ws/accounts"]
        LOGS["Structured JSON Logs\n(X-Correlation-ID, Latency ms)"]
        DB[("SQL Server 2022\nTables + Stored Procedures")]
    end

    APPIUM -. "Native Capabilities & POM" .-> UI
    PW --> UI
    UI --> API
    NEWMAN --> API
    JUNIT --> API
    JUNIT --> DB
    API --> DB
    API --> LOGS
    SQLQA --> DB
    SQLQA --> LOGS
```

---

## Repository Structure

| Directory | Purpose |
|---|---|
| `sut-backend/` | Spring Boot 3 (Java 21) REST + SOAP SUT, mobile-first Web UI, and JUnit 5 / Mockito / MockMvc / Testcontainers tests |
| `db-sqlserver/` | T-SQL schema, atomic Stored Procedures (`sp_ExecuteTransfer`, `sp_GetAccountBalance`, `sp_VerifyTransactionIntegrity`), seed data & QA queries |
| `mobile-appium-wdio/` | TypeScript Appium + WebdriverIO Page Object Model targeting Android (`UiAutomator2`), iOS (`XCUITest`), and headless mobile web |
| `e2e-playwright/` | Playwright mobile-viewport E2E suite (`Pixel 7` & `iPhone 14`) capturing screenshots, JUnit XML & HTML reports |
| `api-postman/` | Parameterized Postman v2.1 collection & environments (`local`, `ci`) with JS schema, JWT, SLA & SOAP XML assertions |
| `logs-analysis/` | Python structured log parser computing `p50`/`p95`/`max` latencies, error distribution & `X-Correlation-ID` traces |
| `docs/` | Master Test Plan, Test Cases Catalog, Requirements Traceability Matrix (RTM), and reproducible Bug Reports (`BUG-001`..`BUG-003`) |
| `scripts/` | End-to-end orchestration (`run-all-qa.sh`) and SQL Server verification (`verify-sqlserver.sh`) |

---

## Quick Start

### 1. Run Full End-to-End QA Suite
```bash
bash scripts/run-all-qa.sh
# Or override port if 8080 is in use:
SERVER_PORT=18080 bash scripts/run-all-qa.sh
```

> **Note on Simulated QA SUT**: Default passwords, SQL Server credentials (`MobileBank_Qa2026!`), and JWT fallback secrets in `application.yml` and `docker-compose.yml` are strictly for local QA/CI simulation. Native Appium configs (`wdio.android.conf.ts`, `wdio.ios.conf.ts`) target external `.apk`/`.app` builds not bundled in this repository.

### 2. Run Individual Layers

#### Java Unit, MockMvc & Testcontainers (SQL Server)
```bash
cd sut-backend
./mvnw verify
```

#### Start SQL Server 2022 & Initialize Schema + Stored Procedures
```bash
docker compose up -d sqlserver
docker compose up sqlserver-init
```

#### Postman / Newman REST & SOAP Suite
```bash
bash api-postman/scripts/run-newman.sh api-postman/environments/local.postman_environment.json
```

#### Playwright Mobile E2E (Pixel 7 & iPhone 14)
```bash
cd e2e-playwright
npm install
npx playwright test
```

#### Appium + WebdriverIO Type Check & Mobile Profile
```bash
cd mobile-appium-wdio
npm install
npm run typecheck
```

#### SQL Server Integrity & Log Diagnostics
```bash
bash scripts/verify-sqlserver.sh
python3 logs-analysis/analyze_logs.py --input logs/mobilebank-api.log --output evidence/logs/log-analysis-report.md
```

---

## Seeded-Bug Reproduction Mode (`QA_SEEDED_BUGS=true`)

By default (`QA_SEEDED_BUGS=false`), the SUT passes 100% of automated suites. Launch with `QA_SEEDED_BUGS=true` to deterministically reproduce the 3 documented defects:
- **BUG-001**: [Daily transfer limit bypass](docs/04-bug-reports/BUG-001-transfer-daily-limit-bypass.md)
- **BUG-002**: [SOAP lowercase currency contract violation](docs/04-bug-reports/BUG-002-soap-lowercase-currency-contract-violation.md)
- **BUG-003**: [Biometric login bypasses locked-account check](docs/04-bug-reports/BUG-003-biometric-login-locked-account-bypass.md)

---

## QA Documentation
- [01 - Master Test Plan](docs/01-test-plan.md)
- [02 - Test Cases Catalog](docs/02-test-cases.md)
- [03 - Requirements Traceability Matrix](docs/03-traceability-matrix.md)
- [04 - Bug Reports](docs/04-bug-reports/)
