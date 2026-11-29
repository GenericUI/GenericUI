package com.nexustools.genericui.plugin.packaging.builders

import com.nexustools.genericui.plugin.packaging.codecs.MsiDatabaseBuilder
import com.nexustools.genericui.plugin.packaging.model.ReleaseAppMetadata
import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseBuildRequest
import com.nexustools.genericui.plugin.packaging.model.ReleasePackageFormat
import java.io.File

/**
 * Packages a staged Windows application release into `<App>-<Ver>-win-<arch>.msi` via [MsiDatabaseBuilder].
 */
class WindowsMsiBuilder : ReleaseFormatBuilder {
    override val format: ReleasePackageFormat = ReleasePackageFormat.WIN_MSI

    override fun build(
        request: ReleaseBuildRequest,
        entries: List<ReleaseArchiveEntry>,
        metadata: ReleaseAppMetadata
    ): File {
        val base = ReleaseBuilderSupport.resolveArtifactBaseName(request, metadata)
        val outFile = File(request.outputDir, "$base-win-${request.arch.id}.msi")

        val msiCfg = request.packagingConfig.windows.msi
        val installDir = msiCfg.installDir?.trim()?.takeIf { it.isNotEmpty() }
            ?: metadata.windowsInstallSubdir.trim().takeIf { it.isNotEmpty() }
            ?: metadata.appName
        val upgradeCode = msiCfg.upgradeCode?.trim()?.takeIf { it.isNotEmpty() }
            ?: metadata.windowsMsiUpgradeCode.trim().takeIf { it.isNotEmpty() }
            ?: MsiDatabaseBuilder.deterministicGuid("msi-upgrade:${metadata.appId}")
        val manufacturer = msiCfg.manufacturer?.trim()?.takeIf { it.isNotEmpty() }
            ?: metadata.vendor
        val icoBytes = ReleaseBuilderSupport.resolveIcoIconBytes(request, metadata)

        val files = entries
            .filter { !it.isDirectory && !it.isSymlink }
            .map { it.normalizedPath to it.data }

        val msiBytes = MsiDatabaseBuilder.buildMsi(
            productName = metadata.appName,
            productVersion = metadata.version,
            manufacturer = manufacturer,
            description = metadata.description,
            installPath = installDir,
            upgradeCode = upgradeCode,
            arch = request.arch,
            executableName = metadata.executableName,
            iconBuffer = icoBytes,
            createDesktopShortcut = msiCfg.createDesktopShortcut,
            createStartMenuShortcut = msiCfg.createStartMenuShortcut,
            perMachine = msiCfg.perMachine,
            compressCab = msiCfg.compressCab,
            welcomeTitle = msiCfg.welcomeTitle,
            welcomeDescription = msiCfg.welcomeDescription,
            licenseRtf = msiCfg.licenseRtf,
            helpLink = metadata.homepageUrl.ifBlank { "https://github.com/NexusTools" },
            files = files
        )

        outFile.parentFile?.mkdirs()
        outFile.writeBytes(msiBytes)
        return outFile
    }
}
