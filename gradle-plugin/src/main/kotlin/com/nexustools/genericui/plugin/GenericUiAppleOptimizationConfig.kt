package com.nexustools.genericui.plugin

import java.io.Serializable

/**
 * Apple (`ios`, `ipados`, `iosCommon`, `appleCommon`, `macos`) size optimization & resource pruning
 * DSL configuration (`genericui { ios { optimization { ... } } }`).
 *
 * All nullable boolean flags default to `true` in production (`Release`) builds and `false` in
 * development (`Debug`) builds via their `effective*(isProduction)` helpers.
 */
open class GenericUiAppleOptimizationConfig : Serializable {
    var stripSymbols: Boolean? = null
    var deadStrip: Boolean? = null
    var stripDebugData: Boolean? = null
    var pruneUnreferencedResources: Boolean? = null
    val keepResources: MutableList<String> = mutableListOf()
    var pureUiKitHost: Boolean = false
        set(value) {
            field = value
            pureUiKitHostExplicitlySet = true
        }
    internal var pureUiKitHostExplicitlySet: Boolean = false

    /** Effective binary/Swift symbol stripping state (`stripSymbols ?: isProduction`). */
    fun effectiveStripSymbols(isProduction: Boolean): Boolean = stripSymbols ?: isProduction

    /** Effective linker dead-code stripping state (`deadStrip ?: isProduction`). */
    fun effectiveDeadStrip(isProduction: Boolean): Boolean = deadStrip ?: isProduction

    /** Effective debug metadata stripping state (`stripDebugData ?: isProduction`). */
    fun effectiveStripDebugData(isProduction: Boolean): Boolean = stripDebugData ?: isProduction

    /** Effective Apple linkmap `R.` resource pruning state (`pruneUnreferencedResources ?: isProduction`). */
    fun effectivePruneUnreferencedResources(isProduction: Boolean): Boolean = pruneUnreferencedResources ?: isProduction

    /** Adds one or more resource keep globs (e.g. `"drawable/hero_*"`, `"raw/config.json"`). */
    fun keepResource(vararg patterns: String) {
        for (raw in patterns) {
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty() && trimmed !in keepResources) {
                keepResources.add(trimmed)
            }
        }
    }

    /** Returns an independent deep copy of this Apple optimization configuration. */
    fun copyConfig(): GenericUiAppleOptimizationConfig {
        val copy = GenericUiAppleOptimizationConfig()
        copy.stripSymbols = stripSymbols
        copy.deadStrip = deadStrip
        copy.stripDebugData = stripDebugData
        copy.pruneUnreferencedResources = pruneUnreferencedResources
        copy.keepResources.addAll(keepResources)
        copy.pureUiKitHost = pureUiKitHost
        copy.pureUiKitHostExplicitlySet = pureUiKitHostExplicitlySet
        return copy
    }

    /** Returns a new configuration with [overlay] overriding explicitly set fields and merging lists. */
    fun mergeWith(overlay: GenericUiAppleOptimizationConfig?): GenericUiAppleOptimizationConfig {
        val merged = copyConfig()
        if (overlay == null) return merged
        if (overlay.stripSymbols != null) merged.stripSymbols = overlay.stripSymbols
        if (overlay.deadStrip != null) merged.deadStrip = overlay.deadStrip
        if (overlay.stripDebugData != null) merged.stripDebugData = overlay.stripDebugData
        if (overlay.pruneUnreferencedResources != null) merged.pruneUnreferencedResources = overlay.pruneUnreferencedResources
        if (overlay.pureUiKitHostExplicitlySet) {
            merged.pureUiKitHost = overlay.pureUiKitHost
            merged.pureUiKitHostExplicitlySet = true
        }
        overlay.keepResources.forEach { merged.keepResource(it) }
        return merged
    }
}
