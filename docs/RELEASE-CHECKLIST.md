# Production release checklist
- [ ] MFA enrollment and challenge for privileged accounts; account recovery and session revocation.
- [ ] Tenant isolation at service and database boundaries; automated cross-tenant access tests.
- [ ] Complete and clinically validate catalogue, booking, specimen, result-entry and report-review workflows.
- [ ] Immutable audit events for authentication, access, clinical changes, report authorization and report-link access.
- [ ] Clinical calculations, reference intervals, units, flags and report templates validated by qualified laboratory staff.
- [ ] Secure PDF generation, report versioning, access controls, retention and download auditing.
- [ ] Billing, invoices, payment reconciliation, refunds/credit notes and tax/accounting rules validated for deployment jurisdiction.
- [ ] Approved SMS provider, patient consent, delivery callbacks, secret rotation and optional OTP verification; test expiring one-use links end to end.
- [ ] Signed license issuance/verification, offline policy, expiry, revocation, admin utility and plan enforcement.
- [ ] Unit, integration, API, security, migration and end-to-end tests, including tenant isolation and clinical edge cases.
- [ ] Encryption at rest and in transit, TLS, rate limiting, vulnerability scanning, backup/restore, monitoring and incident response.
- [ ] Windows installer tested on supported Windows versions; executable and updates code-signed and installation/uninstall tested.
- [ ] Privacy, regulatory, clinical safety and operational review before patient use.

## Current build note
The GitHub Actions pipeline currently builds the backend and frontend and produces an unsigned Windows NSIS installer artifact. This confirms build/packaging only; it is not a clinical acceptance test, a signed release, or evidence of production readiness.
