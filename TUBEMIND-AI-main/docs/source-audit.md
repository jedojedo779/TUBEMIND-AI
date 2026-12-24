# Upstream Skill Audit — TUBEMIND AI

**Source:** https://github.com/Jakeschincariol/youtube-agent-skill  
**Scope:** static review of all 11 SKILL.md files, six Python utilities, hooks.json, voice.md, README, LICENSE, and Claude plugin metadata.  
**Status:** static review completed; original upstream utilities are preserved as an unchanged vendored snapshot.  
**Source preservation:** no upstream files were modified. Exact source snapshot: `vendor/youtube-agent-skill/`.

## Executive findings

The upstream pack is a useful set of creator workflows, not an autonomous production platform. The skills are Claude-oriented instruction files. They depend on a conversational model, local voice-profile conventions, and in some cases neighboring Python scripts. The Python tools provide deterministic analysis helpers but do not generate or edit media, connect channel accounts, or publish.

A confirmed input-handling defect exists in `skills/yt-edit/deadair.py`: in `load()`, the JSON branch calls `d.get(...)` before checking whether `d` is a list. A valid top-level JSON array therefore raises `AttributeError`.

The original upstream utilities have not been promoted into the runtime path. TUBEMIND's independent adapters have their own 31 passing tests; that does not mean the upstream utilities themselves have passed runtime validation.

## Skill-by-skill review

| Skill | Inputs and outputs | Assessment for TUBEMIND AI |
|---|---|---|
| yt-audit | Channel URL/data, recent titles, thumbnails, opening transcripts, cadence and optional retention export → one prioritized fix and supporting observations | Reuse as a guided audit workflow. Needs channel-data adapters and evidence links; must not imply it can inspect private analytics without authorized data. |
| yt-chapters | Timestamped SRT/VTT/Whisper JSON → chapter timestamps and draft labels | Reuse algorithm behind an adapter after parser and boundary tests. Labels are keyword drafts, not finished editorial titles. Validate target count and malformed timestamps. |
| yt-comment | Pasted comment threads → four-way triage, reply drafts, pin recommendation | Reuse as a human-reviewed workflow. Add toxicity/spam handling, pagination, platform API adapter, and strict no-auto-reply default. |
| yt-edit | Timestamped transcript → DEAD/FILLER/REPEAT edit decision list | Reuse parser/analysis after fixes. It does not edit media. Current implementation has JSON-list defect and overlapping-cut accounting risk. |
| yt-package | Candidate title and thumbnail text → heuristic lint and score | Reuse as advisory lint only. Scores are hand-designed heuristics, not CTR predictions. Unicode/Arabic handling and empty input validation need work. |
| yt-plan | Creator capacity and work-in-progress → weekly content calendar | Reuse as planning prompt/workflow. Needs project state and real channel analytics to avoid generic scheduling assumptions. |
| yt-retention | CSV export, optional duration and transcript → hook leak, cliff and slide report | Reuse after CSV fixture validation. Axis interpretation and export-format assumptions need explicit handling; summary metrics must not be presented as causal proof. |
| yt-script | Topic, voice profile and evidence → hook options, script beats, runtime estimate | Reuse as script workflow. The hook score is explicitly heuristic; all factual claims need source/evidence tracking and human approval. |
| yt-seo | Video topic, title and audience query → description, tags and search queries | Reuse as metadata drafting. Search-query claims need actual research; tags should remain secondary and non-spammy. |
| yt-shorts | Long-form transcript → candidate 20–55 second moments, replacement hooks and framing notes | Reuse as candidate discovery only. Actual clip boundaries, media extraction, reframing and render validation must be implemented separately. |
| yt-viral | Publicly collected video metadata → outliers by each channel's median and title-formula classification | Reuse with validated, timestamped public data. It does not collect data itself; formula classification is title-text pattern matching, not causal explanation. |

## Python utility static review

### 1. `skills/yt-edit/deadair.py`

- **Confirmed defect:** top-level JSON arrays fail because `d.get` is called on a list.
- **Accounting risk:** FILLER, DEAD and REPEAT cuts can overlap. Summing every cut duration independently can overstate removed time and produce an incorrect output runtime.
- **Ordering risk:** duration is taken from the final cue, assuming cues are already chronologically sorted.
- **Validation gaps:** timestamps, negative/overlapping cues, malformed JSON segment fields, and invalid `--floor` values need validation.
- **Integration:** parser is imported by chapters and retention; changes require regression tests for all three consumers.

### 2. `skills/yt-chapters/chapters.py`

- Imports the shared transcript parser from `yt-edit/deadair.py`.
- Boundary scoring combines transcript gaps and vocabulary shift; this is a heuristic, not semantic chapter understanding.
- Draft labels are selected from frequent keywords and may be awkward or misleading.
- `--target` has no clear range validation; malformed/missing option values can raise exceptions.
- Duration and cue-order assumptions should be tested.
- Must verify first timestamp, minimum three chapters, and minimum 10-second chapter duration using fixtures.

### 3. `skills/yt-package/title.py`

- The score is a manually weighted lint heuristic, not a YouTube ranking or CTR model.
- ASCII-centric tokenization misses or mishandles Arabic and other non-Latin scripts.
- Empty titles and missing option values are not handled as explicit validation errors.
- Thumbnail word counting and overlap detection are language-dependent.
- Keep the checks advisory and localize tokenization before using it for Arabic-first workflows.

### 4. `skills/yt-retention/retention.py`

- CSV parsing takes the first two numeric cells from each row; this may misread exports with metadata rows or extra numeric columns.
- Axis interpretation is inferred from whether the maximum x value is at most 100.5; duration and units should be explicit where possible.
- The reported cliffs are steepest point-to-point slopes; they are not necessarily causal audience drop-off events.
- The slide metric is average slope per input unit, so it is not directly comparable across exports with different axis units or sampling intervals.
- Transcript matching uses a ±4 second window and needs edge-case tests.
- Validate non-monotonic x values, missing values, out-of-range percentages, duplicate points, and duration.

### 5. `skills/yt-script/hookscore.py`

- Loads `hooks.json` at import time; malformed or missing JSON prevents startup.
- Scores five manually defined properties and weights the mean plus weakest property. This is a heuristic only.
- Regex-based formula classification can match multiple patterns and does not prove a hook's performance.
- ASCII-centric tokenization and capitalization heuristics need Arabic/multilingual support.
- CLI option parsing needs missing-value and empty-input tests.

### 6. `skills/yt-viral/swipe.py`

- Requires enough videos per channel to form a useful median; the four-video threshold is an operational heuristic.
- Zero median is handled by returning zero multiples, but malformed rows and non-numeric view counts can still fail.
- Does not fetch or scrape YouTube data; it only analyzes an input JSON collection.
- Outlier ranking can be distorted by mixed time ranges, Shorts vs long-form formats, deleted/private videos, or stale collection data.
- Add schema validation, collection timestamps, format/duration segmentation, and robust handling of invalid rows.

## Shared integration constraints

- Every skill repeatedly references `~/.claude/youtube/voice.md`. TUBEMIND AI should store voice profiles as versioned project/channel settings, not rely on a Claude-specific home-directory path.
- Skills end with a copy/review/publish question. TUBEMIND must convert this into structured artifacts and approval records.
- The instructions assume a conversational agent. They need adapters with explicit input/output schemas, timeouts, validation, and error reporting.
- External content (comments, transcripts, web pages, captions and model output) must be treated as untrusted data.
- No skill should be allowed to publish or perform external side effects. Publishing belongs to a separate permission-gated integration.

## Required runtime test matrix

Before importing any upstream Python utility into the production runtime, add automated tests for:

1. Valid SRT, VTT, Whisper JSON object-with-segments, and Whisper JSON top-level array.
2. Empty, malformed, truncated, unsorted, overlapping, and zero-duration transcript cues.
3. Overlapping edit decisions and union-of-intervals duration accounting.
4. Chapter targets below/above allowed range and short/long videos.
5. Arabic, English, mixed-script, emoji, punctuation-only and empty titles/hooks.
6. CSV exports with headers, metadata rows, extra columns, percentage axes, time axes, missing points and irregular intervals.
7. Viral input with fewer than four videos, zero views, missing channel/title, malformed JSON and mixed formats.
8. CLI invocations with missing option values, invalid numeric values and inaccessible files.

## Integration decision

- Preserve the upstream repository as an untouched reference.
- Implement TUBEMIND adapters in this repository.
- Prefer importing/wrapping original utilities after tests; keep any necessary fixes as documented local patches or maintained copies with upstream attribution.
- Keep the upstream MIT license and copyright notice with any copied or modified portions.
- Do not claim a skill is an autonomous agent or a production media pipeline.
