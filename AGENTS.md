# Mirabelle — Agent Guide

Mirabelle is a **Kotlin Multiplatform** recipe, wine-cellar, dinner-planning, and shopping-list app. It runs on Android, iOS, Web (Wasm), and a Ktor JVM backend, all sharing business logic through a common `:shared` module.

**Mirabelle is an active app with data-lifecycle responsibilities.** Make breaking changes only when they are justified by the requested work and the surrounding codebase. Schema or data-lifecycle changes must include an explicit migration, compatibility, or archive/restore plan. Never delete or reset production/user data as a shortcut; local development and test database resets are acceptable only when clearly scoped to throwaway local state. For storage, backup, restore, and release-impacting data changes, follow [docs/data-lifecycle.md](docs/data-lifecycle.md) and run the production verification gate before shipping.

---

## Module Map

```
mirabelle/
├── :composeApp   — Compose Multiplatform UI (Android · iOS · Wasm)
├── :brandTokens  — Framework-free design values and a versioned CSS/font/icon export
├── :androidApp   — Android application shell
├── :shared       — DTOs, repositories, Ktor client implementations, use cases
└── :server       — Ktor/Netty REST API, Exposed/SQLite persistence, server-only integrations
```

**Rule:** UI code lives in `:composeApp`. Shared contracts and client-side business operations live in `:shared`. Persistence, HTTP serving, and secrets-backed integrations live in `:server`. Never expose server secrets to `:composeApp`.

---

## Architecture

```
composeApp                shared                    server
──────────────────────    ──────────────────────    ──────────────────────
Screen (Composable)       UseCase                   Route (Ktor DSL)
ViewModel                 Repository (interface)    DAO (Exposed DSL)
UiState (sealed class)    Repository (Ktor impl)    Table (Exposed object)
AppModule (Koin)          DTO (@Serializable)       SharedModule (Koin)
                          SharedModule (Koin)       DatabaseFactory
```

Data flows one way: Screen → ViewModel → UseCase → Repository → HTTP → Server → DAO → SQLite.

For server-only integrations such as AI wine enrichment, the flow is: Screen → ViewModel → shared UseCase/Repository → Mirabelle server endpoint → server service/client → external provider. The client never calls external AI providers directly.

---

## Key Technology Versions

| Technology               | Version         |
|--------------------------|-----------------|
| Kotlin                   | 2.5.0           |
| Compose Multiplatform    | 1.13.0          |
| Navigation 3 (JetBrains) | 1.2.0           |
| Ktor (client + server)   | 3.6.2           |
| Exposed / SQLite JDBC    | 1.6.1 / 3.54.1.0 |
| Koin                     | 4.2.2           |
| kotlinx.serialization    | 1.13.0          |
| Android compileSdk/minSdk| 37.1 / 24       |

All versions are in [gradle/libs.versions.toml](gradle/libs.versions.toml). Never hardcode versions in build scripts — always add them to the catalog first.

Install Android SDK Platform 37.1 before you build Android.

---

## Build Commands

```bash
# Server
./gradlew :server:run                                    # Start API at http://localhost:8081

# Android
./gradlew :androidApp:assembleDebug                      # Build APK
./gradlew :androidApp:installDebug                       # Install on connected device/emulator

# Web (Wasm)
./gradlew :composeApp:wasmJsBrowserDevelopmentRun        # Dev server for modern browsers

# Code quality
./gradlew spotlessCheck                                  # Check formatting
./gradlew spotlessApply                                  # Auto-fix formatting

# Dependency updates
./gradlew versionCatalogUpdate
```

Common verification command after cross-layer UI/server work:

```bash
./gradlew spotlessApply :composeApp:compileKotlinMetadata :composeApp:compileDevelopmentExecutableKotlinWasmJs :server:compileKotlin --no-daemon
```

This is only a compiler check. It does not validate behavior beyond formatting and Kotlin
compilation.

Production verification gate matching CI:

```bash
./gradlew spotlessCheck :brandTokens:jvmTest :brandTokens:exportBrandAssets :shared:jvmTest :server:test :composeApp:compileKotlinMetadata :composeApp:compileDevelopmentExecutableKotlinWasmJs :androidApp:assembleDebug --no-daemon
docker build --tag mirabelle:local-verify .
```

CI uses `:shared:jvmTest` as the portable shared business-logic test gate. On macOS, use
`:shared:allTests` for broader local native/iOS coverage when the native toolchain is available.

---

## Code Formatting

Spotless checks Kotlin with **ktfmt** (Kotlin language style). Run `./gradlew spotlessApply` before you commit. Keep the existing use of trailing commas.
The version catalog pins ktfmt 0.61 because the newer default in Spotless changes the format of existing source files.

---

## Navigation (Navigation 3)

Routes are defined in [composeApp/.../navigation/Routes.kt](composeApp/src/commonMain/kotlin/com/mirabelle/app/navigation/Routes.kt) as a sealed interface:

```kotlin
@Serializable
sealed interface Route : NavKey {
    @Serializable data object RecipeList : Route
    @Serializable data object ShoppingList : Route
    @Serializable data object WineCellar : Route
    @Serializable data object DinnerList : Route
    @Serializable data object Settings : Route
    @Serializable data object IngredientManagement : Route
    @Serializable data object MeasurementTokens : Route
    @Serializable data class RecipeDetail(val id: String) : Route
    @Serializable data class WineDetail(val id: String) : Route
    @Serializable data class DinnerDetail(val id: String) : Route
    @Serializable data class RecipeForm(val id: String? = null) : Route
    @Serializable data class WineForm(val id: String? = null) : Route
    @Serializable data class DinnerForm(val id: String? = null) : Route
}
```

Nav3 uses `entryProvider { }` blocks in `AppNavHost.kt` — **not** `NavHost`/`composable` from the old Navigation component. Back stack is user-owned. To add a new destination: add it to `Route`, handle it in `AppNavHost`, and add a tab entry to `TopLevelDestination` if it's a top-level tab.

Important current navigation notes:
- Route-specific detail/form ViewModels must use stable Koin keys such as `recipe-detail-$recipeId`, `wine-detail-$wineId`, `dinner-detail-$dinnerId`, and `wine-form-${wineId ?: "new"}`. Without keys, Koin can reuse the first ViewModel for later route instances.
- `NavDisplay` transitions are currently disabled in `AppNavHost.kt` because Wasm DOM-backed images can linger/overlay the next page during animated transitions.

---

## Dependency Injection (Koin)

Two Koin modules compose the graph:

| Module | Where | Provides |
|---|---|---|
| `sharedModule` | `shared/.../di/SharedModule.kt` | HttpClient, base URL, RecipeRepository, all use cases |
| `appModule` | `composeApp/.../di/AppModule.kt` | ViewModels (`viewModelOf`, `parametersOf`) |

Platform-specific overrides (e.g., Android base URL → `http://10.0.2.2:8081`) live in `shared/src/androidMain/.../di/Platform.kt`.
The Android shell selects staging for debug and production for release. Use
`-Pmirabelle.android.environment=development` for the emulator loopback or `selfhosted` with
`-Pmirabelle.android.apiBaseUrl=https://your-server` for an explicit server. See
[Android release configuration](docs/release-checklist.md#android-release).

API configuration uses the distinct `ApiBaseUrl` type. Keep it separate from route `String`
parameters so cold detail-screen navigation cannot override a repository URL.

**ViewModel injection pattern:**
```kotlin
// AppModule.kt
viewModelOf(::RecipeListViewModel)
viewModel { params ->
    RecipeDetailViewModel(
        recipeId = params.get(),
        getRecipeDetail = get(),
        scaleIngredients = get(),
        addRecipeToShopping = get(),
    )
}
```

**Screen usage:**
```kotlin
val vm: RecipeListViewModel = koinViewModel()
val vm: RecipeDetailViewModel =
    koinViewModel(key = "recipe-detail-$recipeId") { parametersOf(recipeId) }
```

---

## Adding a New Feature Domain (e.g., Wine Cellar)

Follow this sequence — each step must compile before proceeding:

### 1. Server layer
- Add Exposed `Table` objects in `server/.../db/tables/`
- Add a DAO class in `server/.../db/dao/`
- Register tables in `DatabaseFactory.kt` (`SchemaUtils.create(...)`)
- Add route file in `server/.../routes/` and install it in `Application.kt`

### 2. Shared layer
- Add `@Serializable` DTO classes in `shared/.../dto/`
- Add repository interface in `shared/.../repository/`
- Add Ktor implementation in `shared/.../repository/` (implements the interface)
- Add use case classes in `shared/.../usecase/`
- Register in `SharedModule.kt`: `single<WineRepository> { KtorWineRepository(get(), get<ApiBaseUrl>().value) }`, `factory { GetWinesUseCase(get()) }`

### 3. ComposeApp layer
- Add `UiState` sealed class in `composeApp/.../ui/wine/`
- Add `ViewModel` (extends `ViewModel()`, inject use cases via constructor)
- Add Screen composable(s)
- Register ViewModel in `AppModule.kt`
- Add route to `Routes.kt` and handle in `AppNavHost.kt`
- Replace placeholder composable in `WineCellarPlaceholder.kt` or create new file

---

## Platform-Specific HTTP Engines

Each target provides its own `HttpClientEngine` via `expect`/`actual`:

| Target | Engine | Location |
|---|---|---|
| Android | OkHttp | `shared/src/androidMain/.../network/HttpClientEngine.kt` |
| iOS | Darwin | `shared/src/iosMain/.../network/HttpClientEngine.kt` |
| Wasm | JS | `shared/src/wasmJsMain/.../network/HttpClientEngine.kt` |
| JVM | OkHttp | `shared/src/jvmMain/.../network/HttpClientEngine.kt` |

The Android shell sets `AndroidConnection.apiBaseUrl` before DI. Hosted and self-hosted build configuration is documented in `docs/release-checklist.md`; development builds select the emulator loopback explicitly.

---

## Server API Contract

Base URL: `http://localhost:8081`

| Method | Path | Description |
|---|---|---|
| GET | `/health` | Health check → `{ "status": "ok" }` |
| GET | `/api/recipes` | List recipes (optional `?q=Y`) |
| GET | `/api/recipes/{id}` | Single recipe with ingredients + steps |
| POST | `/api/recipes/import` | Import a recipe from a URL |
| GET | `/api/ingredients` | Search reusable ingredients (optional `?q=Y`) |
| GET/POST/DELETE | `/api/recipe-import-settings/measurement-tokens` | User-editable recipe import measurement tokens |
| GET | `/api/wines` | List wines (optional `?sort=region,type,vintage,rating`) |
| GET | `/api/wines/{id}` | Single wine |
| POST | `/api/wines` | Create wine |
| PUT | `/api/wines/{id}` | Update wine |
| DELETE | `/api/wines/{id}` | Delete wine unless used by dinners |
| POST | `/api/wines/enrich` | Server-side AI wine enrichment |
| GET/POST/PUT/DELETE | `/api/dinners` | Dinner planning domain |
| GET/POST | `/api/shopping` | Shopping list state and merge operations |
| POST | `/api/images` | Image upload; media served from `/media/images/...` |

Future domains follow the same `/api/{domain}` pattern.

## Add a recipe
```curl
curl -X POST http://localhost:8081/api/recipes \
  -H "Content-Type: application/json" \
  -d '{
    "id": "spaghetti-carbonara",
    "name": "Spaghetti Carbonara",
    "time": 25,
    "servings": 4,
    "ingredients": [
      { "ingredientId": null, "qty": 400.0, "unit": "g", "name": "spaghetti" },
      { "ingredientId": null, "qty": 150.0, "unit": "g", "name": "pancetta" },
      { "ingredientId": null, "qty": 3.0, "unit": "", "name": "eggs" },
      { "ingredientId": null, "qty": 80.0, "unit": "g", "name": "pecorino romano" }
    ],
    "steps": [
      "Cook the spaghetti in salted boiling water.",
      "Crisp the pancetta in a pan.",
      "Whisk eggs with grated pecorino.",
      "Toss pasta with pancetta, then mix in the egg mixture off heat."
    ]
  }'

```

---

## Current Product Status

The current app is past the old MVP phase plan. Do not use the deprecated phase table below as source of truth.

Current implemented areas:
- Recipes: redesigned list/detail/form screens, web import, configurable measurement tokens, ingredient canonicalization/merge settings, shopping-list integration, image upload, step images, full-screen step image viewer.
- Wines: redesigned cellar list, detail, and form screens; optional region/vintage; image upload; ratings; organoleptic profile; built-in AI-assisted wine enrichment.
- Dinners: dinner list/detail/form, recipe courses, wine pairings, add dinner to shopping.
- Shopping: recipe and wine selections, merged/per-recipe modes, extra items, checked state.
- Settings: language, ingredients, recipe import measurement token management.

---

## AI and Wine Enrichment

Wine AI autofill is intentionally server-mediated.

Files to know:
- Shared DTOs: `shared/src/commonMain/kotlin/com/mirabelle/shared/dto/WineEnrichmentDto.kt`
- Shared repo/use case: `KtorWineRepository.enrichWine(...)`, `EnrichWineUseCase`
- Server service: `server/src/main/kotlin/com/mirabelle/server/ai/WineAiEnrichmentService.kt`
- Server route: `POST /api/wines/enrich` in `WineRoutes.kt`
- UI: `WineFormViewModel` and `WineFormScreen`

Configuration:
- Production Docker/server env:
  - `MIRABELLE_AI_API_KEY`
  - optional `MIRABELLE_AI_ENDPOINT` or `MIRABELLE_AI_BASE_URL`, default `https://openrouter.ai/api/v1/chat/completions`
  - optional `MIRABELLE_AI_MODEL`, default `openrouter/free`
  - optional `MIRABELLE_AI_REQUEST_TIMEOUT_MS`, default `180000`
  - OpenAI-specific key aliases also work when using `api.openai.com`: `MIRABELLE_OPENAI_API_KEY`, `MIRABELLE_AI_OPENAI_KEY`
  - legacy OpenRouter names still work as fallbacks: `MIRABELLE_OPENROUTER_API_KEY`, `MIRABELLE_OPENROUTER_ENDPOINT`, `MIRABELLE_OPENROUTER_MODEL`
- Local dev fallback:
  - root `local.properties` supports the same keys.
  - `local.properties` is ignored by git; never commit API keys.
- Env vars take precedence over `local.properties`.

Behavior:
- AI providers are called only by the Ktor server.
- The UI sends current wine form fields to Mirabelle's server, never to external AI providers directly.
- The AI call uses an OpenAI-compatible chat completions endpoint with structured JSON output. OpenRouter remains the default provider, and no web-search/`:online` model suffix is used by default to avoid surprise cost.
- AI request/response bodies are logged in the server console for debugging, but bearer tokens are not logged.
- Rate-limit/provider errors are sanitized before returning to the app.
- The shared app client uses a longer per-request timeout for `/api/wines/enrich` than normal app requests.

AI form actions:
- The wine form uses the built-in **Fill with AI** action and suggestion review dialog.
- The external **Ask your AI** button and manual prompt/JSON dialog are hidden on all platforms;
  AI is included in Mirabelle.

Important constraints:
- AI suggestions never include `rating`, `image`, or `color`.
- `rating` is user-owned.
- `color` is derived/reset from wine type presets.
- Suggestions are always previewed; never apply model output directly.

---

## Current UI and Design Direction

### User validation before publishing UI changes

- For every UI update, render the actual changed interface and embed a screenshot directly in the chat for the user to validate.
- Wait for the user's explicit approval of that visual result before merging or pushing the UI change. Prior approval for another feature or release does not cover a new UI update.
- Prepare the implementation and relevant checks first; keep unapproved changes on a local feature branch.

Mirabelle now uses a warm editorial design language:
- Outer content is usually a large rounded `CardBackground`/cream framed surface.
- Primary accent buttons use `Accent`/terracotta with white text/icons.
- Large page titles and recipe/wine names may use `FontFamily.Serif`; operational labels and metadata stay in app typography.
- Avoid duplicate shell titles. Recipe list, recipe detail/form, wine cellar/detail/form own their in-content headers/actions.
- Avoid nested decorative cards. Use cards for repeated rows/items, dialogs, and actual framed controls.
- Stop reinventing the wheel: before adding new UI code, search for existing components, tokens, and domain helpers that already solve the problem. Reuse them when possible; if a repeated pattern does not have a shared component yet, create one in the appropriate `composeApp` UI/component layer and migrate callers instead of copying local implementations.
- Use real images when available. Missing recipe/wine images use styled placeholders.
- Wine rosé display uses a distinct pink (`#D85C94`) rather than faded red.

Image handling:
- `RemoteImage` has platform-specific actuals and supports overlays/actions used by recipe/wine images.
- Wasm remote images use Coil in the Compose canvas, including authenticated media headers. Keep
  photos in this layer so modal dialogs, clipping and image controls render above them.
- Navigation transitions remain disabled; they were disabled for the former DOM-backed images.
- If adding image overlays/actions, confirm Wasm actual supports them too.

Recipe-specific notes:
- Recipe list cards are horizontal with rounded thumbnails and compact metadata.
- Recipe detail has a hero image with time chip top-left and add-to-shopping chip top-right.
- Step images are small clickable thumbnails; multiple images form a horizontal carousel; opening an image shows a full-screen fit dialog that closes on tapping anywhere.
- Ingredients display capitalizes the first letter for readability.
- Recipe import measurement tokens are user-editable in settings and stored in the DB; defaults seed the list.

Wine-specific notes:
- Wine list cards are horizontal and grouped by active sort. Blank region/vintage groups display “Unspecified region/vintage.”
- Wine detail hides the hero picture section when no picture exists.
- Wine form defaults new organoleptic scores to `0`.
- Wine `region` and `vintage` are optional in UI and server validation.
- When displaying producer/vintage/location, use helper functions in `WineLabels.kt` such as `joinWineParts(...)` and `wineLocationText(...)` to avoid dangling separators.

---

## Design System

Canonical design values are in `brandTokens/src/commonMain/kotlin/com/mirabelle/brand/BrandTokens.kt`.
The existing [Color.kt](composeApp/src/commonMain/kotlin/com/mirabelle/app/theme/Color.kt),
[Type.kt](composeApp/src/commonMain/kotlin/com/mirabelle/app/theme/Type.kt), and `UiTokens.kt` remain
the Compose adapters. See [docs/brand-assets.md](docs/brand-assets.md) for the versioned presentation
asset export used by Mirabelle Cloud; it contains no application source or Compose executable.

**Key colors:**
- `Background` — `#F3ECE0` (warm linen page)
- `CardBackground` — `#FDFBF8` (cards/dialogs)
- `CreamBackground` — `#FAF6F0` (cream panels and fields)
- `Accent` — `#C1613A` (terracotta primary action/accent)
- `AccentLight` — `#F7EDE7`
- `AccentDark` — `#9E4A28`
- `InkPrimary` — `#2A2420`
- `InkSecondary` — `#6B5F56`
- `InkTertiary` — `#A89890`
- `SidebarBg` — `#231F1B`
- `WineRed` — `#7A1818`
- `BorderRule` — `#E0D6CA`

**Typography:** DM Sans is loaded via platform-specific font loading. Use `FontFamily.Serif` sparingly for editorial recipe/wine titles.

**Adaptive layout:** Sidebar navigation at ≥900dp width, bottom bar at <900dp. Implemented in `App.kt` using `WindowAdaptiveInfo`.

---

## UI State Pattern

Screens expose immutable state from their ViewModels, usually as a `StateFlow<XxxUiState>` or `StateFlow<XxxFormState>`.

```kotlin
data class WineFormState(
    val name: String = "",
    val isSaving: Boolean = false,
    val error: UiText? = null,
)
```

Current Compose screens commonly collect state with `collectAsState()` from KMP Compose. Keep state mutations in ViewModels and keep composables mostly declarative.

---

## Deprecated Phase Status

This table is historical only. Do not use it to determine current implementation status.

| Phase | Feature | Status |
|---|---|---|
| Phase 0 | Project scaffold, Nav3, theme, all targets run | **Done** |
| Phase 1 | Recipes: list + detail + ingredient scaling | **Done** |
| Phase 2 | Wine Cellar | **Done** |
| Phase 3 | Shopping List | **Done** |
| Phase 4 | Admin interface | **Done** |
| Phase 5 | Polish, Coil image loading | **Done** |
| Phase 6 | Production deployment | **Done** |

Plans may exist in the [plans/](plans/) directory, but recent code and this file are the source of truth for current behavior.

---

## File Naming Conventions

| Artifact | Convention | Example |
|---|---|---|
| Screen | `XxxScreen.kt` | `RecipeDetailScreen.kt` |
| ViewModel | `XxxViewModel.kt` | `RecipeDetailViewModel.kt` |
| UiState | `XxxUiState.kt` | `RecipeDetailUiState.kt` |
| Use case | `VerbNounUseCase.kt` | `GetRecipeDetailUseCase.kt` |
| DTO | `XxxDto.kt` | `RecipeDto.kt` |
| DAO | `XxxDao.kt` | `RecipeDao.kt` |
| DB Table | `XxxTable.kt` | `RecipesTable.kt` (plural) |
| Route file | `XxxRoutes.kt` | `RecipeRoutes.kt` |
| Placeholder | `XxxPlaceholder.kt` | `WineCellarPlaceholder.kt` |

Package root: `com.mirabelle.app` (composeApp), `com.mirabelle.shared` (shared), `com.mirabelle.server` (server).

---

## What Not to Do

- Do not add local caching or offline state — all data comes from the server (API-first design decision).
- Do not put UI composables in `:shared` — only `:composeApp`.
- Do not copy/paste local UI primitives when an existing component can be reused or generalized.
- Do not put API keys or provider secrets in `:composeApp`, `:shared`, committed resources, or generated frontend bundles.
- Do not add KSP processors without approval — the project intentionally avoids KSP overhead (that's why Koin over kotlin-inject).
- Do not write raw SQL — always use the Exposed DSL.
- Do not skip `spotlessApply` before committing.
- Do not add a dependency without first adding it to `libs.versions.toml`.
- Do not use a Python static server for local Mirabelle testing. Use the Kotlin server (`./gradlew :server:run`) and Wasm dev server (`./gradlew :composeApp:wasmJsBrowserDevelopmentRun`).
- Do not kill unrelated browser processes while testing. If a dev server must be stopped, identify and stop only that server process.
