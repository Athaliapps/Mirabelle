# Production Deployment

Mirabelle's production path is a single Docker service that serves the bundled Wasm app, Ktor API,
and authenticated media routes from the same origin. TLS is expected to terminate at a reverse proxy
or hosting platform in front of the container.

## Files

- `.env.example`: safe placeholder production environment.
- `docker-compose.yml`: production-oriented Docker Compose service.
- `Dockerfile`: builds the Ktor server and production Wasm bundle into one image.
- `.gitlab-ci.yml`: verifies and publishes the production image to GitLab's Container Registry.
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

- `MIRABELLE_AUTH_MODE`: `basic`, `oidc`, or `external-jwt`.
- `MIRABELLE_AUTH_SESSION_SECRET`: random secret stored outside git for Basic and OIDC.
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

For provider-neutral external hosting, use the settings and trust-boundary requirements in
[external-hosting.md](./external-hosting.md).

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

   To run a published image instead of building locally, set the full image reference in `.env`:

   ```shell
   MIRABELLE_DOCKER_IMAGE=registry.gitlab.com/athaliar/mirabelle:0.2.143
   ```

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

- Auth mode is `basic`, `oidc`, or `external-jwt`; production is never `disabled`.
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

## GitLab Container Publishing

GitLab CI verifies merge requests without publishing images. Successful pipelines on the default
branch publish version, commit, and `latest` tags. If `mirabelle.version=0.2` and the GitLab pipeline
IID is `143`, the published tags are:

- `registry.gitlab.com/athaliar/mirabelle:0.2.143`
- `registry.gitlab.com/athaliar/mirabelle:sha-<full-commit-sha>`
- `registry.gitlab.com/athaliar/mirabelle:latest`

Git tags matching `v?MAJOR.MINOR.PATCH` publish the normalized version, full commit SHA, and exact Git
tag. Tag pipelines never move `latest`.

The GitLab project must have its Container Registry enabled and an available Linux runner that
supports Docker-in-Docker. Registry credentials come from GitLab's predefined CI variables; no
project-level registry password is required. The pipeline publishes images only. Production rollout,
volume backup, and container replacement remain explicit deployment operations.


### Hosted account management link

This feature is off by default. Ordinary OSS installations do not need it.
To opt in for an `external-jwt` deployment, configure both:

```dotenv
MIRABELLE_ACCOUNT_MANAGEMENT_ENABLED=true
MIRABELLE_ACCOUNT_MANAGEMENT_URL=https://accounts.example.org/account
```

Use your hosting service's account page; Mirabelle has no default account URL.
Only authenticated external-JWT sessions receive this URL. It adds **Manage account**
to the desktop sidebar and Settings on all supported platforms. HTTPS is required,
except for loopback development URLs. Credentials and fragments in the URL are
rejected. Setting the URL alone does not enable the action. Set the flag to `false`
or omit it for deployments without a separate account portal.
Enabling the flag without a URL, with an invalid URL, or outside `external-jwt` mode
fails startup. Basic, OIDC and disabled-auth instances retain their existing interface.
The field is optional in `/auth/session`, preserving compatibility with older servers.
Both desktop and mobile use the session response, so one server configuration controls
the feature across platforms without rebuilding the clients. Existing hosted instances
must receive both environment variables when their runtime is upgraded.
