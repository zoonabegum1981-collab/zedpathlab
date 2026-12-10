# Verified account recovery

## Implemented on `security/account-recovery`

- New accounts start with `app_user.email_verified=false`; existing accounts are also unverified by default after migration.
- A user can request a verification token for the registered tenant/email pair. The response is generic to avoid account enumeration.
- Password reset is available only after the account email has been verified.
- Verification tokens expire after 30 minutes; password-reset tokens expire after 15 minutes.
- Tokens are 256-bit random opaque values. Only SHA-256 hashes are persisted; the raw token is delivered by SMTP and never returned by the API.
- Tokens are purpose-bound, tenant/user-scoped, single-use and consumed under a database row lock.
- Issuing a new token invalidates older outstanding tokens of the same purpose. Requests are throttled to one per account/purpose per 60 seconds.
- Password reset requires 12 or more characters and no more than 72 UTF-8 bytes (to match the configured BCrypt password encoder), updates the BCrypt password hash and increments `app_user.token_version` in the same transaction, revoking all existing sessions.
- Audit events are recorded for verification issuance/completion, reset requests and successful password resets.
- The login screen includes password-reset and email-verification flows.

## API

- `POST /api/auth/recovery/verification/request` — `{tenantId,email}`
- `POST /api/auth/recovery/verification/confirm` — `{token}`
- `POST /api/auth/recovery/password/request` — `{tenantId,email}`
- `POST /api/auth/recovery/password/reset` — `{token,newPassword}`

Request endpoints always return the same accepted message whether or not an account is eligible. Tokens are not included in API responses. If legacy data contains multiple case-insensitive matches for a tenant/email pair, issuance fails closed rather than selecting an ambiguous account. Confirmation endpoints return a generic invalid/expired/already-used response.

## Configuration and activation

Keep `ZEDPATHLAB_ACCOUNT_RECOVERY_ENABLED=false` until SMTP delivery, sender identity, TLS and operational monitoring have been configured and tested. Configure `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_FROM`, `SMTP_AUTH` and `SMTP_STARTTLS` through a managed secret/configuration store. Never commit credentials. Use an authenticated SMTP relay with STARTTLS required and server-identity verification enabled; do not use a developer workstation SMTP service in production.

Email verification must be completed before password reset can be requested. Existing users are not silently marked verified by the migration. A controlled identity-proofing process is still required for accounts whose email address cannot safely be trusted.

## Review and validation still required

- CI on this branch, including backend integration tests and frontend build.
- Security review of SMTP relay configuration, token handling, abuse/rate limiting and audit coverage.
- Add network/API-edge rate limits, CAPTCHA or equivalent abuse controls where appropriate, and alerting for repeated requests.
- Verify email deliverability, SPF/DKIM/DMARC, sender-domain ownership and support procedures.
- Add administrative recovery for users who lose access to their registered mailbox; do not bypass verification through an insecure support workflow.
- Integration tests now cover token expiry, single use, tenant isolation, per-account request throttling, password update and token-version revocation. Add independent load/abuse tests and test real relay delivery before enabling.
- Confirm password policy, privacy retention, incident response and jurisdictional requirements.

Do not enable this feature in production or use real patient data until all security and release gates are independently reviewed and passed.
