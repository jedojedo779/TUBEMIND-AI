# Agent boundaries and evidence policy

## Evidence in, claims out

The researcher and evidence-review agents are deliberately limited to source material supplied by the owner. A URL by itself is not evidence: unless a future retrieval connector fetches and stores the page, the agent must not imply it has read that page. Prefer source records with a title, URL, retrieval date, and quoted excerpt. Keep the excerpt exactly as supplied and retain a stable source ID.

The fact-checking role is an evidence-audit assistant, not an independent verifier. It classifies claims against the supplied excerpts and identifies gaps or conflicts. The owner remains responsible for checking original sources, especially for medical, legal, financial, safety, or breaking-news claims.

## Media boundaries

Voice direction, subtitle editing, edit planning, and thumbnail design currently return text plans. They do not create audio, time-align captions, alter video files, or render images. Future media providers must be explicit, locally testable where possible, and must not silently fall back to paid cloud APIs.

## Publishing and analytics

The publisher assistant only prepares metadata and a checklist. OAuth and external side effects are not implemented. Any future upload or scheduling action must require a separate, explicit owner approval. Analytics analysis accepts user-supplied exports only and must describe sample size and date range.

## Privacy and cost

Never store secrets or private media in source control. Keep the initial runtime loopback-only. No paid services, subscriptions, or usage-based APIs may be enabled without explicit owner approval.
