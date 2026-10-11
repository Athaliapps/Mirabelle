# Android implementation plan

Updated: 2026-10-11. Status: signed candidates available; device acceptance remains open.

Current delivery: Android hosted authentication/session code and the matching Cloud OAuth changes
are implemented on `codex/android-hosted-release` in both repositories. Staging backend and gateway
are deployed; the user signed in on the API 32 emulator and existing recipes/private images loaded.
No merge, production deployment, or tester distribution has occurred. The first private release key
is stored outside Git.

Remaining release gates: complete the device journeys (including a second hosted account),
physical-device validation, off-device signing-key backup, and production promotion. Staging runs schema 3; the
pre-upgrade database dump was restored and upgraded successfully in an isolated local database.
Neon staging history retention was verified as six hours before deployment.

Goal: let an invited Mirabelle user install the Android app, sign in to their hosted
account, use their existing data, and stay signed in reliably.

The native Compose screens and Android pickers remain in use. Emulator testing found and fixed
missing Compose resources in the APK; assembly now checks that string resources are packaged.
A successful build alone does not establish hosted journey acceptance.

Execute the batches in order. Update this file with completed checkboxes and concise
validation results as work lands; keep only the current state and remaining work.
Offline synchronization and new product features are outside this plan.

## Batch 1 — Hosted connection and login

**Outcome:** an invited user can sign in through the browser and access their own
Mirabelle tenant from Android.

- [x] Add explicit development, staging, and production connection configuration,
      retaining self-hosted support and the distinct `ApiBaseUrl` type.
- [x] Separate the identity/portal origin from the tenant API origin. Resolve the
      tenant through the authenticated contract and prevent credentials from being
      sent to an unrelated origin.
- [x] Require HTTPS for hosted release builds and prevent development defaults from
      entering production artifacts. Keep local cleartext access debug-only.
- [x] Verify the Cloud public OAuth contract, including exact endpoint URLs, client
      registration, redirect URI, token responses, tenant resolution, and errors.
      Contract and profile entries are integration-tested. Staging registration, browser callback,
      invited native sign-in, and the public revocation endpoint are verified.
- [x] Implement authorization-code sign-in with S256 PKCE in the system browser,
      Android callback handling, state validation, and one-time code exchange.
      Handle cold starts, duplicate callbacks, cancellation, and expired attempts.
- [x] Connect successful sign-in to encrypted credential persistence and tenant API
      access. Keep self-hosted Basic/native OIDC behavior working.
- [x] Show actionable states for unverified email, activation pending, and rejected
      sign-in. Do not embed a client secret or copy proprietary Cloud backend code
      into OSS; share only the required public protocol contract.
- [x] Add focused tests for callback validation, PKCE exchange, cancellation, and
      configuration selection; update the authentication documentation.

**Acceptance:** a fresh staging install can sign in with an invited account and load
that account's data. Invalid state and replayed callbacks fail safely. A second
account cannot access the first account's tenant. A production-configured build
selects the correct HTTPS services without developer settings.

**Starting points:**

- `shared/src/androidMain/kotlin/com/mirabelle/shared/di/Platform.kt`
- `shared/src/commonMain/kotlin/com/mirabelle/shared/repository/AuthRepository.kt`
- `composeApp/src/commonMain/kotlin/com/mirabelle/app/ui/auth/LoginScreen.kt`
- `composeApp/src/commonMain/kotlin/com/mirabelle/app/ui/auth/AuthSessionViewModel.kt`
- `androidApp/src/main/AndroidManifest.xml`

Cloud dependencies belong in the Cloud repo. Verify its native OAuth service and
identity routes; the existing OSS `/auth/native/*` flow is a separate integration.

## Batch 2 — Session reliability and device fixes

**Depends on:** Batch 1 and a working staging account.

**Outcome:** sessions survive normal app use, and the core journeys work on a real
Android device.

- [x] Extend the existing Android Keystore-backed credential store for access and
      refresh tokens, expiry, and account/environment identity. Migrate existing
      credentials safely and keep tokens out of logs and device backups.
- [x] Coordinate refresh so concurrent requests share one renewal. Persist rotated
      credentials atomically and handle process interruption without restoring old
      tokens. Confirm the server's rotation/reuse behavior before implementation.
- [x] Distinguish revoked/expired sessions from temporary network or service errors.
      Preserve valid credentials during outages and avoid refresh/retry loops.
- [x] Implement logout using the supported Cloud revocation contract and always
      clear local credentials and account-specific UI state. Define and test the
      offline logout case; verify that a revoked session cannot be refreshed. Emulator logout
      returned to sign-in and server metadata confirmed zero active tokens in that session family.
      Reauthentication also attempts to revoke the superseded session after saving the new one.
- [x] Add clear activation-pending, suspended-account, unavailable-service, and
      connection-failure states. Preserve form input on recoverable errors and do
      not automatically replay writes without an explicit safe retry contract.
- [x] Make account management open the correct hosted portal. Define whether browser
      reauthentication is needed; never put access or refresh tokens in portal URLs.
- [x] Test callback validation, expiry, concurrent refresh, rotation, process restart,
      revocation, environment separation, and logout in shared JVM tests. HTTP tests verify
      token contracts, credential origin scoping, and no write replay.
- [x] Complete hosted Android update/process-restart tests with a real invited staging session.
      The signed update preserved the account and recipes. Read-only identity readiness probes
      handle sleeping backends without replaying token requests. Live database metadata confirmed refresh
      rotation after the sleeping control plane woke; the old token was retired and one remained active.
      A failed earlier renewal preserved the recipe form, and browser reauthentication allowed saving it.
- [ ] Run the staging journey on an emulator and a physical device: recipe creation
      and editing, images, cellar, dinners, shopping, cooking, and archive export/import.
      Use disposable test data and follow the data-lifecycle rules for import tests.
      API 32 emulator: hosted recipe creation/detail/cooking, shopping addition, existing cellar,
      dinner data, private image loading, keyboard dismissal, and form scrolling passed.
      Image selection/upload/editing and archive export/replace-restore/re-export passed against
      a disposable self-hosted server with a fresh database. The restored recipe and image rendered
      correctly; Basic authentication remained configured. No hosted data was replaced.
- [x] Implement Android archive import/export using system document pickers, with
      cancellation/error handling, a 100 MiB import limit, and temporary private export storage.
- [ ] Fix issues with keyboard/form scrolling, back navigation, permission denial,
      image/file pickers, accessibility, font scaling, and small/large screens.
      Dinner metadata badges and recipe actions now wrap at phone widths. Recipe actions remain
      visible at 360 dp with 130% text scaling, and the tablet sidebar layout renders correctly.
      Camera cancellation preserves the editor and existing image. Full accessibility,
      permission-denial, and physical-device checks remain open.
- [ ] Recheck tenant isolation and self-hosted sign-in after session changes; verify
      shared changes still compile for the other supported platforms.
      Self-hosted Basic sign-in and restart passed on the emulator. Origin/identity isolation
      tests and Android/Wasm/iOS compilation pass; a second live hosted account is still needed.

**Acceptance:** core journeys pass on both emulator and physical device. Restart
and token expiry preserve the session; outages do not force logout or duplicate
writes. Revocation returns the user to sign-in, and switching accounts exposes no
previous-account data. Record device/OS versions and unresolved release blockers.

**Starting points:** the auth files above,
`composeApp/src/androidMain/kotlin/com/mirabelle/app/auth/AuthCredentialStore.android.kt`,
and the existing Android image/archive picker implementations.

## Batch 3 — Signed release and distribution

**Depends on:** Batches 1–2 passing their acceptance checks.

**Outcome:** a small invited tester group can install, sign in, and upgrade without
losing access to their data.

- [x] Choose the initial distribution channel: private signed APK. The user authorized
      creation of the first release key; package identities are fixed per environment.
- [ ] Store an encrypted off-device backup of the new signing key and its credentials.
- [x] Configure external signing, increment versionCode to 2, and build signed staging and
      production candidates. The staging signature verifies with Android SDK apksigner.
      Signing material is outside Git.
- [x] Review launcher assets, app label, production URLs, HTTPS enforcement, backup
      settings, and logging. Confirm the shipped build contains no development
      endpoints, credentials, or debug-only behavior. Both candidates verify with apksigner,
      include Compose strings/fonts, disable cleartext/backup/debugging, and contain no emulator API URL.
- [x] Run the repository production verification gate from `AGENTS.md`, then build
      the signed release with `:androidApp:assembleRelease`. If Play is selected,
      also build and validate the signed app bundle required for that channel.
      Android/Wasm/server gate passed: 24 shared JVM, 77 server, 4 brand-token,
      10 iOS simulator, and 10 browser tests; iOS UI compilation and the final Docker build passed.
- [x] Verify clean installation and an in-place signed staging upgrade from versionCode 1
      to 2 on the Android API 32 emulator. Release flags exclude debugging; Compose assets load.
      Cold-start invalid callbacks show a sign-in error without authenticating.
- [ ] Repeat installation/upgrade on a physical device and verify hosted sign-in, token
      refresh, images, account management, logout, and server-data continuity.
- [x] Prepare concise installation/update instructions, the known-issues list, and
      a recovery procedure using a corrected build with a higher versionCode.
Play listing and declarations are deferred because the selected channel is a private APK.
- [ ] Distribute to the initial invited testers through the selected channel and
      resolve blocking feedback before expanding access.
- [x] Update the release checklist and this plan with the artifact version, current
      validation result, and any remaining blockers.

**Acceptance:** testers can install the signed artifact, complete hosted sign-in,
and upgrade successfully. The release passes automated checks and the physical-device
journey; no unresolved blocker remains for the selected distribution channel.

## Execution references

- [Agent guide and verification commands](../AGENTS.md)
- [Client security](client-security.md)
- [Release and signing checklist](release-checklist.md)
- [Data lifecycle and archive safety](data-lifecycle.md)

Resolve the exact OAuth client/callback registration in Batch 1 and distribution/key
ownership in Batch 3. Recheck code and service configuration at execution time;
staging Android registration is deployed; production registration is prepared but not deployed.
The release key exists, but distribution remains gated on the checks above.
