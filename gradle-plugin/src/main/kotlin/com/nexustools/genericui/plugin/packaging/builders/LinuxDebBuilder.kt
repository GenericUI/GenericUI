package com.nexustools.genericui.plugin.packaging.builders

import com.nexustools.genericui.plugin.packaging.codecs.PosixTarArchiveCodec
import com.nexustools.genericui.plugin.packaging.codecs.UnixArArchiveWriter
import com.nexustools.genericui.plugin.packaging.model.ReleaseAppMetadata
import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseBuildRequest
import com.nexustools.genericui.plugin.packaging.model.ReleasePackageFormat
import java.io.File
import java.security.MessageDigest

/**
 * Packages a staged Linux application release into a standard Debian `.deb` installer package
 * (`!<arch>\n` containing `debian-binary`, `control.tar.gz`, and `data.tar.gz`).
 */
class LinuxDebBuilder : ReleaseFormatBuilder {
    override val format: ReleasePackageFormat = ReleasePackageFormat.LINUX_DEB

    override fun build(
        request: ReleaseBuildRequest,
        entries: List<ReleaseArchiveEntry>,
        metadata: ReleaseAppMetadata
    ): File {
        val debCfg = request.packagingConfig.linux.deb
        val pkgSlug = ReleaseBuilderSupport.resolveLinuxSlug(request, metadata)
        val debArch = request.arch.debArch
        val variantSuffix = if (request.variant.equals("development", ignoreCase = true)) "-dev" else ""
        val outFile = File(request.outputDir, "${pkgSlug}_${metadata.version}${variantSuffix}_${debArch}.deb")

        val installPrefix = debCfg.installPrefix.trim('/').ifEmpty { "opt" }
        val installRoot = "./$installPrefix/$pkgSlug"
        val pngIcon = ReleaseBuilderSupport.resolvePngIconBytes(request, metadata, 256)
        val now = System.currentTimeMillis()

        val dataEntries = mutableListOf<ReleaseArchiveEntry>()
        for (entry in entries) {
            val rel = entry.normalizedPath
            if (rel.isEmpty()) continue
            dataEntries.add(entry.copy(relativePath = "$installRoot/$rel"))
        }

        val extraArgs = request.packagingConfig.linux.executableArgs
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .let { if (it.isNotEmpty()) " $it" else "" }
        val launcherScript = "#!/bin/sh\nexec \"/$installPrefix/$pkgSlug/${metadata.executableName}\"$extraArgs \"\$@\"\n"
        dataEntries.add(
            ReleaseArchiveEntry(
                relativePath = "./usr/bin/$pkgSlug",
                data = launcherScript.toByteArray(Charsets.UTF_8),
                posixMode = ReleaseArchiveEntry.MODE_EXEC,
                mtimeMillis = now
            )
        )

        val categories = ReleaseBuilderSupport.resolveLinuxCategories(request, metadata)
        val desktopContent = ReleaseBuilderSupport.buildDesktopEntry(
            appName = metadata.appName,
            description = metadata.description,
            execCommand = "/usr/bin/$pkgSlug %U",
            iconName = pkgSlug,
            categories = categories,
            mimeTypes = request.packagingConfig.linux.mimeTypes,
            wmClass = metadata.linuxStartupWmClass.ifBlank { metadata.executableName },
            terminal = metadata.linuxTerminal
        )
        dataEntries.add(
            ReleaseArchiveEntry(
                relativePath = "./usr/share/applications/$pkgSlug.desktop",
                data = desktopContent.toByteArray(Charsets.UTF_8),
                posixMode = ReleaseArchiveEntry.MODE_FILE,
                mtimeMillis = now
            )
        )
        dataEntries.add(
            ReleaseArchiveEntry(
                relativePath = "./usr/share/icons/hicolor/256x256/apps/$pkgSlug.png",
                data = pngIcon,
                posixMode = ReleaseArchiveEntry.MODE_FILE,
                mtimeMillis = now
            )
        )

        var totalBytes = 0L
        val md5Lines = mutableListOf<String>()
        val md5Digest = MessageDigest.getInstance("MD5")
        for (de in dataEntries) {
            if (!de.isDirectory && !de.isSymlink) {
                totalBytes += de.data.size
                val hex = md5Digest.digest(de.data).joinToString("") { "%02x".format(it.toInt() and 0xFF) }
                val cleanRel = de.relativePath.removePrefix("./")
                md5Lines.add("$hex  $cleanRel")
            }
        }
        val installedSizeKb = ((totalBytes + 1023L) / 1024L).coerceAtLeast(1L)

        val maintainer = debCfg.maintainer?.trim()?.takeIf { it.isNotEmpty() }
            ?: "${metadata.vendor} <support@${ReleaseBuilderSupport.sanitizeSlug(metadata.vendor)}.io>"
        val depends = (debCfg.depends + request.packagingConfig.linux.dependencies)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        val controlText = buildString {
            append("Package: ").append(pkgSlug).append('\n')
            append("Version: ").append(metadata.version).append('\n')
            append("Section: ").append(debCfg.section).append('\n')
            append("Priority: ").append(debCfg.priority).append('\n')
            append("Architecture: ").append(debArch).append('\n')
            if (depends.isNotEmpty()) {
                append("Depends: ").append(depends.joinToString(", ")).append('\n')
            }
            if (debCfg.recommends.isNotEmpty()) {
                append("Recommends: ").append(debCfg.recommends.joinToString(", ")).append('\n')
            }
            append("Installed-Size: ").append(installedSizeKb).append('\n')
            append("Maintainer: ").append(maintainer).append('\n')
            if (metadata.homepageUrl.isNotBlank()) {
                append("Homepage: ").append(metadata.homepageUrl).append('\n')
            }
            append("Description: ").append(metadata.appName).append('\n')
            append(' ').append(metadata.description.ifBlank { metadata.appName }.replace(Regex("\\r?\\n"), " ")).append('\n')
        }

        val postinst = buildString {
            append("#!/bin/sh\nset -e\n")
            append("chmod 0755 \"/$installPrefix/$pkgSlug/${metadata.executableName}\" 2>/dev/null || true\n")
            append("if command -v update-desktop-database >/dev/null 2>&1; then update-desktop-database -q /usr/share/applications || true; fi\n")
            append("exit 0\n")
        }
        val prerm = "#!/bin/sh\nset -e\nexit 0\n"

        val controlEntries = listOf(
            ReleaseArchiveEntry("./control", controlText.toByteArray(Charsets.UTF_8), posixMode = ReleaseArchiveEntry.MODE_FILE, mtimeMillis = now),
            ReleaseArchiveEntry("./md5sums", (md5Lines.joinToString("\n") + "\n").toByteArray(Charsets.UTF_8), posixMode = ReleaseArchiveEntry.MODE_FILE, mtimeMillis = now),
            ReleaseArchiveEntry("./postinst", postinst.toByteArray(Charsets.UTF_8), posixMode = ReleaseArchiveEntry.MODE_EXEC, mtimeMillis = now),
            ReleaseArchiveEntry("./prerm", prerm.toByteArray(Charsets.UTF_8), posixMode = ReleaseArchiveEntry.MODE_EXEC, mtimeMillis = now)
        )

        val controlTarGz = PosixTarArchiveCodec.encodeTarGz(controlEntries)
        val dataTarGz = PosixTarArchiveCodec.encodeTarGz(dataEntries)

        val ar = UnixArArchiveWriter()
        ar.addMember("debian-binary", "2.0\n".toByteArray(Charsets.US_ASCII), ReleaseArchiveEntry.MODE_FILE, now)
        ar.addMember("control.tar.gz", controlTarGz, ReleaseArchiveEntry.MODE_FILE, now)
        ar.addMember("data.tar.gz", dataTarGz, ReleaseArchiveEntry.MODE_FILE, now)

        outFile.parentFile?.mkdirs()
        outFile.writeBytes(ar.toByteArray())
        return outFile
    }
}
