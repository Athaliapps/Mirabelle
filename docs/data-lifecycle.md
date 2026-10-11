# Production Data Lifecycle

Mirabelle v1 uses SQLite plus image files as the production data store. The supported production
recovery path is a Mirabelle archive restore, backed by infrastructure snapshots of the persistent
Docker volume. Database migrations are not the v1 production upgrade strategy unless that is chosen
explicitly for a future schema change.

## What To Back Up

Use both backup types when Mirabelle contains valuable data:

- Mirabelle archive: export from Settings or `GET /api/export`. This is the portable, versioned
  application backup and the preferred restore source.
- Infrastructure backup: snapshot or copy the persistent volume that contains the SQLite database
  and image root.

The Docker volume backup must include:

- the SQLite database file configured by `MIRABELLE_DB_PATH`,
- adjacent SQLite WAL files such as `mirabelle.db-wal` and `mirabelle.db-shm` when present,
- the image directory configured by `MIRABELLE_IMAGE_ROOT`.

Mirabelle archives do not include auth secrets, auth sessions, login states, provider client
secrets, environment variables, `local.properties`, TLS certificates, or deployment configuration.
Those values must be managed by the deployment environment and password manager.

## Backup Cadence

For a personal or single-household production deployment:

- Export a Mirabelle archive before every production upgrade.
- Export a Mirabelle archive after meaningful data entry sessions, such as importing a set of
  recipes or cataloguing bottles.
- Run an automated infrastructure backup daily.
- Retain daily backups for 7 days, weekly backups for 4 weeks, and monthly backups for 6 to 12
  months.

Store backups off the host that runs Mirabelle. Use a private encrypted destination, and keep at
least one recent archive in a location that can be restored without Docker volume tooling.

## Backup Procedure

1. Confirm the server is healthy: `GET /health`.
2. Confirm storage is ready: `GET /ready`.
3. Export a Mirabelle archive from Settings or with `GET /api/export`.
4. Save the archive with a timestamped name, for example
   `mirabelle-archive-2026-06-12.zip`.
5. Run the infrastructure volume backup.

If the infrastructure backup tool cannot snapshot a live SQLite volume safely, stop Mirabelle before
copying the database and image directory. When copying a live SQLite database in WAL mode, copy the
database file, `-wal`, and `-shm` files together.

## Restore Modes

Mirabelle has two different import intents:

- Merge import: adds supported archive content into the existing server data. The API form is
  `POST /api/import?mode=merge`.
- Replace restore: destructive server-wide restore. It clears Mirabelle-owned domain data and then
  imports the archive with stable IDs. The API form is `POST /api/import?mode=replace`.

Use replace restore only when rebuilding the server from a known-good archive or intentionally
rolling back. Do not treat replace restore as a casual import action.

Replace restore validates the archive before clearing existing domain data. A malformed archive or
missing media file must fail before destructive changes happen.

## Restore Drill

Exercise this drill before relying on a deployment for production data, and repeat it after schema
changes that affect archive content.

1. Start an empty Mirabelle server with a fresh database and image root.
2. Confirm `GET /ready` returns ready.
3. Restore the latest Mirabelle archive with replace mode.
4. Verify recipes, ingredients, step images, wines, drinks, cocktails, dinners, shopping state,
   ingredient aliases, measurement-token settings, cooking sessions, and media.
5. Verify auth configuration was not restored from the archive.
6. Sign in using the deployment's configured auth mode.
7. Export a new archive from the restored server and keep it as evidence for the drill.

## Production Upgrade Path

For v1 production, schema-impacting upgrades use archive-based rebuilds:

1. Export archive.
2. Confirm the archive exists off-host.
3. Stop Mirabelle.
4. Take or keep an infrastructure volume backup.
5. Deploy the new build.
6. If the schema change needs a reset, start with an empty database and image root.
7. Start Mirabelle and confirm `GET /ready`.
8. Restore the archive with replace mode.
9. Smoke-test the main flows: recipe detail images, wine/drink/cocktail detail images, dinner
   pairings, shopping state, settings, and sign-in.
10. Export a fresh archive after the upgrade.

Every future schema-impacting change must include a backup/restore note, a local restore test, and a
clear decision on whether a database reset is acceptable.

## SQLite Operations

Production SQLite defaults are:

- WAL mode enabled by default through `MIRABELLE_SQLITE_WAL=true`.
- Busy timeout set by `MIRABELLE_SQLITE_BUSY_TIMEOUT_MS`, defaulting to `5000`.
- Foreign keys enabled for server connections.

The Mirabelle process must have read/write access to:

- the database file and its parent directory,
- SQLite sidecar WAL files in the same directory,
- the image root directory.

The server exposes `GET /ready` to check non-sensitive database, image-root, auth, and AI readiness
status. Use it in deployment readiness checks and before backup or restore operations.

## Restore Failure Expectations

A failed replace restore must leave existing domain data intact when the incoming archive is malformed
or references missing media. This behavior is covered by server tests. If a future restore feature
adds a new data type, extend the archive restore test before shipping it.

## Recipe image discovery upgrade

This release explicitly uses an additive migration: nullable `source_url`, `image_source_url`, and
`image_original_url` recipe columns, plus standalone image-search usage tables. Existing SQLite
files are upgraded by the schema initializer; no database reset or archive replacement is needed.
Take an archive and a volume snapshot before upgrading. Test coverage upgrades the prior recipe
table and round-trips recipes, provenance and image bytes through archive v3. The new JSON-LD
properties are optional; older archives still restore. Older app versions ignore those properties,
so retain the new archive and volume snapshot if rolling back (an old-version export loses provenance).

Image-search reservations are operational state, excluded from portable recipe archives. Preserve
the database/volume to retain standalone search spending history. Cloud spending is tracked in the
control-plane PostgreSQL ledger and is unaffected by tenant archive restores.
