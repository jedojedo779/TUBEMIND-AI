# Local media studio

The media studio is private and runs on the same computer as the local TUBEMIND server. It uses no cloud media API.

## Storage layout

When the server uses its default database path, media is stored under:

- `data/media/assets/` — imported images, audio, video and subtitle files.
- `data/media/renders/` — generated WAV, MP4 and SRT files.
- `data/media/models/` — optional local model files (placeholders only; models are not downloaded automatically).
- `data/media/assets.json` — local asset index.

The complete `data/media/` directory is local runtime data and must not be committed to Git.

## Importing assets

In the Arabic dashboard, use **استيراد أصل** and provide the full path to a file on the same Windows computer running the server. The server copies the file into the private asset library. Supported extensions: PNG/JPG/JPEG/WEBP/GIF, MP4/MOV/MKV/WEBM, MP3/WAV/M4A/AAC/FLAC/OGG, SRT and VTT. Each import is limited to 500 MB.

## Subtitles

The SRT endpoint accepts a JSON array of cues with `start`, `end` in seconds and `text`. It validates positive durations, ordering and non-overlap, then writes UTF-8-with-BOM SRT into `data/media/renders/`. This exports supplied timings; it does not yet transcribe audio or align subtitles automatically.

## FFmpeg slideshow renderer

If a local `ffmpeg` executable is on PATH, the dashboard can combine 1–30 imported still images into an H.264 MP4 slideshow. Each still uses a selected fixed duration; an imported audio asset may be added as background/narration audio. Output is 1280x720 at 30 fps by default. The renderer does not yet edit source video clips, mix multiple tracks, animate captions, or perform automatic scene selection.

FFmpeg is optional. The application never downloads or installs it. Check availability in the dashboard before rendering.

## Piper local text-to-speech

If a local `piper` executable is on PATH and the owner has a compatible local `.onnx` voice model, the dashboard can synthesize WAV narration. The model must already exist on the computer. Neither Piper nor a voice model is downloaded automatically, and no text is sent to a cloud service.

The interface reports a clear error when Piper or the model is unavailable. Voice selection, pronunciation dictionaries, chunked long-form narration and automatic script-to-scene timing remain future work.

## API

All endpoints require the existing owner bearer token and are only exposed by the loopback-only server:

- `GET /api/media/capabilities`
- `GET /api/media/assets`
- `GET /api/media/files/<filename>` — authenticated download from the local asset or render library
- `POST /api/media/assets/import` — `{"source_path":"C:/path/to/file.png"}`
- `POST /api/media/subtitles/srt` — `{"cues":[{"start":0,"end":2,"text":"Hello"}]}`
- `POST /api/media/tts` — `{"text":"...","model_path":"C:/models/voice.onnx"}`
- `POST /api/media/render/slideshow` — `{"asset_ids":["..."],"duration_per_image":5,"audio_asset_id":null}`

The media endpoints do not accept URLs or fetch remote files. Imports are local filesystem paths supplied by the owner. Do not expose the local API to a LAN or public internet.
