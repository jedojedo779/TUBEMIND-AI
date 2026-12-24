# TUBEMIND AI — Video-to-Video redesign

## Product direction

Replace the old AI content-production dashboard as the primary product with a private video-to-video studio. The user uploads an existing clip, chooses a visual treatment, chooses output quality, and configures speech transcription and subtitles. The original source project is preserved in branch backup/original-2026-12-24.

## User workflow

1. Upload MP4, MOV, or WebM video.
2. Select Anime, 3D Animation, Cartoon, Cinematic, or Realistic treatment; optionally add a prompt.
3. Select 1080p or 4K only when the selected provider supports it.
4. Transcribe original speech with automatic source-language detection or an explicit language.
5. Offer original captions, translated captions, both, or no captions. The translated language is user-selectable.
6. Let the user hide captions and choose font size, color, and placement.
7. Render a downloadable MP4 and retain a separate subtitle file (SRT/VTT) when captions are enabled.

## Important implementation boundary

The new interface prototype is in video-studio/index.html. It supports local video preview and interactive selection controls. It deliberately does not claim to perform cloud transformation yet. The existing cloud workflow is text-to-video (Kling via fal.ai) and browser-side final assembly; it is not an upload-and-transform pipeline.

## Required backend work

- Add authenticated upload sessions and multipart/resumable upload to Neon Object Storage; do not buffer large video files in a single request. Enforce file-size, duration, MIME/container, and ownership limits.
- Add a provider adapter for a real video-to-video model. Do not reuse the current text-to-video request as if it accepted source video. Verify endpoint, request schema, supported duration/aspect ratio, output resolutions, and pricing against the selected provider's current API documentation.
- Add explicit cost quotation and owner confirmation before any paid generation. Never start paid inference from a page load or background poll.
- Add speech-to-text with word/segment timestamps and source-language detection; translate segments to the selected target language while preserving timing.
- Keep source subtitles and translated subtitles as separate tracks. Support both, original, translated, and off; hide/show is a display/export choice. Burn captions only when explicitly requested; otherwise provide selectable subtitle tracks and SRT/VTT downloads.
- Composite captions with a Unicode-capable font and RTL shaping for Arabic. Test Arabic, mixed Arabic/English, punctuation, and long lines.
- Render/encode at a resolution actually returned by the provider. Do not upscale and label it 4K unless a real upscaler is run and disclosed.
- Add job status, retry-safe provider polling, cancellation where supported, storage cleanup/retention, and progress reporting.
- Preserve authentication, CSRF checks, private object storage, signed/owner-scoped downloads, and secret-free logs.

## Required deployment configuration

The backend must not invent credentials. Configure the video provider secret (for example FAL_KEY if fal.ai is selected), and a transcription/translation provider only after API contracts and costs have been verified. Existing FAL_KEY is used by the current text-to-video path; it does not by itself prove that a video-to-video endpoint is enabled.

## Acceptance criteria

- Upload and preview a real video without exposing it publicly.
- A provider-backed video-to-video job transforms the uploaded source rather than generating unrelated text-to-video footage.
- The user sees an exact price estimate and explicitly approves it before paid processing.
- Automatic transcription detects or allows selecting the source language.
- Translation language is selectable; original, translated, both, and no-subtitle modes work.
- Hiding subtitles produces an export without burned-in captions.
- 1080p/4K labels match actual output metadata.
- Tests cover authentication, upload limits, ownership, failed jobs, duplicate requests, subtitle timing, Arabic RTL rendering, and final media metadata.
