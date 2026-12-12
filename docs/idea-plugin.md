# GenericUI IntelliJ IDEA Plugin Guide (`:idea-plugin`)

The `:idea-plugin` module (`idea-plugin/`) provides an IntelliJ IDEA integration for scaffolding new `GenericUI` multiplatform projects with the single-`commonMain` `@MainAppFragment` architecture and managing target backends, extensions, window policies, and icons in existing projects using interactive dialogs.

---

## Navigation & Related Documentation

- **Root Repository**: [GenericUI README](../README.md) | [Master Documentation Index](README.md) | [Idea Plugin README](../idea-plugin/README.md)
- **Fragments, Windows, & Application**: [Fragments & Windows Guide (`fragments-and-windows.md`)](fragments-and-windows.md) | [Application & BackendTarget Guide (`application.md`)](application.md) | [iPadOS Guide (`ipados.md`)](ipados.md)
- **Gradle & SourceSets**: [Gradle Plugin Guide (`gradle-plugin.md`)](gradle-plugin.md) | [Hierarchical SourceSet Setup (`sourcesets.md`)](sourcesets.md)
- **Backends & Extensions**: [Platform Backends Guide (`backends.md`)](backends.md) | [First-Party Extensions Guide (`extensions.md`)](extensions.md) · [Gamepad (`gamepad.md`)](gamepad.md) · [Game Engines (`game-engines.md`)](game-engines.md)

---

## 1. Key Capabilities

1. **Zero-Boilerplate Single-`commonMain` Project Scaffolding (`GenericUI.NewProject`)**:
   - Generates a clean `build.gradle.kts` with `id("com.nexustools.genericui")` (and `id("com.nexustools.genericui.settings")` in `settings.gradle.kts`), configuring `app`, `window` (optional `alwaysOnTop`, `aspectRatio`), `theme { mode = "auto" }`, Apple icons (`appleIcon`, `macos { icon(...) }`, `ios { icon(...) }`, `ipados { icon(...) }`), `backends`, `extensions`, and `styles { globalStyleSheet = "styles/main.scss" }`, plus `@MainAppFragment` `MainFragment.kt` and `JestElectricRunner` `MainFragmentTest.kt`.
   - Generates `bootstrap { ... }` / `style { ... }` builders when `dsl()` (`:extensions:ui:dsl`) is checked, or `getBootstrap().apply { ... }` / `getStyle().apply { ... }` accessors otherwise.
   - No manual platform source sets or per-backend `main()` files are generated; the Gradle plugin generates all 10 platform launchers in `build/generated/genericui/` at build time.
2. **Interactive Target Backend Checkboxes (`GenericUiTargetCheckboxPanel` & `GenericUiTargetBackend`)**:
   - **Desktop Targets**: Windows (`windows`), macOS (`macos`), Linux GTK4 (`gtk`), Linux KDE (`kde`), and Java Swing (`swing`, with sub-checkboxes for LWJGL OpenGL ES & Vulkan), plus `:curses` (`curses()`) in Gradle/project configs.
   - **Mobile Targets**: Android (`android`), iOS (`ios` — iPhone), and **iPadOS (`ipados` — iPad)**.
   - **Web Targets**: Web (`web` — dual Kotlin/Wasm primary + Kotlin/JS IR fallback).
   - **Quick-Select Preset Buttons**: `"All Except Swing"`, `"Desktop Only (No Swing)"`, `"Mobile Only"`, `"Apple Only"`, `"Select All"`, `"Clear All"`.
3. **Transitive Extension Checkboxes (`GenericUiExtensionModule` — Categorized Extensions Across 7 Categories)**:
   - Interactive checkboxes across all **7** categories (`Graphics`, `Physics`, `Game & Input`, `Media`, **`Data`**, **`System`**, `UI`):
     - **Graphics**: `gpu`, `imageProcessing`, `svg` *(with `:dsl`, `:alien`, `:remote` companion metadata)*, `canvas2d` *(with `:dsl`, `:alien`, `:remote`)*, `canvas3d` *(with `:dsl`, `:alien`, `:remote`)*, `threeJs` (plus `gpuProcess` in Gradle DSL)
     - **Physics**: `box2d`, `box3d`
     - **Game & Input**: `gamepad`, `engine`, `engine2d`, `engine3d`
     - **Media**: `media` *(with `:dsl`, `:alien`, `:remote`)*, `mediaControls`
     - **Data**: `schema` (`:extensions:data:schema` — declarative `ObjectSchema` / `SchemaForm` + wiring `schema()` in `build.gradle.kts` for `:gradle-plugin` `@SchemaData` descriptor codegen via `generateGenericUiSchemas`)
     - **System**: `serviceWorker` (`:extensions:system:serviceworker` — background runtime + `knode:extensions:ipc` auto-requirement + `@MainServiceWorker` validation and `@ServiceWorkerMessage` codec generation), plus `daemonGui` in Gradle DSL
     - **UI**: `dsl`, `overlay`, `pip`, `alien`, `webView`, `wysiwyg` (`:extensions:ui:wysiwyg` — pure GenericUI editor), `codeEditor` (`:extensions:ui:codeeditor` -> `wysiwyg`), `aiChat` (plus `webViewDevTools` and `remote` in Gradle DSL)
   - Checking a dependent extension (e.g., `engine3d`, `box3d`, `media` $\rightarrow$ `overlay` + `schema`, `aiChat` $\rightarrow$ `codeEditor` $\rightarrow$ `wysiwyg`, or `webView`) automatically checks its required transitive extensions (and KNode extensions such as `knode:extensions:ipc`, `knode:extensions:htmlparser`, `knode:extensions:websockets` via `autoRequiredKNodeExtensions()`), and automatically resolves active `:dsl` (`17` modules) and `:alien` (`4` modules: `svg:alien`, `canvas2d:alien`, `canvas3d:alien`, `media:alien`) companion Gradle paths.
4. **Starter Project Templates (`GenericUiProjectTemplateType` & Dynamic Extension Templates)**:
   - Core templates: `STANDARD_FRAGMENT` (`@MainAppFragment` with `FragmentHostFragment` and `TitleBar`) and `WIZARD_PAGE_SYSTEM` (`CenteredMenuPageFragment` & `ValidatedStepPageFragment`).
   - Extension-contributed templates discovered dynamically from `META-INF/genericui/extensions/*.json` (`DockWorkspaceFragment`, `OverlayDockWorkspaceFragment`, `HybridColumnFragment`, `Game2DCanvasHost`, `Game3DCanvasHost`, etc.).
5. **Live `build.gradle.kts` Inspector & In-Place Updater (`GenericUiBuildFileInspector` & `GenericUI.ManageTargets`)**:
   - Parses an existing project's `build.gradle.kts` (`app`, `application`, `window`, `theme`, `backends`, Apple icons, `graphics`, `extensions` including `schema()` and `serviceWorker()`, `styles`, `testing`), pre-populates checkboxes in `Tools -> GenericUI -> Manage GenericUI Targets & Extensions...`, and updates `build.gradle.kts` cleanly in place so `@SchemaData`, `@MainServiceWorker`, and `@ServiceWorkerMessage` Gradle codegen/validation tasks activate automatically when selected. *(Note: compile-time annotation validation and codegen run in `:gradle-plugin` tasks `generateGenericUiSchemas` / `generateGenericUiServiceWorkerCodecs` rather than custom PSI `LocalInspectionTool` editor inspections inside `:idea-plugin`.)*
