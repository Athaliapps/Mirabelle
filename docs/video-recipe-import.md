# Import a recipe from a video or text

On iPhone or Android, share a video, a description, or both with Mirabelle. On iPhone, open
Mirabelle after you share. Open the recipe editor when prompted. You can also select **Choose
video** in a new recipe. To include a description with a local video, add the text first.

You can share a link alone or paste it into the recipe editor. Confirm the import in Mirabelle.
The app first checks whether the server accepts imports. The phone then opens the public post
in a new guest session. It does not use a social account or send Mirabelle credentials to the site.

| Shared link | What the phone can read |
| --- | --- |
| Instagram Reel | Public caption and video from the captioned embed, when available |
| TikTok video or short link | Public description and the download that the post makes available |
| YouTube video, short link or Short | Public description and accessible timed captions |

The phone downloads an available Instagram or TikTok video to temporary storage. It combines
the local transcript and visible text with the description. For YouTube, the app uses published
text. If the caption file is empty, the app checks the public transcript panel on the matching
watch page. iOS uses temporary browser storage. Android blocks cookies while it reads that page.
The app does not download the YouTube video. A link can fail if a site requires sign-in, restricts access,
changes its page format or provides too little information. In this case, choose a local video
or paste the recipe text. The device keeps the post link for attribution.

On the web, paste the recipe text and add the optional source link. Normal website imports use
the website importer.

The phone transcribes speech in 30-second sections and reads text from up to 12 video frames.
Speech recognition can confuse similar words and numbers. Check names, amounts, temperatures
and times against the original. A silent action without
text can be missed. Check the draft, select one recipe if several were found, and correct missing
amounts or accept them without a fixed quantity. Use **Save** to create the recipe.

## Self-hosted installation

1. Configure normal Mirabelle authentication and an AI provider that supports structured responses.
2. Set `MIRABELLE_VIDEO_IMPORT_ENABLED=true` on the server. It defaults to `false`.
3. Start the regular service with `docker compose up -d --build`. Use matching client and server versions.

For an upgrade, let pending jobs finish first. Stop the old video service with the previous Compose
configuration and remove its dedicated credentials from the environment. Keep the existing database,
recipe archives and previous release reference for rollback.

## Native builds

The mobile builds run [prepare-video-models.sh](../scripts/prepare-video-models.sh) before packaging.
The script downloads pinned, SHA-256 verified assets into the ignored build directory. It requires
curl and tar. It can reuse those files for subsequent builds. The multilingual Whisper Base Q5_1
model adds about 60 MB before packaging. The app runs whisper.cpp locally.

- Android uses the NDK, CMake 4.1.2, MediaCodec, and Tesseract with English and French data.
- iOS uses CMake, AVFoundation, and Vision. The app and Share extension require matching App Group
  entitlements and provisioning profiles for their environment.

## Data flow

The device checks the 100 MB and 20 minute limits and removes temporary media after processing
or cancellation. The app sends text, timestamps, optional attribution and duration to Mirabelle.
Only text evidence is used for AI extraction. The client never sends a video, audio, or frames to
the server. The server validates quotes and quantities. A successful hosted import uses one
managed AI action. Failed jobs release the reservation. Job data expires after 24 hours and stays
out of portable archives.

- `GET /api/recipe-video-imports/capabilities` reports `enabled`, `acceptsDeviceEvidence` and the duration limit.
- `POST /api/recipe-video-imports` accepts JSON with a stable `requestId`, optional `url`, output
  `language`, and either `pastedText`, `segments`, or both. Each segment has `text`, a `kind`
  of `speech` or `visual`, and an optional `offsetMs`. Supply `durationSeconds` for video segments.
  The request permits up to 2,000 segments and 100,000 total text characters. If a client sends only a link to the API, the server returns
  `source_required` before it reserves an AI action. The mobile app resolves the link before this request.
- `GET /api/recipe-video-imports/{id}` returns the owner's job. Retry the same submission with
  the same request ID. Use a new ID when the input changes.

## Release verification

Use JDK 21, the Android SDK and an installed NDK. Run the iOS checks on a Mac.
The media check requires ImageMagick, FFmpeg and a running iPhone simulator. Use the
simulator identifier and the folder that contains the static Whisper libraries from the build.

```sh
./gradlew :shared:jvmTest :server:test :composeApp:testAndroidHostTest :androidApp:assembleDebug
./gradlew :composeApp:wasmJsBrowserDistribution
iosApp/scripts/test-shares.sh
iosApp/scripts/test-media.sh "$SIMULATOR_ID" "$WHISPER_LIB_DIR"
python3 -B -m unittest discover -s scripts/video-import-eval
```

Test sharing with the app closed and open,
cancellation, unsupported files, expired shares, language selection, manual editing and saving.
Use the [device evaluation](../scripts/video-import-eval/README.md) before enabling production
access. Keep the production flag off until the review and measured quality checks pass.
