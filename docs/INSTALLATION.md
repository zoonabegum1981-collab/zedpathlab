# Development installation
Requirements: Java 21, Maven 3.9+, Node.js 22+, npm and Docker.

## Start services
1. Start PostgreSQL from the repository root: `docker compose up -d postgres`.
2. Export database settings and a unique JWT secret from `backend/.env.example`. Generate a local JWT secret with `openssl rand -base64 48`; never commit it.
3. Start API: `cd backend && mvn spring-boot:run`. Health endpoint: `http://localhost:8080/api/health`.
4. Copy `frontend/.env.example` to `frontend/.env`, set `VITE_API_BASE_URL`, then start the web app: `cd frontend && npm install && npm run dev`. Open `http://localhost:5173`.
5. Start desktop shell for development: `cd desktop && npm install && npm start`. In packaged builds Electron serves the bundled React web assets locally; the API remains a separately hosted service.

## One-time first administrator
Set `ZEDPATHLAB_BOOTSTRAP_ADMIN_ENABLED=true` and provide `BOOTSTRAP_LAB_NAME`, `BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_FULL_NAME`, and a strong `BOOTSTRAP_ADMIN_PASSWORD` (minimum 14 characters) in the API process environment. Start the API once; it creates a tenant, LAB_ADMIN account and grants the current permission catalogue. The startup log prints the generated tenant UUID. **Immediately disable the bootstrap flag and remove the bootstrap password from the environment.** The bootstrap refuses to create an account if the email already exists. Do not expose bootstrap settings to the browser or commit them.
The initial bootstrap account currently does not have MFA because the MFA enrollment and challenge flow remains a release requirement. Do not use it for real patient operations.

## RSA license keys
Generate an RSA 3072-bit key pair offline. Keep the PKCS#8 private key only in a managed secret store; never commit it. Set `LICENSE_PRIVATE_KEY_B64` to the Base64-encoded DER PKCS#8 private key and `LICENSE_PUBLIC_KEY_B64` to the Base64-encoded DER SubjectPublicKeyInfo public key. License issuance fails closed if the private key is not configured; verification fails closed if the public key is unavailable.
- `POST /api/admin/licenses` issues STARTER, PROFESSIONAL or ENTERPRISE licenses with TRIAL (15 days), MONTHLY, YEARLY or LIFETIME terms. Requires `LICENSE_ADMIN`.
- `GET /api/admin/licenses` lists licenses for the signed-in tenant.
- `POST /api/admin/licenses/{id}/revoke` revokes a tenant license.
- `POST /api/licenses/verify` verifies a signed license token and active database record.

## SMS provider
SMS is disabled by default. For Twilio, set `ZEDPATHLAB_SMS_PROVIDER=twilio` and configure `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, and `TWILIO_FROM_NUMBER` in the API secret store. The patient record must have a phone number and explicit SMS consent. Consent can be granted at registration or managed with `PATCH /api/patients/{id}/sms-consent` using `PATIENT_CONSENT_MANAGE`.
After specimen collection and report authorization, the API queues notifications after the database transaction commits. Sample messages contain status only. Report-ready messages include a random, hashed-at-rest, one-time report link that expires after 15 minutes and can be redeemed once; the public endpoint returns the PDF only after consuming a valid token. Message text does not include patient names, test results, report contents, or passwords. Delivery attempts are recorded in `sms_outbox`. Set `PUBLIC_REPORT_BASE_URL` to the externally reachable API base URL. Configure `ZEDPATHLAB_SECURITY_ALLOWED_ORIGIN_PATTERNS` for the exact web origin and local Electron origin patterns. The link is bearer access: anyone who obtains it can access that report until it expires or is consumed, so treat the URL as confidential. Delivery callback reconciliation and optional OTP verification remain unimplemented.

## Implemented API foundation
- `POST /api/auth/login` accepts `tenantId`, `email`, and `password`; returns a 15-minute HS256 bearer token containing tenant and permission claims.
- `GET/POST /api/patients`, `GET /api/patients/{id}`, and `PATCH /api/patients/{id}/sms-consent` provide tenant-scoped patient registry and consent operations.
- `GET/POST /api/catalogue/tests` and `GET /api/catalogue/tests/{id}` provide the test catalogue.
- `GET/POST /api/orders` creates and lists orders with one or more catalogue tests.
- `GET /api/specimens`, `POST /api/specimens`, and `POST /api/specimens/{id}/receive` track specimen collection and receipt.
- `POST /api/results` and `GET /api/orders/{orderId}/results` enter and retrieve result observations.
- `POST /api/orders/{orderId}/authorize` records report authorization only when every ordered test has a result and the order is in progress.
- `GET /api/orders/{orderId}/report.pdf` creates a PDF only for an authorized report; requires `RESULT_READ`.
- `GET/POST /api/billing/invoices`, `GET /api/billing/invoices/{id}`, `POST /api/billing/invoices/{id}/issue`, and `POST /api/billing/invoices/{id}/payments` provide tenant-scoped invoice creation, issue and payment recording; requires `BILLING_READ` or `BILLING_MANAGE`.

All clinical API endpoints require the corresponding permission code assigned to a role. The first bootstrap role receives all current permissions. The web client currently implements sign-in, patient registry, billing, and license administration. Test catalogue, order booking, specimen lifecycle, result entry, and report review are currently API-only.

Billing currently supports draft invoices, tax-rate arithmetic, issue, partial/full payments, and audit events. It does not yet implement refunds, credit notes, jurisdiction-specific tax calculations, invoice PDF templates, or accounting exports; validate tax and accounting rules with a qualified local professional before use. A signed distributable installer is not yet produced. Authentication MFA, account recovery, secure report access links/OTP, delivery callbacks, billing UI, license admin UI, automated clinical integration tests, backup/restore and clinical/regulatory validation remain release requirements. Do not use real patient data until those controls and the release checklist are complete.
