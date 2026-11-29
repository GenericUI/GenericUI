package com.nexustools.genericui.plugin.packaging.config

import java.io.Serializable

/**
 * Flatpak `.flatpak` bundle configuration (`genericui { packaging { linux { flatpak { ... } } } }`).
 */
open class LinuxFlatpakConfig : Serializable {
    /** Flatpak runtime ID (e.g. `"org.freedesktop.Platform"`). */
    var runtime: String = "org.freedesktop.Platform"

    /** Flatpak runtime version (e.g. `"24.08"`). */
    var runtimeVersion: String = "24.08"

    /** Flatpak SDK ID (e.g. `"org.freedesktop.Sdk"`). */
    var sdk: String = "org.freedesktop.Sdk"

    /** Flatpak branch (e.g. `"stable"`). */
    var branch: String = "stable"

    /** Runtime repository URL embedded in the Flatpak bundle. */
    var runtimeRepo: String = "https://dl.flathub.org/repo/flathub.flatpakrepo"

    /** Flatpak sandbox finish-args list. */
    var finishArgs: List<String> = listOf(
        "--share=ipc",
        "--share=network",
        "--socket=fallback-x11",
        "--socket=wayland",
        "--socket=pulseaudio",
        "--device=dri"
    )

    /** Optional AppStream metainfo XML override. */
    var appstreamMetadata: String? = null

    /** Optional opt-in toggle to shell out to `flatpak build-bundle` when running on Linux. */
    var useSystemFlatpakBuilder: Boolean = false
}
