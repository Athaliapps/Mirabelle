# Video recipe import (staging candidate)

Public YouTube videos/Shorts, TikTok videos and Instagram Reels are accepted. An isolated
`videoWorker` retrieves media with a pinned yt-dlp release and FFmpeg. OpenAI transcribes the audio
in its original language and reads at most 12 evenly spaced frames. The existing managed AI gateway
extracts recipe drafts into the requested app language. Nothing is saved without review.

A single result fills the existing recipe editor directly. The user can change every field before
using the normal Save action. Several results get an inline recipe choice on the same page. Source
details start closed, and repeated source quotes are shown once. Unknown quantities are marked at
their fields. They must be corrected or explicitly kept without a fixed quantity before saving.
Editing the form or leaving it stops local import polling. A late response or error cannot replace
newer edits. The server can still finish a submitted job; a retry reuses the request where possible.

Ingredient quantities and units must occur together in a valid source quote. Equivalent spellings
are accepted without converting amounts. Unsupported amounts are cleared and shown with a warning.
The time field accepts cited minutes; an hour or second value is not treated as minutes.

Social platforms may block downloads from a data-centre IP. Private, login-only, live and playlist
content are unsupported. Do not supply personal browser cookies. Pasting recipe text remains the
fallback. Sampled frames can miss text or actions; quantities must be checked by the user.

Instagram accepts both `/reel/SHORTCODE/` and `/USERNAME/reel/SHORTCODE/` share links and normalizes
them to the same canonical URL. Instagram and TikTok descriptions are assessed first with a bounded
structured AI check. A description containing ingredients and usable preparation instructions goes
straight to recipe extraction, with no media download, transcription or frame analysis. Partial,
ingredient-only and promotional captions fall back to video processing. The model may not fill in
missing preparation steps from cooking knowledge. A description-only draft is identified in review.

Metadata retrieval never downloads media just to determine duration. Instagram/TikTok metadata may
have an unknown duration; any fallback media download is bounded by the existing byte/time limits
and measured with local FFprobe before transcription/frame analysis. Invalid and over-20-minute
media still fail. Caption assessment has a 12-second provider deadline, following the metadata
retrieval's 45-second deadline. Availability is rechecked on each import attempt so temporary
startup/network failures do not permanently disable the form. The edge allows 210 seconds for the exact
POST `/v1/ai/v1/completions` and `/v1/ai/v1/video/source` gateway paths, matching
the provider budget plus overhead; ordinary requests retain their 20-second limit.

## Configuration and isolation

- Control plane: `MIRABELLE_VIDEO_IMPORT_ENABLED=true`, `MIRABELLE_VIDEO_WORKER_URL`,
  `MIRABELLE_VIDEO_WORKER_TOKEN`, and `MIRABELLE_VIDEO_IMPORT_TENANT_IDS` (comma-separated tenant UUIDs).
- Tenant runtime: `MIRABELLE_VIDEO_IMPORT_ENABLED=true`. Hosted tenants use their existing scoped
  AI service token; worker/OpenAI credentials are never installed in tenant runtimes or clients.
- Isolated worker: `OPENAI_API_KEY`, `MIRABELLE_VIDEO_WORKER_TOKEN`, optional
  `MIRABELLE_VIDEO_TRANSCRIPTION_MODEL` (default `gpt-transcribe`) and
  `MIRABELLE_VIDEO_VISION_MODEL` (default `gpt-4.1-mini`). Build with `videoWorker/Dockerfile`;
  staging Fly settings are in `videoWorker/fly.staging.toml`.
- Self-hosted OSS: configure the worker URL/token plus the existing server AI settings.
- No Supadata account, credentials or calls are used.

The worker runs as an unprivileged user, has no tenant database or Fly credentials, and passes an
explicit credential-free environment to the downloader. Input URLs are strictly allowlisted;
non-public addresses are rejected at every Python DNS lookup, including redirects. FFmpeg reads
local files with network protocols disabled. Media is temporary and deleted after success/failure.
No provider response, media URL, transcript or key is logged.

Limits: 20-minute source duration, 100 MB downloaded media, compressed audio below 24 MB, 12 frames,
100,000 source characters, two concurrent worker jobs, bounded subprocess and OpenAI timeouts.
Async transcription/frame jobs are idempotent in worker memory for one hour. On worker restart,
polling a lost job fails closed instead of repeating a paid operation automatically.

## API and data lifecycle

Authenticated runtime endpoints:
- `GET /api/recipe-video-imports/capabilities`
- `POST /api/recipe-video-imports`: `{requestId,url,language,pastedText?}` returns 202
- `GET /api/recipe-video-imports/{id}` polls fetching/transcribing/extracting/ready/failed

Cloud `/v1/ai/v1/video/source` is authenticated with existing tenant-scoped service tokens.
Metadata, worker submission, polling, AI completion and settlement are tied to the tenant/import.
The Cloud migration is additive **V6**, preserving V5 tenant management. Runtime SQLite adds only
`video_import_jobs`; jobs are excluded from portable archives. Source/job content expires after
24 hours. Success consumes one managed AI action; failure refunds the action while retaining
provider-attempt counters. Caption-assessment and source audio/frame costs are additional OpenAI spend, with unknown
cost estimates retained as unknown rather than zero. Metadata cost estimates must include caption
assessment for Instagram/TikTok. The optional daily monetary cap fails closed
without configured conservative estimates. Staging uses a 10-import daily cap and one tenant cohort.

Create and restore-verify a control-plane backup before V6. Upgrade tenant images through the audited
backup/upgrade flow. Disable the feature flags to roll back; keep additive tables and Flyway history.

## Verification and release scope

Worker tests cover URL restrictions, credential isolation, duration bounds, asynchronous replay,
OpenAI multipart requests and frame-index validation. Server tests cover source errors, owner/job
isolation, evidence validation, unknown quantities, numeric hallucination filtering and restart
behaviour. Migration tests preserve users and serialize concurrent startup.

This is an internal staging candidate. Before broad release, evaluate at least 60 annotated cooking
videos (20 per platform, including English/French, silent and on-screen-only recipes), target 90%
retrieval and 95% numeric precision, and verify Android/iOS/web review and cancellation journeys.
A platform appearing in the allowlist is not a guarantee every public video can be downloaded.

References: [yt-dlp](https://github.com/yt-dlp/yt-dlp),
[OpenAI transcription](https://developers.openai.com/api/docs/guides/speech-to-text),
[OpenAI vision](https://developers.openai.com/api/docs/guides/images-vision).
