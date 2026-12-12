package com.nexustools.genericui.plugin.packaging.config

import java.io.Serializable

/**
 * Linux Type 2 `.AppImage` bundle configuration (`genericui { packaging { linux { appImage { ... } } } }`).
 */
open class LinuxAppImageConfig : Serializable {
    /** Path to a real native AppImage Type 2 ELF runtime binary (required when building `.AppImage` bundles). */
    var runtimeStubPath: String? = null

    /** Optional custom `AppRun` script text; null generates a standard POSIX launcher script. */
    var customAppRunScript: String? = null

    /** SquashFS data block size (default 131072 = 128 KiB). */
    var squashFsBlockSize: Int = 131072

    /** Optional opt-in toggle to invoke host `mksquashfs` on Linux instead of pure-JVM `SquashFsWriter`. */
    var useSystemMksquashfs: Boolean = false
}
