package com.nexustools.genericui.plugin

import com.nexustools.knode.gradle.KNodeWindowsCoffObjectPartitioner
import java.io.File

/**
 * Delegates Windows COFF connected-component static archive partitioning to KNode's
 * [KNodeWindowsCoffObjectPartitioner].
 */
internal object WindowsCoffObjectPartitioner {

    private val delegate: KNodeWindowsCoffObjectPartitioner = KNodeWindowsCoffObjectPartitioner()

    fun inspectCoffHeader(
        bytes: ByteArray,
        sourceLabel: String = "<memory>"
    ): Pair<Int, Int> = delegate.inspectCoffHeader(bytes, sourceLabel)

    fun countDefinedExternalSymbols(objectFiles: List<File>): Int =
        delegate.countDefinedExternalSymbols(objectFiles)

    fun collectDefinedExternalSymbolsFromArchive(
        archiveFile: File
    ): List<KNodeWindowsCoffObjectPartitioner.WindowsExportedSymbol> =
        delegate.collectDefinedExternalSymbolsFromArchive(archiveFile)

    fun stripExcludeSymbolsDirectives(
        objectFiles: List<File>,
        destDir: File
    ): List<File> = delegate.stripExcludeSymbolsDirectives(objectFiles, destDir)

    fun partitionObjectsIntoExportShards(
        objectFiles: List<File>,
        outputDir: File,
        maxExportsPerShard: Int = KNodeWindowsCoffObjectPartitioner.DEFAULT_MAX_EXPORTS_PER_WINDOWS_DLL
    ): List<KNodeWindowsCoffObjectPartitioner.WindowsExportShard> =
        delegate.partitionObjectsIntoExportShards(
            objectFiles = objectFiles,
            outputDir = outputDir,
            maxExportsPerShard = maxExportsPerShard
        )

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
