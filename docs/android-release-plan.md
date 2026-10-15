# Android private delivery

Updated: 2026-10-15. Signed production version **0.2 / versionCode 3** is installed on the
owner's Pixel 8 Pro. The acceptance record, checksums and installation instructions are in
[Android delivery acceptance](android-delivery-acceptance.md).

This round integrates current OSS features, delivers privately to the owner's phone and merges
locally. Remote publication, broader tester distribution and Play Store release are deferred.

## Completed implementation

- [x] Integrate current OSS main with hosted Android authentication, account management and archives,
      retaining image discovery and drinks features.
- [x] Preserve production/staging package IDs and OAuth callbacks; no API/database migration.
- [x] Use browser authorization code + PKCE, encrypted credential storage, coordinated renewal,
      origin-scoped credentials, account-specific UI state and logout/revocation.
- [x] Preserve sessions through temporary outages and avoid automatic write replay.
- [x] Keep self-hosted Basic authentication and Android system photo/archive pickers working.
- [x] Harden photo reads with background I/O, a 12 MiB bound and recoverable read/launch errors.
- [x] Preserve Web and iOS compilation.

## Verification and handoff

- [x] Production gate: formatting, brand/shared/server tests, Android build, Wasm compilation,
      Docker build and health smoke.
- [x] Additional iOS simulator tests, iOS UI compilation and Wasm browser tests: 156 total tests pass.
- [x] Build signed production/staging APKs with the existing release key and versionCode 3.
- [x] Verify signatures, packaged fonts/strings, HTTPS origins and release manifest flags.
- [x] Production phone sign-in and in-place version 2 to 3 upgrade preserve session, recipes and photos.
- [x] Phone restart, continued access beyond token expiry, outage/retry, account portal and staging logout.
- [x] Exercise recipes/photos, cellar/drinks, dinners, shopping and cooking; check keyboard scrolling,
      back navigation, picker cancellation, accessible control labels and 130% font scaling.
- [x] Provision a disposable verified staging account through audited operator controls. Restore all
      staging environment values and the backend image to their original closed baseline.
- [x] Switch the same installed staging app from account A to B. Only B's recipe/photo appears,
      including after restart. No A recipe markers or previous photo remains.
- [x] Export through the phone's document picker; select/cancel import on staging. Restore through
      the emulator's document picker only against a disposable local runtime, then compare re-export.
- [x] Owner confirms the existing signing key and credentials are backed up and readable off this Mac.
- [x] Document private installation/update and signing-key recovery.

Both Cloud Android OAuth registrations are deployed. Acceptance found a separate pending-account
portal bug; its fix passed 172 Cloud checks, was deployed to staging only, and is merged into local
Cloud main. No production gateway/backend deployment occurred in this round.

The detailed record distinguishes device smoke checks from exhaustive accessibility/device coverage.
Camera/storage runtime denial is not applicable to hosted flows that use system pickers without
requesting those broad permissions; cancelling access was tested. No physical iOS delivery is claimed.

## References

- [Acceptance record and private APK installation](android-delivery-acceptance.md)
- [Release checklist](release-checklist.md)
- [Signing-key recovery](android-signing-recovery.md)
- [Client security](client-security.md)
- [Data lifecycle and archive safety](data-lifecycle.md)
