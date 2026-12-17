package com.nexustools.genericui.plugin

import java.io.Serializable

/**
 * Android size optimization & resource pruning DSL configuration
 * (`genericui { android { optimization { ... } } }` or per-variant `variant("production") { optimization { ... } }`).
 *
 * All nullable boolean flags default to `true` in production (`release`) builds and `false` in
 * development (`debug`) builds via their `effective*(isProduction)` helpers.
 */
open class GenericUiAndroidOptimizationConfig : Serializable {
    var minifyEnabled: Boolean? = null
    var shrinkResources: Boolean? = null
    var optimizeAapt2: Boolean? = null
    var stripDebugData: Boolean? = null
    var pruneUnreferencedResources: Boolean? = null
    var convertPngToWebp: Boolean = true
        set(value) {
            field = value
            convertPngToWebpExplicitlySet = true
        }
    internal var convertPngToWebpExplicitlySet: Boolean = false

    val locales: MutableList<String> = mutableListOf()
    val targetDensities: MutableList<String> = mutableListOf()
    val keepResources: MutableList<String> = mutableListOf()
    val proguardFiles: MutableList<String> = mutableListOf()

    /** Effective R8 minification state (`minifyEnabled ?: isProduction`). */
    fun effectiveMinify(isProduction: Boolean): Boolean = minifyEnabled ?: isProduction

    /** Effective resource shrinking state (`shrinkResources ?: isProduction`). */
    fun effectiveShrinkResources(isProduction: Boolean): Boolean = shrinkResources ?: isProduction

    /** Effective `aapt2 optimize` pass state (`optimizeAapt2 ?: isProduction`). */
    fun effectiveOptimizeAapt2(isProduction: Boolean): Boolean = optimizeAapt2 ?: isProduction

    /** Effective debug metadata / native `.so` symbol stripping state (`stripDebugData ?: isProduction`). */
    fun effectiveStripDebugData(isProduction: Boolean): Boolean = stripDebugData ?: isProduction

    /** Effective `R.` reachability asset pruning state (`pruneUnreferencedResources ?: isProduction`). */
    fun effectivePruneUnreferencedResources(isProduction: Boolean): Boolean = pruneUnreferencedResources ?: isProduction

    /** Adds one or more BCP-47 / Android locale qualifiers to retain (e.g. `"en"`, `"es"`). */
    fun locale(vararg values: String) {
        for (raw in values) {
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty() && trimmed !in locales) {
                locales.add(trimmed)
            }
        }
    }

    /** Adds one or more target screen densities (e.g. `"xhdpi"`, `"xxhdpi"`). */
    fun density(vararg values: String) {
        for (raw in values) {
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty() && trimmed !in targetDensities) {
                targetDensities.add(trimmed)
            }
        }
    }

    /** Adds one or more resource keep globs (e.g. `"drawable/hero_*"`, `"raw/config.json"`). */
    fun keepResource(vararg patterns: String) {
        for (raw in patterns) {
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty() && trimmed !in keepResources) {
                keepResources.add(trimmed)
            }
        }
    }

    /** Adds one or more ProGuard / R8 rule file paths (relative to project root or absolute). */
    fun proguardFile(vararg paths: String) {
        for (raw in paths) {
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty() && trimmed !in proguardFiles) {
                proguardFiles.add(trimmed)
            }
        }
    }

    /** Returns an independent deep copy of this optimization configuration. */
    fun copyConfig(): GenericUiAndroidOptimizationConfig {
        val copy = GenericUiAndroidOptimizationConfig()
        copy.minifyEnabled = minifyEnabled
        copy.shrinkResources = shrinkResources
        copy.optimizeAapt2 = optimizeAapt2
        copy.stripDebugData = stripDebugData
        copy.pruneUnreferencedResources = pruneUnreferencedResources
        copy.convertPngToWebp = convertPngToWebp
        copy.convertPngToWebpExplicitlySet = convertPngToWebpExplicitlySet
        copy.locales.addAll(locales)
        copy.targetDensities.addAll(targetDensities)
        copy.keepResources.addAll(keepResources)
        copy.proguardFiles.addAll(proguardFiles)
        return copy
    }

    /** Returns a new configuration with [overlay] overriding explicitly set fields and merging lists. */
    fun mergeWith(overlay: GenericUiAndroidOptimizationConfig?): GenericUiAndroidOptimizationConfig {
        val merged = copyConfig()
        if (overlay == null) return merged
        if (overlay.minifyEnabled != null) merged.minifyEnabled = overlay.minifyEnabled
        if (overlay.shrinkResources != null) merged.shrinkResources = overlay.shrinkResources
        if (overlay.optimizeAapt2 != null) merged.optimizeAapt2 = overlay.optimizeAapt2
        if (overlay.stripDebugData != null) merged.stripDebugData = overlay.stripDebugData
        if (overlay.pruneUnreferencedResources != null) merged.pruneUnreferencedResources = overlay.pruneUnreferencedResources
        if (overlay.convertPngToWebpExplicitlySet) {
            merged.convertPngToWebp = overlay.convertPngToWebp
            merged.convertPngToWebpExplicitlySet = true
        }
        overlay.locales.forEach { merged.locale(it) }
        overlay.targetDensities.forEach { merged.density(it) }
        overlay.keepResources.forEach { merged.keepResource(it) }
        overlay.proguardFiles.forEach { merged.proguardFile(it) }
        return merged
    }
}
