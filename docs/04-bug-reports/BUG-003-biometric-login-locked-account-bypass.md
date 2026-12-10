# BUG-003: Biometric Login Bypasses Locked Account Check

- **Severity**: Critical (Security)
- **Priority**: P1 (Immediate Fix)
- **Component**: `AuthService.loginWithBiometric` (`/api/v1/auth/biometric`)
- **Requirement**: `REQ-AUTH-02` (`TC-MOB-003`, `TC-API-004`)
- **Environment**: `MobileBank SUT` with `QA_SEEDED_BUGS=true`

## Summary
When `QA_SEEDED_BUGS=true`, `AuthService.loginWithBiometric()` omits the `user.locked()` verification, allowing a locked user (`qa_locked`, `IsLocked = 1`) to obtain a valid JWT token via biometric authentication while password login properly blocks them with `423 Locked`.

## Steps to Reproduce
1. Start the SUT with `QA_SEEDED_BUGS=true`.
2. Open the MobileBank web app (or send a REST request to `POST /api/v1/auth/biometric`).
3. Enter username `qa_locked` and click **Login with Biometrics** -> **Simulate Valid Biometric**.

## Expected Result
- HTTP `423 Locked` with `errorCode: "ERR_ACCOUNT_LOCKED"`, denying session creation.

## Actual Result
- HTTP `200 OK` returning a signed Bearer JWT for the locked account and rendering the authenticated dashboard.

## Automated Detection & Log Evidence
Captured in `logs/seeded-bugs.log`:
```json
{"timestamp":"2026-12-09T23:48:59.218936161Z","level":"INFO","correlationId":"newman-1796860139206-7919","method":"POST","path":"/api/v1/auth/biometric","status":200,"durationMs":4,"errorCode":"NONE","seededBugs":true}
```
Detected automatically by:
- Playwright (`TC-MOB-003: denies biometric login for locked user account`)
- Appium/WebdriverIO (`TC-MOB-003`)
- Newman (`Biometric Login (Locked Account - BUG-003 Guard)`)
