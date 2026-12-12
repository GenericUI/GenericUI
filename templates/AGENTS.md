# GenericUI — Consumer Project Agent Guide

Rules for AI agents working in this GenericUI + KNode Kotlin Multiplatform application.

## 1. Architecture & Code Discipline
1. **Single `commonMain` & File Layout**: Keep application code in `src/commonMain/kotlin/` (`@AppApplication`, `@MainAppFragment`, `@AppFragment`, `startFragment(...)`). Export at most one public top-level type per `.kt` file named `<TypeName>.kt` (excluding classless `:dsl` files).
2. **Styling, Resources, & Lists**: Define static/state visuals, layout, and animations in `.scss` (`src/commonMain/resources/styles/`) and typed `ComponentStyle` / `ComponentBootstrap` / `CssLength` (zero legacy `UnitNumber`, zero raw CSS string maps outside `:web`). Reference assets via typed `R.*` `ResourceID`s and virtualize large lists with `LazyList` / `LazyGrid`.
3. **Threading & Async I/O**: Perform widget mutations on the UI thread, consumer callbacks on the Logic thread when split, and all I/O non-blocking via `lib/knode` (`KNodePromise<T>` / `suspend`).
4. **Fail Fast & Zero Stubs**: Never swallow errors (`runCatching`, empty `catch`, silent no-ops)—throw typed `GenericUiException` / `KNodeException` subclasses. Never expose `*NativeImpl` internals, add `typealias`/shims, or ship stubs, `TODO()`s, or canned returns.

## 2. Unified `jestElectricRunner` Testing (`knode:jest` Only)
1. **Zero JUnit, `kotlin.test`, Legacy `src/*Test/`, or Direct `RoboElectricRunner`**: Enforced by `verifyGenericUiJestOnlyTests`. Author cross-platform suites in `src/commonJestElectricRunner/kotlin/` and backend-only suites in `src/<target>JestElectricRunner/kotlin/` using `@JestSuite` + `JestElectricRunner.suite(...)`, explicit timeouts, and real assertions.
2. **Android (Internal Robolectric `4.18.1`, SDK 37)**: `jestElectricRunnerAndroid` boots Robolectric internally behind `RoboElectricBootstrapMain`—direct `RoboElectricRunner` / `org.robolectric.*` usage in tests is forbidden; use `roboElectricBridge` in `src/commonJestElectricRunner/kotlin/` or `AndroidJestTestScopeExtensions` in `src/androidJestElectricRunner/kotlin/`.
3. **Web (Swing Alien+NJS WebView)**: `jestElectricRunnerWebJs` and `jestElectricRunnerWebWasmJs` (`jestElectricRunnerWeb`) run inside the Swing WebView test runner (`-PvisualWebTests=true` shows live frames). Pure-KNode submodules use `jest(Platform)(Arch)?` and `verifyKNodeJestOnlyTests`.

## 3. Gradle Commands
- **Inspect & build**: `./gradlew printGenericUiConfig`, `./gradlew generateGenericUiLaunchers`, `./gradlew development<Backend>` / `production<Backend>` (`Windows`, `Mac`, `LinuxGtk`, `LinuxKde`, `Swing`, `Android`, `Ios`, `Ipados`, `Web`), `./gradlew packageAll` / `packageDevelopmentAll`.
- **Test & verify**: `./gradlew jestElectricRunner` (all enabled host backends), `./gradlew jestElectricRunnerSwing`, `./gradlew jestElectricRunnerWindowsX64 -PvisualOnWindows=true|false`, `./gradlew jestElectricRunnerMacosArm64`, `./gradlew jestElectricRunnerLinux{Gtk,Kde}{X64,Arm64}`, `./gradlew jestElectricRunnerCurses`, `./gradlew jestElectricRunnerAndroid`, `./gradlew jestElectricRunner{Ios,Ipados}SimulatorArm64`, `./gradlew jestElectricRunnerWeb` (`jestElectricRunnerWebJs`, `jestElectricRunnerWebWasmJs`), `./gradlew jestElectricRunnerCoverageReport -PkjestCoverage=true`, `./gradlew verifyGenericUiJestOnlyTests` (JUnit XML reports in `build/test-results/<taskName>/`).
