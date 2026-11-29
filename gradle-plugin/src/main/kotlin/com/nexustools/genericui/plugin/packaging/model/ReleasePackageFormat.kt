package com.nexustools.genericui.plugin.packaging.model

/**
 * Supported release output package formats across Windows, macOS, and Linux.
 */
enum class ReleasePackageFormat(
    val id: String,
    val shortId: String,
    val gradleTaskSuffix: String,
    val fileExtension: String
) {
    WIN_MSI(id = "win-msi", shortId = "msi", gradleTaskSuffix = "Msi", fileExtension = "msi"),
    WIN_ZIP(id = "win-zip", shortId = "zip", gradleTaskSuffix = "Zip", fileExtension = "zip"),
    MAC_DMG(id = "mac-dmg", shortId = "dmg", gradleTaskSuffix = "Dmg", fileExtension = "dmg"),
    LINUX_DEB(id = "linux-deb", shortId = "deb", gradleTaskSuffix = "Deb", fileExtension = "deb"),
    LINUX_RPM(id = "linux-rpm", shortId = "rpm", gradleTaskSuffix = "Rpm", fileExtension = "rpm"),
    LINUX_APPIMAGE(
        id = "linux-appimage",
        shortId = "appimage",
        gradleTaskSuffix = "AppImage",
        fileExtension = "AppImage"
    ),
    LINUX_FLATPAK(
        id = "linux-flatpak",
        shortId = "flatpak",
        gradleTaskSuffix = "Flatpak",
        fileExtension = "flatpak"
    ),
    LINUX_TAR_GZ(
        id = "linux-tar-gz",
        shortId = "tar.gz",
        gradleTaskSuffix = "TarGz",
        fileExtension = "tar.gz"
    ),
    LINUX_ZIP(id = "linux-zip", shortId = "zip", gradleTaskSuffix = "Zip", fileExtension = "zip");

    companion object {
        fun fromId(raw: String, platform: ReleaseTargetPlatform? = null): ReleasePackageFormat? {
            return when (raw.trim().lowercase()) {
                "win-msi", "msi" -> WIN_MSI
                "win-zip" -> WIN_ZIP
                "mac-dmg", "dmg" -> MAC_DMG
                "linux-deb", "deb" -> LINUX_DEB
                "linux-rpm", "rpm" -> LINUX_RPM
                "linux-appimage", "appimage", "app-image" -> LINUX_APPIMAGE
                "linux-flatpak", "flatpak" -> LINUX_FLATPAK
                "linux-tar-gz", "linux-tar.gz", "tar.gz", "targz", "tgz" -> LINUX_TAR_GZ
                "linux-zip" -> LINUX_ZIP
                "zip" -> when (platform) {
                    ReleaseTargetPlatform.WINDOWS -> WIN_ZIP
                    ReleaseTargetPlatform.LINUX_GTK, ReleaseTargetPlatform.LINUX_KDE -> LINUX_ZIP
                    else -> WIN_ZIP
                }
                else -> null
            }
        }
    }
}
