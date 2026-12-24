# TUBEMIND AI

TUBEMIND AI is being redesigned as a private AI video-to-video studio.

## Video studio

The integrated studio is the primary app at `/` (also available at `/video-studio`) after signing in with the existing owner account. The previous content-production dashboard remains at `/legacy`.

- Upload an existing MP4, MOV, or WebM video to private Neon Object Storage.
- Transform the source video with Kling 4.0 Video-to-Video using Anime, 3D Animation, Cartoon, Cinematic, or Realistic instructions.
- Choose 1080p or native 4K.
- View a price estimate and explicitly approve paid processing before the generation request is submitted.
- Transcribe the source audio with timestamped Whisper v3/Wizper segments.
- Translate subtitles to a selected language with the configured Cloudflare Workers AI model.
- Choose original, translated, bilingual, or no subtitles; hide/show captions and export a WebVTT sidecar.

## Current model constraints

The configured Kling 4.0 edit endpoint currently accepts 3–30 second clips, at least 700×700 pixels, aspect ratios from 0.4 to 2.5, and source files up to 300 MB. 1080p and native 4K are supported. Longer clips are rejected rather than silently truncated. The price estimate uses the published billable-second rates and assumes twice the source duration; final provider billing may vary with actual output duration.

## Server configuration

Required for the integrated studio:
- Existing Neon PostgreSQL and private Object Storage configuration.
- `FAL_KEY` with access to `kling/v4/video-to-video/edit` and `fal-ai/wizper`.
- `CLOUDFLARE_ACCOUNT_ID` and `CLOUDFLARE_API_TOKEN` with Workers AI access for translated subtitles.
- Existing owner login secrets.

Never expose provider keys in browser code or commit secrets. The UI and backend reject paid video generation until the required provider configuration is present. The original audio is retained when supported. Source and output files are stored privately in Neon Object Storage; fal request payload storage is disabled and CDN output retention is requested for one hour.

## Source preservation and rollout

The untouched original project is preserved in branch `backup/original-2026-12-24`. New work is isolated in `feature/video-to-video-studio` and the open draft pull request until integration checks and deployment configuration are verified.

See `docs/video-to-video-redesign.md` for the detailed implementation and limitations.
