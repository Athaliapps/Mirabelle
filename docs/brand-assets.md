# Shared brand assets

`:brandTokens` owns framework-independent colors, spacing, radii, sizes, font weights, and the
existing app type scale. `:composeApp` keeps its public theme APIs and adapts these values to Compose
`Color`, `Dp`, `TextUnit`, and font resources. UI components and application behavior remain in
`:composeApp`; no presentation dependency is added to `:shared`.

Mirabelle Cloud consumes a released **presentation asset artifact**, never application source or a
Compose executable. This is independent of the tenant hosting API contract. The current package
version is `mirabelle.brand.version` in `gradle.properties`.

## Build and verify

Run with Java 21 or newer (JVM output remains compatible with Java 21):

```sh
./gradlew :brandTokens:jvmTest :brandTokens:exportBrandAssets --no-daemon
```

The output is `brandTokens/build/distributions/mirabelle-brand-<version>.zip` and its adjacent
`.zip.sha256` checksum. For example, version 1.0.0 produces `mirabelle-brand-1.0.0.zip`.
The ZIP uses sorted, stored entries with fixed timestamps, making it byte-for-byte reproducible
for identical content, package version, source commit, and dirty flag regardless of paths or zones.

The exporter uses an explicit asset allowlist. It includes:

- `tokens.css`: CSS custom properties prefixed with `--mirabelle-`.
- `fonts.css`: five DM Sans `@font-face` definitions with relative `fonts/` URLs and `font-display: swap`.
- `fonts/`: the existing unmodified DM Sans TTF files (300, 400, 500, 600, and 700 weights).
- `icons/`: the existing SVG/PNG favicons, Apple touch icon, and Mirabelle fruit icon.
- `licenses/`: the repository license, third-party notices, and full DM Sans OFL license.
- `manifest.json`: artifact provenance and checksums for every payload file.

Manifest format version 1 has `formatVersion` (integer), `packageVersion` (semantic version),
`sourceRevision` (full Git commit hash), `sourceDirty` (boolean), and `files` (array of objects with
`path`, `sha256`, and `sizeBytes`). The manifest excludes itself to avoid a circular hash; the adjacent
archive checksum covers it. Consumers must verify the archive hash, reject unknown manifest format
versions, verify payload hashes, and reject files outside the declared presentation allowlist.

Examples: `--mirabelle-background`, `--mirabelle-accent`, `--mirabelle-ink-primary`,
`--mirabelle-spacing-xs`, `--mirabelle-radius-card`, and `--mirabelle-type-body-large-size`.
Colors are opaque CSS hex values. Lengths are CSS pixels; Compose uses the same numeric values as
logical dp/sp. Renderers may add marketing-specific layout/type sizes without changing app tokens.

## Release and update boundary

Commit the OSS changes before producing a release artifact; release manifests must have
`sourceDirty: false`. Development exports are permitted but visibly carry `sourceDirty: true`.
The exporter resolves provenance from Git. Source archives without `.git` can explicitly supply
`-Pmirabelle.brand.sourceRevision=<full-commit>` and
`-Pmirabelle.brand.sourceDirty=false` when their release process has verified the checkout.
Versions are immutable: change `mirabelle.brand.version` for any released content change.

Cloud may pin and vendor the generated ZIP plus checksum, then unpack it into build resources after
validation. Its builds must work without a sibling OSS checkout or network download. Updates are an
explicit import of a reviewed version; never track `latest`. No credentials or registry are needed
to build an artifact locally. A future OSS publish job may upload the same immutable ZIP through
the existing GitLab release infrastructure; this change does not publish anything.

Fonts and icons retain their existing canonical source paths so Compose resource loading remains
unchanged. The full font license in `brandTokens/licenses/DM-Sans-OFL.txt` is copied from Google
Fonts' [DM Sans license](https://github.com/google/fonts/blob/main/ofl/dmsans/OFL.txt), with copyright
matching the bundled fonts. Update it with the fonts if their upstream license changes.

After editing shared tokens, run the usual formatting, Compose metadata, Wasm, and Android checks.
On macOS, also compile the iOS metadata targets when Xcode is available. The exporter tests verify
renderer token coverage, font references, asset preservation, manifest integrity, deterministic
bytes across time zones, and failure on missing licensed assets.
