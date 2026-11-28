# Mirabelle

Mirabelle is a Kotlin Multiplatform app for recipes, wine cellar notes, drinks, cocktails, dinner
planning, cooking mode, and shopping lists. It runs on Android, iOS, WebAssembly, and a Ktor JVM
server. The production Docker image serves the bundled web app, API, auth routes, and media from one
origin.

## Modules

- `:composeApp`: Compose Multiplatform UI for Android, iOS, and Wasm.
- `:androidApp`: Android application shell.
- `:shared`: DTOs, repositories, Ktor clients, and use cases shared by app targets.
- `:server`: Ktor REST API, SQLite/Exposed persistence, image storage, auth, archive restore, and
  AI provider mediation.

## Local Development

Start the server:

```shell
./gradlew :server:run
```

The Gradle server task injects disabled auth for local development when no auth mode is configured.
Docker production does not do this.

Run the Wasm app:

```shell
./gradlew :composeApp:wasmJsBrowserDevelopmentRun
```

Build Android debug:

```shell
./gradlew :androidApp:assembleDebug
```

Android emulator builds use `http://10.0.2.2:8081` for the local server. For a physical device, pass
`-Dmirabelle.baseUrl=http://<your-lan-ip>:8081` when launching the app.

Run iOS by opening `iosApp/iosApp.xcodeproj` and selecting the shared `iosApp` scheme.
Debug uses hosted staging and Release uses production; an explicit local endpoint requires the
configuration in [the iOS build/TestFlight runbook](docs/ios-release-plan.md). See
[the iOS acceptance record](docs/ios-delivery-acceptance.md) before treating a build as distributable.

## Verification

The production verification workflow lives at
[.github/workflows/production-verification.yml](./.github/workflows/production-verification.yml). It
runs on pull requests, pushes to `main`, and manual dispatches.

Local production gate:

```shell
./gradlew spotlessCheck :shared:jvmTest :server:test :composeApp:compileKotlinMetadata :composeApp:compileDevelopmentExecutableKotlinWasmJs :androidApp:assembleDebug --no-daemon
docker build --tag mirabelle:local-verify .
```

Faster compiler check while iterating:

```shell
./gradlew spotlessApply :composeApp:compileKotlinMetadata :composeApp:compileDevelopmentExecutableKotlinWasmJs :server:compileKotlin --no-daemon
```

Spotless uses ktfmt:

```shell
./gradlew spotlessCheck
./gradlew spotlessApply
```

## Production Deployment

Docker deployment setup, reverse-proxy assumptions, and the startup checklist are documented in
[docs/deployment.md](./docs/deployment.md). The complete Docker environment variable reference is in
[docs/docker-environment.md](./docs/docker-environment.md). Provider-neutral hosting integration is
documented in [docs/external-hosting.md](./docs/external-hosting.md).

Start from [.env.example](./.env.example), replace every placeholder, and keep the real `.env` out of
git. Production Docker requires explicit auth configuration:

- `MIRABELLE_AUTH_MODE=basic`, `oidc`, or `external-jwt`
- `MIRABELLE_AUTH_SESSION_SECRET` for Basic and OIDC
- `MIRABELLE_PUBLIC_BASE_URL`
- `MIRABELLE_CORS_ALLOWED_ORIGINS`
- `MIRABELLE_AUTH_COOKIE_SECURE=true`

The bundled Docker image serves the web app and API same-origin. TLS should terminate in a reverse
proxy or hosting platform before Ktor.

## Backup And Restore

Production backup, restore, restore drill, SQLite, and archive-based upgrade procedures are
documented in [docs/data-lifecycle.md](./docs/data-lifecycle.md).

Before production upgrades:

1. Export a Mirabelle archive.
2. Keep an infrastructure backup of the Docker volume.
3. Deploy the new image.
4. Confirm `/health` and `/ready`.
5. Run a restore smoke test when schema, archive, or media behavior changed.

## Auth And Client Security

Client storage and native security notes are in [docs/client-security.md](./docs/client-security.md).
Server auth is selected with `MIRABELLE_AUTH_MODE`:

- `basic`: requires `MIRABELLE_BASIC_USERNAME` and `MIRABELLE_BASIC_PASSWORD`.
- `oidc`: requires issuer, client ID/secret, redirect URIs, and an allowed subject or email.
- `external-jwt`: verifies a fixed tenant identity with ES256 and a remote JWKS.
- `disabled`: local-only and allowed only when `MIRABELLE_AUTH_ALLOW_DISABLED=true`.

API keys, OIDC client secrets, and provider tokens stay on the server. They must not be committed,
bundled into `:composeApp`, or exposed to native apps.

## AI Provider Configuration

Wine enrichment, wine bottle photo recognition, and recipe wine-pairing notes are server-mediated.
Set `MIRABELLE_AI_API_KEY` to enable the AI flows. Optional settings include:

- `MIRABELLE_AI_ENDPOINT`
- `MIRABELLE_AI_MODEL`
- `MIRABELLE_AI_VISION_MODEL`
- `MIRABELLE_AI_REQUEST_TIMEOUT_MS`
- `MIRABELLE_AI_DEBUG_LOGGING=false`

Full AI request/response body logging is off by default and should only be enabled briefly for
debugging.

### Video recipe imports

Use the optional `video` Compose profile to import a recipe draft from a public video. The worker
downloads the video, reads frames and transcribes speech. The server extracts the recipe for review.
The default Compose installation starts only Mirabelle. See the
[video import setup and offline tests](./docs/video-recipe-import.md).

## Release Packaging

Release packaging, Android signing, iOS archive requirements, Docker tags, and dependency risk
tracking are documented in [docs/release-checklist.md](./docs/release-checklist.md).

The remaining Android work is organized into three executable batches in
[docs/android-release-plan.md](./docs/android-release-plan.md).

Version source of truth:

- `gradle.properties`: `mirabelle.version` as manually maintained `major.minor`
- CI/release packaging: append the build number in the release workspace to produce
  `major.minor.build`
- Android build number: `mirabelle.android.versionCode` or `MIRABELLE_ANDROID_VERSION_CODE`

Docker consumers set `MIRABELLE_DOCKER_IMAGE` to the full published image reference, for example
`registry.gitlab.com/athaliar/mirabelle:0.2.143`. GitLab CI publishes versioned, commit-SHA, and
`latest` tags after verification and a container health smoke test.

## Dependency Status

The Compose Multiplatform, Material3, adaptive navigation, and lifecycle coordinates are currently
pinned to pre-release/snapshot builds because the app targets the current Navigation 3 and Compose
Multiplatform stack. Before production release, retry stable upgrades and keep the JetBrains Compose
development repository only while those pre-release artifacts are required.

## License

Mirabelle is released under the MIT License. See [LICENSE](./LICENSE) and
[THIRD_PARTY_NOTICES.md](./THIRD_PARTY_NOTICES.md).

## Troubleshooting

- `GET /health`: lightweight liveness and app version.
- `GET /ready`: non-sensitive database, image root, auth, and AI readiness status.
- Auth redirect or cookie issues: confirm `MIRABELLE_PUBLIC_BASE_URL`, HTTPS, and
  `MIRABELLE_AUTH_COOKIE_SECURE`.
- Web app cannot call API: confirm same-origin deployment or `MIRABELLE_CORS_ALLOWED_ORIGINS`.
- Media does not load: confirm the image root is writable and media requests are authenticated.
- Restore/import fails: inspect server logs with the request ID returned in the error response.
- Wasm build warning: the current Coil/Skiko warning is tracked in the release checklist and must be
  resolved or accepted before public web release.
