# GenericUI Curses Terminal Backend Guide (`:curses`)

> **Root Repository**: [**GenericUI (`../README.md`)**](../README.md) | **Master Docs Index**: [**`docs/README.md`**](./README.md)  
> **Related Guides**: [Backends Overview (`backends.md`)](./backends.md) · [Architecture (`architecture.md`)](./architecture.md) · [Gradle Plugin (`gradle-plugin.md`)](./gradle-plugin.md) · [SourceSets (`sourcesets.md`)](./sourcesets.md) · [Testing (`testing.md`)](./testing.md) · [DaemonGui (`../extensions/docs/daemongui.md`)](../extensions/docs/daemongui.md)

The **`:curses`** module (`com.nexustools.genericui.curses`) is GenericUI's **10th platform backend** (`BackendTarget.Curses`), bringing single-`commonMain` GenericUI applications, `FragmentHostFragment`, `DockWorkspace`, `SchemaForm`, and `DaemonCursesSession` directly to interactive **VT100/ANSI terminals and Win32 Consoles**—with **zero external `libncurses` native dependency**.

---

## 1. Platform Matrix & Pure-Platform Drivers

`:curses` inherits `:common` and `:system` (`BlinkStyleEngine`, `BrowserLayoutEngine`, `StyledWidgetVisualController`, `SemanticSurfaceStyleResolver`) and compiles cleanly across 5 terminal-capable KMP targets:

| Source Set | KMP Targets | Terminal Driver (`CursesTerminalDriver`) |
| :--- | :--- | :--- |
| **`jvmMain`** | `jvm` | `JvmCursesTerminalDriver` (ANSI VT / raw TTY or Win32 Console interop) |
| **`linuxMain`** | `linuxX64`, `linuxArm64` | `PosixCursesTerminalDriver` (`termios` raw mode, `TIOCGWINSZ`, `SIGWINCH`, SGR mouse) |
| **`macosMain`** | `macosArm64` | `PosixCursesTerminalDriver` (Darwin `termios` raw mode, alternate screen, SGR mouse) |
| **`mingwX64Main`** | `mingwX64` | `WindowsConsoleCursesDriver` (`ENABLE_VIRTUAL_TERMINAL_PROCESSING` / Win32 Console input & VT100 output) |
| **`commonMain`** *(Tests)* | All `:curses` targets | `CursesHeadlessTerminalDriver` (`CursesLauncher.launchHeadless(cols, rows, ...)` for deterministic cell/ANSI testing) |

---

## 2. Gradle Plugin Configuration (`curses()`)

Enable `:curses` in `build.gradle.kts` via [`CursesBackendConfig`](../gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/CursesBackendConfig.kt) inside `genericui { backends { ... } }`:

```kotlin
plugins {
    id("com.nexustools.genericui")
}

genericui {
    app {
        id = "com.example.tuimonitor"
        name = "TUI Monitor"
    }
    backends {
        curses {
            enabled = true
            enableJvm = true
            enableLinuxX64 = true
            enableLinuxArm64 = true
            enableMacosArm64 = true
            enableMingwX64 = true
            defaultHeadless = false
        }
        // Or shorthand: curses()
        // Convenience helpers inside curses { ... }: enableAllTargets(), jvmOnly(), nativeOnly()
    }
}
```

You can also scope `@MainAppFragment(targets = [AppTarget.CURSES])` or `genericui { curses { ... } }` (`GenericUiVariantScope.CURSES`) for terminal-specific overrides.

---

## 3. Terminal Rendering, Input, & Pixel Surfaces

### 3.1 Differential VT100 Cell Renderer (`CursesScreenBuffer` & `CursesDiffRenderer`)
- **Double-Buffered Cell Grid (`CursesScreenBuffer`)**: Tracks front/back `CursesCell` grids (character, foreground/background RGB colors, `bold`, `dim`, `italic`, `underline`, `inverse`) with `CursesClipRect` clipping (`CssOverflow` parity).
- **Minimal ANSI Escapes (`CursesDiffRenderer` & `CursesColorQuantizer`)**: Emits only changed cells using cursor-move elision (`\u001b[row;colH`) and SGR attribute deduplication across `CursesColorDepth` (`TRUECOLOR`, `ANSI_256`, `ANSI_16`, `MONOCHROME`).
- **Keyboard, Mouse, & Focus Navigation (`CursesInputParser`, `CursesFocusManager`, `CursesLauncher`)**: Parses VT100/XTerm/SGR mouse sequences (`PRESS`, `RELEASE`, `MOVE`, `DRAG`, `WHEEL_UP`, `WHEEL_DOWN`), bracketed paste, and keyboard shortcuts (`Tab`/`Shift+Tab`, directional arrow focus navigation, `Enter`/`Space` activation, `Ctrl+C`/`Ctrl+Q` clean exit).

### 3.2 Graphics-Only Pixel Surface (`CursesPixelSurfaceRenderer`)
Pure-text UI widgets (`Button`, `Text`, `TextInput`, `Select`, `Table`, `TreeView`, `LazyList`, `DockWorkspace`, `MenuBar`, `Navbar`, etc.) render strictly as crisp Unicode box-drawing and styled text cells—**never** rasterized bitmaps.

For graphics-only widgets (`Image`, `VideoPlayer`, `Canvas2D`, `Canvas3D`, `Svg`), [`CursesPixelSurfaceRenderer`](../curses/src/commonMain/kotlin/com/nexustools/genericui/curses/surface/CursesPixelSurfaceRenderer.kt) and [`CursesSurfaceRenderHooks`](../curses/src/commonMain/kotlin/com/nexustools/genericui/curses/core/CursesSurfaceRenderHooks.kt) quantize live `RGBA_8888`/`BGRA` framebuffers onto terminal surfaces using [`CursesPixelSurfaceMode`](../curses/src/commonMain/kotlin/com/nexustools/genericui/curses/surface/CursesPixelSurfaceMode.kt) (`HALF_BLOCK` 1×2, `QUADRANT` 2×2, `SEXTANT` 2×3, `BRAILLE` 2×4, `ASCII_COLOR` 1×1) as well as terminal pixel graphics protocol hooks (Sixel, Kitty graphics protocol, and iTerm2 inline images when supported by the host terminal), while overlaying crisp text captions (`overlayCaptionBar`) **after** pixel quantization so subtitles remain legible.

---

## 4. Headless Testing & `DaemonCursesSession`

```kotlin
import com.nexustools.genericui.core.GenericUiAppDescriptor
import com.nexustools.genericui.curses.core.CursesLauncher
import com.nexustools.genericui.curses.terminal.CursesDiffRenderer
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer

val (app, driver) = CursesLauncher.launchHeadless(
    cols = 100,
    rows = 32,
    descriptor = GenericUiAppDescriptor(appId = "com.example.tui", appName = "TUI App")
)
val buffer = CursesScreenBuffer(100, 32)
val ansiFrame = CursesLauncher.stepFrame(
    driver = driver,
    buffer = buffer,
    renderer = CursesDiffRenderer(),
    fullRedraw = true
)
```

For daemon/service supervision over terminals, [`DaemonCursesSession`](../extensions/system/daemongui/src/commonMain/kotlin/com/nexustools/genericui/ext/daemongui/DaemonCursesSession.kt) in [`:extensions:system:daemongui`](../extensions/docs/daemongui.md) attaches `DaemonDashboardFragment`, `DaemonSettingsFragment`, and `DaemonLogViewerFragment` directly to `:curses` with zero desktop windowing dependencies.

### Threading & UI-Thread Identity

`:curses` inherits strict UI-thread identity directly from `DefaultUiThreadDispatcherNativeImpl` (`PlatformCurrentThreadId`), ensuring consistent thread-identity checks and transparent `writeToNativeUi` / `readFromNativeUi` marshaling across JVM and native terminal targets.
