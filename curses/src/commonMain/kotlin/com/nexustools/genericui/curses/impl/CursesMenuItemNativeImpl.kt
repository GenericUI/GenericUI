package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.shell.CheckMenuItem
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.shell.RadioMenuItem
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.shell.MenuItemNativeImpl

/**
 * Pure-text [MenuItemNativeImpl] supporting `[✓]` / `(•)` indicators, right-aligned shortcut labels,
 * and keyboard/mouse activation.
 */
internal class CursesMenuItemNativeImpl(
    val component: MenuItem = MenuItem(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:menuitem", "dropdown-item"),
    componentClassPrefix = "dropdown-item",
    onTriggerRelayout = onTriggerRelayout
), MenuItemNativeImpl<CursesWidgetHandle> {

    var isCheckable: Boolean = component is CheckMenuItem
    var isRadio: Boolean = component is RadioMenuItem

    constructor(checkable: Boolean, radio: Boolean, onTriggerRelayout: () -> Unit = {}) : this(
        MenuItem(),
        onTriggerRelayout
    ) {
        isCheckable = checkable
        isRadio = radio
    }

    private var labelState: String = component.getLabel()
    private var iconState: String? = component.getIcon()
    private var shortcutState: KeyShortcut? = component.getShortcut()
    private var checkedState: Boolean = component.isChecked()

    init {
        syncAttributeSnapshot()
        nativeWidget.isFocusable = true
        nativeWidget.onMeasurePreferredSize = { availCols, _ ->
            val scLen = shortcutState?.toString()?.length ?: 0
            val prefW = labelState.length + 4 + (if (scLen > 0) scLen + 2 else 0)
            Size(prefW.coerceIn(1, availCols.coerceAtLeast(1)), 1)
        }
        nativeWidget.onPaint = { buffer, x, y, w, _, focused ->
            paintMenuItem(buffer, x, y, w, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            if (nativeWidget.isEnabled && (ev.key == "Enter" || ev.key == " ")) {
                activateItem()
                true
            } else {
                false
            }
        }
        nativeWidget.onMouseEvent = { ev, _, _ ->
            if (nativeWidget.isEnabled && ev.action == CursesInputEvent.MouseAction.PRESS) {
                activateItem()
                true
            } else {
                false
            }
        }
    }

    private fun activateItem() {
        if (isCheckable) {
            setChecked(!checkedState)
        } else if (isRadio) {
            setChecked(true)
        }
        nativeWidget.onClick?.invoke()
    }

    private fun syncAttributeSnapshot() {
        nativeWidget.textContent = labelState
        nativeWidget.attributes["label"] = labelState
        nativeWidget.attributes["shortcut"] = shortcutState?.toString().orEmpty()
        nativeWidget.attributes["checked"] = checkedState.toString()
    }

    private fun paintMenuItem(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, focused: Boolean) {
        if (w <= 0) return
        val bg = if (focused && nativeWidget.isEnabled) CURSES_SELECTED_BG else CURSES_PANEL_BG
        val fg = resolveWidgetForeground(nativeWidget, CURSES_DEFAULT_FG)
        buffer.fillRect(x, y, w, 1, " ", fg, bg)

        val prefix = when {
            isRadio -> if (checkedState) "(\u2022) " else "( ) "
            isCheckable -> if (checkedState) "[\u2713] " else "[ ] "
            else -> "  "
        }
        val shortcutText = shortcutState?.toString().orEmpty()
        val rightWidth = if (shortcutText.isNotEmpty() && w > shortcutText.length + 4) shortcutText.length + 1 else 0
        val leftMax = (w - prefix.length - rightWidth).coerceAtLeast(0)
        val renderedLeft = prefix + truncateTextToWidth(labelState, leftMax)

        buffer.drawText(x, y, renderedLeft, maxWidth = w, fg = fg, bg = bg, bold = focused)
        if (rightWidth > 0) {
            buffer.drawText(
                x = x + w - shortcutText.length - 1,
                y = y,
                text = shortcutText,
                maxWidth = shortcutText.length,
                fg = CURSES_MUTED_FG,
                bg = bg
            )
        }
    }

    override fun setLabel(label: String) {
        labelState = label
        syncAttributeSnapshot()
        nativeWidget.invalidate()
    }

    override fun getLabel(): String = labelState

    override fun setIcon(icon: String?) {
        iconState = icon
    }

    override fun getIcon(): String? = iconState

    override fun setShortcut(shortcut: KeyShortcut?) {
        shortcutState = shortcut
        syncAttributeSnapshot()
        nativeWidget.invalidate()
    }

    override fun getShortcut(): KeyShortcut? = shortcutState

    override fun setChecked(checked: Boolean) {
        checkedState = checked
        syncAttributeSnapshot()
        nativeWidget.invalidate()
    }

    override fun isChecked(): Boolean = checkedState
}
