package com.nexustools.genericui.plugin

import com.nexustools.knode.gradle.KNodeAppConfig

/**
 * DSL configuration block (`genericui { app { ... } }`) for declaring core application identity
 * and metadata across all target platforms, extending [KNodeAppConfig] to synchronize shared
 * KNode identity metadata (`appId`, `appName`, `appVersion`, `generatedPackageName`, `description`, `vendor`).
 */
open class GenericUiAppConfig : KNodeAppConfig() {
    init {
        super.appId = ""
        super.appName = ""
        super.appVersion = "1.0.0"
        super.generatedPackageName = ""
    }

    /** Reverse-DNS application / bundle identifier (e.g. `"com.example.myapp"`). */
    var id: String = ""
        set(value) {
            field = value
            super.appId = value
        }

    override var appId: String
        get() = id.ifEmpty { super.appId }
        set(value) {
            id = value
            super.appId = value
        }

    /** Human-readable application display name (e.g. `"My App"`). */
    var name: String = ""
        set(value) {
            field = value
            super.appName = value
        }

    override var appName: String
        get() = name.ifEmpty { super.appName }
        set(value) {
            name = value
            super.appName = value
        }

    internal var versionExplicitlySet: Boolean = false

    /** Application version string (defaults to latest git tag when available, else `project.version` / `"1.0.0"`). */
    var version: String = "1.0.0"
        set(value) {
            field = value
            super.appVersion = value
            versionExplicitlySet = true
        }

    override var appVersion: String
        get() = version.ifEmpty { super.appVersion }
        set(value) {
            version = value
            super.appVersion = value
        }

    /** Optional build version string (overrides automatic git commit hash for `CFBundleVersion` / build metadata). */
    var buildVersion: String = ""

    /** When `true` (default) and [version] is not explicitly set, defaults app version to the latest git tag. */
    var useGitTagVersion: Boolean = true

    /** When `true` (default), automatically includes the short git commit hash on supported backends. */
    var includeGitHash: Boolean = true

    /** Root Kotlin package name for generated bootstrap, activity, and resource classes. */
    var packageName: String = ""
        set(value) {
            field = value
            super.generatedPackageName = value
        }

    override var generatedPackageName: String
        get() = packageName.ifEmpty { super.generatedPackageName }
        set(value) {
            packageName = value
            super.generatedPackageName = value
        }

    /**
     * Fallback generated package computed by [GenericUiGradlePlugin] (e.g., from `project.group`
     * or discovered `@MainAppFragment` package) when neither [packageName] nor
     * [generatedPackageName] was explicitly set.
     */
    internal var defaultGeneratedPackageName: String = ""

    override fun resolveGeneratedPackageName(): String {
        val explicit = super.generatedPackageName.trim()
        if (explicit.isNotEmpty()) {
            return if (explicit.endsWith(".generated")) explicit else "$explicit.generated"
        }
        val pkg = packageName.trim()
        if (pkg.isNotEmpty()) {
            return if (pkg.endsWith(".generated")) pkg else "$pkg.generated"
        }
        val fallback = defaultGeneratedPackageName.trim()
        if (fallback.isNotEmpty()) {
            return if (fallback.endsWith(".generated")) fallback else "$fallback.generated"
        }
        val sanitizedAppId = appId.trim().ifEmpty { "com.nexustools.genericui.app" }
        return if (sanitizedAppId.endsWith(".generated")) sanitizedAppId else "$sanitizedAppId.generated"
    }

    /** Summary description of the application. */
    override var description: String = ""

    /** Organization / publisher / vendor name. */
    override var vendor: String = ""

    /** Copyright notice string (e.g. `"Copyright © Katelyn Slater"`). */
    var copyright: String = ""

    /** Optional global stylesheet path (e.g. `"styles/main.scss"`) applied at application startup. */
    var styleSheet: String? = null

    /** Alias for [styleSheet]. */
    var globalStyleSheet: String?
        get() = styleSheet
        set(value) {
            styleSheet = value
        }
}
