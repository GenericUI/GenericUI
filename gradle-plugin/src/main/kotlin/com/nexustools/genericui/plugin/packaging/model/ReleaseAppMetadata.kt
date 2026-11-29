package com.nexustools.genericui.plugin.packaging.model

import java.io.File
import java.io.Serializable

/**
 * Resolved application metadata inherited from `GenericUiAppConfig`, `GenericUiDesktopConfig`,
 * `GenericUiApplicationConfig`, and Gradle `Project` fallbacks.
 */
data class ReleaseAppMetadata(
    val appId: String,
    val appName: String,
    val appSlug: String,
    val executableName: String,
    val version: String,
    val vendor: String,
    val description: String,
    val copyright: String,
    val license: String,
    val homepageUrl: String,
    val projectRootDir: File? = null,
    val iconFile: File? = null,
    val windowsIconFile: File? = null,
    val macIconFile: File? = null,
    val linuxIconFile: File? = null,
    val macCategory: String = "public.app-category.utilities",
    val macMinimumSystemVersion: String = "11.0",
    val linuxCategories: List<String> = listOf("Utility"),
    val linuxStartupWmClass: String = "",
    val linuxTerminal: Boolean = false,
    val windowsInstallSubdir: String = "",
    val windowsMsiUpgradeCode: String = ""
) : Serializable {
    fun resolveIconFile(platform: ReleaseTargetPlatform): File? = when (platform) {
        ReleaseTargetPlatform.WINDOWS -> windowsIconFile ?: iconFile
        ReleaseTargetPlatform.MACOS -> macIconFile ?: iconFile
        ReleaseTargetPlatform.LINUX_GTK, ReleaseTargetPlatform.LINUX_KDE -> linuxIconFile ?: iconFile
        ReleaseTargetPlatform.SWING -> iconFile
    }
}
