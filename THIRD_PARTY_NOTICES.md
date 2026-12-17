# Third-Party Notices

This file summarizes third-party materials bundled directly in the Mirabelle
repository. Runtime and build dependencies are declared in Gradle metadata and
remain governed by their upstream licenses.

## DM Sans

Mirabelle bundles DM Sans font files in
`composeApp/src/commonMain/composeResources/font/`.

DM Sans is distributed by Google Fonts under the SIL Open Font License 1.1.
See: https://fonts.google.com/specimen/DM+Sans

The full license is included in `brandTokens/licenses/DM-Sans-OFL.txt` and in the versioned brand
asset export consumed by Mirabelle Cloud.

Bundled files:

- `composeApp/src/commonMain/composeResources/font/dm_sans_bold.ttf`
- `composeApp/src/commonMain/composeResources/font/dm_sans_light.ttf`
- `composeApp/src/commonMain/composeResources/font/dm_sans_medium.ttf`
- `composeApp/src/commonMain/composeResources/font/dm_sans_regular.ttf`
- `composeApp/src/commonMain/composeResources/font/dm_sans_semibold.ttf`

## Gradle Wrapper

The Gradle wrapper files are included so contributors can build the project
with the expected Gradle version. Gradle is distributed under the Apache
License 2.0. See: https://gradle.org/

## Mirabelle App Assets

The following bundled image assets are Mirabelle project assets used for app
icons, favicons, empty states, and placeholders. They are released under the
Mirabelle repository license unless replaced with externally sourced artwork in
the future.

Android launcher assets:

- `androidApp/src/main/res/drawable/ic_launcher_asset.png`
- `androidApp/src/main/res/mipmap-hdpi/ic_launcher.png`
- `androidApp/src/main/res/mipmap-mdpi/ic_launcher.png`
- `androidApp/src/main/res/mipmap-xhdpi/ic_launcher.png`
- `androidApp/src/main/res/mipmap-xxhdpi/ic_launcher.png`
- `androidApp/src/main/res/mipmap-xxxhdpi/ic_launcher.png`

iOS app icon asset:

- `iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/app-icon-1024.png`

Web favicon and touch icon assets:

- `composeApp/src/wasmJsMain/resources/apple-touch-icon.png`
- `composeApp/src/wasmJsMain/resources/favicon-16.png`
- `composeApp/src/wasmJsMain/resources/favicon-32.png`
- `composeApp/src/wasmJsMain/resources/favicon.svg`

Compose app image assets:

- `composeApp/src/commonMain/composeResources/drawable/empty_recipes.png`
- `composeApp/src/commonMain/composeResources/drawable/empty_shopping.png`
- `composeApp/src/commonMain/composeResources/drawable/empty_wine.png`
- `composeApp/src/commonMain/composeResources/drawable/mirabelle_icon.png`
- `composeApp/src/commonMain/composeResources/drawable/recipe_placeholder.png`

If any bundled asset is replaced with externally sourced artwork in the future,
update this notice with the exact source and license before release.

## On-device video import

Both mobile builds include [whisper.cpp](https://github.com/ggml-org/whisper.cpp/tree/v1.9.6)
and the [multilingual Whisper Base Q5_1 model](https://huggingface.co/ggerganov/whisper.cpp).
The source archive contains the license for whisper.cpp and ggml. The
[Whisper model](https://github.com/openai/whisper/blob/main/LICENSE) uses the MIT License.

Android also uses [Tesseract4Android](https://github.com/adaptech-cz/Tesseract4Android)
and the [English and French language data](https://github.com/tesseract-ocr/tessdata_fast/tree/4.1.0).
These components use the Apache License 2.0.

The [license files](composeApp/src/commonMain/composeResources/files/licenses/) ship with the app.
The [asset preparation script](scripts/prepare-video-models.sh) records the source URLs
and checksums for the native source archive and model files.
