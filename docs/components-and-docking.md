# GenericUI Components, Fragments, Docking, & Styling Guide

> **Root Repository**: [**GenericUI (`../README.md`)**](../README.md) | **Master Docs Index**: [**`docs/README.md`**](./README.md)  
> **Related Guides**: [Fragments & Windows (`fragments-and-windows.md`)](./fragments-and-windows.md) · [Application (`application.md`)](./application.md) · [Resources (`resources.md`)](./resources.md) · [Platform Backends (`backends.md`)](./backends.md) · [Extensions (`extensions.md`)](./extensions.md)

This guide covers GenericUI's native widget catalog, helper fragments (`FragmentHostFragment`, `DockWorkspaceFragment`, `HybridColumnFragment`), `FileBrowserDialog`, true viewport-window lazy views (`LazyList`, `LazyGrid`, `TreeView`), and Dual-Mode Bootstrap + SASS/CSS styling.

---

## 1. Complete Native Widget Catalog (`com.nexustools.genericui.component.*`)

All components inherit from `AbstractComponent` (or `Container` for layout parents) and resolve their platform `NativeImpl` lazily via **Deferred Upward `NativeImpl` Resolution**.

### Thread-Safe Property Access & Detached vs. Mounted Subtrees

- **Detached Construction (`nativeImpl == null`)**: While a component is detached from any realized `Window`/`Application`, property reads and writes operate purely on Kotlin backing state with zero UI-thread dispatch overhead.
- **Mounted Subtrees (`nativeImpl != null`)**: Once attached and realized, component property setters and getters transparently marshal native peer access onto the UI thread via `AbstractComponent.writeToNativeUi` (async enqueue when off-UI) and `AbstractComponent.readFromNativeUi` (synchronous blocking read when off-UI), so consumers can safely mutate mounted component properties from logic-thread callbacks and coroutines without manual `withUiThread` boilerplate.

### 1.1 Layout, MDI, Table, & Navigation Containers
- **`VStack` / `HStack` (`VBox` / `HBox`) & `FlexBox`**: Vertical and horizontal linear flex containers with `SpacingScale` gap, alignment controls, and multi-line wrapping support (`FlexWrap.WRAP`, `FlexWrap.WRAP_REVERSE`, `FlexWrap.NOWRAP`). When `wrap = FlexWrap.WRAP` is set on `HStack` or `FlexBox`, child controls wrap cleanly onto multiple horizontal rows whenever their cumulative width exceeds the available container width.
- **`Grid` / `Row` / `Col`**: Bootstrap 12-column responsive grid layout containers.
- **`StyledContainer` (`com.nexustools.genericui.component.layout.StyledContainer`) & `StyledComponent` (`com.nexustools.genericui.component.surface.StyledComponent`)**: `StyledContainer` is a custom-styled container and `StyledComponent` (`StyledComponentNativeImpl`) is a pure stylesheet-driven non-container, non-button visual leaf for custom CSS/SCSS shapes and segments. Both explicitly honor full CSS/SCSS aesthetics (`backgroundColor`, `background` gradients, `borderColor`, `borderWidth`, `borderRadius`, `boxShadow`, `backdropFilter` / `setBackdropBlur(...)`, `overflow` via `CssOverflow`, `opacity`, `pointer-events`, `transform`, `@keyframes`) across all 10 backends.
- **`Composite` (`com.nexustools.genericui.component.composite.Composite`)**: Extends `AbstractComponent` directly (intentionally **not** `AbstractContainer`) so custom multi-part widgets hide internal `compositeChildren` from consumers while rendering and styling uniformly across all 10 backends via `StyledContainerNativeImpl` with zero custom `*NativeImpl`.
- **`LayeredContainer` (`com.nexustools.genericui.component.layout.LayeredContainer`) & Proximal `position: relative` Parity**: Z-ordered multi-layer stack container supporting full-bleed and floating layers. Across `:web` and all 9 `:system` backends, `position: absolute` resolves against the **proximal ancestor with `position: relative`** (or positioned ancestor `position != static`, else the `Window` itself) with `top: 50%; transform: translate(0, -50%)`, `z-index` stacking, native `CssOverflow` clipping, and `pointer-events: none` click-through.
- **`MdiContainer` & `MdiWindow` (`com.nexustools.genericui.component.mdi`)**: Multiple-Document Interface desktop container supporting floating, resizable, minimizable, and maximizable child `MdiWindow` frames, plus **`MdiContainer.tileWindows(columns: Int = 2, paddingPx: Int = 12, gapPx: Int = 12)`** and **`autoTileInitialWindows: Boolean`** (`true` by default) to automatically arrange non-positioned MDI windows into a clean, non-overlapping multi-column grid.
- **`Table` (`com.nexustools.genericui.component.data.Table`)**: Structured data table supporting headers, rows, striped/bordered/hover styles, and proportional column width weighting via **`Table.setColumnWeights(vararg weights: Float)`** and **`Table.getColumnWeights(): FloatArray`** so wide content columns (e.g. description or regex pattern columns) receive proportional horizontal space instead of equal-width truncation.
- **`FlowContainer` / `StackContainer` / `ScrollView` / `SplitPane`**: Wrapping flow layouts, Z-ordered stacks, hardware-accelerated scroll views, and resizable split panes.
- **`TabContainer` & `FragmentTabContainer` (`com.nexustools.genericui.component.tabs`)**: Native tabbed containers supporting `Tab`, `CloseableTab`, `BadgeTab`, `PinnedTab`, `EditableTab`, and custom `AbstractComponent` tab headers across all 10 backends. When `tabPosition` or `tabBarStyle` is omitted (`null`), `TabContainer` / `FragmentTabContainer` adopts the attached backend's [`TabContainerNativeImpl.defaultTabPosition`](../common/src/commonMain/kotlin/com/nexustools/genericui/nativeimpl/tabs/TabContainerNativeImpl.kt) / `defaultTabBarStyle` (e.g., native bottom `UITabBar` on iOS vs. top tabs on desktop/Android/Web) while preserving explicit constructor or property overrides.
- **`Navbar` / `BottomNavigationBar` / `Drawer` / `Accordion` / `Card`**: Navigation bars, mobile bottom tab bars, slide-out drawers, collapsible accordions, and elevated Bootstrap cards.
- **Pointer Enter/Leave & Lifecycle UI Timers**: Every `AbstractComponent` supports `onPointerEnter` and `onPointerLeave` callbacks across all 10 backends, paired with `:common`'s lifecycle-bound `UiTimer` (`setTimeout`, `setInterval`).

### 1.2 Typography, Feedback, & Media Display
- **`Heading` / `Text` / `Label` / `Badge` / `Blockquote` / `CodeBlock` / `MarkdownView`**: Typography components that honor full typography and text-color properties on `ComponentStyle` (`color` / `textColor`, `fontFamily`, `fontSize`, `fontWeight`, `fontStyle`, `lineHeight`, `letterSpacing`, `textAlign`, `textDecoration`, `textTransform`, `textOverflow`, `whiteSpace`, `wordBreak`) and `ComponentBootstrap` (`textColorType`, `fontSize`, `fontWeight`, `textAlignment`) across all 10 backends.
- **`ProgressBar` / `Spinner` / `Alert` / `Tooltip` / `Popover` / `Divider`**: Native determinate/indeterminate progress bars, loading spinners, contextual alerts, tooltips, popovers, and dividers.
- **`Image` / `Icon`**: Raster/vector image display (accepting `Resource.ResourceID` directly) and vector icons.

### 1.3 Action & Form Controls
- **`Button` / `IconButton` / `ToggleButton` / `FloatingActionButton`**: Native push, icon, toggle, and floating action buttons. All non-styled `Button` subclasses are ALWAYS native-first on system backends, completely ignore unsupported aesthetic-only CSS, and color **ONLY via `BootstrapType`** using genuine OS APIs (Apple 26+ `NSBezelStyleGlass` + `bezelColor` + `tintProminence` on macOS, `UIButtonConfiguration` glass/`prominentGlass`/`filled`/`plain` on iOS/iPadOS, `GtkCssProvider` classes on GTK4, `QPalette` on KDE, `NM_CUSTOMDRAW` on Win32, `backgroundTintList`/`RippleDrawable` on Android, and bevel tinting on Swing).
- **`DropdownButton` / `SplitDropdownButton`**: Native dropdown / split-dropdown controls (NOT `Button` subclasses; MUST NOT support `BootstrapType`; `SplitDropdownButton` marks `data-control-variant="split-dropdown"`).
- **`StyledButton` (`com.nexustools.genericui.component.action.StyledButton`)**: Custom-styled `Button` subclass supporting both `BootstrapType` and full CSS/SCSS aesthetic (`backgroundColor`, `background` gradients, `borderColor`, `borderWidth`, `borderRadius`, `boxShadow`, `backdropFilter` / `setBackdropBlur(...)`) and typography overrides across all 10 backends.
- **`StyledSlider` (`com.nexustools.genericui.component.form.StyledSlider`)**: Pure `Composite` range slider (zero custom `*NativeImpl`; MUST NOT support `BootstrapType`) composing a clickable track `StyledButton` (`.styled-slider-track`, `z-index: 1`), `$accent`-colored progress `StyledComponent` (`.styled-slider-progress`, `z-index: 3`, `pointer-events: none`), and draggable knob `StyledButton` (`.styled-slider-knob`, `z-index: 4`, centered via `top: 50%; transform: translate(-50%, -50%)`), styled in `:common` `style.scss` + `theme.scss` with only runtime-dynamic fill/knob `%` updated in Kotlin.
- **`MenuBar` / `Menu` / `MenuItem` / `ContextMenu`**: Window menu bars, cascading submenus, keyboard shortcuts, and popup context menus.
- **`TitleBar` (`com.nexustools.genericui.window.TitleBar`)**: Window titlebar instruction descriptor supporting `leadingComponents`, `centerComponents`, `trailingComponents`, `embedMenuBar`, and single-placement deduplication via `TitleCapabilities.canEmbedComponentsInTitleBar`.
- **`TextInput` / `TextArea` / `PasswordInput` / `NumberInput` / `Select` / `ComboBox` / `Checkbox` / `Radio` / `Switch` / `RangeSlider` / `ColorPicker` / `DatePicker` / `TimePicker` / `SearchField`**: Native form inputs with two-way validation and change listeners (`ComboBox`, `DatePicker`, `TimePicker`, `ColorPicker`, `SearchField`, and `NumberField` stamp `data-control-variant` so native factories instantiate specialized OS controls cleanly).

---

## 2. Helper Fragments (`com.nexustools.genericui.component.fragment.helper`)

For complete coverage of `@MainAppFragment`, `@AppFragment`, `AppTarget` specificity resolution, `FragmentBundle` CLI arguments, `IFragment`, `IWindow`, and `TitleCapabilities`, see [**Fragments, Windows, & Navigation (`fragments-and-windows.md`)**](./fragments-and-windows.md).

### A. `FragmentHostFragment` & `FragmentHostSystem`
Multi-screen host `Fragment` implementing `FragmentHost`:
- Hosts child `Fragment`s (`setRootFragment`, `pushFragment`, `replaceFragment`, `popBackStack`, `goForward`, `registerRoute`, `navigateToRoute`, `resolveInitialDeepLink`).
- Supports customizable transitions via `FragmentTransitionSpec` (`None`, `Crossfade`, `FadeExpandShrink`, `SlideHorizontal`, or custom callbacks).
- On `:web`, synchronizes routes with `window.location.hash` (`#hash`) and persists each fragment's `FragmentBundle` in `window.history.state` so browser Back and Forward buttons work natively.
- Provides optional Back, Forward, and custom toolbar components (`FragmentNavigationChromeConfig`) embedded in the window's `TitleBar` when `titleCapabilities.canEmbedComponentsInTitleBar` is `true`, or in a fallback `Navbar` below the titlebar when enabled.

### B. `DockWorkspaceFragment`, `DockWorkspace`, & `PanelWindow`
Full IDE and creative-suite docking workspace inspired by **GIMP** and **JetBrains IntelliJ**:
- **GIMP Single-Window Mode (`DockWorkspaceMode.SINGLE_WINDOW`)**: All toolboxes, layer trees, property inspectors, and timelines dock into resizable `LEFT`, `RIGHT`, `TOP`, `BOTTOM`, and tabbed `CENTER` `DockArea`s inside a single `Window`.
- **GIMP Multi-Window Mode (`DockWorkspaceMode.MULTI_WINDOW`)**: Detached dock panels ([`PanelWindow`](../common/src/commonMain/kotlin/com/nexustools/genericui/component/dock/PanelWindow.kt), defaulting to `isAlwaysOnTop = true` and `isAlwaysOnTopOfOwner = true`) are promoted into independent native OS utility windows coordinated by `DesktopMultiWindowDockCoordinator`. Top-level `Window` instances also support `setAlwaysOnTop(...)` and windowed-only client-viewport `setAspectRatio(...)` clamping (`WindowState.NORMAL && !isFullscreen()`).

### C. `HybridColumnFragment`
Responsive multi-pane fragment that adapts across desktop/tablet multi-column split views, phone portrait tabbed views, and phone landscape fullscreen viewports (see [Hybrid Layouts & Helpers (`layouts-and-helpers.md`)](./layouts-and-helpers.md)).

### D. `TabbedFragment` (`TabbedChromeMode`)
Multi-tab document and browser host `Fragment` where every open tab (`TabbedDocumentTab`) owns its own independent `FragmentHostSystem` back/forward navigation stack (`maxHistoryPerTab = 50` by default):
- **`TabbedChromeMode.AUTO` (Default)**: Automatically renders horizontal desktop/tablet browser tabs (`DESKTOP_BROWSER_TABS`) on viewports $\ge 600\text{dp}$ and switches to a Chrome/Firefox-style compact mobile tab switcher pill (`MOBILE_SWITCHER_PILL`) with a `[N]` tab-count badge and full-screen tab switcher overlay on viewports $< 600\text{dp}$.

---

## 3. Native Dialogs & File/Folder Browser (`com.nexustools.genericui.component.dialog`)

GenericUI provides standard modal dialogs (`DialogWindow`, `Dialogs.alert`, `Dialogs.confirm`, `Dialogs.prompt`) and a cross-platform **Native File & Folder Browser (`FileBrowserDialog`)**:

### `FileBrowserDialog` Modes (`FileBrowserMode`)
- `OPEN_SINGLE_FILE`: Select a single existing file.
- `OPEN_MULTIPLE_FILES`: Select one or more existing files.
- `SAVE_FILE`: Choose a destination file path and name for saving/exporting.
- `SELECT_FOLDER`: Select a directory/folder.

| Platform Backend | Native Implementation Mechanism |
| :--- | :--- |
| **Desktop (`:desktop`) & Apple Mobile (`:mobile` `iosMain` iOS/iPadOS)** | Native OS file/folder dialog (`IFileOpenDialog`/`IFileSaveDialog` with `FOS_PICKFOLDERS`, `NSOpenPanel`/`NSSavePanel`, `GtkFileDialog`, KDE `KFileDialog`/`QFileDialog`, `JFileChooser`, `UIDocumentPickerViewController`). |
| **Web (`:web`)** | Dynamically creates an invisible `<input type="file">` element (`multiple`, `webkitdirectory`, `accept`), triggers `.click()`, and resolves selected files into `SelectedFile` entries. |
| **Android (`:mobile` `androidMain`)** | Launches the native Android Storage Access Framework picker (`Intent.ACTION_OPEN_DOCUMENT`, `ACTION_CREATE_DOCUMENT`, or `ACTION_OPEN_DOCUMENT_TREE`) via `GenericUiFragmentActivity`. |

---

## 4. True Lazy Views & Viewport Recycling (`com.nexustools.genericui.component.lazy`)

- **`LazyList<T>` (`LazyColumn<T>`, `LazyRow<T>`)**: 1D vertical or horizontal virtualized scrolling list.
- **`LazyGrid<T>` (`minColumnWidthPx`)**: 2D virtualized grid with fixed `columns` count or responsive auto-fit column sizing via **`minColumnWidthPx: Int`** (`0` by default; when `> 0`, dynamically computes `effectiveCols = min(columns, max(1, availableWidth / minColumnWidthPx))` so grid cells never squash below their readable minimum width).
- **`TreeView` & `TreeNode`**: Flattens expanded tree nodes into a virtualized visible node list so collapsed subtrees and off-screen nodes consume zero native widget handles.
- **`ViewHolderPool`**: Recycles detached item views (`onUnbind`) and re-binds them (`onBind`) as items enter `[firstActiveIndex .. lastActiveIndex]` across all 10 platforms (`RecyclerView` on Android, `UICollectionView`/`UITableView` on iOS & iPadOS, `CursesLazyListNativeImpl`/`CursesLazyGridNativeImpl` on Curses, and `DesktopLazyViewportEngine` / virtualized DOM on desktop and web).

---

## 5. Strongly-Typed `ComponentStyle` (`CssLength`, `CssOverflow`) & `ComponentBootstrap`, System Backend Restraints, & Native Control Tinting

### 5.1 `style.scss`-First Styling, Zero Direct Component Styles in Kotlin, & `theme.scss` Inheritance
- **Zero Direct Component Styles in Kotlin (`style.scss`-First)**: Static visuals, interactive state visuals (`:hover`, `:focus`, `:active`, `:disabled`), layouts (`position`, `top`, `transform`, `z-index`, `pointer-events`, `cursor`), native `CssOverflow` (`overflow`) clipping, transitions, and `@keyframes` animations MUST live in `src/commonMain/resources/styles/style.scss` / `theme.scss` for `:common`, each extension, GenericUI core, and consumer applications (`episode-caster/receiver`, `episode-caster/client`). Only genuinely runtime-dynamic per-frame/per-value attributes (such as `StyledSlider` fill/knob `%`, `SeekBar` preload `%`, or scrub bubble `left`) may be set directly in Kotlin using strongly-typed [`CssLength`](../common/src/commonMain/kotlin/com/nexustools/genericui/style/css/CssLength.kt). Backends and `:system` contain **zero** class/id/app-specific fast-paths.
- **Raw Library `theme.scss` Templates vs. Consumer-App-Only Compilation**: GenericUI libraries (`:common` and `:extensions:*`) are prebuilt/generic and **NEVER compile or integrate resulting `theme.scss` code into library `.jar`/`.klib` artifacts themselves**; they package **only raw uncompiled `src/commonMain/resources/styles/theme.scss` templates** in artifact metadata (`META-INF/genericui/themes/<scopeId>.scss` and `META-INF/genericui/module-resources/<scopeId>.json`) referencing `$primary`, `$accent`, `$surface`, `rgba($accent, ...)`, etc. **Only the consumer application's `:gradle-plugin` build** extracts those upstream templates, substitutes its `genericui { theme { ... } }` settings from `build.gradle.kts`, and integrates `GenericUiGeneratedThemeStyleSheet` (`:system`) and `gui/genericui-theme.css` (`:web`) solely into the consumer application (with `ThemeStyleSheetRegistry` handling runtime `app.setThemeConfig(...)` updates).
- **`.hidden` Overlay Fade & `:system` `Animator` `@keyframes`**: Fading overlays (`FadingOverlay` / `AutoHideController`) toggle solely `"hidden"` (`opacity: 0; pointer-events: none; cursor: none;`) + fade-in/out `@keyframes` in `style.scss`, driven by VBlank-synced `Animator` (`SystemCssAnimationController`) on `:system` and native browser CSS on `:web`.

### 5.2 Zero String-Keyed Style APIs
`GenericUI` **never** exposes string-keyed style APIs (`setStyleProperty(String, String)`, `getStyleProperty`, `removeStyleProperty`, `clearStyleProperties`, `inlineStyle`, `setRawDeclaration`, `getRawDeclaration`, `fromDeclarations`, `rawDeclarations` are prohibited). All styles are evaluated through strongly-typed [`ComponentStyle`](../common/src/commonMain/kotlin/com/nexustools/genericui/style/css/ComponentStyle.kt) (`component.getStyle()` or `:extensions:ui:dsl` `style { ... }` using `CssLength` with `calc()`/`min()`/`max()`/`clamp()` and `CssOverflow` for dynamic attributes) and [`ComponentBootstrap`](../common/src/commonMain/kotlin/com/nexustools/genericui/style/bootstrap/ComponentBootstrap.kt) (`component.getBootstrap()` or `:extensions:ui:dsl` `bootstrap { ... }`), backed by two 64-bit `CssProperty` bitmasks (`activePropertiesBitmaskLow` / `High`, `importantBitmaskLow` / `High`) so non-web backends operate with zero string formatting or map allocations, while `:web` translates `ComponentStyle` and `ComponentBootstrap` transparently to DOM CSS strings via [`WebCssStyleTranslator`](../web/src/commonMain/kotlin/com/nexustools/genericui/web/style/WebCssStyleTranslator.kt).

### 5.3 System Backend Typography, Strictly `Button`-Only Control `BootstrapType`, & Aesthetic Style Restraints
On all 9 non-web system targets (`Windows`, `MacOS`, `Gtk`, `Kde`, `Swing`, `Curses`, `Android`, `IOS`, `IPadOS`), standard UI controls mount genuine OS/terminal widgets directly and cannot have their aesthetic styles redesigned to look alien without `:extensions:ui:alien` (or `StyledComponent`, `StyledContainer`, `StyledButton`, or `Composite` / `StyledSlider`):
- **Text / Typography Elements (`Label`, `Text`, `Heading`, `Blockquote`, `CodeBlock`, `MarkdownView`)**: Honor typography and text-color properties (`color` / `textColor`, `fontFamily`, `fontSize`, `fontWeight`, `fontStyle`, `lineHeight`, `letterSpacing`, `textAlign`, `textDecoration`, `textTransform`, `textOverflow`, `whiteSpace`, `wordBreak`, plus `bootstrap.textColorType`, `bootstrap.fontSize`, `bootstrap.fontWeight`, `bootstrap.textAlignment`).
- **Strictly `Button`-Only Control `BootstrapType` (`Button` & `Button` Subclasses ONLY: `Button`, `IconButton`, `ToggleButton`, `FloatingActionButton`, `StyledButton`)**: Among control components, **ONLY `Button` and subclasses of `Button`** support `BootstrapType` (`bootstrap.type`, `bootstrap.backgroundType`, `bootstrap.outline`). Non-styled `Button` subclasses are ALWAYS native-first, completely ignore unsupported aesthetic-only CSS on system backends, and tint via genuine native OS push-button APIs (`NSBezelStyleGlass` + `bezelColor` + `tintProminence` on macOS 26+, `UIButtonConfiguration` glass/`prominentGlass` on iOS/iPadOS 26+, native GTK/KDE/Win32/Android APIs, and bevel tinting on Swing); `StyledButton` honors both `BootstrapType` and full CSS/SCSS styling.
- **Non-`Button` Controls & Standard Containers (`DropdownButton`, `SplitDropdownButton`, `ProgressBar`, `Spinner`, `StyledSlider`, `Composite`, `CheckBox`, `RadioButton`, `Switch`, `Select`, `ComboBox`, `TextField`, `TextArea`, `RangeSlider`, `Slider`, `TabContainer`, `Tab`, `ScrollView`, `Container`, `VStack`, `HStack`, etc.)**: **`DropdownButton`, `SplitDropdownButton`, `ProgressBar`, `Spinner`, `StyledSlider`, `Composite`, and all other non-`Button` controls MUST NOT support `BootstrapType`**, and standard controls/containers are ALWAYS native-first on system backends and ignore unsupported aesthetic `ComponentStyle` skinning and typography overrides.
- **Bootstrap-Specific Non-Control Classes (`Badge`, `Alert`, `Banner`, `Toast`, `Card`, `ListGroup`, `ListGroupItem`, `Jumbotron`, `Well`)**: Under [`AestheticStylePolicy`](../common/src/commonMain/kotlin/com/nexustools/genericui/style/policy/AestheticStylePolicy.kt), these surfaces are **ALWAYS native-first** on system backends (`isExplicitlyStyledComponent == false`): they completely ignore unsupported aesthetic-only CSS overrides and color **ONLY via semantic `BootstrapType`** (`type`, `backgroundType`, `textColorType`, `borderType`) using native OS APIs when available (such as Apple 26+ `NSGlassEffectView` macOS Cards and `UIGlassEffect` iOS/iPadOS Cards & Dialogs, alongside `:system`'s `SemanticSurfaceStyleResolver`).
- **Full CSS Tiers: `Styled*`, `Composite`, `:web`, & `:extensions:ui:alien` (`StyleEngineMode.CUSTOM`)**: Explicit `StyledComponent`, `StyledContainer`, `StyledButton`, `StyledTextField`, `StyledTextArea`, and `Composite` (including `StyledSlider`, which does NOT support `BootstrapType`)—as well as **all** components on `:web` or hosted inside `StyleEngineMode.CUSTOM` (`:extensions:ui:alien`)—honor full CSS/SCSS aesthetic styling across all 10 backends, driven by `:system`'s `StyledWidgetVisualController`, `GradientStopNormalizer`, `:apple`/`linux/style`/`:jvm` surface helpers, and all 10 `CssFilter` / `backdrop-filter` ops (`CssFilterColorMatrix` + [`FastBackdropBlurKernel`](../common/src/commonMain/kotlin/com/nexustools/genericui/style/css/FastBackdropBlurKernel.kt) CPU fallback) under [`AestheticStylePolicy`](../common/src/commonMain/kotlin/com/nexustools/genericui/style/policy/AestheticStylePolicy.kt).
