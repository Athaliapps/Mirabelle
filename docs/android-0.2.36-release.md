# Mirabelle Android 0.2.36

15 December 2026

The Wine editor keeps the scan action if Android restarts Mirabelle while the camera is open.
When the user confirms the photo, Mirabelle sends it for recognition.

| Item | Value |
| --- | --- |
| Target | Private installation on the owner's Vivo V2515, Android 17 |
| Environment | Production at `https://mirabelle.cafe` |
| Package | `com.mirabelle.app` |
| Version and code | `0.2.36`, code `9` |
| OSS source | `d931872fc3b2f17692acb31f6394f481550da823` |
| Deployment tag | `deploy/2026-12-15-android-0.2.36-production` |
| APK SHA-256 | `707ecb1fb4bb6f222a054f6f8cb067893a6835c7240ec6c7a8ed4c939c640c8e` |

The signed APK updated version `0.2.25`, code `7`, in place. The update used the same signing
certificate. The app ID and first install time stayed the same. The installed APK matched the
build checksum. Mirabelle opened to the signed-in navigation on the phone.

The Android emulator sent one recognition request and showed the expected wine result after
an app restart during capture. The emulator used a local test provider. The Android, shared,
brand, and server tests passed. The iOS simulator and WebAssembly builds passed. The local
Docker build passed.

The signed APK and the installation receipt are in `outputs/android-wine-scan-release/`.
