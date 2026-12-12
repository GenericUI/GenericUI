# GenericUI IntelliJ IDEA Plugin (`idea-plugin`)

IntelliJ IDEA plugin and project scaffolding toolkit for creating and managing **GenericUI** Kotlin Multiplatform applications.

## Features

1. **New GenericUI Project Wizard (`GenericUI.NewProject`)**
   - Scaffolds a single-`commonMain` Kotlin Multiplatform project applying `id("com.nexustools.genericui.settings")` in `settings.gradle.kts` and `id("com.nexustools.genericui")` in `build.gradle.kts` across the core modules (`:common`, `:system`, `:jvm`, `:apple`, `:desktop`, `:mobile`, `:web`, and `:tests` `JestElectricRunner`).
   - Supports all 9 target backends (`windows`, `macos`, `gtk`, `kde`, `swing`, `android`, `ios`, `ipados`, `web`) with quick presets (`All Except Swing`, `Desktop Only (No Swing)`, `Mobile Only`, `Apple Only`, `Select All`, `Clear All`).
   - Defaults framework workspace paths from `GENERICUI_HOME` / `KNODE_HOME` environment variables (or blank `""` when unset).
   - Provides core `GenericUiProjectTemplateType` templates (`STANDARD_FRAGMENT`, `WIZARD_PAGE_SYSTEM`) and dynamically merges starter templates, starter snippets, and companion files contributed by discovered extension descriptors (`META-INF/genericui/extensions/*.json`).
   - Generates `@MainAppFragment`-annotated `MainFragment.kt` in `src/commonMain/kotlin/<package>/MainFragment.kt`, a `@JestSuite` `MainFragmentTest.kt` `JestElectricRunner.suite(...)` suite in `src/commonJestElectricRunner/kotlin/<package>/MainFragmentTest.kt` (zero JUnit / `kotlin.test` / direct `RoboElectricRunner` or `org.robolectric.*`), `src/commonMain/resources/styles/main.scss`, and the consumer `AGENTS.md` guide at the project root.

2. **Metadata-Driven Extension Catalog (`GenericUiExtensionCatalog`)**
   - Discovers GenericUI extensions dynamically from `META-INF/genericui/extensions/*.json` across bundled classpath resources, the configured GenericUI workspace (`genericUiLibPath`), and project-local descriptor directories.
   - Resolves transitive extension dependencies, companion modules (`:dsl`, `:alien`, `:remote`, `:webview`), and auto-required KNode extensions declaratively.
   - Strictly gates `graphics { ... }` bundling options and `swing { useLwjglGL; useVulkan }` (`Canvas3D GL` / `Canvas3D VK`) checkboxes on whether `:extensions:graphics:gpu` or `:extensions:graphics:canvas3d` is active.

3. **Manage GenericUI Targets & Extensions Dialog (`GenericUI.ManageTargets`)**
   - Inspects an existing project's `build.gradle.kts` (`app`, `application`, `window`, `theme`, `backends`, `macos`/`ios`/`ipados` icons, `graphics`, `extensions`, `knode`, `styles`, `testing`) via `GenericUiBuildFileInspector`.
   - Parses `extensions { ... }` into generic `ExtensionSelection` entries, `custom(":...")` module paths, configured blocks, and verbatim unknown/third-party statements so updating `build.gradle.kts` in-place never silently drops custom or third-party extensions.

## Generated `genericui { ... }` DSL Example (Plain Core UI)

```kotlin
genericui {
    app {
        id = "com.example.myapp"
        name = "MyApp"
        version = "1.0.0"
    }
    application {
        baseName = "MyApp"
    }
    theme {
        mode = "auto"
    }
    backends {
        allExceptSwing()
    }
    knode {
        modules {
            lazyLoadModules = false
        }
    }
    styles {
        compileSass = true
        globalStyleSheet = "styles/main.scss"
        sourceDir = "src/commonMain/resources/styles"
    }
    testing {
        enabled = true
    }
}
```
