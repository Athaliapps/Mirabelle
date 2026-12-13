# Client Security Notes

Mirabelle keeps authentication server-mediated: API keys and OIDC provider secrets stay on the
server. Self-hosted clients persist their Mirabelle authorization header; hosted Android also persists its
rotating refresh token and pending PKCE attempt in encrypted storage.

## Hosted Android

Staging and production use a public OAuth client with browser authorization, S256 PKCE, and an
exact environment-specific callback. No client secret is bundled. The Android shell initializes
configuration before DI; the gateway selects the tenant from the verified access token, not a
hostname or tenant ID supplied by Android.

- Identity: `GET /v1/oauth/authorize`, JSON `POST /v1/oauth/token`, and JSON
  `POST /v1/oauth/revoke` on the configured identity origin.
- Authorization requests contain `response_type=code`, `client_id`, `redirect_uri`,
  `code_challenge`, `code_challenge_method=S256`, and `state`. Pending attempts expire after ten
  minutes on the client. Callback state, exact URI, and duplicate query parameters are checked;
  the attempt is consumed before code exchange.
- Token responses contain `access_token` (nullable for inactive accounts), `refresh_token`,
  `token_type=Bearer`, `expires_in`, `user_id`, `tenant_id`, and `tenant_state`.
- One mutex coordinates refresh, callback completion, and logout. The entire encrypted session
  record is committed before a newly rotated token is used. A durable refresh marker prevents
  replay after process death or an ambiguous network failure. In that case credentials are
  retained, but a fresh browser sign-in is required before another refresh; the old refresh token
  is never retried automatically.
- A read-only login-page probe wakes the identity service before code exchange or refresh. Only
  this probe is retried; a failed probe leaves the refresh token untouched for a later attempt.
- Normal API connectivity failures retain both the session and form input. API writes are never
  automatically replayed. Android transport retries and authenticated redirects are disabled.
- API and image credentials are scoped to the configured API origin. Image requests share the
  authenticated client; private image disk/memory caching is disabled. Signed-in screen models
  are disposed on logout/account change.
- Logout clears the local session before attempting revocation. Offline logout reports that remote
  revocation was not confirmed. Account management opens `/account` in the browser without tokens
  in the URL; the browser may require its own sign-in.
- Reauthentication saves the new session before attempting to revoke the previous one. A failed
  cleanup request does not discard the new login; remaining sessions can be managed in the portal.

Hosted Android requires the corresponding Cloud OAuth release and exact client registration;
building the APK does not deploy those services. See the [Android release checklist](release-checklist.md#android-release).

## Self-hosted Native Apps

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
- The self-hosted native OIDC flow uses the browser plus `/auth/native/exchange`. Hosted iOS uses
  the exact environment callback in `CFBundleURLTypes` and the Cloud public-client registration.

## Web/Wasm

When the bundled Wasm app is served by Mirabelle with OIDC, web sessions should use the server's
HTTP-only same-origin `mirabelle_session` cookie. Configure HTTPS production deployments with
`MIRABELLE_AUTH_COOKIE_SECURE=true`.

The Wasm client still supports storing Basic or native-exchanged bearer headers in `localStorage` for
non-cookie flows. This is intentionally less isolated than an HTTP-only cookie and should be treated
as an accepted tradeoff for those modes: a successful XSS bug could read that token. Keep CSP and
static asset hardening in the deployment configuration, and prefer cookie-backed OIDC for the hosted
web app.

Self-hosted logout posts to `/auth/logout`, clears the server cookie/session when present, and removes local
client authorization state on Android, iOS, and Wasm. Auth-required responses also clear persisted
client credentials so stale tokens do not reappear after an app restart.

## Hosted iOS

The iOS host initializes public environment configuration and `HostedSession` before DI/Compose.
Swift supplies Apple `ASWebAuthenticationSession`, Security random bytes and CryptoKit SHA-256;
shared Kotlin owns PKCE, exact callback/state/age validation, refresh serialization and account state.
The auth session is retained with a foreground scene anchor. Cancellation clears the pending attempt
through the shared session and allows retry; URL delivery also handles the SwiftUI open-URL lifecycle.
An interrupted browser process may need a new sign-in; no code exchange is replayed automatically.

The whole hosted record (tokens, pending PKCE and refresh-in-flight marker) is atomically replaced in
Keychain before session state is published. Every Security status is checked. Hosted records use
`kSecAttrAccessibleWhenUnlockedThisDeviceOnly`, a service derived from the environment bundle ID,
and account `session-v1`. There is no shared Keychain access group. Existing self-hosted credentials
remain separate with their checked legacy migration; they are never interpreted as hosted tokens.
Storage initialization failures display a retry state instead of silently treating storage as empty.

Darwin API requests share the origin-scoped session plugin. API and OAuth redirects are disabled,
no request-retry plugin is installed, URLCache/cookies are disabled for native API/OAuth sessions,
and private Coil memory/disk caches are disabled. Images use the same authenticated client so expiry
is handled before their request. The native transport's interruption behavior still requires physical
acceptance; source settings alone do not prove absence of every system-level retry.
Account changes dispose the existing keyed signed-in navigation/ViewModel state. Verify account A/B
and private media isolation across relaunch before shipping. Logout clears durable local session
before remote revocation and reports when revocation could not be confirmed.

Hosted clients are public and carry no OAuth/provider secrets. Cloud requires exact iOS registration
alongside Android. The iOS configuration preflight rejects mixed environments and unintended local
origins; local networking is enabled only in explicit Debug development configuration. The current
[acceptance record](ios-delivery-acceptance.md) distinguishes implementation from device evidence.
