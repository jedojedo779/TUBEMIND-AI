# TUBEMIND AI — Video-to-Video Studio

## Product direction

The primary product is a private AI video-to-video studio. The user uploads an existing clip, chooses a visual treatment, chooses output quality, and configures speech transcription and subtitles. The untouched original source project remains in `backup/original-2026-12-24`.

## Implemented in this branch

- Authenticated studio page at `/video-studio` in the Neon Function.
- Owner-session and CSRF protected upload, quote, start, status, and subtitle API routes.
- Streaming upload into private Neon Object Storage; the browser does not receive provider credentials.
- Kling 4.0 Video-to-Video Edit queue integration using the uploaded source clip as the base video.
- Anime, 3D animation, cartoon, cinematic, and realistic style prompts.
- Native 1080p and 4K model selection.
- Price confirmation before submitting paid generation.
- Original audio preservation requested from the model.
- Whisper v3/Wizper transcription with timestamped segments and language detection.
- Cloudflare Workers AI translation while preserving segment ordering and timestamps.
- Original, translated, bilingual, and no-subtitle modes; browser captions and VTT export.
- Private output storage and short-lived signed download URLs.
- fal request-payload storage disabled and one-hour CDN output lifecycle requested.

## Provider constraints and pricing

The selected endpoint is `kling/v4/video-to-video/edit`. Its published constraints are:
- Input duration: 3–30 seconds.
- Input dimensions: at least 700×700, at most 4553×4553.
- Aspect ratio: 0.4–2.5.
- Input file size: up to 300 MB.
- Output: 720p, 1080p, or native 4K; this product exposes 1080p and 4K.

Published rates are USD $0.141 per billable second at 1080p and $0.329 per billable second at 4K. Billable seconds are input plus output duration, with a minimum of twice output duration. The current quote assumes output duration equals input duration and uses twice the input duration as an estimate. The user must approve the estimate before the paid queue request is submitted. Provider billing can differ if actual output duration differs. The estimate covers Kling video generation only; Whisper transcription and Cloudflare translation charges are separate and are disclosed in the confirmation.

## Server configuration required

- Neon PostgreSQL and private Object Storage environment already used by the existing function.
- `FAL_KEY` with access to Kling 4.0 Video-to-Video Edit and `fal-ai/wizper`.
- `CLOUDFLARE_ACCOUNT_ID` and `CLOUDFLARE_API_TOKEN` with access to the configured Workers AI model for translated captions.
- Existing owner login and session secrets.

No secrets are stored in the browser or committed to the repository. The uploaded source is stored in private Neon Object Storage and sent to fal.ai through a time-limited signed URL for inference; users should avoid uploading sensitive material unless they accept the provider's data-processing terms. If Workers AI is not configured, the server refuses paid jobs that request translated or bilingual captions before submitting the generation request. Original-only captions require fal transcription but not the translation model.

## Subtitle behavior

Whisper segments are stored with their start/end timestamps. Original and translated segments remain separate. The studio combines them into bilingual cues when the user selects both. The video preview uses a WebVTT caption track; the user can hide captions and download a separate VTT file. Captions are not burned into the pixels of the MP4 in this milestone, so the original output remains clean and can be played without subtitles.

## Important limitations

- The current model only accepts 3–30 second clips; longer videos are rejected rather than silently truncated. A future milestone can split long source videos into scenes, render them, and stitch them with verified audio continuity.
- Kling may alter fine details while transforming the clip; visual identity and exact frame continuity are model-dependent.
- Browser caption appearance controls depend on browser WebVTT support. A server-side subtitle burn-in pipeline is not included yet.
- A successful GitHub commit does not mean the Neon Function has deployed. Deployment and end-to-end inference require the repository's deployment workflow and configured secrets.
- Paid model inference has not been executed from this development environment because no provider credentials or user video were supplied here.

## Acceptance criteria for production rollout

1. Verify login, CSRF protection, upload ownership, file size/type limits, and private object storage.
2. Run a 3–30 second sample through Kling at 1080p and 4K and verify returned MP4 metadata.
3. Verify Whisper transcription, auto-detected source language, and timestamped chunks.
4. Verify translation into Arabic and English with the same segment count and preserved timing.
5. Verify original-only, translated-only, bilingual, and no-subtitle modes.
6. Verify hide/show behavior and VTT download in supported browsers.
7. Verify actual provider billing against the quote and test failed/cancelled queue states.
8. Verify cleanup/retention and ensure signed URLs expire.

## Rollout

Development branch: `feature/video-to-video-studio`.

Backup branch: `backup/original-2026-12-24`.

The existing `main` branch is not modified until integration checks and deployment configuration are verified.
