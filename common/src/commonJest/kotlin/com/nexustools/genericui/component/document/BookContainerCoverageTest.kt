package com.nexustools.genericui.component.document

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.content.Table
import com.nexustools.genericui.component.content.TableCell
import com.nexustools.genericui.component.content.TableColumn
import com.nexustools.genericui.component.content.TableRow
import com.nexustools.genericui.component.htmlcompat.Td
import com.nexustools.genericui.component.htmlcompat.Th
import com.nexustools.genericui.component.htmlcompat.Tr
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.surface.Card
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.component.typography.MarkdownView
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.document.PrintPageOrientation
import com.nexustools.genericui.enums.document.PrintPageSize
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.nativeimpl.action.ButtonNativeImpl
import com.nexustools.genericui.nativeimpl.action.DropdownNativeImpl
import com.nexustools.genericui.nativeimpl.action.StyledButtonNativeImpl
import com.nexustools.genericui.nativeimpl.content.ImageNativeImpl
import com.nexustools.genericui.nativeimpl.content.TableNativeImpl
import com.nexustools.genericui.nativeimpl.dialog.DialogWindowNativeImpl
import com.nexustools.genericui.nativeimpl.dialog.FileBrowserDialogNativeImpl
import com.nexustools.genericui.nativeimpl.dialog.StandardDialogsNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockAreaNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockGroupNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockPanelNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockWindowNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockWorkspaceNativeImpl
import com.nexustools.genericui.nativeimpl.dock.ToolPaletteNativeImpl
import com.nexustools.genericui.nativeimpl.document.BookContainerNativeImpl
import com.nexustools.genericui.nativeimpl.feedback.ProgressBarNativeImpl
import com.nexustools.genericui.nativeimpl.feedback.SpinnerNativeImpl
import com.nexustools.genericui.nativeimpl.form.CheckboxNativeImpl
import com.nexustools.genericui.nativeimpl.form.RangeSliderNativeImpl
import com.nexustools.genericui.nativeimpl.form.SelectNativeImpl
import com.nexustools.genericui.nativeimpl.form.StyledTextInputNativeImpl
import com.nexustools.genericui.nativeimpl.form.TextInputNativeImpl
import com.nexustools.genericui.nativeimpl.layout.ContainerNativeImpl
import com.nexustools.genericui.nativeimpl.layout.DividerNativeImpl
import com.nexustools.genericui.nativeimpl.layout.ScrollViewNativeImpl
import com.nexustools.genericui.nativeimpl.layout.StyledContainerNativeImpl
import com.nexustools.genericui.nativeimpl.lazy.LazyGridNativeImpl
import com.nexustools.genericui.nativeimpl.lazy.LazyListNativeImpl
import com.nexustools.genericui.nativeimpl.lazy.TreeViewNativeImpl
import com.nexustools.genericui.nativeimpl.navigation.BottomNavigationBarNativeImpl
import com.nexustools.genericui.nativeimpl.navigation.NavbarNativeImpl
import com.nexustools.genericui.nativeimpl.overlay.PopoverNativeImpl
import com.nexustools.genericui.nativeimpl.shell.ApplicationNativeImpl
import com.nexustools.genericui.nativeimpl.shell.ContextMenuNativeImpl
import com.nexustools.genericui.nativeimpl.shell.MenuBarNativeImpl
import com.nexustools.genericui.nativeimpl.shell.MenuItemNativeImpl
import com.nexustools.genericui.nativeimpl.shell.MenuNativeImpl
import com.nexustools.genericui.nativeimpl.shell.WindowNativeImpl
import com.nexustools.genericui.nativeimpl.system.NetworkMonitorNativeImpl
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.css.StyleSheetRegistry
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class BookStubNativeImpl(
    override val componentClassPrefix: String
) : NativeImpl<Any> {
    override val nativeWidget: Any = Any()
    override var isDisposed: Boolean = false
    private var className: String = ""
    private var visible: Boolean = true
    private var enabled: Boolean = true
    private var tooltip: String? = null

    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) { this.className = className }
    override fun getClass(): String = className
    override fun addClass(className: String) {
        val parts = this.className.split(" ").filter { it.isNotBlank() }.toMutableSet()
        parts.add(className)
        this.className = parts.joinToString(" ")
    }
    override fun removeClass(className: String) {
        val parts = this.className.split(" ").filter { it.isNotBlank() && it != className }
        this.className = parts.joinToString(" ")
    }
    override fun hasClass(className: String): Boolean = this.className.split(" ").any { it == className }
    override fun setVisible(visible: Boolean) { this.visible = visible }
    override fun isVisible(): Boolean = visible
    override fun setEnabled(enabled: Boolean) { this.enabled = enabled }
    override fun isEnabled(): Boolean = enabled
    override fun setTooltipText(tooltip: String?) { this.tooltip = tooltip }
    override fun getTooltipText(): String? = tooltip
    override fun getBounds(): Rect = Rect.ZERO
    override fun applyComputedStyle(style: ComputedStyle) {}
    override fun setOnClick(listener: (() -> Unit)?) {}
    override fun setOnDoubleClick(listener: (() -> Unit)?) {}
    override fun setOnContextMenu(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerMove(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnWheel(listener: ((WheelEvent) -> Unit)?) {}
    override fun setOnKeyDown(listener: ((KeyEvent) -> Unit)?) {}
    override fun setOnKeyUp(listener: ((KeyEvent) -> Unit)?) {}
}

private class FakeBookContainerPeer : BookStubNativeImpl("book-container"), BookContainerNativeImpl<Any> {
    var lastPageSize: PrintPageSize? = null
    var lastOrientation: PrintPageOrientation? = null
    var lastMarginMm: Float? = null
    var lastTitle: String? = null
    val addedSheets = mutableListOf<PrecompiledStyleSheet>()
    val removedSheets = mutableListOf<PrecompiledStyleSheet>()
    var clearedSheetsCount = 0
    var printedCalls = 0

    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setPageSize(pageSize: PrintPageSize, orientation: PrintPageOrientation, marginMm: Float) {
        lastPageSize = pageSize
        lastOrientation = orientation
        lastMarginMm = marginMm
    }
    override fun setDocumentTitle(title: String) {
        lastTitle = title
    }
    override fun addStyleSheet(styleSheet: PrecompiledStyleSheet) {
        addedSheets.add(styleSheet)
    }
    override fun removeStyleSheet(styleSheet: PrecompiledStyleSheet) {
        removedSheets.add(styleSheet)
    }
    override fun clearStyleSheets() {
        clearedSheetsCount++
    }
    override fun printBook(
        documentTitle: String,
        pageSize: PrintPageSize,
        orientation: PrintPageOrientation,
        marginMm: Float
    ): Boolean {
        printedCalls++
        return true
    }
}

private class FakeBookPageContainerPeer(prefix: String) : BookStubNativeImpl(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class FakeBookNativeFactory : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Swing
    val createdBooks = mutableListOf<FakeBookContainerPeer>()
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in BookContainerCoverageTest")

    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> = unsupported()
    override fun createMenuBar(): MenuBarNativeImpl<*> = unsupported()
    override fun createMenu(): MenuNativeImpl<*> = unsupported()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unsupported()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unsupported()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unsupported()
    override fun createDockArea(): DockAreaNativeImpl<*> = unsupported()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unsupported()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unsupported()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = FakeBookPageContainerPeer(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported()
    override fun createBookContainer(): BookContainerNativeImpl<*> =
        FakeBookContainerPeer().also { createdBooks.add(it) }
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = unsupported()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = unsupported()
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unsupported()
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unsupported()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unsupported()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unsupported()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unsupported()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = unsupported()
    override fun createTabContainer(): TabContainerNativeImpl<*> = unsupported()
    override fun createNavbar(): NavbarNativeImpl<*> = unsupported()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = unsupported()
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unsupported()
    override fun createSpinner(): SpinnerNativeImpl<*> = unsupported()
    override fun createPopover(): PopoverNativeImpl<*> = unsupported()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = unsupported()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unsupported()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unsupported()
    override fun createLazyList(): LazyListNativeImpl<*> = unsupported()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unsupported()
    override fun createTreeView(): TreeViewNativeImpl<*> = unsupported()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unsupported()
    override fun createSystemTray(): SystemTrayNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unsupported()
}

private class BookTestMountHost(private val factory: NativeFactory) : Container() {
    override fun resolveActiveFactory(): NativeFactory? = factory
}

@JestSuite
val bookContainerCoverageSuite: JestSuiteNode = jestSuite("BookContainerCoverageTest") {
    afterEach {
        GenericUI.resetForTests()
    }

    it("coversBookNavigationRemovalPagePropertiesAndMetrics") {
        val book = BookContainer(
            pageSize = PrintPageSize.A4,
            orientation = PrintPageOrientation.PORTRAIT,
            marginMm = 10f,
            documentTitle = "Field Guide"
        )
        expect(book.currentPageIndex).toEqual(0)
        expect(book.pages.isEmpty()).toBe(true)

        val p1 = book.addPage("Page One")
        val p2 = book.addPage("Page Two")
        val p3 = book.addPage("")
        expect(book.pages.size).toEqual(3)
        expect(book.getPage(99)).toBeNull()

        // Title toggling on BookPage
        p3.pageTitle = "Renamed Three"
        expect(p3.getAttribute("data-page-title")).toEqual("Renamed Three")
        p3.pageTitle = "   "
        expect(p3.getAttribute("data-page-title")).toBeNull()

        // Navigation boundaries
        expect(book.previousPage()).toBe(false)
        expect(book.goToPage(-1)).toBe(false)
        expect(book.goToPage(5)).toBe(false)
        expect(book.nextPage()).toBe(true)
        expect(book.currentPageIndex).toEqual(1)
        expect(book.nextPage()).toBe(true)
        expect(book.currentPageIndex).toEqual(2)
        expect(book.nextPage()).toBe(false)
        expect(book.previousPage()).toBe(true)
        expect(book.currentPageIndex).toEqual(1)

        // Margin and documentTitle updates
        book.marginMm = 18f
        expect(book.getAttribute("data-margin-mm")).toEqual(18f.toString())
        expect(p1.marginMm).toEqual(18f)
        book.documentTitle = "Revised Guide"
        expect(book.getAttribute("title")).toEqual("Revised Guide")

        // Remove page renumbering & currentPageIndex clamping
        book.goToPage(2)
        book.removePage(99) // out-of-bounds no-op
        book.removePage(0)
        expect(book.pageCount()).toEqual(2)
        expect(p2.pageNumber).toEqual(1)
        expect(p3.pageNumber).toEqual(2)
        expect(book.currentPageIndex).toEqual(1)

        book.clearPages()
        expect(book.pageCount()).toEqual(0)
        expect(book.currentPageIndex).toEqual(0)
    }

    it("coversBookStyleSheetsByPathResourceIdAndObject") {
        val book = BookContainer(documentTitle = "Styled Book")

        // Blank path is ignored
        book.addStyleSheet("   ")
        expect(book.getStyleSheets().isEmpty()).toBe(true)
        expect(book.hasStyleSheet("   ")).toBe(false)
        expect(book.removeStyleSheet("   ")).toBe(false)

        // Unresolved path creates fallback stylesheet
        book.addStyleSheet("app/styles/book_fallback.css")
        expect(book.hasStyleSheet("app/styles/book_fallback.css")).toBe(true)
        expect(book.getStyleSheets().size).toEqual(1)

        // Direct PrecompiledStyleSheet replacement by matching sourcePath
        val customCss = CssStyleSheet.parse(".book-page { padding: 12px; }")
        val sheet1 = object : PrecompiledStyleSheet {
            override val name: String = "BookCustom"
            override val sourcePath: String = "app/styles/custom_book.scss"
            override val cssResourcePath: String = "app/styles/custom_book.css"
            override val styleSheet: CssStyleSheet = customCss
            override val rawCss: String = ".book-page { padding: 12px; }"
        }
        val sheet1Updated = object : PrecompiledStyleSheet {
            override val name: String = "BookCustom"
            override val sourcePath: String = "app/styles/custom_book.scss"
            override val cssResourcePath: String = "app/styles/custom_book.css"
            override val styleSheet: CssStyleSheet = customCss
            override val rawCss: String = ".book-page { padding: 16px; }"
        }
        book.addStyleSheet(sheet1)
        book.addStyleSheet(sheet1Updated)
        expect(book.getStyleSheets().size).toEqual(2)
        expect(book.hasStyleSheet(sheet1Updated)).toBe(true)
        expect(book.hasStyleSheet("BookCustom")).toBe(true)

        // Pages added afterwards receive active stylesheets
        val p = book.addPage("Styled Page")
        expect(p.pageNumber).toEqual(1)

        // ResourceID stylesheet resolution + removal
        val resId = ResourceID(
            id = 0x7f050011,
            type = ResourceType.STYLE,
            name = "book_print_theme",
            relativePath = "app/styles/book_print_theme.scss"
        )
        book.addStyleSheet(resId)
        expect(book.hasStyleSheet(resId)).toBe(true)
        expect(book.removeStyleSheet(resId)).toBe(true)
        expect(book.hasStyleSheet(resId)).toBe(false)

        // Removal by path & object & missing sheet
        expect(book.removeStyleSheet("app/styles/book_fallback.css")).toBe(true)
        expect(book.removeStyleSheet("nonexistent.css")).toBe(false)
        expect(book.removeStyleSheet(sheet1Updated)).toBe(true)
        expect(book.removeStyleSheet(sheet1Updated)).toBe(false)

        // Registered ResourceID path
        StyleSheetRegistry.register("RegisteredBookSheet", "app/styles/registered_book.css", resId, sheet1)
        book.addStyleSheet(resId)
        expect(book.hasStyleSheet(resId)).toBe(true)
        book.clearStyleSheets()
        expect(book.getStyleSheets().isEmpty()).toBe(true)
    }

    it("coversNativeRealizationSyncStateAndPrint") {
        val factory = FakeBookNativeFactory()
        val host = BookTestMountHost(factory)
        val book = BookContainer(
            pageSize = PrintPageSize.LETTER,
            orientation = PrintPageOrientation.LANDSCAPE,
            marginMm = 15f,
            documentTitle = "Native Book"
        )
        val sheet = object : PrecompiledStyleSheet {
            override val name: String = "NativeBookSheet"
            override val sourcePath: String = "app/styles/native_book.css"
            override val cssResourcePath: String = "app/styles/native_book.css"
            override val styleSheet: CssStyleSheet = CssStyleSheet.empty()
            override val rawCss: String = ""
        }
        book.addStyleSheet(sheet)
        host.addChild(book)
        host.ensureNativeImpl()

        val peer = factory.createdBooks.single()
        expect(peer.lastPageSize).toEqual(PrintPageSize.LETTER)
        expect(peer.lastOrientation).toEqual(PrintPageOrientation.LANDSCAPE)
        expect(peer.lastMarginMm).toEqual(15f)
        expect(peer.lastTitle).toEqual("Native Book")
        expect(peer.addedSheets.size).toEqual(1)

        book.pageSize = PrintPageSize.A4
        book.orientation = PrintPageOrientation.PORTRAIT
        book.marginMm = 8f
        book.documentTitle = "Updated Native Book"
        expect(peer.lastPageSize).toEqual(PrintPageSize.A4)
        expect(peer.lastOrientation).toEqual(PrintPageOrientation.PORTRAIT)
        expect(peer.lastMarginMm).toEqual(8f)
        expect(peer.lastTitle).toEqual("Updated Native Book")

        expect(book.print()).toBe(true)
        expect(book.printCount).toEqual(1)
        expect(peer.printedCalls).toEqual(1)

        expect(book.removeStyleSheet(sheet)).toBe(true)
        expect(peer.removedSheets.size).toEqual(1)
        book.clearStyleSheets()
        expect(peer.clearedSheetsCount).toEqual(1)
    }

    it("coversBookPageCollectPrintableLinesAcrossAllSupportedComponents") {
        val book = BookContainer(documentTitle = "Printable")
        val page = book.addPage(title = "Chapter One") {
            addChild(Label("Line A\nLine B"))
            addChild(Button("Submit Action"))
            addChild(MarkdownView("# Heading\nBody line"))
            addChild(Card(title = "Card Title").apply {
                addChild(Label("Inside Card"))
            })
            addChild(Table().apply {
                setColumns(listOf(TableColumn("k", "Key"), TableColumn("v", "Val")))
                setRows(listOf(TableRow("r1", listOf(TableCell("HP"), TableCell("100")))))
                addChild(Tr().apply {
                    addChild(Th().apply { addChild(Label("Col1")) })
                    addChild(Td().apply { addChild(Label("Col2")) })
                })
            })
            addChild(Label("Hidden").apply { isVisible = false })
        }

        val lines = page.collectPrintableLines()
        expect(lines.contains("Chapter One")).toBe(true)
        expect(lines.contains("Line A")).toBe(true)
        expect(lines.contains("Line B")).toBe(true)
        expect(lines.contains("Submit Action")).toBe(true)
        expect(lines.contains("# Heading")).toBe(true)
        expect(lines.contains("Body line")).toBe(true)
        expect(lines.contains("Card Title")).toBe(true)
        expect(lines.contains("Inside Card")).toBe(true)
        expect(lines.contains("Key | Val")).toBe(true)
        expect(lines.contains("HP | 100")).toBe(true)
        expect(lines.contains("Col1 | Col2")).toBe(true)
        expect(lines.contains("Hidden")).toBe(false)
    }
}
