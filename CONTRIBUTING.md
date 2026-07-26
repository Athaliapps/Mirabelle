# Contributing To Mirabelle

Thanks for helping make Mirabelle better. This project is a Kotlin
Multiplatform app with a Compose UI, shared client/domain module, and Ktor
server.

## Setup

Install a recent JDK compatible with the Gradle wrapper, Android Studio for
Android work, and Xcode for iOS work on macOS.

Start the local server:

```shell
./gradlew :server:run
```

Run the Wasm app:

```shell
./gradlew :composeApp:wasmJsBrowserDevelopmentRun
```

Android emulator builds use `http://10.0.2.2:8081` for the local server. For a
physical device, pass `-Dmirabelle.baseUrl=http://<your-lan-ip>:8081` when
launching the app.

## Formatting

Spotless and ktfmt are the source of truth for formatting.

```shell
./gradlew spotlessApply
./gradlew spotlessCheck
```

Run `spotlessApply` before opening a pull request.

## Tests And Verification

Use the full production gate before larger changes:

```shell
./gradlew spotlessCheck :shared:jvmTest :server:test :composeApp:compileKotlinMetadata :composeApp:compileDevelopmentExecutableKotlinWasmJs :androidApp:assembleDebug --no-daemon
docker build --tag mirabelle:local-verify .
```

For smaller UI/server iterations, this compiler check is usually enough before
the final gate:

```shell
./gradlew spotlessApply :composeApp:compileKotlinMetadata :composeApp:compileDevelopmentExecutableKotlinWasmJs :server:compileKotlin --no-daemon
```

On macOS, `./gradlew :shared:allTests` can provide broader native/iOS shared
test coverage when the native toolchain is available.

## Pull Request Expectations

- Keep changes focused and explain the user-visible behavior.
- Add or update tests when behavior, auth, parsing, archive, media, or
  persistence logic changes.
- Update documentation for new configuration, deployment, or security behavior.
- Do not commit secrets, `.env` files, local databases, keystores, generated
  build output, screenshots, or private deployment workflows.
- For UI work, check compact and wide layouts so text wraps cleanly and tap
  targets remain usable.

## Dependency Updates

Dependency versions live in `gradle/libs.versions.toml`. Do not hardcode
versions in build scripts.

To review available updates:

```shell
./gradlew versionCatalogUpdate
```

Make dependency updates on a focused branch, then rerun the production gate and
smoke-test Android, Wasm, server startup, auth, media, and Docker packaging.
