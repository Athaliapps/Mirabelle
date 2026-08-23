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
Clients continue to call Mirabelle only; they never receive external credentials or select a gateway.

## Readiness and deployment

`GET /ready` reports bounded checks for database, image storage, authentication, and AI. External-JWT
readiness includes a usable JWKS. Operators should publish a runtime image by immutable digest and
preserve the SQLite database and image directory across image replacements.

Never place external identity credentials or AI secrets in client modules, frontend bundles, source
control, image layers, or logs. Keep Basic and OIDC available for ordinary self-hosted deployments;
enabling external hosting must not change their behavior.
