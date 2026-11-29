# TUBEMIND AI API

The API now has a local SQLite persistence layer and a Better Auth email/password foundation. It remains a development foundation and is not yet approved for public production deployment.

## Requirements

- Node.js 22.13 or newer.
- npm.
- A persistent writable disk for the SQLite database.

## Run

```bash
npm install
npm run dev:api
npm run test:api
```

## Environment

Copy `config/env.example` to `.env`. Set a unique random `AUTH_SECRET` of at least 32 characters before using authentication. Set `BETTER_AUTH_URL` to the exact public origin when deployed behind HTTPS. `DATABASE_PATH` defaults to `./data/tubemind.sqlite`; keep this directory on persistent storage and out of Git.

- `PORT`: HTTP port (default `3001`).
- `HOST`: bind address (default `0.0.0.0`).
- `CORS_ALLOWED_ORIGINS`: comma-separated exact browser origins.
- `AUTH_SECRET`: required secret for enabling Better Auth; never commit it.
- `BETTER_AUTH_URL`: canonical API origin, e.g. `https://api.example.com`.
- `DATABASE_PATH`: SQLite file path (default `./data/tubemind.sqlite`).

## Routes

- `GET /api/health`: liveness response.
- `GET /api/v1/providers`: public planned-provider catalog.
- `/api/auth/*`: Better Auth email/password and session endpoints. These return 503 until a valid `AUTH_SECRET` is configured.

## Security and limits

- Password hashing, account lifecycle, and session handling are delegated to Better Auth.
- SQLite enables foreign keys, WAL journaling, and a busy timeout. The database file must be stored on a persistent private disk and backed up.
- Auth cookies are HttpOnly, SameSite=Lax, and Secure in production.
- Exact-origin CORS remains enforced before auth requests are handled.
- API keys and secrets must remain server-side.
- There are still no user-owned project CRUD endpoints. No private project data is accepted or returned yet.
- Email verification and password-reset email delivery are not configured. Do not treat sign-up as production-ready until an email delivery provider is approved and verification is enforced.
- The in-memory API throttle is not a durable distributed rate limiter.
- A single SQLite file is suitable for local development and a small single-instance pilot, not multi-instance/high-concurrency deployment.
- No public deployment is enabled by this change. Review HTTPS, trusted origins, persistent storage, backups, email verification, rate limiting, and operational monitoring first.
- AI providers, media generation, rendering, YouTube OAuth, uploads, and analytics are not connected. Publishing remains manual and owner-approved.
