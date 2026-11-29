package com.nexustools.genericui.plugin.packaging.builders

import com.nexustools.genericui.plugin.packaging.codecs.PeResourceEditor
import com.nexustools.genericui.plugin.packaging.model.ReleaseAppMetadata
import com.nexustools.genericui.plugin.packaging.model.ReleaseBuildRequest
import com.nexustools.genericui.plugin.packaging.model.ReleaseTargetPlatform
import java.io.File

/**
 * Shared metadata, filename, icon, and Freedesktop `.desktop` formatting helpers for release builders.
 */
object ReleaseBuilderSupport {

    fun resolveIconFile(request: ReleaseBuildRequest, metadata: ReleaseAppMetadata): File? {
        val overridePath = when (request.platform) {
            ReleaseTargetPlatform.WINDOWS -> request.packagingConfig.windows.icon
            ReleaseTargetPlatform.MACOS -> request.packagingConfig.mac.icon
            ReleaseTargetPlatform.LINUX_GTK, ReleaseTargetPlatform.LINUX_KDE -> request.packagingConfig.linux.icon
            ReleaseTargetPlatform.SWING -> null
        }?.trim()?.takeIf { it.isNotEmpty() }
        if (overridePath != null) {
            val f = File(overridePath)
            val resolved = if (f.isAbsolute || metadata.projectRootDir == null) f else File(metadata.projectRootDir, overridePath)
            if (resolved.isFile) return resolved
        }
        return metadata.resolveIconFile(request.platform)
    }

    fun resolvePngIconBytes(request: ReleaseBuildRequest, metadata: ReleaseAppMetadata, size: Int = 256): ByteArray {
        val iconFile = resolveIconFile(request, metadata)
        val raw = iconFile?.takeIf { it.isFile }?.readBytes()
        return PeResourceEditor.ensurePngBytes(raw, metadata.projectRootDir, size)
    }

    fun resolveIcoIconBytes(request: ReleaseBuildRequest, metadata: ReleaseAppMetadata): ByteArray {
        val iconFile = resolveIconFile(request, metadata)
        val raw = iconFile?.takeIf { it.isFile }?.readBytes()
        return PeResourceEditor.ensureMultiResIcoBytes(raw, metadata.projectRootDir)
    }

    fun resolveLinuxSlug(request: ReleaseBuildRequest, metadata: ReleaseAppMetadata): String {
        val base = metadata.appSlug.ifBlank { sanitizeSlug(metadata.appName) }
        val toolkit = request.toolkit?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        return if (toolkit != null && !base.endsWith("-$toolkit")) "$base-$toolkit" else base
    }

    fun resolveArtifactBaseName(request: ReleaseBuildRequest, metadata: ReleaseAppMetadata): String {
        val toolkit = request.toolkit?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val variantSuffix = if (request.variant.equals("development", ignoreCase = true)) "-dev" else ""
        val toolkitPart = if (toolkit != null) "-$toolkit" else ""
        return "${metadata.appName}$toolkitPart-${metadata.version}$variantSuffix"
    }

    fun resolveLinuxCategories(request: ReleaseBuildRequest, metadata: ReleaseAppMetadata): List<String> {
        val configured = request.packagingConfig.linux.categories.filter { it.isNotBlank() }
        if (configured.isNotEmpty()) return configured
        return metadata.linuxCategories.filter { it.isNotBlank() }.ifEmpty { listOf("Utility") }
    }

    fun buildDesktopEntry(
        appName: String,
        description: String,
        execCommand: String,
        iconName: String,
        categories: List<String>,
        mimeTypes: List<String> = emptyList(),
        wmClass: String = "",
        terminal: Boolean = false,
        extraLines: List<String> = emptyList()
    ): String = buildString {
        append("[Desktop Entry]\n")
        append("Version=1.0\n")
        append("Type=Application\n")
        append("Name=").append(appName).append('\n')
        if (description.isNotBlank()) {
            append("Comment=").append(description.replace('\n', ' ')).append('\n')
        }
        append("Exec=").append(execCommand).append('\n')
        append("Icon=").append(iconName).append('\n')
        append("Terminal=").append(if (terminal) "true" else "false").append('\n')
        append("Categories=").append(categories.joinToString(";")).append(";\n")
        if (mimeTypes.isNotEmpty()) {
            append("MimeType=").append(mimeTypes.joinToString(";")).append(";\n")
        }
        if (wmClass.isNotBlank()) {
            append("StartupWMClass=").append(wmClass).append('\n')
        }
        for (line in extraLines) {
            append(line).append('\n')
        }
    }

    fun sanitizeSlug(raw: String): String =
        raw.trim().lowercase().replace(Regex("[^a-z0-9.+-]+"), "-").trim('-').ifEmpty { "app" }

    fun xmlEscape(raw: String): String =
        raw.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
