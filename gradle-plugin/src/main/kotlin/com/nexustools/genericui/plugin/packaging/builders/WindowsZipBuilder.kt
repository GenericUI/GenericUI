package com.nexustools.genericui.plugin.packaging.builders

import com.nexustools.genericui.plugin.packaging.codecs.PosixZipArchiveWriter
import com.nexustools.genericui.plugin.packaging.model.ReleaseAppMetadata
import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseBuildRequest
import com.nexustools.genericui.plugin.packaging.model.ReleasePackageFormat
import java.io.File

/**
 * Packages a staged Windows application release into `<App>-<Ver>-win-<arch>.zip`.
 */
class WindowsZipBuilder : ReleaseFormatBuilder {
    override val format: ReleasePackageFormat = ReleasePackageFormat.WIN_ZIP

    override fun build(
        request: ReleaseBuildRequest,
        entries: List<ReleaseArchiveEntry>,
        metadata: ReleaseAppMetadata
    ): File {
        val base = ReleaseBuilderSupport.resolveArtifactBaseName(request, metadata)
        val folderName = "$base-win-${request.arch.id}"
        val outFile = File(request.outputDir, "$folderName.zip")

        val writer = PosixZipArchiveWriter()
        for (entry in entries) {
            val rel = entry.normalizedPath
            if (rel.isEmpty()) continue
            writer.addEntry(entry.copy(relativePath = "$folderName/$rel"))
        }
        writer.writeToFile(outFile)
        return outFile
    }
}
