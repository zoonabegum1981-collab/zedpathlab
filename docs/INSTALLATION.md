# Development installation
Requirements: Java 21, Maven 3.9+, Node.js 22+, npm and Docker.
1. Start PostgreSQL from the repository root: `docker compose up -d postgres`.
2. Configure local database variables from `backend/.env.example`; do not use its sample password in shared or production environments.
3. Start API: `cd backend && mvn spring-boot:run`. Health endpoint: `http://localhost:8080/api/health`.
4. Start web app: `cd frontend && npm install && npm run dev`. Open `http://localhost:5173`.
5. Start desktop shell: `cd desktop && npm install && npm start`. The shell currently loads the local Vite server.
A signed distributable installer is not yet produced by this baseline. Configure production hosting and Windows code signing before a release build.
