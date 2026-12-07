# Development installation
Requirements: Java 21, Maven 3.9+, Node.js 22+, npm and Docker.
1. Start PostgreSQL from the repository root: `docker compose up -d postgres`.
2. Export database settings and a unique JWT secret from `backend/.env.example`. Generate a local JWT secret with `openssl rand -base64 48`; do not commit it or use sample values outside local development.
3. Start API: `cd backend && mvn spring-boot:run`. Health endpoint: `http://localhost:8080/api/health`.
4. Start web app: `cd frontend && npm install && npm run dev`. Open `http://localhost:5173`.
5. Start desktop shell: `cd desktop && npm install && npm start`. The shell currently loads the local Vite server.

## API foundation
- `POST /api/auth/login` accepts `tenantId`, `email`, and `password`; successful login returns a 15-minute HS256 bearer token.
- `GET /api/patients?page=0&size=25` lists only records in the authenticated token's tenant.
- `POST /api/patients` creates a patient in the authenticated tenant.
- `GET /api/patients/{id}` returns a patient only when it belongs to the authenticated tenant.
- Login requires a pre-provisioned user whose password is stored as a BCrypt hash. No public user-registration endpoint is provided.

A signed distributable installer is not yet produced by this baseline. Configure production hosting, HTTPS, a managed JWT signing secret, secure account provisioning, and Windows code signing before a release build. Do not use real patient data until the remaining release checklist is complete.
