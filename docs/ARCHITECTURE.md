# Architecture baseline
React/TypeScript browser client and Electron desktop wrapper; Spring Boot REST API; PostgreSQL with Flyway migrations. Business rules and authorization belong on the server.
Domain modules: identity/access, tenant and lab setup, patients, test catalogue, orders, specimens, results, report authorization, billing, notifications, license administration and audit.
Security invariants:
- Every tenant-owned query and mutation must be scoped to the authenticated tenant.
- Never trust tenant IDs supplied by a browser without authorization checks.
- Passwords require an adaptive one-way hash; encryption keys are externalized.
- Audit security-sensitive actions and clinical changes without logging unnecessary patient data.
- SMS must not contain report contents or passwords; use consent and expiring secure links.
- Production requires TLS, MFA for privileged accounts, rate limits, managed secrets and tested backup restoration.
