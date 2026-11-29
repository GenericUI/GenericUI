package com.nexustools.genericui.plugin.packaging.model

/**
 * Target CPU architectures supported by the GenericUI Release Packager.
 */
enum class ReleaseCpuArch(
    val id: String,
    val gradleTaskSuffix: String,
    val debArch: String,
    val rpmArch: String,
    val rpmArchNum: Int,
    val flatpakArch: String,
    val appImageArch: String,
    val msiTemplate: String,
    val is64Bit: Boolean
) {
    X64(
        id = "x64",
        gradleTaskSuffix = "X64",
        debArch = "amd64",
        rpmArch = "x86_64",
        rpmArchNum = 1,
        flatpakArch = "x86_64",
        appImageArch = "x86_64",
        msiTemplate = "x64;1033",
        is64Bit = true
    ),
    ARM64(
        id = "arm64",
        gradleTaskSuffix = "Arm64",
        debArch = "arm64",
        rpmArch = "aarch64",
        rpmArchNum = 19,
        flatpakArch = "aarch64",
        appImageArch = "aarch64",
        msiTemplate = "Arm64;1033",
        is64Bit = true
    ),
    X32(
        id = "x32",
        gradleTaskSuffix = "X32",
        debArch = "i386",
        rpmArch = "i686",
        rpmArchNum = 1,
        flatpakArch = "i386",
        appImageArch = "i686",
        msiTemplate = "Intel;1033",
        is64Bit = false
    ),
    ARM32(
        id = "arm32",
        gradleTaskSuffix = "Arm32",
        debArch = "armhf",
        rpmArch = "armv7hl",
        rpmArchNum = 12,
        flatpakArch = "arm",
        appImageArch = "armhf",
        msiTemplate = "Intel;1033",
        is64Bit = false
    );

    companion object {
        fun fromId(raw: String): ReleaseCpuArch? = when (raw.trim().lowercase()) {
            "x64", "amd64", "x86_64" -> X64
            "arm64", "aarch64" -> ARM64
            "x32", "ia32", "x86", "i386", "i686" -> X32
            "arm32", "arm", "armhf", "armv7", "armv7hl" -> ARM32
            else -> null
        }
    }
}
