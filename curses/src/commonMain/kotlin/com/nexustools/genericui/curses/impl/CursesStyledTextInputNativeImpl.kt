package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.form.styled.StyledTextField
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.event.InputFocusManager
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.form.StyledTextInputNativeImpl
import com.nexustools.genericui.style.css.StyledVisualSpec

/**
 * Pure-text Curses [StyledTextInputNativeImpl] supporting `:hover` / `:focus` / `:active` / `:disabled`
 * [StyledVisualSpec] colors alongside full keyboard text editing.
 */
internal class CursesStyledTextInputNativeImpl(
    val component: StyledTextField = StyledTextField(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle(component.htmlTag, component.componentClassPrefix),
    componentClassPrefix = component.componentClassPrefix,
    onTriggerRelayout = onTriggerRelayout
), StyledTextInputNativeImpl<CursesWidgetHandle> {

    constructor(multiline: Boolean, classPrefix: String, onTriggerRelayout: () -> Unit = {}) : this(
        StyledTextField(multilineMode = multiline, styledClassPrefix = classPrefix),
        onTriggerRelayout
    )

    private var valueState: String = component.value
    private var placeholderState: String = component.placeholder
    private var labelState: String? = component.label
    private var readOnlyState: Boolean = component.isReadOnly
    private var passwordModeState: Boolean = false
    private var multilineState: Boolean = component.htmlTag == "textarea"
    private var cursorIndex: Int = valueState.length
    private var onValueChangedListener: ((String) -> Unit)? = null
    private var onSubmitListener: ((String) -> Unit)? = null

    private var baseVisuals: StyledVisualSpec = StyledVisualSpec()
    private var hoverVisuals: StyledVisualSpec? = null
    private var focusVisuals: StyledVisualSpec? = null
    private var activeVisuals: StyledVisualSpec? = null
    private var disabledVisuals: StyledVisualSpec? = null

    init {
        nativeWidget.isFocusable = true
        nativeWidget.isEditableTextInput = !readOnlyState
        nativeWidget.onFocusChanged = { focused ->
            InputFocusManager.setEditableInputFocused(
                focused && !readOnlyState && nativeWidget.isEnabled,
                this
            )
        }
        nativeWidget.textContent = valueState
        nativeWidget.attributes["value"] = valueState
        nativeWidget.onMeasurePreferredSize = { availCols, _ ->
            Size(maxOf(16, placeholderState.length + 2).coerceAtMost(availCols.coerceAtLeast(1)), if (multilineState) 4 else 1)
        }
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            paintStyledInput(buffer, x, y, w, h, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            if (!nativeWidget.isEnabled) {
                false
            } else when (ev.key) {
                "ArrowLeft", "Left" -> {
                    cursorIndex = (cursorIndex - 1).coerceAtLeast(0)
                    nativeWidget.invalidate()
                    true
                }
                "ArrowRight", "Right" -> {
                    cursorIndex = (cursorIndex + 1).coerceAtMost(valueState.length)
                    nativeWidget.invalidate()
                    true
                }
                "Home" -> {
                    cursorIndex = 0
                    nativeWidget.invalidate()
                    true
                }
                "End" -> {
                    cursorIndex = valueState.length
                    nativeWidget.invalidate()
                    true
                }
                "Backspace" -> {
                    if (!readOnlyState && cursorIndex > 0 && valueState.isNotEmpty()) {
                        valueState = valueState.removeRange(cursorIndex - 1, cursorIndex)
                        cursorIndex--
                        nativeWidget.textContent = valueState
                        nativeWidget.attributes["value"] = valueState
                        onValueChangedListener?.invoke(valueState)
                        nativeWidget.invalidate()
                    }
                    true
                }
                "Delete" -> {
                    if (!readOnlyState && cursorIndex < valueState.length) {
                        valueState = valueState.removeRange(cursorIndex, cursorIndex + 1)
                        nativeWidget.textContent = valueState
                        nativeWidget.attributes["value"] = valueState
                        onValueChangedListener?.invoke(valueState)
                        nativeWidget.invalidate()
                    }
                    true
                }
                "Enter" -> {
                    if (multilineState && !readOnlyState) {
                        valueState = valueState.substring(0, cursorIndex) + "\n" + valueState.substring(cursorIndex)
                        cursorIndex++
                        nativeWidget.textContent = valueState
                        nativeWidget.attributes["value"] = valueState
                        onValueChangedListener?.invoke(valueState)
                        nativeWidget.invalidate()
                    } else {
                        onSubmitListener?.invoke(valueState)
                    }
                    true
                }
                else -> {
                    val inserted = ev.char.ifEmpty { if (ev.key.length == 1) ev.key else "" }
                    if (!readOnlyState && !ev.ctrl && !ev.alt && !ev.meta && inserted.isNotEmpty()) {
                        valueState = valueState.substring(0, cursorIndex) + inserted + valueState.substring(cursorIndex)
                        cursorIndex += inserted.length
                        nativeWidget.textContent = valueState
                        nativeWidget.attributes["value"] = valueState
                        onValueChangedListener?.invoke(valueState)
                        nativeWidget.invalidate()
                        true
                    } else {
                        false
                    }
                }
            }
        }
    }

    private fun paintStyledInput(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, h: Int, focused: Boolean) {
        if (w <= 0 || h <= 0) return
        val visuals = resolveCurrentVisuals()
        val fg = visuals.textColor?.toCursesColor() ?: resolveWidgetForeground(nativeWidget, CURSES_DEFAULT_FG)
        val bg = visuals.backgroundColor?.toCursesColor() ?: if (focused) CURSES_PANEL_BG else CURSES_DEFAULT_BG
        val displayed = if (passwordModeState) "*".repeat(valueState.length) else valueState

        if (h >= 3 && w >= 4) {
            paintStyledVisualsBox(buffer, x, y, w, h, visuals, focused = focused, title = labelState)
            val txt = if (displayed.isEmpty()) placeholderState else displayed
            val textFg = if (displayed.isEmpty()) CURSES_MUTED_FG else fg
            buffer.drawText(x + 1, y + 1, truncateTextToWidth(txt, w - 2), w - 2, fg = textFg, bg = bg)
        } else {
            val innerW = (w - 2).coerceAtLeast(1)
            buffer.fillRect(x, y, w, 1, " ", fg, bg)
            buffer.setCell(x, y, "[", fg = if (focused) CURSES_FOCUS_FG else CURSES_MUTED_FG, bg = bg)
            buffer.setCell(x + w - 1, y, "]", fg = if (focused) CURSES_FOCUS_FG else CURSES_MUTED_FG, bg = bg)
            val txt = if (displayed.isEmpty()) placeholderState else displayed
            val textFg = if (displayed.isEmpty()) CURSES_MUTED_FG else fg
            buffer.drawText(x + 1, y, truncateTextToWidth(txt, innerW), innerW, fg = textFg, bg = bg)
        }
    }

    override fun setValue(value: String) {
        if (valueState != value) {
            valueState = value
            cursorIndex = value.length
            nativeWidget.textContent = value
            nativeWidget.attributes["value"] = value
            nativeWidget.invalidate()
        }
    }

    override fun getValue(): String = valueState

    override fun setPlaceholder(placeholder: String) {
        placeholderState = placeholder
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

    override fun setBaseVisuals(visuals: StyledVisualSpec) {
        baseVisuals = visuals
        nativeWidget.invalidate()
    }

    override fun getBaseVisuals(): StyledVisualSpec = baseVisuals

    override fun setHoverVisuals(visuals: StyledVisualSpec?) {
        hoverVisuals = visuals
    }

    override fun getHoverVisuals(): StyledVisualSpec? = hoverVisuals

    override fun setFocusVisuals(visuals: StyledVisualSpec?) {
        focusVisuals = visuals
    }

    override fun getFocusVisuals(): StyledVisualSpec? = focusVisuals

    override fun setActiveVisuals(visuals: StyledVisualSpec?) {
        activeVisuals = visuals
    }

    override fun getActiveVisuals(): StyledVisualSpec? = activeVisuals

    override fun setDisabledVisuals(visuals: StyledVisualSpec?) {
        disabledVisuals = visuals
    }

    override fun getDisabledVisuals(): StyledVisualSpec? = disabledVisuals
}
