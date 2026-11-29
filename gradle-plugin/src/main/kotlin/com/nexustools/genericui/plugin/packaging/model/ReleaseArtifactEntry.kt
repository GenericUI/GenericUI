package com.nexustools.genericui.plugin.packaging.model

import java.io.Serializable

/**
 * Metadata record for a single emitted release package artifact.
 */
data class ReleaseArtifactEntry(
    val platform: String,
    val arch: String,
    val variant: String,
    val format: String,
    val fileName: String,
    val filePath: String,
    val sizeBytes: Long,
    val sha256: String
) : Serializable
