package com.nexustools.genericui.plugin.packaging.config

import org.gradle.api.Action
import java.io.Serializable

/**
 * Linux release packaging configuration (`genericui { packaging { linux { ... } } }`).
 */
open class LinuxPackagingConfig : Serializable {
    /** Enabled Linux formats (`"deb"`, `"rpm"`, `"appimage"`, `"flatpak"`, `"tar.gz"`, `"zip"`). */
    var formats: List<String> = listOf("deb", "rpm", "appimage", "flatpak", "tar.gz", "zip")

    /** Target Linux CPU architectures (`"x64"`, `"arm64"`, `"x32"`, `"arm32"`). */
    var archs: List<String> = listOf("x64", "arm64")

    /** Target Linux UI toolkits (`"gtk"`, `"kde"`). */
    var toolkits: List<String> = listOf("gtk", "kde")

    /** Freedesktop `.desktop` categories (empty inherits `application.desktop.linuxCategories`). */
    var categories: List<String> = emptyList()

    /** Freedesktop MIME types advertised in the `.desktop` entry. */
    var mimeTypes: List<String> = emptyList()

    /** Optional `.png`/`.svg` icon path override for Linux packages. */
    var icon: String? = null

    /** Additional launcher CLI arguments appended in wrapper scripts. */
    var executableArgs: List<String> = emptyList()

    /** Explicit dependencies appended to `.deb` and `.rpm` metadata. */
    var dependencies: List<String> = emptyList()

    /** Debian `.deb` configuration. */
    val deb: LinuxDebConfig = LinuxDebConfig()

    /** Flatpak `.flatpak` configuration. */
    val flatpak: LinuxFlatpakConfig = LinuxFlatpakConfig()

    /** RPM `.rpm` configuration. */
    val rpm: LinuxRpmConfig = LinuxRpmConfig()

    /** AppImage `.AppImage` configuration. */
    val appImage: LinuxAppImageConfig = LinuxAppImageConfig()

    fun deb(action: Action<LinuxDebConfig>) {
        action.execute(deb)
    }

    fun deb(configure: LinuxDebConfig.() -> Unit) {
        deb.configure()
    }

    fun flatpak(action: Action<LinuxFlatpakConfig>) {
        action.execute(flatpak)
    }

    fun flatpak(configure: LinuxFlatpakConfig.() -> Unit) {
        flatpak.configure()
    }

    fun rpm(action: Action<LinuxRpmConfig>) {
        action.execute(rpm)
    }

    fun rpm(configure: LinuxRpmConfig.() -> Unit) {
        rpm.configure()
    }

    fun appImage(action: Action<LinuxAppImageConfig>) {
        action.execute(appImage)
    }

    fun appImage(configure: LinuxAppImageConfig.() -> Unit) {
        appImage.configure()
    }

    fun appimage(action: Action<LinuxAppImageConfig>) {
        appImage(action)
    }

    fun appimage(configure: LinuxAppImageConfig.() -> Unit) {
        appImage(configure)
    }
}
