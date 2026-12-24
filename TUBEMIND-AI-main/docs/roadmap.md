# TUBEMIND AI — Roadmap

A stage is complete only when its acceptance checks pass. Creating documentation or placeholder files does not count as a working feature.

## Stage 0 — Repository foundation
- [x] Create the private repository.
- [x] Establish project principles and source-preservation policy.
- [x] Document architecture boundaries, approval gates, and delivery stages.
- [ ] Verify repository metadata and initial commit from GitHub.

**Exit gate:** repository is private, documentation is internally consistent, and the upstream source remains unchanged.

## Stage 1 — Source audit and reusable-skill adapters
- [ ] Read all 11 upstream SKILL.md files and supporting files.
- [ ] Inspect all six Python utilities and their input/output contracts.
- [ ] Run each utility against representative fixtures and edge cases.
- [ ] Record limitations, bugs, and security considerations.
- [ ] Design stable adapter contracts without changing the upstream repository.
- [ ] Preserve upstream MIT license and copyright notices for reused material.

**Exit gate:** a tested compatibility report and adapter specification exist.

## Stage 2 — Core studio vertical slice
- [ ] Select the simplest sustainable free-first stack.
- [ ] Implement owner-only access and secure local configuration.
- [ ] Create projects and production records.
- [ ] Implement durable workflow jobs, task state, logs, and retry behavior.
- [ ] Add artifact storage metadata and version history.
- [ ] Add automated tests and a reproducible development setup.

**Exit gate:** owner can create a project and track a durable production job end-to-end without external paid services.

## Stage 3 — Research and script workflow
- [ ] Add idea intake and research notes.
- [ ] Add source references and claim-verification status.
- [ ] Integrate script, hook, planning, and audit skills through adapters.
- [ ] Add script versioning and owner review.

**Exit gate:** a research-backed script can be created, revised, reviewed, and approved.

## Stage 4 — Media production
- [ ] Define storyboard and shot-list formats.
- [ ] Add asset ingestion and media library.
- [ ] Add local voice/media processing where practical.
- [ ] Add FFmpeg-based editing and render pipeline.
- [ ] Add captions, translations, chapters, and Shorts extraction workflow.
- [ ] Add final render review and artifact versioning.

**Exit gate:** a complete video can be assembled from approved inputs and reviewed by the owner.

## Stage 5 — Channel integrations and publishing
- [ ] Implement OAuth using least-privilege scopes.
- [ ] Show the connected channel and permissions clearly.
- [ ] Add upload validation and resumable publishing where supported.
- [ ] Require explicit approval for every publish/schedule action.
- [ ] Record external IDs and reconcile uncertain upload outcomes.

**Exit gate:** a test upload can be completed safely, with no automatic publishing without owner approval.

## Stage 6 — Analytics and optimization
- [ ] Import authorized channel/video analytics.
- [ ] Connect performance data to production versions.
- [ ] Integrate retention, comments, SEO, and channel-audit workflows.
- [ ] Produce evidence-based recommendations and track experiments.

**Exit gate:** analytics can be traced to published content and used to inform the next production cycle.

## Release readiness
- [ ] Security review and secret scan.
- [ ] Backup and restore test.
- [ ] Failure/retry/idempotency tests.
- [ ] Browser and media pipeline tests.
- [ ] Accessibility and responsive UI review.
- [ ] Cost and quota limits documented.
- [ ] Owner sign-off.

No paid service or usage-based API may be enabled without explicit owner approval.
