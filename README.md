# TUBEMIND AI

TUBEMIND AI now includes a **free, browser-local video effects studio**.

## Free video studio
- Open the app at `/` or `/video-studio`.
- Choose a local MP4, MOV, or WebM file. The source video is processed in the browser and is not uploaded to a server.
- Apply visual presets: Anime-inspired, 3D-inspired, Cartoon, Cinematic, Realistic enhancement, or Original.
- Export WebM at source resolution, 1080p, or 4K (device/browser dependent).
- Import original and translated SRT/VTT subtitle files, choose which track to display, and burn visible captions into the exported video.
- The original audio track is retained when supported by the browser's media APIs.

## Free-edition boundaries
- Presets are browser-side visual filters, **not generative AI video-to-video conversion**. They do not recreate scenes or redraw people and objects as a true AI model would.
- Subtitle transcription and automatic translation are not included. Supply your own SRT/VTT files.
- Export is WebM, not MP4. Browser codec support and device performance vary; 4K upscaling does not create genuine source detail.
- The studio does not require API keys, a paid provider, cloud storage, or a bank card.
- Paid fal.ai calls and the former hosted video-conversion API routes are disabled in this edition.

The original project backup remains preserved on `backup/original-2026-12-24`. Current free-edition work is isolated on `feature/video-to-video-studio` and its draft pull request; it has not been merged or deployed.
