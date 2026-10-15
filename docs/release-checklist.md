# Release Checklist

Mirabelle releases use one version string across server, Docker, Android, iOS, and web artifacts.
The default source is `mirabelle.version` in `gradle.properties`.

## Versioning

Keep `mirabelle.version` as manually maintained `major.minor`, for example `0.1`. CI appends its
run number in the checked-out workspace before publishing, producing `major.minor.build` versions
such as `0.1.123`.

Release version inputs:

- `gradle.properties`: `mirabelle.version` as `major.minor`
- GitLab `CI_PIPELINE_IID`: appended to `mirabelle.version` for default-branch publishing
- Android version code: `mirabelle.android.versionCode` or `MIRABELLE_ANDROID_VERSION_CODE`
- Docker image reference for consumers: `MIRABELLE_DOCKER_IMAGE`

Before cutting a release:

1. Set `mirabelle.version` to the target `major.minor`.
2. Increment `mirabelle.android.versionCode`.
3. Let GitLab CI publish `major.minor.build` from that base and `CI_PIPELINE_IID`.
4. Deploy the published image tag.
5. Confirm `/health` reports the same version.
6. Confirm deployment env values are real values, not `replace-with-*` examples; enabled auth modes
   reject template placeholders at startup.

## Android Release

Current private candidate: **0.2 / versionCode 3**. See the
[15 October acceptance record](android-delivery-acceptance.md) for signed artifact hashes,
physical-device results and open checks, and [signing recovery](android-signing-recovery.md)
for the existing key. Both hosted OAuth registrations are deployed.

Android release builds use `mirabelle.version` for `versionName` and
`mirabelle.android.versionCode` for `versionCode`. CI should update `mirabelle.version` in its
workspace before building release artifacts when a full `major.minor.build` version is needed.

Release signing is intentionally external to the repo. Configure all four values through environment
variables or private Gradle properties:

- `MIRABELLE_ANDROID_KEYSTORE` or `mirabelle.android.signing.storeFile`
- `MIRABELLE_ANDROID_KEYSTORE_PASSWORD` or `mirabelle.android.signing.storePassword`
- `MIRABELLE_ANDROID_KEY_ALIAS` or `mirabelle.android.signing.keyAlias`
- `MIRABELLE_ANDROID_KEY_PASSWORD` or `mirabelle.android.signing.keyPassword`

Keystores (`*.jks`, `*.keystore`) are ignored by git. If any signing value is set, all four are
required.

Android release defaults:

- release manifest sets `android:usesCleartextTraffic="false"`;
- debug manifest may use cleartext for local development;
- backup is disabled in the main manifest;
- minification/resource shrinking are currently disabled for release until a dedicated shrinker pass
  verifies Compose Multiplatform, Koin, serialization, and image flows.

Release commands:

```shell
./gradlew :androidApp:assembleRelease --no-daemon
```

Android environment selection:

| Build | Default / override | Identity and API | App ID |
| --- | --- | --- | --- |
| Debug | `staging` | `https://staging.mirabelle.cafe` | `com.mirabelle.app.staging` |
| Release | `production` | `https://mirabelle.cafe` | `com.mirabelle.app` |
| Debug override | `development` | Emulator `http://10.0.2.2:8081` | `com.mirabelle.app.development` |
| Explicit server | `selfhosted` | `mirabelle.android.apiBaseUrl` Gradle property | `com.mirabelle.app.selfhosted` |

Use `-Pmirabelle.android.environment=staging` for a staging release. Self-hosted releases require
HTTPS. Development and HTTP self-hosted targets are debug-only. Staging has a distinct launcher label
and application ID, so it can be installed alongside production without sharing credentials.

Hosted public registrations:

- Staging: `mirabelle-android-staging|com.mirabelle.app.staging://oauth/callback`
- Production: `mirabelle-android-production|com.mirabelle.app.production://oauth/callback`

The first distribution channel is a private signed APK. Build candidates are not ready for users
until the matching Cloud OAuth deployment and hosted-device acceptance checks pass.

Before shipping Android:

- confirm the app label, existing Mirabelle launcher assets, environment, and package ID;
- run the production gate in `AGENTS.md`, including the Docker build;
- verify the APK signature with Android SDK `apksigner verify --verbose --print-certs`;
- verify Compose strings/fonts are inside the APK (`assembleDebug` checks string packaging);
- verify release cleartext/debug settings and absence of development endpoints;
- test HTTPS hosted login, expiry/refresh, logout, private media, and core feature journeys;
- install the previous signed build and update it with the new signed APK; never replace the
  signing key between versions;
- retain an encrypted off-device backup of the release keystore and its recovery credentials.

Private installation: transfer the signed APK through the chosen private channel, allow installation
from that source when Android asks, and open Mirabelle. For updates, install the newer APK over the
existing app. Avoid uninstalling as an update procedure: uninstalling removes the device session.
Production data remains on the server.

Recovery: retain the last validated artifact. Ship a corrected compatible APK signed with the same
key and a higher versionCode; Android normally rejects version downgrades. Do not reset server data
to fix an Android release. See [Android execution status](android-release-plan.md) for remaining gates.

## iOS Release

Current iOS shell settings live in `iosApp/Configuration/Config.xcconfig`:

- product name: `Mirabelle`;
- bundle ID placeholder: `com.mirabelle.app`;
- version: `MARKETING_VERSION`;
- build number: `CURRENT_PROJECT_VERSION`;
- signing team: `TEAM_ID`.

Before archiving:

1. Set a real App Store compatible bundle ID.
2. Set `TEAM_ID` or configure signing in Xcode.
3. Confirm `CFBundleDisplayName` is `Mirabelle`.
4. Confirm privacy strings match behavior:
   - camera: bottle/recipe/drink/cocktail photos,
   - photo library: attaching existing photos.
5. Keep `NSAllowsLocalNetworking` only for development/local server support.
6. Confirm no custom URL scheme is required by the current native OIDC flow.

Archive command:

```shell
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Release archive
```

Use Xcode Organizer for signing, export, and distribution until a CI export options plist is added.

## Docker, Web, And Server

The Docker image builds:

- `:server:shadowJar`,
- `:composeApp:wasmJsBrowserDistribution`,
- a runtime image serving `/app/static` and `/app/data`.

Build:

```shell
docker buildx build --pull --no-cache-filter runtime --load \
  --build-arg MIRABELLE_BUILD_VERSION=0.2-security-review --tag mirabelle .
```

The server and `:shared` JVM target explicitly emit Java 21 bytecode and restrict JDK API use
to Java 21, including when local Gradle runs on a newer JDK. Android and native targets keep their
own settings. Temporary Gradle init scripts are no longer needed for release JARs.

`apk --no-cache` disables Alpine's package cache, not Docker's layer cache. Use the runtime-stage
cache bypass above for security rebuilds; a fresh release version also invalidates that stage's
package-upgrade layer. Scan the resulting immutable image before promotion. Updating only the JAR
on an older image retains its vulnerable OS packages unless `apk upgrade --no-cache` is rerun.
A dependency-only patch needs a combined authentication/container check and image rescan; reuse
existing recovery evidence unless recovery code changes or a relevant regression appears.

Run with Compose:

```shell
docker compose --env-file .env up --build -d
```

GitLab is the authoritative Docker publisher. Merge requests run the production verification gate
without publishing. Successful default-branch pipelines publish:

- `registry.gitlab.com/athaliar/mirabelle:<major.minor.pipeline-iid>`
- `registry.gitlab.com/athaliar/mirabelle:sha-<full-commit-sha>`
- `registry.gitlab.com/athaliar/mirabelle:latest`

Semantic Git tags matching `v?MAJOR.MINOR.PATCH` publish the normalized version, exact Git tag when
it differs, and full commit SHA. They do not update `latest`. The pipeline builds a local candidate
image, checks `/health` and its version, and only then authenticates and pushes release tags.

The project Container Registry must be enabled. The GitLab runner must support Docker-in-Docker;
GitLab supplies the short-lived registry credentials through predefined CI variables.

Release checks:

- the GitLab verification job passes before the publish job starts;
- the image tag and `/health` version match the expected pipeline or semantic version;
- `docker compose --env-file .env config` renders the intended tag and env;
- `/health` reports the release version;
- `/ready` reports non-sensitive database, image root, auth, and AI status;
- bundled Wasm app loads from the same origin as the API;
- `/media/images/...` remains behind server auth;
- reverse proxy serves HTTPS and forwards the same public origin.

## Backup And Upgrade Gate

Before replacing a production image:

1. Export a Mirabelle archive.
2. Confirm the archive is stored off-host.
3. Take or keep an infrastructure backup of the Docker volume.
4. Deploy the new image.
5. Confirm `/health` and `/ready`.
6. Run a restore smoke test on a separate empty server when the release changes archive, schema, or
   image behavior.

The full data lifecycle runbook is in `docs/data-lifecycle.md`.

## Dependency Risk Register

Track these before production release:

- Compose Multiplatform, Material3, adaptive navigation, and lifecycle versions currently include
  snapshot or beta coordinates. A stable-version pass should replace them when compatible releases
  are available; until then, keep the JetBrains Compose development repository only because those
  pre-release artifacts require it.
- During the open-source release cleanup, standard-repository stable coordinates for this stack were
  not yet resolvable for the Compose Material3/adaptive artifacts used by the app.
- The Wasm build emits a Skiko version mismatch warning through Coil's Wasm dependency path.
- Android Gradle Plugin and Kotlin versions are centralized in `gradle/libs.versions.toml`; do not
  hardcode dependency versions in build scripts.

Release cadence:

1. Run the production verification workflow locally.
2. Review `gradle/libs.versions.toml` for snapshot/beta dependencies.
3. Run `./gradlew versionCatalogUpdate` on a separate branch when intentionally reviewing updates.
4. Re-run Android, Wasm, server tests, Docker build, and a browser smoke test after dependency
   changes.

The known Skiko warning must either be resolved or explicitly accepted in release notes before the
first public web release.
