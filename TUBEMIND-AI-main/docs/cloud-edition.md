# TUBEMIND AI — Cloud preview

## Current deployment

The active cloud dashboard/API is the Node.js 24 Neon Function documented in [neon-function-runtime.md](neon-function-runtime.md), deployed only to the isolated `tubemind-build-preview` branch. The older Python `cloud.py` / Render preview is a compatibility edition, not the active dashboard.

- Owner-password login with signed Secure/HttpOnly/SameSite session cookies, CSRF and same-origin checks.
- Neon PostgreSQL persistence for jobs, steps, artifacts, approvals, events and media metadata.
- Private Neon Object Storage bucket for generated image, audio and video files.
- Scheduled Neon worker trigger, with database leases for queued tasks.
- Cloudflare Workers AI for text and image generation, subject to account quota and billing boundaries.
- Browser-side Piper voice generation and FFmpeg.wasm rendering. The dashboard must remain open during media rendering.
- Research must retain publisher, title, source URL and a literal excerpt; off-topic sources must be rejected.
- No YouTube OAuth, upload, publishing or scheduling is connected.

## Free-first and billing boundary

The model is configured through Cloudflare Workers AI. The application cannot read or enforce the Cloudflare account's billing plan or shared account-wide usage. Keep the account on Workers Free and do not upgrade, add paid services or authorize paid usage without explicit owner approval. Quota exhaustion may cause generation failures; the application must not silently switch to a paid provider.

No paid voice or video rendering provider is part of the current media pipeline. Piper and FFmpeg.wasm run in the browser.

## Security and operational boundaries

- Keep the Neon preview branch isolated from production.
- Keep the `tubemind-media` object storage bucket private; deliver files only through authenticated application routes or short-lived signed URLs.
- Never commit passwords, session secrets, API tokens or database URLs.
- Do not expose private media through public object URLs.
- Preserve `vendor/youtube-agent-skill` as an unchanged upstream reference.
- Do not publish to YouTube or any external platform without explicit owner authorization.
- Treat MP4 `ftyp` and WAV RIFF/WAVE header checks as container-signature checks only; they do not replace full media decoding and playback validation.

## Historical Python/Render edition

The repository retains the earlier Python cloud entrypoint and an optional Render Blueprint for compatibility/reference. That path is not the active Neon Function dashboard. Do not deploy it as a replacement for the current runtime or assume that a Render/Cloudflare deployment is connected to the Neon Function.

## Validation before production promotion

1. Run CI syntax/bundle and Python test suites.
2. Confirm the active Neon Function deployment and trigger state.
3. Test owner login, CSRF/origin protections, job creation, retries, approvals and worker leases.
4. Validate research sources and exact excerpts before allowing downstream script generation.
5. Confirm images, WAV, episode MP4 and Short MP4 exist in private storage; inspect actual media playback, not only database rows.
6. Test failure recovery, object deletion, backups and restore.
7. Keep YouTube publishing disabled until OAuth, rights review and explicit owner authorization are implemented.
