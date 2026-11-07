# Import one recipe from photos

On the new recipe form, open **Scan a recipe**. Choose up to six library photos or take photos one at a time. Use the arrow controls to put the pages in order. Remove unwanted photos, then select **Scan photos**.

All selected photos describe one recipe. The scan combines pages and removes repeated source text from overlapping photos. Photos of distinct recipes do not create a batch. Warnings and missing facts require review. Existing form edits remain unchanged. A complete result with confidence of at least 0.85 and no warnings can save automatically when the form has no user edits.

The source photos are temporary. They are not recipe covers or step images. A failed scan retains them for retry. A successful save or leaving the form clears them. Cancelling a picker keeps the selection. A read failure rejects the complete new selection.

## API and limits

`POST /api/recipes/recognize-photo` accepts a multipart `language` field and one to six repeated `file` parts. Part order is page order. The response schema and existing one-photo requests are unchanged. The usual server authentication applies.

Each photo must contain JPEG, PNG or WebP data. The default per-photo limit is 12 MiB. The server uses `MIRABELLE_MAX_IMAGE_BYTES` for its per-photo limit; clients and the hosted gateway enforce 12 MiB. The total is limited to 24 MiB. Invalid selections return HTTP 400 before a provider request. The client keeps its existing 210-second recognition timeout.

One selection makes one AI request with ordered inline images. It uses the existing `recipe_photo_recognition` operation and provider settings. Bottle recognition remains limited to one image. No database migration or persistent source-photo storage is required.

## Release order

Release the Cloud gateway first, then the tenant server, then the clients. Older one-photo clients remain supported. If a rollback is required, restore the previous clients before restoring the server and gateway limits. Keep the expanded gateway while any multi-photo server remains active.

Local UI review requires screenshots of the implemented interface and explicit visual approval before merge or push. Production release is a separate action.
