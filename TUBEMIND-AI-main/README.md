# TUBEMIND AI

**A free-first video effects studio that runs locally in your browser.**

## Free video studio
- Upload a local MP4, MOV, or WebM file without sending it to a server.
- Apply Anime-inspired, 3D-inspired, Cartoon, Cinematic, Realistic, or Original visual filters.
- Export WebM at source resolution, 1080p, or 4K, depending on browser and device capability.
- Import original and translated SRT/VTT subtitle files, select the visible track, and burn captions into the export.
- Preserve source audio when supported by browser media APIs.

## Important limitations
- Visual presets are ordinary browser-side filters, not generative AI video-to-video conversion.
- Automatic transcription and translation are not included; users supply subtitle files.
- WebM is the supported export format. MP4 export is not promised.
- 4K output may upscale lower-resolution source footage and does not invent real detail.
- No API keys, paid video provider, cloud media storage, or bank card are needed for this browser-local studio.
- Paid fal.ai requests and old hosted video conversion endpoints are disabled.

## Project safety
- The original project backup remains in `backup/original-2026-12-24`.
- Active work is isolated on `feature/video-to-video-studio` and its draft pull request.
- The branch has not been merged or deployed.
- Never commit provider keys, private media, or account secrets.

See [cloud preview guide](docs/cloud-edition.md), [local media studio](docs/local-media-studio.md), and [security and approvals](docs/security-and-approvals.md).
