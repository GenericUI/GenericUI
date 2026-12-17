package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.enums.dialog.DialogPresentationStyle
import com.nexustools.genericui.nativeimpl.dialog.DialogWindowNativeImpl
import com.nexustools.genericui.nativeimpl.shell.WindowNativeImpl

/**
 * Pure-text modal or modeless [DialogWindowNativeImpl] rendered with a double-line `╔═ Title ═╗` frame.
 */
internal class CursesDialogWindowNativeImpl(
    val component: DialogWindow = DialogWindow(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:dialogwindow", "dialog"),
    componentClassPrefix = "dialog",
    onTriggerRelayout = onTriggerRelayout
), DialogWindowNativeImpl<CursesWidgetHandle> {

    private var titleState: String = component.title
    private var presentationStyleState: DialogPresentationStyle = DialogPresentationStyle.MODAL_CENTERED
    private var modalState: Boolean = true
    private var fullscreenState: Boolean = false
    private var showing: Boolean = false
    private var onClosedListener: (() -> Unit)? = null

    init {
        nativeWidget.titleText = titleState
        nativeWidget.isFocusable = true
        nativeWidget.isVisible = false
        nativeWidget.zIndex = 100
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            paintDialog(buffer, x, y, w, h, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            if (ev.key == "Escape") {
                closeDialog()
                true
            } else {
                false
            }
        }
    }

    private fun paintDialog(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, h: Int, focused: Boolean) {
        if (!showing || w < 6 || h < 3) return
        buffer.fillRect(x, y, w, h, " ", CURSES_DEFAULT_FG, CURSES_PANEL_BG)
        buffer.drawBox(
            x = x,
            y = y,
            w = w,
            h = h,
            title = titleState,
            fg = CURSES_FOCUS_FG,
            bg = CURSES_PANEL_BG,
            doubleLine = true,
            focused = focused || true
        )
    }

    override fun setTitle(title: String) {
        titleState = title
        nativeWidget.titleText = title
        nativeWidget.invalidate()
    }

    override fun getTitle(): String = titleState

    override fun setPresentationStyle(style: DialogPresentationStyle) {
        presentationStyleState = style
    }

    override fun getPresentationStyle(): DialogPresentationStyle = presentationStyleState

    override fun setModal(modal: Boolean) {
        modalState = modal
    }

    override fun setFullscreen(fullscreen: Boolean) {
        fullscreenState = fullscreen
        requestRelayoutIfNeeded()
    }

    override fun setBounds(x: Int, y: Int, width: Int, height: Int) {
        nativeWidget.cellX = x
        nativeWidget.cellY = y
        nativeWidget.cellW = width
        nativeWidget.cellH = height
        nativeWidget.explicitWidthPx = width * 8
        nativeWidget.explicitHeightPx = height * 16
        requestRelayoutIfNeeded()
    }

    override fun showDialog(ownerWindow: WindowNativeImpl<*>?) {
        showing = true
        nativeWidget.isVisible = true
        if (nativeWidget.cellW <= 0 || nativeWidget.cellH <= 0) {
            val ownerHandle = ownerWindow?.nativeWidget as? CursesWidgetHandle
            val ow = ownerHandle?.cellW?.takeIf { it > 0 } ?: 80
            val oh = ownerHandle?.cellH?.takeIf { it > 0 } ?: 24
            val dw = (ow * 2 / 3).coerceIn(24, ow)
            val dh = (oh * 2 / 3).coerceIn(8, oh)
            nativeWidget.cellX = (ownerHandle?.cellX ?: 0) + (ow - dw) / 2
            nativeWidget.cellY = (ownerHandle?.cellY ?: 0) + (oh - dh) / 2
            nativeWidget.cellW = dw
            nativeWidget.cellH = dh
        }
        requestRelayoutIfNeeded()
    }

    override fun closeDialog() {
        if (!showing) return
        showing = false
        nativeWidget.isVisible = false
        onClosedListener?.invoke()
        requestRelayoutIfNeeded()
    }

    override fun setOnDialogClosed(listener: (() -> Unit)?) {
        onClosedListener = listener
    }
}
