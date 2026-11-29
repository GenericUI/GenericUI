package com.nexustools.genericui.plugin.packaging.builders

import com.nexustools.genericui.plugin.packaging.model.ReleaseAppMetadata
import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseBuildRequest
import com.nexustools.genericui.plugin.packaging.model.ReleasePackageFormat
import java.io.File

/**
 * Pure JVM release package builder contract for producing a single distributable installer or archive.
 */
interface ReleaseFormatBuilder {
    val format: ReleasePackageFormat

    fun build(
        request: ReleaseBuildRequest,
        entries: List<ReleaseArchiveEntry>,
        metadata: ReleaseAppMetadata
    ): File
}
