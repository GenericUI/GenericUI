package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.dialog.Dialogs
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.nativeimpl.dialog.StandardDialogsNativeImpl
import com.nexustools.genericui.nativeimpl.shell.WindowNativeImpl
import com.nexustools.genericui.style.color.RgbaColor

/**
 * Pure-text Curses [StandardDialogsNativeImpl] supporting TUI Alert, Confirm, Prompt, Choice,
 * and ColorChooser overlays rendered with double-line boxes (`╔═Title═╗`).
 */
internal class CursesStandardDialogsNativeImpl(
    val component: Dialogs = Dialogs,
    val onTriggerRelayout: () -> Unit = {}
) : StandardDialogsNativeImpl {

    override var isDisposed: Boolean = false
        private set

    var activeTitle: String? = null
        private set
    var activeMessage: String? = null
        private set
    var activeKind: String? = null
        private set
    var activeOptions: List<String> = emptyList()
        private set
    var promptText: String = ""
    var selectedChoiceIndex: Int = 0

    private var alertCallback: (() -> Unit)? = null
    private var confirmCallback: ((Boolean) -> Unit)? = null
    private var promptCallback: ((String?) -> Unit)? = null
    private var choiceCallback: ((Int?) -> Unit)? = null
    private var colorCallback: ((RgbaColor?) -> Unit)? = null

    override fun showAlert(
        owner: WindowNativeImpl<*>?,
        title: String,
        message: String,
        type: BootstrapType,
        okButtonText: String,
        onDismissed: () -> Unit
    ) {
        clearPending()
        activeKind = "alert"
        activeTitle = title
        activeMessage = message
        alertCallback = onDismissed
        onTriggerRelayout()
    }

    override fun showConfirm(
        owner: WindowNativeImpl<*>?,
        title: String,
        message: String,
        confirmText: String,
        cancelText: String,
        type: BootstrapType,
        onResult: (Boolean) -> Unit
    ) {
        clearPending()
        activeKind = "confirm"
        activeTitle = title
        activeMessage = message
        activeOptions = listOf(confirmText, cancelText)
        confirmCallback = onResult
        onTriggerRelayout()
    }

    override fun showPrompt(
        owner: WindowNativeImpl<*>?,
        title: String,
        message: String,
        defaultValue: String,
        placeholder: String,
        confirmText: String,
        cancelText: String,
        onResult: (String?) -> Unit
    ) {
        clearPending()
        activeKind = "prompt"
        activeTitle = title
        activeMessage = message
        promptText = defaultValue
        promptCallback = onResult
        onTriggerRelayout()
    }

    override fun showChoice(
        owner: WindowNativeImpl<*>?,
        title: String,
        message: String,
        options: List<String>,
        selectedIndex: Int,
        onResult: (Int?) -> Unit
    ) {
        clearPending()
        activeKind = "choice"
        activeTitle = title
        activeMessage = message
        activeOptions = options
        selectedChoiceIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
        choiceCallback = onResult
        onTriggerRelayout()
    }

    override fun showColorChooser(
        owner: WindowNativeImpl<*>?,
        title: String,
        initialColor: RgbaColor,
        onResult: (RgbaColor?) -> Unit
    ) {
        clearPending()
        activeKind = "color"
        activeTitle = title
        activeMessage = initialColor.toHex()
        promptText = initialColor.toHex()
        colorCallback = onResult
        onTriggerRelayout()
    }

    fun submitAccept() {
        when (activeKind) {
            "alert" -> {
                val cb = alertCallback
                clearPending()
                cb?.invoke()
            }
            "confirm" -> {
                val cb = confirmCallback
                clearPending()
                cb?.invoke(true)
            }
            "prompt" -> {
                val cb = promptCallback
                val value = promptText
                clearPending()
                cb?.invoke(value)
            }
            "choice" -> {
                val cb = choiceCallback
                val idx = selectedChoiceIndex.takeIf { it in activeOptions.indices }
                clearPending()
                cb?.invoke(idx)
            }
            "color" -> {
                val cb = colorCallback
                val parsed = RgbaColor.fromCss(promptText)
                clearPending()
                cb?.invoke(parsed)
            }
        }
        onTriggerRelayout()
    }

    fun submitCancel() {
        when (activeKind) {
            "alert" -> {
                val cb = alertCallback
                clearPending()
                cb?.invoke()
            }
            "confirm" -> {
                val cb = confirmCallback
                clearPending()
                cb?.invoke(false)
            }
            "prompt" -> {
                val cb = promptCallback
                clearPending()
                cb?.invoke(null)
            }
            "choice" -> {
                val cb = choiceCallback
                clearPending()
                cb?.invoke(null)
            }
            "color" -> {
                val cb = colorCallback
                clearPending()
                cb?.invoke(null)
            }
        }
        onTriggerRelayout()
    }

    fun paintOverlay(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, h: Int) {
        val title = activeTitle ?: return
        if (w < 16 || h < 5) return
        buffer.drawBox(x, y, w, h, title = title, fg = CURSES_FOCUS_FG, bg = CURSES_PANEL_BG, doubleLine = true, focused = true)
        activeMessage?.let {
            buffer.drawText(x + 2, y + 2, it, maxWidth = w - 4, fg = CURSES_DEFAULT_FG, bg = CURSES_PANEL_BG, bold = false, underline = false, inverse = false)
        }
    }

    private fun clearPending() {
        activeKind = null
        activeTitle = null
        activeMessage = null
        activeOptions = emptyList()
        alertCallback = null
        confirmCallback = null
        promptCallback = null
        choiceCallback = null
        colorCallback = null
    }

    override fun dispose() {
        clearPending()
        isDisposed = true
    }
}
