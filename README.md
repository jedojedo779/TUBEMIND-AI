# TUBEMIND AI

**Your AI-Powered Content Studio**

TUBEMIND AI is being developed as a web-first workspace for planning, producing, optimizing, and managing YouTube content with AI-assisted workflows.

## Current repository

The original Android application (Batch Episode Downloader) is preserved under `app/`. The new web workspace lives under `web/` and is being developed independently so existing Android functionality is not discarded.

## Web workspace

Requirements: Node.js 22.13+ and npm.

```bash
npm install
npm run dev
npm run typecheck
npm run build
```

Start the API in a second terminal with `npm run dev:api`. Run automated API tests with `npm run test:api`.

## API and account foundation

The Node.js API now includes:
- Health and read-only provider-catalog routes.
- Exact-origin CORS allowlisting, baseline security headers, no-store responses, and in-memory request throttling.
- Better Auth email/password and session endpoints mounted under `/api/auth/*`.
- A SQLite database initialized from a checked-in schema, with foreign keys, WAL journaling, and a busy timeout.

Set a unique `AUTH_SECRET` (at least 32 characters) and configure `BETTER_AUTH_URL` before using authentication. The database defaults to `./data/tubemind.sqlite`; keep it on private persistent storage and out of Git. See [server/README.md](server/README.md).

## Product direction

- Idea research and channel/topic planning
- Script writing and review
- Visual planning, thumbnails, and scene lists
- Voiceover and subtitle workflows
- Long-form videos and YouTube Shorts
- Editing handoff and export workflows
- YouTube metadata, channel connection, and analytics
- Human approval before every publication

## Safety and cost principles

- No video is published without explicit user approval.
- No paid API, subscription, hosting plan, or external service is activated without owner approval.
- Provider integrations will be configurable; the initial workspace must remain usable without API credentials.
- Secrets belong in environment variables or a secure secrets manager, never in committed source files.

## Current implementation status

- Responsive Arabic RTL web workspace and navigation.
- Project creation, search, status filters, editable project workspace, script editor, and local-browser persistence.
- JSON backup export/restore and script TXT export.
- Existing Android downloader source remains intact under `app/`.
- Read-only API foundation and an account/session backend foundation using Better Auth and SQLite.
- GitHub Actions validates API tests, TypeScript, and production builds.

## Not implemented / not production-ready yet

- Frontend sign-in/sign-up screens and session-aware workspace.
- Email verification and password-reset email delivery.
- User-owned project CRUD endpoints and cloud sync.
- Durable distributed rate limiting and production deployment hardening.
- Real AI research/script generation, image/video generation, text-to-speech, and media rendering/export.
- YouTube OAuth, uploads, and analytics API integration.

The current web projects still persist in the browser only. No private project data is accepted by the API yet. The account backend is a foundation, not a production launch: email delivery and verification, frontend integration, durable throttling, persistent-disk operations, and deployment review are still required. No external AI provider or paid service is activated. Publishing remains a manual, owner-approved step.
