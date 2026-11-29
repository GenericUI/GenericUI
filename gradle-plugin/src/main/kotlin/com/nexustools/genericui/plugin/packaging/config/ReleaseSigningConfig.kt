package com.nexustools.genericui.plugin.packaging.config

import com.nexustools.genericui.plugin.packaging.model.ReleaseArtifactEntry
import java.io.File
import java.io.Serializable

/**
 * Optional post-package signing hook and external signing identity configuration
 * (`genericui { packaging { signing { ... } } }`).
 */
open class ReleaseSigningConfig : Serializable {
    /** Whether signing callbacks are active. */
    var enabled: Boolean = false

    /** Optional Windows Authenticode certificate subject/thumbprint or `signtool` command template. */
    var windowsSignCommand: String? = null

    /** Optional macOS Developer ID codesign identity. */
    var macCodesignIdentity: String? = null

    /** Optional Linux GPG key ID for `.deb`/`.rpm` signing. */
    var linuxGpgKeyId: String? = null

    /** Optional Kotlin callback invoked for every emitted release artifact. */
    @Transient
    var onPackageArtifact: ((ReleaseArtifactEntry, File) -> Unit)? = null

    fun onArtifact(handler: (ReleaseArtifactEntry, File) -> Unit) {
        enabled = true
        onPackageArtifact = handler
    }
}
