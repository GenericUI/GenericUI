package com.nexustools.genericui.component.dialog

import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.dialog.FileBrowserMode
import com.nexustools.genericui.exception.DirectorySelectionUnsupportedException
import com.nexustools.genericui.exception.NativeUninitializedException
import com.nexustools.genericui.nativeimpl.dialog.FileBrowserDialogNativeImpl
import com.nexustools.genericui.nativeimpl.shell.WindowNativeImpl
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.io.KNodeWritable
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * Unified cross-platform native file and folder browser dialog with 100% asynchronous
 * [KNodeReadable] and [KNodeWritable] stream openers ([pickReadable], [pickReadables], [pickWritable]).
 */
open class FileBrowserDialog(
    var mode: FileBrowserMode = FileBrowserMode.OPEN_SINGLE_FILE,
    var title: String = "Select File",
    var initialDirectory: String? = null,
    var suggestedFileName: String? = null,
    filters: List<FileTypeFilter> = emptyList(),
    var activeFilterIndex: Int = 0,
    var showHiddenFiles: Boolean = false,
    var createDirectoriesAllowed: Boolean = true,
    var persistAndroidUriPermissions: Boolean = true
) {
    private val _filters = filters.toMutableList()
    val filters: List<FileTypeFilter> get() = _filters

    fun addFilter(filter: FileTypeFilter): FileBrowserDialog = apply {
        _filters.add(filter)
    }

    fun clearFilters(): FileBrowserDialog = apply {
        _filters.clear()
    }

    /**
     * Builds an immutable [FileBrowserRequest] snapshot for the current configuration.
     */
    fun toRequest(): FileBrowserRequest = FileBrowserRequest(
        mode = mode,
        title = title,
        initialDirectory = initialDirectory,
        defaultFileName = suggestedFileName,
        suggestedFileName = suggestedFileName,
        filters = _filters.toList(),
        selectedFilterIndex = activeFilterIndex,
        activeFilterIndex = activeFilterIndex,
        showHiddenFiles = showHiddenFiles,
        createDirectoriesAllowed = createDirectoriesAllowed,
        persistAndroidUriPermissions = persistAndroidUriPermissions
    )

    /**
     * Opens the native file or folder browser and delivers the result or cancellation to [callback].
     *
     * @throws NativeUninitializedException if no [NativeFactory] is initialized.
     * @throws DirectorySelectionUnsupportedException if [mode] is [FileBrowserMode.SELECT_FOLDER] on a backend
     *   where [NativeFactory.supportsDirectorySelection] is `false`.
     */
    fun show(ownerWindow: Window? = null, callback: FileBrowserCallback) {
        val factory = ownerWindow?.activeFactory ?: GenericUI.activeFactory
            ?: throw NativeUninitializedException("FileBrowserDialog", "show")
        if (mode == FileBrowserMode.SELECT_FOLDER && !factory.supportsDirectorySelection) {
            throw DirectorySelectionUnsupportedException(factory.backendTarget.displayName)
        }
        val request = toRequest()
        val dialogPeer = nativeDialogFactoryOverride?.invoke() ?: factory.createFileBrowserDialog()
        dialogPeer.showFileBrowser(
            parentWindow = ownerWindow?.nativeImpl as? WindowNativeImpl<*>,
            request = request,
            callback = callback
        )
    }

    /**
     * Convenience overload accepting lambda callbacks for selection and cancellation.
     */
    fun show(
        ownerWindow: Window? = null,
        onSelected: (List<SelectedFile>) -> Unit,
        onCancelled: () -> Unit = {}
    ) {
        show(
            ownerWindow = ownerWindow,
            callback = object : FileBrowserCallback {
                override fun onFilesSelected(files: List<SelectedFile>, selectedFilter: FileTypeFilter?) =
                    onSelected(files)
                override fun onCancelled() = onCancelled()
            }
        )
    }

    /**
     * Asynchronously displays the file/folder browser and returns the selected files (or an empty list if cancelled).
     */
    suspend fun pickFiles(ownerWindow: Window? = null): List<SelectedFile> =
        suspendCoroutine { cont ->
            show(
                ownerWindow = ownerWindow,
                onSelected = { files -> cont.resume(files) },
                onCancelled = { cont.resume(emptyList()) }
            )
        }

    /**
     * Asynchronously prompts the user to select a single file and opens a non-blocking [KNodeReadable] stream for it.
     */
    suspend fun pickReadable(ownerWindow: Window? = null): Pair<SelectedFile, KNodeReadable>? {
        mode = FileBrowserMode.OPEN_SINGLE_FILE
        val selected = pickFiles(ownerWindow).firstOrNull() ?: return null
        val stream = selected.openReadable() ?: return null
        return selected to stream
    }

    /**
     * Asynchronously prompts the user to select one or more files and opens non-blocking [KNodeReadable] streams for them.
     */
    suspend fun pickReadables(ownerWindow: Window? = null): List<Pair<SelectedFile, KNodeReadable>> {
        mode = FileBrowserMode.OPEN_MULTIPLE_FILES
        val selectedList = pickFiles(ownerWindow)
        val out = mutableListOf<Pair<SelectedFile, KNodeReadable>>()
        for (sel in selectedList) {
            val stream = sel.openReadable()
            if (stream != null) {
                out.add(sel to stream)
            }
        }
        return out
    }

    /**
     * Asynchronously prompts the user to choose a save destination and opens a non-blocking [KNodeWritable] stream for it.
     */
    suspend fun pickWritable(
        suggestedFileName: String = this.suggestedFileName ?: "",
        ownerWindow: Window? = null
    ): Pair<SelectedFile, KNodeWritable>? {
        mode = FileBrowserMode.SAVE_FILE
        if (suggestedFileName.isNotEmpty()) {
            this.suggestedFileName = suggestedFileName
        }
        val selected = pickFiles(ownerWindow).firstOrNull() ?: return null
        val writable = selected.openWritable(append = false)
        return selected to writable
    }

    companion object {
        var nativeDialogFactoryOverride: (() -> FileBrowserDialogNativeImpl)? = null

        fun resetNativeDialogFactoryOverride() {
            nativeDialogFactoryOverride = null
        }

        suspend fun openReadableFromFileDialog(
            title: String = "Open File",
            initialDirectory: String? = null,
            filters: List<FileTypeFilter> = emptyList(),
            ownerWindow: Window? = null
        ): Pair<SelectedFile, KNodeReadable>? = FileBrowserDialog(
            mode = FileBrowserMode.OPEN_SINGLE_FILE,
            title = title,
            initialDirectory = initialDirectory,
            filters = filters
        ).pickReadable(ownerWindow)

        suspend fun openReadablesFromFileDialog(
            title: String = "Open Files",
            initialDirectory: String? = null,
            filters: List<FileTypeFilter> = emptyList(),
            ownerWindow: Window? = null
        ): List<Pair<SelectedFile, KNodeReadable>> = FileBrowserDialog(
            mode = FileBrowserMode.OPEN_MULTIPLE_FILES,
            title = title,
            initialDirectory = initialDirectory,
            filters = filters
        ).pickReadables(ownerWindow)

        suspend fun openWritableFromFileDialog(
            title: String = "Save File",
            initialDirectory: String? = null,
            suggestedFileName: String = "",
            filters: List<FileTypeFilter> = emptyList(),
            ownerWindow: Window? = null
        ): Pair<SelectedFile, KNodeWritable>? = FileBrowserDialog(
            mode = FileBrowserMode.SAVE_FILE,
            title = title,
            initialDirectory = initialDirectory,
            suggestedFileName = suggestedFileName.takeIf { it.isNotEmpty() },
            filters = filters
        ).pickWritable(suggestedFileName, ownerWindow)

        suspend fun requestDirectoryAccess(
            title: String = "Select Folder",
            initialDirectory: String? = null,
            persistAndroidUriPermissions: Boolean = true,
            ownerWindow: Window? = null
        ): SelectedFile? = FileBrowserDialog(
            mode = FileBrowserMode.SELECT_FOLDER,
            title = title,
            initialDirectory = initialDirectory,
            persistAndroidUriPermissions = persistAndroidUriPermissions
        ).pickFiles(ownerWindow).firstOrNull()
    }
}
