package com.nexustools.genericui.plugin.packaging.model

/**
 * Metadata for a file entry inside an MSI installation database and embedded Cabinet archive.
 */
data class MsiFileEntry(
    val fileKey: String,
    val componentKey: String,
    val directoryKey: String,
    val fileNameField: String,
    val longFileName: String,
    val relativePath: String,
    val fileSize: Long,
    val data: ByteArray,
    val sequence: Int,
    val isMainExecutable: Boolean
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MsiFileEntry) return false
        return fileKey == other.fileKey &&
            componentKey == other.componentKey &&
            directoryKey == other.directoryKey &&
            fileNameField == other.fileNameField &&
            longFileName == other.longFileName &&
            relativePath == other.relativePath &&
            fileSize == other.fileSize &&
            data.contentEquals(other.data) &&
            sequence == other.sequence &&
            isMainExecutable == other.isMainExecutable
    }

    override fun hashCode(): Int {
        var result = fileKey.hashCode()
        result = 31 * result + componentKey.hashCode()
        result = 31 * result + directoryKey.hashCode()
        result = 31 * result + fileNameField.hashCode()
        result = 31 * result + longFileName.hashCode()
        result = 31 * result + relativePath.hashCode()
        result = 31 * result + fileSize.hashCode()
        result = 31 * result + data.contentHashCode()
        result = 31 * result + sequence
        result = 31 * result + isMainExecutable.hashCode()
        return result
    }
}
