# TUBEMIND AI

TUBEMIND AI is being redesigned as a private AI video-to-video studio.

## New product workflow

- Upload an existing video and preview it.
- Transform its visual style: Anime, 3D Animation, Cartoon, Cinematic, or Realistic.
- Choose 1080p or 4K when supported by the actual generation provider.
- Transcribe speech, detect or select its original language, and translate to a user-selected language.
- Choose original subtitles, translated subtitles, both, or no subtitles.
- Hide subtitles or customize their size, color, and position.
- Export the transformed video and subtitle tracks.

## Current development status

The first redesign milestone adds an interactive Arabic interface prototype at video-studio/index.html and a technical implementation plan at docs/video-to-video-redesign.md.

The current deployed cloud workflow is still the legacy text-to-video pipeline. It does not yet transform a user-uploaded source video. The new interface is intentionally not wired to a fake processing endpoint.

## Source preservation

The untouched original project is preserved in branch backup/original-2026-12-24. New work is being developed in feature/video-to-video-studio until upload, video-to-video inference, speech transcription, translation, subtitle rendering, storage, and export are implemented and tested.

## Required integrations

A real video-to-video model and speech transcription/translation services must be configured with server-side secrets. Paid generation must show a live estimate and require explicit owner approval. Never commit API keys or user media.

See docs/video-to-video-redesign.md for architecture and acceptance criteria.
