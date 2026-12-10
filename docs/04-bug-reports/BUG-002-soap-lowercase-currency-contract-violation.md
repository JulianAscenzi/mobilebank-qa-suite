# BUG-002: SOAP ValidateAccountResponse Returns Lowercase Currency Violating XSD Contract

- **Severity**: Major
- **Priority**: P2
- **Component**: `SoapAccountService` (`/ws/accounts`)
- **Requirement**: `REQ-SOAP-01` (`TC-SOAP-001`)
- **Environment**: `MobileBank SUT` with `QA_SEEDED_BUGS=true`

## Summary
When `QA_SEEDED_BUGS=true`, the SOAP 1.1 `ValidateAccountResponse` returns `<acc:currency>usd</acc:currency>` in lowercase instead of uppercase ISO-4217 (`USD`), violating the XML contract pattern `[A-Z]{3}`.

## Steps to Reproduce
1. Start the SUT with `QA_SEEDED_BUGS=true`.
2. Send a SOAP `ValidateAccountRequest` to `POST /ws/accounts`:
   ```xml
   <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:acc="http://mobilebank.com/ws/accounts">
      <soapenv:Header/>
      <soapenv:Body>
         <acc:ValidateAccountRequest>
            <acc:accountNumber>MB-1001-0001</acc:accountNumber>
         </acc:ValidateAccountRequest>
      </soapenv:Body>
   </soapenv:Envelope>
   ```

## Expected Result
- `<acc:currency>USD</acc:currency>` matching `/^[A-Z]{3}$/`.

## Actual Result
- `<acc:currency>usd</acc:currency>`, failing strict consumer XML schema and Newman regex assertion.

## Automated Detection & Log Evidence
Captured in `logs/seeded-bugs.log` (`correlationId: newman-1796860139705-8290`, `POST /ws/accounts`, `status: 200`, `seededBugs: true`) and detected automatically by Newman test `SOAP ValidateAccount (Valid Contract - BUG-002 Guard)` (`expected 'usd' to match /^[A-Z]{3}$/`).
