package com.nexustools.genericui.plugin.packaging.config

import java.io.Serializable

/**
 * Debian `.deb` package configuration (`genericui { packaging { linux { deb { ... } } } }`).
 */
open class LinuxDebConfig : Serializable {
    /** Debian archive section (e.g. `"utils"`). */
    var section: String = "utils"

    /** Debian package priority (e.g. `"optional"`). */
    var priority: String = "optional"

    /** Package maintainer (`Name <email>`). Null derives from `vendor`. */
    var maintainer: String? = null

    /** Explicit Debian `Depends` packages. */
    var depends: List<String> = listOf("libc6")

    /** Optional Debian `Recommends` packages. */
    var recommends: List<String> = emptyList()

    /** Target installation prefix inside `.deb` data archive. */
    var installPrefix: String = "/opt"

    /** Optional opt-in toggle to use host `dpkg-deb` on Linux instead of the pure-JVM builder. */
    var useSystemDpkgDeb: Boolean = false
}
