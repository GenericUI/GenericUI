package com.nexustools.genericui.plugin.packaging.builders

import com.nexustools.genericui.plugin.packaging.codecs.GVariantCodec
import com.nexustools.genericui.plugin.packaging.model.ReleaseAppMetadata
import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseBuildRequest
import com.nexustools.genericui.plugin.packaging.model.ReleasePackageFormat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.TimeZone

/**
 * Packages a staged Linux application release into a Flatpak single-file bundle (`.flatpak`)
 * via [GVariantCodec] with OSTree static-delta superblock `(a{sv}aya(uayttay)a(yaytt))`,
 * INI `metadata`, AppStream `.metainfo.xml`, `.desktop`, and icon.
 */
class LinuxFlatpakBuilder : ReleaseFormatBuilder {
    override val format: ReleasePackageFormat = ReleasePackageFormat.LINUX_FLATPAK

    override fun build(
        request: ReleaseBuildRequest,
        entries: List<ReleaseArchiveEntry>,
        metadata: ReleaseAppMetadata
    ): File {
        val fpCfg = request.packagingConfig.linux.flatpak
        val flatpakArch = request.arch.flatpakArch
        val toolkitSuffix = request.toolkit?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.let { "-$it" } ?: ""
        val variantSuffix = if (request.variant.equals("development", ignoreCase = true)) "-dev" else ""
        val appId = metadata.appId
        val outFile = File(request.outputDir, "$appId$toolkitSuffix-${metadata.version}$variantSuffix-$flatpakArch.flatpak")

        val pkgSlug = ReleaseBuilderSupport.resolveLinuxSlug(request, metadata)
        val pngIcon = ReleaseBuilderSupport.resolvePngIconBytes(request, metadata, 256)
        val now = System.currentTimeMillis()

        val metadataIni = buildString {
            append("[Application]\n")
            append("name=").append(appId).append('\n')
            append("runtime=").append(fpCfg.runtime).append('/').append(flatpakArch).append('/').append(fpCfg.runtimeVersion).append('\n')
            append("sdk=").append(fpCfg.sdk).append('/').append(flatpakArch).append('/').append(fpCfg.runtimeVersion).append('\n')
            append("command=").append(metadata.executableName).append('\n')
            append('\n')
            append("[Context]\n")
            val shared = mutableListOf<String>()
            val sockets = mutableListOf<String>()
            val devices = mutableListOf<String>()
            val filesystems = mutableListOf<String>()
            for (arg in fpCfg.finishArgs) {
                when {
                    arg.startsWith("--share=") -> shared.add(arg.removePrefix("--share="))
                    arg.startsWith("--socket=") -> sockets.add(arg.removePrefix("--socket="))
                    arg.startsWith("--device=") -> devices.add(arg.removePrefix("--device="))
                    arg.startsWith("--filesystem=") -> filesystems.add(arg.removePrefix("--filesystem="))
                }
            }
            if (shared.isNotEmpty()) append("shared=").append(shared.joinToString(";")).append(";\n")
            if (sockets.isNotEmpty()) append("sockets=").append(sockets.joinToString(";")).append(";\n")
            if (devices.isNotEmpty()) append("devices=").append(devices.joinToString(";")).append(";\n")
            if (filesystems.isNotEmpty()) append("filesystems=").append(filesystems.joinToString(";")).append(";\n")
        }

        val categories = ReleaseBuilderSupport.resolveLinuxCategories(request, metadata)
        val desktopContent = ReleaseBuilderSupport.buildDesktopEntry(
            appName = metadata.appName,
            description = metadata.description,
            execCommand = "${metadata.executableName} %U",
            iconName = appId,
            categories = categories,
            mimeTypes = request.packagingConfig.linux.mimeTypes,
            wmClass = metadata.linuxStartupWmClass.ifBlank { metadata.executableName },
            terminal = metadata.linuxTerminal,
            extraLines = listOf("X-Flatpak=$appId")
        )
        val desktopBytes = desktopContent.toByteArray(Charsets.UTF_8)

        val dateStr = SimpleDateFormat("yyyy-MM-dd").apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date(now))
        val appdataXml = fpCfg.appstreamMetadata?.trim()?.takeIf { it.isNotEmpty() } ?: buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
            append("<component type=\"desktop-application\">\n")
            append("  <id>").append(ReleaseBuilderSupport.xmlEscape(appId)).append("</id>\n")
            append("  <name>").append(ReleaseBuilderSupport.xmlEscape(metadata.appName)).append("</name>\n")
            append("  <summary>").append(ReleaseBuilderSupport.xmlEscape(metadata.description.ifBlank { metadata.appName })).append("</summary>\n")
            append("  <metadata_license>CC0-1.0</metadata_license>\n")
            append("  <project_license>").append(ReleaseBuilderSupport.xmlEscape(metadata.license.ifBlank { "LicenseRef-proprietary" })).append("</project_license>\n")
            append("  <launchable type=\"desktop-id\">").append(ReleaseBuilderSupport.xmlEscape(appId)).append(".desktop</launchable>\n")
            append("  <releases>\n")
            append("    <release version=\"").append(ReleaseBuilderSupport.xmlEscape(metadata.version)).append("\" date=\"").append(dateStr).append("\"/>\n")
            append("  </releases>\n")
            append("</component>\n")
        }

        val bundleEntries = mutableListOf<ReleaseArchiveEntry>()
        for (entry in entries) {
            val rel = entry.normalizedPath
            if (rel.isEmpty()) continue
            bundleEntries.add(entry.copy(relativePath = "files/lib/$pkgSlug/$rel"))
        }

        val extraArgs = request.packagingConfig.linux.executableArgs
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .let { if (it.isNotEmpty()) " $it" else "" }
        val wrapperScript = "#!/bin/sh\nexec \"/app/lib/$pkgSlug/${metadata.executableName}\"$extraArgs \"\$@\"\n"
        bundleEntries.add(
            ReleaseArchiveEntry(
                relativePath = "files/bin/${metadata.executableName}",
                data = wrapperScript.toByteArray(Charsets.UTF_8),
                posixMode = ReleaseArchiveEntry.MODE_EXEC,
                mtimeMillis = now
            )
        )
        bundleEntries.add(
            ReleaseArchiveEntry(
                relativePath = "metadata",
                data = metadataIni.toByteArray(Charsets.UTF_8),
                posixMode = ReleaseArchiveEntry.MODE_FILE,
                mtimeMillis = now
            )
        )
        bundleEntries.add(
            ReleaseArchiveEntry(
                relativePath = "export/share/applications/$appId.desktop",
                data = desktopBytes,
                posixMode = ReleaseArchiveEntry.MODE_FILE,
                mtimeMillis = now
            )
        )
        bundleEntries.add(
            ReleaseArchiveEntry(
                relativePath = "export/share/icons/hicolor/256x256/apps/$appId.png",
                data = pngIcon,
                posixMode = ReleaseArchiveEntry.MODE_FILE,
                mtimeMillis = now
            )
        )
        bundleEntries.add(
            ReleaseArchiveEntry(
                relativePath = "files/share/metainfo/$appId.metainfo.xml",
                data = appdataXml.toByteArray(Charsets.UTF_8),
                posixMode = ReleaseArchiveEntry.MODE_FILE,
                mtimeMillis = now
            )
        )

        val flatpakBytes = GVariantCodec.buildFlatpakBundle(
            appId = appId,
            flatpakArch = flatpakArch,
            branch = fpCfg.branch,
            runtimeRepo = fpCfg.runtimeRepo,
            metadataIni = metadataIni,
            appdataXml = appdataXml,
            desktopFile = desktopBytes,
            iconPng = pngIcon,
            entries = bundleEntries
        )

        outFile.parentFile?.mkdirs()
        outFile.writeBytes(flatpakBytes)
        return outFile
    }
}
