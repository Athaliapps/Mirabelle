# iPhone beta and TestFlight delivery

On 22 October 2026, the owner reported that the first version is published to TestFlight and works,
and authorized committing and merging both TestFlight worktrees into local `main`. The dated steps
below retain the earlier build and validation history. See the acceptance record for open checks.

The iOS host reuses the Compose application and shared `HostedSession`. This is an iPhone-first
beta (iOS 18.2 minimum, light appearance). Native iPad support is disabled pending its own acceptance.
Implementation and automated checks do not establish physical-device or hosted-login acceptance.
See [the execution record](ios-delivery-acceptance.md) for actual results and remaining dependencies.

## Environments and signing

`iosApp/Configuration/Config.xcconfig` contains public values. Debug selects staging; Release selects
production. The proposed permanent identifiers must be checked in the owner's Apple Developer account
before registration. No team ownership has been inferred from an Android package ID.

| Environment | Bundle ID / callback scheme | OAuth client | API and identity origin |
| --- | --- | --- | --- |
| Staging | `com.mirabelle.app.ios.staging` | `mirabelle-ios-staging` | `https://staging.mirabelle.cafe` |
| Production | `com.mirabelle.app.ios.production` | `mirabelle-ios-production` | `https://mirabelle.cafe` |

Both callbacks end with `://oauth/callback`. Each app has a separate sandbox and Keychain service
`<bundle-id>.hosted-auth`; neither shares a Keychain access group. Cloud must add the exact registration
while preserving Android's client. There is no client secret, provider credential or tenant identifier
in the app configuration. The gateway selects the tenant from its verified token.

Copy `Local.xcconfig.example` to ignored `Local.xcconfig`, set the verified `TEAM_ID`, and increment
`CURRENT_PROJECT_VERSION` for every upload. Marketing version follows `mirabelle.version` in
`gradle.properties` (currently `0.2`). Settings displays version, build and environment. Reconcile the
marketing version whenever the shared release version changes. Do not commit signing files or keys.

Development requires an explicit endpoint and Debug build, as shown in the example. On a physical
phone, use a reachable LAN host; `localhost` points to the phone. Local networking is a numeric
preprocessor setting (0 for hosted, 1 only for development). The packaged ATS value is a Boolean.
The Xcode preflight rejects mixed origins, callback/client IDs, bundle identity and local-network
exceptions for hosted builds. There is no environment selector in the product UI.

## Build and native verification

Install Xcode with its iOS simulator/runtime and a JDK supported by the checked-in Gradle wrapper.
The shell phase honors `JAVA_HOME`; set it before launching Xcode from a terminal, or install a JDK
that `/usr/libexec/java_home -v 21+` can discover. `local.properties` may specify the Android SDK path
needed during multiplatform configuration. All dependency versions remain in the version catalog.

```sh
python3 iosApp/scripts/test_configuration.py
./gradlew spotlessApply :shared:iosSimulatorArm64Test :composeApp:compileKotlinIosArm64 --no-daemon
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination 'platform=iOS Simulator,name=iPhone 17 Pro' -derivedDataPath build/ios-derived build
```

Use normal simulator ad hoc signing. `CODE_SIGNING_ALLOWED=NO` prevents Keychain access and is
unsuitable for authentication acceptance. The static `ComposeApp` framework is generated and linked
by `embedAndSignAppleFrameworkForXcode`; Compose resources/fonts must also be in the app bundle.
No CocoaPods integration is needed. The checked-in shared scheme supports clean-checkout builds.
Koin, platform networking and hosted authentication initialize once before any Compose controller.
Scene/controller recreation does not restart DI. Startup storage/configuration failures show retry UI.

The owner has no iPhone. Owning or registering an iPhone is not required for App Store Connect/TestFlight
distribution. First complete signed packaging, hosted simulator acceptance and review-ready metadata;
then use a narrowly scoped external TestFlight pilot for the first physical-device checks. Obtain beta
review and explicit authorization for the named pilot recipient before inviting them. Keep camera,
cellular, lifecycle, accessibility and update acceptance pending until that tester provides evidence;
broader friends rollout follows successful pilot acceptance. Do not give friends developer roles.

If a loaned phone becomes available, select the owner's team in Xcode, connect/unlock/trust the phone,
enable Developer Mode if requested, select that device and Run. Verify the oldest supported phone/OS
and a larger model as tester coverage permits. Run the repository production gate and Docker health check in `AGENTS.md`.
The native shared tests exercise callback validation, single use, failed persistence and concurrent
refresh; they are not physical browser, camera, Keychain-failure-injection or lifecycle evidence.

### Qualified compiler combination

The iOS implementation moves Kotlin from 2.3.21 to 2.4.21 in the version catalog. The older baseline
built empirically but lay outside Kotlin's published ranges for this Mac's Xcode 26.4, Gradle 9.5 and
AGP 9.2.1. Kotlin 2.4.21 lists Xcode 26.4, Gradle through 9.7 and AGP through 9.3.1. See the
[Kotlin compatibility matrix](https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html).
The Compose/library versions remain unchanged. Qualification includes all client targets, JVM/native
regressions, Docker packaging and a new simulator/device archive; the acceptance record lists results.
The prior successful Kotlin 2.3.21 archive is retained separately rather than relabeled as the new build.

Kotlin's default Webpack 5.108.1 leaves an aliased `import.meta` in a classic Karma browser-test
bundle generated by kotlinx-io. Pin Webpack 5.111.0 through the Wasm root extension and version
catalog, which includes the upstream parser fix. This applies to browser bundles and tests, not native
runtime code. See [the Webpack release](https://github.com/webpack/webpack/releases/tag/v5.111.0)
and rerun browser tests and production bundling when changing this pin.

## Archive and owner TestFlight

After signing and actual interface approval:

```sh
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Release \
  -destination 'generic/platform=iOS' \
  -archivePath build/ios-archives/Mirabelle-production-0.2-BUILD.xcarchive archive
```

An archive built with `CODE_SIGNING_ALLOWED=NO` proves release linking/packaging only. It cannot be
installed through TestFlight. Use Xcode Organizer to validate and upload the signed archive. Choose
the App Store Connect distribution route that permits external testing; do not select TestFlight
Internal Only for a build intended for friends. Retain the archive, matching dSYMs, source commits,
version/build, environment and sanitized validation/upload output. Inspect the icon, resources,
packaged configuration, iPhone device family, entitlements and privacy report before uploading.

Current 0.2 (1) evidence: the unsigned archive was exported as a verified distribution-signed IPA.
Organizer validation stops at the archive's missing team metadata. After explicit owner approval for
remote validation, `xcodebuild -exportArchive` with `method=validation`, `destination=upload`, the
verified team and automatic signing reached App Store Connect lookup, then failed because no app
record exists for `com.mirabelle.app.ios.production`. Create/verify that record before retrying this
validation-only route. Keep `manageAppVersionAndBuildNumber=false` and retain the exact version/build
and matching symbols. `destination=upload` is required by Xcode for method `validation`; this does not
authorize changing the method to an actual App Store Connect release upload. No archive metadata was
patched to conceal the original unsigned provenance. The current iPhone screenshots are visually
approved; merge, release upload and invitations remain separate actions.

After the missing record was created as owner-selected **Mirabelle café** (`6824657104`), Apple
rejected the original icon with error 90717. The owner-approved centered opaque revision was rebuilt,
locally exported/signed and **passed remote Apple validation**: exit 0, `Validated iosApp`,
`EXPORT SUCCEEDED`. Current candidate archive ends in `-centered-icon-final.xcarchive`; local export
is `build/ios-export/production-0.2-1-centered-icon/Mirabelle.ipa`. Retain the earlier candidates as
historical evidence and use `signed-export-centered-icon.json` plus `apple-validation-result.json`
for the current artifact. No release build was uploaded or submitted for review by validation.

The owner subsequently approved the separate TestFlight upload. It succeeded with external-eligible
App Store Connect options (`testFlightInternalTestingOnly=false`), symbols included, and unchanged
version/build. Apple finished processing 0.2 (1) as **Ready to Submit**. Build ID:
`97c76fef-7292-474f-be24-6baa52e1d3fd`. French What to Test is saved; groups and individual testers
are both zero. This is not beta-review approval, distribution or a first-device install. Apple shows
an expiration of 90 days from the displayed upload; record the exact expiry when exposed. Retain
`testflight-upload-result.json` and the matching current artifact/symbols for the next build.

The host uses UserDefaults for the app's language and legacy credential migration; its privacy manifest
uses required reason `CA92.1` for app-owned defaults. The simulator binary also imports stat/fstat/lstat
through bundled resource/file handling; `C617.1` covers files in the app container. It declares no tracking. Dependency manifests
and any additional required-reason APIs must still be audited in the final archive. Account identity,
recipes and photos are processed by Mirabelle's server; this must be reflected in the privacy policy
and App Store Connect privacy answers. Do not equate no tracking with no collected user data.

Run `iosApp/scripts/verify_bundle.py` on the real archive/exported app. In addition to public config,
resources and privacy declarations, it reads the compiled catalog with macOS `assetutil` and requires
the 1024-square AppIcon to be opaque. Apple validation rejected the original RGBA/transparent-corner
asset with error 90717. The corrected iOS icon preserves the existing artwork over an opaque terracotta
background; preserve the original candidate separately and rebuild/re-sign before revalidation.
The encryption flag reflects standard OS networking, Keychain, Security and CryptoKit use for OAuth;
confirm the current export questionnaire against the final packaged dependencies before submission.

As checked on 19 October 2026, Apple requires Xcode 26/iOS 26 SDK or newer for uploads. The SDK does
not raise the deployment minimum automatically. Recheck [Apple's requirements](https://developer.apple.com/news/upcoming-requirements/)
at upload time. See [privacy manifests](https://developer.apple.com/documentation/bundleresources/adding-a-privacy-manifest-to-your-app-or-third-party-sdk).

Create/reuse the production App Store Connect record only after verifying the App ID. Complete account
agreements in the owner's account. An internal owner install is optional when the owner has no iPhone;
use the external pilot described above for the first install and cellular check away from this Mac.
Staging distribution needs its own matching app record.
Record the installed build and preserve its session/data across the next TestFlight update.

### Local distribution export without a registered phone

With the paid team available, the prepared unsigned archive can be exported locally using automatic
App Store Connect signing. Use a local export-options plist with `method=app-store-connect`,
`destination=export`, `signingStyle=automatic`, the verified `teamID`, and
`manageAppVersionAndBuildNumber=false`. The `destination` value is essential: this step does not upload.

```bash
xcodebuild -exportArchive \
  -archivePath build/ios-archives/Mirabelle-production-0.2-1.xcarchive \
  -exportPath build/ios-export/production-0.2-1 \
  -exportOptionsPlist outputs/ios-testflight/export-options-local.plist \
  -allowProvisioningUpdates
```

This command was verified for the current candidate. Automatic provisioning contacts Apple and can
register/update matching signing resources; it does not register a test phone or send tester invitations.
Verify the resulting IPA's strict signature, production config, team/application entitlements, App Store
profile (no device list, `get-task-allow=false`) and executable UUID against the retained dSYM. Use
`codesign -d --entitlements - --xml` for machine-readable entitlements with this Xcode version.
The acceptance record identifies the resulting local artifact; App Store Connect validation is separate.

## Platform acceptance and scope

Photos use PHPicker without broad photo-library permission; camera access uses the native permission
prompt. HEIC/iCloud sources are downsampled with ImageIO, normalized and encoded as JPEG at a maximum
2560-pixel edge and 12 MiB. Cancellation is silent; failed/denied reads show a recoverable alert.
Expensive conversion and I/O run off the UI thread. Verify each of these on a real device.

Files uses UIDocumentPicker, coordinated security-scoped reads, a 100 MiB bound and a ZIP signature
check. The server retains full archive/schema/media validation and existing Merge/Replace confirmations.
Export writes to a protected temporary file and removes it after picker completion/cancellation;
leftover export directories are cleaned after process restart. Test restore only against disposable
local/staging data, compare re-exported content/media, and verify cancellation/error recovery.

Active cooking holds the idle timer with reference counting and restores its previous value after the
last cooking view is disposed. It does not promise background execution. Verify navigation, keyboard,
forms, timers and server import reconciliation across interruption/resume.

Accepted photo recipe/bottle scans are included from OSS main. Unmerged video import work is excluded.
AI/provider availability still depends on the deployed backend/account entitlement. Test account A to B,
private images after renewal/relaunch, outage/retry, logout and account management before beta release.
Do not use synthetic local acceptance as evidence of hosted account isolation.

## Friends beta

A TestFlight invitation does not create a Mirabelle account or entitlement. Keep existing admission,
verification, quota and billing gates. Verify an existing invitation/entitlement path for the selected
friends and reviewer account; do not open signup or disable billing as a workaround. Confirm account
management/deletion and any applicable payment/login review rules against the actual beta flows.

Prepare the fields in [beta metadata](ios-testflight-metadata.md), including verified support/privacy
links, feedback/review contacts and a working dedicated reviewer account with representative data.
Enter reviewer credentials only in App Store Connect's protected review field, never in this repository.
Complete the age-rating questionnaire accurately, including the cellar/alcohol content.

Create an external pilot group after simulator/hosted acceptance and signed-build validation. Submit the build for beta review,
address any findings, then add a small named email list only after explicit invitation authorization.
Record review approval separately from invitation delivery and the first friend's independent install,
sign-in and core-flow acceptance. See [Apple's external workflow](https://developer.apple.com/help/app-store-connect/test-a-beta-version/invite-external-testers/).
Friends need TestFlight and an Apple account, not developer roles. Builds expire after 90 days;
record the actual expiration and plan a replacement before then ([TestFlight overview](https://developer.apple.com/help/app-store-connect/test-a-beta-version/testflight-overview/)).
No recurring reminder is created by this runbook.

## Update, recovery and cleanup

Increment the build, rerun gates, capture actual UI and obtain fresh visual approval for each new UI
release. Verify in-place upgrade while signed in with existing recipes/photos, including cellular,
refresh and image display. Preserve backend API compatibility with installed betas. Inspect TestFlight
crashes/feedback and confirm symbolication with the retained dSYMs. Avoid tokens/private content in logs.
If a build is bad, stop distribution and ship a corrected higher build; do not reset server data.
Expiring a build does not downgrade installed apps.

Report local changes/commits, local merges, remote pushes, backend deployments, uploads and invitations
separately. After an approved merge, verify the feature commits are in main, preserve required ignored
configuration/review artifacts, remove only the finished temporary worktree and delete its merged local
branch. Retain unfinished worktrees and explain why. Never discard unrelated work.
