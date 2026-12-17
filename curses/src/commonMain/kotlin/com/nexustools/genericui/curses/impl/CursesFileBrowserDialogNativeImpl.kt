package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.dialog.FileBrowserCallback
import com.nexustools.genericui.component.dialog.FileBrowserDialog
import com.nexustools.genericui.component.dialog.FileBrowserRequest
import com.nexustools.genericui.component.dialog.SelectedFile
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.nativeimpl.dialog.FileBrowserDialogNativeImpl
import com.nexustools.genericui.nativeimpl.shell.WindowNativeImpl

/**
 * Pure-text Curses [FileBrowserDialogNativeImpl] providing an interactive TUI file-path modal
 * state that can be painted onto [CursesScreenBuffer] and submitted or cancelled cleanly.
 */
internal class CursesFileBrowserDialogNativeImpl(
    val component: FileBrowserDialog = FileBrowserDialog(),
    val onTriggerRelayout: () -> Unit = {}
) : FileBrowserDialogNativeImpl {

    override var isDisposed: Boolean = false
        private set

    var activeRequest: FileBrowserRequest? = null
        private set
    var currentPathInput: String = ""
        private set
    private var activeCallback: FileBrowserCallback? = null

    override fun showFileBrowser(
        parentWindow: WindowNativeImpl<*>?,
        request: FileBrowserRequest,
        callback: FileBrowserCallback
    ) {
        activeRequest = request
        activeCallback = callback
        currentPathInput = buildString {
            val dir = request.initialDirectory?.trimEnd('/', '\\').orEmpty()
            val name = request.suggestedFileName.orEmpty()
            if (dir.isNotEmpty() && name.isNotEmpty()) {
                append(dir).append('/').append(name)
            } else if (dir.isNotEmpty()) {
                append(dir)
            } else {
                append(name)
            }
        }
        onTriggerRelayout()
    }

    fun updatePathInput(path: String) {
        currentPathInput = path
    }

    fun confirmSelection(files: List<SelectedFile>? = null) {
        val cb = activeCallback ?: return
        val resolved = files ?: listOf(
            SelectedFile(
                name = currentPathInput.substringAfterLast('/').substringAfterLast('\\').ifEmpty { currentPathInput },
                pathOrUri = currentPathInput
            )
        )
        activeRequest = null
        activeCallback = null
        cb.onFilesSelected(resolved)
        onTriggerRelayout()
    }

    fun cancelSelection() {
        val cb = activeCallback ?: return
        activeRequest = null
        activeCallback = null
        cb.onCancelled()
        onTriggerRelayout()
    }

    fun paintOverlay(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, h: Int) {
        val req = activeRequest ?: return
        if (w < 20 || h < 6) return
        buffer.drawBox(x, y, w, h, title = req.title, fg = CURSES_FOCUS_FG, bg = CURSES_PANEL_BG, doubleLine = true, focused = true)
        buffer.drawText(x + 2, y + 2, "Path: $currentPathInput", maxWidth = w - 4, fg = CURSES_DEFAULT_FG, bg = CURSES_PANEL_BG, bold = false, underline = false, inverse = false)
        buffer.drawText(x + 2, y + h - 2, "[Enter: Select]  [Esc: Cancel]", maxWidth = w - 4, fg = CURSES_MUTED_FG, bg = CURSES_PANEL_BG, bold = false, underline = false, inverse = false)
    }

    override fun dispose() {
        activeRequest = null
        activeCallback = null
        isDisposed = true
    }
}
