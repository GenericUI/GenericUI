package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.document.BookContainer
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.enums.document.PrintPageOrientation
import com.nexustools.genericui.enums.document.PrintPageSize
import com.nexustools.genericui.nativeimpl.document.BookContainerNativeImpl
import com.nexustools.genericui.style.css.PrecompiledStyleSheet

/**
 * Pure-text Curses [BookContainerNativeImpl] rendering printable page previews with page headers.
 */
internal class CursesBookContainerNativeImpl(
    val component: BookContainer = BookContainer(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:book-container", "book-container"),
    componentClassPrefix = "book-container",
    onTriggerRelayout = onTriggerRelayout
), BookContainerNativeImpl<CursesWidgetHandle> {

    private var pageSizeState: PrintPageSize = component.pageSize
    private var orientationState: PrintPageOrientation = component.orientation
    private var marginMmState: Float = component.marginMm
    private var documentTitleState: String = component.documentTitle
    private val styleSheets = mutableListOf<PrecompiledStyleSheet>()

    var lastPrintedDocumentTitle: String? = null
        private set

    init {
        nativeWidget.isFocusable = true
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            if (w >= 4 && h >= 3) {
                val header = "$documentTitleState (${pageSizeState.name} ${orientationState.name})"
                buffer.drawBox(x, y, w, h, title = header, fg = CURSES_ACCENT_FG, bg = CURSES_DEFAULT_BG, doubleLine = false, focused = focused)
            }
        }
    }

    override fun setPageSize(pageSize: PrintPageSize, orientation: PrintPageOrientation, marginMm: Float) {
        pageSizeState = pageSize
        orientationState = orientation
        marginMmState = marginMm
        nativeWidget.invalidate()
    }

    override fun setDocumentTitle(title: String) {
        documentTitleState = title
        nativeWidget.invalidate()
    }

    override fun addStyleSheet(styleSheet: PrecompiledStyleSheet) {
        if (styleSheet !in styleSheets) styleSheets.add(styleSheet)
    }

    override fun removeStyleSheet(styleSheet: PrecompiledStyleSheet) {
        styleSheets.remove(styleSheet)
    }

    override fun clearStyleSheets() {
        styleSheets.clear()
    }

    override fun printBook(
        documentTitle: String,
        pageSize: PrintPageSize,
        orientation: PrintPageOrientation,
        marginMm: Float
    ): Boolean {
        lastPrintedDocumentTitle = documentTitle
        return true
    }
}
