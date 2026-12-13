# Contributing To Mirabelle

Thanks for helping make Mirabelle better. This project is a Kotlin
Multiplatform app with a Compose UI, shared client/domain module, and Ktor
server.

## Setup

Install a recent JDK compatible with the Gradle wrapper, Android Studio for
Android work, and Xcode for iOS work on macOS.

Follow [local development](README.md#local-development) to run the server and clients.
Check [Android environment selection](docs/release-checklist.md#android-release) before building.
Debug uses staging by default.

## Formatting and verification

Run `./gradlew spotlessApply` before a commit or pull request. Spotless uses ktfmt.
Use the [compiler and production checks](README.md#verification) for the changes you make.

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
