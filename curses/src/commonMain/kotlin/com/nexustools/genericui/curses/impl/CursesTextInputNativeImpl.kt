package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.event.InputFocusManager
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.form.TextInputNativeImpl

/**
 * Pure-text Curses [TextInputNativeImpl] supporting single-line and multiline editing, cursor movement
 * (`Left`/`Right`/`Home`/`End`), `Backspace`/`Delete`, `Enter` submit/newline, password masking,
 * paste events, and placeholder rendering.
 */
internal open class CursesTextInputNativeImpl(
    val component: TextField = TextField(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle(component.htmlTag, component.componentClassPrefix),
    componentClassPrefix = component.componentClassPrefix,
    onTriggerRelayout = onTriggerRelayout
), TextInputNativeImpl<CursesWidgetHandle> {

    constructor(multiline: Boolean, onTriggerRelayout: () -> Unit = {}) : this(
        TextField(multilineMode = multiline),
        onTriggerRelayout
    )

    protected var valueState: String = component.value
    protected var placeholderState: String = component.placeholder
    protected var labelState: String? = component.label
    protected var readOnlyState: Boolean = component.isReadOnly
    protected var passwordModeState: Boolean = false
    protected var multilineState: Boolean = component.htmlTag == "textarea"
    protected var cursorIndex: Int = valueState.length
    protected var scrollOffsetX: Int = 0
    protected var onValueChangedListener: ((String) -> Unit)? = null
    protected var onSubmitListener: ((String) -> Unit)? = null

    init {
        nativeWidget.isFocusable = true
        nativeWidget.isEditableTextInput = !readOnlyState
        nativeWidget.onFocusChanged = { focused ->
            InputFocusManager.setEditableInputFocused(
                focused && !readOnlyState && nativeWidget.isEnabled,
                this
            )
        }
        syncAttributes()
        nativeWidget.onMeasurePreferredSize = { availCols, _ ->
            val minW = maxOf(16, (labelState?.length ?: 0) + 4, placeholderState.length + 2)
            Size(minW.coerceAtMost(availCols.coerceAtLeast(1)), if (multilineState) 4 else 1)
        }
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            paintTextInput(buffer, x, y, w, h, focused)
        }
        nativeWidget.onKeyEvent = { ev -> handleTextKeyEvent(ev) }
        nativeWidget.onPasteEvent = { paste ->
            if (nativeWidget.isEnabled && !readOnlyState && paste.text.isNotEmpty()) {
                val clean = if (multilineState) paste.text else paste.text.replace("\r", "").replace("\n", " ")
                val updated = valueState.substring(0, cursorIndex) + clean + valueState.substring(cursorIndex)
                cursorIndex += clean.length
                applyEditedValue(updated)
                true
            } else {
                false
            }
        }
        nativeWidget.onMouseEvent = { ev, localX, _ ->
            if (nativeWidget.isEnabled && ev.action == CursesInputEvent.MouseAction.PRESS) {
                val relX = (localX - 1).coerceAtLeast(0)
                cursorIndex = (scrollOffsetX + relX).coerceIn(0, valueState.length)
                nativeWidget.invalidate()
                true
            } else {
                false
            }
        }
    }

    private fun syncAttributes() {
        nativeWidget.textContent = valueState
        nativeWidget.attributes["value"] = valueState
        nativeWidget.attributes["placeholder"] = placeholderState
        nativeWidget.attributes["cursor"] = cursorIndex.toString()
    }

    protected fun handleTextKeyEvent(ev: CursesInputEvent.Key): Boolean {
        if (!nativeWidget.isEnabled) return false
        when (ev.key) {
            "ArrowLeft", "Left" -> {
                cursorIndex = (cursorIndex - 1).coerceAtLeast(0)
                nativeWidget.invalidate()
                return true
            }
            "ArrowRight", "Right" -> {
                cursorIndex = (cursorIndex + 1).coerceAtMost(valueState.length)
                nativeWidget.invalidate()
                return true
            }
            "Home" -> {
                cursorIndex = 0
                nativeWidget.invalidate()
                return true
            }
            "End" -> {
                cursorIndex = valueState.length
                nativeWidget.invalidate()
                return true
            }
            "Backspace" -> {
                if (!readOnlyState && cursorIndex > 0 && valueState.isNotEmpty()) {
                    val updated = valueState.removeRange(cursorIndex - 1, cursorIndex)
                    cursorIndex--
                    applyEditedValue(updated)
                }
                return true
            }
            "Delete" -> {
                if (!readOnlyState && cursorIndex < valueState.length) {
                    val updated = valueState.removeRange(cursorIndex, cursorIndex + 1)
                    applyEditedValue(updated)
                }
                return true
            }
            "Enter" -> {
                if (multilineState && !readOnlyState) {
                    val updated = valueState.substring(0, cursorIndex) + "\n" + valueState.substring(cursorIndex)
                    cursorIndex++
                    applyEditedValue(updated)
                } else {
                    onSubmitListener?.invoke(valueState)
                }
                return true
            }
            else -> {
                val inserted = ev.char.ifEmpty { if (ev.key.length == 1) ev.key else "" }
                if (!readOnlyState && !ev.ctrl && !ev.alt && !ev.meta && inserted.isNotEmpty()) {
                    val updated = valueState.substring(0, cursorIndex) + inserted + valueState.substring(cursorIndex)
                    cursorIndex += inserted.length
                    applyEditedValue(updated)
                    return true
                }
            }
        }
        return false
    }

    private fun applyEditedValue(updated: String) {
        valueState = updated
        syncAttributes()
        onValueChangedListener?.invoke(updated)
        nativeWidget.invalidate()
    }

    protected open fun paintTextInput(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, h: Int, focused: Boolean) {
        if (w <= 0 || h <= 0) return
        val fg = resolveWidgetForeground(nativeWidget, CURSES_DEFAULT_FG)
        val bg = if (focused) CURSES_PANEL_BG else CURSES_DEFAULT_BG
        val displayedRaw = if (passwordModeState) "*".repeat(valueState.length) else valueState

        if (multilineState && h >= 3 && w >= 4) {
            buffer.drawBox(x, y, w, h, title = labelState, fg = if (focused) CURSES_FOCUS_FG else CURSES_ACCENT_FG, bg = bg, doubleLine = false, focused = focused)
            val innerW = w - 2
            val innerH = h - 2
            val lines = if (displayedRaw.isEmpty()) listOf(placeholderState) else displayedRaw.split('\n')
            val textFg = if (displayedRaw.isEmpty()) CURSES_MUTED_FG else fg
            for (row in 0 until minOf(lines.size, innerH)) {
                buffer.drawText(x + 1, y + 1 + row, truncateTextToWidth(lines[row], innerW), innerW, fg = textFg, bg = bg)
            }
            return
        }

        val innerW = (w - 2).coerceAtLeast(1)
        buffer.fillRect(x, y, w, 1, " ", fg, bg)
        buffer.setCell(x, y, "[", fg = if (focused) CURSES_FOCUS_FG else CURSES_MUTED_FG, bg = bg)
        buffer.setCell(x + w - 1, y, "]", fg = if (focused) CURSES_FOCUS_FG else CURSES_MUTED_FG, bg = bg)

        if (displayedRaw.isEmpty()) {
            val ph = truncateTextToWidth(placeholderState, innerW)
            buffer.drawText(x + 1, y, ph, innerW, fg = CURSES_MUTED_FG, bg = bg)
            if (focused) {
                buffer.setCell(x + 1, y, ph.firstOrNull()?.toString() ?: " ", fg = CURSES_DEFAULT_BG, bg = CURSES_FOCUS_FG, inverse = true)
            }
        } else {
            val clampedCursor = cursorIndex.coerceIn(0, displayedRaw.length)
            if (clampedCursor < scrollOffsetX) {
                scrollOffsetX = clampedCursor
            } else if (clampedCursor >= scrollOffsetX + innerW) {
                scrollOffsetX = (clampedCursor - innerW + 1).coerceAtLeast(0)
            }
            val slice = displayedRaw.drop(scrollOffsetX).take(innerW)
            buffer.drawText(x + 1, y, slice, innerW, fg = fg, bg = bg)
            if (focused) {
                val cursorScreenX = x + 1 + (clampedCursor - scrollOffsetX).coerceIn(0, innerW - 1)
                val cursorChar = displayedRaw.getOrNull(clampedCursor)?.toString() ?: " "
                buffer.setCell(cursorScreenX, y, cursorChar, fg = CURSES_DEFAULT_BG, bg = CURSES_FOCUS_FG, inverse = true)
            }
        }
    }

    override fun setValue(value: String) {
        if (valueState != value) {
            valueState = value
            cursorIndex = value.length
            syncAttributes()
            nativeWidget.invalidate()
        }
    }

    override fun getValue(): String = valueState

    override fun setPlaceholder(placeholder: String) {
        placeholderState = placeholder
        syncAttributes()
        nativeWidget.invalidate()
    }

    override fun getPlaceholder(): String = placeholderState

    override fun setLabel(label: String?) {
        labelState = label
        nativeWidget.invalidate()
    }

    override fun getLabel(): String? = labelState

    override fun setReadOnly(readOnly: Boolean) {
        readOnlyState = readOnly
        nativeWidget.isEditableTextInput = !readOnly
        InputFocusManager.setEditableInputFocused(
            isFocusedState() && !readOnly && nativeWidget.isEnabled,
            this
        )
    }

    override fun setFocusedState(focused: Boolean) {
        super<CursesBaseNativeImpl>.setFocusedState(focused)
        InputFocusManager.setEditableInputFocused(
            isFocusedState() && !readOnlyState && nativeWidget.isEnabled,
            this
        )
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        InputFocusManager.setEditableInputFocused(
            isFocusedState() && !readOnlyState && enabled,
            this
        )
    }

    override fun dispose() {
        InputFocusManager.setEditableInputFocused(false, this)
        nativeWidget.onFocusChanged = null
        super.dispose()
    }

    override fun setPasswordMode(password: Boolean) {
        passwordModeState = password
        nativeWidget.invalidate()
    }

    override fun setMultiline(multiline: Boolean) {
        multilineState = multiline
        requestRelayoutIfNeeded()
    }

    override fun setOnValueChanged(listener: ((String) -> Unit)?) {
        onValueChangedListener = listener
    }

    override fun setOnSubmit(listener: ((String) -> Unit)?) {
        onSubmitListener = listener
    }
}
