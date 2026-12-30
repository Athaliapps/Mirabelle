# UI tests

Run commands from the repository root. Use JDK 21 or later for both `JAVA_HOME` and
`java` on your path. Install Python 3.9 or later. Build the server before running a suite.
Rebuild it after a server change.

```sh
./gradlew :server:shadowJar
python3 -B -m unittest discover -s scripts/ui
```

[The runner](../scripts/ui/run.py) starts a separate server for each mode. It binds to
`127.0.0.1`, checks that the server belongs to this run, and waits for `/ready`.
It creates a temporary SQLite database and image directory. It seeds two recipes,
a wine, a drink, a cocktail, and a dinner through the API. It stops its own server
and removes the temporary files on exit.

| Suite | Port on the host | Output |
| --- | --- | --- |
| Web | 18080 | `outputs/ui/web/<mode>/` |
| Android | 8081 | `outputs/ui/android/<mode>/` |
| iOS | 18081 | `build/ios-ui-tests/*.xcresult` and `outputs/ui/ios/<mode>/` |

Leave the port free. The runner stops if another service uses the port. It does not use
your development database, local provider settings, or hosted account. Do not start a
separate server or use a regular staging build.

## Coverage

The table lists the checks in each suite. Run both modes for a complete result.
The [shared tests](../shared/src/jvmTest/kotlin/com/mirabelle/shared) check
ingredient scaling, shopping state, and failed wine suggestions. The
[wine form tests](../composeApp/src/commonTest/kotlin/com/mirabelle/app/ui/wine/WineFormSuggestionTest.kt)
check that applying a suggestion keeps the user's rating and image.

| Workflow | Web | Android | iOS |
| --- | --- | --- | --- |
| Basic sign-in | Reject a bad password, sign in, reload, sign out, reload | Reject a bad password, sign in, reopen, sign out, reopen | Reject a bad password, sign in, restart, sign out, restart |
| Navigation | Desktop and narrow layouts, browser Back, empty list, retry after a failed request | All main tabs, detail screens, system Back | All main tabs and recipe details |
| Recipes | Validate, create, edit, reload, cancel, delete | Validate, create, edit, reopen, cancel, delete | Validate, create, edit, reopen |
| Cooking and shopping | Scale portions, add items, mark as bought, reload, advance a recipe step | Scale portions, add items, mark as bought, reopen, advance a step | Add items and advance a step |
| Imports and images | Review a pasted draft, cancel, handle a missing provider, retry image selection in English and French | Cancel image selection and check the draft | Run the separate share and media checks |
| Cellar, drinks and cocktails | Edit names, reload, change the cellar grouping, check cocktail amounts | Create, reopen and edit each type, check cocktail amounts | Edit names, restart and restore each original name |
| Dinners | Edit a dinner, cook a two-step menu and resume after reload | Create a dinner with a recipe, reopen it, resume a cooking step | Edit a dinner, restart and restore its original name |
| Settings | Change language, add and delete a unit, rename and merge ingredients, cancel archive selection | Change language, add and delete a unit, cancel archive selection | Cancel the system archive picker, add and delete a unit |

The web tests intercept requests for image suggestions and text extraction. They
also simulate a failed list request and an empty response. Normal reads and writes
use the local server. The mobile suites use virtual devices. They do not check a
physical camera, a live provider, or a hosted sign-in service.

## Web

Use Node.js 20 or later and npm. The Playwright version in the lock file must match
the container version in [GitLab CI](../.gitlab-ci.yml).

```sh
./gradlew :composeApp:wasmJsBrowserDistribution
npm ci --prefix scripts/ui/web
scripts/ui/web/node_modules/.bin/playwright install chromium
export CHROME_BIN=$(node -p 'require("./scripts/ui/web/node_modules/playwright").chromium.executablePath()')
./gradlew :shared:wasmJsBrowserTest :composeApp:wasmJsBrowserTest
python3 scripts/ui/run.py web
```

Rebuild the Wasm distribution after UI changes. Ktor serves this distribution and the
API on the same origin. The [Playwright tests](../scripts/ui/web/tests) use headless
Chromium. To inspect the main report, open `outputs/ui/web/main/report/index.html`.
The main suite saves a trace and screenshot on failure. The sign-in suite disables
traces and screenshots to keep sign-in data out of those files.
To use an installed Chromium browser for local tests, set `CHROME_BIN` for the
Kotlin browser tests and `MIRABELLE_CHROME_PATH` for Playwright. Use the full
path to the browser executable. The CI image contains the matching browser.

## Android

Install the Android SDK, platform tools, command line tools, emulator, platform 37.1,
NDK, and CMake 4.1.2. Set `ANDROID_HOME` and add `$ANDROID_HOME/platform-tools` to
your path. See [native media dependencies](video-recipe-import.md#native-builds).
The development build connects to the host through `10.0.2.2:8081`.

Start one disposable emulator with an image that matches the host CPU. Disconnect
other devices. The tests install and remove the development app on this emulator.

```sh
python3 scripts/ui/run.py android
```

On an isolated Linux runner with KVM, install the x86-64 image and use the helper
instead of starting the emulator by hand. The helper creates its own virtual device,
waits for Android to boot, runs both modes, and removes that device.

```sh
sdkmanager --install 'system-images;android-35;google_apis;x86_64'
scripts/ui/android-emulator.sh
```

The helper uses a Pixel 6 profile. Set `MIRABELLE_UI_DEVICE_PROFILE` and
`MIRABELLE_UI_SYSTEM_IMAGE` to select an installed profile and system image.
It enables a hardware keyboard and disables animations on its temporary device.

The [instrumentation tests](../androidApp/src/androidTest/kotlin/com/mirabelle/app)
use the app's real activity. The runner saves separate Android test reports for each mode.
For failed main tests, check `outputs/ui/android/main/screenshots/`.
The sign-in test does not capture screenshots.

## iOS

Use an Apple Silicon Mac with Xcode, an installed iPhone simulator runtime, CMake,
and the [native media dependencies](video-recipe-import.md#native-builds). Keep
simulator signing enabled for Keychain tests. The runner builds the development app,
Share extension and test bundle once. Each mode gets a copy of the Xcode test plan
with its own run ID, a fresh simulator and a separate test server.

```sh
python3 iosApp/scripts/test_configuration.py
iosApp/scripts/test-shares.sh
MIRABELLE_UI_RUN_MEDIA=1 python3 scripts/ui/run.py ios --ios-kotlin
```

The `--ios-kotlin` option starts the shared and Compose Kotlin simulator tests after
the Xcode build, while the UI runner starts its first simulator. The command waits for
both suites and fails if either fails. Omit the option for a UI-only run or when
using `--mode`. The app and test results are never restored from the GitHub cache.

The runner selects the newest compatible iOS runtime (18.2 or later).
It prefers an iPhone 17 Pro if that runtime supports it.
Set `MIRABELLE_SIMULATOR_RUNTIME` and `MIRABELLE_SIMULATOR_DEVICE_TYPE` to matching
identifiers from `xcrun simctl list` to select a different simulator. Set
`MIRABELLE_UI_RUN_MEDIA=1` to include the simulator media check. This check also
requires ImageMagick and FFmpeg. Open the result bundle in Xcode to inspect the
[XCUITest results](../iosApp/UITests).

## Reproduce a failure

Run just one mode with `--mode main` or `--mode auth`. For example, run
`python3 scripts/ui/run.py web --mode auth` to test the login screen. Main mode
uses local development authentication. Auth mode uses a temporary Basic account.
Both modes start with fresh data. A failed mode makes the command fail even if
the other mode passes. Repeat the command to check the result with a clean database.

For debugging, add `--serve` to a single mode to keep its server running without
launching tests. Press Control-C to stop the server. Check `server.log` in the
output directory for the selected platform and mode.

## GitHub Actions

[Production Verification](../.github/workflows/production-verification.yml) runs on branch
pushes, pull requests, merge queue updates, and manual runs. The `ui-build` job builds the server JAR once.
The three test jobs download that JAR and run in parallel on GitHub-hosted machines.
Gradle verification and Docker smoke tests run independently.

The **All tests** check passes only when all six jobs succeed. A failed, cancelled,
or skipped job blocks this check. If `main` changes, update the pull request branch
and wait for the checks to pass again. When adding a job, update the `needs` list and
the expected count in `required-tests`.

To enforce the check on `main`, import the [branch ruleset](../.github/rulesets/required-tests.json)
in **Settings → Rules → Rulesets → New ruleset → Import a ruleset**.
Set enforcement to **Active** and save. This requires repository administration access.
GitHub reads the rule from repository settings. Committing the JSON file alone does not activate it.

| Job | Host and tests | Result artifact |
| --- | --- | --- |
| `ui-web` | Ubuntu, Playwright with Chromium, Kotlin browser tests | `ui-web-results` |
| `ui-android` | Ubuntu with KVM and an Android 35 Pixel 6 emulator | `ui-android-results` |
| `ui-ios` | Apple Silicon with Xcode 26.6 by default, iPhone UI, Kotlin, Share and media tests | `ui-ios-results` |

Automatic runs use [`macos-26`](https://github.com/actions/runner-images/blob/main/images/macos/macos-26-arm64-Readme.md)
with Xcode 26.6. Wait for the branch run to finish. A new run on that branch cancels the active run.
To check the same commit with Xcode 27.2, select **Run workflow**, choose the branch
and select **27.2**. This uses the [`xcode-27` runner](https://github.com/actions/runner-images/blob/main/images/macos/xcode-27-arm64-Readme.md).
Both choices run the full suite. If GitHub cannot assign a runner, the check fails.
For iOS releases, follow the [release toolchain requirements](ios-release-plan.md#current-build-tools).

Open the run in **Actions → Production Verification**. Each platform job reports
test counts for the main and sign-in modes. A missing report or skipped test fails
the job. Download the result artifacts within seven days. Open the iOS
`main-*.xcresult` and `auth-*.xcresult` bundles in Xcode. The iOS XML files cover
the Kotlin tests. These jobs require no release keys, hosted account, or GitLab runner.

GitHub Actions sets `MIRABELLE_ANDROID_UI_RETRIES=2`. When an Android test reports
a failure or error, the runner repeats only the affected mode (main or sign-in).
Each attempt starts a new server with a fresh database. The third failure fails the job.
Setup failures and missing reports do not trigger retries. The runner keeps earlier
reports and screenshots under `retries/` in `ui-android-results`. The usual `main/`
and `auth/` directories contain the final results. Local runs default to no retries.

## GitLab merge requests

The `ui-build` job builds the server and web bundle once. After it succeeds,
`ui-web`, `ui-android`, and `ui-ios` can run in parallel. Each job is required.
The existing Gradle checks continue to run separately. Publishing rules stay unchanged.

| Job | Runner requirements |
| --- | --- |
| `ui-web` | Linux Docker executor with access to the pinned Playwright image, apt, and npm. |
| `ui-android` | Isolated x86-64 Linux shell runner tagged `android-kvm`. Provide KVM access, the Android tools and image above, JDK, Python, curl, and tar. |
| `ui-ios` | Isolated macOS shell runner tagged `macos-ios`. Provide the iOS tools above, JDK, Python, ImageMagick, and FFmpeg. |

Use disposable workers without signing secrets, personal files, or deployment credentials.
Each mobile job needs exclusive use of its test device. A job stays pending if GitLab
cannot find a runner with the required tag. Registering these runners is separate from
the repository configuration. Test reports are available as GitLab artifacts for seven days.
