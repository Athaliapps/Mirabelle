# Video recipe import (staging candidate)

Public YouTube videos/Shorts, TikTok videos and Instagram Reels are accepted. An isolated
`videoWorker` retrieves media with a pinned yt-dlp release and FFmpeg. OpenAI transcribes the audio
in its original language and reads at most 12 evenly spaced frames. The server AI provider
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
startup/network failures do not permanently disable the form.

## Self-hosted setup

1. Configure Mirabelle authentication, its public origin and its normal server AI provider in
   `.env`. Set `MIRABELLE_AI_API_KEY` and select a model that supports structured recipe extraction.
2. Set `MIRABELLE_VIDEO_IMPORT_ENABLED=true`. Generate a token with `openssl rand -hex 32` and
   store it as `MIRABELLE_VIDEO_WORKER_TOKEN`. Set `MIRABELLE_VIDEO_OPENAI_API_KEY` to the
   OpenAI key for caption assessment, speech and vision. Choose models available to that account.
3. Start both services from the OSS repository root.

```sh
docker compose --profile video up -d --build
docker compose --profile video ps
```

The server uses `http://video-worker:8080` on the Compose network. The worker has no published port
or data volume. The server and worker share only the worker token. To use a separate worker, set
`MIRABELLE_VIDEO_WORKER_URL` to its private origin, configure the same token on both sides and
start the server with `docker compose up -d`. Use HTTPS across untrusted networks. Hosted runtimes
use their configured remote AI gateway. See the [Docker variables](./docker-environment.md#video-recipe-import).

To disable the local feature, set `MIRABELLE_VIDEO_IMPORT_ENABLED=false`, run
`docker compose up -d mirabelle`, then run `docker compose --profile video stop video-worker`.

## Worker isolation

The worker runs as an unprivileged user. It has no database volume. It passes only a small set
of environment variables to the downloader, FFmpeg and FFprobe. It excludes credentials.
The worker checks each input URL. The downloader rejects non-public addresses at each Python
DNS lookup, including redirects. FFmpeg reads
local files with network protocols disabled. Media is temporary and deleted after success/failure.
No provider response, media URL, transcript or key is logged.

Limits: 20-minute source duration, 100 MB downloaded media, compressed audio below 24 MB, 12 frames,
100,000 source characters, two concurrent worker jobs, bounded subprocess and OpenAI timeouts.
Run one worker process and one replica. Each submission and all its polls must reach that process.
It holds job IDs and results in memory for one hour. A restart or rolling replacement loses these
records. A poll for a lost job returns `provider_outcome_unknown`. Wait for active imports to finish
before an upgrade or rollback. A new submission can incur a second provider charge.

## API and data lifecycle

Authenticated runtime endpoints:
- `GET /api/recipe-video-imports/capabilities`
- `POST /api/recipe-video-imports`: `{requestId,url,language,pastedText?}` returns 202
- `GET /api/recipe-video-imports/{id}` polls fetching/transcribing/extracting/ready/failed

Runtime SQLite stores jobs in `video_import_jobs`. Jobs expire after 24 hours and are excluded
from portable archives. Saving a reviewed draft creates a normal recipe.

## Verification and release scope

Run the worker tests inside the image with all external network access disabled.

```sh
docker build -t mirabelle-video-worker:test videoWorker
docker run --rm --network none --entrypoint /opt/video/bin/python mirabelle-video-worker:test -m unittest discover -v
```

The media test generates a short clip, runs FFprobe and FFmpeg, and sends the audio and frames to
a local test provider. GitLab release pipelines publish the tested Linux/AMD64 worker image in the
`video-worker` subrepository and record its registry digest in `video-worker-image.txt`.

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
