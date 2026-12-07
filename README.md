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

## Current implementation
The repository currently includes JWT sign-in and permission checks, tenant-scoped patient/catalogue/order/specimen/result/report APIs, authorized-report PDF output, consent-aware status SMS (Twilio adapter; disabled by default), RSA-signed license issuance/verification, invoice/payment APIs, and React screens for patient registration, billing and license administration. Electron packages the web client for Windows through the CI workflow.

## Release status
This is a development baseline, not a clinically validated production release. MFA, account recovery, complete clinical workflow screens, secure patient report links/OTP, SMS delivery callbacks, tax/accounting jurisdiction review, backup/restore, monitoring, security testing, clinical validation, installer signing and operational/regulatory review remain release gates. Build success does not establish clinical correctness or production security. Do not use with real patient data until the release checklist is complete and independently verified.

ZEDCOM Solutions · HABIB COMPLEX, KARAN NAGAR, SRINAGAR - 190010
