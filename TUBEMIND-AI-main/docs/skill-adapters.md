# TUBEMIND AI — Skill Adapter Contracts

## Scope

This layer is the deterministic local-first execution boundary between the workflow orchestrator and the initial YouTube skill capabilities. It does not call an LLM, browse the web, connect YouTube accounts, upload media, publish, or spend money.

## Request envelope

A caller submits one JSON object:

```json
{
  "request_id": "unique-id",
  "skill": "script.hook",
  "input": { "hook": "How do you..." }
}
```

The runner returns a `SkillResult` with request ID, skill ID, status, output or structured error, `requires_owner_review=true`, and `side_effects=false`. The request ID is the idempotency/correlation key owned by the orchestrator; adapters do not perform external side effects.

## Initial allowlisted skills

- `transcript.edit`: SRT/VTT/Whisper JSON to non-destructive edit decision data.
- `transcript.chapters`: transcript to draft chapter boundaries; titles are drafts.
- `package.title`: multilingual title/thumbnail lint.
- `script.hook`: advisory hook score. Not a performance prediction.
- `analytics.retention`: supplied CSV plus explicit axis units to descriptive retention signals.
- `research.trends`: supplied public video observations ranked against each channel's median. It does not collect data.

Run locally with `python -m tubemind.skills.runner --list`, or pass a JSON request on stdin to `python -m tubemind.skills.runner`.

## Orchestration rules

1. Validate request envelope and skill allowlist before dispatch.
2. Persist request ID, input hash, start/end timestamps, result version, and error details in the future job store.
3. Bound input size and execution time at the API/worker boundary.
4. Store outputs as immutable artifact versions; edits create new versions.
5. Every generated script, title, chapter list, edit decision, or analytics interpretation remains a draft requiring owner review.
6. Publishing, scheduling, commenting, channel mutations, and paid-provider calls are separate capabilities and are not exposed by this registry.
7. Treat transcripts, comments, CSVs, and imported metadata as untrusted input.

## Compatibility and provenance

These adapters are newly implemented TUBEMIND code based on the documented workflow requirements. The upstream repository remains untouched and is referenced for workflow provenance. Do not copy upstream implementation code without preserving its MIT license and copyright notice.
