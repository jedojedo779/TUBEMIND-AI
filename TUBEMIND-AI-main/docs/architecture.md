# TUBEMIND AI — Architecture

## 1. Product boundary

TUBEMIND AI is an owner-operated content studio, not a thin wrapper around a prompt or a collection of standalone skills. The system coordinates durable production jobs and their artifacts from research through post-publication analysis.

The first release has one owner identity and one permission level. Keep ownership and authorization boundaries explicit in the data model so multi-user support can be introduced later, but do not implement organizations, invitations, or role management in the first release.

## 2. Logical components

- **Studio UI:** projects, channels, production board, asset library, review screens, settings, and analytics.
- **Application API:** validates requests, enforces owner authorization, and exposes workflow operations.
- **Workflow orchestrator:** creates jobs, tracks state transitions, schedules dependent tasks, retries safe failures, and records execution history.
- **Skill adapters:** wrap the upstream research, planning, scripting, packaging, editing-analysis, SEO, Shorts, chapters, comments, retention, and audit capabilities behind stable typed interfaces.
- **Media pipeline:** manages source media, generated assets, timelines, captions, renders, and FFmpeg-based processing where suitable.
- **Provider adapters:** optional interfaces for language models, image generation, voice, video generation, storage, and platform APIs. Providers must be replaceable.
- **Persistence:** durable records for projects, channels, jobs, task attempts, artifacts, versions, approvals, and audit events.
- **Observability:** structured logs, progress events, failure reasons, and health checks.

## 3. Workflow state model

A production should move through explicit states such as:

`draft → researching → research_review → scripting → script_review → preproduction → producing → editing → final_review → approved → scheduled/published`

A job may also be `paused`, `failed`, or `cancelled`. State transitions must be validated server-side. Retrying a task must not silently duplicate external side effects.

## 4. Human approval gates

Require explicit owner approval before:
- accepting a final script as production-ready when the configured workflow requires review;
- accepting the final rendered video;
- connecting or changing a publishing destination;
- publishing or scheduling content;
- spending money or enabling a paid provider.

Approval records should identify the artifact version, decision, timestamp, and reviewer identity. Editing an approved artifact creates a new version and invalidates approval for that version.

## 5. Data and artifact model

Initial logical entities:

- Project
- ChannelConnection (secret material stored separately)
- Production
- WorkflowJob
- TaskRun
- Artifact
- ArtifactVersion
- Approval
- ProviderConfiguration (no secret values in ordinary rows or logs)
- AuditEvent

Store media files outside relational database rows; store metadata, checksums, ownership, MIME type, duration, dimensions, and storage references in the database.

## 6. Provider strategy

Use provider-neutral interfaces. A local/offline path should be available for deterministic operations such as parsing, validation, subtitle conversion, and FFmpeg processing. Remote AI services are optional adapters, not hard dependencies.

Do not select or activate paid services until their pricing, free limits, data handling, and owner approval are documented.

## 7. Reliability and security

- Validate uploads by size, type, and actual file signature.
- Use generated storage names; never trust user-supplied paths.
- Keep credentials out of source control, logs, artifacts, and client-side bundles.
- Apply timeouts, bounded retries, and idempotency keys to external calls.
- Keep a full audit trail for publishing and account-connection changes.
- Treat imported transcripts, comments, web pages, and model outputs as untrusted data.
- Back up metadata and document recovery procedures before production use.

## 8. Architecture decisions still open

The concrete frontend/backend framework, database, queue, deployment target, and storage provider are intentionally not locked in this foundation commit. Select them after a free-first deployment and operational-cost comparison. Avoid adding infrastructure that is not required by the first working vertical slice.
