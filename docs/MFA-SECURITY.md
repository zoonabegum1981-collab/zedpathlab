# MFA security implementation notes

## Current scope

The MFA branch currently adds two isolated primitives:

- RFC 6238 TOTP generation and verification (HMAC-SHA1, 30-second period, six-digit codes, one-step clock-skew window).
- AES-256-GCM authenticated encryption for TOTP secrets. Each encryption uses a fresh 96-bit nonce and fixed, versioned additional authenticated data.

These primitives are not yet connected to enrollment, login, account recovery, or the user interface. MFA must remain disabled until those flows and their tests are complete.

## Encryption key

When MFA is enabled, the application requires `MFA_ENCRYPTION_KEY_B64` to decode to exactly 32 random bytes. Generate a key with a cryptographically secure generator, Base64-encode it, and store it in the deployment's secret manager. Never commit the key, put it in a frontend environment variable, or reuse the JWT signing key.

For local development, a key can be generated with:

```sh
openssl rand -base64 32
```

Set `ZEDPATHLAB_MFA_ENABLED=true` only after the full MFA rollout is complete. With the flag enabled, the Spring context fails to start if the key is missing, malformed, or the wrong length. Keep the flag false in current environments.

## Required before activation

- Persist pending and active TOTP secrets only as AES-GCM envelopes.
- Verify a TOTP before activating enrollment.
- Require MFA for privileged roles and users with `mfa_required`.
- Issue a short-lived, purpose-restricted challenge after password verification; never issue a full access token before the challenge succeeds.
- Add per-account and per-tenant challenge throttling and lockout.
- Generate single-use recovery codes, store only one-way hashes, and consume them atomically.
- Audit enrollment, enablement, disablement, challenge success/failure, and recovery-code use.
- Add tenant-isolation, token-purpose, lockout, recovery-code replay, and end-to-end frontend tests.
- Review clock synchronization and key rotation / re-encryption procedures operationally.

Do not use real patient data while these gates or the wider production release checklist remain open.
