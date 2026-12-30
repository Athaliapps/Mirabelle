# External Hosting Integration

Mirabelle supports provider-neutral hosting hooks for operators that run one isolated Mirabelle
runtime per tenant. The application does not include an identity service, tenant registry,
provisioner, payment implementation, or fleet-management system.

The versioned JSON boundary is `v1`. Golden fixtures live under
`server/src/test/resources/hosting-contract/v1/` and cover identity claims, remote AI requests and
responses, lifecycle errors, and readiness responses. External systems should run the same fixtures
against their independently maintained server-side types before changing either side.

## External ES256 identity

Set `MIRABELLE_AUTH_MODE=external-jwt` and configure:

- `MIRABELLE_EXTERNAL_JWT_TENANT_ID`: the immutable UUID for this runtime.
- `MIRABELLE_EXTERNAL_JWT_ISSUER`: the exact HTTPS token issuer.
- `MIRABELLE_EXTERNAL_JWT_AUDIENCE`: the required audience.
- `MIRABELLE_EXTERNAL_JWT_JWKS_URL`: the HTTPS JWKS endpoint.
- `MIRABELLE_EXTERNAL_ORIGIN_CREDENTIAL`: a unique secret of at least 32 characters injected by the
  trusted reverse proxy.
- `MIRABELLE_PUBLIC_BASE_URL`: the browser-visible origin.

Access tokens must use ES256 and contain `sub`, `tenant_id`, `sid`, `jti`, `iat`, `nbf`, `exp`, and
`entitlement_version`. The token tenant must equal the configured runtime tenant. Tokens with a
different issuer, audience, tenant, algorithm, invalid lifetime, or unknown key are rejected. JWKS
keys are cached for five minutes; an unknown key triggers one bounded refresh so rotations can
converge without turning the endpoint into an amplification path.

JWKS refreshes use a dedicated HTTP client with fresh HTTP/1.1 connections and five-second
connection/request/socket timeouts. It does not retain idle connections across tenant suspension;
the general AI HTTP client and its longer timeouts remain separate. Failed refreshes have a
ten-second cooldown shared by concurrent callers, so a batch of image previews cannot queue a
separate timeout per image. Requests needing unavailable keys return `503` with `Retry-After: 10`;
still-valid cached keys remain usable, and expired keys remain rejected. Image loading displays
a loading indicator or an error with a retry button; retrying a preview does not run a new search.

Signing-key refresh failures emit `event=jwks_refresh_failed` with a fixed category (`http`,
`timeout`, `tls`, `dns`, `network`, `invalid_payload`, `no_usable_keys`, `cancelled`, or `unexpected`),
numeric HTTP status when available, fetch/validation duration, usable-cache flag and suppressed
failure count. Warnings are limited to one per 30 seconds per authenticator; a successful refresh
after a logged failure emits `event=jwks_refresh_recovered`. Normal successful refreshes stay quiet.
Logs exclude URLs, key/token identifiers, credentials, response bodies, exception messages and stack
traces. HTTP failures cannot supply trusted keys, even if their body contains valid key JSON.
Existing key expiry and unknown-key refresh limits remain enforced; expired keys are not accepted.
Capture these events with the machine ID and suspension timing when investigating intermittent
readiness failures. Logging identifies the failure category; it does not itself fix network failures.

The origin credential is required on every externally authenticated request. It prevents direct
origin access from bypassing the trusted proxy. Browser cookies are accepted only when no conflicting
Bearer token is present; unsafe cookie-authenticated requests must also have an `Origin` matching
`MIRABELLE_PUBLIC_BASE_URL`.

## Remote AI gateway

An external host may mediate AI calls without placing provider credentials in the Mirabelle runtime:

- `MIRABELLE_REMOTE_AI_GATEWAY_URL`: HTTPS base URL for the versioned gateway endpoints.
- `MIRABELLE_REMOTE_AI_GATEWAY_AUDIENCE`: expected audience for short-lived service tokens.

Both settings require external-JWT mode. Mirabelle exchanges its tenant identity and origin
credential for a short-lived service token, caches it briefly, and sends typed request/response JSON.
Hosted gateway requests use a separate HTTP client. Each call opens a fresh HTTP/1.1 connection
so that a tenant cannot reuse an idle gateway connection after suspension.
The client disables automatic connection retries. Direct provider requests keep their existing client.

The runtime waits up to five seconds for a service token. This includes time spent waiting for
another request to refresh the token. If this wait expires, the video capabilities endpoint
returns HTTP 503 with `gateway_unavailable`. A later request can try again. Model calls retain
the configured AI timeout.
Clients continue to call Mirabelle only; they never receive external credentials or select a gateway.

The gateway covers wine and drink enrichment, bottle-label photo recognition, and recipe wine-pairing notes.
Wine enrichment uses `/v1/ai/v1/wine/enrich`; drink, photo and pairing prompts/schemas use
`/v1/ai/v1/completions` with operations `wine_photo_recognition`, `drink_photo_recognition`, `drink_enrichment`, and
`recipe_wine_pairing`.
The service-token exchange must issue the `ai:features:v1` scope for those completion operations.
The host chooses the provider/model and enforces one shared monthly allowance; the runtime needs
no local AI API key when the remote gateway is configured. Suggestions still pass through the
existing parsers and user preview/apply workflow. Self-hosted local-provider mode is unchanged.

## Readiness and deployment

`GET /ready` reports bounded checks for database, image storage, authentication, and AI. External-JWT
readiness includes a usable JWKS. Operators should publish a runtime image by immutable digest and
preserve the SQLite database and image directory across image replacements.

Never place external identity credentials or AI secrets in client modules, frontend bundles, source
control, image layers, or logs. Keep Basic and OIDC available for ordinary self-hosted deployments;
enabling external hosting must not change their behavior.

## Drink AI autofill

The drink form supports **Fill with AI** using `POST /api/drinks/enrich`. A name or
producer is required. The current drink fields and UI language go through the
server; the response is a suggestion preview. Apply suggestions updates the form
only, and the normal Save action persists it. Personal rating and photo are never
suggested or replaced. Editing details invalidates pending suggestions.

Standalone instances use the existing `MIRABELLE_AI_*` provider configuration.
Managed instances send the `drink_enrichment` operation through the existing
`/v1/ai/v1/completions` gateway. The Cloud control plane must allow this operation
before upgrading tenant runtimes. It uses the existing shared AI allowance and
provider configuration, without new secrets, database migrations, or gateway routes.

## Drink bottle scanning

New drinks offer **Scan your bottle** from the camera or photo library. This sends one image and
UI language to `POST /api/drinks/recognize-photo`; ordinary image attachment does not call AI.
The response contains up to three candidates, extracted fallback facts and warnings. A complete
match with confidence at least 0.85 and a lead of at least 0.12 is saved with the uploaded photo.
Otherwise, usable candidates at or above 0.55 are offered for explicit selection; incomplete or
unreadable results leave the form open. A known ABV (including genuine zero) is required for
scan-assisted saving. Unknown ABV is not converted to zero. Personal ratings remain user-owned.

The hosted operation is `drink_photo_recognition`, using one action from the existing shared
allowance. Candidate selection and normal saving make no further AI calls. The gateway admits
exactly one inline JPEG, PNG or WebP image, under the same bounds as wine recognition. Deploy the
additive Cloud admission change before upgrading runtimes; old clients remain compatible.
There are no schema changes. Use the normal verified backup and guarded upgrade flow for releases.
Cancellation, field edits and photo replacement invalidate pending responses; failed saves retain
the photo and extracted facts. Scanner controls are not shown when editing an existing drink.

## Recipe photo imports

The `recipe_photo_recognition` operation accepts one to six ordered inline images for one recipe. See [Recipe photo import](recipe-photo-import.md) for limits, compatibility, and release order.
