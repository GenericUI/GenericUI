package com.nexustools.genericui.ide.generator

import com.nexustools.genericui.ide.model.ExtensionSelection
import com.nexustools.genericui.ide.model.GenericUiExtensionCatalog
import com.nexustools.genericui.ide.model.GenericUiExtensionDescriptor
import com.nexustools.genericui.ide.model.GenericUiProjectConfig
import com.nexustools.genericui.ide.model.GenericUiTargetBackend
import com.nexustools.knode.idea.generator.KNodeGradleScriptGenerator
import com.nexustools.knode.idea.model.KNodeProjectConfig

/**
 * Generates `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, and live
 * `genericui { ... }` DSL blocks (including embedded `knode { modules { ... }; extensions { ... } }`
 * via [KNodeGradleScriptGenerator]) based on metadata-driven [GenericUiExtensionCatalog] descriptors
 * and checkbox selections in IntelliJ IDEA.
 *
 * Strictly gates `graphics { ... }` and `swing { useLwjglGL; useVulkan }` options on whether
 * `:extensions:graphics:gpu` or `:extensions:graphics:canvas3d` is active, and preserves any
 * `custom(":...")` paths, configured extension blocks, and unknown extension statements verbatim.
 */
open class GenericUiGradleScriptGenerator(
    private val defaultCatalog: GenericUiExtensionCatalog = GenericUiExtensionCatalog.empty()
) : KNodeGradleScriptGenerator() {

    /**
     * Generates `settings.gradle.kts` linking the `lib/GenericUI` (and optional `lib/knode`) composite
     * builds both in `pluginManagement` and at the root level.
     */
    fun generateSettingsGradleKts(config: GenericUiProjectConfig): String = buildString {
        appendLine("rootProject.name = \"${config.projectName}\"")
        appendLine()
        appendLine("pluginManagement {")
        appendLine("    repositories {")
        appendLine("        google()")
        appendLine("        mavenCentral()")
        appendLine("        gradlePluginPortal()")
        appendLine("    }")
        appendLine("    fun realBuildDir(path: String): String = file(path).let { if (it.exists()) it.toPath().toRealPath().toString() else path }")
        appendLine("    includeBuild(realBuildDir(\"lib/GenericUI\"))")
        if (config.knodeLibPath.isNotBlank()) {
            appendLine("    includeBuild(realBuildDir(\"lib/knode\"))")
        }
        appendLine("}")
        appendLine()
        appendLine("plugins {")
        appendLine("    id(\"com.nexustools.genericui.settings\")")
        appendLine("}")
        appendLine()
        appendLine("dependencyResolutionManagement {")
        appendLine("    repositories {")
        appendLine("        google()")
        appendLine("        mavenCentral()")
        appendLine("    }")
        appendLine("}")
        appendLine()
        appendLine("fun realBuildDir(path: String): String = file(path).let { if (it.exists()) it.toPath().toRealPath().toString() else path }")
        appendLine("// Composite build link to GenericUI multiplatform UI framework")
        appendLine("includeBuild(realBuildDir(\"lib/GenericUI\"))")
        if (config.knodeLibPath.isNotBlank()) {
            appendLine("// Composite build link to KNode underlying runtime")
            appendLine("includeBuild(realBuildDir(\"lib/knode\"))")
        }
    }

    /**
     * Generates `gradle.properties` for a GenericUI multiplatform project.
     */
    fun generateGradleProperties(config: GenericUiProjectConfig): String = buildString {
        appendLine("org.gradle.jvmargs=-Xmx4g -Dfile.encoding=UTF-8")
        appendLine("kotlin.code.style=official")
        appendLine("kotlin.mpp.stability.nowarn=true")
        appendLine("kotlin.native.ignoreDisabledTargets=true")
        if (GenericUiTargetBackend.ANDROID in config.selectedBackends) {
            appendLine("android.useAndroidX=true")
            appendLine("android.nonTransitiveRClass=true")
        }
    }

    /**
     * Generates the `genericui { ... }` Gradle DSL block configuring `app`, `application`,
     * optional `window`, `theme`, `backends`, per-target Apple icons, gated `graphics`,
     * `extensions` (preserving `custom(...)`, configured blocks, and unknown statements),
     * embedded `knode { modules { ... }; extensions { ... } }` (via [KNodeGradleScriptGenerator]),
     * `styles`, and `testing` (`knode:jest` + `JestElectricRunner` via `:tests`).
     */
    fun generateGenericUiDslBlock(
        config: GenericUiProjectConfig,
        catalog: GenericUiExtensionCatalog? = null
    ): String = buildString {
        val resolvedCatalog = resolveCatalog(config, catalog)
        val backends = config.selectedBackends
        val resolvedExtensions = config.resolvedExtensions(resolvedCatalog)
        val graphicsSelected = config.isGraphicsPipelineSelected(resolvedCatalog)
        val canvas3dOptionsSelected = config.isCanvas3dOptionsSelected(resolvedCatalog)
        val swingCanvas3dActive = canvas3dOptionsSelected && (config.swingUseLwjglGL || config.swingUseVulkan)

        appendLine("genericui {")
        appendLine("    app {")
        appendLine("        id = \"${config.packageName}\"")
        appendLine("        name = \"${config.projectName}\"")
        appendLine("        version = \"1.0.0\"")
        appendLine("    }")
        appendLine("    application {")
        appendLine("        baseName = \"${config.projectName}\"")
        if (config.appleIcon.isNotBlank()) {
            appendLine("        appleIcon = \"${config.appleIcon}\"")
        }
        appendLine("    }")
        if (config.windowAlwaysOnTop || (config.windowAspectRatioWidth != null && config.windowAspectRatioHeight != null)) {
            appendLine("    window {")
            if (config.windowAlwaysOnTop) {
                appendLine("        alwaysOnTop = true")
            }
            if (config.windowAspectRatioWidth != null && config.windowAspectRatioHeight != null) {
                appendLine("        aspectRatio(${config.windowAspectRatioWidth}, ${config.windowAspectRatioHeight})")
            }
            appendLine("    }")
        }
        appendLine("    theme {")
        appendLine("        mode = \"${config.themeMode}\"")
        appendLine("    }")
        appendLine("    backends {")
        when {
            config.isAllExceptSwingSelected() -> {
                appendLine("        allExceptSwing()")
            }
            config.isDesktopExceptSwingSelected() -> {
                appendLine("        allNativeDesktop()")
            }
            config.isAllBackendsSelected() && !swingCanvas3dActive -> {
                appendLine("        all()")
            }
            else -> {
                for (backend in GenericUiTargetBackend.entries) {
                    if (backend in backends) {
                        if (backend == GenericUiTargetBackend.SWING && swingCanvas3dActive) {
                            appendLine("        swing {")
                            appendLine("            useLwjglGL = ${config.swingUseLwjglGL}")
                            appendLine("            useVulkan = ${config.swingUseVulkan}")
                            appendLine("        }")
                        } else {
                            appendLine("        ${backend.dslMethodName}()")
                        }
                    }
                }
            }
        }
        appendLine("    }")

        if (config.macIcon.isNotBlank()) {
            appendLine("    macos {")
            appendLine("        icon(\"${config.macIcon}\")")
            appendLine("    }")
        }
        if (config.iosIcon.isNotBlank()) {
            appendLine("    ios {")
            appendLine("        icon(\"${config.iosIcon}\")")
            appendLine("    }")
        }
        if (config.ipadosIcon.isNotBlank()) {
            appendLine("    ipados {")
            appendLine("        icon(\"${config.ipadosIcon}\")")
            appendLine("    }")
        }

        if (graphicsSelected && (config.bundleAngleOnWindows || config.bundleMoltenVkOnApple || config.bundleShaderc)) {
            appendLine("    graphics {")
            appendLine("        bundleAngleOnWindows = ${config.bundleAngleOnWindows}")
            appendLine("        bundleMoltenVkOnApple = ${config.bundleMoltenVkOnApple}")
            appendLine("        bundleShaderc = ${config.bundleShaderc}")
            appendLine("    }")
        }

        val extensionLines = buildExtensionDslLines(config, resolvedCatalog, resolvedExtensions)
        if (extensionLines.isNotEmpty()) {
            appendLine("    extensions {")
            for (line in extensionLines) {
                appendLine(line)
            }
            appendLine("    }")
        }

        val knodeModulesBlock = renderModulesBlock(
            modules = config.selectedExtraKNodeModules,
            lazyLoadModules = false,
            indent = "        "
        )
        val knodeExtensionsBlock = renderExtensionsBlock(
            extensions = config.selectedExtraKNodeExtensions,
            indent = "        "
        )
        appendLine("    knode {")
        appendLine(knodeModulesBlock)
        if (knodeExtensionsBlock.isNotEmpty()) {
            appendLine(knodeExtensionsBlock)
        }
        appendLine("    }")

        appendLine("    styles {")
        appendLine("        compileSass = ${config.compileSass}")
        if (config.compileSass && config.globalStyleSheet.isNotBlank()) {
            appendLine("        globalStyleSheet = \"${config.globalStyleSheet}\"")
        }
        appendLine("        sourceDir = \"src/commonMain/resources/styles\"")
        appendLine("    }")
        appendLine("    testing {")
        appendLine("        enabled = ${config.enableTesting}")
        appendLine("    }")
        append("}")
    }

    /**
     * Generates the complete `build.gradle.kts` file for a GenericUI project, relying entirely
     * on `id("com.nexustools.genericui")` and `genericui { ... }` without redundant `kotlin { ... }` boilerplate.
     */
    fun generateBuildGradleKts(
        config: GenericUiProjectConfig,
        catalog: GenericUiExtensionCatalog? = null
    ): String = buildString {
        appendLine("plugins {")
        appendLine("    kotlin(\"multiplatform\")")
        appendLine("    id(\"com.nexustools.genericui\")")
        appendLine("}")
        appendLine()
        appendLine("group = \"${config.packageName}\"")
        appendLine("version = \"0.1.0-SNAPSHOT\"")
        appendLine()
        appendLine(generateGenericUiDslBlock(config, catalog))
    }

    override fun generateSettingsGradleKts(config: KNodeProjectConfig): String =
        super.generateSettingsGradleKts(config)

    private fun resolveCatalog(
        config: GenericUiProjectConfig,
        explicitCatalog: GenericUiExtensionCatalog?
    ): GenericUiExtensionCatalog {
        if (explicitCatalog != null) return explicitCatalog
        if (config.genericUiLibPath.isNotBlank() || config.projectRootPath.isNotBlank()) {
            val discovered = config.discoverCatalog()
            if (!discovered.isEmpty()) return discovered
        }
        return if (defaultCatalog.isEmpty()) GenericUiExtensionCatalog.discover() else defaultCatalog
    }

    private fun buildExtensionDslLines(
        config: GenericUiProjectConfig,
        catalog: GenericUiExtensionCatalog,
        resolvedExtensions: Set<ExtensionSelection>
    ): List<String> {
        val lines = mutableListOf<String>()
        val emittedCustomPaths = LinkedHashSet<String>()

        for (sel in resolvedExtensions) {
            val desc = catalog.descriptorFor(sel)
            if (desc != null) {
                val configuredBlock = findConfiguredBlock(config.configuredExtensionBlocks, desc, sel)
                if (configuredBlock != null) {
                    configuredBlock.trimEnd().lines().forEach { lines.add("        $it") }
                } else {
                    lines.add("        ${desc.dslMethodName}()")
                }
            } else {
                val customPath = sel.modulePath.trim()
                if (customPath.isNotEmpty()) {
                    if (emittedCustomPaths.add(customPath.lowercase())) {
                        lines.add("        ${sel.renderGradleDslCall()}")
                    }
                } else {
                    val configuredBlock = config.configuredExtensionBlocks[sel.extensionId]
                        ?: config.configuredExtensionBlocks[sel.dslCallName]
                    if (configuredBlock != null) {
                        configuredBlock.trimEnd().lines().forEach { lines.add("        $it") }
                    } else if (sel.dslCallName.isNotBlank()) {
                        lines.add("        ${sel.dslCallName}()")
                    }
                }
            }
        }

        for (rawCustom in config.customExtensionPaths) {
            val normalizedCustom = ExtensionSelection.normalizeCustomModulePath(rawCustom)
            if (normalizedCustom.isEmpty()) continue
            val matchedDesc = catalog.find(normalizedCustom)
            val alreadyInResolved = matchedDesc != null && resolvedExtensions.any { sel ->
                catalog.descriptorFor(sel)?.modulePath.equals(matchedDesc.modulePath, ignoreCase = true)
            }
            if (!alreadyInResolved && emittedCustomPaths.add(normalizedCustom.lowercase())) {
                lines.add("        custom(\"$normalizedCustom\")")
            }
        }

        for (stmt in config.preservedExtensionStatements) {
            val trimmed = stmt.trimEnd()
            if (trimmed.isNotEmpty()) {
                trimmed.lines().forEach { lines.add("        $it") }
            }
        }
        return lines
    }

    private fun findConfiguredBlock(
        blocks: Map<String, String>,
        desc: GenericUiExtensionDescriptor,
        sel: ExtensionSelection
    ): String? {
        if (blocks.isEmpty()) return null
        return blocks[desc.id]
            ?: blocks[desc.dslMethodName]
            ?: blocks[desc.modulePath]
            ?: blocks[sel.extensionId]
            ?: blocks.entries.firstOrNull { (key, _) ->
                desc.matchesIdentifier(key) || sel.matchesIdOrPath(key)
            }?.value
    }
}
