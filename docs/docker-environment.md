# Docker Environment Variables

This is the complete Docker-oriented environment reference for Mirabelle. Start from
`.env.example`, copy it to `.env` on the deployment host, and replace every placeholder before
starting the container.

Docker deployments should use environment variables only. The server can also read
`local.properties`, but that fallback is for local development and should not be mounted into a
production container.

## Compose And Image Selection

These variables are consumed by `docker-compose.yml` or the Docker image build.

| Variable | Default | Required | Description |
|---|---:|---|---|
| `MIRABELLE_DOCKER_IMAGE` | `mirabelle` | No | Full image reference used by Compose. For a published image, include the tag here, for example `ghcr.io/<owner>/mirabelle:0.1.123` or `registry.example.com/<owner>/mirabelle:0.1.123`. |
| `MIRABELLE_HTTP_PORT` | `8080` | No | Host port published by Compose. The container still listens on `8080`. |
| `PORT` | `8080` in Docker image | Usually no | Internal Ktor port. Compose sets this to `8080`; only change it when running `docker run` with custom port wiring. |

## Public Origin And CORS

| Variable | Default | Required | Description |
|---|---:|---|---|
| `MIRABELLE_PUBLIC_BASE_URL` | none | Yes | Public HTTPS origin, for example `https://mirabelle.example.com`. OIDC and cookie behavior depend on this matching the reverse proxy origin. |
| `MIRABELLE_CORS_ALLOWED_ORIGINS` | none in Compose | Yes | Comma-separated full origins allowed to call the API, usually the same value as `MIRABELLE_PUBLIC_BASE_URL`. Example: `https://mirabelle.example.com`. |

If the bundled Docker image serves the web app and API from the same origin, CORS is mostly a
guardrail. Keep the list narrow anyway.

## Authentication

Authentication is required for production Docker. Template values such as `replace-with-*`,
`example.com`, `password`, and `secret` are rejected at startup for enabled auth modes.

| Variable | Default | Required | Description |
|---|---:|---|---|
| `MIRABELLE_AUTH_MODE` | none | Yes | `basic`, `oidc`, `external-jwt`, or `disabled`. Never use `disabled` in production. |
| `MIRABELLE_AUTH_ALLOW_DISABLED` | `false` | No | Must be `true` before `MIRABELLE_AUTH_MODE=disabled` is accepted. Local smoke tests only. |
| `MIRABELLE_AUTH_SESSION_SECRET` | none | Yes for Basic/OIDC | Secret used to hash server-issued session tokens. External-JWT mode does not mint local sessions. Must be at least 32 characters and stored outside git. Rotate carefully because existing sessions become invalid. |
| `MIRABELLE_AUTH_SESSION_TTL_SECONDS` | `604800` | No | Session lifetime in seconds. Default is 7 days. Must be a positive integer. |
| `MIRABELLE_AUTH_COOKIE_SECURE` | `true` in Compose | No | Adds `Secure` to the OIDC web session cookie. Keep `true` behind HTTPS. Use `false` only for local HTTP tests. |

## Basic Auth

Required when `MIRABELLE_AUTH_MODE=basic`.

| Variable | Default | Required | Description |
|---|---:|---|---|
| `MIRABELLE_BASIC_USERNAME` | none | Yes for Basic | Username for HTTP Basic authentication. |
| `MIRABELLE_BASIC_PASSWORD` | none | Yes for Basic | Password for HTTP Basic authentication. Must be at least 12 characters and must not be a template value. |

## OIDC Auth

Required when `MIRABELLE_AUTH_MODE=oidc`.

| Variable | Default | Required | Description |
|---|---:|---|---|
| `MIRABELLE_OIDC_ISSUER` | none | Yes for OIDC | Provider issuer URL, without a trailing slash if possible. The server reads discovery from `/.well-known/openid-configuration`. |
| `MIRABELLE_OIDC_CLIENT_ID` | none | Yes for OIDC | OIDC client ID. |
| `MIRABELLE_OIDC_CLIENT_SECRET` | none | Yes for OIDC | OIDC client secret. Must be at least 12 characters and must not be a template value. |
| `MIRABELLE_OIDC_REDIRECT_URI_WEB` | none | Yes for OIDC | Browser redirect URI, normally `https://<host>/auth/callback`. |
| `MIRABELLE_OIDC_REDIRECT_URI_NATIVE` | none | Yes for OIDC | Current native flow also uses the server callback, so set this to the same HTTPS `/auth/callback` URL unless app-scheme callbacks are implemented later. |
| `MIRABELLE_OIDC_ALLOWED_SUB` | none | One of allowed sub/email | Single allowed OIDC subject. Use this for the strictest allow-list. |
| `MIRABELLE_OIDC_ALLOWED_EMAIL` | none | One of allowed sub/email | Single allowed email, lowercased by the server before comparison. |
| `MIRABELLE_OIDC_SCOPES` | `openid profile email` | No | Scopes requested during authorization. Keep `openid` included. |
| `MIRABELLE_OIDC_JWT_ALLOWED_SUBS` | none | No | Comma-separated OIDC subject IDs allowed to call the API with provider-issued JWT Bearer tokens. Leave empty to disable JWT Bearer API access. |
| `MIRABELLE_OIDC_JWT_AUDIENCE` | `MIRABELLE_OIDC_CLIENT_ID` | No | Expected JWT audience for Bearer API tokens. Set this when the provider issuing machine tokens uses a shared client/provider ID. |

The server accepts only one configured user by subject or email. Set at least one of
`MIRABELLE_OIDC_ALLOWED_SUB` or `MIRABELLE_OIDC_ALLOWED_EMAIL`.

JWT Bearer API access is separate from Mirabelle's browser/native sessions. When
`MIRABELLE_OIDC_JWT_ALLOWED_SUBS` is set, Mirabelle validates the token issuer, audience, expiry,
signature via the provider JWKS, and subject allow-list before accepting it.

Example Authentik client-credentials token request with a service account/app password:

```bash
curl -X POST "https://authentik.example/application/o/token/" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=client_credentials" \
  -d "client_id=<provider-client-id>" \
  -d "username=<service-account-username>" \
  -d "password=<service-account-app-password>" \
  -d "scope=openid email profile"
```

Provider client-secret flow is also supported when that is how the Authentik provider is configured:

```bash
curl -X POST "https://authentik.example/application/o/token/" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -u "<provider-client-id>:<provider-client-secret>" \
  -d "grant_type=client_credentials" \
  -d "scope=openid email profile"
```

Then call Mirabelle with the returned access token:

```bash
curl "https://mirabelle.example/api/recipes" \
  -H "Authorization: Bearer <access-token>"
```

## External Hosting

External hosting is optional and provider-neutral. It keeps Basic and OIDC unchanged while allowing
a trusted hosting layer to supply tenant-bound ES256 identity. See
[external-hosting.md](./external-hosting.md) for the complete token, origin, cookie, and rotation
contract.

| Variable | Default | Required | Description |
|---|---:|---|---|
| `MIRABELLE_EXTERNAL_JWT_TENANT_ID` | none | Yes for external JWT | Immutable tenant UUID assigned to this isolated runtime. |
| `MIRABELLE_EXTERNAL_JWT_ISSUER` | none | Yes for external JWT | Exact HTTPS access-token issuer. |
| `MIRABELLE_EXTERNAL_JWT_AUDIENCE` | none | Yes for external JWT | Required token audience. |
| `MIRABELLE_EXTERNAL_JWT_JWKS_URL` | none | Yes for external JWT | HTTPS JWKS endpoint containing ES256 public keys. |
| `MIRABELLE_EXTERNAL_ORIGIN_CREDENTIAL` | none | Yes for external JWT | Per-runtime secret injected by the trusted proxy; at least 32 characters. |
| `MIRABELLE_REMOTE_AI_GATEWAY_URL` | none | No | HTTPS base URL for a provider-neutral remote AI gateway. Requires external-JWT mode and its audience setting. |
| `MIRABELLE_REMOTE_AI_GATEWAY_AUDIENCE` | none | No | Audience used by the remote AI service-token exchange. Requires the gateway URL. |

## Storage And Database

The Compose file mounts the `mirabelle-data` volume at `/app/data`. Keep database and media paths
inside that volume unless you have a deliberate host-mount layout.

| Variable | Default | Required | Description |
|---|---:|---|---|
| `MIRABELLE_DB_PATH` | `/app/data/mirabelle.db` in Docker | No | SQLite database path. |
| `MIRABELLE_WEB_ROOT` | `/app/static` in Docker | No | Directory containing the bundled Wasm app. Leave this alone for the published Docker image. |
| `MIRABELLE_IMAGE_ROOT` | `/app/data/images` in Docker | No | Directory for uploaded and restored images. |
| `MIRABELLE_SQLITE_WAL` | `true` | No | Enables SQLite WAL mode. Recommended for Docker deployments. |
| `MIRABELLE_SQLITE_BUSY_TIMEOUT_MS` | `5000` | No | SQLite busy timeout in milliseconds. Increase only if you see lock contention during imports/backups. |

## Upload, Image, And Archive Limits

Byte values are decimal bytes.

| Variable | Default | Required | Description |
|---|---:|---|---|
| `MIRABELLE_IMAGE_MAX_EDGE` | `1600` | No | Maximum stored image width/height in pixels. Uploaded images are resized into this bounding box. |
| `MIRABELLE_IMAGE_WEBP_QUALITY` | `82` | No | WebP quality used for stored images. |
| `MIRABELLE_MAX_IMAGE_BYTES` | `12582912` | No | Maximum accepted image upload/download size, about 12 MiB. Applies to direct uploads, remote image import, and photo recognition. Recipe scans also have a fixed combined limit of 24 MiB. |
| `MIRABELLE_MAX_IMPORT_BYTES` | `104857600` | No | Maximum uploaded archive size and maximum total decompressed archive payload, about 100 MiB. |
| `MIRABELLE_MAX_IMPORT_ENTRY_BYTES` | `25165824` | No | Maximum decompressed size for a single archive entry, about 24 MiB. |

Large imports are rejected before replacing data. For production upgrades, export an archive and keep
an infrastructure backup of the Docker volume before deploying a new image.

## AI Provider

AI is optional. Leave `MIRABELLE_AI_API_KEY` blank to run without AI-backed wine enrichment, wine
bottle recognition, or pairing suggestions.

| Variable | Default | Required | Description |
|---|---:|---|---|
| `MIRABELLE_AI_API_KEY` | none | No | Preferred API key variable for the configured AI provider. |
| `MIRABELLE_AI_ENDPOINT` | `https://openrouter.ai/api/v1/chat/completions` | No | OpenAI-compatible chat completions endpoint or base URL. `/v1/chat/completions` is appended when needed. |
| `MIRABELLE_AI_MODEL` | `openrouter/free` | No | Text model for wine enrichment and recipe pairing notes. |
| `MIRABELLE_AI_VISION_MODEL` | same as `MIRABELLE_AI_MODEL` | No | Vision-capable model for wine bottle photo recognition. |
| `MIRABELLE_AI_REQUEST_TIMEOUT_MS` | `180000` | No | Outbound AI request timeout in milliseconds. |
| `MIRABELLE_AI_DEBUG_LOGGING` | `false` | No | Logs AI prompts/responses after redaction. Keep `false` in production except during short debugging windows. |

Legacy/provider-specific aliases still work:

| Alias | Used when | Preferred replacement |
|---|---|---|
| `MIRABELLE_AI_BASE_URL` | Any provider endpoint/base URL | `MIRABELLE_AI_ENDPOINT` |
| `MIRABELLE_OPENAI_API_KEY` | Endpoint host is `api.openai.com` | `MIRABELLE_AI_API_KEY` |
| `MIRABELLE_AI_OPENAI_KEY` | Endpoint host is `api.openai.com` | `MIRABELLE_AI_API_KEY` |
| `MIRABELLE_OPENROUTER_API_KEY` | Endpoint host is `openrouter.ai` | `MIRABELLE_AI_API_KEY` |
| `MIRABELLE_OPENROUTER_ENDPOINT` | OpenRouter endpoint/base URL | `MIRABELLE_AI_ENDPOINT` |
| `MIRABELLE_OPENROUTER_MODEL` | OpenRouter model | `MIRABELLE_AI_MODEL` |

## Video Recipe Import

The default Compose service runs without video credentials. For the worker setup, see
[video recipe import](./video-recipe-import.md).

| Variable | Compose default | Used by | Purpose |
|---|---|---|---|
| `MIRABELLE_VIDEO_IMPORT_ENABLED` | `false` | Server | Enable the video import API and editor when the server also has an AI provider and a worker. |
| `MIRABELLE_VIDEO_WORKER_URL` | `http://video-worker:8080` | Server | Worker origin on the Compose network. Override for an external worker. |
| `MIRABELLE_VIDEO_WORKER_TOKEN` | Empty | Server and worker | Shared secret. The worker requires at least 32 characters. |
| `MIRABELLE_VIDEO_OPENAI_API_KEY` | Empty | Worker | Compose passes this key to the worker as `OPENAI_API_KEY` for caption checks, transcription and vision. |
| `MIRABELLE_VIDEO_TRANSCRIPTION_MODEL` | `gpt-transcribe` | Worker | Model for the audio transcription endpoint. |
| `MIRABELLE_VIDEO_VISION_MODEL` | `gpt-4.1-mini` | Worker | Model for image and caption checks. |
| `MIRABELLE_VIDEO_WORKER_IMAGE` | `mirabelle-video-worker` | Compose | Worker image reference. The Compose build context is `videoWorker/`. |

## Error Logging

| Variable | Default | Required | Description |
|---|---:|---|---|
| `MIRABELLE_ERROR_DEBUG_LOGGING` | `false` | No | When `true`, logs server exception stack traces. Client responses remain sanitized. Keep `false` for normal production use. |

## Not Docker Runtime Variables

These variables appear elsewhere in the repo but are not Docker runtime configuration:

- `MIRABELLE_ANDROID_VERSION_CODE`
- `MIRABELLE_ANDROID_KEYSTORE`
- `MIRABELLE_ANDROID_KEYSTORE_PASSWORD`
- `MIRABELLE_ANDROID_KEY_ALIAS`
- `MIRABELLE_ANDROID_KEY_PASSWORD`
- `MIRABELLE_API_BASE_URL`

The Android variables are build/signing inputs. `MIRABELLE_API_BASE_URL` is a generated browser
global inside the Wasm app; the Docker image sets it to `window.location.origin`.
