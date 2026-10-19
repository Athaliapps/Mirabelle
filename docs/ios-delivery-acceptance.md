# iPhone implementation and acceptance — 19 October 2026

Status: implementation prepared locally; **not ready for TestFlight distribution or merge**.
Hosted end-to-end login, physical-device acceptance and explicit user visual approval remain required.

## Provenance and artifacts

| Field | Value |
| --- | --- |
| OSS baseline | `86678533759f4c45bc21fa10861adad11d1a92ac` (remote `gitlab/main` verified at start) |
| OSS branch | `feat/ios-testflight`: core `51721bc`, compact-layout/presentation fix `0d8fb25`, supported compiler `d92bdfc`, Webpack fix `d4bd198`; evidence commit in branch log |
| Cloud baseline | `53778e06626231aceb6b0e034fce2658b91c49b6` (remote `origin/main` verified at start) |
| Cloud implementation | `7ee2c8f`, additive iOS registrations + regression/runbook; not deployed |
| OSS worktree | `../Mirabelle-OSS-ios-testflight` |
| Cloud worktree | `../Mirabelle-Cloud-ios-testflight` |
| Toolchain | macOS 26.6.2; Xcode 26.4.1 (17E202); iOS SDK/runtime 26.4; OpenJDK 25.0.2; Gradle 9.5.0 |
| Kotlin / Compose | 2.4.21 / 1.11.1-SNAPSHOT+release-1-11; Compose libraries unchanged |
| Version / build | 0.2 / 1, iOS 18.2 minimum, iPhone only, light appearance |
| Proposed bundle IDs | `com.mirabelle.app.ios.staging`, `com.mirabelle.app.ios.production` (Apple ownership unverified) |
| Simulator coverage | iPhone 17 Pro and dedicated iPhone SE (3rd generation), iOS 26.4 |
| Device/signing | No physical iPhone found; Xcode currently lists only Personal Team; 0 valid signing identities |
| Release artifact | `build/ios-archives/Mirabelle-production-0.2-1.xcarchive` — **unsigned**, not uploadable |
| Symbols | Matching `Mirabelle.app.dSYM` in that archive; executable/dSYM UUID recorded in evidence |
| Evidence | Ignored `outputs/ios-testflight/`, including screenshots, logs, bundle JSON, Files export/re-export |
| Publication | No merge, push, backend deployment, TestFlight upload, tester group or invitation |

Both primary checkouts' unrelated staged/unstaged/untracked recipe/photo/video work was preserved.
Accepted photo/bottle scans from main are included; unfinished video import branches are excluded.
Both temporary worktrees are retained because implementation/acceptance is unfinished and unmerged.

## Implemented behavior

- Static ComposeApp framework, shared Xcode scheme, deterministic configuration/auth/Koin startup,
  SwiftUI callback delivery and a recoverable startup error screen.
- Separate staging/production public configuration, exact callbacks, typed ATS flags and failing build
  preflight for mixed environments/local hosted endpoints. Settings exposes native version/build/env.
- Shared HostedSession + KtorHostedOAuthApi with retained ASWebAuthenticationSession, Security random,
  CryptoKit PKCE, atomic checked device-only Keychain persistence and serialized refresh. Cancellation
  and logout storage failures remain recoverable. Self-hosted credential migration is preserved.
- Darwin API/OAuth redirects disabled; native URLCache/cookies and private Coil caches disabled;
  authenticated images use the renewing origin-scoped shared client.
- Scene-aware PHPicker/camera presentation, permission/unavailable/error handling, background image
  processing with orientation normalization, HEIC support, 2560-pixel edge and 12 MiB upload bound.
- Native Files import/export, coordinated/security-scoped bounded reads, ZIP signature check,
  protected temporary exports and cleanup, retaining existing server validation and restore confirmation.
- Reference-counted cooking idle timer restoration, native privacy manifest/localized camera strings,
  French recipe metadata correction, TestFlight/build/update metadata and tester documentation.

## Automated verification

The full repository gate passed with Kotlin 2.4.21 after the compact-layout/presentation fix: formatting, brand export,
all listed JVM/native suites, Android assembly and Wasm compilation. Evidence is in `oss-final-gate.log`. Results by suite:

| Suite | Passing tests |
| --- | ---: |
| Brand JVM | 4 |
| Shared JVM | 39 |
| Server | 116 |
| Shared iOS simulator ARM64 | 24 |
| Compose iOS simulator ARM64 | 26 |
| Compose Wasm / Chrome Headless | 26 |
| Shared Wasm / Chrome Headless | 18 |
| Xcode configuration guard (Python) | 4 |
| Cloud control-plane | 203 (3 additional optional live-provider skips) |

The six new native auth tests cover iOS callback restart/single use, invalid/expired/duplicate/cancelled
callbacks, first and final persistence failure, failed local logout, concurrent refresh and environment
isolation. They use a fake storage/API boundary; actual Security fault injection and network rotation on
a physical iPhone remain pending. The 26 Compose native tests cover shared UI/controller logic, not an
exhaustive device UI suite. The browser suites run real Chrome Headless after pinning Webpack 5.111.0
to fix the reproduced `import.meta` parser failure in Kotlin's default 5.108.1. Brand browser testing is
skipped because that target has no tests; its four JVM tests pass. The optimized production Webpack
bundle also passes with 5.111.0 (four dependency/bundle-size warnings remain). Logs are
`wasm-compose-tests.log` and `web-production-and-tests.log`. Android and Wasm compilation remain
in the gate.

Xcode simulator and optimized device Release linking/archiving passed. The bundle inspector verifies
production HTTPS origin/callback, version/build policy, Boolean transport settings, iPhone family,
minimum OS, fonts, three localized resource bundles, icon assets and privacy declarations. The dSYM
UUID matches the executable. This is not App Store Connect signing/validation or symbolicated crash proof.
The privacy symbol audit observes UserDefaults and stat/fstat/lstat imports; the manifest declares
app-owned defaults (`CA92.1`) and app-container file access (`C617.1`). Final Organizer/privacy and
export-compliance validation remain release gates. Existing Skiko/Coil version and snapshot warnings
remain unchanged. Kotlin was upgraded to match the published Xcode/Gradle/AGP compatibility ranges;
see the compiler qualification notes in the runbook.

## Actual simulator checks

- Normal simulator ad hoc signing permits Keychain reads. Disabling simulator signing initially caused
  `-34018`; this was corrected, not bypassed with an in-memory auth store.
- Staging login presents Apple's auth session. The live site returns `invalid_oauth_client`, confirming
  missing deployed registration. Closing the browser returns to a usable sign-in screen. No hosted
  code/token exchange, renewal, restart persistence or A/B isolation is claimed.
- Explicit local-development app uses an isolated Kotlin server at loopback port 18091 and synthetic
  recipes. Selected a default simulator photo through PHPicker; preview, edit, save/upload, reopen and
  remote-image display passed. Edited recipe persisted in the local API with its uploaded image.
- Added recipe ingredients to shopping; entered cooking, advanced to a parsed 30-minute timer and
  returned to detail. Native idle-timer restoration, background timer accuracy and interruptions have
  not been measured on a physical phone.
- Software keyboard appeared during name editing; the entered value survived save. Navigation, primary
  compact and larger layouts, English/French rendering and accessible control names were inspected.
  Automated scroll/drag operations did not advance the page and later returned `noWindowsAvailable`,
  while accessibility clicks and native screenshot capture still worked. These input-automation errors
  prevented confirmation; direct device testing is required. Complete touch scrolling, lower
  form/Settings reachability, large text and VoiceOver remain unverified and must not be called a pass.
- Camera permission denial was exercised on the compact simulator. The corrected native presenter
  displays a French recovery alert and preserves the draft. Actual camera capture and restricted access
  on physical hardware remain pending.
- Staging and production-configured Debug apps install side by side with distinct labels/bundle IDs.
  Both packaged configurations pass verification; this is not signed production-device distribution.
- The compact French editor exposed clipped Save/photo controls. The shared header now wraps actions,
  and compact recipe/wine photo actions wrap below the image. Full Save text and the camera-denial
  alert were verified in the updated simulator.
- Files export opened UIDocumentPicker, saved `mirabelle-archive.zip` under On My iPhone and returned
  to Settings. The saved ZIP is valid and contains both recipes, shopping/cooking state and media.
- Restored that exact Files-exported ZIP through the API into a second empty disposable Docker runtime,
  then re-exported: all 10 data JSON/JSON-LD documents are equal, the same media entry is present and its
  dimensions remain 1600×1200. Server WebP re-encoding changes media bytes. This proves export portability;
  it does not claim an iOS document-import UI/confirmation flow or iCloud Drive acceptance.

## Remaining gates and required access

1. Make the paid Developer Program team available in Xcode, confirm proposed App ID ownership and
   signing, connect/unlock/trust an iPhone and complete the device/oldest-OS checks. Xcode currently
   exposes only Personal Team. Do not send private keys/passwords/recovery codes through chat.
2. Sign in to the established Fly account. The CLI is unauthenticated; an existing local credential
   also failed the read-only staging-access check. Deploy the additive registration following Cloud's
   runbook without replacing the live image or unrelated configuration. Verify Android continuation.
3. Complete real iPhone hosted login, verification/admission/entitlement, renewal, outages, cold/warm
   callbacks, account management/logout, private images and A/B isolation; test camera/denial, large/HEIC/
   iCloud reads, Files import/cancel/corrupt/oversized data, touch/keyboard scrolling and accessibility.
4. Show final actual screenshots and receive explicit visual approval. No previous approval covers this
   iOS change. Obtain applicable merge approval only when required checks/acceptance are ready.
5. Supply feedback/review contacts and a dedicated entitled reviewer account, verify privacy/support
   links and account deletion/payment/login review behavior, then validate/upload a signed build and
   install through owner TestFlight, including cellular and an in-place update.
6. Submit external review and record its result. Prepare a concrete named tester list; send invitations
   only after separate explicit authorization. No expiration date exists until a build is uploaded.

See [the runbook](ios-release-plan.md), [metadata draft](ios-testflight-metadata.md) and
[tester guide](ios-tester-guide.md). Keep this record honest about implementation versus actual tests.

Public-metadata HTTP probes returned 403 from the automated environment. A subsequent real-browser
check confirmed that `https://mirabelle.cafe/privacy` displays an unpublished-page notice and its footer
lists `contact@mirabelle.cafe`. A published, accurate privacy policy is an external-beta release gate.
No public-page change occurred.

Final local Docker verification with Kotlin 2.4.21 and Webpack 5.111.0 (`d4bd198`) passed. Image ID:
`sha256:b216ccd1f26ffb14aa6a59597946623f86d536f583d8d6f80d2e9b95fad677fa`.
The isolated container reports `/health` OK and `/ready` ready at version 0.2; AI is intentionally
unconfigured in this disposable runtime and reports a warning. No production/provider call is implied.
The smoke container was stopped/removed after retaining logs; its data was disposable.

The disposable local preview server on port 18091 was stopped after verification. Its SQLite/image
fixtures and Files exports remain under ignored `outputs/ios-testflight/` for continued acceptance.

The Kotlin 2.4.21 optimized archive's ARM64 executable/dSYM UUID is
`1E8F0100-EF8B-3E27-8FEF-FA95A7D593E4`; its SHA-256 and Docker identity are recorded in
`outputs/ios-testflight/release-build.json`. The prior 2.3.21 archive is preserved as
`Mirabelle-production-0.2-1-kotlin-2.3.21.xcarchive`. Screenshot provenance/checksums are in
`screenshots.json`: the compact UI review captures are from `0d8fb25`; following compiler/build-tool
changes do not alter that UI source. A final 2.4.21 visual launch check was interrupted by a locked Mac;
no physical runtime pass is inferred from linking or installation.
