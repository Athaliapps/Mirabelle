# Private Android delivery — 15 October 2026

Status: private phone delivery accepted. Signed version 3 is installed; the existing key backup is confirmed.
This round covers local integration and a private APK, not remote publication, broader tester
access, or Play Store delivery.

## Build and provenance

- Version name `0.2`, version code `3`.
- APK source commit: `8fc551c9cc95ff8faff0c9939b892dfd97a22545`.
- Integrates OSS main `e6556e7` with hosted Android authentication, account management and archives.
- Preserves current image discovery and drinks features. Protected images use origin-scoped
  credentials; photo selection reads off the UI thread with a 12 MiB bound and recoverable errors.
- No API, package identity or database migration.
- Existing release certificate SHA-256:
  `5e6638ef5740b2519b90a737437832e3c77885dd9587c585cba15c84be1f945b`.
- Owner confirmed the existing key and recovery credentials are backed up off this Mac and readable.
  See [signing-key recovery](android-signing-recovery.md).

Artifacts are in `androidApp/build/outputs/private-release/` (ignored build output):

| File | SHA-256 |
| --- | --- |
| `mirabelle-production-0.2-3.apk` | `2f58967d7abd36a4c9f04e0aba04e44ec117985616169e9a5b74f5f5c3435638` |
| `mirabelle-staging-0.2-3.apk` | `e30051688d8c3ade33194e3d23c387702ad11b2fac573d2894837ac9dc9b0262` |

Both signatures match the existing certificate. APK inspection confirms version code 3, the
respective production/staging HTTPS origin and callback scheme, five font files and three string
resource bundles. Neither APK includes an emulator API URL. Cleartext traffic and Android backups
are disabled; neither manifest enables debugging. Staging remains a separate package.

## Automated verification

The repository production gate passed: Spotless, brand asset export, shared/server/brand tests,
Android debug assembly, shared UI metadata and Wasm compilation, plus the final Docker build.
Additional checks passed: signed production and staging assembly, iOS simulator shared tests,
iOS UI compilation and Wasm browser tests.

| Suite | Passing tests |
| --- | ---: |
| Brand JVM | 4 |
| Shared JVM | 30 |
| Server | 101 |
| Shared iOS simulator ARM64 | 10 |
| Compose Wasm browser | 11 |
| Total | 156 |

Docker image `mirabelle:android-delivery-verify` passed `/health`. A separate local runtime uses
an empty tmpfs database and synthetic credentials. Archive restore is confined to that runtime.
Its exported recipe, ingredient and domain JSON survived replace-restore and re-export unchanged.
The restored photo retained its dimensions and appearance; image re-encoding changes its bytes.

## Physical device

Pixel 8 Pro, Android 17, USB serial `47091FDJG001JU`:

- Installed the previous signed production version 2. Owner completed browser login and confirmed
  existing recipes were visible.
- Updated in place with signed production version 3. Process restart preserved the session, recipe
  list and private photos. Normal reads continued beyond the five-minute access-token lifetime.
- Opened populated cellar, drinks and dinners; shopping and cocktails rendered their empty states.
- Account management opened the production HTTPS account portal successfully.
- Gallery and camera cancellation returned to the unsaved editor. Keyboard scrolling reached lower
  fields, preserved entered text and allowed dismissal; cancelling discarded the unsaved draft.
- Back navigation returned to the launcher and reopening restored the signed-in recipe list.
- Signed staging version 3 installed alongside production. Owner signed into the new disposable
  account; it began with no recipes. Created `Android-delivery-B` with a selected test photo,
  ingredient and cooking step. Save, private-image display, cooking and shopping addition passed.
- At 130% font scale, recipe detail actions, ingredients and cooking text remained readable and
  reachable. Original scale `1.0` was restored. Navigation icons expose accessibility descriptions.
- The system archive document picker opens and cancellation returns safely to settings. Export
  through Android's Save picker produced a valid archive containing the test recipe, photo,
  shopping selection and cooking session. That archive restored successfully into the isolated
  local runtime. Hosted gallery/camera flows use system pickers and request no broad camera/storage permission.
- Staging archive selection displayed the explicit Merge/Replace dialog; cancelled without
  changing hosted data. Staging logout returned to sign-in and stayed signed out after restart.
- Brief Wi-Fi/mobile-data outage after a staging process restart showed a recoverable connection
  error, not logout. Both original connectivity settings were restored. Retry recovered the same
  recipe and private photo without browser sign-in.

## Staging and account isolation

The API 32 emulator's existing signed staging version 2 was updated in place to version 3 with its
recipes and private photo retained. Signed out both native and browser account A, then the owner
signed in as the newly provisioned account B through the emulator browser. The same installed app
showed only `Android-delivery-B` and its own photo. Account A's three recipe markers and previous
photo were absent. Android private-image memory and disk caches are disabled, and account changes
clear the keyed ViewModel store and navigation stack. Process restart retained account B only.

A verified disposable staging account was provisioned through the MFA-protected, audited operator
console. Bounded invitation-only admission was used; all staging environment values and the backend
image were compared with the original baseline after provisioning and match exactly. Signup,
operator mutation and tenant capacity gates are closed again.

Acceptance uncovered a Cloud gateway bug: pending accounts with a valid browser refresh session
could not reach `/account`. Companion Cloud commit `7e98a95` fixes that route while preserving tenant
API authentication. All 172 Cloud checks passed. The fix is deployed to the staging edge only and
merged into local Cloud main; no production gateway or backend deployment was performed.

## Completion and scope

The emulator self-hosted build selected the phone-exported archive with Android's document picker
and completed **Replace everything** against the isolated local runtime. The UI confirmed one recipe
restored. A subsequent export preserved all recipe, shopping, cooking, settings and domain JSON.
No production or hosted account was restored or reset.

The authorized local merge covers this Android integration and the Cloud companion fix
(`148ab4a`). No repository was pushed and no broader distribution took place.

These are targeted device acceptance checks, not exhaustive screen-reader or device-farm coverage.
The API 32 emulator experienced system stalls/ANR prompts, including Android services, during browser
work; tests were completed with software rendering, Vulkan disabled and a 720×1280 display. The
captured Mirabelle main thread was idle; no corresponding stall occurred on the physical phone.
Hosted system-picker flows request no broad camera/storage permission, so permission denial is
represented by cancelling picker access. Physical iOS testing is outside this Android delivery.

## Install and update

Use the production APK for `mirabelle.cafe`; the staging APK has its own application and session.
Over USB, with debugging authorized:

```sh
adb -s 47091FDJG001JU install -r androidApp/build/outputs/private-release/mirabelle-production-0.2-3.apk
```

Keep the app installed for updates. Install a newer APK signed by the same key over the existing
application; do not uninstall to update. For a corrected release, increase versionCode above the
installed version and retain the signing key. Server data must not be reset to repair a client.
