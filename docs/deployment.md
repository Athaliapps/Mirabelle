# Production Deployment

Mirabelle's production path is a single Docker service that serves the bundled Wasm app, Ktor API,
and authenticated media routes from the same origin. TLS is expected to terminate at a reverse proxy
or hosting platform in front of the container.

## Files

- `.env.example`: safe placeholder production environment.
- `docker-compose.yml`: production-oriented Docker Compose service.
- `Dockerfile`: builds the Ktor server and production Wasm bundle into one image.
- `docs/docker-environment.md`: complete Docker environment variable reference.

Copy `.env.example` to `.env` on the deployment host and replace every placeholder. Do not commit
`.env`; it is ignored by git.

## Configuration Precedence

The server reads environment variables first, then falls back to `local.properties` for local
development. Docker deployments should use environment variables only. The Gradle development task
`./gradlew :server:run` still injects disabled auth when no auth mode is configured; Docker
production does not.

For every Docker variable, default, and production note, see
[docs/docker-environment.md](./docker-environment.md).

## Required Production Settings

Set these before starting Docker:

- `MIRABELLE_AUTH_MODE`: `basic` or `oidc`.
- `MIRABELLE_AUTH_SESSION_SECRET`: random secret stored outside git.
- `MIRABELLE_PUBLIC_BASE_URL`: public HTTPS origin, for example
  `https://mirabelle.example.com`.
- `MIRABELLE_CORS_ALLOWED_ORIGINS`: usually the same public origin.
- `MIRABELLE_AUTH_COOKIE_SECURE=true`.
- `MIRABELLE_DB_PATH=/app/data/mirabelle.db`.
- `MIRABELLE_IMAGE_ROOT=/app/data/images`.
- `MIRABELLE_WEB_ROOT=/app/static`.

For Basic auth, also set `MIRABELLE_BASIC_USERNAME` and `MIRABELLE_BASIC_PASSWORD`.

For OIDC, also set:

- `MIRABELLE_OIDC_ISSUER`
- `MIRABELLE_OIDC_CLIENT_ID`
- `MIRABELLE_OIDC_CLIENT_SECRET`
- `MIRABELLE_OIDC_REDIRECT_URI_WEB`
- `MIRABELLE_OIDC_REDIRECT_URI_NATIVE`
- `MIRABELLE_OIDC_ALLOWED_SUB` or `MIRABELLE_OIDC_ALLOWED_EMAIL`

The current native OIDC flow opens the system browser, lets the server receive `/auth/callback`, and
then the app exchanges the pending state manually. Set `MIRABELLE_OIDC_REDIRECT_URI_NATIVE` to the
same HTTPS `/auth/callback` URL unless Mirabelle later adds Android/iOS app-scheme callback handling.

AI provider keys are optional. Leave them blank to run Mirabelle without AI-backed wine enrichment,
photo recognition, or pairing suggestions.

## Start

1. Copy `.env.example` to `.env`.
2. Replace auth, public URL, CORS, and secret placeholders.

3. Render the final Compose config:

   ```shell
   docker compose --env-file .env config
   ```

   The image is `${MIRABELLE_DOCKER_IMAGE:-mirabelle}`.

4. Build and start:

   ```shell
   docker compose --env-file .env up --build -d
   ```

   To run a published image instead of building locally, set the full image reference in `.env`,
   for example `MIRABELLE_DOCKER_IMAGE=ghcr.io/<owner>/mirabelle:0.1.123` or
   `MIRABELLE_DOCKER_IMAGE=registry.example.com/<owner>/mirabelle:0.1.123`.

5. Confirm liveness and readiness:

   ```shell
   curl -fsS https://mirabelle.example.com/health
   curl -fsS https://mirabelle.example.com/ready
   ```

## Reverse Proxy

The reverse proxy should:

- terminate HTTPS before traffic reaches Ktor,
- forward the public origin to the container's `8080` port,
- keep web, API, auth, and media paths on the same public origin,
- avoid bypass routes for `/media/images`, because media is authenticated by the Ktor app.

Small Caddy example:

```caddyfile
mirabelle.example.com {
    reverse_proxy 127.0.0.1:8080
}
```

Small Nginx example:

```nginx
server {
    listen 443 ssl http2;
    server_name mirabelle.example.com;

    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-Proto https;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    }
}
```

`MIRABELLE_PUBLIC_BASE_URL` must match the HTTPS origin exposed by the proxy. When using the bundled
Docker image, the web app calls the API same-origin through `window.location.origin`, so no separate
frontend API base URL is needed.

## Startup Checklist

- Auth mode is `basic` or `oidc`; production is never `disabled`.
- Session secret is random and not committed.
- Public base URL is the final HTTPS origin.
- CORS allowed origins contain only trusted origins.
- Cookie secure is `true`.
- Docker volume `mirabelle-data` is mounted and backed up.
- Database and image roots point inside `/app/data`.
- `/health` returns `ok`.
- `/ready` reports non-sensitive database, image root, auth, and AI status.
- Optional AI keys are set only when the AI flows should be enabled.

## Local-Only Docker

For a temporary local Docker smoke test, it is acceptable to use disabled auth only with both:

```shell
MIRABELLE_AUTH_MODE=disabled
MIRABELLE_AUTH_ALLOW_DISABLED=true
```

Do not use disabled auth in production. For normal development, prefer `./gradlew :server:run` and
the Wasm development server.

## Backup Before Upgrade

Before replacing a running production container, export a Mirabelle archive and keep an
infrastructure backup of the Docker volume. The full lifecycle checklist lives in
`docs/data-lifecycle.md`.
