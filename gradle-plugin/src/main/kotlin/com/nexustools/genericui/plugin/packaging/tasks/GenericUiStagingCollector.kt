package com.nexustools.genericui.plugin.packaging.tasks

import com.nexustools.genericui.plugin.GenericUiExtension
import com.nexustools.genericui.plugin.packaging.builders.ReleaseBuilderSupport
import com.nexustools.genericui.plugin.packaging.codecs.PeResourceEditor
import com.nexustools.genericui.plugin.packaging.config.GenericUiPackagingConfig
import com.nexustools.genericui.plugin.packaging.model.ReleaseAppMetadata
import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseTargetPlatform
import org.gradle.api.Project
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.PosixFilePermission

/**
 * Walks GenericUI `build/dist/...` staging directories to collect [ReleaseArchiveEntry] items while
 * preserving symbolic links, POSIX `0755` executable modes, macOS `.app` bundles verbatim
 * (including `Contents/Helpers` and `Frameworks`), shared libraries (`knode*`, `genericui*`, `*.so*`, `*.dylib`),
 * worker binaries (`-sw`, `-wv`, `-gpu`), and optional Windows PE icon/`VS_VERSIONINFO` patching.
 */
object GenericUiStagingCollector {

    fun resolveAppMetadata(project: Project, extension: GenericUiExtension): ReleaseAppMetadata {
        val desktop = extension.application.desktop
        val app = extension.app
        val baseName = extension.application.baseName.trim().ifEmpty { project.name }
        val appName = desktop.appName.trim().ifEmpty {
            app.name.trim().ifEmpty { baseName }
        }
        val appId = desktop.appId.trim().ifEmpty {
            app.id.trim().ifEmpty {
                val grp = project.group.toString().trim()
                if (grp.isNotEmpty() && grp != "unspecified") {
                    "$grp.${ReleaseBuilderSupport.sanitizeSlug(appName)}"
                } else {
                    "com.nexustools.${ReleaseBuilderSupport.sanitizeSlug(appName)}"
                }
            }
        }
        val projVersion = project.version.toString().trim().takeIf { it.isNotEmpty() && it != "unspecified" }
        val version = desktop.appVersion.trim().ifEmpty {
            app.version.trim().takeIf { it.isNotEmpty() && app.versionExplicitlySet }
                ?: projVersion
                ?: app.version.trim().ifEmpty { "1.0.0" }
        }
        val vendor = app.vendor.trim().ifEmpty { desktop.vendor.trim().ifEmpty { "NexusTools" } }
        val description = desktop.description.trim().ifEmpty { app.description.trim().ifEmpty { "$appName Application" } }
        val copyright = app.copyright.trim().ifEmpty { desktop.copyright.trim().ifEmpty { "Copyright (c) $vendor" } }
        val license = desktop.license.trim().ifEmpty { "Proprietary" }
        val homepage = desktop.homepageUrl.trim()
        val appSlug = ReleaseBuilderSupport.sanitizeSlug(appName)

        fun resolveIcon(raw: String): File? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val direct = File(trimmed)
            val resolved = if (direct.isAbsolute) direct else File(project.projectDir, trimmed)
            return resolved.takeIf { it.isFile }
        }

        val linuxCategories = desktop.linuxCategories
            .split(';', ',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf("Utility") }

        return ReleaseAppMetadata(
            appId = appId,
            appName = appName,
            appSlug = appSlug,
            executableName = baseName,
            version = version,
            vendor = vendor,
            description = description,
            copyright = copyright,
            license = license,
            homepageUrl = homepage,
            projectRootDir = project.projectDir,
            iconFile = resolveIcon(desktop.icon),
            windowsIconFile = resolveIcon(desktop.windowsIcon),
            macIconFile = resolveIcon(desktop.macIcon).also { } ?: resolveIcon(desktop.appleIcon),
            linuxIconFile = resolveIcon(desktop.linuxIcon),
            macCategory = desktop.macCategory.ifBlank { "public.app-category.utilities" },
            macMinimumSystemVersion = desktop.macMinimumSystemVersion.ifBlank { "11.0" },
            linuxCategories = linuxCategories,
            linuxStartupWmClass = desktop.linuxStartupWmClass,
            linuxTerminal = desktop.linuxTerminal,
            windowsInstallSubdir = desktop.windowsInstallSubdir,
            windowsMsiUpgradeCode = desktop.windowsMsiUpgradeCode
        )
    }

    @JvmOverloads
    fun collectStagedEntries(
        distDir: File,
        platform: ReleaseTargetPlatform,
        metadata: ReleaseAppMetadata,
        packaging: GenericUiPackagingConfig,
        secondaryExecutableNames: Set<String> = emptySet(),
        secondaryExecutableSuffixes: Set<String> = emptySet()
    ): List<ReleaseArchiveEntry> {
        if (!distDir.exists()) return emptyList()

        val descriptors = if (secondaryExecutableNames.isEmpty() && secondaryExecutableSuffixes.isEmpty()) {
            com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
                .allDescriptors(metadata.projectRootDir)
        } else {
            emptyList()
        }
        val resolvedNames = secondaryExecutableNames.ifEmpty {
            descriptors.flatMap { it.secondaryExecutableNames }
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
        }
        val resolvedSuffixes = secondaryExecutableSuffixes.ifEmpty {
            descriptors.flatMap { it.secondaryExecutableSuffixes }
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
        }
        val rawEntries = walkDirectoryPreservingSymlinks(
            rootDir = distDir,
            secondaryExecutableNames = resolvedNames,
            secondaryExecutableSuffixes = resolvedSuffixes
        )

        return when (platform) {
            ReleaseTargetPlatform.MACOS -> normalizeMacEntries(distDir, rawEntries, metadata)
            ReleaseTargetPlatform.WINDOWS -> normalizeWindowsEntries(rawEntries, metadata, packaging)
            else -> rawEntries
        }
    }

    private fun walkDirectoryPreservingSymlinks(
        rootDir: File,
        secondaryExecutableNames: Set<String>,
        secondaryExecutableSuffixes: Set<String>
    ): List<ReleaseArchiveEntry> {
        val entries = mutableListOf<ReleaseArchiveEntry>()
        val rootPath = rootDir.toPath().toAbsolutePath().normalize()

        Files.walkFileTree(rootPath, object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (dir == rootPath) return FileVisitResult.CONTINUE
                val rel = rootPath.relativize(dir).toString().replace('\\', '/')
                if (Files.isSymbolicLink(dir)) {
                    addSymlinkEntry(dir, rel, entries)
                    return FileVisitResult.SKIP_SUBTREE
                }
                entries.add(
                    ReleaseArchiveEntry(
                        relativePath = rel,
                        isDirectory = true,
                        posixMode = ReleaseArchiveEntry.MODE_DIR,
                        mtimeMillis = attrs.lastModifiedTime().toMillis()
                    )
                )
                return FileVisitResult.CONTINUE
            }

            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                val rel = rootPath.relativize(file).toString().replace('\\', '/')
                if (Files.isSymbolicLink(file)) {
                    addSymlinkEntry(file, rel, entries)
                    return FileVisitResult.CONTINUE
                }
                val data = Files.readAllBytes(file)
                val fileName = file.fileName.toString()
                val posixExec = hasPosixExecutePermission(file)
                val isExec = posixExec ||
                    isKnownExecutableOrSharedLib(
                        relPath = rel,
                        fileName = fileName,
                        data = data,
                        secondaryExecutableNames = secondaryExecutableNames,
                        secondaryExecutableSuffixes = secondaryExecutableSuffixes
                    )
                entries.add(
                    ReleaseArchiveEntry(
                        relativePath = rel,
                        data = data,
                        isDirectory = false,
                        isSymlink = false,
                        posixMode = if (isExec) ReleaseArchiveEntry.MODE_EXEC else ReleaseArchiveEntry.MODE_FILE,
                        mtimeMillis = attrs.lastModifiedTime().toMillis()
                    )
                )
                return FileVisitResult.CONTINUE
            }
        })

        return entries
    }

    private fun addSymlinkEntry(linkPath: Path, rel: String, out: MutableList<ReleaseArchiveEntry>) {
        val target = Files.readSymbolicLink(linkPath).toString().replace('\\', '/')
        val mtime = try {
            Files.getLastModifiedTime(linkPath, LinkOption.NOFOLLOW_LINKS).toMillis()
        } catch (_: Throwable) {
            System.currentTimeMillis()
        }
        out.add(
            ReleaseArchiveEntry(
                relativePath = rel,
                data = target.toByteArray(Charsets.UTF_8),
                isDirectory = false,
                isSymlink = true,
                symlinkTarget = target,
                posixMode = ReleaseArchiveEntry.MODE_SYMLINK,
                mtimeMillis = mtime
            )
        )
    }

    private fun normalizeMacEntries(
        distDir: File,
        rawEntries: List<ReleaseArchiveEntry>,
        metadata: ReleaseAppMetadata
    ): List<ReleaseArchiveEntry> {
        val hasExistingAppBundle = rawEntries.any { entry ->
            val seg = entry.normalizedPath.substringBefore('/')
            seg.endsWith(".app") && entry.normalizedPath.contains("/Contents/")
        } || distDir.listFiles()?.any { it.isDirectory && it.name.endsWith(".app") && File(it, "Contents").isDirectory } == true

        if (hasExistingAppBundle) {
            // Preserve the assembled <AppName>.app verbatim (Contents/MacOS, Contents/Helpers, Contents/Frameworks, symlinks, Info.plist)
            return rawEntries.map { entry ->
                val rel = entry.normalizedPath
                val isMacExecutable = !entry.isDirectory && !entry.isSymlink && (
                    rel.contains("/Contents/MacOS/") ||
                        rel.contains("/Contents/Helpers/") ||
                        rel.endsWith(".dylib", ignoreCase = true) ||
                        rel.endsWith(".so", ignoreCase = true) ||
                        rel.contains(".so.") ||
                        isBinaryHeader(entry.data)
                    )
                if (isMacExecutable && entry.posixMode != ReleaseArchiveEntry.MODE_EXEC) {
                    entry.copy(posixMode = ReleaseArchiveEntry.MODE_EXEC)
                } else {
                    entry
                }
            }
        }

        // Wrap standalone macOS files into <AppName>.app/Contents/MacOS/
        val bundleName = "${metadata.appName}.app"
        val now = System.currentTimeMillis()
        val wrapped = mutableListOf<ReleaseArchiveEntry>()
        wrapped.add(ReleaseArchiveEntry("$bundleName", isDirectory = true, posixMode = ReleaseArchiveEntry.MODE_DIR, mtimeMillis = now))
        wrapped.add(ReleaseArchiveEntry("$bundleName/Contents", isDirectory = true, posixMode = ReleaseArchiveEntry.MODE_DIR, mtimeMillis = now))
        wrapped.add(ReleaseArchiveEntry("$bundleName/Contents/MacOS", isDirectory = true, posixMode = ReleaseArchiveEntry.MODE_DIR, mtimeMillis = now))
        wrapped.add(ReleaseArchiveEntry("$bundleName/Contents/Resources", isDirectory = true, posixMode = ReleaseArchiveEntry.MODE_DIR, mtimeMillis = now))
        wrapped.add(
            ReleaseArchiveEntry(
                "$bundleName/Contents/PkgInfo",
                data = "APPL????".toByteArray(Charsets.US_ASCII),
                posixMode = ReleaseArchiveEntry.MODE_FILE,
                mtimeMillis = now
            )
        )
        wrapped.add(
            ReleaseArchiveEntry(
                "$bundleName/Contents/Info.plist",
                data = buildFallbackInfoPlist(metadata).toByteArray(Charsets.UTF_8),
                posixMode = ReleaseArchiveEntry.MODE_FILE,
                mtimeMillis = now
            )
        )
        for (entry in rawEntries) {
            val rel = entry.normalizedPath
            if (rel.isEmpty()) continue
            val targetRel = if (rel.startsWith("Contents/")) "$bundleName/$rel" else "$bundleName/Contents/MacOS/$rel"
            wrapped.add(entry.copy(relativePath = targetRel))
        }
        return wrapped
    }

    private fun normalizeWindowsEntries(
        rawEntries: List<ReleaseArchiveEntry>,
        metadata: ReleaseAppMetadata,
        packaging: GenericUiPackagingConfig
    ): List<ReleaseArchiveEntry> {
        if (!packaging.windows.patchPeResources) return rawEntries
        val expectedExe = "${metadata.executableName}.exe".lowercase()
        val mainIdx = rawEntries.indexOfFirst {
            !it.isDirectory && !it.isSymlink && it.normalizedPath.lowercase() == expectedExe
        }.takeIf { it >= 0 } ?: rawEntries.indexOfFirst {
            !it.isDirectory && !it.isSymlink && !it.normalizedPath.contains('/') && it.normalizedPath.lowercase().endsWith(".exe")
        }
        if (mainIdx < 0) return rawEntries

        val overrideIconPath = packaging.windows.icon?.trim()?.takeIf { it.isNotEmpty() }
        val iconFile = if (overrideIconPath != null) {
            val f = File(overrideIconPath)
            val resolved = if (f.isAbsolute || metadata.projectRootDir == null) f else File(metadata.projectRootDir, overrideIconPath)
            resolved.takeIf { it.isFile } ?: metadata.resolveIconFile(ReleaseTargetPlatform.WINDOWS)
        } else {
            metadata.resolveIconFile(ReleaseTargetPlatform.WINDOWS)
        }
        val icoBytes = PeResourceEditor.ensureMultiResIcoBytes(
            iconFile?.takeIf { it.isFile }?.readBytes(),
            metadata.projectRootDir
        )

        val targetEntry = rawEntries[mainIdx]
        val patchedData = PeResourceEditor.applyResources(
            exeBytes = targetEntry.data,
            iconBytes = icoBytes,
            productName = metadata.appName,
            fileDescription = metadata.description,
            fileVersion = metadata.version,
            companyName = metadata.vendor,
            legalCopyright = metadata.copyright,
            originalFilename = targetEntry.normalizedPath.substringAfterLast('/')
        )
        return rawEntries.mapIndexed { idx, entry ->
            if (idx == mainIdx) entry.copy(data = patchedData) else entry
        }
    }

    private fun buildFallbackInfoPlist(metadata: ReleaseAppMetadata): String {
        val esc = ReleaseBuilderSupport::xmlEscape
        return listOf(
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>",
            "<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">",
            "<plist version=\"1.0\">",
            "<dict>",
            "  <key>CFBundleDevelopmentRegion</key><string>en</string>",
            "  <key>CFBundleDisplayName</key><string>${esc(metadata.appName)}</string>",
            "  <key>CFBundleExecutable</key><string>${esc(metadata.executableName)}</string>",
            "  <key>CFBundleIdentifier</key><string>${esc(metadata.appId)}</string>",
            "  <key>CFBundleInfoDictionaryVersion</key><string>6.0</string>",
            "  <key>CFBundleName</key><string>${esc(metadata.appName)}</string>",
            "  <key>CFBundlePackageType</key><string>APPL</string>",
            "  <key>CFBundleShortVersionString</key><string>${esc(metadata.version)}</string>",
            "  <key>CFBundleVersion</key><string>${esc(metadata.version)}</string>",
            "  <key>LSApplicationCategoryType</key><string>${esc(metadata.macCategory)}</string>",
            "  <key>LSMinimumSystemVersion</key><string>${esc(metadata.macMinimumSystemVersion)}</string>",
            "  <key>NSHighResolutionCapable</key><true/>",
            "  <key>NSHumanReadableCopyright</key><string>${esc(metadata.copyright)}</string>",
            "</dict>",
            "</plist>\n"
        ).joinToString("\n")
    }

    private fun hasPosixExecutePermission(path: Path): Boolean {
        return try {
            val perms = Files.getPosixFilePermissions(path, LinkOption.NOFOLLOW_LINKS)
            PosixFilePermission.OWNER_EXECUTE in perms ||
                PosixFilePermission.GROUP_EXECUTE in perms ||
                PosixFilePermission.OTHERS_EXECUTE in perms
        } catch (_: Throwable) {
            try {
                path.toFile().canExecute()
            } catch (_: Throwable) {
                false
            }
        }
    }

    private fun isKnownExecutableOrSharedLib(
        relPath: String,
        fileName: String,
        data: ByteArray,
        secondaryExecutableNames: Set<String> = emptySet(),
        secondaryExecutableSuffixes: Set<String> = emptySet()
    ): Boolean {
        val lower = fileName.lowercase()
        val baseWithoutExt = lower.substringBeforeLast('.', lower)
        if (lower.endsWith(".exe") ||
            lower.endsWith(".sh") ||
            lower.endsWith(".kexe") ||
            lower.endsWith(".so") ||
            lower.contains(".so.") ||
            lower.endsWith(".dylib") ||
            secondaryExecutableSuffixes.any { suffix ->
                suffix.isNotEmpty() && (lower.endsWith(suffix) || baseWithoutExt.endsWith(suffix))
            } ||
            secondaryExecutableNames.any { nameToken ->
                nameToken.isNotEmpty() && lower.contains(nameToken)
            } ||
            relPath.contains("/Contents/Helpers/") ||
            relPath.contains("/Contents/MacOS/")
        ) {
            return true
        }
        return isBinaryHeader(data)
    }

    private fun isBinaryHeader(data: ByteArray): Boolean {
        if (data.size < 4) return false
        if (data[0] == 0x7F.toByte() && data[1] == 'E'.code.toByte() && data[2] == 'L'.code.toByte() && data[3] == 'F'.code.toByte()) return true
        if (data[0] == 'M'.code.toByte() && data[1] == 'Z'.code.toByte()) return true
        if (data[0] == '#'.code.toByte() && data[1] == '!'.code.toByte()) return true
        val le = ByteBuffer.wrap(data, 0, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
        return le == 0xFEEDFACFL || le == 0xFEEDFACEL || le == 0xCFFAEDFEL ||
            le == 0xCEFAEDFEL || le == 0xBEBAFECAL || le == 0xCAFEBABEL
    }
}
