package com.nexustools.genericui.plugin.packaging.model

/**
 * Target operating system and UI backend platforms supported by the GenericUI Release Packager.
 */
enum class ReleaseTargetPlatform(
    val id: String,
    val osSlug: String,
    val distDirName: String,
    val isLinux: Boolean = false
) {
    WINDOWS(id = "windows", osSlug = "win", distDirName = "windows"),
    MACOS(id = "mac", osSlug = "mac", distDirName = "mac"),
    LINUX_GTK(id = "linux-gtk", osSlug = "linux", distDirName = "linux-gtk", isLinux = true),
    LINUX_KDE(id = "linux-kde", osSlug = "linux", distDirName = "linux-kde", isLinux = true),
    SWING(id = "swing", osSlug = "swing", distDirName = "swing");

    companion object {
        fun fromId(raw: String): ReleaseTargetPlatform? = when (raw.trim().lowercase()) {
            "win", "windows" -> WINDOWS
            "mac", "macos", "osx", "darwin" -> MACOS
            "gtk", "linux-gtk", "linux_gtk" -> LINUX_GTK
            "kde", "linux-kde", "linux_kde" -> LINUX_KDE
            "swing", "jvm" -> SWING
            else -> null
        }
    }
}
