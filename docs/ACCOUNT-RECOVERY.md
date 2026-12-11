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


## API-edge abuse controls required before activation

The current 60-second throttle is an application-level, per-account-and-purpose control. It is not sufficient by itself and must not be treated as network abuse protection. Before enabling either recovery endpoint, deploy and verify all of the following at the trusted ingress/API gateway:

- Apply distributed rate limits independently to verification requests, password-reset requests, token confirmations and password-reset submissions. Use multiple dimensions: source IP/network, tenant, and a keyed HMAC of the normalized tenant/email identifier. Do not store or emit raw email addresses as rate-limit keys.
- Enforce both short burst limits and rolling sustained limits. Choose thresholds from measured legitimate traffic and documented threat modelling; keep them configurable per environment. Add a global emergency circuit breaker for volumetric attacks.
- Return HTTP 429 with a bounded `Retry-After` value when a limit is reached. Keep request response bodies and normal timing behavior generic so rate limiting does not disclose whether an account exists. Do not return different account-specific quota messages.
- Trust client IP forwarding headers only from explicitly configured reverse proxies/load balancers. Strip untrusted inbound forwarding headers at the edge; never key limits directly from arbitrary `X-Forwarded-For` values.
- Add bot/automation detection and risk-based step-up (for example, CAPTCHA) when thresholds or risk signals warrant it. Do not make CAPTCHA the only rate limit.
- Ensure limits are shared across application replicas and survive restarts. Document gateway configuration, key rotation, threshold ownership and emergency override procedures.
- Emit privacy-minimized metrics and alerts for spikes, repeated failures, token guessing, distributed sources and delivery failures. Never log raw recovery tokens, passwords, full email addresses, message bodies or patient data.
- Add gateway-level automated tests for burst and sustained limits, distributed replicas, proxy-header spoofing, account-enumeration resistance, correct 429/Retry-After behavior and recovery after the window expires.

Activation acceptance criteria: a reviewed ingress policy is deployed in a staging environment; automated tests demonstrate the controls above; alert routing and on-call ownership are confirmed; and the security reviewer signs off. Until then, recovery remains disabled.

## Transactional email delivery and retry requirements

The current implementation sends SMTP synchronously inside the request transaction. Mocked `JavaMailSender` tests verify application behavior, but they do not prove relay delivery, STARTTLS negotiation, deliverability or safe retry behavior. A relay timeout can be ambiguous: the provider may have accepted a message even when the application did not receive the acknowledgement. Do not enable account recovery on the basis of the current synchronous send path alone.

Before SMTP activation, implement and review a durable transactional outbox:

- In the same database transaction that creates a recovery token, enqueue a message record containing a message type, tenant/user reference, token reference or encrypted payload, destination reference, template version, idempotency key, creation time and delivery state. Do not persist raw tokens in plaintext; if a worker must render the token later, protect the payload with an approved envelope-encryption/key-management design and strict access controls.
- A separate worker claims pending outbox rows with safe concurrent-worker locking, sends through the approved relay, and records attempt count, last attempt, provider message ID and final state. Use idempotency keys where the provider supports them. Design for at-least-once delivery and tolerate duplicate email safely; token use remains single-use.
- Retry only transient failures (connection resets, timeouts, throttling and provider 5xx responses) with bounded exponential backoff and jitter, a maximum attempt count and an overall expiry shorter than or equal to the token lifetime. Respect provider `Retry-After` responses. Do not retry permanent recipient/address or policy failures indefinitely.
- Treat a timeout after submission as an unknown delivery outcome, not proof of failure. Reconcile with provider message/event status where available and avoid generating a new token for every retry. Keep the token valid only for its defined lifetime and retain generic request responses.
- Move exhausted or repeatedly failing messages to a monitored dead-letter state. Provide an operator runbook for safe inspection, replay, cancellation and token invalidation. Any replay must preserve idempotency and must not extend token expiry.
- Process authenticated provider delivery, bounce and complaint webhooks with signature verification, replay protection and idempotent event handling. Suppress hard-bounced or complained-about destinations until an approved address-verification process resolves them.
- Configure SPF, DKIM and DMARC for the sender domain; verify sender ownership, alignment, relay reputation, TLS certificate validation, STARTTLS-required behavior and authenticated relay credentials. Use managed secrets and rotate credentials without exposing them in logs or support tickets.
- Monitor queue age/depth, delivery latency, transient/permanent failures, bounce/complaint rates, dead-letter counts and provider throttling. Alert on stalled queues and failed delivery. Define retention and deletion for message metadata and encrypted payloads.
- Test the real approved relay in a non-production environment, including successful delivery, invalid credentials, STARTTLS downgrade refusal, certificate/identity failure, provider throttling, timeout/ambiguous acceptance, retry exhaustion, duplicate worker execution, bounce handling and secret rotation.

SMTP activation acceptance criteria: durable outbox and worker are implemented; retry/reconciliation and bounce procedures are tested; approved relay credentials are provisioned only through managed secrets; sender-domain controls and STARTTLS identity verification pass; operational alerts/runbooks are owned; and security review approves the end-to-end flow. Until all criteria pass, keep `ZEDPATHLAB_ACCOUNT_RECOVERY_ENABLED=false`.

## Review and validation still required

- CI on this branch, including backend integration tests and frontend build.
- Security review of SMTP relay configuration, token handling, abuse/rate limiting and audit coverage.
- Implement and validate the API-edge abuse controls in the section above; application-level per-account throttling alone is insufficient.
- Implement the durable transactional outbox, bounded retry/reconciliation, bounce processing and operational monitoring described above; the current synchronous SMTP path is not production-ready.
- Verify email deliverability, SPF/DKIM/DMARC, sender-domain ownership, STARTTLS identity validation, relay failure modes and support procedures in staging with an approved relay.
- Add administrative recovery for users who lose access to their registered mailbox; do not bypass verification through an insecure support workflow.
- Integration tests now cover token expiry, single use, tenant isolation, per-account request throttling, password update and token-version revocation. Add independent load/abuse tests and test real relay delivery before enabling.
- Confirm password policy, privacy retention, incident response and jurisdictional requirements.

Do not enable this feature in production or use real patient data until all security and release gates are independently reviewed and passed.
