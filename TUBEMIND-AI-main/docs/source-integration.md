# Upstream Skill Integration

## Source repository

https://github.com/Jakeschincariol/youtube-agent-skill

TUBEMIND AI treats this repository as an upstream reference. Do not push changes, issues, branches, or pull requests to the upstream project as part of TUBEMIND AI work.

## Skills identified

- `yt-audit` — channel audit and prioritized improvement.
- `yt-chapters` — chapter generation from transcripts.
- `yt-comment` — comment categorization and reply suggestions.
- `yt-edit` — transcript-based edit decision support.
- `yt-package` — title and thumbnail packaging checks.
- `yt-plan` — weekly content planning.
- `yt-retention` — audience-retention analysis.
- `yt-script` — hooks and script drafting.
- `yt-seo` — metadata and search optimization.
- `yt-shorts` — short-form clip discovery and hooks.
- `yt-viral` — niche and public-trend research.

The initial inventory also identified these Python utilities:

- `skills/yt-chapters/chapters.py`
- `skills/yt-edit/deadair.py`
- `skills/yt-package/title.py`
- `skills/yt-retention/retention.py`
- `skills/yt-script/hookscore.py`
- `skills/yt-viral/swipe.py`

Additional upstream files include `skills/yt-script/hooks.json`, `templates/voice.md`, and the plugin metadata under `.claude-plugin/`. The unchanged source snapshot currently vendored in this repository contains the README, MIT LICENSE, voice template, all 11 SKILL.md files, six Python utilities and hooks.json under `vendor/youtube-agent-skill/`. Plugin metadata was inspected but is not needed by the local runtime.

## Integration rules

1. Do not assume a skill is a standalone autonomous agent. Read its full instructions and identify its expected inputs, outputs, and runtime assumptions.
2. Prefer wrapping original utilities with adapters over rewriting them.
3. Keep adapter code in this repository; never patch the upstream repository.
4. Add fixtures and regression tests before relying on a utility in production.
5. Record any local patch as a clearly documented adaptation with a test proving why it is needed.
6. Keep the original MIT license and copyright notice with copied or modified upstream material. Include the full license text in the distribution when required.
7. Track the upstream repository URL, inspected commit, local import date, and any local modifications.

## Audit status

Static review of all 11 skill instructions and six Python utilities is complete and documented in [source-audit.md](source-audit.md). The upstream utilities have not been runtime-validated or imported into the production path; TUBEMIND's independent adapters are separately tested. The confirmed Whisper-array defect and other risks are documented in the audit.

## Important scope limits

The upstream skills provide useful planning, writing, and analysis workflows. They do not by themselves provide a durable orchestration engine, a full video/image/voice generation pipeline, channel OAuth management, or automated publishing.
