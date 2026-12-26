package com.nexustools.genericui.component.fragment.helper

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.form.styled.StyledTextField
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.FlexBox
import com.nexustools.genericui.component.layout.ScrollView
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.media.Image
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.ContextMenu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.enums.bootstrap.BootstrapSize
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.DisplayMode
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.bootstrap.JustifyContent
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.enums.bootstrap.TextAlignment
import com.nexustools.genericui.enums.bootstrap.TextOverflow
import com.nexustools.genericui.enums.css.CssBorderStyle
import com.nexustools.genericui.enums.css.CssCursor
import com.nexustools.genericui.enums.css.CssDisplay
import com.nexustools.genericui.enums.css.CssPointerEvents
import com.nexustools.genericui.enums.css.CssWhiteSpace
import com.nexustools.genericui.enums.form.TextFieldClearButtonMode
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.GlassSurfaceStyle
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.event.InputFocusManager
import com.nexustools.genericui.res.DataUrlCodec
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssCornerRadii
import com.nexustools.genericui.style.css.CssEdgeLengths
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssShadowList
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.theme.SystemThemeDetector
import com.nexustools.genericui.window.IWindow
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration

private data class ChromiumThemePalette(
    val isDark: Boolean,
    val stripSurface: RgbaColor,
    val activeTabSurface: RgbaColor,
    val navbarSurface: RgbaColor,
    val inactiveTabHoverSurface: RgbaColor,
    val controlSubtleSurface: RgbaColor,
    val controlHoverSurface: RgbaColor,
    val controlActiveSurface: RgbaColor,
    val activeText: RgbaColor,
    val inactiveText: RgbaColor,
    val dividerColor: RgbaColor,
    val navbarBottomBorder: RgbaColor
)

/**
 * Adaptive browser-style and mobile-switcher tabbed [FragmentHostFragment].
 *
 * Supports two responsive chrome modes via [TabbedChromeMode]:
 * - [TabbedChromeMode.DESKTOP_BROWSER_TABS]: Horizontal Chrome/Firefox-style tab strip with per-tab
 *   close (`×`) buttons, badge/pinned state, and a `+` new-tab button.
 * - [TabbedChromeMode.MOBILE_SWITCHER_PILL]: Compact mobile top bar displaying the active tab's title
 *   alongside a `[N]` tab-count pill button that toggles an interactive card-grid tab overview.
 *
 * When [TabbedFragmentConfig.persistLastActiveTabKey] is configured, [TabbedFragment] automatically
 * persists and restores the active `tabId` using [getPreferenceStore].
 */
open class TabbedFragment(
    val config: TabbedFragmentConfig = TabbedFragmentConfig(),
    id: String? = null
) : FragmentHostFragment() {

    private class TabHeaderViewRef(
        val tabId: String,
        val itemContainer: AbstractContainer,
        val iconSlotContainer: AbstractContainer,
        var ownedIconImage: Image?,
        var activeIconImage: Image?,
        val fallbackBadgeLabel: Label,
        val titleLabel: Label?,
        val selectButton: Button?,
        var badgeLabel: Label?,
        val closeButton: AbstractComponent?,
        var isActive: Boolean,
        val isChromium: Boolean
    )

    private val tabSpecs = mutableListOf<TabItemSpec>()
    private val tabFragments = linkedMapOf<String, Fragment>()
    private val tabHeaderRefs = linkedMapOf<String, TabHeaderViewRef>()
    private var pendingPersistedTabId: String? = null
    private var hasInitializedPersistence: Boolean = false
    private var lastSyncedChromeMode: TabbedChromeMode? = null

    /** Ordered list of currently open [TabItemSpec] entries. */
    val tabs: List<TabItemSpec>
        get() = tabSpecs.toList()

    /** Total number of open tabs. */
    val tabCount: Int
        get() = tabSpecs.size

    /** Currently active tab identifier, or `null` if no tab is open. */
    var activeTabId: String? = null
        private set

    /** Zero-based index of the currently active tab, or `-1` if no tab is active. */
    val activeTabIndex: Int
        get() = activeTabId?.let { id -> tabSpecs.indexOfFirst { it.tabId == id } } ?: -1

    /** [TabItemSpec] of the currently active tab, or `null` if no tab is active. */
    val activeTabSpec: TabItemSpec?
        get() = activeTabId?.let { id -> tabSpecs.firstOrNull { it.tabId == id } }

    /** `true` when the mobile tab overview card grid is currently open. */
    var isMobileTabOverviewOpen: Boolean = false
        private set

    /** Optional runtime override for [TabbedFragmentConfig.chromeMode]. */
    var chromeModeOverride: TabbedChromeMode? = null
        set(value) {
            field = value
            syncChromeLayout()
        }

    /** Most recently reported viewport width in pixels (`1024` by default). */
    var currentViewportWidthPx: Int = 1024
        private set

    private var hasExplicitViewportWidth: Boolean = false

    /** Most recently reported viewport width in density-independent dp, if known. */
    var currentViewportWidthDp: Int? = null
        private set

    private var lastDensityScale: Float = 1.0f
    private var lastSyncedHybridCollapsed: Boolean? = null
    private var lastSyncedCompactPlacement: CompactChromePlacement? = null
    private var lastSyncedThemeDark: Boolean? = null

    private fun resolveActiveBackendTarget(): BackendTarget? =
        (resolveActiveFactory() ?: GenericUI.activeFactory)?.backendTarget

    private val isHybridCollapsed: Boolean
        get() {
            val effective = chromeModeOverride ?: config.chromeMode
            if (effective != TabbedChromeMode.HYBRID) return false
            val widthDp = currentViewportWidthDp
            return when (resolveActiveBackendTarget()) {
                BackendTarget.IOS, BackendTarget.Android ->
                    widthDp == null || widthDp < config.mobileBreakpointWidthPx
                BackendTarget.IPadOS ->
                    widthDp != null && widthDp < config.mobileBreakpointWidthPx
                else ->
                    widthDp != null && widthDp < config.mobileBreakpointWidthPx
            }
        }

    /** `true` when [TabbedChromeMode.HYBRID] is currently in its collapsed compact chrome state. */
    val isCompactHybridChromeActive: Boolean
        get() = isHybridCollapsed

    /** Resolved placement of the compact chrome bar when [isCompactHybridChromeActive] is `true`. */
    val resolvedCompactChromePlacement: CompactChromePlacement
        get() {
            if (config.compactChromePlacement != CompactChromePlacement.PLATFORM_DEFAULT) {
                return config.compactChromePlacement
            }
            return when (resolveActiveBackendTarget()) {
                BackendTarget.IOS, BackendTarget.IPadOS -> CompactChromePlacement.BOTTOM
                else -> CompactChromePlacement.TOP
            }
        }

    /**
     * Resolved [TabbedChromeMode] after evaluating [chromeModeOverride], [TabbedFragmentConfig.chromeMode],
     * [currentViewportWidthDp], and [currentViewportWidthPx].
     */
    val resolvedChromeMode: TabbedChromeMode
        get() {
            val effective = chromeModeOverride ?: config.chromeMode
            return when (effective) {
                TabbedChromeMode.DESKTOP_BROWSER_TABS -> TabbedChromeMode.DESKTOP_BROWSER_TABS
                TabbedChromeMode.MOBILE_SWITCHER_PILL -> TabbedChromeMode.MOBILE_SWITCHER_PILL
                TabbedChromeMode.HYBRID ->
                    if (isHybridCollapsed) TabbedChromeMode.HYBRID else TabbedChromeMode.DESKTOP_BROWSER_TABS
                TabbedChromeMode.AUTO -> {
                    val widthCheck = currentViewportWidthDp ?: currentViewportWidthPx
                    if (!hasExplicitViewportWidth && GenericUI.activeFactory?.backendTarget?.isMobile == true) {
                        TabbedChromeMode.MOBILE_SWITCHER_PILL
                    } else if (widthCheck in 1 until config.mobileBreakpointWidthPx) {
                        TabbedChromeMode.MOBILE_SWITCHER_PILL
                    } else {
                        TabbedChromeMode.DESKTOP_BROWSER_TABS
                    }
                }
            }
        }

    private var chromeInitialized: Boolean = false
    private var isSyncingChrome: Boolean = false
    private var stoppedForTitleBar: Boolean = false
    private var disposedForTitleBar: Boolean = false
    private var updatingManagedTitleBar: Boolean = false
    private var ownedManagedTitleBar: TitleBar? = null
    private var mountedTitleBarRef: TitleBar? = null
    private var mountedTitleBarWindowRef: IWindow? = null
    private var ownedTitleBarStripAttached: Boolean = false
    private var observedTitleBarWindowRef: Window? = null
    private var observedThemeAppRef: Application? = null

    private val titleBarChangedListener: (TitleBar?) -> Unit = { _ ->
        if (!updatingManagedTitleBar && chromeInitialized) {
            syncChromeLayout()
        }
    }

    private val menuBarChangedListener: (MenuBar?) -> Unit = { _ ->
        if (chromeInitialized) {
            syncChromeLayout()
        }
    }

    private val themeChangeListener: (ThemeMode) -> Unit = { _ ->
        if (chromeInitialized && (resolvedChromeStyle == TabbedChromeStyle.CHROMIUM || isHybridCollapsed)) {
            syncChromeLayout()
        }
    }

    /** Optional runtime override for [TabbedFragmentConfig.chromeStyle]. */
    var chromeStyleOverride: TabbedChromeStyle? = null
        set(value) {
            if (field != value) {
                field = value
                if (chromeInitialized) {
                    syncChromeLayout()
                }
            }
        }

    /** Resolved [TabbedChromeStyle] after evaluating [chromeStyleOverride] and [TabbedFragmentConfig.chromeStyle]. */
    val resolvedChromeStyle: TabbedChromeStyle
        get() = chromeStyleOverride ?: config.chromeStyle

    /** `true` when responsive layout currently resolves to compact chrome ([TabbedChromeMode.MOBILE_SWITCHER_PILL] or collapsed [TabbedChromeMode.HYBRID]). */
    val isCompactMode: Boolean
        get() = resolvedChromeMode == TabbedChromeMode.MOBILE_SWITCHER_PILL || isHybridCollapsed

    /** `true` when [desktopTabStripContainer] is currently embedded into the host [TitleBar]. */
    val isEmbeddedInTitleBar: Boolean
        get() = ownedTitleBarStripAttached

    /** Top slot container holding both the desktop tab strip and the mobile header bar. */
    val headerSlotContainer: FlexBox = FlexBox().apply {
        bootstrap.flexDirection = FlexDirection.COLUMN
        addClass("genericui-tabbed-header-slot")
    }

    /** Desktop horizontal browser-style tab strip container. */
    val desktopTabStripContainer: StyledContainer = object : StyledContainer(
        classPrefix = "styled-container",
        tagName = "genericui:styled-container"
    ) {
        override fun onThemeChanged() {
            super.onThemeChanged()
            if (chromeInitialized && resolvedChromeStyle == TabbedChromeStyle.CHROMIUM) {
                syncChromeLayout()
            }
        }
    }.apply {
        bootstrap.display = DisplayMode.FLEX
        style.update {
            display = CssDisplay.FLEX
            flexDirection = FlexDirection.ROW
            alignItems = AlignItems.CENTER
            justifyContent = JustifyContent.START
        }
        addClass("genericui-tabbed-desktop-strip", "gap-1")
    }

    /** Persistent navbar slot directly below the tab strip (or at the top of content when embedded in `TitleBar`). */
    val tabNavbarSlotContainer: StyledContainer = object : StyledContainer(
        classPrefix = "styled-container",
        tagName = "genericui:styled-container"
    ) {
        override fun onThemeChanged() {
            super.onThemeChanged()
            if (chromeInitialized && resolvedChromeStyle == TabbedChromeStyle.CHROMIUM) {
                syncChromeLayout()
            }
        }
    }.apply {
        isVisible = false
        addClass("gui-tab-navbar", "genericui-tabbed-navbar-slot")
        setAttribute("data-gui-tab-navbar", "true")
        bootstrap.display = DisplayMode.FLEX
        style.update {
            display = CssDisplay.FLEX
            flexDirection = FlexDirection.ROW
            alignItems = AlignItems.CENTER
            justifyContent = JustifyContent.START
            margin = CssEdgeLengths.ZERO
            padding = CssEdgeLengths.px(4, 10, 4, 10)
        }
    }

    /** Currently installed navbar component inside [tabNavbarSlotContainer], if any. */
    var currentTabNavbar: AbstractComponent? = null
        private set

    /** Mobile compact header bar with active tab title and `[N]` tab switcher pill button. */
    val mobileHeaderBarContainer: FlexBox = FlexBox().apply {
        bootstrap.flexDirection = FlexDirection.ROW
        bootstrap.alignItems = AlignItems.CENTER
        bootstrap.justifyContent = JustifyContent.BETWEEN
        addClass("genericui-tabbed-mobile-bar", "gap-2")
    }

    /** Mobile `[N]` pill button that toggles the mobile tab switcher overview. */
    val mobileTabSwitcherPillButton: Button = Button(
        text = "0",
        type = BootstrapType.SECONDARY,
        size = BootstrapSize.SM,
        outline = true
    ).apply {
        addClass("genericui-tabbed-mobile-pill")
        setOnClick {
            toggleMobileTabOverview()
        }
    }

    /** Label in the mobile header bar displaying the active tab's title. */
    val mobileActiveTabTitleLabel: Label = Label("").apply {
        addClass("genericui-tabbed-mobile-title")
    }

    /** Unified compact chrome bar container rendered when [isCompactHybridChromeActive] is `true`. */
    val compactChromeBarContainer: StyledContainer = object : StyledContainer(
        classPrefix = "styled-container",
        tagName = "genericui:styled-container"
    ) {
        override fun onThemeChanged() {
            super.onThemeChanged()
            if (chromeInitialized && (resolvedChromeStyle == TabbedChromeStyle.CHROMIUM || isHybridCollapsed)) {
                syncChromeLayout()
            }
        }
    }.apply {
        isVisible = false
        addClass("gui-tab-compact-bar", "genericui-tabbed-compact-bar")
        setAttribute("data-gui-tab-compact-bar", "true")
        bootstrap.display = DisplayMode.FLEX
        style.update {
            display = CssDisplay.FLEX
            flexDirection = FlexDirection.ROW
            alignItems = AlignItems.CENTER
            justifyContent = JustifyContent.START
        }
    }

    private val compactLeadingSlot: FlexBox = FlexBox().apply {
        isVisible = false
        bootstrap.flexDirection = FlexDirection.ROW
        bootstrap.alignItems = AlignItems.CENTER
        addClass("gui-tab-compact-leading")
        style.update {
            flexShrink = 0f
        }
    }

    private val compactCenterSlot: FlexBox = FlexBox().apply {
        bootstrap.flexDirection = FlexDirection.ROW
        bootstrap.alignItems = AlignItems.CENTER
        addClass("gui-tab-compact-center")
        style.update {
            flexGrow = 1f
            minWidth = CssLength.ZERO
        }
    }

    private val compactTrailingSlot: FlexBox = FlexBox().apply {
        isVisible = false
        bootstrap.flexDirection = FlexDirection.ROW
        bootstrap.alignItems = AlignItems.CENTER
        addClass("gui-tab-compact-trailing")
        style.update {
            flexShrink = 0f
        }
    }

    private val compactTabSelectorTouchWrapper: FlexBox = FlexBox().apply {
        bootstrap.flexDirection = FlexDirection.ROW
        bootstrap.alignItems = AlignItems.CENTER
        bootstrap.justifyContent = JustifyContent.CENTER
        addClass("gui-tab-compact-selector-touch")
        style.update {
            width = CssLength.px(40)
            height = CssLength.px(40)
            minWidth = CssLength.px(40)
            minHeight = CssLength.px(40)
            flexShrink = 0f
            cursor = CssCursor.POINTER
        }
        setOnClick {
            compactTabSelectorButton.triggerClick()
        }
    }

    /** Compact tab-switcher button inside [compactChromeBarContainer] (Liquid Glass icon on iOS bottom, `[N]` badge on Android top). */
    val compactTabSelectorButton: Button = StyledButton(
        text = "0",
        icon = null,
        type = null,
        size = BootstrapSize.SM
    ).apply {
        addClass("gui-tab-compact-selector", "genericui-tabbed-compact-selector")
        setAttribute("data-gui-tab-compact-selector", "true")
        bubblesClickEvents = false
        setOnClick {
            toggleMobileTabOverview()
        }
    }

    private var compactNavbarLeading: AbstractComponent? = null
    private var compactNavbarCenter: AbstractComponent? = null
    private var compactNavbarTrailing: AbstractComponent? = null

    /** Context menu populated from the active [MenuBar] when [CompactChromeBarConfig.compressMenuBar] is enabled. */
    val compactMenuBarContextMenu: ContextMenu = ContextMenu().apply {
        onBeforeShow = {
            val hostWin = resolveHostIWindow() as? Window
            val effectiveMenuBar = getMenuBar() ?: hostWin?.getMenuBar()
            if (effectiveMenuBar != null) {
                effectiveMenuBar.populateCompactContextMenu(
                    target = this,
                    options = config.compactBarConfig.menuBarFlattenOptions
                )
            } else {
                clearChildren()
            }
        }
    }

    /** Overflow menu trigger button rendered when [CompactChromeBarConfig.compressMenuBar] is enabled. */
    val compactMenuBarButton: StyledButton = StyledButton(
        text = "",
        icon = null,
        type = null,
        size = BootstrapSize.SM
    ).apply {
        addClass("gui-tab-compact-menu-btn", "genericui-tabbed-compact-menu-btn")
        setAttribute("data-gui-tab-compact-menu", "true")
        primaryContextMenu = compactMenuBarContextMenu
    }

    /** Built-in center pill capsule used when [CompactPrimaryFieldConfig.mode] is active and no custom center is set. */
    val compactPrimaryCapsule: StyledContainer = StyledContainer(
        classPrefix = "styled-container",
        tagName = "genericui:styled-container"
    ).apply {
        addClass("gui-tab-compact-capsule", "genericui-tabbed-compact-capsule")
        setAttribute("data-gui-tab-compact-capsule", "true")
        bootstrap.display = DisplayMode.FLEX
        style.update {
            display = CssDisplay.FLEX
            flexDirection = FlexDirection.ROW
            alignItems = AlignItems.CENTER
            flexGrow = 1f
            minWidth = CssLength.ZERO
        }
    }

    /** Built-in primary text/title field inside [compactPrimaryCapsule]. */
    val compactPrimaryField: StyledTextField = StyledTextField(
        value = "",
        placeholder = config.compactBarConfig.primaryField.placeholder
    ).apply {
        addClass("gui-tab-compact-primary-field", "genericui-tabbed-compact-primary-field")
        setAttribute("data-gui-tab-compact-primary-field", "true")
        onFocusChanged = { hasFocus ->
            val pf = config.compactBarConfig.primaryField
            if (compactNavbarCenter == null &&
                (pf.mode == CompactPrimaryFieldMode.EDITABLE_TITLE || pf.mode == CompactPrimaryFieldMode.EDITABLE_TEXT)
            ) {
                if (hasFocus) {
                    style.textAlign = TextAlignment.START
                    setCompactChromeEditing(true) { cancelBuiltInPrimaryEdit() }
                    pf.onEditingChanged?.invoke(true)
                } else {
                    style.textAlign = if (pf.centerTextWhenUnfocused) TextAlignment.CENTER else TextAlignment.START
                    if (!suppressingBuiltInPrimaryBlurSync) {
                        syncBuiltInPrimaryFieldTextFromActiveTab()
                    }
                    if (isCompactChromeEditingActive) {
                        setCompactChromeEditing(false)
                    }
                    pf.onEditingChanged?.invoke(false)
                }
            }
        }
        onSubmit = { submitted ->
            val pf = config.compactBarConfig.primaryField
            if (compactNavbarCenter == null &&
                (pf.mode == CompactPrimaryFieldMode.EDITABLE_TITLE || pf.mode == CompactPrimaryFieldMode.EDITABLE_TEXT)
            ) {
                suppressingBuiltInPrimaryBlurSync = true
                try {
                    val activeSpec = activeTabSpec
                    if (activeSpec != null && !commitCompactPrimaryFieldValue(activeSpec, submitted)) {
                        if (pf.mode == CompactPrimaryFieldMode.EDITABLE_TITLE) {
                            val trimmed = submitted.trim()
                            if (trimmed.isNotEmpty()) {
                                updateTabTitle(activeSpec.tabId, trimmed)
                            }
                        }
                    }
                    compactPrimaryField.isFocused = false
                    setCompactChromeEditing(false)
                    syncBuiltInPrimaryFieldTextFromActiveTab(force = true)
                } finally {
                    suppressingBuiltInPrimaryBlurSync = false
                }
            }
        }
    }

    /** Cancel button shown inside [compactChromeBarContainer] while compact primary-field editing is active. */
    val compactEditCancelButton: StyledButton = StyledButton(
        text = "",
        icon = null,
        type = null,
        size = BootstrapSize.SM
    ).apply {
        isVisible = false
        addClass("gui-tab-compact-cancel-btn", "genericui-tabbed-compact-cancel-btn")
        setAttribute("data-gui-tab-compact-cancel", "true")
        setOnClick {
            val onCancel = compactChromeEditingCancelCallback
            onCancel?.invoke()
            setCompactChromeEditing(false)
        }
    }

    /** `true` while compact primary-field editing mode is active in [compactChromeBarContainer]. */
    var isCompactChromeEditingActive: Boolean = false
        private set

    private var compactChromeEditingCancelCallback: (() -> Unit)? = null
    private var lastSyncedCompactMenuBarPos: CompactMenuBarPosition? = null
    private var lastSyncedShouldCompressMenuBar: Boolean = false
    private var suppressingBuiltInPrimaryBlurSync: Boolean = false

    /** Card-grid container displayed when [isMobileTabOverviewOpen] is `true`. */
    val mobileTabOverviewContainer: Container = Container("div", "genericui-tabbed-mobile-overview").apply {
        isVisible = false
    }

    private val overviewScrollView: ScrollView by lazy {
        ScrollView().apply {
            addClass("gui-tab-overview-scroll")
            style.update {
                flexGrow = 1f
                minHeight = CssLength.ZERO
                width = CssLength.PERCENT_100
            }
        }
    }

    private val overviewCardsContainer: FlexBox = FlexBox().apply {
        bootstrap.flexDirection = FlexDirection.COLUMN
        addClass("gui-tab-overview-cards")
        style.update {
            display = CssDisplay.FLEX
            flexDirection = FlexDirection.COLUMN
            gap = CssLength.px(10)
            padding = CssEdgeLengths.px(4)
            width = CssLength.PERCENT_100
        }
    }

    /** `+` button for requesting a new tab when [TabbedFragmentConfig.showNewTabButton] is enabled. */
    val newTabButton: Button = Button(
        text = "+",
        type = BootstrapType.LIGHT,
        size = BootstrapSize.SM
    ).apply {
        addClass("genericui-tabbed-new-tab-btn")
        setOnClick {
            requestNewTab()
        }
    }

    /** Far-left circular Chromium tab-search (`▾`) button displayed when [TabbedFragmentConfig.showTabSearchButton] is `true`. */
    val tabSearchButton: StyledButton = StyledButton(
        text = "▾",
        icon = null,
        type = null,
        size = BootstrapSize.SM
    ).apply {
        addClass("gui-tab-search-btn", "genericui-tabbed-search-btn")
        setAttribute("data-gui-tab-search", "true")
        style.update {
            width = CssLength.px(28)
            height = CssLength.px(28)
            minWidth = CssLength.px(28)
            minHeight = CssLength.px(28)
            padding = CssEdgeLengths.ZERO
            margin = CssEdgeLengths.px(0, 2, 3, 0)
            borderRadius = CssCornerRadii.px(999)
            borderWidth = CssEdgeLengths.ZERO
            borderStyle = CssBorderStyle.NONE
            fontSize = CssLength.px(13f)
            cursor = CssCursor.POINTER
        }
        setOnClick {
            openTabSearchPicker()
        }
    }

    /** Lightweight popup menu listing open tabs for [openTabSearchPicker]. */
    val tabSearchContextMenu: ContextMenu = ContextMenu()

    /** Circular Chromium `+` new-tab button placed immediately after the tab items. */
    val chromiumNewTabButton: StyledButton = StyledButton(
        text = "+",
        icon = null,
        type = null,
        size = BootstrapSize.SM
    ).apply {
        addClass("gui-tab-add-btn", "genericui-tabbed-new-tab-btn")
        setAttribute("data-gui-tab-add", "true")
        style.update {
            width = CssLength.px(28)
            height = CssLength.px(28)
            minWidth = CssLength.px(28)
            minHeight = CssLength.px(28)
            padding = CssEdgeLengths.ZERO
            margin = CssEdgeLengths.px(0, 0, 3, 4)
            borderRadius = CssCornerRadii.px(999)
            borderWidth = CssEdgeLengths.ZERO
            borderStyle = CssBorderStyle.NONE
            fontSize = CssLength.px(16f)
            cursor = CssCursor.POINTER
        }
        setOnClick {
            requestNewTab()
        }
    }

    /** Non-interactive flex spacer filling empty strip space so desktop titlebar drag/maximize works smoothly. */
    val chromiumDragSpacer: StyledComponent = StyledComponent().apply {
        addClass("gui-tab-drag-spacer")
        setAttribute("data-gui-drag-spacer", "true")
        isWindowDragRegion = true
        style.update {
            backgroundColor = RgbaColor.TRANSPARENT
            pointerEvents = CssPointerEvents.NONE
            flexGrow = 1f
            minWidth = CssLength.px(16)
            height = CssLength.px(32)
        }
    }

    /** Invoked whenever the active tab changes (`tabId`, `spec`, and active `fragment`). */
    var onActiveTabChanged: ((tabId: String?, spec: TabItemSpec?, fragment: Fragment?) -> Unit)? = null

    /** Invoked when a new tab is opened. */
    var onTabOpened: ((spec: TabItemSpec) -> Unit)? = null

    /** Invoked when a tab is closed. */
    var onTabClosed: ((spec: TabItemSpec) -> Unit)? = null

    /** Optional factory callback invoked by [requestNewTab] (and the `+` button) to create a new [TabItemSpec]. */
    var onNewTabRequested: (() -> TabItemSpec?)? = null

    /** Optional override callback invoked by [openTabSearchPicker] instead of the default tab-picker popup/cycle. */
    var onTabSearchRequested: (() -> Unit)? = null

    /** Invoked whenever [isMobileTabOverviewOpen] changes. */
    var onMobileOverviewStateChanged: ((isOpen: Boolean) -> Unit)? = null

    /** Invoked whenever responsive chrome layout is synchronized (e.g. viewport resize or chrome mode change). */
    var onChromeLayoutSynced: ((mode: TabbedChromeMode) -> Unit)? = null

    /** Invoked when [isCompactHybridChromeActive] or [resolvedCompactChromePlacement] changes. */
    var onChromeModeChanged: ((isCompactHybrid: Boolean, placement: CompactChromePlacement) -> Unit)? = null

    init {
        if (id != null) {
            this.id = id
        }
        addClass("genericui-tabbed-fragment")
        headerSlotContainer.addChild(desktopTabStripContainer)
        headerSlotContainer.addChild(mobileHeaderBarContainer)
        addChild(headerSlotContainer, 0)
        addChild(tabNavbarSlotContainer, 1)
        val stageIdx = children.indexOf(stageContainer)
        addChild(mobileTabOverviewContainer, if (stageIdx >= 0) stageIdx + 1 else children.size)
        addChild(compactChromeBarContainer)
        chromeInitialized = true
        syncChromeLayout(notifyBeforeHook = false)
    }

    override fun onCreate(savedState: FragmentBundle?) {
        super.onCreate(savedState)
        ensurePersistenceInitialized()
        val targetTabId = pendingPersistedTabId ?: readPersistedActiveTabId()
        if (!targetTabId.isNullOrBlank() && tabSpecs.any { it.tabId == targetTabId }) {
            pendingPersistedTabId = null
            selectTabInternal(targetTabId, persistSelection = true)
        }
        syncChromeLayout()
    }

    private fun ensurePersistenceInitialized() {
        if (!hasInitializedPersistence) {
            hasInitializedPersistence = true
            pendingPersistedTabId = readPersistedActiveTabId()
        }
    }

    private fun readPersistedActiveTabId(): String? {
        val key = config.persistLastActiveTabKey?.takeIf { it.isNotBlank() } ?: return null
        return getPreferenceStore().getString(key, null)?.takeIf { it.isNotBlank() }
    }

    /**
     * Opens a tab described by [spec] (or updates the existing tab if `spec.tabId` is already open).
     *
     * @param spec Tab specification to register.
     * @param selectImmediately Whether to immediately activate this tab (`true` by default when no tab is active).
     */
    fun openTab(spec: TabItemSpec, selectImmediately: Boolean = activeTabId == null): TabItemSpec {
        ensurePersistenceInitialized()
        val existingIdx = tabSpecs.indexOfFirst { it.tabId == spec.tabId }
        if (existingIdx >= 0) {
            tabSpecs[existingIdx] = spec
            if (selectImmediately || spec.tabId == pendingPersistedTabId) {
                val matchesPersisted = spec.tabId == pendingPersistedTabId
                if (matchesPersisted) {
                    pendingPersistedTabId = null
                }
                selectTabInternal(spec.tabId, persistSelection = true)
            } else {
                rebuildChrome()
            }
            return spec
        }

        val wasEmpty = tabSpecs.isEmpty()
        tabSpecs.add(spec)
        onTabOpened?.invoke(spec)

        val matchesPersisted = spec.tabId == pendingPersistedTabId
        if (matchesPersisted) {
            pendingPersistedTabId = null
            selectTabInternal(spec.tabId, persistSelection = true)
        } else if (selectImmediately) {
            val shouldPersist = !(wasEmpty && !pendingPersistedTabId.isNullOrBlank())
            if (shouldPersist) {
                pendingPersistedTabId = null
            }
            selectTabInternal(spec.tabId, persistSelection = shouldPersist)
        } else {
            rebuildChrome()
        }
        return spec
    }

    /** Opens [spec] and immediately selects it as the active tab. */
    fun openAndSelectTab(spec: TabItemSpec): TabItemSpec =
        openTab(spec, selectImmediately = true)

    /** Convenience overload that constructs a [TabItemSpec] and opens it. */
    fun openTab(
        tabId: String,
        title: String,
        subtitle: String = "",
        iconName: String? = null,
        badgeText: String? = null,
        closable: Boolean = true,
        pinned: Boolean = false,
        selectImmediately: Boolean = activeTabId == null,
        iconUrl: String? = null,
        iconRes: ResourceID? = null,
        iconImage: Image? = null,
        tintIconToTheme: Boolean = false,
        fragmentFactory: () -> Fragment
    ): TabItemSpec = openTab(
        spec = TabItemSpec(
            tabId = tabId,
            title = title,
            subtitle = subtitle,
            iconName = iconName,
            badgeText = badgeText,
            closable = closable,
            pinned = pinned,
            fragmentFactory = fragmentFactory,
            iconUrl = iconUrl,
            iconRes = iconRes,
            iconImage = iconImage,
            tintIconToTheme = tintIconToTheme
        ),
        selectImmediately = selectImmediately
    )

    /**
     * Activates the tab identified by [tabId], lazily instantiating its [Fragment] on first selection
     * and reusing the cached [Fragment] instance on subsequent selections.
     *
     * @return `true` if [tabId] exists and was selected.
     */
    fun selectTab(tabId: String): Boolean {
        ensurePersistenceInitialized()
        pendingPersistedTabId = null
        return selectTabInternal(tabId, persistSelection = true)
    }

    private fun selectTabInternal(tabId: String, persistSelection: Boolean): Boolean {
        val spec = tabSpecs.firstOrNull { it.tabId == tabId } ?: return false
        val fragment = getOrCreateTabFragment(spec)
        val previousTabId = activeTabId
        activeTabId = tabId

        if (currentFragment !== fragment) {
            if (currentFragment == null) {
                setRootFragment(fragment, route = tabId)
            } else {
                pushFragment(fragment, route = tabId)
            }
        }

        if (isMobileTabOverviewOpen) {
            isMobileTabOverviewOpen = false
            onMobileOverviewStateChanged?.invoke(false)
        }

        if (persistSelection) {
            val persistKey = config.persistLastActiveTabKey
            if (!persistKey.isNullOrBlank()) {
                getPreferenceStore().putString(persistKey, tabId)
            }
        }

        rebuildChrome()
        syncOverviewVisibility()

        if (previousTabId != tabId) {
            syncBuiltInPrimaryFieldTextFromActiveTab()
            onActiveTabChanged?.invoke(tabId, spec, fragment)
        } else {
            syncBuiltInPrimaryFieldTextFromActiveTab()
        }
        return true
    }

    /** Selects the tab at [index] (`0 until tabCount`), returning `true` if [index] is in bounds. */
    fun selectTabAt(index: Int): Boolean {
        val spec = tabSpecs.getOrNull(index) ?: return false
        return selectTab(spec.tabId)
    }

    /**
     * Closes the tab with [tabId] and destroys its cached [Fragment] if one was instantiated.
     *
     * Respects [TabItemSpec.closable], [TabItemSpec.pinned] (unless [forceClosePinned] is `true`),
     * and [TabbedFragmentConfig.allowCloseLastTab].
     */
    fun closeTab(tabId: String, forceClosePinned: Boolean = false): Boolean {
        val idx = tabSpecs.indexOfFirst { it.tabId == tabId }
        if (idx < 0) return false
        val spec = tabSpecs[idx]
        if (!spec.closable) return false
        if (spec.pinned && !forceClosePinned) return false
        if (tabSpecs.size <= 1 && !config.allowCloseLastTab) return false

        tabSpecs.removeAt(idx)
        val removedFragment = tabFragments.remove(tabId)
        val wasActive = activeTabId == tabId

        if (wasActive) {
            if (tabSpecs.isNotEmpty()) {
                val nextIdx = idx.coerceAtMost(tabSpecs.lastIndex)
                val nextSpec = tabSpecs[nextIdx]
                selectTab(nextSpec.tabId)
            } else {
                activeTabId = null
                if (removedFragment != null && stageContainer.children.contains(removedFragment)) {
                    stageContainer.removeChild(removedFragment)
                }
                val persistKey = config.persistLastActiveTabKey
                if (!persistKey.isNullOrBlank()) {
                    getPreferenceStore().remove(persistKey)
                }
                rebuildChrome()
                syncOverviewVisibility()
                syncBuiltInPrimaryFieldTextFromActiveTab()
                onActiveTabChanged?.invoke(null, null, null)
            }
        } else {
            rebuildChrome()
        }

        removedFragment?.performDestroy()
        onTabClosed?.invoke(spec)
        return true
    }

    /**
     * Attaches an already-live [fragment] as a tab described by [spec], detaching it from any prior
     * [FragmentContainer] or headless [Window] WITHOUT destroying it and preserving its native peer.
     */
    fun attachTabFragment(
        spec: TabItemSpec,
        fragment: Fragment,
        selectImmediately: Boolean = true
    ): TabItemSpec {
        ensurePersistenceInitialized()
        val priorContainer = fragment.fragmentHost as? com.nexustools.genericui.component.fragment.FragmentContainer
        if (priorContainer != null && priorContainer.currentFragment === fragment) {
            priorContainer.detachCurrentFragment()
        } else {
            val priorParent = fragment.parent
            if (priorParent is AbstractContainer && priorParent !== stageContainer) {
                priorParent.removeChildPreservingNativePeer(fragment)
            }
            fragment.attachedWindow = null
            fragment.attachedIWindow = null
            fragment.fragmentHost = null
        }
        com.nexustools.genericui.component.fragment.FragmentLaunchCoordinator.closeEmptyHeadlessWindowFor(fragment)

        val existingIdx = tabSpecs.indexOfFirst { it.tabId == spec.tabId }
        if (existingIdx >= 0) {
            tabSpecs[existingIdx] = spec
        } else {
            tabSpecs.add(spec)
            onTabOpened?.invoke(spec)
        }
        tabFragments[spec.tabId] = fragment

        if (selectImmediately || activeTabId == null) {
            selectTabInternal(spec.tabId, persistSelection = true)
        } else {
            rebuildChrome()
        }
        return spec
    }

    /**
     * Detaches the tab with [tabId] from this [TabbedFragment] and returns its live [Fragment]
     * WITHOUT calling `performDestroy()` and preserving its native peer.
     */
    fun detachTabFragment(tabId: String, forceClosePinned: Boolean = false): Fragment? {
        val idx = tabSpecs.indexOfFirst { it.tabId == tabId }
        if (idx < 0) return null
        val spec = tabSpecs[idx]
        if (!spec.closable) return null
        if (spec.pinned && !forceClosePinned) return null
        if (tabSpecs.size <= 1 && !config.allowCloseLastTab) return null

        tabSpecs.removeAt(idx)
        val removedFragment = tabFragments.remove(tabId)
        val wasActive = activeTabId == tabId

        if (removedFragment != null && stageContainer.children.contains(removedFragment)) {
            stageContainer.removeChildPreservingNativePeer(removedFragment)
        }
        if (removedFragment != null) {
            removedFragment.attachedWindow = null
            removedFragment.attachedIWindow = null
            removedFragment.fragmentHost = null
        }

        if (wasActive) {
            if (tabSpecs.isNotEmpty()) {
                val nextIdx = idx.coerceAtMost(tabSpecs.lastIndex)
                val nextSpec = tabSpecs[nextIdx]
                selectTab(nextSpec.tabId)
            } else {
                activeTabId = null
                val persistKey = config.persistLastActiveTabKey
                if (!persistKey.isNullOrBlank()) {
                    getPreferenceStore().remove(persistKey)
                }
                rebuildChrome()
                syncOverviewVisibility()
                syncBuiltInPrimaryFieldTextFromActiveTab()
                onActiveTabChanged?.invoke(null, null, null)
            }
        } else {
            rebuildChrome()
        }

        onTabClosed?.invoke(spec)
        return removedFragment
    }

    /** Updates the display title (and optional subtitle) of [tabId] in place, returning `true` if the tab was found. */
    fun updateTabTitle(tabId: String, newTitle: String, newSubtitle: String? = null): Boolean {
        val idx = tabSpecs.indexOfFirst { it.tabId == tabId }
        if (idx < 0) return false
        val current = tabSpecs[idx]
        val resolvedSubtitle = newSubtitle ?: current.subtitle
        if (current.title == newTitle && current.subtitle == resolvedSubtitle) return true
        val updated = current.copy(
            title = newTitle,
            subtitle = resolvedSubtitle
        )
        tabSpecs[idx] = updated
        val ref = tabHeaderRefs[tabId]
        if (ref != null) {
            if (ref.isChromium) {
                ref.titleLabel?.text = newTitle
            } else {
                ref.selectButton?.text = buildClassicTabCaption(updated, showInlineIconText = !ref.iconSlotContainer.isVisible)
            }
            if (tabId == activeTabId) {
                mobileActiveTabTitleLabel.text = newTitle
                syncBuiltInPrimaryFieldTextFromActiveTab()
            }
            if (isMobileTabOverviewOpen) {
                rebuildMobileOverviewGrid()
            }
        } else {
            if (tabId == activeTabId) {
                syncBuiltInPrimaryFieldTextFromActiveTab()
            }
            rebuildChrome()
        }
        return true
    }

    /** Updates the subtitle of [tabId], returning `true` if the tab was found. */
    fun updateTabSubtitle(tabId: String, newSubtitle: String): Boolean {
        val idx = tabSpecs.indexOfFirst { it.tabId == tabId }
        if (idx < 0) return false
        tabSpecs[idx] = tabSpecs[idx].copy(subtitle = newSubtitle)
        if (isMobileTabOverviewOpen) {
            rebuildMobileOverviewGrid()
        } else if (tabHeaderRefs[tabId] == null) {
            rebuildChrome()
        }
        return true
    }

    /** Updates the badge text of [tabId], returning `true` if the tab was found. */
    fun updateTabBadge(tabId: String, badgeText: String?): Boolean {
        val idx = tabSpecs.indexOfFirst { it.tabId == tabId }
        if (idx < 0) return false
        val current = tabSpecs[idx]
        if (current.badgeText == badgeText) return true
        val updated = current.copy(badgeText = badgeText)
        tabSpecs[idx] = updated
        val ref = tabHeaderRefs[tabId]
        if (ref != null) {
            if (!ref.isChromium) {
                ref.selectButton?.text = buildClassicTabCaption(updated, showInlineIconText = !ref.iconSlotContainer.isVisible)
                if (isMobileTabOverviewOpen) {
                    rebuildMobileOverviewGrid()
                }
                return true
            }
            val existingBadge = ref.badgeLabel
            if (badgeText.isNullOrBlank()) {
                if (existingBadge != null) {
                    existingBadge.isVisible = false
                    ref.itemContainer.removeChild(existingBadge)
                    ref.badgeLabel = null
                }
            } else if (existingBadge != null) {
                existingBadge.text = badgeText
                existingBadge.isVisible = true
            } else {
                val palette = resolveChromiumPalette()
                val textColor = if (ref.isActive) palette.activeText else palette.inactiveText
                val newBadge = Label(badgeText).apply {
                    maxLines = 1
                    addClass("gui-tab-badge")
                    style.update {
                        color = textColor
                        fontSize = CssLength.px(11f)
                        pointerEvents = CssPointerEvents.NONE
                    }
                }
                val closeBtn = ref.closeButton
                val insertIndex = if (closeBtn != null) {
                    val closeIdx = ref.itemContainer.children.indexOf(closeBtn)
                    if (closeIdx >= 0) closeIdx else ref.itemContainer.children.size
                } else {
                    ref.itemContainer.children.size
                }
                ref.itemContainer.addChild(newBadge, insertIndex)
                ref.badgeLabel = newBadge
            }
            if (isMobileTabOverviewOpen) {
                rebuildMobileOverviewGrid()
            }
            return true
        }
        rebuildChrome()
        return true
    }

    /**
     * Updates the icon/favicon of [tabId] in place without tearing down or rebuilding the tab strip,
     * returning `true` if the tab was found.
     */
    fun updateTabIcon(
        tabId: String,
        iconUrl: String? = null,
        iconRes: ResourceID? = null,
        iconImage: Image? = null,
        tintIconToTheme: Boolean = false
    ): Boolean {
        val idx = tabSpecs.indexOfFirst { it.tabId == tabId }
        if (idx < 0) return false
        val current = tabSpecs[idx]
        if (
            current.iconUrl == iconUrl &&
            current.iconRes == iconRes &&
            current.iconImage === iconImage &&
            current.tintIconToTheme == tintIconToTheme
        ) {
            return true
        }
        val updated = current.copy(
            iconUrl = iconUrl,
            iconRes = iconRes,
            iconImage = iconImage,
            tintIconToTheme = tintIconToTheme
        )
        tabSpecs[idx] = updated
        val ref = tabHeaderRefs[tabId]
        if (ref != null) {
            applySpecIconToHeaderRef(updated, ref)
            if (!ref.isChromium) {
                ref.selectButton?.text = buildClassicTabCaption(updated, showInlineIconText = !ref.iconSlotContainer.isVisible)
            }
        } else {
            rebuildChrome()
        }
        return true
    }

    /** Reorders a tab from [fromIndex] to [toIndex], returning `true` if both indices are valid. */
    fun moveTab(fromIndex: Int, toIndex: Int): Boolean {
        if (fromIndex !in tabSpecs.indices || toIndex !in tabSpecs.indices) return false
        if (fromIndex == toIndex) return true
        val item = tabSpecs.removeAt(fromIndex)
        tabSpecs.add(toIndex, item)
        rebuildChrome()
        return true
    }

    /** Returns the already-instantiated [Fragment] for [tabId], or `null` if not yet created. */
    fun getTabFragment(tabId: String): Fragment? = tabFragments[tabId]

    /** Returns the [Fragment] for [tabId], instantiating and caching it if the tab exists. */
    fun getOrCreateTabFragment(tabId: String): Fragment? {
        val spec = tabSpecs.firstOrNull { it.tabId == tabId } ?: return null
        return getOrCreateTabFragment(spec)
    }

    private fun getOrCreateTabFragment(spec: TabItemSpec): Fragment {
        return tabFragments.getOrPut(spec.tabId) {
            spec.fragmentFactory().also { created ->
                if (created.routeKey.isBlank()) {
                    created.routeKey = spec.tabId
                }
                if (created.pageTitle.isBlank()) {
                    created.pageTitle = spec.title
                }
            }
        }
    }

    /**
     * Invokes [onNewTabRequested] to create, open, and select a new tab.
     *
     * @return The newly opened [TabItemSpec], or `null` if [onNewTabRequested] is unset or returned `null`.
     */
    fun requestNewTab(): TabItemSpec? {
        val created = onNewTabRequested?.invoke() ?: return null
        return openAndSelectTab(created)
    }

    /** Opens the mobile tab switcher card overview. */
    fun openMobileTabOverview() {
        if (compactPrimaryField.isFocused) {
            compactPrimaryField.isFocused = false
        }
        if (isCompactChromeEditingActive) {
            setCompactChromeEditing(false)
        }
        InputFocusManager.focusedComponent?.let { focused ->
            if (focused.isTextInputComponent && focused.isFocused) {
                focused.isFocused = false
            }
        }
        if (!isMobileTabOverviewOpen) {
            isMobileTabOverviewOpen = true
            rebuildMobileOverviewGrid()
            syncOverviewVisibility()
            onMobileOverviewStateChanged?.invoke(true)
        }
    }

    /** Closes the mobile tab switcher card overview and returns to the active tab's content. */
    fun closeMobileTabOverview() {
        if (isMobileTabOverviewOpen) {
            isMobileTabOverviewOpen = false
            syncOverviewVisibility()
            onMobileOverviewStateChanged?.invoke(false)
        }
    }

    /** Toggles the mobile tab switcher card overview between open and closed states. */
    fun toggleMobileTabOverview() {
        if (isMobileTabOverviewOpen) {
            closeMobileTabOverview()
        } else {
            openMobileTabOverview()
        }
    }

    private fun shouldUseAppleGlassChrome(): Boolean =
        resolvedChromeStyle == TabbedChromeStyle.CHROMIUM &&
            config.glassChromeOnApple &&
            resolveActiveBackendTarget()?.isApple == true

    private fun resolveViewportDpFromWidthPx(widthPx: Int): Int =
        if (lastDensityScale > 0f && lastDensityScale != 1.0f) {
            (widthPx / lastDensityScale).toInt().coerceAtLeast(1)
        } else {
            widthPx
        }

    private fun needsChromeLayoutSync(
        previousMode: TabbedChromeMode,
        previousHybrid: Boolean,
        previousPlacement: CompactChromePlacement
    ): Boolean {
        val nextMode = resolvedChromeMode
        val nextHybrid = isHybridCollapsed
        val nextPlacement = resolvedCompactChromePlacement
        return !chromeInitialized ||
            lastSyncedChromeMode != nextMode ||
            previousMode != nextMode ||
            lastSyncedHybridCollapsed != nextHybrid ||
            previousHybrid != nextHybrid ||
            lastSyncedCompactPlacement != nextPlacement ||
            previousPlacement != nextPlacement
    }

    /** Updates the tracked viewport dimensions and re-evaluates [resolvedChromeMode]. */
    fun updateViewportSize(widthPx: Int, heightPx: Int) {
        val previousMode = resolvedChromeMode
        val previousHybrid = isHybridCollapsed
        val previousPlacement = resolvedCompactChromePlacement
        if (widthPx > 0) {
            currentViewportWidthPx = widthPx
            hasExplicitViewportWidth = true
            currentViewportWidthDp = resolveViewportDpFromWidthPx(widthPx)
        }
        if (needsChromeLayoutSync(previousMode, previousHybrid, previousPlacement)) {
            syncChromeLayout()
        }
        activeFragment?.onResize(widthPx, heightPx)
    }

    override fun onResize(viewportWidth: Int, viewportHeight: Int) {
        super.onResize(viewportWidth, viewportHeight)
        val previousMode = resolvedChromeMode
        val previousHybrid = isHybridCollapsed
        val previousPlacement = resolvedCompactChromePlacement
        if (viewportWidth > 0) {
            currentViewportWidthPx = viewportWidth
            hasExplicitViewportWidth = true
            currentViewportWidthDp = viewportWidth
        }
        if (needsChromeLayoutSync(previousMode, previousHybrid, previousPlacement)) {
            syncChromeLayout()
        }
    }

    override fun onConfigurationChanged(newConfig: WindowConfiguration) {
        val previousMode = resolvedChromeMode
        val previousHybrid = isHybridCollapsed
        val previousPlacement = resolvedCompactChromePlacement
        if (newConfig.densityScale > 0f) {
            lastDensityScale = newConfig.densityScale
        }
        val nextDp = newConfig.widthDp.takeIf { it > 0 }
        if (nextDp != null) {
            currentViewportWidthDp = nextDp
        }
        if (newConfig.widthPx > 0) {
            currentViewportWidthPx = newConfig.widthPx
            hasExplicitViewportWidth = true
        }
        val themeDark = resolveChromiumPalette().isDark
        val themeChanged = (resolvedChromeStyle == TabbedChromeStyle.CHROMIUM || isHybridCollapsed) &&
            lastSyncedThemeDark != themeDark
        if (needsChromeLayoutSync(previousMode, previousHybrid, previousPlacement) || themeChanged) {
            syncChromeLayout()
        }
        super.onConfigurationChanged(newConfig)
    }

    /**
     * Installs or clears the persistent navbar rendered directly beneath the tab strip (or at the top of
     * [TabbedFragment]'s content root when tabs are embedded inside the host window's [TitleBar]).
     */
    fun setTabNavbar(navbar: AbstractComponent?) {
        if (currentTabNavbar === navbar) {
            syncTabNavbarSlot(if (resolvedChromeStyle == TabbedChromeStyle.CHROMIUM) resolveChromiumPalette() else null)
            return
        }
        currentTabNavbar = navbar
        tabNavbarSlotContainer.clearChildren()
        if (navbar != null) {
            val oldParent = navbar.parent
            if (oldParent is AbstractContainer && oldParent !== tabNavbarSlotContainer) {
                oldParent.removeChild(navbar)
            }
            tabNavbarSlotContainer.addChild(navbar)
        }
        syncTabNavbarSlot(if (resolvedChromeStyle == TabbedChromeStyle.CHROMIUM) resolveChromiumPalette() else null)
    }

    /**
     * Installs or clears the optional leading, center, and trailing components inside the unified
     * compact chrome bar used when [TabbedChromeMode.HYBRID] collapses.
     */
    fun setCompactTabNavbar(
        leading: AbstractComponent? = null,
        center: AbstractComponent? = null,
        trailing: AbstractComponent? = null
    ) {
        compactNavbarLeading = leading
        compactNavbarCenter = center
        compactNavbarTrailing = trailing
        rebuildCompactChromeBar()
    }

    /**
     * Toggles focused-editing visibility in [compactChromeBarContainer], hiding flanking actions
     * (when [CompactChromeBarConfig.hideFlankingActionsWhenPrimaryFieldFocused] is enabled) and
     * displaying [compactEditCancelButton] wired to [onCancel].
     */
    fun setCompactChromeEditing(editing: Boolean, onCancel: (() -> Unit)? = null) {
        compactChromeEditingCancelCallback = if (editing) onCancel else null
        if (isCompactChromeEditingActive == editing) {
            syncCompactChromeEditingVisibility()
            return
        }
        isCompactChromeEditingActive = editing
        syncCompactChromeEditingVisibility()
    }

    protected open fun resolveCompactPrimaryFieldText(tab: TabItemSpec): String =
        config.compactBarConfig.primaryField.textProvider?.invoke(tab) ?: tab.title

    protected open fun commitCompactPrimaryFieldValue(tab: TabItemSpec, value: String): Boolean {
        val committedHandler = config.compactBarConfig.primaryField.onValueCommitted
        if (committedHandler != null) {
            committedHandler.invoke(tab, value)
            return true
        }
        return false
    }

    private fun cancelBuiltInPrimaryEdit() {
        compactPrimaryField.isFocused = false
        syncBuiltInPrimaryFieldTextFromActiveTab(force = true)
    }

    private fun syncBuiltInPrimaryFieldTextFromActiveTab(force: Boolean = false) {
        val pf = config.compactBarConfig.primaryField
        if (compactNavbarCenter != null || pf.mode == CompactPrimaryFieldMode.NONE) return
        if (!force && compactPrimaryField.isFocused) return
        val spec = activeTabSpec
        val targetText = if (spec != null) {
            resolveCompactPrimaryFieldText(spec)
        } else {
            ""
        }
        if (compactPrimaryField.value != targetText) {
            compactPrimaryField.value = targetText
        }
    }

    private fun syncCompactChromeEditingVisibility() {
        val editing = isCompactChromeEditingActive
        val hideFlanking = editing && config.compactBarConfig.hideFlankingActionsWhenPrimaryFieldFocused
        compactLeadingSlot.isVisible = (compactNavbarLeading != null) && !hideFlanking
        compactTrailingSlot.isVisible = (compactNavbarTrailing != null) && !hideFlanking
        val showSwitcher = config.compactBarConfig.showTabSwitcherButton && !hideFlanking
        compactTabSelectorButton.isVisible = showSwitcher
        compactTabSelectorTouchWrapper.isVisible = showSwitcher
        val isOutsideMenu = lastSyncedCompactMenuBarPos == CompactMenuBarPosition.LEADING_OUTSIDE ||
            lastSyncedCompactMenuBarPos == CompactMenuBarPosition.TRAILING_OUTSIDE
        compactMenuBarButton.isVisible = lastSyncedShouldCompressMenuBar && (!isOutsideMenu || !hideFlanking)
        compactEditCancelButton.isVisible = editing
    }

    /**
     * Opens a lightweight popup tab-switcher menu listing all open tabs when a native factory is available,
     * invokes [onTabSearchRequested] if registered, or cycles cleanly to the next tab in headless mode.
     */
    fun openTabSearchPicker() {
        populateTabSearchContextMenu()
        val customHandler = onTabSearchRequested
        if (customHandler != null) {
            customHandler.invoke()
            return
        }
        if (tabSpecs.isEmpty()) return
        val factory = tabSearchButton.resolveActiveFactory()
            ?: resolveActiveFactory()
            ?: GenericUI.activeFactory
        if (factory != null) {
            tabSearchContextMenu.showAt(tabSearchButton, 0, 32)
        } else {
            val nextIdx = (activeTabIndex + 1).coerceAtLeast(0) % tabSpecs.size
            selectTab(tabSpecs[nextIdx].tabId)
        }
    }

    private fun populateTabSearchContextMenu() {
        tabSearchContextMenu.clearChildren()
        for (spec in tabSpecs) {
            val isActive = spec.tabId == activeTabId
            val label = if (isActive) "✓ ${spec.title}" else spec.title
            tabSearchContextMenu.addItem(
                label = label,
                icon = spec.iconName,
                onClick = {
                    selectTab(spec.tabId)
                }
            )
        }
    }

    private fun resolveHostIWindow(): IWindow? {
        hostingWindow?.let { return it }
        attachedIWindow?.let { return it }
        attachedWindow?.let { return it }
        var cur: AbstractComponent? = parent
        while (cur != null) {
            if (cur is IWindow) return cur
            cur = cur.parent
        }
        return null
    }

    private fun resolveThemeApplication(): Application? {
        val hostWindow = resolveHostIWindow()
        if (hostWindow != null) {
            (Application.findApplicationForWindow(hostWindow) as? Application)?.let { return it }
        }
        return (application as? Application) ?: Application.current
    }

    private fun syncThemeAndWindowObservers() {
        val nextApp = resolveThemeApplication()
        if (observedThemeAppRef !== nextApp) {
            observedThemeAppRef?.removeThemeChangeListener(themeChangeListener)
            observedThemeAppRef = nextApp
            if (!disposedForTitleBar && !isDisposed) {
                nextApp?.addThemeChangeListener(themeChangeListener)
            }
        }
        val nextWindow = resolveHostIWindow() as? Window
        if (observedTitleBarWindowRef !== nextWindow) {
            observedTitleBarWindowRef?.removeOnTitleBarChangedListener(titleBarChangedListener)
            observedTitleBarWindowRef?.removeOnMenuBarChangedListener(menuBarChangedListener)
            observedTitleBarWindowRef = nextWindow
            if (!disposedForTitleBar && !isDisposed) {
                nextWindow?.addOnTitleBarChangedListener(titleBarChangedListener)
                nextWindow?.addOnMenuBarChangedListener(menuBarChangedListener)
            }
        }
    }

    private fun clearThemeAndWindowObservers() {
        observedThemeAppRef?.removeThemeChangeListener(themeChangeListener)
        observedThemeAppRef = null
        observedTitleBarWindowRef?.removeOnTitleBarChangedListener(titleBarChangedListener)
        observedTitleBarWindowRef?.removeOnMenuBarChangedListener(menuBarChangedListener)
        observedTitleBarWindowRef = null
    }

    private fun blendColors(a: RgbaColor, b: RgbaColor, weightB: Float): RgbaColor {
        val w = weightB.coerceIn(0f, 1f)
        val inv = 1f - w
        return RgbaColor(
            r = (a.r * inv + b.r * w).toInt().coerceIn(0, 255),
            g = (a.g * inv + b.g * w).toInt().coerceIn(0, 255),
            b = (a.b * inv + b.b * w).toInt().coerceIn(0, 255),
            a = (a.a * inv + b.a * w).toInt().coerceIn(0, 255)
        )
    }

    private fun resolveChromiumPalette(): ChromiumThemePalette {
        val app = resolveThemeApplication()
        val themeMode = app?.getResolvedTheme() ?: SystemThemeDetector.resolveTheme(GenericUI.defaultThemeMode)
        val isDark = themeMode == ThemeMode.DARK
        val themeConfig = app?.getThemeConfig() ?: GenericUI.defaultThemeConfig
        val colorSet = themeConfig.resolveEffectiveColors(isDark)

        return if (isDark) {
            val baseSurface = colorSet.surface ?: RgbaColor(48, 50, 56, 255)
            val baseBg = colorSet.background ?: RgbaColor(28, 30, 34, 255)
            val activeSurface = blendColors(baseSurface, RgbaColor(60, 64, 72, 255), 0.35f)
            val stripSurface = blendColors(baseBg, RgbaColor(26, 28, 32, 255), 0.5f)
            val onText = colorSet.onSurface ?: colorSet.onDark ?: RgbaColor(241, 243, 244, 255)
            ChromiumThemePalette(
                isDark = true,
                stripSurface = stripSurface,
                activeTabSurface = activeSurface,
                navbarSurface = activeSurface,
                inactiveTabHoverSurface = RgbaColor(255, 255, 255, 26),
                controlSubtleSurface = RgbaColor(255, 255, 255, 20),
                controlHoverSurface = RgbaColor(255, 255, 255, 34),
                controlActiveSurface = RgbaColor(255, 255, 255, 52),
                activeText = onText,
                inactiveText = RgbaColor(onText.r, onText.g, onText.b, 198),
                dividerColor = RgbaColor(255, 255, 255, 38),
                navbarBottomBorder = RgbaColor(255, 255, 255, 28)
            )
        } else {
            val baseSurface = colorSet.surface ?: RgbaColor(255, 255, 255, 255)
            val baseBg = colorSet.background ?: RgbaColor(222, 225, 230, 255)
            val activeSurface = blendColors(baseSurface, RgbaColor(255, 255, 255, 255), 0.7f)
            val stripSurface = blendColors(baseBg, RgbaColor(222, 225, 230, 255), 0.65f)
            val onText = colorSet.onSurface ?: colorSet.onLight ?: RgbaColor(32, 33, 36, 255)
            ChromiumThemePalette(
                isDark = false,
                stripSurface = stripSurface,
                activeTabSurface = activeSurface,
                navbarSurface = activeSurface,
                inactiveTabHoverSurface = RgbaColor(0, 0, 0, 18),
                controlSubtleSurface = RgbaColor(0, 0, 0, 14),
                controlHoverSurface = RgbaColor(0, 0, 0, 22),
                controlActiveSurface = RgbaColor(0, 0, 0, 36),
                activeText = onText,
                inactiveText = RgbaColor(onText.r, onText.g, onText.b, 190),
                dividerColor = RgbaColor(0, 0, 0, 42),
                navbarBottomBorder = RgbaColor(0, 0, 0, 24)
            )
        }
    }

    private fun resolveActiveEmbeddingTitleBar(): TitleBar? {
        if (!ownedTitleBarStripAttached) return null
        return mountedTitleBarRef
    }

    private fun resolveBestAvailableStyleSheet(): CssStyleSheet? {
        return lastAppliedStyleSheet
            ?: parent?.lastAppliedStyleSheet
            ?: (resolveHostIWindow() as? AbstractComponent)?.lastAppliedStyleSheet
            ?: resolveThemeApplication()?.buildCombinedActiveStyleSheet()
    }

    private fun getOrCreateManagedTitleBar(): TitleBar {
        return ownedManagedTitleBar ?: TitleBar(
            showWindowTitle = false,
            showWindowIcon = config.showTitleBarWindowIcon
        ).also { ownedManagedTitleBar = it }
    }

    private fun syncOwnedTitleBarEmbedding(
        shouldEmbed: Boolean,
        hostWindow: IWindow?
    ) {
        if (!shouldEmbed || hostWindow == null) {
            detachOwnedTitleBarStrip()
            ensureStripMountedInHeaderSlot()
            return
        }

        val existingTb = hostWindow.getTitleBar()
        val targetTb = existingTb ?: getOrCreateManagedTitleBar()

        if (mountedTitleBarRef !== targetTb || mountedTitleBarWindowRef !== hostWindow) {
            detachOwnedTitleBarStrip()
        }

        if (desktopTabStripContainer.parent === headerSlotContainer) {
            headerSlotContainer.removeChild(desktopTabStripContainer)
        }

        if (existingTb == null && hostWindow.getTitleBar() !== targetTb) {
            updatingManagedTitleBar = true
            try {
                hostWindow.setTitleBar(targetTb)
            } finally {
                updatingManagedTitleBar = false
            }
        }

        if (config.chromeStyle == TabbedChromeStyle.CHROMIUM) {
            targetTb.heightPx = 44
        }

        desktopTabStripContainer.isVisible = true
        if (!targetTb.containsComponent(desktopTabStripContainer)) {
            targetTb.addLeading(desktopTabStripContainer)
        }
        mountedTitleBarRef = targetTb
        mountedTitleBarWindowRef = hostWindow
        ownedTitleBarStripAttached = true
    }

    private fun detachOwnedTitleBarStrip() {
        val tb = mountedTitleBarRef
        val win = mountedTitleBarWindowRef
        if (tb != null) {
            tb.removeLeading(desktopTabStripContainer)
            if (win != null &&
                tb === ownedManagedTitleBar &&
                win.getTitleBar() === tb &&
                tb.leadingComponents.isEmpty() &&
                tb.centerComponents.isEmpty() &&
                tb.trailingComponents.isEmpty() &&
                !tb.embedMenuBar
            ) {
                updatingManagedTitleBar = true
                try {
                    win.setTitleBar(null)
                } finally {
                    updatingManagedTitleBar = false
                }
            }
        }
        desktopTabStripContainer.mountedInTitleBar = false
        mountedTitleBarRef = null
        mountedTitleBarWindowRef = null
        ownedTitleBarStripAttached = false
    }

    private fun ensureStripMountedInHeaderSlot() {
        if (desktopTabStripContainer.parent !== headerSlotContainer) {
            val prev = desktopTabStripContainer.parent
            if (prev is AbstractContainer) {
                prev.removeChild(desktopTabStripContainer)
            } else {
                desktopTabStripContainer.parent = null
            }
            headerSlotContainer.addChild(desktopTabStripContainer, 0)
        }
    }

    private fun resolveAppleGlassConnectedSurface(isDark: Boolean): RgbaColor =
        if (isDark) RgbaColor(255, 255, 255, 38) else RgbaColor(255, 255, 255, 176)

    private fun syncTabNavbarSlot(chromiumPalette: ChromiumThemePalette?) {
        val appleGlass = shouldUseAppleGlassChrome() && !isHybridCollapsed
        val visible = currentTabNavbar != null && !isHybridCollapsed
        tabNavbarSlotContainer.isVisible = visible
        tabNavbarSlotContainer.glassSurfaceStyle = if (visible && appleGlass) GlassSurfaceStyle.REGULAR else GlassSurfaceStyle.NONE
        tabNavbarSlotContainer.isFloatingGlassChrome = visible && appleGlass
        tabNavbarSlotContainer.style.update {
            margin = CssEdgeLengths.ZERO
            marginTop = CssLength.ZERO
            if (chromiumPalette != null && resolvedChromeStyle == TabbedChromeStyle.CHROMIUM) {
                backgroundColor = if (appleGlass) resolveAppleGlassConnectedSurface(chromiumPalette.isDark) else chromiumPalette.navbarSurface
                borderWidth = CssEdgeLengths.px(0, 0, 1, 0)
                borderStyle = CssBorderStyle.SOLID
                borderBottomColor = chromiumPalette.navbarBottomBorder
                borderRadius = CssCornerRadii.ZERO
            } else {
                backgroundColor = null
                borderWidth = null
                borderStyle = null
                borderBottomColor = null
            }
        }
        if (chromiumPalette != null && resolvedChromeStyle == TabbedChromeStyle.CHROMIUM) {
            tabNavbarSlotContainer.addClass("gui-tab-navbar", "gui-tab-navbar--chromium")
            tabNavbarSlotContainer.setAttribute("data-gui-chrome-style", "chromium")
            tabNavbarSlotContainer.setAttribute("data-gui-theme", if (chromiumPalette.isDark) "dark" else "light")
        } else {
            tabNavbarSlotContainer.removeClass("gui-tab-navbar--chromium")
            tabNavbarSlotContainer.removeAttribute("data-gui-chrome-style")
            tabNavbarSlotContainer.removeAttribute("data-gui-theme")
        }
    }

    private fun ensureCompactBarPlacement(placeAtTop: Boolean) {
        val currentIdx = children.indexOf(compactChromeBarContainer)
        if (placeAtTop) {
            if (currentIdx != 0) {
                if (currentIdx >= 0) {
                    removeChild(compactChromeBarContainer)
                }
                addChild(compactChromeBarContainer, 0)
            }
        } else {
            val overviewIdx = children.indexOf(mobileTabOverviewContainer)
            val stageIdx = children.indexOf(stageContainer)
            val minTargetIdx = maxOf(overviewIdx, stageIdx)
            if (currentIdx < 0 || currentIdx <= minTargetIdx || currentIdx != children.size - 1) {
                if (currentIdx >= 0) {
                    removeChild(compactChromeBarContainer)
                }
                addChild(compactChromeBarContainer)
            }
        }
    }

    protected open fun onBeforeChromeLayoutSync() {}

    private fun syncChromeLayout(notifyBeforeHook: Boolean = true) {
        if (!chromeInitialized || isSyncingChrome) return
        isSyncingChrome = true
        try {
            if (notifyBeforeHook) {
                onBeforeChromeLayoutSync()
            }
            syncThemeAndWindowObservers()
            val mode = resolvedChromeMode
            val hybridCollapsed = isHybridCollapsed
            val compactPlacement = resolvedCompactChromePlacement
            val style = resolvedChromeStyle
            val hostWindow = resolveHostIWindow()
            val ownFactory = resolveActiveFactory()
            val hostFactory = (hostWindow as? Window)?.ExplicitFactory ?: GenericUI.activeFactory
            val caps = if (ownFactory != null && ownFactory !== hostFactory) {
                ownFactory.defaultTitleCapabilities
            } else {
                hostWindow?.titleCapabilities
            }
            val isHostActiveForTitleBar = !stoppedForTitleBar && !disposedForTitleBar && !isDisposed
            val shouldEmbedInTitleBar = mode == TabbedChromeMode.DESKTOP_BROWSER_TABS &&
                style == TabbedChromeStyle.CHROMIUM &&
                isHostActiveForTitleBar &&
                hostWindow != null &&
                caps != null &&
                caps.canEmbedComponentsInTitleBar &&
                caps.supportsCustomTitleBar &&
                !caps.titleBarRendersAsNavbar

            val prevTb = mountedTitleBarRef
            val expectedTb = if (shouldEmbedInTitleBar) {
                hostWindow.getTitleBar() ?: getOrCreateManagedTitleBar()
            } else {
                prevTb
            }
            expectedTb?.beginBatchUpdate()
            try {
                syncOwnedTitleBarEmbedding(shouldEmbedInTitleBar, hostWindow)
                ensureCompactBarPlacement(placeAtTop = hybridCollapsed && compactPlacement == CompactChromePlacement.TOP)

                if (hybridCollapsed) {
                    headerSlotContainer.isVisible = false
                    desktopTabStripContainer.isVisible = false
                    mobileHeaderBarContainer.isVisible = false
                    compactChromeBarContainer.isVisible = true
                } else if (ownedTitleBarStripAttached) {
                    headerSlotContainer.isVisible = false
                    desktopTabStripContainer.isVisible = true
                    mobileHeaderBarContainer.isVisible = false
                    compactChromeBarContainer.isVisible = false
                } else {
                    headerSlotContainer.isVisible = true
                    desktopTabStripContainer.isVisible = (mode == TabbedChromeMode.DESKTOP_BROWSER_TABS)
                    mobileHeaderBarContainer.isVisible = (mode == TabbedChromeMode.MOBILE_SWITCHER_PILL)
                    compactChromeBarContainer.isVisible = false
                }

                val appleGlassDesktop = style == TabbedChromeStyle.CHROMIUM &&
                    config.glassChromeOnApple &&
                    resolveActiveBackendTarget()?.isApple == true &&
                    !ownedTitleBarStripAttached &&
                    mode == TabbedChromeMode.DESKTOP_BROWSER_TABS
                headerSlotContainer.glassSurfaceStyle = if (appleGlassDesktop) GlassSurfaceStyle.REGULAR else GlassSurfaceStyle.NONE
                headerSlotContainer.isFloatingGlassChrome = appleGlassDesktop
                desktopTabStripContainer.glassSurfaceStyle = if (appleGlassDesktop) GlassSurfaceStyle.REGULAR else GlassSurfaceStyle.NONE
                desktopTabStripContainer.isFloatingGlassChrome = appleGlassDesktop

                if (style == TabbedChromeStyle.CHROMIUM) {
                    headerSlotContainer.style.update {
                        padding = CssEdgeLengths.ZERO
                        margin = CssEdgeLengths.ZERO
                        gap = CssLength.ZERO
                    }
                } else {
                    headerSlotContainer.style.update {
                        padding = null
                        margin = null
                        gap = null
                    }
                }
                if (mode == TabbedChromeMode.DESKTOP_BROWSER_TABS && isMobileTabOverviewOpen) {
                    isMobileTabOverviewOpen = false
                    onMobileOverviewStateChanged?.invoke(false)
                }

                val prevHybridCollapsed = lastSyncedHybridCollapsed
                val prevPlacement = lastSyncedCompactPlacement
                val modeOrPlacementChanged = prevHybridCollapsed != null &&
                    (prevHybridCollapsed != hybridCollapsed || prevPlacement != compactPlacement)

                val hostWinObj = hostWindow as? Window
                val effectiveMenuBar = getMenuBar() ?: hostWinObj?.getMenuBar()
                hostWinObj?.suppressMobileMenuBarNavbar = hybridCollapsed &&
                    config.compactBarConfig.compressMenuBar &&
                    effectiveMenuBar != null &&
                    isHostActiveForTitleBar

                lastSyncedChromeMode = mode
                lastSyncedHybridCollapsed = hybridCollapsed
                lastSyncedCompactPlacement = compactPlacement
                lastSyncedThemeDark = resolveChromiumPalette().isDark

                rebuildChrome()
                syncOverviewVisibility()
                onChromeLayoutSynced?.invoke(mode)
                if (modeOrPlacementChanged) {
                    onChromeModeChanged?.invoke(hybridCollapsed, compactPlacement)
                }
            } finally {
                expectedTb?.endBatchUpdate()
            }
        } finally {
            isSyncingChrome = false
        }
    }

    private fun syncOverviewVisibility() {
        val showOverview = isMobileTabOverviewOpen &&
            (resolvedChromeMode == TabbedChromeMode.MOBILE_SWITCHER_PILL || isHybridCollapsed)
        mobileTabOverviewContainer.isVisible = showOverview
        stageContainer.isVisible = !showOverview
    }

    private fun rebuildChrome() {
        rebuildDesktopTabStrip()
        rebuildMobileHeaderBar()
        if (isHybridCollapsed) {
            rebuildCompactChromeBar()
        }
        if (isMobileTabOverviewOpen) {
            rebuildMobileOverviewGrid()
        }
    }

    private fun rebuildDesktopTabStrip() {
        if (resolvedChromeStyle == TabbedChromeStyle.CHROMIUM) {
            rebuildChromiumDesktopTabStrip()
        } else {
            rebuildClassicDesktopTabStrip()
        }
    }

    private fun isIconUriOrPath(value: String?): Boolean {
        val trimmed = value?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        val lower = trimmed.lowercase()
        if (lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("data:") ||
            lower.startsWith("res://") ||
            lower.startsWith("memory://") ||
            lower.startsWith("file://") ||
            lower.startsWith("/")
        ) {
            return true
        }
        val path = lower.substringBefore('?').substringBefore('#')
        return path.endsWith(".svg") ||
            path.endsWith(".svgz") ||
            path.endsWith(".png") ||
            path.endsWith(".ico") ||
            path.endsWith(".jpg") ||
            path.endsWith(".jpeg") ||
            path.endsWith(".webp") ||
            path.endsWith(".gif") ||
            path.endsWith(".bmp")
    }

    private fun buildClassicTabCaption(spec: TabItemSpec, showInlineIconText: Boolean): String = buildString {
        if (showInlineIconText && !spec.iconName.isNullOrBlank()) {
            append(spec.iconName).append(' ')
        }
        append(spec.title)
        if (!spec.badgeText.isNullOrBlank()) {
            append(" (").append(spec.badgeText).append(')')
        }
    }

    private fun createTabIconSlotContainer(): FlexBox {
        return FlexBox().apply {
            bootstrap.flexDirection = FlexDirection.ROW
            bootstrap.alignItems = AlignItems.CENTER
            bootstrap.justifyContent = JustifyContent.CENTER
            addClass("gui-tab-icon-slot")
            setAttribute("data-gui-tab-icon-slot", "true")
            val slotSize = CssLength.px(16)
            style.update {
                display = CssDisplay.FLEX
                flexDirection = FlexDirection.ROW
                alignItems = AlignItems.CENTER
                justifyContent = JustifyContent.CENTER
                width = slotSize
                height = slotSize
                minWidth = slotSize
                minHeight = slotSize
                maxWidth = slotSize
                maxHeight = slotSize
                flexShrink = 0f
                pointerEvents = CssPointerEvents.NONE
            }
        }
    }

    private fun configureSlotImageView(
        image: Image,
        sizePx: Int,
        tintToTheme: Boolean,
        opacity: Float = 1f,
        clearPlaceholder: Boolean = false
    ) {
        image.addClass("gui-tab-favicon")
        image.objectFit = ObjectFit.CONTAIN
        if (clearPlaceholder) {
            image.placeholderUrl = null
        }
        image.setMonocolorThemeRecolor(tintToTheme)
        val dim = CssLength.px(sizePx)
        image.style.update {
            width = dim
            height = dim
            minWidth = dim
            minHeight = dim
            maxWidth = dim
            maxHeight = dim
            flexShrink = 0f
            pointerEvents = CssPointerEvents.NONE
            this.opacity = opacity
        }
    }

    private fun ensureOwnedSlotImage(ref: TabHeaderViewRef, initialSrc: String = ""): Image {
        val existingOwned = ref.ownedIconImage
        val target = existingOwned ?: Image(src = initialSrc, alt = "", objectFit = ObjectFit.CONTAIN).also {
            ref.ownedIconImage = it
        }
        if (ref.activeIconImage !== target) {
            ref.activeIconImage?.let { prev ->
                if (prev.parent === ref.iconSlotContainer) {
                    ref.iconSlotContainer.removeChild(prev)
                }
            }
            if (target.parent !== ref.iconSlotContainer) {
                ref.iconSlotContainer.addChild(target)
            }
            ref.activeIconImage = target
        }
        return target
    }

    private fun applySpecIconToHeaderRef(spec: TabItemSpec, ref: TabHeaderViewRef) {
        val explicitImage = spec.iconImage
        val iconRes = spec.iconRes
        val uriFromField = spec.iconUrl?.trim()?.takeIf { it.isNotEmpty() }
        val uriFromName = spec.iconName?.trim()?.takeIf { isIconUriOrPath(it) }
        val resolvedUri = uriFromField ?: uriFromName

        when {
            explicitImage != null -> {
                if (ref.activeIconImage !== explicitImage) {
                    ref.activeIconImage?.let { prev ->
                        if (prev.parent === ref.iconSlotContainer) {
                            ref.iconSlotContainer.removeChild(prev)
                        }
                    }
                    if (explicitImage.parent !== ref.iconSlotContainer) {
                        ref.iconSlotContainer.addChild(explicitImage)
                    }
                    ref.activeIconImage = explicitImage
                }
                configureSlotImageView(
                    image = explicitImage,
                    sizePx = 16,
                    tintToTheme = spec.tintIconToTheme,
                    opacity = 1f
                )
                explicitImage.isVisible = true
                ref.iconSlotContainer.isVisible = true
                ref.fallbackBadgeLabel.isVisible = false
            }
            iconRes != null -> {
                val img = ensureOwnedSlotImage(ref)
                configureSlotImageView(
                    image = img,
                    sizePx = 16,
                    tintToTheme = spec.tintIconToTheme,
                    opacity = 1f
                )
                img.setSource(iconRes)
                img.isVisible = true
                ref.iconSlotContainer.isVisible = true
                ref.fallbackBadgeLabel.isVisible = false
            }
            resolvedUri != null -> {
                val img = ensureOwnedSlotImage(ref, resolvedUri)
                val isInlineSvgData = resolvedUri.startsWith("data:image/svg", ignoreCase = true)
                configureSlotImageView(
                    image = img,
                    sizePx = 16,
                    tintToTheme = spec.tintIconToTheme,
                    opacity = 1f,
                    clearPlaceholder = isInlineSvgData
                )
                if (img.sourceUrl != resolvedUri || img.resourceId != null) {
                    img.setSource(resolvedUri)
                }
                img.isVisible = true
                ref.iconSlotContainer.isVisible = true
                ref.fallbackBadgeLabel.isVisible = false
            }
            !spec.iconName.isNullOrBlank() -> {
                ref.activeIconImage?.let { prev ->
                    if (prev !== ref.ownedIconImage && prev.parent === ref.iconSlotContainer) {
                        ref.iconSlotContainer.removeChild(prev)
                    } else {
                        prev.isVisible = false
                    }
                }
                ref.activeIconImage = null
                ref.iconSlotContainer.isVisible = false
                if (ref.isChromium) {
                    ref.fallbackBadgeLabel.text = spec.iconName
                    ref.fallbackBadgeLabel.isVisible = true
                } else {
                    ref.fallbackBadgeLabel.isVisible = false
                }
            }
            ref.isChromium -> {
                val configuredDefault = config.compactBarConfig.defaultTabIconDataUrl
                val fallbackIconUrl: String? = when {
                    configuredDefault == null -> CHROMIUM_FALLBACK_GLOBE_DATA_URL
                    configuredDefault.isBlank() -> null
                    else -> configuredDefault
                }
                if (fallbackIconUrl != null) {
                    val img = ensureOwnedSlotImage(ref, fallbackIconUrl)
                    configureSlotImageView(
                        image = img,
                        sizePx = 14,
                        tintToTheme = true,
                        opacity = 0.75f,
                        clearPlaceholder = true
                    )
                    if (img.sourceUrl != fallbackIconUrl || img.resourceId != null) {
                        img.setSource(fallbackIconUrl)
                    }
                    img.isVisible = true
                    ref.iconSlotContainer.isVisible = true
                    ref.fallbackBadgeLabel.isVisible = false
                } else {
                    ref.activeIconImage?.let { prev ->
                        if (prev !== ref.ownedIconImage && prev.parent === ref.iconSlotContainer) {
                            ref.iconSlotContainer.removeChild(prev)
                        } else {
                            prev.isVisible = false
                        }
                    }
                    ref.activeIconImage = null
                    ref.iconSlotContainer.isVisible = false
                    ref.fallbackBadgeLabel.isVisible = false
                }
            }
            else -> {
                ref.activeIconImage?.let { prev ->
                    if (prev !== ref.ownedIconImage && prev.parent === ref.iconSlotContainer) {
                        ref.iconSlotContainer.removeChild(prev)
                    } else {
                        prev.isVisible = false
                    }
                }
                ref.activeIconImage = null
                ref.iconSlotContainer.isVisible = false
                ref.fallbackBadgeLabel.isVisible = false
            }
        }
    }

    private fun rebuildClassicDesktopTabStrip() {
        tabHeaderRefs.clear()
        desktopTabStripContainer.clearChildren()
        desktopTabStripContainer.removeClass(
            "gui-tab-strip",
            "gui-tab-strip--chromium",
            "gui-tab-strip--titlebar"
        )
        desktopTabStripContainer.addClass("genericui-tabbed-desktop-strip", "gap-1")
        desktopTabStripContainer.removeAttribute("data-gui-tab-strip")
        desktopTabStripContainer.removeAttribute("data-gui-chrome-style")
        desktopTabStripContainer.removeAttribute("data-gui-embedded-titlebar")
        desktopTabStripContainer.removeAttribute("data-gui-tab-connect")
        desktopTabStripContainer.removeAttribute("data-gui-theme")
        desktopTabStripContainer.style.update {
            backgroundColor = null
            alignItems = AlignItems.CENTER
            gap = null
            padding = null
            margin = null
            minHeight = null
            flexGrow = null
        }
        syncTabNavbarSlot(chromiumPalette = null)

        for (spec in tabSpecs) {
            val isActive = spec.tabId == activeTabId
            val tabChip = FlexBox().apply {
                bootstrap.flexDirection = FlexDirection.ROW
                bootstrap.alignItems = AlignItems.CENTER
                addClass("genericui-tabbed-chip", "gap-1")
                if (isActive) addClass("active")
                if (spec.pinned) addClass("pinned")
            }

            val iconSlotContainer = createTabIconSlotContainer().apply {
                isVisible = false
            }
            val fallbackBadgeLabel = Label("").apply {
                isVisible = false
                maxLines = 1
                addClass("gui-tab-icon")
            }
            tabChip.addChild(iconSlotContainer)

            val selectBtn = Button(
                text = "",
                type = if (isActive) BootstrapType.PRIMARY else BootstrapType.LIGHT,
                size = BootstrapSize.SM
            ).apply {
                addClass("genericui-tabbed-select-btn")
                setOnClick {
                    selectTab(spec.tabId)
                }
            }
            tabChip.addChild(selectBtn)

            var closeBtn: Button? = null
            val canClose = spec.closable && !spec.pinned && (tabSpecs.size > 1 || config.allowCloseLastTab)
            if (canClose) {
                closeBtn = Button(
                    text = "×",
                    type = BootstrapType.LINK,
                    size = BootstrapSize.SM
                ).apply {
                    addClass("genericui-tabbed-close-btn")
                    setOnClick {
                        closeTab(spec.tabId)
                    }
                }
                tabChip.addChild(closeBtn)
            }

            val ref = TabHeaderViewRef(
                tabId = spec.tabId,
                itemContainer = tabChip,
                iconSlotContainer = iconSlotContainer,
                ownedIconImage = null,
                activeIconImage = null,
                fallbackBadgeLabel = fallbackBadgeLabel,
                titleLabel = null,
                selectButton = selectBtn,
                badgeLabel = null,
                closeButton = closeBtn,
                isActive = isActive,
                isChromium = false
            )
            applySpecIconToHeaderRef(spec, ref)
            selectBtn.text = buildClassicTabCaption(spec, showInlineIconText = !iconSlotContainer.isVisible)
            tabHeaderRefs[spec.tabId] = ref
            desktopTabStripContainer.addChild(tabChip)
        }

        if (config.showNewTabButton) {
            desktopTabStripContainer.addChild(newTabButton)
        }
    }

    private fun rebuildChromiumDesktopTabStrip() {
        val palette = resolveChromiumPalette()
        val embeddedInTitleBar = ownedTitleBarStripAttached
        val connectToNavbar = config.connectActiveTabToNavbar
        val appleGlass = shouldUseAppleGlassChrome()

        tabHeaderRefs.clear()
        desktopTabStripContainer.clearChildren()
        desktopTabStripContainer.removeClass("gap-1")
        desktopTabStripContainer.addClass("genericui-tabbed-desktop-strip", "gui-tab-strip", "gui-tab-strip--chromium")
        if (embeddedInTitleBar) {
            desktopTabStripContainer.addClass("gui-tab-strip--titlebar")
        } else {
            desktopTabStripContainer.removeClass("gui-tab-strip--titlebar")
        }
        desktopTabStripContainer.setAttribute("data-gui-tab-strip", "true")
        desktopTabStripContainer.setAttribute("data-gui-chrome-style", "chromium")
        desktopTabStripContainer.setAttribute("data-gui-embedded-titlebar", embeddedInTitleBar.toString())
        desktopTabStripContainer.setAttribute("data-gui-tab-connect", connectToNavbar.toString())
        desktopTabStripContainer.setAttribute("data-gui-theme", if (palette.isDark) "dark" else "light")
        desktopTabStripContainer.style.update {
            backgroundColor = if (embeddedInTitleBar || appleGlass) RgbaColor.TRANSPARENT else palette.stripSurface
            display = CssDisplay.FLEX
            flexDirection = FlexDirection.ROW
            alignItems = AlignItems.END
            justifyContent = JustifyContent.START
            gap = CssLength.px(2)
            minHeight = CssLength.px(44)
            padding = if (embeddedInTitleBar) CssEdgeLengths.px(8, 10, 0, 8) else CssEdgeLengths.px(6, 8, 0, 8)
            margin = CssEdgeLengths.ZERO
            flexGrow = if (embeddedInTitleBar) 1f else null
        }

        syncTabNavbarSlot(palette)

        if (config.showTabSearchButton) {
            applyChromeControlStates(
                button = tabSearchButton,
                baseBackground = palette.controlSubtleSurface,
                hoverBackground = palette.controlHoverSurface,
                activeBackground = palette.controlActiveSurface,
                baseText = palette.inactiveText,
                activeText = palette.activeText
            )
            desktopTabStripContainer.addChild(tabSearchButton)
        }

        var prevWasActive = false
        for (index in tabSpecs.indices) {
            val spec = tabSpecs[index]
            val isActive = spec.tabId == activeTabId

            if (index > 0 && !isActive && !prevWasActive) {
                desktopTabStripContainer.addChild(createChromiumDivider(palette))
            }

            val canClose = spec.closable && !spec.pinned && (tabSpecs.size > 1 || config.allowCloseLastTab)
            val tabItem = createChromiumTabItem(
                spec = spec,
                isActive = isActive,
                canClose = canClose,
                connectToNavbar = connectToNavbar,
                palette = palette
            )
            desktopTabStripContainer.addChild(tabItem)
            prevWasActive = isActive
        }

        if (config.showNewTabButton) {
            applyChromeControlStates(
                button = chromiumNewTabButton,
                baseBackground = RgbaColor.TRANSPARENT,
                hoverBackground = palette.controlHoverSurface,
                activeBackground = palette.controlActiveSurface,
                baseText = palette.inactiveText,
                activeText = palette.activeText
            )
            desktopTabStripContainer.addChild(chromiumNewTabButton)
        }

        desktopTabStripContainer.addChild(chromiumDragSpacer)

        if (embeddedInTitleBar) {
            val sheet = resolveBestAvailableStyleSheet()
            if (sheet != null) {
                val viewportW = currentViewportWidthPx.takeIf { it > 0 } ?: 1280
                desktopTabStripContainer.applyStyleSheet(sheet, viewportW)
            }
            mountedTitleBarRef?.notifyComponentsUpdated()
        }
    }

    private fun applyChromeControlStates(
        button: StyledButton,
        baseBackground: RgbaColor,
        hoverBackground: RgbaColor,
        activeBackground: RgbaColor,
        baseText: RgbaColor,
        activeText: RgbaColor,
        onExtraEnter: (() -> Unit)? = null
    ) {
        var isHovered = false
        var isPressed = false
        fun sync() {
            button.style.update {
                backgroundColor = when {
                    isPressed -> activeBackground
                    isHovered -> hoverBackground
                    else -> baseBackground
                }
                color = if (isPressed || isHovered) activeText else baseText
            }
        }
        sync()
        button.setOnPointerEnter {
            isHovered = true
            sync()
            onExtraEnter?.invoke()
        }
        button.setOnPointerLeave {
            isHovered = false
            isPressed = false
            sync()
        }
        button.setOnPointerDown {
            isPressed = true
            sync()
        }
        button.setOnPointerUp {
            isPressed = false
            sync()
        }
    }

    private fun createChromiumDivider(palette: ChromiumThemePalette): StyledComponent {
        return StyledComponent().apply {
            addClass("gui-tab-divider")
            setAttribute("data-gui-tab-divider", "true")
            val onePx = CssLength.px(1)
            style.update {
                backgroundColor = palette.dividerColor
                pointerEvents = CssPointerEvents.NONE
                width = onePx
                minWidth = onePx
                maxWidth = onePx
                height = CssLength.px(16)
                margin = CssEdgeLengths.px(0, 2, 7, 2)
                flexShrink = 0f
            }
        }
    }

    private fun createChromiumTabItem(
        spec: TabItemSpec,
        isActive: Boolean,
        canClose: Boolean,
        connectToNavbar: Boolean,
        palette: ChromiumThemePalette
    ): StyledContainer {
        val textColor = if (isActive) palette.activeText else palette.inactiveText
        val connectBottom = isActive && connectToNavbar
        val appleGlass = shouldUseAppleGlassChrome()
        val activeTabBackground = if (appleGlass) {
            resolveAppleGlassConnectedSurface(palette.isDark)
        } else {
            palette.activeTabSurface
        }

        val tabItem = StyledContainer().apply {
            addClass("genericui-tabbed-chip", "gui-tab-item", "gui-tab-item--chromium")
            if (isActive) {
                addClass("active", "gui-tab-item--active")
            } else {
                addClass("gui-tab-item--inactive")
            }
            if (spec.pinned) {
                addClass("pinned")
            }
            setAttribute("data-tab-id", spec.tabId)
            setAttribute("data-gui-tab-item", "true")
            setAttribute("data-gui-tab-active", isActive.toString())
            setAttribute("data-gui-tab-connect", connectBottom.toString())
            setAttribute("data-gui-chrome-style", "chromium")

            bootstrap.display = DisplayMode.FLEX
            style.update {
                backgroundColor = if (isActive) activeTabBackground else RgbaColor.TRANSPARENT
                if (connectBottom) {
                    concaveBottomFilletRadiusPx = 10f
                }
                display = CssDisplay.FLEX
                flexDirection = FlexDirection.ROW
                alignItems = AlignItems.CENTER
                justifyContent = JustifyContent.BETWEEN
                gap = CssLength.px(8)
                minWidth = CssLength.px(if (spec.pinned) 60 else 120)
                maxWidth = CssLength.px(if (spec.pinned) 140 else 224)
                height = CssLength.px(if (connectBottom) 34 else 30)
                padding = CssEdgeLengths.px(0, if (canClose) 14 else 18, 0, 16)
                margin = CssEdgeLengths.ZERO
                marginBottom = if (connectBottom) CssLength.ZERO else CssLength.px(3)
                borderRadius = if (connectBottom) {
                    CssCornerRadii.px(
                        topLeftPx = 10f,
                        topRightPx = 10f,
                        bottomRightPx = 0f,
                        bottomLeftPx = 0f
                    )
                } else {
                    CssCornerRadii.px(8f)
                }
                borderWidth = CssEdgeLengths.ZERO
                borderStyle = CssBorderStyle.NONE
                cursor = CssCursor.POINTER
            }
            setOnClick {
                selectTab(spec.tabId)
            }
        }

        if (!isActive) {
            tabItem.setOnPointerEnter {
                tabItem.style.backgroundColor = palette.inactiveTabHoverSurface
            }
            tabItem.setOnPointerLeave {
                tabItem.style.backgroundColor = RgbaColor.TRANSPARENT
            }
        }

        val iconSlotContainer = createTabIconSlotContainer()
        tabItem.addChild(iconSlotContainer)

        val fallbackBadgeLabel = Label("").apply {
            isVisible = false
            maxLines = 1
            addClass("gui-tab-icon")
            style.update {
                color = textColor
                fontSize = CssLength.px(12f)
                pointerEvents = CssPointerEvents.NONE
            }
        }
        tabItem.addChild(fallbackBadgeLabel)

        val titleLabel = Label(spec.title).apply {
            maxLines = 1
            addClass("gui-tab-title", "genericui-tabbed-title")
            style.update {
                color = textColor
                fontSize = CssLength.px(12.5f)
                flexGrow = 1f
                minWidth = CssLength.ZERO
                whiteSpace = CssWhiteSpace.NOWRAP
                overflow = OverflowBehavior.HIDDEN
                textOverflow = TextOverflow.ELLIPSIS
                pointerEvents = CssPointerEvents.NONE
            }
        }
        tabItem.addChild(titleLabel)

        var badgeLabel: Label? = null
        if (!spec.badgeText.isNullOrBlank()) {
            badgeLabel = Label(spec.badgeText).apply {
                maxLines = 1
                addClass("gui-tab-badge")
                style.update {
                    color = textColor
                    fontSize = CssLength.px(11f)
                    pointerEvents = CssPointerEvents.NONE
                }
            }
            tabItem.addChild(badgeLabel)
        }

        var closeBtn: StyledButton? = null
        if (canClose) {
            closeBtn = StyledButton(
                text = "×",
                icon = null,
                type = null,
                size = BootstrapSize.SM
            ).apply {
                addClass("gui-tab-close-btn", "genericui-tabbed-close-btn")
                val btnDim = CssLength.px(18)
                style.update {
                    width = btnDim
                    height = btnDim
                    minWidth = btnDim
                    minHeight = btnDim
                    padding = CssEdgeLengths.ZERO
                    borderRadius = CssCornerRadii.px(999)
                    borderWidth = CssEdgeLengths.ZERO
                    borderStyle = CssBorderStyle.NONE
                    fontSize = CssLength.px(12f)
                    cursor = CssCursor.POINTER
                }
                applyChromeControlStates(
                    button = this,
                    baseBackground = RgbaColor.TRANSPARENT,
                    hoverBackground = palette.controlHoverSurface,
                    activeBackground = palette.controlActiveSurface,
                    baseText = textColor,
                    activeText = palette.activeText,
                    onExtraEnter = if (!isActive) {
                        { tabItem.style.backgroundColor = palette.inactiveTabHoverSurface }
                    } else null
                )
                setOnClick {
                    closeTab(spec.tabId)
                }
            }
            tabItem.addChild(closeBtn)
        }

        val ref = TabHeaderViewRef(
            tabId = spec.tabId,
            itemContainer = tabItem,
            iconSlotContainer = iconSlotContainer,
            ownedIconImage = null,
            activeIconImage = null,
            fallbackBadgeLabel = fallbackBadgeLabel,
            titleLabel = titleLabel,
            selectButton = null,
            badgeLabel = badgeLabel,
            closeButton = closeBtn,
            isActive = isActive,
            isChromium = true
        )
        applySpecIconToHeaderRef(spec, ref)
        tabHeaderRefs[spec.tabId] = ref

        return tabItem
    }

    override fun refreshNavigationChrome() {
        val tb = if (chromeInitialized) resolveActiveEmbeddingTitleBar() else null
        if (tb != null && navigationChrome.hasNavigationItems) {
            tb.beginBatchUpdate()
            try {
                super.refreshNavigationChrome()
                syncChromeLayout()
            } finally {
                tb.endBatchUpdate()
            }
        } else {
            super.refreshNavigationChrome()
            if (chromeInitialized) {
                syncChromeLayout()
            }
        }
    }

    override fun setMenuBar(menuBar: MenuBar?) {
        super.setMenuBar(menuBar)
        if (chromeInitialized) {
            syncChromeLayout()
        }
    }

    override fun onStart() {
        stoppedForTitleBar = false
        super.onStart()
        syncChromeLayout()
    }

    override fun onResume() {
        stoppedForTitleBar = false
        super.onResume()
        syncChromeLayout()
    }

    override fun onStop() {
        stoppedForTitleBar = true
        syncChromeLayout()
        super.onStop()
    }

    protected override fun onAttachNative(impl: NativeImpl<*>) {
        super.onAttachNative(impl)
        if (chromeInitialized) {
            syncChromeLayout()
        }
    }

    protected override fun onAncestorHierarchyChanged() {
        super.onAncestorHierarchyChanged()
        if (chromeInitialized) {
            syncChromeLayout()
        }
    }

    override fun applyStyleSheetWalk(
        styleSheet: CssStyleSheet,
        viewportWidthPx: Int,
        walkSheet: CssStyleSheet,
        activeFactory: NativeFactory?,
        isDark: Boolean,
        mediaBucket: Int,
        refOldWidthPx: Int,
        mediaMode: Int,
        targetClasses: Set<String>,
        targetIds: Set<String>,
        targetTags: Set<String>,
        targetAncestorClasses: Set<String>,
        targetAncestorIds: Set<String>,
        targetAncestorTags: Set<String>,
        inInvalidatedAncestorSubtree: Boolean
    ) {
        super.applyStyleSheetWalk(
            styleSheet, viewportWidthPx, walkSheet, activeFactory, isDark,
            mediaBucket, refOldWidthPx, mediaMode, targetClasses, targetIds, targetTags,
            targetAncestorClasses, targetAncestorIds, targetAncestorTags, inInvalidatedAncestorSubtree
        )
        if (chromeInitialized && ownedTitleBarStripAttached) {
            desktopTabStripContainer.applyStyleSheetWalk(
                styleSheet, viewportWidthPx, walkSheet, activeFactory, isDark,
                mediaBucket, refOldWidthPx, mediaMode, targetClasses, targetIds, targetTags,
                targetAncestorClasses, targetAncestorIds, targetAncestorTags, inInvalidatedAncestorSubtree
            )
            mountedTitleBarRef?.notifyComponentsUpdated()
        }
    }

    private fun rebuildMobileHeaderBar() {
        mobileHeaderBarContainer.clearChildren()
        val active = activeTabSpec
        mobileActiveTabTitleLabel.text = active?.title ?: ""
        mobileTabSwitcherPillButton.text = tabSpecs.size.toString()

        mobileHeaderBarContainer.addChild(mobileActiveTabTitleLabel)

        val trailingActions = FlexBox().apply {
            bootstrap.flexDirection = FlexDirection.ROW
            bootstrap.alignItems = AlignItems.CENTER
            addClass("gap-2")
        }
        if (config.showNewTabButton) {
            val mobileNewBtn = Button(
                text = "+",
                type = BootstrapType.LIGHT,
                size = BootstrapSize.SM
            ).apply {
                addClass("genericui-tabbed-mobile-new-btn")
                setOnClick {
                    requestNewTab()
                }
            }
            trailingActions.addChild(mobileNewBtn)
        }
        trailingActions.addChild(mobileTabSwitcherPillButton)
        mobileHeaderBarContainer.addChild(trailingActions)
    }

    private fun clearContainerPreservingPeers(container: AbstractContainer) {
        for (existing in container.children.toList()) {
            container.removeChildPreservingNativePeer(existing)
        }
    }

    private fun mountIntoCompactSlot(slot: FlexBox, child: AbstractComponent?) {
        clearContainerPreservingPeers(slot)
        if (child != null) {
            val prevParent = child.parent
            if (prevParent is AbstractContainer && prevParent !== slot) {
                prevParent.removeChildPreservingNativePeer(child)
            }
            slot.addChild(child)
            slot.isVisible = true
        } else {
            slot.isVisible = false
        }
    }

    private fun detachFromCurrentParent(component: AbstractComponent) {
        val currentParent = component.parent
        if (currentParent is AbstractContainer) {
            currentParent.removeChildPreservingNativePeer(component)
        } else if (currentParent != null) {
            component.parent = null
        }
    }

    private fun resolveCompactMenuBarPosition(
        isBottom: Boolean,
        useBuiltInPrimaryCapsule: Boolean
    ): CompactMenuBarPosition {
        val raw = when (val configured = config.compactBarConfig.menuBarPosition) {
            CompactMenuBarPosition.AUTO -> {
                if (isBottom) {
                    if (compactNavbarLeading == null) {
                        CompactMenuBarPosition.LEADING_OUTSIDE
                    } else if (compactNavbarTrailing == null) {
                        CompactMenuBarPosition.TRAILING_OUTSIDE
                    } else {
                        CompactMenuBarPosition.LEADING_OUTSIDE
                    }
                } else {
                    if (compactNavbarTrailing == null) {
                        CompactMenuBarPosition.TRAILING_OUTSIDE
                    } else if (compactNavbarLeading == null) {
                        CompactMenuBarPosition.LEADING_OUTSIDE
                    } else {
                        CompactMenuBarPosition.TRAILING_OUTSIDE
                    }
                }
            }
            else -> configured
        }
        return if (useBuiltInPrimaryCapsule) {
            raw
        } else {
            when (raw) {
                CompactMenuBarPosition.INSIDE_CAPSULE_LEADING -> CompactMenuBarPosition.LEADING_OUTSIDE
                CompactMenuBarPosition.INSIDE_CAPSULE_TRAILING -> CompactMenuBarPosition.TRAILING_OUTSIDE
                else -> raw
            }
        }
    }

    private fun configureCompactActionIconButton(
        button: StyledButton,
        iconUrl: String,
        isBottom: Boolean,
        useAppleGlassPill: Boolean,
        isApple: Boolean,
        insideCapsule: Boolean,
        palette: ChromiumThemePalette
    ) {
        button.text = ""
        if (button.image?.sourceUrl != iconUrl) {
            button.setImage(iconUrl, tintToTheme = true)
        }
        val sizePx = when {
            insideCapsule -> 32
            isBottom -> 44
            else -> 40
        }
        val applyGlass = isBottom && useAppleGlassPill && !insideCapsule
        button.glassSurfaceStyle = if (applyGlass) GlassSurfaceStyle.REGULAR else GlassSurfaceStyle.NONE
        button.glassSurfaceCornerRadiusPx = if (applyGlass) 999f else null
        button.isFloatingGlassChrome = applyGlass
        button.style.update {
            width = CssLength.px(sizePx)
            height = CssLength.px(sizePx)
            minWidth = CssLength.px(sizePx)
            minHeight = CssLength.px(sizePx)
            flexShrink = 0f
            padding = CssEdgeLengths.ZERO
            margin = CssEdgeLengths.ZERO
            borderRadius = CssCornerRadii.px(999)
            borderWidth = CssEdgeLengths.ZERO
            borderStyle = CssBorderStyle.NONE
            borderColor = null
            backgroundColor = when {
                insideCapsule -> RgbaColor.TRANSPARENT
                applyGlass && isApple -> RgbaColor.TRANSPARENT
                isBottom -> palette.controlSubtleSurface
                else -> RgbaColor.TRANSPARENT
            }
            color = palette.activeText
            cursor = CssCursor.POINTER
        }
    }

    private fun rebuildCompactChromeBar() {
        val placement = resolvedCompactChromePlacement
        val isBottom = placement == CompactChromePlacement.BOTTOM
        val isHybrid = isHybridCollapsed
        val isApple = resolveActiveBackendTarget()?.isApple == true
        val useAppleGlassPill = isBottom && (config.glassChromeOnApple || !isApple)
        val palette = resolveChromiumPalette()
        val pf = config.compactBarConfig.primaryField
        val useBuiltInPrimaryCapsule = compactNavbarCenter == null && pf.mode != CompactPrimaryFieldMode.NONE
        val hostWinObj = resolveHostIWindow() as? Window
        val effectiveMenuBar = getMenuBar() ?: hostWinObj?.getMenuBar()
        val shouldCompressMenuBar = config.compactBarConfig.compressMenuBar && effectiveMenuBar != null
        val resolvedMenuPos = resolveCompactMenuBarPosition(isBottom, useBuiltInPrimaryCapsule)
        lastSyncedCompactMenuBarPos = resolvedMenuPos
        lastSyncedShouldCompressMenuBar = shouldCompressMenuBar

        clearContainerPreservingPeers(compactChromeBarContainer)
        clearContainerPreservingPeers(compactLeadingSlot)
        clearContainerPreservingPeers(compactCenterSlot)
        clearContainerPreservingPeers(compactTrailingSlot)
        clearContainerPreservingPeers(compactTabSelectorTouchWrapper)
        clearContainerPreservingPeers(compactPrimaryCapsule)

        detachFromCurrentParent(compactTabSelectorButton)
        detachFromCurrentParent(compactMenuBarButton)
        detachFromCurrentParent(compactEditCancelButton)
        detachFromCurrentParent(compactPrimaryCapsule)
        detachFromCurrentParent(compactPrimaryField)

        mountIntoCompactSlot(compactLeadingSlot, compactNavbarLeading)
        if (useBuiltInPrimaryCapsule) {
            compactPrimaryCapsule.glassSurfaceStyle = if (useAppleGlassPill) {
                GlassSurfaceStyle.REGULAR
            } else {
                GlassSurfaceStyle.NONE
            }
            compactPrimaryCapsule.glassSurfaceCornerRadiusPx = if (useAppleGlassPill) 999f else null
            compactPrimaryCapsule.isFloatingGlassChrome = useAppleGlassPill
            compactPrimaryCapsule.style.update {
                display = CssDisplay.FLEX
                flexDirection = FlexDirection.ROW
                alignItems = AlignItems.CENTER
                flexGrow = 1f
                minWidth = CssLength.ZERO
                height = CssLength.px(if (isBottom) 44 else 40)
                minHeight = CssLength.px(if (isBottom) 44 else 40)
                padding = CssEdgeLengths.px(0, if (isBottom) 14 else 12, 0, if (isBottom) 14 else 12)
                gap = CssLength.px(6)
                borderRadius = CssCornerRadii.px(999)
                borderWidth = CssEdgeLengths.ZERO
                borderStyle = CssBorderStyle.NONE
                backgroundColor = if (useAppleGlassPill && isApple) RgbaColor.TRANSPARENT else palette.controlSubtleSurface
            }

            val editable = pf.mode == CompactPrimaryFieldMode.EDITABLE_TITLE || pf.mode == CompactPrimaryFieldMode.EDITABLE_TEXT
            compactPrimaryField.isReadOnly = !editable
            compactPrimaryField.isFocusable = editable
            compactPrimaryField.placeholder = pf.placeholder
            compactPrimaryField.inputType = if (editable) pf.inputType else compactPrimaryField.inputType
            compactPrimaryField.clearButtonMode = if (editable) pf.clearButtonMode else TextFieldClearButtonMode.NEVER
            compactPrimaryField.selectAllOnFocus = if (editable) pf.selectAllOnFocus else false
            compactPrimaryField.style.update {
                flexGrow = 1f
                minWidth = CssLength.ZERO
                width = CssLength.PERCENT_100
                height = CssLength.PERCENT_100
                backgroundColor = RgbaColor.TRANSPARENT
                color = palette.activeText
                borderWidth = CssEdgeLengths.ZERO
                borderStyle = CssBorderStyle.NONE
                borderColor = RgbaColor.TRANSPARENT
                borderRadius = CssCornerRadii.ZERO
                outlineWidth = CssLength.ZERO
                outlineStyle = CssBorderStyle.NONE
                focusRingWidth = CssLength.ZERO
                focusRingColor = RgbaColor.TRANSPARENT
                boxShadow = CssShadowList.NONE
                padding = CssEdgeLengths.ZERO
                fontSize = CssLength.px(if (isBottom) 15f else 14f)
                textAlign = if (compactPrimaryField.isFocused) {
                    TextAlignment.START
                } else if (pf.centerTextWhenUnfocused) {
                    TextAlignment.CENTER
                } else {
                    TextAlignment.START
                }
            }
            syncBuiltInPrimaryFieldTextFromActiveTab()

            if (shouldCompressMenuBar && resolvedMenuPos == CompactMenuBarPosition.INSIDE_CAPSULE_LEADING) {
                val menuIconUrl = config.compactBarConfig.menuButtonIconDataUrl?.takeIf { it.isNotBlank() }
                    ?: DEFAULT_COMPACT_MENU_ICON_DATA_URL
                configureCompactActionIconButton(
                    button = compactMenuBarButton,
                    iconUrl = menuIconUrl,
                    isBottom = isBottom,
                    useAppleGlassPill = useAppleGlassPill,
                    isApple = isApple,
                    insideCapsule = true,
                    palette = palette
                )
                compactPrimaryCapsule.addChild(compactMenuBarButton)
            }
            compactPrimaryCapsule.addChild(compactPrimaryField)
            if (shouldCompressMenuBar && resolvedMenuPos == CompactMenuBarPosition.INSIDE_CAPSULE_TRAILING) {
                val menuIconUrl = config.compactBarConfig.menuButtonIconDataUrl?.takeIf { it.isNotBlank() }
                    ?: DEFAULT_COMPACT_MENU_ICON_DATA_URL
                configureCompactActionIconButton(
                    button = compactMenuBarButton,
                    iconUrl = menuIconUrl,
                    isBottom = isBottom,
                    useAppleGlassPill = useAppleGlassPill,
                    isApple = isApple,
                    insideCapsule = true,
                    palette = palette
                )
                compactPrimaryCapsule.addChild(compactMenuBarButton)
            }
            mountIntoCompactSlot(compactCenterSlot, compactPrimaryCapsule)
        } else {
            mountIntoCompactSlot(compactCenterSlot, compactNavbarCenter)
        }
        compactCenterSlot.isVisible = useBuiltInPrimaryCapsule || compactNavbarCenter != null
        mountIntoCompactSlot(compactTrailingSlot, compactNavbarTrailing)

        if (shouldCompressMenuBar &&
            (resolvedMenuPos == CompactMenuBarPosition.LEADING_OUTSIDE || resolvedMenuPos == CompactMenuBarPosition.TRAILING_OUTSIDE)
        ) {
            val menuIconUrl = config.compactBarConfig.menuButtonIconDataUrl?.takeIf { it.isNotBlank() }
                ?: DEFAULT_COMPACT_MENU_ICON_DATA_URL
            configureCompactActionIconButton(
                button = compactMenuBarButton,
                iconUrl = menuIconUrl,
                isBottom = isBottom,
                useAppleGlassPill = useAppleGlassPill,
                isApple = isApple,
                insideCapsule = false,
                palette = palette
            )
        }

        configureCompactActionIconButton(
            button = compactEditCancelButton,
            iconUrl = DEFAULT_COMPACT_CANCEL_ICON_DATA_URL,
            isBottom = isBottom,
            useAppleGlassPill = useAppleGlassPill,
            isApple = isApple,
            insideCapsule = false,
            palette = palette
        )
        if (!isBottom) {
            compactEditCancelButton.style.backgroundColor = palette.controlSubtleSurface
        }

        compactChromeBarContainer.setAttribute(
            "data-gui-compact-placement",
            if (isBottom) "bottom" else "top"
        )
        compactChromeBarContainer.setAttribute("data-gui-theme", if (palette.isDark) "dark" else "light")

        if (isBottom) {
            compactChromeBarContainer.isFloatingGlassChrome = isHybrid
            compactChromeBarContainer.glassSurfaceStyle = GlassSurfaceStyle.NONE
            compactChromeBarContainer.style.update {
                backgroundColor = RgbaColor.TRANSPARENT
                display = CssDisplay.FLEX
                flexDirection = FlexDirection.ROW
                alignItems = AlignItems.CENTER
                justifyContent = JustifyContent.START
                width = CssLength.PERCENT_100
                flexShrink = 0f
                gap = CssLength.px(10)
                padding = CssEdgeLengths.px(6, 12, 8, 12)
                margin = CssEdgeLengths.ZERO
                height = null
                minHeight = CssLength.px(58)
                borderWidth = CssEdgeLengths.ZERO
                borderStyle = CssBorderStyle.NONE
                borderBottomColor = null
            }

            compactTabSelectorButton.text = ""
            if (compactTabSelectorButton.image?.sourceUrl != CHROMIUM_COMPACT_TAB_SWITCHER_DATA_URL) {
                compactTabSelectorButton.setImage(CHROMIUM_COMPACT_TAB_SWITCHER_DATA_URL, tintToTheme = true)
            }
            compactTabSelectorButton.glassSurfaceStyle = if (useAppleGlassPill) {
                GlassSurfaceStyle.REGULAR
            } else {
                GlassSurfaceStyle.NONE
            }
            compactTabSelectorButton.glassSurfaceCornerRadiusPx = if (useAppleGlassPill) 999f else null
            compactTabSelectorButton.isFloatingGlassChrome = useAppleGlassPill
            compactTabSelectorButton.style.update {
                width = CssLength.px(44)
                height = CssLength.px(44)
                minWidth = CssLength.px(44)
                minHeight = CssLength.px(44)
                flexShrink = 0f
                padding = CssEdgeLengths.ZERO
                margin = CssEdgeLengths.ZERO
                borderRadius = CssCornerRadii.px(999)
                borderWidth = CssEdgeLengths.ZERO
                borderStyle = CssBorderStyle.NONE
                borderColor = null
                backgroundColor = if (useAppleGlassPill && isApple) RgbaColor.TRANSPARENT else palette.controlSubtleSurface
                color = palette.activeText
                cursor = CssCursor.POINTER
            }

            compactChromeBarContainer.addChild(compactLeadingSlot)
            if (shouldCompressMenuBar && resolvedMenuPos == CompactMenuBarPosition.LEADING_OUTSIDE) {
                compactChromeBarContainer.addChild(compactMenuBarButton)
            }
            compactChromeBarContainer.addChild(compactCenterSlot)
            if (config.compactBarConfig.showTabSwitcherButton) {
                compactChromeBarContainer.addChild(compactTabSelectorButton)
            }
            if (shouldCompressMenuBar && resolvedMenuPos == CompactMenuBarPosition.TRAILING_OUTSIDE) {
                compactChromeBarContainer.addChild(compactMenuBarButton)
            }
            compactChromeBarContainer.addChild(compactTrailingSlot)
            compactChromeBarContainer.addChild(compactEditCancelButton)
        } else {
            compactChromeBarContainer.isFloatingGlassChrome = false
            compactChromeBarContainer.glassSurfaceStyle = GlassSurfaceStyle.NONE
            compactChromeBarContainer.style.update {
                backgroundColor = palette.stripSurface
                display = CssDisplay.FLEX
                flexDirection = FlexDirection.ROW
                alignItems = AlignItems.CENTER
                justifyContent = JustifyContent.START
                width = CssLength.PERCENT_100
                flexShrink = 0f
                gap = CssLength.px(6)
                height = CssLength.px(56)
                minHeight = CssLength.px(56)
                padding = CssEdgeLengths.px(0, 8, 0, 8)
                margin = CssEdgeLengths.ZERO
                borderWidth = CssEdgeLengths.px(0, 0, 1, 0)
                borderStyle = CssBorderStyle.SOLID
                borderBottomColor = palette.navbarBottomBorder
            }

            compactTabSelectorButton.glassSurfaceStyle = GlassSurfaceStyle.NONE
            compactTabSelectorButton.glassSurfaceCornerRadiusPx = null
            compactTabSelectorButton.isFloatingGlassChrome = false
            compactTabSelectorButton.image = null
            compactTabSelectorButton.text = tabSpecs.size.toString()
            compactTabSelectorButton.style.update {
                width = CssLength.px(24)
                height = CssLength.px(24)
                minWidth = CssLength.px(24)
                minHeight = CssLength.px(24)
                padding = CssEdgeLengths.ZERO
                margin = CssEdgeLengths.ZERO
                borderRadius = CssCornerRadii.px(6)
                borderWidth = CssEdgeLengths.px(2)
                borderStyle = CssBorderStyle.SOLID
                borderColor = palette.activeText
                backgroundColor = RgbaColor.TRANSPARENT
                color = palette.activeText
                fontSize = CssLength.px(12f)
                fontWeight = FontWeight.BOLD
                cursor = CssCursor.POINTER
            }

            compactTabSelectorTouchWrapper.addChild(compactTabSelectorButton)
            compactChromeBarContainer.addChild(compactLeadingSlot)
            if (shouldCompressMenuBar && resolvedMenuPos == CompactMenuBarPosition.LEADING_OUTSIDE) {
                compactChromeBarContainer.addChild(compactMenuBarButton)
            }
            compactChromeBarContainer.addChild(compactCenterSlot)
            if (config.compactBarConfig.showTabSwitcherButton) {
                compactChromeBarContainer.addChild(compactTabSelectorTouchWrapper)
            }
            if (shouldCompressMenuBar && resolvedMenuPos == CompactMenuBarPosition.TRAILING_OUTSIDE) {
                compactChromeBarContainer.addChild(compactMenuBarButton)
            }
            compactChromeBarContainer.addChild(compactTrailingSlot)
            compactChromeBarContainer.addChild(compactEditCancelButton)
        }
        syncCompactChromeEditingVisibility()
    }

    private fun rebuildMobileOverviewGrid() {
        mobileTabOverviewContainer.clearChildren()
        val effectiveMode = chromeModeOverride ?: config.chromeMode
        if (resolvedChromeStyle == TabbedChromeStyle.CHROMIUM || effectiveMode == TabbedChromeMode.HYBRID) {
            rebuildThemedTabOverview()
        } else {
            rebuildClassicTabOverview()
        }
    }

    private fun rebuildThemedTabOverview() {
        val palette = resolveChromiumPalette()
        val accentBorderColor = if (palette.isDark) {
            RgbaColor(138, 180, 248, 255)
        } else {
            RgbaColor(26, 115, 232, 255)
        }
        mobileTabOverviewContainer.style.update {
            display = CssDisplay.FLEX
            flexDirection = FlexDirection.COLUMN
            flexGrow = 1f
            minHeight = CssLength.ZERO
            width = CssLength.PERCENT_100
            height = CssLength.PERCENT_100
            backgroundColor = palette.stripSurface
            padding = CssEdgeLengths.px(12, 14, 12, 14)
            gap = CssLength.px(10)
        }

        val countText = if (tabSpecs.size == 1) {
            config.compactBarConfig.overviewTitleSingular
        } else {
            config.compactBarConfig.overviewTitlePluralFormat.replace("%d", tabSpecs.size.toString())
        }
        val headerRow = FlexBox().apply {
            bootstrap.flexDirection = FlexDirection.ROW
            bootstrap.alignItems = AlignItems.CENTER
            bootstrap.justifyContent = JustifyContent.BETWEEN
            addClass("gui-tab-overview-header")
            style.update {
                display = CssDisplay.FLEX
                flexDirection = FlexDirection.ROW
                alignItems = AlignItems.CENTER
                justifyContent = JustifyContent.BETWEEN
                gap = CssLength.px(8)
                flexShrink = 0f
            }
        }
        val headerTitle = Label(countText).apply {
            addClass("gui-tab-overview-count")
            style.update {
                color = palette.activeText
                fontSize = CssLength.px(16f)
                fontWeight = FontWeight.BOLD
            }
        }
        headerRow.addChild(headerTitle)

        val headerActions = FlexBox().apply {
            bootstrap.flexDirection = FlexDirection.ROW
            bootstrap.alignItems = AlignItems.CENTER
            style.update {
                display = CssDisplay.FLEX
                flexDirection = FlexDirection.ROW
                alignItems = AlignItems.CENTER
                gap = CssLength.px(8)
            }
        }
        if (config.showNewTabButton) {
            val newTabAction = StyledButton(
                text = config.compactBarConfig.overviewNewTabLabel,
                icon = null,
                type = null,
                size = BootstrapSize.SM
            ).apply {
                addClass("gui-tab-overview-new-btn")
                style.update {
                    backgroundColor = palette.controlSubtleSurface
                    color = palette.activeText
                    borderRadius = CssCornerRadii.px(999)
                    borderWidth = CssEdgeLengths.ZERO
                    borderStyle = CssBorderStyle.NONE
                    padding = CssEdgeLengths.px(6, 12, 6, 12)
                    fontSize = CssLength.px(13f)
                    cursor = CssCursor.POINTER
                }
                setOnClick {
                    requestNewTab()
                }
            }
            headerActions.addChild(newTabAction)
        }
        val doneButton = StyledButton(
            text = config.compactBarConfig.overviewDoneLabel,
            icon = null,
            type = null,
            size = BootstrapSize.SM
        ).apply {
            addClass("gui-tab-overview-done-btn")
            style.update {
                backgroundColor = accentBorderColor
                color = RgbaColor(255, 255, 255, 255)
                borderRadius = CssCornerRadii.px(999)
                borderWidth = CssEdgeLengths.ZERO
                borderStyle = CssBorderStyle.NONE
                padding = CssEdgeLengths.px(6, 14, 6, 14)
                fontSize = CssLength.px(13f)
                fontWeight = FontWeight.SEMIBOLD
                cursor = CssCursor.POINTER
            }
            setOnClick {
                closeMobileTabOverview()
            }
        }
        headerActions.addChild(doneButton)
        headerRow.addChild(headerActions)
        mobileTabOverviewContainer.addChild(headerRow)

        overviewCardsContainer.clearChildren()
        for (spec in tabSpecs) {
            val isActive = spec.tabId == activeTabId
            val card = StyledContainer().apply {
                addClass("genericui-tabbed-overview-card", "gui-tab-overview-card", "gap-2")
                if (isActive) addClass("active")
                setAttribute("data-tab-id", spec.tabId)
                bootstrap.display = DisplayMode.FLEX
                style.update {
                    display = CssDisplay.FLEX
                    flexDirection = FlexDirection.COLUMN
                    backgroundColor = palette.activeTabSurface
                    borderRadius = CssCornerRadii.px(12)
                    borderWidth = CssEdgeLengths.px(if (isActive) 2 else 1)
                    borderStyle = CssBorderStyle.SOLID
                    borderColor = if (isActive) accentBorderColor else palette.dividerColor
                    padding = CssEdgeLengths.px(12)
                    gap = CssLength.px(4)
                    cursor = CssCursor.POINTER
                }
                setOnClick {
                    selectTab(spec.tabId)
                }
            }

            val cardHeader = FlexBox().apply {
                bootstrap.flexDirection = FlexDirection.ROW
                bootstrap.alignItems = AlignItems.CENTER
                bootstrap.justifyContent = JustifyContent.BETWEEN
                style.update {
                    display = CssDisplay.FLEX
                    flexDirection = FlexDirection.ROW
                    alignItems = AlignItems.CENTER
                    justifyContent = JustifyContent.BETWEEN
                    gap = CssLength.px(8)
                }
            }
            cardHeader.addChild(Label(spec.title).apply {
                maxLines = 1
                addClass("gui-tab-overview-card-title")
                style.update {
                    color = palette.activeText
                    fontSize = CssLength.px(14f)
                    fontWeight = FontWeight.SEMIBOLD
                    flexGrow = 1f
                    minWidth = CssLength.ZERO
                    whiteSpace = CssWhiteSpace.NOWRAP
                    overflow = OverflowBehavior.HIDDEN
                    textOverflow = TextOverflow.ELLIPSIS
                }
            })

            val canClose = spec.closable && !spec.pinned && (tabSpecs.size > 1 || config.allowCloseLastTab)
            if (canClose) {
                val closeBtn = StyledButton(
                    text = "×",
                    icon = null,
                    type = null,
                    size = BootstrapSize.SM
                ).apply {
                    addClass("genericui-tabbed-overview-close-btn", "gui-tab-overview-close-btn")
                    style.update {
                        width = CssLength.px(28)
                        height = CssLength.px(28)
                        minWidth = CssLength.px(28)
                        minHeight = CssLength.px(28)
                        padding = CssEdgeLengths.ZERO
                        borderRadius = CssCornerRadii.px(999)
                        borderWidth = CssEdgeLengths.ZERO
                        borderStyle = CssBorderStyle.NONE
                        backgroundColor = palette.controlSubtleSurface
                        color = palette.activeText
                        fontSize = CssLength.px(14f)
                        cursor = CssCursor.POINTER
                    }
                    setOnClick {
                        closeTab(spec.tabId)
                    }
                }
                cardHeader.addChild(closeBtn)
            }
            card.addChild(cardHeader)

            if (spec.subtitle.isNotBlank()) {
                card.addChild(Label(spec.subtitle).apply {
                    maxLines = 1
                    addClass("genericui-tabbed-overview-subtitle")
                    style.update {
                        color = palette.inactiveText
                        fontSize = CssLength.px(12f)
                        whiteSpace = CssWhiteSpace.NOWRAP
                        overflow = OverflowBehavior.HIDDEN
                        textOverflow = TextOverflow.ELLIPSIS
                    }
                })
            }
            if (!spec.badgeText.isNullOrBlank()) {
                card.addChild(Label(spec.badgeText).apply {
                    maxLines = 1
                    addClass("genericui-tabbed-overview-badge")
                    style.update {
                        color = palette.inactiveText
                        fontSize = CssLength.px(11f)
                    }
                })
            }
            overviewCardsContainer.addChild(card)
        }

        if (overviewCardsContainer.parent !== overviewScrollView) {
            overviewScrollView.clearChildren()
            overviewScrollView.addChild(overviewCardsContainer)
        }
        mobileTabOverviewContainer.addChild(overviewScrollView)
    }

    private fun rebuildClassicTabOverview() {
        mobileTabOverviewContainer.style.update {
            backgroundColor = null
            padding = null
            gap = null
            flexGrow = null
            minHeight = null
            width = null
            height = null
        }
        for (spec in tabSpecs) {
            val isActive = spec.tabId == activeTabId
            val card = FlexBox().apply {
                bootstrap.flexDirection = FlexDirection.COLUMN
                addClass("genericui-tabbed-overview-card", "gap-2")
                if (isActive) addClass("active")
            }

            val cardHeader = FlexBox().apply {
                bootstrap.flexDirection = FlexDirection.ROW
                bootstrap.alignItems = AlignItems.CENTER
                bootstrap.justifyContent = JustifyContent.BETWEEN
                addClass("gap-1")
            }
            val titleBtn = Button(
                text = spec.title,
                type = if (isActive) BootstrapType.PRIMARY else BootstrapType.SECONDARY,
                size = BootstrapSize.SM
            ).apply {
                addClass("genericui-tabbed-overview-select-btn")
                setOnClick {
                    selectTab(spec.tabId)
                }
            }
            cardHeader.addChild(titleBtn)

            val canClose = spec.closable && !spec.pinned && (tabSpecs.size > 1 || config.allowCloseLastTab)
            if (canClose) {
                val closeBtn = Button(
                    text = "×",
                    type = BootstrapType.DANGER,
                    size = BootstrapSize.SM,
                    outline = true
                ).apply {
                    addClass("genericui-tabbed-overview-close-btn")
                    setOnClick {
                        closeTab(spec.tabId)
                    }
                }
                cardHeader.addChild(closeBtn)
            }
            card.addChild(cardHeader)

            if (spec.subtitle.isNotBlank()) {
                card.addChild(Label(spec.subtitle).apply {
                    addClass("genericui-tabbed-overview-subtitle")
                })
            }
            if (!spec.badgeText.isNullOrBlank()) {
                card.addChild(Label(spec.badgeText).apply {
                    addClass("genericui-tabbed-overview-badge")
                })
            }
            mobileTabOverviewContainer.addChild(card)
        }
    }

    override fun onBackPressed(): Boolean {
        if (isMobileTabOverviewOpen) {
            closeMobileTabOverview()
            return true
        }
        return super.onBackPressed()
    }

    override fun onDestroy() {
        disposedForTitleBar = true
        stoppedForTitleBar = true
        if (config.compactBarConfig.compressMenuBar) {
            (resolveHostIWindow() as? Window)?.suppressMobileMenuBarNavbar = false
        }
        clearThemeAndWindowObservers()
        detachOwnedTitleBarStrip()
        ensureStripMountedInHeaderSlot()
        tabHeaderRefs.clear()
        for (fragment in tabFragments.values.toList()) {
            if (fragment !== currentFragment) {
                fragment.performDestroy()
            }
        }
        tabFragments.clear()
        super.onDestroy()
    }

    override fun dispose() {
        disposedForTitleBar = true
        stoppedForTitleBar = true
        if (config.compactBarConfig.compressMenuBar) {
            (resolveHostIWindow() as? Window)?.suppressMobileMenuBarNavbar = false
        }
        clearThemeAndWindowObservers()
        detachOwnedTitleBarStrip()
        tabHeaderRefs.clear()
        super.dispose()
    }

    private companion object {
        private const val CHROMIUM_FALLBACK_GLOBE_SVG: String =
            "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"14\" height=\"14\" viewBox=\"0 0 16 16\" fill=\"none\" stroke=\"#000000\" stroke-width=\"1.35\" stroke-linecap=\"round\" stroke-linejoin=\"round\">" +
                "<circle cx=\"8\" cy=\"8\" r=\"6\"/>" +
                "<path d=\"M 8 2 C 10.6 4.5 10.6 11.5 8 14\"/>" +
                "<path d=\"M 8 2 C 5.4 4.5 5.4 11.5 8 14\"/>" +
                "<line x1=\"2.2\" y1=\"8\" x2=\"13.8\" y2=\"8\"/>" +
                "<line x1=\"3.0\" y1=\"5.2\" x2=\"13.0\" y2=\"5.2\"/>" +
                "<line x1=\"3.0\" y1=\"10.8\" x2=\"13.0\" y2=\"10.8\"/>" +
                "</svg>"

        private val CHROMIUM_FALLBACK_GLOBE_DATA_URL: String =
            DataUrlCodec.encodeUtf8Text(CHROMIUM_FALLBACK_GLOBE_SVG, "image/svg+xml")

        private const val CHROMIUM_COMPACT_TAB_SWITCHER_SVG: String =
            "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"20\" height=\"20\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"#000000\" stroke-width=\"1.85\" stroke-linecap=\"round\" stroke-linejoin=\"round\">" +
                "<rect x=\"4\" y=\"7\" width=\"12\" height=\"12\" rx=\"2.5\"/>" +
                "<path d=\"M8 7V5.5A2.5 2.5 0 0 1 10.5 3h7A2.5 2.5 0 0 1 20 5.5v7A2.5 2.5 0 0 1 17.5 15H16\"/>" +
                "</svg>"

        private val CHROMIUM_COMPACT_TAB_SWITCHER_DATA_URL: String =
            DataUrlCodec.encodeUtf8Text(CHROMIUM_COMPACT_TAB_SWITCHER_SVG, "image/svg+xml")

        private const val DEFAULT_COMPACT_MENU_ICON_SVG: String =
            "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"20\" height=\"20\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"#000000\" stroke-width=\"2.0\" stroke-linecap=\"round\">" +
                "<line x1=\"4\" y1=\"6.5\" x2=\"20\" y2=\"6.5\"/>" +
                "<line x1=\"4\" y1=\"12\" x2=\"20\" y2=\"12\"/>" +
                "<line x1=\"4\" y1=\"17.5\" x2=\"20\" y2=\"17.5\"/>" +
                "</svg>"

        private val DEFAULT_COMPACT_MENU_ICON_DATA_URL: String =
            DataUrlCodec.encodeUtf8Text(DEFAULT_COMPACT_MENU_ICON_SVG, "image/svg+xml")

        private const val DEFAULT_COMPACT_CANCEL_ICON_SVG: String =
            "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"20\" height=\"20\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"#000000\" stroke-width=\"2.0\" stroke-linecap=\"round\">" +
                "<line x1=\"6\" y1=\"6\" x2=\"18\" y2=\"18\"/>" +
                "<line x1=\"18\" y1=\"6\" x2=\"6\" y2=\"18\"/>" +
                "</svg>"

        private val DEFAULT_COMPACT_CANCEL_ICON_DATA_URL: String =
            DataUrlCodec.encodeUtf8Text(DEFAULT_COMPACT_CANCEL_ICON_SVG, "image/svg+xml")
    }
}
