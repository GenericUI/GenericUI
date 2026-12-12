package com.nexustools.genericui.plugin.packaging.builders

import com.nexustools.genericui.plugin.packaging.codecs.SquashFsWriter
import com.nexustools.genericui.plugin.packaging.model.ReleaseAppMetadata
import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseBuildRequest
import com.nexustools.genericui.plugin.packaging.model.ReleaseCpuArch
import com.nexustools.genericui.plugin.packaging.model.ReleasePackageFormat
import org.gradle.api.GradleException
import java.io.File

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

        val runtimeBinary = resolveRuntimeBinary(
            customPath = appImgCfg.runtimeStubPath,
            projectRootDir = metadata.projectRootDir,
            arch = request.arch,
            outFileName = outFile.name
        )
        val combined = ByteArray(runtimeBinary.size + squashFsBytes.size)
        System.arraycopy(runtimeBinary, 0, combined, 0, runtimeBinary.size)
        System.arraycopy(squashFsBytes, 0, combined, runtimeBinary.size, squashFsBytes.size)

        outFile.parentFile?.mkdirs()
        outFile.writeBytes(combined)
        outFile.setExecutable(true, false)
        return outFile
    }

    private fun resolveRuntimeBinary(
        customPath: String?,
        projectRootDir: File?,
        arch: ReleaseCpuArch,
        outFileName: String
    ): ByteArray {
        val trimmed = customPath?.trim()?.takeIf { it.isNotEmpty() }
        if (trimmed != null) {
            val direct = File(trimmed)
            val resolved = if (direct.isAbsolute || projectRootDir == null) direct else File(projectRootDir, trimmed)
            if (!resolved.isFile) {
                throw GradleException(
                    "Configured Linux AppImage Type 2 runtime binary at '${resolved.absolutePath}' " +
                        "(from runtimeStubPath = '$trimmed') does not exist or is not a regular file."
                )
            }
            return readAndValidateElfRuntime(resolved)
        }

        val archKey = arch.appImageArch.uppercase()
        val envCandidates = listOfNotNull(
            System.getenv("GENERICUI_APPIMAGE_RUNTIME_$archKey")?.trim()?.takeIf { it.isNotEmpty() }?.let(::File),
            System.getenv("GENERICUI_APPIMAGE_RUNTIME")?.trim()?.takeIf { it.isNotEmpty() }?.let(::File),
            File("/usr/local/lib/appimage/runtime-${arch.appImageArch}"),
            File("/usr/share/appimage/runtime-${arch.appImageArch}")
        )
        val found = envCandidates.firstOrNull { it.isFile }
        if (found != null) {
            return readAndValidateElfRuntime(found)
        }

        throw GradleException(
            "Cannot build Linux Type 2 AppImage '$outFileName' for architecture '${arch.appImageArch}': " +
                "real AppImage Type 2 ELF runtime binary is missing. " +
                "Configure genericui { packaging { linux { appImage { runtimeStubPath = \"path/to/runtime-${arch.appImageArch}\" } } } } " +
                "or set GENERICUI_APPIMAGE_RUNTIME to a valid AppImage Type 2 runtime binary."
        )
    }

    private fun readAndValidateElfRuntime(file: File): ByteArray {
        val bytes = file.readBytes()
        val isElf = bytes.size >= 64 &&
            bytes[0] == 0x7F.toByte() &&
            bytes[1] == 'E'.code.toByte() &&
            bytes[2] == 'L'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()
        if (!isElf) {
            throw GradleException(
                "Invalid Linux AppImage runtime binary at '${file.absolutePath}': expected an ELF executable (>= 64 bytes with \\x7FELF header), got ${bytes.size} bytes."
            )
        }
        return bytes
    }
}
