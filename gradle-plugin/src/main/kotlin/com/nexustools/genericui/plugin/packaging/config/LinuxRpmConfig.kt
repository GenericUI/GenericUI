package com.nexustools.genericui.plugin.packaging.config

import java.io.Serializable

/**
 * RPM `.rpm` package configuration (`genericui { packaging { linux { rpm { ... } } } }`).
 */
open class LinuxRpmConfig : Serializable {
    /** RPM package release number (e.g. `"1"`). */
    var release: String = "1"

    /** RPM package group (e.g. `"Applications/Multimedia"` or `"Applications/System"`). */
    var group: String = "Applications/Productivity"

    /** RPM `Requires` dependencies. */
    var requires: List<String> = emptyList()

    /** Target installation prefix inside `.rpm` CPIO payload. */
    var installPrefix: String = "/opt"

    /** Optional packager string (`Name <email>`). Null derives from `vendor`. */
    var packager: String? = null

    /** Optional opt-in toggle to invoke `rpmbuild` on Linux hosts instead of pure-JVM RPM builder. */
    var useSystemRpmBuild: Boolean = false
}
