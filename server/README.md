# TUBEMIND AI API foundation

This is a dependency-free Node.js HTTP service using built-in modules only. It is an initial server boundary, not a complete production backend.

## Run

Requires Node.js 20 or newer.

```bash
npm run dev:api
npm run test:api
```

The API listens on `0.0.0.0:3001` by default.

## Environment

Copy `config/env.example` to `.env` and adjust values for your environment. The example contains no credentials. Do not commit real credentials.

- `PORT`: HTTP port (default `3001`).
- `HOST`: bind address (default `0.0.0.0`).
- `CORS_ALLOWED_ORIGINS`: comma-separated exact browser origins (default `http://localhost:5173`).

## Routes

- `GET /api/health`: basic liveness response.
- `GET /api/v1/providers`: public capability catalog only; every integration is marked planned.

## Security boundary and current limitations

- No API keys or secrets are read or returned.
- CORS uses an exact allowlist; do not use wildcard origins.
- Responses include basic security headers and no-store caching.
- A small in-memory per-IP rate limit protects the initial read-only endpoints.
- Only GET and OPTIONS are supported; there are no write, account, media, or publishing routes.
- There is no authentication, database, durable rate-limit store, proxy trust configuration, or provider adapter yet. Do not expose private user data or use this as a production user backend until those controls are implemented.
- Provider catalog entries describe planned integrations only; no model can be invoked yet.
- YouTube publishing remains out of scope until OAuth and explicit per-upload owner approval exist.
