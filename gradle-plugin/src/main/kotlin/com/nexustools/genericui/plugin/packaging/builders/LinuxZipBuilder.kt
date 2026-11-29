package com.nexustools.genericui.plugin.packaging.builders

import com.nexustools.genericui.plugin.packaging.codecs.PosixZipArchiveWriter
import com.nexustools.genericui.plugin.packaging.model.ReleaseAppMetadata
import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseBuildRequest
import com.nexustools.genericui.plugin.packaging.model.ReleasePackageFormat
import java.io.File

/**
 * Packages a staged Linux application release into `<App>-<Ver>-linux-<arch>.zip`
 * preserving POSIX `0755` executable permissions, symlinks, `.desktop`, and `icon.png`.
 */
class LinuxZipBuilder : ReleaseFormatBuilder {
    override val format: ReleasePackageFormat = ReleasePackageFormat.LINUX_ZIP

    override fun build(
        request: ReleaseBuildRequest,
        entries: List<ReleaseArchiveEntry>,
        metadata: ReleaseAppMetadata
    ): File {
        val base = ReleaseBuilderSupport.resolveArtifactBaseName(request, metadata)
        val folderName = "$base-linux-${request.arch.id}"
        val outFile = File(request.outputDir, "$folderName.zip")

        val pngIcon = ReleaseBuilderSupport.resolvePngIconBytes(request, metadata, 256)
        val categories = ReleaseBuilderSupport.resolveLinuxCategories(request, metadata)
        val pkgSlug = ReleaseBuilderSupport.resolveLinuxSlug(request, metadata)
        val desktopContent = ReleaseBuilderSupport.buildDesktopEntry(
            appName = metadata.appName,
            description = metadata.description,
            execCommand = "./${metadata.executableName}",
            iconName = "./icon.png",
            categories = categories,
            mimeTypes = request.packagingConfig.linux.mimeTypes,
            wmClass = metadata.linuxStartupWmClass.ifBlank { metadata.executableName },
            terminal = metadata.linuxTerminal
        )

        val now = System.currentTimeMillis()
        val writer = PosixZipArchiveWriter()
        for (entry in entries) {
            val rel = entry.normalizedPath
            if (rel.isEmpty()) continue
            writer.addEntry(entry.copy(relativePath = "$folderName/$rel"))
        }
        writer.addEntry(
            ReleaseArchiveEntry(
                relativePath = "$folderName/icon.png",
                data = pngIcon,
                posixMode = ReleaseArchiveEntry.MODE_FILE,
                mtimeMillis = now
            )
        )
        writer.addEntry(
            ReleaseArchiveEntry(
                relativePath = "$folderName/$pkgSlug.desktop",
                data = desktopContent.toByteArray(Charsets.UTF_8),
                posixMode = ReleaseArchiveEntry.MODE_EXEC,
                mtimeMillis = now
            )
        )

        writer.writeToFile(outFile)
        return outFile
    }
}
