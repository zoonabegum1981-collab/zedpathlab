# MFA security implementation notes

## Implemented on the MFA branch

- RFC 6238 TOTP using HMAC-SHA1, six digits, a 30-second period and a one-step clock-skew window.
- TOTP moving-factor persistence to reject reuse of an already accepted time-step.
- AES-256-GCM encryption for pending and active authenticator secrets. Each envelope uses a fresh 96-bit nonce and versioned authenticated additional data.
- Tenant-scoped database records for credentials, opaque one-time login/setup challenges and recovery codes, with tenant-matched foreign keys.
- Password-verified enrollment; activation occurs only after a valid authenticator code.
- Privileged-role enforcement for `LAB_ADMIN`, `LAB_MANAGER`, `PATHOLOGIST`, `QUALITY_MANAGER`, and users with `mfa_required`.
- Short-lived opaque challenge tokens stored only as SHA-256 hashes. The password step does not issue a bearer access token for an MFA-required account.
- Ten single-use recovery codes per enrollment. Codes contain 96 bits of random entropy and are stored as individually salted one-way hashes.
- Five failed verification attempts trigger a 15-minute account lockout. Successful verification resets the failure counter.
- Audit events for challenge issuance, enrollment, enablement, challenge outcomes and recovery-code use.
- Frontend sign-in challenge, first-admin enrollment and account settings enrollment screens. Settings enrollment requires current-password confirmation.

## Encryption key

When MFA is enabled, the application requires `MFA_ENCRYPTION_KEY_B64` to decode to exactly 32 random bytes. Generate a key with a cryptographically secure generator, Base64-encode it, and store it in the deployment's secret manager. Never commit the key, put it in a frontend environment variable, or reuse the JWT signing key.

For local development, generate a key with:

```sh
openssl rand -base64 32
```

Set `ZEDPATHLAB_MFA_ENABLED=true` only after security review and successful CI. With the flag enabled, the Spring context fails to start if the key is missing, malformed, or the wrong length. Keep the flag false in current environments.

## Still required before activation

- Successful backend integration tests and frontend build on this branch; no CI success is claimed yet.
- Independent security review of the challenge, recovery-code and lockout implementation.
- Account recovery/password reset with session revocation (tracked as a separate security phase).
- Operational rate limits at the network/API edge, monitoring and alerting for MFA abuse.
- Secure key backup, rotation and re-encryption procedures; synchronized server clocks.
- HTTPS/TLS for all enrollment and login traffic; never expose the provisioning URI or secret through logs or analytics.
- Verification of the first-administrator bootstrap and recovery procedure in a controlled non-production environment.
- Full end-to-end and tenant-isolation tests, plus review of audit retention and restricted database privileges.

Do not use real patient data while these gates or the wider production release checklist remain open.
