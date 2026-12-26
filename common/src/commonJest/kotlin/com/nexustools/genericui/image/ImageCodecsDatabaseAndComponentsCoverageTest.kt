package com.nexustools.genericui.image

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.composite.Composite
import com.nexustools.genericui.component.content.ImageView
import com.nexustools.genericui.component.form.styled.StyledSlider
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.HybridBreakpointSpec
import com.nexustools.genericui.component.layout.HybridColumnLayout
import com.nexustools.genericui.component.layout.HybridColumnSpec
import com.nexustools.genericui.component.layout.HybridFoldMode
import com.nexustools.genericui.component.layout.HybridFullscreenPolicy
import com.nexustools.genericui.component.layout.HybridLayoutMode
import com.nexustools.genericui.component.layout.HybridSplitNavigationLayout
import com.nexustools.genericui.component.layout.HybridTabPlacement
import com.nexustools.genericui.component.layout.SplitPaneLayout
import com.nexustools.genericui.component.media.Image
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.tabs.ButtonTab
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.BootstrapSize
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.enums.ui.Orientation
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.event.PointerDragManager
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.image.cache.ImageCacheManager
import com.nexustools.genericui.nativeimpl.image.ImageCodecNativeImpl
import com.nexustools.genericui.image.codec.LibJpegCodec
import com.nexustools.genericui.image.codec.LibPngCodec
import com.nexustools.genericui.image.codec.LibWebpCodec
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
import com.nexustools.genericui.nativeimpl.system.DatabaseNativeImpl
import com.nexustools.genericui.nativeimpl.system.NetworkMonitorNativeImpl
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.color.ImageTintMode
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.util.Database
import com.nexustools.genericui.util.db.DatabaseColumnSpec
import com.nexustools.genericui.util.db.DatabaseColumnType
import com.nexustools.genericui.util.db.DatabaseFilter
import com.nexustools.genericui.util.db.DatabaseQuery
import com.nexustools.genericui.util.db.DatabaseRecord
import com.nexustools.genericui.util.db.DatabaseTableSchema
import com.nexustools.genericui.util.db.DatabaseValue
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.buffer.KNodeBufferEncoding
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.io.KNodeWritable
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.promise.KNodePromise

private open class MediaCovNativeImpl(val tag: String) : NativeImpl<Any> {
    override val nativeWidget: Any = tag
    override val componentClassPrefix: String = tag
    override var isDisposed: Boolean = false
    private var cls = ""
    private var visible = true
    private var enabled = true
    private var hovered = false
    private var focused = false
    private var pressed = false
    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) { cls = className }
    override fun getClass(): String = cls
    override fun addClass(className: String) { cls = "$cls $className".trim() }
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = cls.contains(className)
    override fun setVisible(visible: Boolean) { this.visible = visible }
    override fun isVisible(): Boolean = visible
    override fun setEnabled(enabled: Boolean) { this.enabled = enabled }
    override fun isEnabled(): Boolean = enabled
    override fun setHoveredState(hovered: Boolean) { this.hovered = hovered }
    override fun isHoveredState(): Boolean = hovered
    override fun setFocusedState(focused: Boolean) { this.focused = focused }
    override fun isFocusedState(): Boolean = focused
    override fun setActivePressedState(activePressed: Boolean) { this.pressed = activePressed }
    override fun isActivePressedState(): Boolean = pressed
    override fun setTooltipText(tooltip: String?) {}
    override fun getTooltipText(): String? = null
    override fun getBounds(): Rect = Rect(0, 0, 200, 40)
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

private class MediaCovContainerNativeImpl(prefix: String) : MediaCovNativeImpl(prefix), ContainerNativeImpl<Any> {
    val children = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) { children.add(childImpl) }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.remove(childImpl) }
    override fun clearChildrenNative() { children.clear() }
}

private class MediaCovStyledContainerNativeImpl(prefix: String) : MediaCovNativeImpl(prefix), StyledContainerNativeImpl<Any> {
    var lastVisuals: StyledVisualSpec = StyledVisualSpec()
    val children = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) { children.add(childImpl) }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.remove(childImpl) }
    override fun clearChildrenNative() { children.clear() }
    override fun setStyledVisuals(visuals: StyledVisualSpec) { lastVisuals = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = lastVisuals
}

private class MediaCovStyledComponentNativeImpl(prefix: String) : MediaCovNativeImpl(prefix), com.nexustools.genericui.nativeimpl.surface.StyledComponentNativeImpl<Any> {
    private var visuals = StyledVisualSpec()
    override fun setStyledVisuals(visuals: StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = visuals
    override fun setHoverVisuals(visuals: StyledVisualSpec?) {}
    override fun setFocusVisuals(visuals: StyledVisualSpec?) {}
    override fun setActiveVisuals(visuals: StyledVisualSpec?) {}
    override fun setDisabledVisuals(visuals: StyledVisualSpec?) {}
}

private class MediaCovImageNativeImpl : MediaCovNativeImpl("img"), ImageNativeImpl<Any> {
    private var currentSrc: String? = null
    private var currentPlaceholder: String? = null
    private var currentBuf: ImageBuffer? = null
    private var currentFit: ObjectFit = ObjectFit.CONTAIN
    private var currentTintColor: RgbaColor? = null
    private var currentTintMode: ImageTintMode = ImageTintMode.NONE
    private var currentFilter: CssFilter? = null
    private var currentAntialias: Boolean = true
    override fun setSourceUrl(url: String?) { currentSrc = url }
    override fun getSourceUrl(): String? = currentSrc
    override fun setImageBuffer(buffer: ImageBuffer?) { currentBuf = buffer }
    override fun setPlaceholderUrl(url: String?) { currentPlaceholder = url }
    override fun getPlaceholderUrl(): String? = currentPlaceholder
    override fun setFallbackText(fallback: String?) {}
    override fun setObjectFit(fit: ObjectFit) { currentFit = fit }
    override fun getObjectFit(): ObjectFit = currentFit
    override fun setAntialiasing(enabled: Boolean) { currentAntialias = enabled }
    override fun isAntialiasing(): Boolean = currentAntialias
    override fun setTintColor(color: RgbaColor?) { currentTintColor = color }
    override fun getTintColor(): RgbaColor? = currentTintColor
    override fun setTintMode(mode: ImageTintMode) { currentTintMode = mode }
    override fun getTintMode(): ImageTintMode = currentTintMode
    override fun setCssFilter(filter: CssFilter?) { currentFilter = filter }
    override fun getCssFilter(): CssFilter? = currentFilter
}

private class MediaCovButtonNativeImpl(prefix: String) : MediaCovNativeImpl(prefix), ButtonNativeImpl<Any> {
    private var t = ""
    private var ic: String? = null
    override fun setText(text: String) { t = text }
    override fun getText(): String = t
    override fun setIcon(icon: String?) { ic = icon }
    override fun getIcon(): String? = ic
}

private class MediaCovStyledButtonNativeImpl(prefix: String) : MediaCovNativeImpl(prefix), StyledButtonNativeImpl<Any> {
    private var t = ""
    private var ic: String? = null
    private var base = StyledVisualSpec()
    private var hover: StyledVisualSpec? = null
    private var focus: StyledVisualSpec? = null
    private var active: StyledVisualSpec? = null
    private var disabled: StyledVisualSpec? = null
    override fun setText(text: String) { t = text }
    override fun getText(): String = t
    override fun setIcon(icon: String?) { ic = icon }
    override fun getIcon(): String? = ic
    override fun setBaseVisuals(visuals: StyledVisualSpec) { base = visuals }
    override fun getBaseVisuals(): StyledVisualSpec = base
    override fun setHoverVisuals(visuals: StyledVisualSpec?) { hover = visuals }
    override fun getHoverVisuals(): StyledVisualSpec? = hover
    override fun setFocusVisuals(visuals: StyledVisualSpec?) { focus = visuals }
    override fun getFocusVisuals(): StyledVisualSpec? = focus
    override fun setActiveVisuals(visuals: StyledVisualSpec?) { active = visuals }
    override fun getActiveVisuals(): StyledVisualSpec? = active
    override fun setDisabledVisuals(visuals: StyledVisualSpec?) { disabled = visuals }
    override fun getDisabledVisuals(): StyledVisualSpec? = disabled
}

private class MediaCovWindowNativeImpl : MediaCovNativeImpl("window"), WindowNativeImpl<Any> {
    private var title = ""
    private var size = Size(1280, 800)
    private var state = WindowState.NORMAL
    private var fs = false
    override val supportsCustomTitleBar: Boolean = false
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = false
    override val supportsMultiWindow: Boolean = true
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowSize(size: Size) { this.size = size }
    override fun getWindowSize(): Size = size
    override fun setWindowState(state: WindowState) { this.state = state }
    override fun getWindowState(): WindowState = state
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { fs = fullscreen }
    override fun isFullscreen(): Boolean = fs
    override fun applyTitleBarInstructions(titleBar: TitleBar?) {}
    override fun setMenuBarNative(menuBarImpl: MenuBarNativeImpl<*>?) {}
    override fun setNavBarNative(navBarImpl: NativeImpl<*>?) {}
    override fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?) {}
    override fun showWindow() {}
    override fun closeWindow() {}
    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) {}
    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) {}
    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {}
}

private class InMemoryDatabaseNativeImpl(
    override val databaseName: String,
    override val filePath: String,
    override val version: Int
) : DatabaseNativeImpl {
    override var isDisposed: Boolean = false
    private val schemas = linkedMapOf<String, DatabaseTableSchema>()
    private val tableRecords = linkedMapOf<String, LinkedHashMap<String, DatabaseRecord>>()
    private val blobs = linkedMapOf<String, LinkedHashMap<String, ByteArray>>()

    override suspend fun defineTable(schema: DatabaseTableSchema): Boolean {
        schemas[schema.tableName] = schema
        tableRecords.getOrPut(schema.tableName) { linkedMapOf() }
        return true
    }

    override suspend fun putRecord(table: String, record: DatabaseRecord): Boolean {
        tableRecords.getOrPut(table) { linkedMapOf() }[record.key] = record
        return true
    }

    override suspend fun getRecord(table: String, key: String): DatabaseRecord? =
        tableRecords[table]?.get(key)

    override suspend fun query(query: DatabaseQuery): List<DatabaseRecord> =
        tableRecords[query.table]?.values?.toList().orEmpty()

    override suspend fun count(query: DatabaseQuery): Long =
        tableRecords[query.table]?.size?.toLong() ?: 0L

    override suspend fun deleteWhere(query: DatabaseQuery): Int {
        val m = tableRecords[query.table] ?: return 0
        val sz = m.size
        m.clear()
        return sz
    }

    override suspend fun read(table: String, key: String): KNodeBuffer? =
        blobs[table]?.get(key)?.let { KNodeBuffer.wrap(it) }

    override suspend fun write(table: String, key: String, buffer: KNodeBuffer, append: Boolean): Boolean {
        val t = blobs.getOrPut(table) { linkedMapOf() }
        val next = buffer.toByteArray()
        t[key] = if (append && t[key] != null) t[key]!! + next else next
        return true
    }

    override suspend fun openReadable(table: String, key: String): KNodeReadable? = null

    override suspend fun openWritable(table: String, key: String, append: Boolean): KNodeWritable {
        val t = blobs.getOrPut(table) { linkedMapOf() }
        return object : KNodeWritable {
            private val acc = mutableListOf<Byte>()
            private var finished = false
            private var disposed = false
            override val isDisposed: Boolean get() = disposed
            override val isWritable: Boolean get() = !finished && !disposed
            override val isFinished: Boolean get() = finished
            override var bytesWritten: Long = 0L
            override var highWaterMark: Int = 16384
            override var byteOrder: com.nexustools.knode.buffer.KNodeByteOrder =
                com.nexustools.knode.buffer.KNodeByteOrder.LITTLE_ENDIAN
            private fun noopDisposable(): com.nexustools.knode.io.KNodeDisposable =
                object : com.nexustools.knode.io.KNodeDisposable {
                    override fun dispose() {}
                }
            override fun write(buffer: KNodeBuffer): Boolean {
                val bytes = buffer.toByteArray()
                acc.addAll(bytes.toList())
                bytesWritten += bytes.size
                return true
            }
            override fun flush(): KNodePromise<Unit> = KNodePromise.resolve(Unit)
            override fun end(finalBuffer: KNodeBuffer?): KNodePromise<Unit> {
                if (finalBuffer != null) {
                    val bytes = finalBuffer.toByteArray()
                    acc.addAll(bytes.toList())
                    bytesWritten += bytes.size
                }
                finished = true
                val arr = acc.toByteArray()
                t[key] = if (append && t[key] != null) t[key]!! + arr else arr
                return KNodePromise.resolve(Unit)
            }
            override fun onDrain(listener: () -> Unit): com.nexustools.knode.io.KNodeDisposable = noopDisposable()
            override fun onFinish(listener: () -> Unit): com.nexustools.knode.io.KNodeDisposable = noopDisposable()
            override fun onError(listener: (Throwable) -> Unit): com.nexustools.knode.io.KNodeDisposable = noopDisposable()
            override fun onClose(listener: () -> Unit): com.nexustools.knode.io.KNodeDisposable = noopDisposable()
            override fun close(): KNodePromise<Unit> {
                finished = true
                disposed = true
                val arr = acc.toByteArray()
                if (arr.isNotEmpty()) {
                    t[key] = if (append && t[key] != null) t[key]!! + arr else arr
                }
                return KNodePromise.resolve(Unit)
            }
            override fun dispose() {
                disposed = true
            }
        }
    }

    override suspend fun exists(table: String, key: String): Boolean =
        blobs[table]?.containsKey(key) == true

    override suspend fun byteSize(table: String, key: String): Long =
        blobs[table]?.get(key)?.size?.toLong() ?: 0L

    override suspend fun delete(table: String, key: String): Boolean =
        blobs[table]?.remove(key) != null

    override suspend fun keys(table: String, prefix: String): List<String> =
        blobs[table]?.keys?.filter { it.startsWith(prefix) }.orEmpty()

    override suspend fun clearTable(table: String): Int {
        val c1 = blobs[table]?.size ?: 0
        val c2 = tableRecords[table]?.size ?: 0
        blobs[table]?.clear()
        tableRecords[table]?.clear()
        return c1 + c2
    }

    override suspend fun dropTable(table: String): Boolean {
        val s = schemas.remove(table) != null
        val b = blobs.remove(table) != null
        val r = tableRecords.remove(table) != null
        return s || b || r
    }

    override suspend fun tables(): List<String> =
        (schemas.keys + tableRecords.keys + blobs.keys).distinct()

    override suspend fun totalByteSize(table: String): Long =
        blobs[table]?.values?.sumOf { it.size.toLong() } ?: 0L

    override fun dispose() { isDisposed = true }
}

private class MediaCovFactory(
    override val backendTarget: BackendTarget = BackendTarget.Windows
) : NativeFactory {
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused")
    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> = MediaCovWindowNativeImpl()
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
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = MediaCovContainerNativeImpl(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = MediaCovStyledContainerNativeImpl(classPrefix)
    override fun createStyledComponent(classPrefix: String, tagName: String): com.nexustools.genericui.nativeimpl.surface.StyledComponentNativeImpl<*> = MediaCovStyledComponentNativeImpl(classPrefix)
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = object : MediaCovNativeImpl("txt"), TextNativeImpl<Any> {
        private var t = ""
        private var maxLines: Int? = null
        override fun setText(text: String) { t = text }
        override fun getText(): String = t
        override fun setMaxLines(maxLines: Int?) { this.maxLines = maxLines }
        override fun getMaxLines(): Int? = maxLines
    }
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = MediaCovImageNativeImpl()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = MediaCovButtonNativeImpl(classPrefix)
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = MediaCovStyledButtonNativeImpl(classPrefix)
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unsupported()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unsupported()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unsupported()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unsupported()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = object : MediaCovNativeImpl("tab"), TabNativeImpl<Any> {
        override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
        override fun removeChildNative(childImpl: NativeImpl<*>) {}
        override fun clearChildrenNative() {}
        override fun setTabIdNative(id: String) {}
        override fun setTitleNative(title: String) {}
        override fun setIconNative(icon: String?) {}
        override fun setTooltipNative(tooltip: String?) {}
        override fun setClosableNative(closable: Boolean) {}
        override fun setDirtyNative(dirty: Boolean) {}
        override fun setPinnedNative(pinned: Boolean) {}
        override fun setEditableNative(editable: Boolean) {}
        override fun setBadgeNative(badgeText: String?, variantCss: String?) {}
        override fun setSelectedNative(selected: Boolean) {}
        override fun setCustomHeaderComponentNative(customImpl: NativeImpl<*>?) {}
        override fun setOnCloseClicked(listener: (() -> Unit)?) {}
        override fun setOnTitleEdited(listener: ((String) -> Unit)?) {}
    }
    override fun createTabContainer(): TabContainerNativeImpl<*> = object : MediaCovNativeImpl("tabs"), TabContainerNativeImpl<Any> {
        private var sel = 0
        override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
        override fun removeChildNative(childImpl: NativeImpl<*>) {}
        override fun clearChildrenNative() {}
        override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) {}
        override fun removeTabNative(index: Int) {}
        override fun setTabTitleNative(index: Int, title: String) {}
        override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) { sel = index }
        override fun getSelectedTabIndex(): Int = sel
        override fun setOnTabSelected(listener: ((Int) -> Unit)?) {}
    }
    override fun createNavbar(): NavbarNativeImpl<*> = unsupported()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = object : MediaCovNativeImpl("bnav"), BottomNavigationBarNativeImpl<Any> {
        private var sel: String? = null
        override fun setItems(items: List<Triple<String, String, String?>>) {}
        override fun setSelectedItemId(itemId: String) { sel = itemId }
        override fun getSelectedItemId(): String? = sel
        override fun setOnItemSelected(listener: ((String) -> Unit)?) {}
    }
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
    override fun createDatabase(databaseName: String, filePath: String?, version: Int): DatabaseNativeImpl =
        InMemoryDatabaseNativeImpl(databaseName, filePath ?: "$databaseName.db", version)
}

private class TestCompositeWidget : Composite("test-comp", "genericui:test-comp") {
    val labelA = Label("A")
    val labelB = Label("B")
    init {
        addCompositeChild(labelA)
        addCompositeChild(labelB)
    }
    fun reorderBFirst() {
        insertCompositeChild(0, labelB)
    }
    fun detachA(): Boolean = removeCompositeChild(labelA)
    fun clearAll() = clearCompositeChildren()
}

private fun putInt32BE(dst: ByteArray, offset: Int, v: Int) {
    dst[offset] = ((v ushr 24) and 0xFF).toByte()
    dst[offset + 1] = ((v ushr 16) and 0xFF).toByte()
    dst[offset + 2] = ((v ushr 8) and 0xFF).toByte()
    dst[offset + 3] = (v and 0xFF).toByte()
}

private fun buildPngChunk(type: String, payload: ByteArray): ByteArray {
    val out = ByteArray(12 + payload.size)
    putInt32BE(out, 0, payload.size)
    for (i in 0 until 4) out[4 + i] = type[i].code.toByte()
    payload.copyInto(out, 8)
    return out
}

private fun buildMinimalPngWithChunks(
    width: Int,
    height: Int,
    bitDepth: Int,
    colorType: Int,
    interlace: Int,
    palette: ByteArray? = null,
    trns: ByteArray? = null,
    rawScanlines: ByteArray
): ByteArray {
    val sig = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    val ihdr = ByteArray(13)
    putInt32BE(ihdr, 0, width)
    putInt32BE(ihdr, 4, height)
    ihdr[8] = bitDepth.toByte()
    ihdr[9] = colorType.toByte()
    ihdr[12] = interlace.toByte()

    val phys = byteArrayOf(0, 0, 0x0E, 0xC4.toByte(), 0, 0, 0x0E, 0xC4.toByte(), 1)
    val actl = byteArrayOf(0, 0, 0, 2, 0, 0, 0, 0)

    // Uncompressed zlib deflate block wrapping rawScanlines
    val z = ByteArray(2 + 5 + rawScanlines.size + 4)
    z[0] = 0x78
    z[1] = 0x01
    z[2] = 0x01
    val len = rawScanlines.size
    val nlen = len.inv() and 0xFFFF
    z[3] = (len and 0xFF).toByte()
    z[4] = ((len ushr 8) and 0xFF).toByte()
    z[5] = (nlen and 0xFF).toByte()
    z[6] = ((nlen ushr 8) and 0xFF).toByte()
    rawScanlines.copyInto(z, 7)

    val parts = mutableListOf(sig, buildPngChunk("IHDR", ihdr), buildPngChunk("pHYs", phys), buildPngChunk("acTL", actl))
    if (palette != null) parts.add(buildPngChunk("PLTE", palette))
    if (trns != null) parts.add(buildPngChunk("tRNS", trns))
    parts.add(buildPngChunk("IDAT", z))
    parts.add(buildPngChunk("IEND", ByteArray(0)))

    val total = parts.sumOf { it.size }
    val all = ByteArray(total)
    var pos = 0
    for (p in parts) {
        p.copyInto(all, pos)
        pos += p.size
    }
    return all
}

@JestSuite
val imageCodecsDatabaseAndComponentsCoverageSuite: JestSuiteNode = jestSuite("ImageCodecsDatabaseAndComponentsCoverageTest") {

    var savedFactory: NativeFactory? = null

    beforeEach {
        savedFactory = GenericUI.activeFactory
        PointerDragManager.cancelActiveDrag()
        ImageLoader.clearCache()
        Application.current?.dispose()
        Window.clearShownWindowsForTests()
        GenericUI.activeFactory = null
    }

    afterEach {
        PointerDragManager.cancelActiveDrag()
        ImageLoader.activeNativeCodec = null
        ImageLoader.platformDecoderHook = null
        ImageLoader.platformEncoderHook = null
        LibPngCodec.nativeLibPngDecodeHook = null
        LibPngCodec.nativeLibPngEncodeHook = null
        LibJpegCodec.nativeLibJpegDecodeHook = null
        LibJpegCodec.nativeLibJpegEncodeHook = null
        LibWebpCodec.nativeLibWebpDecodeHook = null
        LibWebpCodec.nativeLibWebpEncodeHook = null
        ImageLoader.clearCache()
        Application.current?.dispose()
        Window.clearShownWindowsForTests()
        GenericUI.activeFactory = savedFactory
    }

    it("exercises ImageLoader caching, resizing, native codec hooks, animated fallback, and malformed/resource fallbacks") {
        val sample = ImageBuffer(4, 4, PixelFormat.RGBA_8888).apply {
            fill(RgbaColor(200, 100, 50, 1f))
        }
        val memUri = "memory://cov-sample"
        ImageLoader.registerMemoryBuffer(memUri, sample)
        expect(ImageLoader.resolveMemoryBuffer(memUri)).toBeDefined()

        // Resizing up & down with antialiasing = true and false
        val downAa = ImageLoader.resize(sample, 2, 2, antialiasing = true)
        expect(downAa.width).toEqual(2)
        val upAa = ImageLoader.resize(sample, 8, 8, antialiasing = true)
        expect(upAa.width).toEqual(8)
        val nearest = ImageLoader.resize(sample, 6, 6, antialiasing = false)
        expect(nearest.width).toEqual(6)

        // resolveTargetDimensions branches
        val d1 = ImageLoader.resolveTargetDimensions(100, 50, ImageDecodeOptions(targetWidth = 50, preserveAspectRatio = true))
        expect(d1).toEqual(50 to 25)
        val d2 = ImageLoader.resolveTargetDimensions(100, 50, ImageDecodeOptions(targetHeight = 25, preserveAspectRatio = true))
        expect(d2).toEqual(50 to 25)
        val d3 = ImageLoader.resolveTargetDimensions(100, 50, ImageDecodeOptions(targetWidth = 40, targetHeight = 40, preserveAspectRatio = false))
        expect(d3).toEqual(40 to 40)

        // getCachedInMemory + load + loadAsync (suspend & callback) + loadAnimated
        val cachedMem = ImageLoader.getCachedInMemory(ImageSource.fromUrl(memUri), ImageDecodeOptions(targetWidth = 2, targetHeight = 2))
        expect(cachedMem?.width).toEqual(2)

        val resLoaded = ImageLoader.load(Resources.LOADING_IMAGE, ImageDecodeOptions(targetWidth = 12, targetHeight = 12))
        expect(resLoaded.width).toEqual(12)
        val resAsync = ImageLoader.loadAsync(Resources.LOADING_IMAGE)
        expect(resAsync.width > 0).toBe(true)

        var cbBuf: ImageBuffer? = null
        ImageLoader.loadAsync(
            resId = Resources.LOADING_IMAGE,
            onLoaded = { cbBuf = it },
            onError = {}
        )
        // Memory-backed loadAsync callback fires synchronously
        var memCb: ImageBuffer? = null
        ImageLoader.loadAsync(
            source = ImageSource.fromUrl(memUri),
            onLoaded = { memCb = it },
            onError = {}
        )
        expect(memCb?.width).toEqual(4)

        val animated = ImageLoader.loadAnimated(ImageSource.fromUrl(memUri))
        expect(animated.frames.size).toEqual(1)

        // Custom ImageCodecNativeImpl hook & browser-managed async branch
        val fakeCodec = object : ImageCodecNativeImpl {
            override val codecBackendName: String = "fake"
            override var isDisposed: Boolean = false
            override val usesBrowserManagedImageLoading: Boolean = true
            override fun dispose() { isDisposed = true }
            override fun probeMetadata(source: ImageSource): ImageMetadata? =
                ImageMetadata(16, 16, ImageFormat.PNG)
            override fun decode(source: ImageSource, options: ImageDecodeOptions): ImageBuffer? = null
            override fun decodeAsync(
                source: ImageSource,
                options: ImageDecodeOptions,
                onLoaded: (ImageBuffer) -> Unit,
                onError: (Throwable) -> Unit
            ): Boolean {
                onLoaded(ImageBuffer(8, 8))
                return true
            }
            override fun decodeAnimated(source: ImageSource, options: ImageDecodeOptions): AnimatedImage? = null
            override fun encode(buffer: ImageBuffer, options: ImageEncodeOptions): ByteArray? = byteArrayOf(1, 2, 3)
        }
        ImageLoader.activeNativeCodec = fakeCodec
        expect(ImageLoader.probeMetadata(ImageSource.fromUrl("https://example.com/x.png")).width).toEqual(16)
        expect(ImageLoader.load(ImageSource.fromUrl("https://example.com/x.png")).width).toEqual(8)
        expect(ImageLoader.loadAsync(ImageSource.fromUrl("https://example.com/x.png")).width).toEqual(8)
        expect(ImageLoader.encode(sample).size).toEqual(3)
        ImageLoader.activeNativeCodec = null

        // Missing file / empty bytes fallback
        val fallback = ImageLoader.loadFromFile("nonexistent_image_path_12345.png", ImageDecodeOptions(targetWidth = 10, targetHeight = 10))
        expect(fallback.width).toEqual(10)
    }

    it("exercises LibPngCodec, LibJpegCodec, and LibWebpCodec metadata, sub-byte bit depths, malformed streams, and hooks") {
        // LibPngCodec: 1-bit & 4-bit indexed PNG with PLTE, tRNS, pHYs, acTL, plus malformed header
        val pal = byteArrayOf(255.toByte(), 0, 0, 0, 255.toByte(), 0)
        val trns = byteArrayOf(128.toByte(), 255.toByte())
        val png1Bit = buildMinimalPngWithChunks(
            width = 2,
            height = 1,
            bitDepth = 1,
            colorType = 3,
            interlace = 0,
            palette = pal,
            trns = trns,
            rawScanlines = byteArrayOf(0, 0x80.toByte())
        )
        val pngMeta = LibPngCodec.probePngMetadata(png1Bit)
        expect(pngMeta.hasAlpha).toBe(true)
        expect(pngMeta.isAnimated).toBe(true)
        val decPng = LibPngCodec.decode(png1Bit)
        expect(decPng.width).toEqual(2)
        expect(decPng.getPixel(0, 0).g).toEqual(255)
        expect(decPng.getPixel(1, 0).r).toEqual(255)

        // Malformed / truncated PNG falls back safely
        val badPng = LibPngCodec.decode(ByteArray(20) { 1 })
        expect(badPng.width).toEqual(1)

        // LibJpegCodec: malformed stream, APP0 cm/inch DPI metadata, round-trip encode/decode
        val badJpegMeta = LibJpegCodec.probeJpegMetadata(byteArrayOf(0, 1, 2))
        expect(badJpegMeta.width).toEqual(1)
        val badJpeg = LibJpegCodec.decode(byteArrayOf(0, 1, 2))
        expect(badJpeg.width).toEqual(1)

        val img = ImageBuffer(8, 8, PixelFormat.RGBA_8888).apply { fill(RgbaColor(120, 160, 200, 1f)) }
        val encodedJpeg = LibJpegCodec.encode(img, quality = 30)
        val probedJpeg = LibJpegCodec.probeJpegMetadata(encodedJpeg)
        expect(probedJpeg.width).toEqual(8)
        expect(probedJpeg.height).toEqual(8)
        val decodedJpeg = LibJpegCodec.decode(encodedJpeg)
        expect(decodedJpeg.width).toEqual(8)

        // LibWebpCodec: invalid RIFF, truncated chunk, lossy VP8 error, ALPH chunk error
        val badWebpMeta = LibWebpCodec.probeWebpMetadata(byteArrayOf(1, 2, 3, 4))
        expect(badWebpMeta.width).toEqual(1)
        var threwBadWebp = false
        try { LibWebpCodec.decode(byteArrayOf(1, 2, 3, 4)) } catch (_: IllegalArgumentException) { threwBadWebp = true }
        expect(threwBadWebp).toBe(true)

        val lossyWebp = byteArrayOf(
            'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
            22, 0, 0, 0,
            'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
            'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), ' '.code.toByte(),
            10, 0, 0, 0,
            0x00, 0, 0, 0x9D.toByte(), 0x01, 0x2A, 16, 0, 16, 0
        )
        val lossyMeta = LibWebpCodec.probeWebpMetadata(lossyWebp)
        expect(lossyMeta.width).toEqual(16)
        var threwLossy = false
        try { LibWebpCodec.decode(lossyWebp) } catch (_: UnsupportedOperationException) { threwLossy = true }
        expect(threwLossy).toBe(true)

        // ALPH chunk uncompressed decode
        val alphRaw = LibWebpCodec.decodeAlphaChunk(byteArrayOf(0x00, 10, 20, 30, 40), 2, 2)
        expect(alphRaw.size).toEqual(4)
        expect(alphRaw[0].toInt() and 0xFF).toEqual(10)
    }

    it("exercises DatabaseValue conversions/comparisons and Database async CRUD + stream operations") {
        // DatabaseValue across all types
        val vNull = DatabaseValue.Null
        val vStr = DatabaseValue.of("true")
        val vInt = DatabaseValue.of(42)
        val vLong = DatabaseValue.of(100L)
        val vFloat = DatabaseValue.of(2.5f)
        val vDouble = DatabaseValue.of(42.0)
        val vBool = DatabaseValue.of(true)
        val vBytes = DatabaseValue.of(byteArrayOf(1, 2, 3))
        val vBuf = DatabaseValue.of(KNodeBuffer.from("hi"))

        expect(vNull.isNull).toBe(true)
        expect(vStr.asBoolean()).toEqual(true)
        expect(DatabaseValue.of("no").asBoolean()).toEqual(false)
        expect(DatabaseValue.of("bad").asBoolean()).toBeNull()
        expect(vInt.asDouble()).toEqual(42.0)
        expect(vDouble.asInt()).toEqual(42)
        expect(vFloat.asFloat()).toEqual(2.5f)
        expect(vBool.asLong()).toEqual(1L)
        expect(vBytes.asBytes()?.size).toEqual(3)
        expect(vBuf.asString()).toEqual("hi")
        expect(vInt == vDouble).toBe(true)
        expect(vInt.compareTo(vLong) < 0).toBe(true)
        expect(vNull.compareTo(vInt) < 0).toBe(true)
        expect(vBytes.compareTo(DatabaseValue.of(byteArrayOf(1, 2, 4))) < 0).toBe(true)
        expect(DatabaseValue.fromAny(10.toShort()).asInt()).toEqual(10)
        expect(DatabaseValue.fromAny(5.toByte()).asInt()).toEqual(5)
        expect(vNull.toString()).toEqual("NULL")

        val factory = MediaCovFactory()
        GenericUI.initialize(factory)
        val db = Database(databaseName = "covdb", version = 1, factory = factory)
        db.setFilePath("custom_cov.db")
        expect(db.resolvedFilePath).toEqual("custom_cov.db")

        val schema = DatabaseTableSchema(
            tableName = "items",
            primaryKeyColumn = "id",
            columns = listOf(DatabaseColumnSpec("id", DatabaseColumnType.STRING, primaryKey = true))
        )
        expect(db.defineTable(schema)).toBe(true)
        expect(db.putRecord("items", DatabaseRecord("k1").withString("name", "Alpha"))).toBe(true)
        expect(db.putRecord(DatabaseRecord("k2").withInt("n", 7))).toBe(true)
        expect(db.getRecord("items", "k1")?.getString("name")).toEqual("Alpha")
        expect(db.getRecord("k2")?.getInt("n")).toEqual(7)
        expect(db.query("items", null).size).toEqual(1)
        expect(db.query(DatabaseQuery.from("items")).size).toEqual(1)
        expect(db.count("items")).toEqual(1L)
        expect(db.count(DatabaseQuery.from("items"))).toEqual(1L)

        expect(db.writeText("tkey", "hello")).toBe(true)
        expect(db.writeText("items", "tkey2", "world")).toBe(true)
        expect(db.writeBytes("bkey", byteArrayOf(9, 8))).toBe(true)
        expect(db.writeBytes("items", "bkey2", byteArrayOf(7, 6))).toBe(true)
        expect(db.readText("tkey")).toEqual("hello")
        expect(db.readText("items", "tkey2")).toEqual("world")
        expect(db.readBytes("bkey")?.size).toEqual(2)
        expect(db.readBytes("items", "bkey2")?.size).toEqual(2)
        expect(db.exists("tkey")).toBe(true)
        expect(db.exists("items", "tkey2")).toBe(true)
        expect(db.byteSize("bkey")).toEqual(2L)
        expect(db.byteSize("items", "bkey2")).toEqual(2L)
        expect(db.keys(prefix = "t")).toEqual(listOf("tkey"))
        expect(db.totalByteSize("items") >= 7L).toBe(true)
        expect(db.tables().contains("items")).toBe(true)

        val writable = db.openWritable("streamKey")
        expect(writable.write(KNodeBuffer.from("streamed"))).toBe(true)
        writable.end().await()
        expect(db.readText("streamKey")).toEqual("streamed")

        expect(db.delete("tkey")).toBe(true)
        expect(db.delete("items", "tkey2")).toBe(true)
        expect(db.deleteWhere("items", DatabaseFilter.eq("id", "k1")) >= 0).toBe(true)
        expect(db.clearTable("items") >= 0).toBe(true)
        expect(db.dropTable("items")).toBe(true)
        db.dispose()
        expect(db.isDisposed).toBe(true)
    }

    it("exercises ImageView, Button, StyledButton, StyledSlider, Composite, SplitPaneLayout, HybridColumnLayout, and HybridSplitNavigationLayout") {
        val factory = MediaCovFactory()
        GenericUI.initialize(factory)

        val win = Window("CompWin")

        // ImageView
        val resId = ResourceID(0x7e010002, ResourceType.DRAWABLE, "ic_test", "drawable/ic_test.svg")
        val imgView = ImageView(resId, alt = "AltText")
        val placeholderBuf = ImageBuffer(4, 4).apply { fill(RgbaColor(128, 128, 128, 255)) }
        imgView.setPlaceholder(placeholderBuf)
        imgView.setPlaceholder(Resources.LOADING_IMAGE)
        imgView.setPlaceholder("data:image/png;base64,AAAA")
        imgView.antialiasing = false
        imgView.objectFit = ObjectFit.COVER
        imgView.setMonocolorThemeRecolor(true, RgbaColor.WHITE)
        imgView.cssFilter = CssFilter(opacity = 0.8f)
        imgView.setImageBuffer(ImageBuffer(4, 4).apply { fill(RgbaColor.RED) })
        imgView.setAnimatedImage(AnimatedImage(4, 4, listOf(ImageFrame(0, ImageBuffer(4, 4), 100))))
        imgView.setAttribute("src", "memory://direct")
        imgView.setAttribute("placeholder", "memory://ph")
        var imgLoaded = 0
        imgView.onLoad = { imgLoaded++ }
        imgView.loadImage(ImageSource.fromBuffer(ImageBuffer(2, 2)))
        expect(imgLoaded).toEqual(1)

        // Button & StyledButton constructors and methods
        val btnImg = Image(Resources.LOADING_IMAGE)
        val b1 = Button(btnImg, "Go", BootstrapType.PRIMARY, BootstrapSize.SMALL)
        b1.setText(Resources.LOADING_IMAGE) // uses ResourceResolver.getString fallback
        b1.setIcon(Resources.LOADING_IMAGE)
        b1.setImage("data:image/svg+xml;utf8,<svg/>", tintToTheme = true)
        b1.setImage(null as Image?, tintToTheme = false)
        val b2 = Button(Resources.LOADING_IMAGE, "Tooltip", BootstrapType.SECONDARY)
        val sb1 = StyledButton(btnImg, "Styled", BootstrapType.LIGHT, outline = true)
        sb1.isHovered = true
        sb1.isFocused = true
        sb1.isActivePressed = true
        expect(sb1.resolveCurrentVisualSpec()).toBeDefined()
        sb1.isEnabled = false
        expect(sb1.resolveCurrentVisualSpec()).toBeDefined()
        val sb2 = StyledButton(Resources.LOADING_IMAGE, "SB Tip")

        // StyledSlider interactions (rail, knob, keyboard, min/max/step)
        val slider = StyledSlider(min = 0.0, max = 100.0, value = 25.0, step = 5.0)
        val scrubEvents = mutableListOf<Double>()
        val valEvents = mutableListOf<Double>()
        slider.onValueChanged { valEvents.add(it) }
        slider.onUserScrub { scrubEvents.add(it) }
        slider.min = 10.0
        slider.max = 90.0
        slider.step = 10.0
        slider.performDefaultAction()
        slider.beginKnobDrag()
        expect(slider.isScrubbing).toBe(true)
        slider.endKnobDrag()

        // Composite child reordering, removal, clearing, key dispatch
        val composite = TestCompositeWidget()
        val root = Container().apply {
            addChild(imgView)
            addChild(b1)
            addChild(b2)
            addChild(sb1)
            addChild(sb2)
            addChild(slider)
            addChild(composite)
        }
        win.setContent(root)
        win.show(factory)

        // Now dispatch slider pointer & key events while attached
        slider.onPointerDown?.invoke(PointerEvent(x = 100f, y = 10f))
        slider.onPointerMove?.invoke(PointerEvent(x = 140f, y = 10f))
        slider.onPointerUp?.invoke(PointerEvent(x = 140f, y = 10f))
        slider.triggerKeyDown(KeyEvent(key = "ArrowRight", code = "ArrowRight"))
        slider.triggerKeyDown(KeyEvent(key = "End", code = "End"))
        slider.triggerKeyDown(KeyEvent(key = "Home", code = "Home"))
        expect(valEvents.isNotEmpty()).toBe(true)
        expect(scrubEvents.isNotEmpty()).toBe(true)

        composite.reorderBFirst()
        composite.isVisible = false
        composite.isVisible = true
        composite.isEnabled = false
        composite.isEnabled = true
        composite.triggerKeyDown(KeyEvent(key = "Enter", code = "Enter"))
        composite.triggerKeyUp(KeyEvent(key = "Enter", code = "Enter"))
        expect(composite.detachA()).toBe(true)
        composite.clearAll()

        // SplitPaneLayout
        val splitLayout = SplitPaneLayout(Orientation.HORIZONTAL, 0.35f)
        splitLayout.setFirstPane(Label("P1"))
        expect(splitLayout.firstPane).toBeDefined()
        splitLayout.setSecondPane(Label("P2"))
        splitLayout.orientation = Orientation.VERTICAL
        splitLayout.dividerPosition = 0.6f
        splitLayout.clearPanes()

        // HybridColumnLayout
        val hybridCol = HybridColumnLayout(
            foldMode = HybridFoldMode.PIN_FIRST_COLUMN_TOP,
            tabPlacement = HybridTabPlacement.ADAPTIVE_TOP_IN_COLUMNS_BOTTOM_IN_SINGLE,
            breakpointSpec = HybridBreakpointSpec.DEFAULT,
            fullscreenPolicy = HybridFullscreenPolicy.MANUAL_ONLY
        )
        hybridCol.addColumn(HybridColumnSpec("left", "Left"), Label("L"))
        hybridCol.addColumn("right", "Right", component = Label("R"))
        hybridCol.updateViewport(500, 800)
        expect(hybridCol.inColumnMode).toBe(false)
        expect(hybridCol.selectTab("right")).toBe(true)
        hybridCol.forcedLayoutMode = HybridLayoutMode.COLUMNS
        expect(hybridCol.inColumnMode).toBe(true)
        hybridCol.isFullscreen = true
        expect(hybridCol.isFullscreen).toBe(true)
        hybridCol.isFullscreen = false

        // HybridSplitNavigationLayout
        val splitNav = HybridSplitNavigationLayout(inColumnMode = false)
        splitNav.setHeaderComponent(Label("Hdr"))
        splitNav.addSection("home", "Home", content = Label("HomeBody"))
        splitNav.addSection("settings", "Settings", content = Label("SettingsBody"))
        splitNav.addButtonSection(ButtonTab("Act", "act"))
        val sheet = CssStyleSheet.parse(".gui-hybrid-split-navigation { opacity: 1; }")
        splitNav.host.applyStyleSheet(sheet, 1024)
        splitNav.inColumnMode = true
        expect(splitNav.selectSection("settings")).toBe(true)
        expect(splitNav.removeSection("home")).toBe(true)

        win.close()
    }
}
