package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.form.CheckBox
import com.nexustools.genericui.component.form.RadioButton
import com.nexustools.genericui.component.form.Switch
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.form.CheckboxNativeImpl

/**
 * Pure-text Curses [CheckboxNativeImpl] supporting checkbox (`[x] ` / `[ ] `), radio (`(•) ` / `( ) `),
 * and toggle switch (`[ON ] ` / `[OFF] `) modes with `Space`/`Enter`/mouse toggle.
 */
internal class CursesCheckboxNativeImpl(
    val component: CheckBox = CheckBox(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle(
        tag = when (component) {
            is Switch -> "switch"
            is RadioButton -> "radio"
            else -> "checkbox"
        },
        classPrefix = "form-check-input"
    ),
    componentClassPrefix = "form-check-input",
    onTriggerRelayout = onTriggerRelayout
), CheckboxNativeImpl<CursesWidgetHandle> {

    var switchStyle: Boolean = component is Switch
    var radioStyle: Boolean = component is RadioButton

    constructor(switchStyle: Boolean, radioStyle: Boolean, onTriggerRelayout: () -> Unit = {}) : this(
        when {
            switchStyle -> Switch()
            radioStyle -> RadioButton(optionValue = "")
            else -> CheckBox()
        },
        onTriggerRelayout
    ) {
        this.switchStyle = switchStyle
        this.radioStyle = radioStyle
    }

    private var labelState: String = component.label
    private var checkedState: Boolean = component.isChecked
    private var onCheckedChangedListener: ((Boolean) -> Unit)? = null

    init {
        nativeWidget.isFocusable = true
        nativeWidget.textContent = labelState
        nativeWidget.attributes["checked"] = checkedState.toString()
        nativeWidget.onMeasurePreferredSize = { availCols, _ ->
            Size((renderedPrefix().length + labelState.length).coerceIn(1, availCols.coerceAtLeast(1)), 1)
        }
        nativeWidget.onPaint = { buffer, x, y, w, _, focused ->
            paintCheckbox(buffer, x, y, w, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            if (nativeWidget.isEnabled && (ev.key == " " || ev.key == "Enter")) {
                toggleChecked()
                true
            } else {
                false
            }
        }
        nativeWidget.onMouseEvent = { ev, _, _ ->
            if (nativeWidget.isEnabled && ev.action == CursesInputEvent.MouseAction.PRESS) {
                toggleChecked()
                true
            } else {
                false
            }
        }
    }

    private fun toggleChecked() {
        val next = if (radioStyle) true else !checkedState
        if (next != checkedState) {
            checkedState = next
            nativeWidget.attributes["checked"] = checkedState.toString()
            onCheckedChangedListener?.invoke(checkedState)
            nativeWidget.invalidate()
        }
    }

    private fun renderedPrefix(): String = when {
        switchStyle -> if (checkedState) "[ON ] " else "[OFF] "
        radioStyle -> if (checkedState) "(\u2022) " else "( ) "
        else -> if (checkedState) "[x] " else "[ ] "
    }

    private fun paintCheckbox(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, focused: Boolean) {
        if (w <= 0) return
        val fg = resolveWidgetForeground(nativeWidget, if (checkedState) CURSES_ACCENT_FG else CURSES_DEFAULT_FG)
        val bg = resolveWidgetBackground(nativeWidget, -1)
        val full = renderedPrefix() + labelState
        buffer.drawText(x, y, truncateTextToWidth(full, w), w, fg = fg, bg = bg, bold = focused)
    }

    override fun setLabel(label: String) {
        labelState = label
        nativeWidget.textContent = label
        requestRelayoutIfNeeded()
    }

    override fun getLabel(): String = labelState

    override fun setChecked(checked: Boolean) {
        checkedState = checked
        nativeWidget.attributes["checked"] = checked.toString()
        nativeWidget.invalidate()
    }

    override fun isChecked(): Boolean = checkedState

    override fun setOnCheckedChanged(listener: ((Boolean) -> Unit)?) {
        onCheckedChangedListener = listener
    }
}
