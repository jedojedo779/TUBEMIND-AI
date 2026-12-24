# TUBEMIND AI — Neon Function runtime

This is the current cloud dashboard/API for the private owner-operated TUBEMIND AI preview. It runs on the isolated Neon child branch `tubemind-build-preview` in the existing `TUBEMIND-AI` project; it does not promote or modify the production branch.

## Active runtime

- Node.js 24 Neon Function in `aws-eu-central-1`.
- Active deployment is managed by GitHub Actions from `.github/workflows/deploy-neon-function.yml`; CI checks the source bundle and deploys the preview function.
- Neon PostgreSQL persists `jobs`, `steps`, `artifacts`, `approvals`, `events`, `media_projects` and `media_files`.
- The scheduled trigger `tubemind-worker` runs once per minute and claims queued work with database leases. A function-side provider check prevents generation when Workers AI is not configured.
- Owner login uses a signed Secure, HttpOnly, SameSite=Strict session cookie, CSRF checks and same-origin checks.
- Workers AI is configured server-side with the allowlisted model `@cf/zai-org/glm-4.7-flash`. Configuration being present is not a guarantee of successful generation; provider errors and quota exhaustion must be surfaced as task failures.
- Researcher and evidence-review stages are deterministic, not free-form model generations: they preserve retrieved source cards, attach literal excerpts, and emit only exact-match evidence rows. Lunar topics require the source to mention the Moon, phases and the monthly cycle; the NASA Science Moon Phases page is retrieved as a primary source when reachable, while unrelated results are rejected. Scriptwriting begins only after these evidence gates pass.

## Media pipeline

- Generated images are stored in the private Neon Object Storage bucket `tubemind-media`.
- The dashboard browser produces Arabic/English voice audio with Piper and assembles episode (16:9) and Short (9:16) MP4 files with FFmpeg.wasm.
- The browser renderer uploads WAV and MP4 outputs to private object storage. The dashboard must remain open while rendering is in progress.
- The upload API checks the WAV RIFF/WAVE header and MP4 `ftyp` container marker before accepting files. These checks confirm basic container signatures, not full codec integrity or editorial quality.
- A recent test job stored four JPEG assets, one WAV, one episode MP4 and one Short MP4. Storage GET requests for the audio and both MP4 files returned successful responses, including byte-range reads.
- A job is not considered a finished YouTube publication: YouTube OAuth, upload, scheduling, rights checks and analytics ingestion are not connected.

## Configuration and cost boundaries

Neon injects `DATABASE_URL`. The function requires server-side `TUBEMIND_OWNER_PASSWORD`, `TUBEMIND_SESSION_SECRET`, `CLOUDFLARE_ACCOUNT_ID` and `CLOUDFLARE_API_TOKEN`. Do not place secrets in Git, dashboard HTML, screenshots or chat.

The model is selected from Cloudflare Workers AI. Cloudflare quota and billing are account-level controls that this application cannot enforce. Keep the Cloudflare account on Workers Free and do not upgrade or enable paid usage without explicit owner approval. No paid rendering or voice provider is part of this pipeline.

## Operational safeguards

- Preserve the original upstream `vendor/youtube-agent-skill` unchanged.
- Do not allow unsupported or off-topic evidence to pass the researcher.
- Do not mark media complete unless the expected media assets exist in private storage.
- Keep the preview isolated from the production branch.
- Do not publish externally or connect a YouTube account without explicit owner authorization.
