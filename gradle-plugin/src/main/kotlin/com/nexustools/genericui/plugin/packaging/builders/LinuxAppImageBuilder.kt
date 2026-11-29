package com.nexustools.genericui.plugin.packaging.builders

import com.nexustools.genericui.plugin.packaging.codecs.SquashFsWriter
import com.nexustools.genericui.plugin.packaging.model.ReleaseAppMetadata
import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseBuildRequest
import com.nexustools.genericui.plugin.packaging.model.ReleaseCpuArch
import com.nexustools.genericui.plugin.packaging.model.ReleasePackageFormat
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Packages a staged Linux application release into a Type 2 `.AppImage` bundle
 * (ELF runtime header with `AI\x02` Type 2 magic + pure-JVM SquashFS 4.0 LE `hsqs` payload
 * containing `AppRun`, `.desktop`, icon, `.DirIcon`, and `usr/bin` binaries).
 */
class LinuxAppImageBuilder : ReleaseFormatBuilder {
    override val format: ReleasePackageFormat = ReleasePackageFormat.LINUX_APPIMAGE

    override fun build(
        request: ReleaseBuildRequest,
        entries: List<ReleaseArchiveEntry>,
        metadata: ReleaseAppMetadata
    ): File {
        val appImgCfg = request.packagingConfig.linux.appImage
        val base = ReleaseBuilderSupport.resolveArtifactBaseName(request, metadata)
        val outFile = File(request.outputDir, "$base-${request.arch.appImageArch}.AppImage")

        val pkgSlug = ReleaseBuilderSupport.resolveLinuxSlug(request, metadata)
        val pngIcon = ReleaseBuilderSupport.resolvePngIconBytes(request, metadata, 256)
        val now = System.currentTimeMillis()

        val appDirEntries = mutableListOf<ReleaseArchiveEntry>()
        for (entry in entries) {
            val rel = entry.normalizedPath
            if (rel.isEmpty()) continue
            appDirEntries.add(entry.copy(relativePath = "usr/bin/$rel"))
        }

        val extraArgs = request.packagingConfig.linux.executableArgs
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .let { if (it.isNotEmpty()) " $it" else "" }
        val appRunText = appImgCfg.customAppRunScript?.takeIf { it.isNotBlank() } ?: buildString {
            append("#!/bin/sh\n")
            append("HERE=\"\$(dirname \"\$(readlink -f \"\$0\")\")\"\n")
            append("export PATH=\"\$HERE/usr/bin:\$PATH\"\n")
            append("export LD_LIBRARY_PATH=\"\$HERE/usr/bin:\$HERE/usr/lib:\${LD_LIBRARY_PATH:-}\"\n")
            append("exec \"\$HERE/usr/bin/${metadata.executableName}\"$extraArgs \"\$@\"\n")
        }

        val categories = ReleaseBuilderSupport.resolveLinuxCategories(request, metadata)
        val desktopContent = ReleaseBuilderSupport.buildDesktopEntry(
            appName = metadata.appName,
            description = metadata.description,
            execCommand = "${metadata.executableName} %U",
            iconName = pkgSlug,
            categories = categories,
            mimeTypes = request.packagingConfig.linux.mimeTypes,
            wmClass = metadata.linuxStartupWmClass.ifBlank { metadata.executableName },
            terminal = metadata.linuxTerminal
        )

        appDirEntries.add(
            ReleaseArchiveEntry(
                relativePath = "AppRun",
                data = appRunText.toByteArray(Charsets.UTF_8),
                posixMode = ReleaseArchiveEntry.MODE_EXEC,
                mtimeMillis = now
            )
        )
        appDirEntries.add(
            ReleaseArchiveEntry(
                relativePath = "$pkgSlug.desktop",
                data = desktopContent.toByteArray(Charsets.UTF_8),
                posixMode = ReleaseArchiveEntry.MODE_FILE,
                mtimeMillis = now
            )
        )
        appDirEntries.add(
            ReleaseArchiveEntry(
                relativePath = "$pkgSlug.png",
                data = pngIcon,
                posixMode = ReleaseArchiveEntry.MODE_FILE,
                mtimeMillis = now
            )
        )
        appDirEntries.add(
            ReleaseArchiveEntry(
                relativePath = ".DirIcon",
                data = "$pkgSlug.png".toByteArray(Charsets.UTF_8),
                isSymlink = true,
                symlinkTarget = "$pkgSlug.png",
                posixMode = ReleaseArchiveEntry.MODE_SYMLINK,
                mtimeMillis = now
            )
        )

        val squashFsBytes = SquashFsWriter.buildSquashFs(
            entries = appDirEntries,
            blockSize = appImgCfg.squashFsBlockSize
        )

        val runtimeStub = resolveRuntimeStub(appImgCfg.runtimeStubPath, metadata.projectRootDir, request.arch)
        val combined = ByteArray(runtimeStub.size + squashFsBytes.size)
        System.arraycopy(runtimeStub, 0, combined, 0, runtimeStub.size)
        System.arraycopy(squashFsBytes, 0, combined, runtimeStub.size, squashFsBytes.size)

        outFile.parentFile?.mkdirs()
        outFile.writeBytes(combined)
        outFile.setExecutable(true, false)
        return outFile
    }

    private fun resolveRuntimeStub(
        customPath: String?,
        projectRootDir: File?,
        arch: ReleaseCpuArch
    ): ByteArray {
        val trimmed = customPath?.trim()?.takeIf { it.isNotEmpty() }
        if (trimmed != null) {
            val direct = File(trimmed)
            val resolved = if (direct.isAbsolute || projectRootDir == null) direct else File(projectRootDir, trimmed)
            if (resolved.isFile) return resolved.readBytes()
        }
        return buildMinimalType2ElfHeader(arch)
    }

    private fun buildMinimalType2ElfHeader(arch: ReleaseCpuArch): ByteArray {
        val is64 = arch.is64Bit
        val size = if (is64) 64 else 52
        val buf = ByteArray(size)
        val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
        buf[0] = 0x7F
        buf[1] = 'E'.code.toByte()
        buf[2] = 'L'.code.toByte()
        buf[3] = 'F'.code.toByte()
        buf[4] = if (is64) 2 else 1 // EI_CLASS
        buf[5] = 1 // EI_DATA = little-endian
        buf[6] = 1 // EI_VERSION
        buf[7] = 0 // EI_OSABI
        // AppImage Type 2 magic in ELF e_ident[8..10]: 'A', 'I', 0x02
        buf[8] = 'A'.code.toByte()
        buf[9] = 'I'.code.toByte()
        buf[10] = 0x02

        val machine = when (arch) {
            ReleaseCpuArch.X64 -> 0x003E // EM_X86_64
            ReleaseCpuArch.ARM64 -> 0x00B7 // EM_AARCH64
            ReleaseCpuArch.X32 -> 0x0003 // EM_386
            ReleaseCpuArch.ARM32 -> 0x0028 // EM_ARM
        }
        bb.putShort(16, 2) // ET_EXEC
        bb.putShort(18, machine.toShort())
        bb.putInt(20, 1) // EV_CURRENT
        if (is64) {
            bb.putShort(52, 64) // e_ehsize
        } else {
            bb.putShort(40, 52) // e_ehsize
        }
        return buf
    }
}
