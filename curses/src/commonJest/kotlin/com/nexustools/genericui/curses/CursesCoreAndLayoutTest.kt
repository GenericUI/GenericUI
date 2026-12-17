package com.nexustools.genericui.curses

import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesFocusManager
import com.nexustools.genericui.curses.core.CursesLauncher
import com.nexustools.genericui.curses.core.CursesLayoutController
import com.nexustools.genericui.curses.core.CursesNativeFactory
import com.nexustools.genericui.curses.core.CursesNativeImplHooks
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.impl.CursesButtonNativeImpl
import com.nexustools.genericui.curses.impl.CursesCheckboxNativeImpl
import com.nexustools.genericui.curses.impl.CursesContainerNativeImpl
import com.nexustools.genericui.curses.impl.CursesContextMenuNativeImpl
import com.nexustools.genericui.curses.impl.CursesImplInstaller
import com.nexustools.genericui.curses.impl.CursesProgressBarNativeImpl
import com.nexustools.genericui.curses.impl.CursesTextNativeImpl
import com.nexustools.genericui.curses.terminal.CursesColorDepth
import com.nexustools.genericui.curses.terminal.CursesColorQuantizer
import com.nexustools.genericui.curses.terminal.CursesHeadlessTerminalDriver
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.enums.css.CssDisplay
import com.nexustools.genericui.enums.css.CssFontStyle
import com.nexustools.genericui.enums.css.CssTextDecoration
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.exception.SystemTrayUnsupportedException
import com.nexustools.genericui.geometry.EdgeInsets
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.style.bootstrap.ComponentBootstrap
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.transition.CssTransitionSpec
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cursesCoreAndLayoutSuite: JestSuiteNode = jestSuite("CursesCoreAndLayoutTest") {

    it("cursesBaseNativeImplManagesClassesStylesBatchingAndEvents") {
        var relayoutCount = 0
        val handle = CursesWidgetHandle("button", "btn")
        val impl = CursesBaseNativeImpl(handle, onTriggerRelayout = { relayoutCount++ })

        expect(impl.isDisposed).toBe(false)
        impl.setClass("primary lg")
        expect(impl.getClasses()).toEqual(setOf("primary", "lg"))
        expect(impl.getClass()).toBe("primary lg")
        expect(impl.hasClass("primary")).toBe(true)

        impl.addClass("active primary")
        expect(impl.hasClass("active")).toBe(true)
        impl.removeClass("lg")
        expect(impl.hasClass("lg")).toBe(false)

        val beforeBatch = relayoutCount
        impl.beginBatchAttach()
        impl.setVisible(false)
        impl.setVisible(true)
        impl.setAttribute("id", "submit-btn")
        impl.setAttribute("tabindex", "3")
        impl.setAttribute("focusable", "true")
        expect(relayoutCount).toBe(beforeBatch)
        impl.endBatchAttach()
        expect(relayoutCount > beforeBatch).toBe(true)
        expect(handle.id).toBe("submit-btn")
        expect(handle.tabIndex).toBe(3)
        expect(handle.isFocusable).toBe(true)

        impl.setAttribute("id", null)
        expect(handle.id).toBeNull()

        impl.setEnabled(false)
        expect(impl.isEnabled()).toBe(false)
        impl.setTooltipText("Submit form")
        expect(impl.getTooltipText()).toBe("Submit form")

        val computed = ComputedStyle(
            textColor = RgbaColor(200, 100, 50, 255),
            backgroundColor = RgbaColor(10, 20, 30, 255),
            borderColor = RgbaColor(100, 150, 200, 255),
            accentColor = RgbaColor(50, 200, 150, 255),
            focusRingColor = RgbaColor(255, 220, 40, 255),
            fontWeight = FontWeight.BOLD,
            fontStyle = CssFontStyle.ITALIC,
            textDecoration = CssTextDecoration.UNDERLINE,
            zIndex = 12
        )
        impl.applyComputedStyle(computed)
        // Non-styled buttons ignore aesthetic skinning and typography CSS overrides outside Alien.
        expect(handle.fgColorRgb).toBe(-1)
        expect(handle.bgColorRgb).toBe(-1)
        expect(handle.borderColorRgb).toBe(-1)
        expect(handle.accentColorRgb).toBe(-1)
        expect(handle.focusRingColorRgb).toBe(-1)
        expect(handle.fontBold).toBe(false)
        expect(handle.fontItalic).toBe(false)
        expect(handle.textUnderline).toBe(false)
        expect(handle.zIndex).toBe(12)

        // Explicitly Styled* widgets and Alien subtrees (data-style-engine="custom") accept full styles.
        val styledHandle = CursesWidgetHandle("genericui:styled-component", "styled-component")
        val styledImpl = CursesBaseNativeImpl(styledHandle)
        styledImpl.applyComputedStyle(computed)
        expect(styledHandle.fgColorRgb).toBe(CursesColorQuantizer.rgb(200, 100, 50))
        expect(styledHandle.bgColorRgb).toBe(CursesColorQuantizer.rgb(10, 20, 30))
        expect(styledHandle.borderColorRgb).toBe(CursesColorQuantizer.rgb(100, 150, 200))
        expect(styledHandle.accentColorRgb).toBe(CursesColorQuantizer.rgb(50, 200, 150))
        expect(styledHandle.focusRingColorRgb).toBe(CursesColorQuantizer.rgb(255, 220, 40))
        expect(styledHandle.fontBold).toBe(true)
        expect(styledHandle.fontItalic).toBe(true)
        expect(styledHandle.textUnderline).toBe(true)

        impl.setAttribute("data-style-engine", "custom")
        expect(handle.fgColorRgb).toBe(CursesColorQuantizer.rgb(200, 100, 50))
        expect(handle.bgColorRgb).toBe(CursesColorQuantizer.rgb(10, 20, 30))
        expect(handle.borderColorRgb).toBe(CursesColorQuantizer.rgb(100, 150, 200))
        expect(handle.accentColorRgb).toBe(CursesColorQuantizer.rgb(50, 200, 150))
        expect(handle.focusRingColorRgb).toBe(CursesColorQuantizer.rgb(255, 220, 40))
        expect(handle.fontBold).toBe(true)
        expect(handle.fontItalic).toBe(true)
        expect(handle.textUnderline).toBe(true)
        impl.setAttribute("data-style-engine", null)

        impl.applyComponentStyle(ComponentStyle())
        impl.applyComponentBootstrap(ComponentBootstrap())
        expect(handle.componentStyle).toBeNotNull()
        expect(handle.componentBootstrap).toBeNotNull()

        impl.setHoveredState(true)
        expect(impl.isHoveredState()).toBe(true)
        impl.setFocusedState(true)
        expect(impl.isFocusedState()).toBe(true)
        impl.setActivePressedState(true)
        expect(impl.isActivePressedState()).toBe(true)
        impl.setFocusable(false)
        expect(impl.isFocusable()).toBe(false)

        expect(impl.supportsNativeTransitions()).toBe(false)
        val parsedSpecs = CssTransitionSpec.parseList("opacity 200ms ease")
        impl.configureNativeTransitions(parsedSpecs)
        expect(impl.runNativeTransition("opacity", "0", "1", parsedSpecs.first()) {}).toBe(false)

        var eventsMask = 0
        impl.setOnClick { eventsMask = eventsMask or 1 }
        impl.setOnDoubleClick { eventsMask = eventsMask or 2 }
        impl.setOnContextMenu { eventsMask = eventsMask or 4 }
        impl.setOnPointerDown { eventsMask = eventsMask or 8 }
        impl.setOnPointerMove { eventsMask = eventsMask or 16 }
        impl.setOnPointerUp { eventsMask = eventsMask or 32 }
        impl.setOnPointerEnter { eventsMask = eventsMask or 64 }
        impl.setOnPointerLeave { eventsMask = eventsMask or 128 }
        impl.setOnWheel { eventsMask = eventsMask or 256 }
        impl.setOnKeyDown { eventsMask = eventsMask or 512 }
        impl.setOnKeyUp { eventsMask = eventsMask or 1024 }
        impl.setOnBeforeTargetFramePresent { _, _ -> eventsMask = eventsMask or 2048 }

        handle.onClick?.invoke()
        handle.onDoubleClick?.invoke()
        handle.onContextMenu?.invoke(PointerEvent())
        handle.onPointerDown?.invoke(PointerEvent())
        handle.onPointerMove?.invoke(PointerEvent())
        handle.onPointerUp?.invoke(PointerEvent())
        handle.onPointerEnter?.invoke(PointerEvent())
        handle.onPointerLeave?.invoke(PointerEvent())
        handle.onWheel?.invoke(WheelEvent(0f, 0f, 0f, -1f))
        handle.onKeyDown?.invoke(KeyEvent(key = "a"))
        handle.onKeyUp?.invoke(KeyEvent(key = "a"))
        handle.onBeforeTargetFramePresent?.invoke(1L, 16.0)
        expect(eventsMask).toBe(4095)

        impl.dispose()
        expect(impl.isDisposed).toBe(true)
        impl.dispose()
    }

    it("cursesBaseContainerManagesChildrenOverflowAndScroll") {
        val containerHandle = CursesWidgetHandle("div", "container")
        val container = CursesBaseContainerNativeImpl(containerHandle)
        val child1 = CursesBaseNativeImpl(CursesWidgetHandle("span", "text"))
        val child2 = CursesBaseNativeImpl(CursesWidgetHandle("button", "btn"))

        container.addChildNative(child1, -1)
        container.addChildNative(child2, 0)
        expect(containerHandle.children.size).toBe(2)
        expect(containerHandle.children[0]).toBe(child2.nativeWidget)

        container.syncOverflowPolicy(OverflowBehavior.SCROLL, OverflowBehavior.AUTO)
        expect(containerHandle.overflowX).toBe(OverflowBehavior.SCROLL)
        expect(containerHandle.overflowY).toBe(OverflowBehavior.AUTO)

        containerHandle.cellW = 20
        containerHandle.cellH = 5
        containerHandle.scrollWidth = 50
        containerHandle.scrollHeight = 20
        var lastScroll = -1 to -1
        container.setOnScroll { sx, sy -> lastScroll = sx to sy }
        container.setScrollPosition(99, 99, smooth = false)
        expect(container.getScrollX()).toBe(30)
        expect(container.getScrollY()).toBe(15)
        expect(container.getScrollWidth()).toBe(50)
        expect(container.getScrollHeight()).toBe(20)
        expect(lastScroll).toEqual(30 to 15)

        container.removeChildNative(child1)
        expect(containerHandle.children.size).toBe(1)
        container.clearChildrenNative()
        expect(containerHandle.children.size).toBe(0)
    }

    it("cursesLayoutControllerMeasuresAndPositionsTreesAccurately") {
        val lc = CursesLayoutController(cellWidthPx = 8.0, cellHeightPx = 16.0)
        expect(lc.colsToPx(10)).toBe(80)
        expect(lc.rowsToPx(5)).toBe(80)
        expect(lc.pxToCols(80)).toBe(10)
        expect(lc.pxToRows(80)).toBe(5)

        val win = CursesWidgetHandle("genericui:window", "window").apply {
            runtimeAttributes["windowHeaderRows"] = 1
            runtimeAttributes["windowFooterRows"] = 1
            computedStyle = ComputedStyle(
                display = CssDisplay.FLEX,
                flexDirection = FlexDirection.COLUMN,
                gap = CssLength.px(16)
            )
        }
        val btn = CursesWidgetHandle("button", "btn").apply { textContent = "Save" }
        val txt = CursesWidgetHandle("span", "text").apply { textContent = "Hello" }
        val inp = CursesWidgetHandle("input", "input").apply { textContent = "abc" }
        val ta = CursesWidgetHandle("textarea", "textarea")
        val chk = CursesWidgetHandle("checkbox", "checkbox").apply { textContent = "Agree" }
        val div = CursesWidgetHandle("divider", "hr")
        val prog = CursesWidgetHandle("progressbar", "progress")
        val spin = CursesWidgetHandle("spinner", "spinner")
        val nav = CursesWidgetHandle("navbar", "navbar")
        val hidden = CursesWidgetHandle("div", "hidden").apply { isVisible = false }
        val custom = CursesWidgetHandle("div", "custom").apply {
            onMeasurePreferredSize = { _, _ -> Size(12, 2) }
            margin = EdgeInsets.all(8)
        }

        listOf(btn, txt, inp, ta, chk, div, prog, spin, nav, hidden, custom).forEach { win.addChild(it) }
        lc.layout(win, cols = 80, rows = 40)

        expect(win.cellW).toBe(80)
        expect(win.cellH).toBe(40)
        expect(btn.cellX >= 1).toBe(true)
        expect(btn.cellY >= 2).toBe(true) // 1 border row + 1 header row
        expect(txt.cellY > btn.cellY).toBe(true)
        expect(ta.cellH >= 4).toBe(true)
        expect(custom.cellH >= 2).toBe(true)
        expect(hidden.cellW).toBe(0)
        expect(hidden.cellH).toBe(0)
        expect(hidden.boundsPx).toBe(Rect.ZERO)

        // Undecorated window removes border inset
        val plainWin = CursesWidgetHandle("genericui:window", "window").apply {
            runtimeAttributes["windowUndecorated"] = true
        }
        val inner = CursesWidgetHandle("span", "text").apply { textContent = "Edge" }
        plainWin.addChild(inner)
        lc.layout(plainWin, cols = 40, rows = 10)
        expect(inner.cellX).toBe(0)
        expect(inner.cellY).toBe(0)
    }

    it("cursesFocusManagerHandlesTabOrderDirectionalAndMouseFocus") {
        val fm = CursesFocusManager()
        val root = CursesWidgetHandle("div", "root").apply {
            cellX = 0; cellY = 0; cellW = 40; cellH = 20
        }
        val a = CursesWidgetHandle("button", "btn").apply {
            isFocusable = true; tabIndex = 2; cellX = 2; cellY = 2; cellW = 8; cellH = 2
        }
        val b = CursesWidgetHandle("button", "btn").apply {
            isFocusable = true; tabIndex = 1; cellX = 20; cellY = 2; cellW = 8; cellH = 2
        }
        val c = CursesWidgetHandle("button", "btn").apply {
            isFocusable = true; tabIndex = 0; cellX = 2; cellY = 10; cellW = 8; cellH = 2
        }
        val nonFocusChild = CursesWidgetHandle("span", "label").apply {
            isFocusable = false; cellX = 2; cellY = 10; cellW = 4; cellH = 1
        }
        c.addChild(nonFocusChild)
        val disabled = CursesWidgetHandle("button", "btn").apply {
            isFocusable = true; isEnabled = false; cellX = 20; cellY = 10; cellW = 8; cellH = 2
        }
        root.addChild(a)
        root.addChild(b)
        root.addChild(c)
        root.addChild(disabled)

        val order = fm.collectFocusable(root)
        expect(order.size).toBe(3)
        expect(order[0]).toBe(b) // tabIndex 1
        expect(order[1]).toBe(a) // tabIndex 2
        expect(order[2]).toBe(c) // tabIndex 0

        expect(fm.focusNext(root)).toBe(b)
        expect(b.isFocused).toBe(true)
        expect(fm.focusNext(root)).toBe(a)
        expect(fm.focusPrevious(root)).toBe(b)

        expect(fm.focusDirectional(root, dx = -1, dy = 0)).toBe(a)
        expect(fm.focusDirectional(root, dx = 0, dy = 1)).toBe(c)
        expect(fm.focusDirectional(root, dx = 0, dy = -1)).toBe(a)
        expect(fm.focusDirectional(root, dx = 1, dy = 0)).toBe(b)

        // Clicking on non-focusable child walks up to focusable parent `c`
        expect(fm.handleMouseFocus(root, 3, 10)).toBe(c)
        expect(fm.focusedHandle).toBe(c)

        fm.clearFocus()
        expect(fm.focusedHandle).toBeNull()
        expect(c.isFocused).toBe(false)
    }

    it("headlessDriverSystemTrayHooksAndServicesBehaveCleanly") {
        CursesImplInstaller.ensureInstalled()
        CursesLauncher.resetRuntimeState()

        val driver = CursesHeadlessTerminalDriver(initialCols = 40, initialRows = 12, colorDepth = CursesColorDepth.ANSI_256)
        expect(driver.colorDepth).toBe(CursesColorDepth.ANSI_256)
        driver.enterAlternateScreen()
        driver.enableRawMode()
        driver.enableMouseTracking()
        expect(driver.inAlternateScreen).toBe(true)
        expect(driver.inRawMode).toBe(true)
        expect(driver.mouseTrackingEnabled).toBe(true)
        expect(driver.capturedWrites.size).toBe(2)

        driver.enqueueRawAnsi("hi\u001b[A")
        driver.resize(90, 30)
        expect(driver.terminalSize()).toEqual(90 to 30)
        val polled = driver.pollInput(0)
        expect(polled.any { it is CursesInputEvent.Key && it.char == "h" }).toBe(true)
        expect(polled.any { it is CursesInputEvent.Key && it.key == "ArrowUp" }).toBe(true)
        expect(polled.any { it is CursesInputEvent.Resize && it.cols == 90 && it.rows == 30 }).toBe(true)

        driver.disableMouseTracking()
        driver.exitAlternateScreen()
        driver.restoreMode()
        expect(driver.inAlternateScreen).toBe(false)
        expect(driver.inRawMode).toBe(false)
        expect(driver.mouseTrackingEnabled).toBe(false)
        driver.clearCapturedWrites()
        expect(driver.lastWrite).toBeNull()

        val factory = CursesNativeFactory()
        expect(factory.backendTarget).toBe(BackendTarget.Curses)
        expect(factory.supportsSystemTray).toBe(false)
        expect(CursesNativeImplHooks.createButton).toBeNotNull()

        val tray = factory.createSystemTray()
        expect(tray.isSupported).toBe(false)
        val ctx = CursesContextMenuNativeImpl()
        val trayCalls: List<() -> Unit> = listOf(
            { tray.setIcon("icon.png") },
            { tray.setMacosIcon("icon_mac.png") },
            { tray.setTooltip("Tip") },
            { tray.setBadgeText("3") },
            { tray.setContextMenu(ctx) },
            { tray.setOnTrayIconClicked {} }
        )
        for (call in trayCalls) {
            var thrown: Throwable? = null
            try {
                call()
            } catch (t: Throwable) {
                thrown = t
            }
            expect(thrown is SystemTrayUnsupportedException).toBe(true)
        }
        tray.dispose()
        expect(tray.isDisposed).toBe(true)

        CursesLauncher.resetRuntimeState()
    }

    it("cursesEnforcesNativeFirstStyleAndBootstrapColorPolicy") {
        val css = ComputedStyle(
            textColor = RgbaColor(210, 90, 60, 255),
            backgroundColor = RgbaColor(20, 40, 60, 255),
            borderColor = RgbaColor(90, 130, 170, 255),
            accentColor = RgbaColor(40, 180, 120, 255),
            focusRingColor = RgbaColor(240, 200, 50, 255),
            fontWeight = FontWeight.BOLD,
            fontStyle = CssFontStyle.ITALIC,
            textDecoration = CssTextDecoration.UNDERLINE
        )

        val button = CursesButtonNativeImpl("btn")
        expect(button.allowsAestheticStyleSkinning()).toBe(false)
        expect(button.allowsTypographyStyleOverrides()).toBe(false)
        expect(button.allowsBootstrapSemanticColors()).toBe(true)
        button.applyComputedStyle(css)
        expect(button.nativeWidget.bgColorRgb).toBe(-1)
        expect(button.nativeWidget.fgColorRgb).toBe(-1)

        val card = CursesContainerNativeImpl("card", "genericui:card")
        expect(card.allowsAestheticStyleSkinning()).toBe(false)
        expect(card.allowsBootstrapSemanticColors()).toBe(true)
        card.applyComputedStyle(css)
        expect(card.nativeWidget.bgColorRgb).toBe(-1)
        card.applyComponentBootstrap(ComponentBootstrap().apply { type = BootstrapType.INFO })
        expect(card.effectiveSemanticBootstrapType()).toBe(BootstrapType.INFO)
        expect(card.resolveSemanticSurface(darkMode = true)).toBeNotNull()

        val badge = CursesTextNativeImpl("badge", "badge")
        expect(badge.allowsAestheticStyleSkinning()).toBe(false)
        expect(badge.allowsTypographyStyleOverrides()).toBe(false)
        expect(badge.allowsBootstrapSemanticColors()).toBe(true)
        badge.applyComputedStyle(css)
        expect(badge.nativeWidget.bgColorRgb).toBe(-1)
        expect(badge.nativeWidget.fgColorRgb).toBe(-1)

        val plainText = CursesTextNativeImpl("p", "")
        expect(plainText.allowsAestheticStyleSkinning()).toBe(false)
        expect(plainText.allowsTypographyStyleOverrides()).toBe(true)
        expect(plainText.allowsBootstrapSemanticColors()).toBe(false)
        plainText.applyComputedStyle(css)
        expect(plainText.nativeWidget.bgColorRgb).toBe(-1)
        expect(plainText.nativeWidget.fgColorRgb).toBe(CursesColorQuantizer.rgb(210, 90, 60))
        expect(plainText.nativeWidget.fontBold).toBe(true)

        val checkbox = CursesCheckboxNativeImpl()
        val progressBar = CursesProgressBarNativeImpl()
        val plainContainer = CursesContainerNativeImpl("vstack", "div")
        expect(checkbox.allowsBootstrapSemanticColors()).toBe(false)
        expect(progressBar.allowsBootstrapSemanticColors()).toBe(false)
        expect(plainContainer.allowsBootstrapSemanticColors()).toBe(false)
        checkbox.applyComponentBootstrap(ComponentBootstrap().apply { type = BootstrapType.DANGER })
        expect(checkbox.effectiveSemanticBootstrapType()).toBeNull()

        checkbox.setAttribute("data-style-engine", "custom")
        expect(checkbox.allowsAestheticStyleSkinning()).toBe(true)
        expect(checkbox.allowsTypographyStyleOverrides()).toBe(true)
        expect(checkbox.allowsBootstrapSemanticColors()).toBe(true)
        expect(checkbox.effectiveSemanticBootstrapType()).toBe(BootstrapType.DANGER)
    }
}
