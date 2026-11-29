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

## Status

The web workspace currently contains an interactive UI foundation with local demo data. AI generation, persistence, authentication, media rendering, YouTube OAuth, and analytics integrations are not yet implemented.
