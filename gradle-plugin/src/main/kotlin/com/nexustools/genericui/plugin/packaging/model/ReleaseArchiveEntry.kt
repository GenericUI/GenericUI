package com.nexustools.genericui.plugin.packaging.model

/**
 * Virtual archive/volume entry preserving POSIX permissions, timestamps, directories, and symbolic links.
 */
data class ReleaseArchiveEntry(
    val relativePath: String,
    val data: ByteArray = ByteArray(0),
    val isDirectory: Boolean = false,
    val isSymlink: Boolean = false,
    val symlinkTarget: String? = null,
    val posixMode: Int = when {
        isSymlink -> MODE_SYMLINK
        isDirectory -> MODE_DIR
        else -> MODE_FILE
    },
    val mtimeMillis: Long = System.currentTimeMillis()
) {
    val normalizedPath: String
        get() = relativePath.replace('\\', '/').trimStart('/')

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ReleaseArchiveEntry) return false
        return relativePath == other.relativePath &&
            data.contentEquals(other.data) &&
            isDirectory == other.isDirectory &&
            isSymlink == other.isSymlink &&
            symlinkTarget == other.symlinkTarget &&
            posixMode == other.posixMode &&
            mtimeMillis == other.mtimeMillis
    }

    override fun hashCode(): Int {
        var result = relativePath.hashCode()
        result = 31 * result + data.contentHashCode()
        result = 31 * result + isDirectory.hashCode()
        result = 31 * result + isSymlink.hashCode()
        result = 31 * result + (symlinkTarget?.hashCode() ?: 0)
        result = 31 * result + posixMode
        result = 31 * result + mtimeMillis.hashCode()
        return result
    }

    companion object {
        const val MODE_FILE: Int = 0x81A4    // 0100644
        const val MODE_EXEC: Int = 0x81ED    // 0100755
        const val MODE_DIR: Int = 0x41ED     // 0040755
        const val MODE_SYMLINK: Int = 0xA1FF // 0120777
    }
}
