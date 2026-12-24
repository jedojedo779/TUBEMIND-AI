# TUBEMIND AI — Agents, local studio and workflow engine

## Included in this milestone

- SQLite-backed jobs, steps, immutable artifacts, approval decisions, event history and idempotency.
- Five named agent roles: scriptwriter, director, SEO, Shorts producer and production planner.
- Three curated pipelines: full YouTube episode, script + Shorts, and visual plan.
- Approved artifact handoff: a later agent receives the preceding approved output through the `$previous_output` input marker. Rejected work stops the pipeline.
- Optional local Ollama provider. No cloud model provider is enabled, and the agent runner has no automatic web research or external publishing capability.
- Loopback-only HTTP API and Arabic RTL dashboard with owner-token authentication for API actions.

## Start on Windows

1. Install Python 3.12 or newer.
2. Install Ollama from its official installer and download a small local model suitable for the available RAM. Example command in Command Prompt: `ollama pull qwen2.5:3b`.
3. Open Command Prompt in the repository folder and set the model for that terminal session: `set TUBEMIND_OLLAMA_MODEL=qwen2.5:3b`.
4. Start the studio: `python -m tubemind.orchestration.runner --db data/tubemind.sqlite3 serve`.
5. Open `http://127.0.0.1:8765`. Copy the owner token printed in the terminal into the login field.

The owner token is saved in `.tubemind-owner-token`; keep it private. The server refuses non-loopback host binding. The API requires a bearer token; the dashboard itself only serves the local static HTML. Stop the server with Ctrl+C. The first launch creates the SQLite database under `data/`.

## Create and review a production

Choose a pipeline, enter a brief and optional source notes, then create the workflow. Enqueue it and run one step at a time. Each completed agent step is stored as an artifact and the workflow pauses for owner approval. Approving passes the output to the next agent; rejecting stops the workflow. The dashboard can inspect step inputs, artifacts, decisions and event history.

## Privacy and safety boundaries

- Ollama is constrained to localhost; prompts are sent only to the local Ollama service.
- No API key, cloud AI account, subscription or paid service is required for this provider path.
- The first release binds only to loopback (127.0.0.1), with a random owner token and constant-time token comparison.
- This is a single-owner local dashboard, not an internet-hosted multi-user service. Do not expose its port or token.
- Agent responses are drafts. Owner approval is required after every stage.
- The current roles do not browse the web or independently verify sources. Provide reference material in the context field; factual claims still need review.
- Voice synthesis, image/video generation, rendering/editing, subtitle generation, platform OAuth, publishing, scheduling and analytics ingestion are not implemented in this milestone.

## Validation

Tests cover agent role dispatch with an injected fake provider, pipeline definitions, provider host restrictions, API authentication and job creation, previous-approved-artifact handoff, approval/rejection, persistence, retry, and all existing skill adapters.
