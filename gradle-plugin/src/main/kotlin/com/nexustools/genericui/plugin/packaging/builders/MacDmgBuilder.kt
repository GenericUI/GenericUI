package com.nexustools.genericui.plugin.packaging.builders

import com.nexustools.genericui.plugin.packaging.codecs.DmgSplashImageRenderer
import com.nexustools.genericui.plugin.packaging.codecs.FinderDsStoreBuilder
import com.nexustools.genericui.plugin.packaging.codecs.HfsPlusVolumeBuilder
import com.nexustools.genericui.plugin.packaging.codecs.UdifDmgWriter
import com.nexustools.genericui.plugin.packaging.model.ReleaseAppMetadata
import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseBuildRequest
import com.nexustools.genericui.plugin.packaging.model.ReleasePackageFormat
import java.io.File

/**
 * Packages a staged macOS `.app` bundle into a mountable Apple UDIF `.dmg` disk image
 * (`<App>-<Ver>-mac-<arch>.dmg`) containing an HFS+ volume, real-icon splash background,
 * Finder `.DS_Store` icon-view layout, and `/Applications` symlink.
 */
class MacDmgBuilder : ReleaseFormatBuilder {
    override val format: ReleasePackageFormat = ReleasePackageFormat.MAC_DMG

    override fun build(
        request: ReleaseBuildRequest,
        entries: List<ReleaseArchiveEntry>,
        metadata: ReleaseAppMetadata
    ): File {
        val base = ReleaseBuilderSupport.resolveArtifactBaseName(request, metadata)
        val outFile = File(request.outputDir, "$base-mac-${request.arch.id}.dmg")
        val dmgCfg = request.packagingConfig.mac.dmg
        val volumeName = dmgCfg.volumeName?.trim()?.takeIf { it.isNotEmpty() }
            ?: "${metadata.appName} ${metadata.version}"

        // Discover top-level <AppName>.app name inside staged entries
        val appBundleName = entries.firstNotNullOfOrNull { entry ->
            val firstSegment = entry.normalizedPath.substringBefore('/')
            if (firstSegment.endsWith(".app")) firstSegment else null
        } ?: "${metadata.appName}.app"

        val iconFile = ReleaseBuilderSupport.resolveIconFile(request, metadata)
        val bgPng = DmgSplashImageRenderer.renderDmgBackgroundPng(
            dmgConfig = dmgCfg,
            appIconFile = iconFile,
            projectRootDir = metadata.projectRootDir,
            scale = 1
        )
        val bgPng2x = if (dmgCfg.background.generateRetina2x) {
            DmgSplashImageRenderer.renderDmgBackgroundPng(
                dmgConfig = dmgCfg,
                appIconFile = iconFile,
                projectRootDir = metadata.projectRootDir,
                scale = 2
            )
        } else {
            null
        }

        val dsStore = FinderDsStoreBuilder.buildDmgDsStore(
            appBundleName = appBundleName,
            backgroundRelPath = ".background/background.png",
            windowWidth = dmgCfg.windowWidth,
            windowHeight = dmgCfg.windowHeight,
            iconSize = dmgCfg.iconSize,
            gridSpacing = dmgCfg.gridSpacing,
            textSize = dmgCfg.textSize,
            appIconX = dmgCfg.appIconX,
            appIconY = dmgCfg.appIconY,
            applicationsX = dmgCfg.applicationsX,
            applicationsY = dmgCfg.applicationsY
        )

        val now = System.currentTimeMillis()
        val volumeEntries = mutableListOf<ReleaseArchiveEntry>()
        volumeEntries.addAll(entries)
        volumeEntries.add(
            ReleaseArchiveEntry(
                relativePath = "Applications",
                data = "/Applications".toByteArray(Charsets.UTF_8),
                isDirectory = false,
                isSymlink = true,
                symlinkTarget = "/Applications",
                posixMode = ReleaseArchiveEntry.MODE_SYMLINK,
                mtimeMillis = now
            )
        )
        volumeEntries.add(
            ReleaseArchiveEntry(
                relativePath = ".background",
                isDirectory = true,
                posixMode = ReleaseArchiveEntry.MODE_DIR,
                mtimeMillis = now
            )
        )
        volumeEntries.add(
            ReleaseArchiveEntry(
                relativePath = ".background/background.png",
                data = bgPng,
                posixMode = ReleaseArchiveEntry.MODE_FILE,
                mtimeMillis = now
            )
        )
        if (bgPng2x != null) {
            volumeEntries.add(
                ReleaseArchiveEntry(
                    relativePath = ".background/background@2x.png",
                    data = bgPng2x,
                    posixMode = ReleaseArchiveEntry.MODE_FILE,
                    mtimeMillis = now
                )
            )
        }
        volumeEntries.add(
            ReleaseArchiveEntry(
                relativePath = ".DS_Store",
                data = dsStore,
                posixMode = ReleaseArchiveEntry.MODE_FILE,
                mtimeMillis = now
            )
        )

        val hfsVolume = HfsPlusVolumeBuilder.buildVolume(volumeName, volumeEntries)
        val dmgBytes = UdifDmgWriter.buildDmgFromHfsVolume(hfsVolume, volumeName)

        outFile.parentFile?.mkdirs()
        outFile.writeBytes(dmgBytes)
        return outFile
    }
}
