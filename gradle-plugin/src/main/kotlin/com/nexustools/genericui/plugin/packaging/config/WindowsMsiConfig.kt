package com.nexustools.genericui.plugin.packaging.config

import org.gradle.api.Action
import java.io.Serializable

/**
 * Windows Installer (`.msi`) wizard, shortcuts, directory, and cabinet compression settings
 * (`genericui { packaging { windows { msi { ... } } } }`).
 */
open class WindowsMsiConfig : Serializable {
    /** Subdirectory inside Program Files (or LocalAppData), e.g. `"NexusTools\\MyApp"`. Null inherits desktop/app name. */
    var installDir: String? = null

    /** Deterministic or explicit MSI UpgradeCode GUID. Null derives UUIDv5 from `appId`. */
    var upgradeCode: String? = null

    /** True installs into `ProgramFiles64Folder`/`ProgramFilesFolder`; false uses `LocalAppDataFolder`. */
    var perMachine: Boolean = true

    /** Whether to create a Desktop shortcut for the main executable. */
    var createDesktopShortcut: Boolean = true

    /** Whether to create a Start Menu shortcut for the main executable. */
    var createStartMenuShortcut: Boolean = true

    /** Whether to compress `#media1.cab` using MSZIP (RFC 1951 raw DEFLATE per 32KB block). */
    var compressCab: Boolean = true

    /** Optional custom title shown on `WelcomeDlg`. */
    var welcomeTitle: String? = null

    /** Optional custom description text shown on `WelcomeDlg`. */
    var welcomeDescription: String? = null

    /** Optional custom RTF/text EULA displayed on an optional License agreement step. */
    var licenseRtf: String? = null

    /** Optional manufacturer override (defaults to `app.vendor` / `desktop.vendor`). */
    var manufacturer: String? = null

    /** Optional legal copyright override. */
    var copyright: String? = null
}
