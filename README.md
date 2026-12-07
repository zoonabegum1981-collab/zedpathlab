# ZedPathLab
**ZEDCOM Solutions** · Laboratory Information System

This repository is the implementation baseline for a modular LIS using React + TypeScript, Spring Boot, PostgreSQL/Flyway, and Electron.

## Layout
- `backend/` — Spring Boot REST API and PostgreSQL migrations
- `frontend/` — React/TypeScript web client
- `desktop/` — Electron desktop shell and Windows NSIS packaging
- `docs/` — architecture, installation and release checklist
- `docker-compose.yml` — local PostgreSQL for development

## Local development
Requirements: Java 21, Maven 3.9+, Node.js 22+, npm, Docker.
1. `docker compose up -d postgres`
2. In `backend`, run `mvn spring-boot:run`
3. In `frontend`, run `npm install && npm run dev`
4. In `desktop`, run `npm install && npm start`

Copy settings from `backend/.env.example` into your local environment. Never commit secrets or real patient information.

## Release status
This is a foundation, not a clinically validated production release. Authentication, MFA, tenant-enforced authorization, full clinical workflows, audit verification, secure PDF, provider-backed SMS, signed license management, automated tests, backups, monitoring, regulatory review and a signed Windows installer remain release gates. Do not use with real patient data until these are implemented and independently verified.

ZEDCOM Solutions · HABIB COMPLEX, KARAN NAGAR, SRINAGAR - 190010
