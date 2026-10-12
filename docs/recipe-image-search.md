# Recipe image discovery

Settings → Find missing images opens a review screen for up to 20 recipes without cover images.
Search returns up to six real web photos. Clicking a photo saves it immediately as the cover;
leaving a recipe untouched makes no change. Each saved summary has **Change photo**, which reopens
the same candidates and query without another search. The current candidate is marked, and
**Keep this photo** closes the choices without a write. Replacement keeps the old cover until
its download succeeds. Saved rows remain changeable in the current batch; reopening the page
lists only recipes still missing covers. Step photos are never filled by this screen.

Stop searching cancels queued searches without cancelling saves. A request already sent may still
consume budget. Batch searches remain spaced just over six seconds apart. Done and Next batch
are disabled while saves are pending; navigation away reloads server truth on the next visit.

Suggestions and preview handles expire after 30 minutes or server restart. Download failures can
be retried without a new search until expiry. Existing recipes have no inferred source URLs.
New URL imports retain the fetched source URL and offer JSON-LD/OG covers before saving; remove
the preview to save text without an image. The UI provides links to the recipe/photo publisher.
Search availability does not imply a license to use a publisher image.

## Server configuration

Hosted servers reuse the tenant-authenticated cloud gateway; Brave credentials never reach tenants
or clients. Standalone servers use these environment variables:

- `MIRABELLE_BRAVE_SEARCH_API_KEY`: provider secret; unset disables search.
- `MIRABELLE_BRAVE_STORAGE_RIGHTS_CONFIRMED=true`: set only after verifying the subscription permits
  retention of selected result metadata. Unset/false disables search.
- `MIRABELLE_IMAGE_SEARCH_MONTHLY_CAP_MICROS=5000000`: gross USD cap for a UTC month, excluding
  credits. Zero disables search. Each provider attempt reserves 5000 microdollars before dispatch.
  Update the reservation price if the contracted Brave rate changes. Errors/uncertain charges retain
  their reservation; there are no automatic provider retries or AI quota deductions.

Brave search responses are held in bounded memory for 30 minutes, not logged or stored in the DB.
Only approved image provenance and the downloaded original are saved. Usage rows contain hashed
request IDs/fingerprints, timestamps and outcome; no query strings, result bodies or credentials.

## API

Authenticated routes: GET `/api/recipe-images/status`, POST
`/api/recipes/{id}/image-suggestions` (`requestId`, `query`, `language`), POST
`/api/recipes/{id}/cover` (`candidateId`, optional `expectedImageId`), GET
`/api/recipe-images/candidates/{id}/preview`, and POST `/api/recipe-images/import-cover`.
Candidate handles belong to one recipe (or import preview) inside one tenant runtime. Conflicts,
expiry, exhaustion and provider errors return stable `error` codes. Requests are deduplicated;
a replay after transient cache expiry returns a conflict rather than spending again.

Suggestion searches also support recipes with existing covers. A cover write without
`expectedImageId` still only fills a missing cover. Replacement must match the current image ID;
the server atomically changes only cover/provenance fields, preserving other recipe edits. A stale
replacement returns `409 cover_changed`; the client refreshes the recipe and requires another
explicit choice. Retrying an already-applied candidate remains idempotent. Failed uploads are
removed; replaced images are removed only when no recipe, step, wine, drink, or cocktail uses them.
No database migration or Cloud gateway change is required.

`RecipeDto`/`RecipeMutationDto` add optional source and cover provenance URLs; import responses add
an optional `importedCover` preview. Archives retain the optional metadata in Recipe JSON-LD.
The source URL downloader revalidates every redirect and rejects internal-network targets. Images
use existing size/signature checks and WebP conversion, with authenticated no-store previews.

## Verification

Run the repository release gate and the server/shared tests. Browser regression coverage uses
synthetic API responses and the bundled recipe placeholder, never Brave or production data:

```sh
./gradlew :composeApp:wasmJsBrowserDevelopmentRun
# In a second shell with Playwright available:
node scripts/test-recipe-image-review.cjs
MIRABELLE_TEST_LANGUAGE=fr node scripts/test-recipe-image-review.cjs
```

`MIRABELLE_PLAYWRIGHT_MODULE` may point to an existing Playwright installation, and
`MIRABELLE_CHROME_PATH` may select an installed Chrome executable. Screenshots are written under
`outputs/recipe-images/{en,fr}`. The test covers stopping queued searches, resuming, immediate saving, reopening existing candidates, current-photo no-ops, conditional replacement,
keeping a cover unchanged, desktop/mobile rendering, and a failed download with retry without
searching again. ViewModel regressions run with `:composeApp:wasmJsBrowserTest`. Other app languages use the English search/string fallback in this release.
