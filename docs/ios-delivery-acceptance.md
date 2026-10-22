# iPhone implementation and acceptance

## Current status — 22 October 2026

The owner reports that the first version is published to TestFlight and works. The owner authorized
committing both TestFlight worktrees and merging them into local `main`. The interface and centered
icon were approved on 19 October 2026. This report does not close each detailed test case below;
checks without recorded results remain open.

## Local account-switch fix — 22 October 2026

The owner reported that app sign-in selected the test account while Safari in the same simulator
showed the owner account. This was reproduced on iPhone 17 Pro, iOS 26.4: app logout was followed by
sign-in and an immediate return to the test recipe list. Safari opened through Manage account showed
the owner account. No account records were changed.

The owner approved a local fix. iOS authorization now requests an ephemeral browser session. Each
new sign-in must show a login form without the old browser login. The app still stores its own session
in Keychain. This change does not clear Safari data or change the server login flow.

The production-configured Debug simulator build passed. Packaged production settings, the four Xcode
configuration tests and `git diff --check` passed. The updated app was installed and opened on the
same simulator; the existing app session was retained. The owner then replied “done” to the request
to log out, check the empty login form and sign in with the intended account. This is recorded as an
owner-reported manual pass. The agent observed authenticated recipes, then terminated and reopened
the app. Recipes returned without a sign-in screen or a visible server error. Credentials and account
identifiers were not read. An image search screen opened during an earlier scroll attempt and was
closed with zero searches and zero saves.

No new automated test was added for the Apple browser option. The regression check uses the actual
simulator sign-in window. The owner approved the correction and requested a commit, merge and push
to `main` on 22 October 2026. This correction is not in the uploaded TestFlight 0.2 (1) build; a new
TestFlight build requires a separate upload.

## Earlier acceptance record — 19 October 2026

Status: implementation prepared locally; **not ready for TestFlight distribution or merge**.
Basic native staging login, cold-session restoration and remote Apple validation now pass. Full
lifecycle/isolation and physical-device evidence remain required. The owner reports production reviewer
sign-in/sample-data and disposable-recipe acceptance passed. App-level metadata and factual review notes
are Saved; the public FR/EN privacy URL is available. Owner-authorized group creation and external
beta-review submission are complete: **Waiting for Review**, with zero testers.
The owner explicitly approved
the shown iPhone interface, compact French editor and subsequent centered icon on 19 October 2026.

## Provenance and artifacts

| Field | Value |
| --- | --- |
| OSS baseline | `86678533759f4c45bc21fa10861adad11d1a92ac` (remote `gitlab/main` verified at start) |
| OSS branch | `feat/ios-testflight`: core `51721bc`, compact-layout/presentation fix `0d8fb25`, supported compiler `d92bdfc`, Webpack fix `d4bd198`; evidence commit in branch log |
| Cloud baseline | `53778e06626231aceb6b0e034fce2658b91c49b6` (remote `origin/main` verified at start) |
| Cloud implementation | `7ee2c8f`, additive iOS registrations + regression/runbook; staging and production env-only registrations applied and verified |
| OSS worktree | `../Mirabelle-OSS-ios-testflight` |
| Cloud worktree | `../Mirabelle-Cloud-ios-testflight` |
| Toolchain | macOS 26.6.2; Xcode 26.4.1 (17E202); iOS SDK/runtime 26.4; OpenJDK 25.0.2; Gradle 9.5.0 |
| Kotlin / Compose | 2.4.21 / 1.11.1-SNAPSHOT+release-1-11; Compose libraries unchanged |
| Version / build | 0.2 / 1, iOS 18.2 minimum, iPhone only, light appearance |
| Bundle IDs | Production `com.mirabelle.app.ios.production` verified by App Store profile; staging `com.mirabelle.app.ios.staging` distribution ownership remains unverified |
| Visual approval | Interface/editor and centered icon explicitly approved 19 October 2026 |
| Simulator coverage | iPhone 17 Pro and dedicated iPhone SE (3rd generation), iOS 26.4 |
| Device/signing | Owner has no iPhone; paid individual team `B427GDRS3F` verified after Xcode restart; Development and Distribution identities validate |
| Release artifacts | Centered archive `-centered-icon-final`, signed IPA `-centered-icon`; local verification, visual approval, Apple validation and authorized TestFlight upload/processing pass |
| Symbols | Matching `Mirabelle.app.dSYM` in that archive; executable/dSYM UUID recorded in evidence |
| Evidence | Ignored `outputs/ios-testflight/`, including screenshots, logs, bundle JSON, Files export/re-export |
| Publication | Staging/production OAuth env-only updates applied; TestFlight 0.2 (1) submitted for external beta review: Waiting for Review. Empty Internal QA/Friends Beta groups created; no merge, push, public link, tester distribution or invitation |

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
- Before registration, staging returned `invalid_oauth_client`; cancellation returned to a usable
  screen. After owner Fly login and the additive staging registration, the native auth session visibly
  reaches the real staging login form. Native account sign-in/code exchange now passes, and a cold relaunch restores the session and
  authenticated recipe list. Real token-expiry renewal, device restart and A/B isolation remain pending.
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

1. Paid team access and local signing are resolved: team `B427GDRS3F`, production App Store profile and
   distribution-signed IPA verified. The staging App ID is still unverified. The owner has no iPhone;
   device/oldest-OS checks will use an explicitly authorized external TestFlight pilot, following signed
   packaging, simulator/hosted acceptance and beta review. Do not require the owner to acquire a phone.
   Do not send private keys/passwords/recovery codes through chat.
2. Fly access and both registrations are resolved, with Android continuation verified. Keep the
   running images and unrelated settings; the saved Fly release config already has unrelated stale
   values, so follow Cloud's live-preserving runbook instead of redeploying that stale config.
3. Complete real iPhone hosted login, verification/admission/entitlement, renewal, outages, cold/warm
   callbacks, account management/logout, private images and A/B isolation; test camera/denial, large/HEIC/
   iCloud reads, Files import/cancel/corrupt/oversized data, touch/keyboard scrolling and accessibility.
4. Visual approval of the shown iPhone interface and centered icon is received. Obtain fresh approval
   for any further UI change and applicable merge approval only when checks/acceptance are ready.
5. App-level review contact/account fields are Saved and the public FR/EN privacy URL is verified.
   Production reviewer access/sample data and disposable-recipe checks passed by owner report; factual
   review notes are saved. Account deletion/payment/login review behavior remains unverified.
   Owner-authorized upload and external beta-review submission are complete: 0.2 (1) is Waiting for
   Review. Await Apple approval, then install through the authorized named pilot, including cellular
   and an in-place update.
6. External beta review is submitted with explicit authorization; Apple approval remains pending.
   Prepare a concrete named tester list; send invitations only after separate explicit authorization. Apple
   currently displays “Expires in 90 days” for the build uploaded 19 October 2026 at 22:53 Europe/Paris;
   an exact expiration timestamp was not exposed in the inspected view.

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
changes do not alter that UI source. After the owner unlocked the Mac, the final 2.4.21 simulator build
was visibly inspected at its usable sign-in screen. The capture is
`screenshots/staging-login-kotlin-2.4.21.png`; no physical or hosted-login pass is inferred from startup.

Signing update after Xcode restart: the paid Nathan Lecoanet individual team is visible with certificate/
profile access. The ignored `iosApp/Configuration/Local.xcconfig` sets its verified Team ID. Release
build settings resolve to that team and the production bundle. `xcodebuild -exportArchive` using
`method=app-store-connect`, `destination=export` and automatic signing produced a local distribution
IPA from the preserved archive. Both signing identities validate after export; the previous empty
identity result is historical. No certificate was revoked, no trust override or private-key export used.

Signed IPA verification passes deep/strict code-signature verification, production bundle checks and
App Store profile/entitlement matching. `get-task-allow` is false and the profile has no device list.
Executable/dSYM UUID remains `1E8F0100-EF8B-3E27-8FEF-FA95A7D593E4`. Evidence is in
`outputs/ios-testflight/signed-export.json`; IPA SHA-256 is
`ea5b4e4e53e56e700401efe84ba9eb9a16eb572b84d82cce5b387c91d347eb00`. This is local cryptographic/
packaging verification, not App Store Connect validation, processing, beta-review approval or an upload.

Live staging registration update: Machine `849912f2473618` keeps the exact running image content
`sha256:2399ba57ff1644d6232cbd1c1b6e2bf6ce2d855c65626b602e163d0b5cc8ca9a` and all unrelated settings.
Only the OAuth allowlist changed functionally (Fly canonicalized its image reference to the existing
architecture digest). Public health and Fly service health pass; internal readiness confirms database
reachable, schema current and worker running. Public /ready remains 404. Both iOS and Android requests
redirect to login; foreign callback and unknown client rejection pass. Protected evidence/rollback
snapshots are in Cloud's ignored `outputs/ios-testflight/live/`. Production was initially inspected read-only with Android only; the subsequent
additive registration is recorded below. The simulator is left at staging login for direct account entry; no credentials
are requested in chat, and no admission/entitlement gates or tester invitations were changed.

Native hosted acceptance update: after the owner signed in directly in the simulator, the iOS app
returned from ASWebAuthenticationSession, established a session and fetched staging recipes. A targeted
terminate/relaunch of the staging bundle returned directly to the authenticated list and fetched its
data again without login. Recipe detail also loads. The existing Restore drill pasta cover renders
white; without a known reference image this does not establish protected-photo correctness. No records
were edited. An attempted scroll opened the image-search screen instead; its counters showed zero
searches/saves and it was closed. Touch scrolling remains unverified due automation limitations.

The additive production callback is now applied on Machine `873327b02462e8`, preserving running image
`sha256:191f45e80b0f313a4542e627cedb8d20e1e116ba39cfc07cad006edc6f79b4b9` and every unrelated config
value. Production health/internal readiness and native iOS/Android/invalid-callback probes pass. Real
production-account login remains untested; no production user records or entitlements were changed.

The public privacy page was rechecked and still visibly says unpublished. The owner requested a private
draft for review; it is prepared in Cloud's `docs/ios-privacy-policy-draft.md`. Legal identity/contact,
retention, provider/transfer details and deletion behavior require factual approval before publication.
No public legal bundle or privacy answers were changed.

The owner explicitly approved sending Mirabelle 0.2 (1) to Apple for remote validation. The earlier
automatic approval rejection is resolved by that authorization. Organizer stops at “No Team Found in
Archive” because the retained archive itself is unsigned, although its exported IPA is signed. A fresh
manual-signing archive attempt rejected the Xcode-managed profile; no signed archive was produced.
The supported CLI validation route (`method=validation`, `destination=upload`, explicit team and
automatic signing) reached App Store Connect app lookup and failed with:
`IDEDistribution.DistributionAppRecordProviderError.missingApp(bundleId: "com.mirabelle.app.ios.production")`.
This proves the next blocker is the missing App Store Connect app record, not ownership of an iPhone.
Validation remains failed/incomplete. No release/TestFlight build upload, review submission or invitation
occurred. App Store Connect browser access is now available after direct owner sign-in. The account
contains no apps. Creation with iOS/French, the verified production bundle and SKU
`mirabelle-ios-production` was rejected because the name `Mirabelle` is already used. The owner then
chose **Mirabelle café**. That record was created successfully as Apple ID `6824657104`; App Information
confirms the exact production bundle, SKU and French locale. The installed display name remains
Mirabelle. The new default App Store version is 1.0; it has not been submitted and is separate from
the 0.2 (1) beta binary. Screenshot: `outputs/ios-testflight/screenshots/apple-app-record-created.jpg`.
Approved validation-only export was retried after record creation. Apple returned error **90717**:
the 1024-square app icon cannot contain transparency or an alpha channel. The source and compiled
catalog confirmed RGBA/nonopaque data with transparent corners. The iOS-only PNG was normalized to
RGB over existing brand terracotta `#C1613A`; all 1,002,354 fully opaque source pixels remain exactly
identical. The original PNG is backed up in ignored evidence. The packaged-bundle verifier now checks
the actual compiled 1024-square AppIcon's `Opaque` metadata; it fails on the rejected archive and
passes on the rebuilt staging simulator shell. That shell reused the previously verified Debug
framework while recompiling assets; no Kotlin/application behavior changed. After reinstall/launch,
the simulator showed sign-in, so this does not prove login-preserving TestFlight updates. The installed
Home Screen icon was captured/shown; the owner **requested changes**, and clarification of the desired
revision is pending. The corrected local Release archive passed and was exported as a signed IPA:
`build/ios-archives/Mirabelle-production-0.2-1-opaque-icon.xcarchive` and
`build/ios-export/production-0.2-1-opaque-icon/Mirabelle.ipa`. Strict signature, production bundle,
compiled icon opacity, App Store profile/entitlements and executable/dSYM UUID checks pass. The unsigned
executable is byte-identical to the original candidate; UUID remains
`1E8F0100-EF8B-3E27-8FEF-FA95A7D593E4`. New IPA SHA-256:
`bbf59c7ef1e4d37dfcc50bb20f87ee5c2c659b20278f8febbc6eb0a5aa0f9fa3`.
Remote revalidation of this corrected candidate is **held**, with no attempt made after the requested
icon changes. The original candidate is preserved. Local evidence:
`outputs/ios-testflight/signed-export-opaque-icon.json` and `icon-format-verification.json`.

Centered icon revision: the owner clarified that the fruit sat too low and asked to center it. A
built-in imagegen edit moved the composition upward/centrally while retaining the mascot style and
terracotta background; this is a generative revision, not the earlier pixel-exact format conversion.
The RGB output was resized to 1024 square and remains alpha-free. Source/prompt/backups are preserved
in ignored evidence. The actual installed staging Home Screen and a review crop were shown; approval
of this centered revision is pending. A cache-only Release attempt could not resolve `ComposeApp`;
the normal framework-generation/archive path then passed. New archive:
`build/ios-archives/Mirabelle-production-0.2-1-centered-icon-final.xcarchive`.
Signed local IPA: `build/ios-export/production-0.2-1-centered-icon/Mirabelle.ipa`, SHA-256
`87395275e1c651557f5b26486d2edeac0c10fd77238917a787036943fd07ff9d`.
Compiled opacity, production bundle/resources, strict signature and profile/entitlement checks pass;
the unsigned executable remains byte-identical to the original, with the same matching dSYM UUID.
Evidence: `centered-icon-verification.json`, `signed-export-centered-icon.json`,
`centered-icon-edit-prompt.txt`, `screenshots/centered-icon-installed-home.png` and
`screenshots/centered-icon-installed-detail.png` under `outputs/ios-testflight/`.
The owner then explicitly approved the centered icon. Validation-only export was retried using the
centered archive and the existing Apple-validation authorization. Final remote result follows. No
merge, push, release upload, review submission, group or invitation occurred.

Final Apple validation result for the approved centered-icon candidate: `xcodebuild -exportArchive`
with `method=validation` and `destination=upload` exited **0**, reporting **Validated iosApp** and
**EXPORT SUCCEEDED**. The original icon error 90717 is resolved. Sanitized command evidence is retained
as `outputs/ios-testflight/apple-validation-centered-icon.log`; the result JSON identifies version
0.2/build 1, team, exact archive and local signed IPA hash. This is validation only, separate from a
TestFlight release upload, processing, review or tester delivery. Owner-confirmed operator details
were added only to Cloud's private privacy draft. The owner also confirmed `contact@mirabelle.cafe`
is monitored and suitable for privacy requests and beta feedback. Retention, provider/transfer,
deletion/review and other factual/legal items remain unresolved before legal publication.

Authorized TestFlight upload: the owner explicitly approved uploading 0.2 (1) for Apple processing,
separately from beta review/distribution/invitations. `method=app-store-connect`, `destination=upload`,
`testFlightInternalTestingOnly=false`, version/build preservation and symbol upload were verified.
Xcode exited **0**, reporting **Upload succeeded**, **Uploaded iosApp** and **EXPORT SUCCEEDED**.
App Store Connect processing completed: version **0.2**, build **1**, **Ready to Submit**, build ID
`97c76fef-7292-474f-be24-6baa52e1d3fd`. Build Metadata confirms Binary State **Validated**, production
bundle/team, iPhone, minimum iOS 18.2, English/French, Includes Symbols **Yes** and the packaged
non-exempt-encryption value **No**. No new encryption questionnaire was submitted. Apple displays
41.4 MB compressed and upload time 19 October 2026 at 22:53 Europe/Paris. The build has **0 groups and
0 individual testers**. French What to Test text was saved; no group, beta review or invitation was
created. Evidence: `testflight-upload-result.json`, `testflight-upload.log`,
`testflight-what-to-test-fr.txt`, `screenshots/testflight-0.2-1-ready-to-submit.jpg` and
`screenshots/testflight-0.2-1-instructions-saved.jpg` in ignored `outputs/ios-testflight/`.

Additional staging acceptance on the centered-icon shell: browser sign-in reused its existing web
session and returned to authenticated recipes. A targeted terminate/relaunch restored that session
and list again. The new recipe form accepted a disposable test name and showed required-field errors
for missing minutes/servings/ingredients. Automation could not reliably enter numeric fields or
perform touch scrolling; keyboard focus brought lower fields into view, but full CRUD is not passed.
The unsaved form was cancelled and the original recipe list returned; no test recipe was saved and
no existing record was edited. Real expiry/refresh, device restart, A/B isolation and device workflows
remain pending. Screenshot: `screenshots/staging-centered-icon-after-relaunch.png`.

App-level beta Test Information is prepared but unsaved: French description, confirmed feedback
mailbox, operator review name/email and “Sign-in required”. The owner was asked to enter the review
phone and dedicated active production reviewer credentials directly into App Store Connect. The
form remains open; no credentials are requested in chat, read into evidence or placed in Git. The
privacy URL is still blank because its public page remains unpublished. This does not undo the
separately saved build-level What to Test. Form screenshot before credential entry:
`screenshots/testflight-review-fields-prepared.jpg`.

Owner completion update: the owner saved the app-level review information directly. The UI now shows
**Saved**; sign-in is required, phone/username/password fields are populated and form-valid. Checks
returned only booleans, without reading or retaining entered values. The saved privacy URL matches
`https://mirabelle.cafe/privacy`. A fresh browser check now finds an actual FR/EN policy with version
and effective date **2026-10-19**. Its publication occurred outside this task; the local iOS draft
remains distinct and must not overwrite the active legal bundle. Public availability is verified,
not a legal approval of every claim. Native production reviewer-account access/sample data remains
to verify before beta review. No beta review or invitations were submitted.
Sanitized evidence:
`outputs/ios-testflight/apple-validation-result.json`.


Production reviewer acceptance update: the owner replied “done” to the explicit request to sign in
with the dedicated production reviewer account, verify sample data, and create/reopen/delete a new
disposable recipe with 5 minutes, 2 servings and one ingredient. Those checks are recorded as
**owner-reported manual passes**, not agent-observed CRUD. A subsequent native accessibility check
finds Recipes and no Sign in screen. Credentials were not copied from App Store Connect. This used
the current production-configured Debug simulator app; it does not establish TestFlight installation,
existing-recipe editing, physical-device acceptance, real expiry/refresh or A/B isolation.
Evidence: `production-reviewer-acceptance.json` in ignored `outputs/ios-testflight/`.

Factual beta Review Notes were saved in App Store Connect and exact text presence was verified, with
no credential values read. The notes state the completed owner/manual checks and remaining physical
pilot scope. Apple documentation and the current sidebar confirm that an internal group must exist
before an external group can be created. The proposed empty Internal QA group (automatic distribution
off) was blocked by automatic approval review because persistent group configuration lacked explicit
authorization. The dialog was cancelled. No groups, testers, public links or review submissions were
created. Request combined authorization for empty Internal QA/Friends Beta setup and Apple external
beta review of 0.2 (1), using the already saved review contact/account information; keep invitations and
automatic distribution off. Both feature worktrees remain unmerged and retained for ongoing work.


Authorized external beta-review submission: the owner explicitly approved empty Internal QA/Friends
Beta setup with automatic distribution off and submission of 0.2 (1) using the saved review notes,
contact details and reviewer credentials. This resolved the prior automatic approval review block.
Internal QA (`60764bd6-feff-4cd5-91a6-4dab2adb2a1f`) was created with automatic distribution unchecked,
zero testers and zero builds. Friends Beta (`0c2fd378-46b4-4aaf-a64f-5343a635590e`) was created empty.
The exact processed build was selected; “Automatically notify testers” was unchecked, then “Submit for
Review” was pressed. App Store Connect confirms **Waiting for Review**, External Group **0 Testers ·
1 Build**. No legal agreement prompt appeared. No friend invitations, individual testers, public link,
App Store release, source merge or push occurred. Apple approval and physical pilot remain pending.
Evidence: `testflight-beta-review-result.json` and `screenshots/testflight-0.2-1-waiting-for-review.jpg`.
