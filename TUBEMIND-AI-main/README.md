# TUBEMIND AI

**A private, owner-operated AI content production studio.**

## Editions
- **Local edition:** loopback-only dashboard, local Ollama, private local media library, optional Piper and FFmpeg.
- **Cloud preview:** owner-only Node.js 24 Neon Function on the isolated `tubemind-build-preview` branch, backed by Neon PostgreSQL and a private Neon Object Storage bucket. The scheduled worker is enabled; Workers AI is configured through server-side secrets. The browser dashboard can generate images, Piper voice audio and MP4 renders with FFmpeg.wasm. Keep the dashboard open during browser rendering. See `docs/neon-function-runtime.md`.
- **Boundaries:** this is still a private preview, not a production YouTube publisher. No YouTube OAuth/upload/scheduling is connected. AI usage may consume Cloudflare Workers AI quota; keep the account on a free plan unless paid usage is explicitly approved.

## Principles
- Private by default; the repository and initial studio are private.
- Owner approval at every production stage; no automatic external publishing.
- The upstream `youtube-agent-skill` repository is an immutable reference and is not modified.
- Free-first: no paid service or usage-based API is activated without explicit approval.
- Never commit secrets, private channel exports or user media.

See [cloud preview guide](docs/cloud-edition.md), [local media studio](docs/local-media-studio.md), and [security and approvals](docs/security-and-approvals.md).
