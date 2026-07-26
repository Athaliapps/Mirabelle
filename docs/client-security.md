# Client Security Notes

Mirabelle keeps authentication server-mediated: API keys and OIDC provider secrets stay on the
server. Client apps only persist the authorization header needed to call Mirabelle itself.

## Native Apps

- Android stores the authorization header encrypted with an app-scoped AES key from Android
  Keystore. Existing plaintext `SharedPreferences` values are migrated on first read and then
  removed.
- Android backup is disabled for the app, so auth material and local app state are not included in
  cloud/device backup.
- Android debug builds permit cleartext traffic for local emulator and LAN development. Release
  builds do not opt into cleartext traffic and should use HTTPS endpoints.
- iOS stores the authorization header in Keychain with
  `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`. Existing `NSUserDefaults` auth values are
  migrated on first read and then removed.
- The current native OIDC flow uses the browser plus `/auth/native/exchange`; it does not require a
  custom URL callback. If Mirabelle later switches to app-callback OIDC, add matching
  `CFBundleURLTypes` in `iosApp/iosApp/Info.plist` and register the same redirect URI with the
  provider.

## Web/Wasm

When the bundled Wasm app is served by Mirabelle with OIDC, web sessions should use the server's
HTTP-only same-origin `mirabelle_session` cookie. Configure HTTPS production deployments with
`MIRABELLE_AUTH_COOKIE_SECURE=true`.

The Wasm client still supports storing Basic or native-exchanged bearer headers in `localStorage` for
non-cookie flows. This is intentionally less isolated than an HTTP-only cookie and should be treated
as an accepted tradeoff for those modes: a successful XSS bug could read that token. Keep CSP and
static asset hardening in the deployment configuration, and prefer cookie-backed OIDC for the hosted
web app.

Logout posts to `/auth/logout`, clears the server cookie/session when present, and removes local
client authorization state on Android, iOS, and Wasm. Auth-required responses also clear persisted
client credentials so stale tokens do not reappear after an app restart.
