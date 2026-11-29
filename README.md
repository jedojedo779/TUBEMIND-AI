# TUBEMIND AI

**Your AI-Powered Content Studio**

TUBEMIND AI is being developed as a web-first workspace for planning, producing, optimizing, and managing YouTube content with AI-assisted workflows.

## Current repository

The original Android application (Batch Episode Downloader) is preserved under `app/`. The new web workspace lives under `web/` and is being developed independently so existing Android functionality is not discarded.

## Web workspace

Requirements: Node.js 20+ and npm.

```bash
npm install
npm run dev
npm run typecheck
npm run build
```

To use the local API, start it in a second terminal with `npm run dev:api`. Run its automated tests with `npm run test:api`.

## API foundation

A dependency-free Node.js read-only API foundation is available under `server/`. Its health and provider-catalog routes are documented in [server/README.md](server/README.md). The frontend development server proxies `/api` requests to this local API. The API currently has no authentication, database, AI adapters, or write endpoints and is not ready to host private user data.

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
- Project creation, search, and status filters.
- Editable project workspace with a script editor, outline template, description, status, and progress controls.
- Automatic local-browser persistence for project data and scripts (not cloud sync).
- Local project deletion with confirmation.
- JSON backup export and restore for project data; imports validate records and skip IDs that already exist.
- Script copying and UTF-8 plain-text download from the project editor.
- Defensive validation when loading saved project data from browser storage.
- Existing Android downloader source remains intact under `app/`.
- Read-only Node.js API foundation with exact-origin CORS allowlisting, basic security headers, and in-memory request throttling.
- API route/security tests run in GitHub Actions.
- GitHub Actions validates API tests, TypeScript, and production builds.

## Not implemented yet

- Server-side database persistence and user accounts.
- Authentication, authorization, durable rate limiting, and production-grade API hardening.
- Real AI research, script generation, image/video generation, or text-to-speech.
- Media rendering/export pipeline.
- YouTube OAuth, uploads, and analytics API integration.

The project dashboard includes clearly illustrative sample projects until a real backend is connected. No external AI provider or paid service is activated. Publishing remains a manual, owner-approved step.
