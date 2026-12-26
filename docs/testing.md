# GenericUI Testing Suite Guide (`:tests` & `JestElectricRunner`)

> **Root Repository**: [**GenericUI (`../README.md`)**](../README.md) | **Master Docs Index**: [**`docs/README.md`**](./README.md)  
> **Related Guides**: [Tests Module README (`../tests/README.md`)](../tests/README.md) · [`JestElectricRunner` API (`../tests/docs/jest-electric-runner.md`)](../tests/docs/jest-electric-runner.md) · [Platform Test Runners (`../tests/docs/platform-test-runners.md`)](../tests/docs/platform-test-runners.md) · [Hierarchical SourceSets (`sourcesets.md`)](./sourcesets.md) · [Gradle Plugin (`gradle-plugin.md`)](./gradle-plugin.md)

`GenericUI` includes a first-party cross-platform UI testing framework—**`JestElectricRunner`**—consolidated into the single multiplatform **`:tests`** module ([`tests/build.gradle.kts`](../tests/build.gradle.kts)) paired with the isolated JVM Swing WebView runner **`:tests:web-runner`** ([`tests/web-runner/build.gradle.kts`](../tests/web-runner/build.gradle.kts)), powered by **`lib/knode`'s `:jest` (`com.nexustools.knode.jest`) engine with zero JUnit or `kotlin.test` dependencies**.

It combines **Jest-style BDD syntax** (`@JestSuite`, `JestElectricRunner.suite(...)`, `describe`, `beforeAll`, `afterAll`, `beforeEach`, `afterEach`, `it`, `test`, `expect`, `expectNode`, `fakeTimers`) with **Robolectric-style UI controllers** (`launchApp`, `launchFragment`, `RoboAppController`, `RoboFragmentController`, `RoboNodeInteraction`, `RoboComponentExpectation`) across all Kotlin targets and all **10 UI backends** (plus `:curses` terminal drivers and `:tools:alien-parity-harness`).

---

## 1. Unified `jestElectricRunner(Platform)(Arch)?` Task Matrix

Projects applying `id("com.nexustools.genericui")` (consumer applications and all 20 examples) author UI suites in `src/commonJestElectricRunner/kotlin` (and optional target-specific `src/<target>JestElectricRunner/kotlin`, such as `src/androidJestElectricRunner/kotlin`) using `@JestSuite` + `JestElectricRunner.suite(...)`, exposing canonical **`jestElectricRunner(Platform)(Arch)?`** Gradle verification tasks configured by `GenericUiJestRunnerConfigurator`, automatically disabling and hiding all legacy `test*` / `jvmTest` / `allTests` / `testAndroidHostTest` targets and emitting standard JUnit XML reports under `build/test-results/<taskName>/TEST-*.xml`:

| Backend / Role | Leaf Task(s) | Aggregate Task | Runner & Environment Behavior |
| :--- | :--- | :--- | :--- |
| **All Enabled Host Targets** | All host-runnable `jestElectricRunner*` tasks | `jestElectricRunner` | Runs all enabled UI test tasks runnable on the current host OS/arch |
| **Policy Guard** | `verifyGenericUiJestOnlyTests` | — | Fails if any `*JestElectricRunner/` or `*Test/` source set imports `kotlin.test.`, `org.junit`, `org.robolectric.*`, or `RoboElectricRunner` (plus anti-cheat checks) |
| **Coverage** | `jestElectricRunnerCoverageReport`, `jestElectricRunnerCoverageReportMerged` | — | JaCoCo `0.8.16` XML/CSV across JVM Swing & Android + V8/CDP LCOV (`-PkjestCoverage=true` or `coverage = true`); optional Kotlin/Native LLVM LCOV (`-PkjestNativeCoverage=true`) |
| **Desktop JVM (Swing)** | `jestElectricRunnerSwing` | `jestElectricRunnerSwing` | `SwingJestElectricRunnerNativeImpl`, injects `-Dgenericui.appDescriptorClass=<genPkg>.GeneratedSwingAppDescriptor`, JNI `java.library.path`, `GENERICUI_SWING_BACKEND=true` |
| **Desktop Native Windows** | `jestElectricRunnerWindowsX64` | `jestElectricRunnerWindows` | Native Windows `kexe` runner (`WindowsVisualAppRunnerNativeImpl`) with `-PvisualOnWindows=true\|false` (`GENERICUI_VISUAL_TEST=1\|0`) |
| **Desktop Native macOS** | `jestElectricRunnerMacosArm64`, `jestElectricRunnerMacosX64` | `jestElectricRunnerMacos` | `MacosJestElectricRunnerNativeImpl`, enforces `GENERICUI_MACOS_ACTIVATION_POLICY=accessory` dock isolation (`GENERICUI_VISUAL_TEST=0`) |
| **Desktop Native Linux GTK4** | `jestElectricRunnerLinuxGtkX64`, `jestElectricRunnerLinuxGtkArm64` | `jestElectricRunnerLinuxGtk` | `GtkJestElectricRunnerNativeImpl`, sets `GENERICUI_LINUX_BACKEND=gtk` |
| **Desktop Native Linux KDE** | `jestElectricRunnerLinuxKdeX64`, `jestElectricRunnerLinuxKdeArm64` | `jestElectricRunnerLinuxKde` | `KdeJestElectricRunnerNativeImpl`, sets `GENERICUI_LINUX_BACKEND=kde` |
| **Desktop Native Linux All** | — | `jestElectricRunnerLinux` | Runs enabled GTK4 + KDE tasks |
| **Terminal Curses** | `jestElectricRunnerCursesJvm`, `jestElectricRunnerCursesWindowsX64`, `jestElectricRunnerCursesLinuxX64`, `jestElectricRunnerCursesLinuxArm64`, `jestElectricRunnerCursesMacosArm64` | `jestElectricRunnerCurses` | Sets `GENERICUI_CURSES_BACKEND=true` |
| **Mobile Android** | `jestElectricRunnerAndroid` | `jestElectricRunnerAndroid` | Boots internal `RoboElectricBootstrapMain` inside Robolectric `4.18.1` `AndroidSandbox` (Android SDK `37`) and `-Dgenericui.appDescriptorClass=...` |
| **Mobile iOS** | `jestElectricRunnerIosSimulatorArm64`, `jestElectricRunnerIosArm64`, `jestElectricRunnerIosX64` | `jestElectricRunnerIos` | `IosJestElectricRunnerNativeImpl`, sets `GENERICUI_APPLE_MOBILE_TARGET=ios` |
| **Mobile iPadOS** | `jestElectricRunnerIpadosSimulatorArm64`, `jestElectricRunnerIpadosArm64` | `jestElectricRunnerIpados` | `IpadosJestElectricRunnerNativeImpl`, sets `GENERICUI_APPLE_MOBILE_TARGET=ipados` |
| **Web (Swing Alien+NJS)** | `jestElectricRunnerWebJs`, `jestElectricRunnerWebWasmJs` | `jestElectricRunnerWeb` | Runs `:tests:web-runner` (`SwingWebViewTestRunnerMain`) via `GenericUiSwingWebViewTestTask` against separated `test-js/` & `test-wasm/` bundles with strict runtime pinning |

> [!NOTE]
> **Library Modules (`:tests`, `:common`, `:jvm`, `:apple`, etc.) vs. Consumer Apps**: Core library modules that apply `id("com.nexustools.knode.jest")` directly (without `com.nexustools.genericui`) expose KNode's `jest(Platform)(Arch)?` tasks (`jestJvm`, `jestAndroid`, `jestWindowsX64`, `jestLinuxX64`, `jestMacosArm64`, `jestIosSimulatorArm64`, `jestWebJs`, `jestWebWasmJs`, `jest`, `jestCoverageReport`, and `verifyKNodeJestOnlyTests`).

---

## 2. Consolidated `:tests` & `:tests:web-runner` Architecture

`:tests` is a single multiplatform KMP module whose internal source sets mirror GenericUI's [SourceSet Hierarchy](./sourcesets.md):

| Module / Source Set | Linked Core Module | Key Runner & Verification Classes |
| :--- | :--- | :--- |
| **`commonMain` / `commonJestElectricRunner`** | `:common` | [`JestElectricRunner`](../tests/src/commonMain/kotlin/com/nexustools/genericui/tests/JestElectricRunner.kt), [`JestSuiteScope`](../tests/src/commonMain/kotlin/com/nexustools/genericui/tests/JestSuiteScope.kt), [`JestTestScope`](../tests/src/commonMain/kotlin/com/nexustools/genericui/tests/JestTestScope.kt), [`RoboElectricPlatformBridge`](../tests/src/commonMain/kotlin/com/nexustools/genericui/tests/RoboElectricPlatformBridge.kt), `JestSuspendRunner`, `JestExpectation`, [`RoboAppController`](../tests/src/commonMain/kotlin/com/nexustools/genericui/tests/RoboAppController.kt), [`RoboFragmentController`](../tests/src/commonMain/kotlin/com/nexustools/genericui/tests/RoboFragmentController.kt), [`RoboNodeInteraction`](../tests/src/commonMain/kotlin/com/nexustools/genericui/tests/RoboNodeInteraction.kt), `RoboComponentTreeFinder`, and the 12 modular `JestElectric*RenderUtil` snapshot utilities. |
| **`systemMain`** | `:system` | Non-web Blink style/layout verification & shared system test helpers. |
| **`desktopMain` / `nativeDesktopMain`** | `:desktop` | [`DesktopSharedRunnerNativeImpl`](../tests/src/nativeDesktopMain/kotlin/com/nexustools/genericui/tests/desktop/DesktopSharedRunnerNativeImpl.kt) shared native desktop window & event pumping harness. |
| **`jvmAndAndroidMain`** | `:jvm` | Shared JVM & Android screenshot/filesystem host test helpers ([`JestScreenshotHostIo`](../tests/src/jvmAndAndroidMain/kotlin/com/nexustools/genericui/tests/JestScreenshotHostIo.kt)). |
| **`mingwMain` / `mingwX64Test`** | `:desktop` (`mingwMain`) | [`WindowsVisualAppRunnerNativeImpl`](../tests/src/mingwMain/kotlin/com/nexustools/genericui/tests/windows/WindowsVisualAppRunnerNativeImpl.kt) — launches a **real onscreen Win32 window** (`PrintWindow(..., PW_RENDERFULLCONTENT)` retained `HWND` capture) when `visualOnWindows = true` (`-PvisualOnWindows=true`), or runs fast headless Win32/`ComCtl32 v6`/Direct2D verification (`-PvisualOnWindows=false`). |
| **`macosMain` / `macosArm64Test`** | `:desktop` + `:apple` | [`MacosJestElectricRunnerNativeImpl`](../tests/src/macosMain/kotlin/com/nexustools/genericui/tests/macos/MacosJestElectricRunnerNativeImpl.kt) for AppKit `NSWindow` / `NSView` retained widget capture (`cacheDisplayInRect:toBitmapImageRep:`) with `Accessory` dock isolation. |
| **`linuxMain` / `linuxTest`** | `:desktop` (`linuxMain`) | Co-hosts **`GtkJestElectricRunnerNativeImpl`** (`GtkJestElectricBootstrap`, capturing retained GTK4 `GtkWidget*` surfaces via `GtkWidgetPaintable` + `GskRenderer`) and **`KdeJestElectricRunnerNativeImpl`** (`KdeJestElectricBootstrap`, capturing retained KDE `KF6` + `Breeze` `QWidget*` surfaces via `QWidget::render`) inside [`LinuxGtkAndKdeRunnerTest`](../tests/src/linuxTest/kotlin/com/nexustools/genericui/tests/linux/LinuxGtkAndKdeRunnerTest.kt). |
| **`jvmMain` / `swingJestElectricRunner`** | `:desktop` (`jvmMain`) + `:jvm` | [`SwingJestElectricRunnerNativeImpl`](../tests/src/jvmMain/kotlin/com/nexustools/genericui/tests/swing/SwingJestElectricRunnerNativeImpl.kt) (pumps AWT/Swing EDT `EventQueue`, captures `BufferedImage` trees, and loads `GeneratedSwingAppDescriptor`). |
| **`:curses` (`commonJestElectricRunner`)** | `:curses` + `:system` | `CursesLauncher.launchHeadless(...)` + `CursesHeadlessTerminalDriver` (headless VT100 cell/pixel-surface verification). |
| **`mobileMain`** | `:mobile` | [`MobileSharedRunnerNativeImpl`](../tests/src/mobileMain/kotlin/com/nexustools/genericui/tests/mobile/MobileSharedRunnerNativeImpl.kt) shared posture & mobile lifecycle harness. |
| **`androidMain` / `androidJestElectricRunner`** | `:mobile` + `:jvm` | Internal [`RoboElectricBootstrapMain`](../tests/src/androidMain/kotlin/com/nexustools/genericui/tests/android/RoboElectricBootstrapMain.kt), [`RoboElectricRunner`](../tests/src/androidMain/kotlin/com/nexustools/genericui/tests/android/RoboElectricRunner.kt), [`RoboElectricContext`](../tests/src/androidMain/kotlin/com/nexustools/genericui/tests/android/RoboElectricContext.kt), [`AndroidJestTestScopeExtensions`](../tests/src/androidMain/kotlin/com/nexustools/genericui/tests/android/AndroidJestTestScopeExtensions.kt), and `RoboElectricJestEnvironment`. |
| **`iosMain` / `iosTest`** | `:mobile` + `:apple` | Co-hosts both **`IosJestElectricRunnerNativeImpl`** (`BackendTarget.IOS`) and **`IpadosJestElectricRunnerNativeImpl`** (`BackendTarget.IPadOS` Stage Manager / `UIMenuSystem`, tested in `IosAndIpadosJestElectricRunnerTest`). |
| **`webMain` / `jsMain` / `wasmJsMain`** | `:web` | [`WebJestElectricRunnerNativeImpl`](../tests/src/webMain/kotlin/com/nexustools/genericui/tests/web/WebJestElectricRunnerNativeImpl.kt), [`WebJestElectricBootstrap`](../tests/src/webMain/kotlin/com/nexustools/genericui/tests/web/WebJestElectricBootstrap.kt), and `WebTestHostBridge` (`jsMain` & `wasmJsMain`) talking to `window.genericUiTest` and `window.genericUi.callCommunicationFunction(...)`. |
| **`:tests:web-runner`** | `:tests`, `:desktop`, `:extensions:ui:webview`, `:extensions:ui:alien` | [`SwingWebViewTestRunnerMain`](../tests/web-runner/src/main/kotlin/com/nexustools/genericui/tests/webrunner/SwingWebViewTestRunnerMain.kt), `WebTestStaticHttpServer`, `WebTestBridgeProtocol`, `WebTestExecutionSession`, and `WebTestCliOptions` driving `SwingAlienNjsWebViewImpl` and emitting JUnit XML. |

---

## 3. Android `RoboElectricBootstrapMain`, `roboElectricBridge`, & `AndroidJestTestScopeExtensions`

On Android (`jestElectricRunnerAndroid` / `:tests:jestAndroid`), internal **`RoboElectricBootstrapMain`** boots Robolectric `4.18.1` (`AndroidSandbox` at SDK `37`, excluding `org.jacoco`, `javax.xml`, `org.w3c`, and `org.xml` from sandbox acquisition so JaCoCo `0.8.16` coverage and XML serialization never split classloaders), installs `GenericUiAppDescriptor` providers/resources inside the sandbox, and executes every unified `commonJestElectricRunner` and `androidJestElectricRunner` `@JestSuite` against real Android `View` hierarchies, `ActivityController<Activity>`, main `Looper`, `Bitmap`/`Canvas` rasterization, and Robolectric `Shadow*` APIs. Tests must **not** reference `RoboElectricRunner` or `org.robolectric.*` directly (enforced by `verifyGenericUiJestOnlyTests`):

- **From `src/commonJestElectricRunner/kotlin` (Cross-Platform Portable)**: Use `isAndroidRoboElectric`, `roboElectricBridge: RoboElectricPlatformBridge?`, and `configurePlatformDisplay(widthPx, heightPx, densityDpi, darkMode)`:
  - `roboElectricBridge` exposes `setQualifiers(...)`, `setNightMode(...)`, `setDisplayMetrics(...)`, `grantPermissions(...)`, `denyPermissions(...)`, `getNextStartedActivityAction()`, `getBroadcastActions()`, `getShownToastMessages()`, `dumpNativeViewTree()`, and `idleMainLooper(durationMs)`.
  - `configurePlatformDisplay(...)` translates cleanly across Android (via internal Robolectric context), Desktop/Swing (window size + `ThemeMode`), and Web (`window.genericUiTest.resizeViewport` + `setColorScheme`).
- **From `src/androidJestElectricRunner/kotlin` (Android-Specific Robolectric Tests)**: Use [`AndroidJestTestScopeExtensions`](../tests/src/androidMain/kotlin/com/nexustools/genericui/tests/android/AndroidJestTestScopeExtensions.kt) (`androidApplicationContext()`, `androidActivity()`, `androidRootContainer()`, `materializeAndroidView()`, and `AndroidJestTestSupport`) alongside `roboElectricBridge` without importing `org.robolectric.*` or `RoboElectricRunner` directly.

---

## 4. WebView-Backed Swing Web Test Runner (`:tests:web-runner`)

Browser tests (`jestElectricRunnerWebJs`, `jestElectricRunnerWebWasmJs`, and aggregate `jestElectricRunnerWeb`) execute inside the JVM **`:tests:web-runner`** module (`SwingWebViewTestRunnerMain`) backed by `SwingAlienNjsWebViewImpl`:

1. **Separated JS-IR & WasmJS Test Distributions**: `GenericUiWebDistributionTask` stages non-colliding `test-js/` (`<base>-test.js`) and `test-wasm/` (`<base>-test.wasm-loader.mjs` + `<base>-test.wasm`) bundles alongside `test-harness.html`.
2. **Strict Runtime Pinning (Zero Fallback)**: `jestElectricRunnerWebJs` passes `--runtime=js` and verifies `activeRuntime == "js"`; `jestElectricRunnerWebWasmJs` passes `--runtime=wasmJs`, genuinely executes compiled Kotlin/Wasm (`wasmJs`) WasmGC + Exception Handling + `wasm:js-string` binaries inside NJS, and verifies `activeRuntime == "wasmJs"` with zero silent fallback to JS-IR. `jestElectricRunnerWeb` runs both and fails if either fails or emits empty/invalid JUnit XML.
3. **`window.genericUiTest` Guest Bridge**: `WebTestBridgeProtocol` injects `window.genericUiTest` (`selectRuntime`, `getRequestedRuntime`, `setActiveRuntime`, `getActiveRuntime`, `listSuites`, `runSuites`, `reportRunStart`, `reportSuiteStart`, `reportTestStart`, `reportTestResult`, `reportSuiteFinish`, `reportRunComplete`, `captureScreenshot`, `captureScreenshotPng`, `dispatchPointer`, `dispatchWheel`, `dispatchKey`, `resizeViewport`, `setColorScheme`, `getDomMetrics`) wired over `window.genericUi.callCommunicationFunction("genericui.test.*", ...)`.
4. **Headless vs. Live Visual Mode & JUnit XML**: Runs headless via `*Smart` IPC by default (pass `-PvisualWebTests=true` or `-PvisualOnWindows=true` for a visible `JFrame`), serves assets via `WebTestStaticHttpServer` (`127.0.0.1:0` with COOP/COEP headers), and writes `build/test-results/jestElectricRunnerWeb{Js,WasmJs}/TEST-*.xml` via `JestJUnitXmlReporter`.

---

## 5. Consumer Workflow & Common Gradle Commands

Consumer apps and examples write UI tests once in `src/commonJestElectricRunner/kotlin` (and optional target-specific `src/<target>JestElectricRunner/kotlin`, e.g., `src/androidJestElectricRunner/kotlin`). Setting `enableRawJestTasks = true` opts into D4 dual-tree mode, registering both `jestElectricRunner*` (`commonJestElectricRunner`) and raw KNode `jest*` (`commonJest`) tasks. Configure `testing { ... }` in `build.gradle.kts`:

```kotlin
genericui {
    testing {
        enabled = true
        visualOnWindows = true   // Override with -PvisualOnWindows=false for headless Windows runs
        visualWebTests = false   // Override with -PvisualWebTests=true for live Swing WebView frames
        enableRawJestTasks = false // Set true for D4 dual-tree (both jestElectricRunner* and raw jest*)
        testTimeoutSeconds = 120L
        perTestTimeoutMs = 15_000L
    }
}
```

### Running Linux GTK4 / KDE Tests from macOS OrbStack (XQuartz) or Offscreen Qt

```bash
export DISPLAY=host.orb.internal:0   # Or QT_QPA_PLATFORM=offscreen for headless KDE tests
./gradlew jestElectricRunnerLinuxGtkX64 jestElectricRunnerLinuxKdeX64
```

### Common Verification Commands

```bash
# Consumer apps & examples (GenericUI plugin):
./gradlew jestElectricRunner
./gradlew jestElectricRunnerSwing jestElectricRunnerAndroid jestElectricRunnerWindowsX64 -PvisualOnWindows=false
./gradlew jestElectricRunnerMacosArm64 jestElectricRunnerLinux jestElectricRunnerCurses
./gradlew jestElectricRunnerWebJs jestElectricRunnerWebWasmJs jestElectricRunnerWeb
./gradlew verifyGenericUiJestOnlyTests
./gradlew jestElectricRunnerCoverageReport -PkjestCoverage=true
./gradlew jestElectricRunner jestElectricRunnerCoverageReportMerged -PkjestCoverage=true

# Core KNode/GenericUI library modules (e.g., :common, :jvm, :apple, :tests):
./gradlew :tests:jestJvm :tests:jestAndroid :tests:jestWindowsX64
./gradlew :jvm:jestJvm :jvm:jestAndroid :apple:jestMacosArm64 :apple:jestIosSimulatorArm64
```

---

## 6. Quick-Start `@JestSuite` Example (`src/commonJestElectricRunner/kotlin`)

```kotlin
package com.example.studio

import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.tests.JestElectricRunner
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode

@JestSuite
val mainWorkspaceSuite: JestSuiteNode = JestElectricRunner.suite(
    suiteName = "MainWorkspaceFragment UI Suite",
    visualOnWindows = false
) {
    describe("Workspace Navigation & Actions") {
        it("renders heading, types into search field, clicks action, and checks theme/Android bridge") {
            val controller = launchFragment { MainWorkspaceFragment() }

            controller.findByText("Welcome to Studio", substring = true)
                .assertExists()
                .assertIsVisible()

            controller.findById("search-input")
                .assertExists()
                .performTypeText("RadialGradient")

            controller.findById("apply-btn")
                .assertIsEnabled()
                .performClick()

            expect(controller.findById("status-badge").component).toBeNotNull()

            configurePlatformDisplay(widthPx = 390, heightPx = 844, densityDpi = 320, darkMode = true)
            if (isAndroidRoboElectric) {
                val bridge = roboElectricBridge!!
                expect(bridge.dumpNativeViewTree().isNotBlank()).toBe(true)
                bridge.setNightMode(false)
            }
            controller.destroy()
        }
    }
}
```

---

## 7. Lifecycle & Multi-Thread Regression Testing Patterns

When writing `JestElectricRunner` / `@JestSuite` tests for dual-thread behavior and fragment lifecycle ordering:
- **Fragment Lifecycle Ordering**: Assert inside `onCreate` that `isWindowShown == false` and that theme/window/stylesheets are already initialized; assert inside `onStart` / `onResume` that `isWindowShown == true`.
- **Transparent Auto-Threading**: Mutate mounted component properties from a logic-thread callback or coroutine without manual `withUiThread` wrappers, then assert the updated state via `readFromNativeUi` / UI inspection after draining queued UI work.
- **FIFO Queue Ordering (`drainUiQueue()`)**: On JVM/Android headless runs, verify that queued `runOnUi` closures drain in strict FIFO order before any subsequent `runOnUiBlocking` executes.
