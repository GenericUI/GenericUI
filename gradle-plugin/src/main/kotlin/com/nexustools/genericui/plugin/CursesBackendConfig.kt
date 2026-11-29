package com.nexustools.genericui.plugin

/**
 * Configuration block for the `:curses` (ANSI / VT Terminal UI) backend.
 *
 * By default, `:curses` runs across JVM (`jvm`), Linux (`linuxX64`, `linuxArm64`),
 * macOS (`macosArm64`), and Windows (`mingwX64`) using pure platform VT/Console APIs
 * with zero external native `libncurses` dependencies.
 */
open class CursesBackendConfig {
    /** Whether the `:curses` backend is enabled for this project. */
    var enabled: Boolean = false

    /** Enable the JVM (`jvm`) Curses target (`developmentCursesJvm`, `productionCursesJvm`). */
    var enableJvm: Boolean = true

    /** Enable the Linux x64 (`linuxX64`) native Curses target. */
    var enableLinuxX64: Boolean = true

    /** Enable the Linux ARM64 (`linuxArm64`) native Curses target. */
    var enableLinuxArm64: Boolean = true

    /** Enable the macOS ARM64 (`macosArm64`) native Curses target. */
    var enableMacosArm64: Boolean = true

    /** Enable the Windows x64 (`mingwX64`) Console VT native Curses target. */
    var enableMingwX64: Boolean = true

    /**
     * Convenience helper enabling headless test/driver mode defaults in generated launchers.
     */
    var defaultHeadless: Boolean = false

    fun enableAllTargets() {
        enabled = true
        enableJvm = true
        enableLinuxX64 = true
        enableLinuxArm64 = true
        enableMacosArm64 = true
        enableMingwX64 = true
    }

    fun jvmOnly() {
        enabled = true
        enableJvm = true
        enableLinuxX64 = false
        enableLinuxArm64 = false
        enableMacosArm64 = false
        enableMingwX64 = false
    }

    fun nativeOnly() {
        enabled = true
        enableJvm = false
        enableLinuxX64 = true
        enableLinuxArm64 = true
        enableMacosArm64 = true
        enableMingwX64 = true
    }
}
