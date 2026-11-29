package com.nexustools.genericui.plugin

import com.nexustools.knode.gradle.KNodeWindowsCoffObjectPartitioner
import java.io.File

/**
 * Delegates Windows COFF connected-component static archive partitioning to KNode's
 * [KNodeWindowsCoffObjectPartitioner].
 */
internal object WindowsCoffObjectPartitioner {

    private val delegate: KNodeWindowsCoffObjectPartitioner = KNodeWindowsCoffObjectPartitioner()

    fun partitionObjectsIntoArchive(
        objectFiles: List<File>,
        llvmArExecutable: File,
        targetArchive: File
    ) {
        delegate.partitionObjectsIntoArchive(
            objectFiles = objectFiles,
            llvmArExecutable = llvmArExecutable,
            targetArchive = targetArchive
        )
    }
}
