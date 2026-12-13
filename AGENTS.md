# Mirabelle agent guide

## Protect user data

- Make breaking changes only when the requested work requires them. For schema and data changes,
  specify a migration, compatibility or restore plan. Follow [data lifecycle](docs/data-lifecycle.md).
- Never delete or reset user or production data. Limit test resets to disposable local databases.
  Verify storage, backup, restore and release changes with the production checks before shipping.
- The server owns application data. Do not add local caching or offline state.

## Work across modules

- Keep Compose screens in `:composeApp` and the Android shell in `:androidApp`. Keep immutable
  state in ViewModels. Expose a `StateFlow` and collect it in the screen.
- Use this path for data changes. Screen → ViewModel → use case → repository → HTTP → route → DAO.
  Define serializable [DTOs](shared/src/commonMain/kotlin/com/mirabelle/shared/dto), repositories,
  Ktor clients and use cases in `:shared`. Keep HTTP engines in the platform source sets.
- Register singletons and use case factories in [SharedModule.kt](shared/src/commonMain/kotlin/com/mirabelle/shared/di/SharedModule.kt).
  Inject use cases through ViewModel constructors. Register ViewModels in
  [AppModule.kt](composeApp/src/commonMain/kotlin/com/mirabelle/app/di/AppModule.kt).
  Keep `ApiBaseUrl` distinct from route strings. Set `AndroidConnection.apiBaseUrl` before Koin starts.
- Keep HTTP serving, persistence and provider integrations in `:server`. Register tables in
  `DatabaseFactory.kt` and [routes](server/src/main/kotlin/com/mirabelle/server/routes) in
  `Application.kt`. Use the Exposed DSL. Do not write raw SQL.
- Follow the file naming conventions in each module. Use a verb and noun for use case names.
  See [seed data](scripts/seed_random_data.py) for example requests.
- Keep provider calls on the server. Never put secrets in clients, committed resources, logs
  or generated bundles. Environment settings take precedence over local properties.
  Sanitize provider errors. See [AI configuration](README.md#ai-provider-configuration).
- Preview wine suggestions before applying them. Keep ratings under user control. Derive color
  from the wine type. Exclude rating, image and color from suggestions. Use the built-in AI flow.

## UI review and behavior

- Prepare each UI change and its checks on a local feature branch. Render the actual interface
  and embed a screenshot directly in the chat. Wait for explicit visual approval before merging
  or pushing. Approval of an earlier change does not apply.
- Use Navigation 3 with an app-owned back stack. Add destinations in
  [Routes.kt](composeApp/src/commonMain/kotlin/com/mirabelle/app/navigation/Routes.kt) and
  `AppNavHost.kt` with `entryProvider`. Add tabs to `TopLevelDestination`. Use stable Koin keys
  for each detail and form route, including new items. Keep `NavDisplay` transitions disabled.
- Reuse existing components and domain helpers. Use [brand tokens](docs/brand-assets.md)
  through `Color.kt`, `Type.kt` and `UiTokens.kt`. Keep DM Sans for controls and metadata.
  Reserve serif type for large titles. Use cream surfaces and white content on accent buttons.
  Avoid duplicate headers and nested decorative cards. Check sidebar and bottom navigation.
- Use `RemoteImage` and styled placeholders. Keep Wasm images and overlays on the Compose canvas.
  Preserve [authenticated media handling](docs/client-security.md). Check clipping, actions and dialogs.
- Keep horizontal recipe cards, the time and shopping actions on detail images, and step image
  carousels with a full-screen tap-to-close preview. Capitalize ingredient labels.
  Keep measurement tokens editable in settings and stored in the database.
- Group horizontal wine cards by the selected sort. Use the unspecified group for a missing
  region or vintage. Both fields are optional. Use `WineLabels.kt` for combined labels.
  Hide empty detail photos. Start new sensory scores at zero. Use `#D85C94` for rosé.

## Build and verification

- Follow [local development](README.md#local-development) and [Android configuration](docs/release-checklist.md#android-release).
  Use the Kotlin server and Wasm dev server. Do not use a Python static server.
  Stop only processes that you started for this task.
- Add dependencies to [the version catalog](gradle/libs.versions.toml) first. Do not add KSP
  processors without approval. Use `versionCatalogUpdate` only for intentional updates.
- Run `./gradlew spotlessApply` before committing. Keep trailing commas and the pinned ktfmt style.
- Run the [compiler checks and production gate](README.md#verification). Test behavior separately.
  Use `:shared:jvmTest` for portable checks and `:shared:allTests` for broader coverage on macOS
  when the native toolchain is available. See the [release checklist](docs/release-checklist.md).
