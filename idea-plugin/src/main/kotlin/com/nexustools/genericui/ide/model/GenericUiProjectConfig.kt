package com.nexustools.genericui.ide.model

import com.nexustools.knode.idea.model.KNodeExtensionModule
import com.nexustools.knode.idea.model.KNodeProjectConfig
import com.nexustools.knode.idea.model.KNodeProjectTemplateType
import java.nio.file.Paths

/**
 * Immutable configuration model representing a new or existing `GenericUI` project,
 * its selected target backends, metadata-driven extension selections, custom module paths,
 * preserved `extensions { ... }` blocks/statements, embedded KNode extensions/modules,
 * Swing Canvas3D & GPU options, SASS settings, window defaults (`alwaysOnTop`, `aspectRatio`),
 * Apple icon overrides, and `:tests` (`knode:jest` + `JestElectricRunner`) config.
 */
data class GenericUiProjectConfig(
    val projectName: String,
    val packageName: String,
    val projectRootPath: String,
    val genericUiLibPath: String = GenericUiExtensionCatalog.defaultGenericUiLibPath(),
    val knodeLibPath: String = GenericUiExtensionCatalog.defaultKNodeLibPath(),
    val selectedBackends: Set<GenericUiTargetBackend> = GenericUiTargetBackend.defaultSelectedSet(),
    val selectedExtensions: Set<ExtensionSelection> = emptySet(),
    val customExtensionPaths: Set<String> = emptySet(),
    val configuredExtensionBlocks: Map<String, String> = emptyMap(),
    val preservedExtensionStatements: List<String> = emptyList(),
    val selectedExtraKNodeExtensions: Set<KNodeExtensionModule> = emptySet(),
    val selectedExtraKNodeModules: Set<String> = emptySet(),
    val templateId: String = GenericUiProjectTemplateType.STANDARD_FRAGMENT.id,
    val starterTemplate: GenericUiStarterTemplate? = null,
    val compileSass: Boolean = true,
    val swingUseLwjglGL: Boolean = true,
    val swingUseVulkan: Boolean = true,
    val bundleAngleOnWindows: Boolean = true,
    val bundleMoltenVkOnApple: Boolean = true,
    val bundleShaderc: Boolean = true,
    val themeMode: String = "auto",
    val globalStyleSheet: String = "styles/main.scss",
    val enableTesting: Boolean = true,
    val windowAlwaysOnTop: Boolean = false,
    val windowAspectRatioWidth: Int? = null,
    val windowAspectRatioHeight: Int? = null,
    val appleIcon: String = "",
    val macIcon: String = "",
    val iosIcon: String = "",
    val ipadosIcon: String = ""
) {
    /** Effective window aspect ratio (`width / height`), or `null` when unconstrained. */
    val windowAspectRatio: Double?
        get() = if (windowAspectRatioWidth != null && windowAspectRatioHeight != null && windowAspectRatioHeight > 0) {
            windowAspectRatioWidth.toDouble() / windowAspectRatioHeight.toDouble()
        } else {
            null
        }

    /** Discovers the [GenericUiExtensionCatalog] associated with this configuration's workspace and project directory. */
    fun discoverCatalog(): GenericUiExtensionCatalog {
        val projectPath = projectRootPath.trim().takeIf { it.isNotEmpty() }?.let { Paths.get(it) }
        return GenericUiExtensionCatalog.discover(
            genericUiLibPath = genericUiLibPath,
            projectRootDir = projectPath
        )
    }

    /** Combines [selectedExtensions] and [customExtensionPaths] without expanding transitive dependencies. */
    fun combinedSelectedExtensions(): Set<ExtensionSelection> {
        if (customExtensionPaths.isEmpty()) return selectedExtensions
        val combined = LinkedHashMap<String, ExtensionSelection>()
        for (sel in selectedExtensions) {
            combined[sel.canonicalKey] = sel
        }
        for (rawPath in customExtensionPaths) {
            val customSel = ExtensionSelection.custom(rawPath)
            if (customSel.modulePath.isNotEmpty()) {
                combined.putIfAbsent(customSel.canonicalKey, customSel)
            }
        }
        return combined.values.toCollection(LinkedHashSet())
    }

    /**
     * Returns [selectedExtensions] + [customExtensionPaths] expanded with all transitively required
     * extensions compatible with [selectedBackends].
     */
    fun resolvedExtensions(
        catalog: GenericUiExtensionCatalog = discoverCatalog()
    ): Set<ExtensionSelection> =
        catalog.resolveTransitive(combinedSelectedExtensions(), selectedBackends)

    /** Returns the resolved catalog [GenericUiExtensionDescriptor]s for this configuration. */
    fun resolvedExtensionDescriptors(
        catalog: GenericUiExtensionCatalog = discoverCatalog()
    ): List<GenericUiExtensionDescriptor> =
        catalog.resolveDescriptors(combinedSelectedExtensions(), selectedBackends)

    /**
     * Returns the ordered categorized Gradle module paths (including custom paths and active
     * companion submodules declared via catalog descriptors).
     */
    fun resolvedExtensionModulePaths(
        catalog: GenericUiExtensionCatalog = discoverCatalog()
    ): List<String> =
        catalog.resolveModulePaths(combinedSelectedExtensions(), selectedBackends)

    /** Returns true if an extension matching [idOrModulePath] is enabled (directly or transitively). */
    fun isExtensionSelected(
        idOrModulePath: String,
        catalog: GenericUiExtensionCatalog = discoverCatalog()
    ): Boolean {
        val trimmed = idOrModulePath.trim()
        if (trimmed.isEmpty()) return false
        val targetDesc = catalog.find(trimmed)
        return resolvedExtensions(catalog).any { sel ->
            sel.matchesIdOrPath(trimmed) ||
                (targetDesc != null && targetDesc.matchesIdentifier(sel.modulePath.ifBlank { sel.extensionId }))
        } || customExtensionPaths.any { it.equals(trimmed, ignoreCase = true) }
    }

    /**
     * True when `:extensions:graphics:gpu`, `:extensions:graphics:canvas3d`, or a descriptor
     * enabling the graphics pipeline is active.
     */
    fun isGraphicsPipelineSelected(
        catalog: GenericUiExtensionCatalog = discoverCatalog()
    ): Boolean = catalog.isGraphicsConfigActive(
        selected = selectedExtensions,
        customPaths = customExtensionPaths,
        backends = selectedBackends
    )

    /**
     * True when Swing Canvas3D GL / Vulkan sub-options should be enabled (gated on
     * `:extensions:graphics:gpu` or `:extensions:graphics:canvas3d`).
     */
    fun isCanvas3dOptionsSelected(
        catalog: GenericUiExtensionCatalog = discoverCatalog()
    ): Boolean = catalog.isCanvas3dOptionsActive(
        selected = selectedExtensions,
        customPaths = customExtensionPaths,
        backends = selectedBackends
    )

    /** Effective Swing LWJGL OpenGL / OpenGL ES toggle gated on Swing backend and GPU/Canvas3D selection. */
    fun effectiveSwingUseLwjglGL(catalog: GenericUiExtensionCatalog = discoverCatalog()): Boolean =
        GenericUiTargetBackend.SWING in selectedBackends &&
            isCanvas3dOptionsSelected(catalog) &&
            swingUseLwjglGL

    /** Effective Swing LWJGL Vulkan & MoltenVK toggle gated on Swing backend and GPU/Canvas3D selection. */
    fun effectiveSwingUseVulkan(catalog: GenericUiExtensionCatalog = discoverCatalog()): Boolean =
        GenericUiTargetBackend.SWING in selectedBackends &&
            isCanvas3dOptionsSelected(catalog) &&
            swingUseVulkan

    /** Effective Windows Google ANGLE bundling flag gated on GPU/Canvas3D selection. */
    fun effectiveBundleAngleOnWindows(catalog: GenericUiExtensionCatalog = discoverCatalog()): Boolean =
        isGraphicsPipelineSelected(catalog) && bundleAngleOnWindows

    /** Effective Apple MoltenVK bundling flag gated on GPU/Canvas3D selection. */
    fun effectiveBundleMoltenVkOnApple(catalog: GenericUiExtensionCatalog = discoverCatalog()): Boolean =
        isGraphicsPipelineSelected(catalog) && bundleMoltenVkOnApple

    /** Effective Shaderc SPIR-V bundling flag gated on GPU/Canvas3D selection. */
    fun effectiveBundleShaderc(catalog: GenericUiExtensionCatalog = discoverCatalog()): Boolean =
        isGraphicsPipelineSelected(catalog) && bundleShaderc

    /** Resolves the active [GenericUiStarterTemplate] from [starterTemplate], [catalog], or core templates. */
    fun resolveTemplate(
        catalog: GenericUiExtensionCatalog = discoverCatalog()
    ): GenericUiStarterTemplate {
        val explicit = starterTemplate
        if (explicit != null && explicit.id.equals(templateId, ignoreCase = true)) {
            return explicit
        }
        return catalog.findTemplateById(templateId)
            ?: GenericUiProjectTemplateType.fromId(templateId)?.toStarterTemplate()
            ?: GenericUiProjectTemplateType.STANDARD_FRAGMENT.toStarterTemplate()
    }

    /**
     * Returns the map of KNode extension modules automatically required by GenericUI core and the
     * currently enabled catalog descriptors to human-readable requirement reasons.
     */
    fun autoRequiredKNodeExtensionReasons(
        catalog: GenericUiExtensionCatalog = discoverCatalog()
    ): Map<KNodeExtensionModule, Set<String>> {
        val reasons = linkedMapOf<KNodeExtensionModule, LinkedHashSet<String>>()
        fun addReason(ext: KNodeExtensionModule, reason: String) {
            reasons.getOrPut(ext) { linkedSetOf() }.add(reason)
        }
        addReason(KNodeExtensionModule.BINARY_CODECS, "GenericUI Core (:common)")
        for (desc in resolvedExtensionDescriptors(catalog)) {
            for (knodeExt in desc.autoRequiredKNodeExtensions()) {
                addReason(knodeExt, "GenericUI ${desc.displayName}")
            }
        }
        return reasons
    }

    /**
     * Returns the set of [KNodeExtensionModule]s automatically required by GenericUI core
     * (`BINARY_CODECS`) and active catalog extension descriptors.
     */
    fun autoRequiredKNodeExtensions(
        catalog: GenericUiExtensionCatalog = discoverCatalog()
    ): Set<KNodeExtensionModule> =
        KNodeExtensionModule.expandDependencies(autoRequiredKNodeExtensionReasons(catalog).keys)

    /**
     * Returns all active KNode extensions combining [autoRequiredKNodeExtensions] and user-selected
     * [selectedExtraKNodeExtensions].
     */
    fun resolvedKNodeExtensions(
        catalog: GenericUiExtensionCatalog = discoverCatalog()
    ): Set<KNodeExtensionModule> =
        KNodeExtensionModule.expandDependencies(autoRequiredKNodeExtensions(catalog) + selectedExtraKNodeExtensions)

    /**
     * Returns all active built-in Node.js modules combining GenericUI's core modules with
     * [selectedExtraKNodeModules].
     */
    fun resolvedKNodeModules(): Set<String> =
        (CORE_KNODE_MODULES + selectedExtraKNodeModules).toCollection(LinkedHashSet())

    /**
     * Bridges this GenericUI configuration into an equivalent [KNodeProjectConfig] with
     * `lazyLoadModules = false` enforced for consumer applications.
     */
    fun toKNodeConfig(
        catalog: GenericUiExtensionCatalog = discoverCatalog()
    ): KNodeProjectConfig = KNodeProjectConfig(
        projectName = projectName,
        appId = packageName,
        appName = projectName,
        appVersion = "1.0.0",
        baseName = projectName,
        packageName = packageName,
        knodeVersion = "0.1.0-SNAPSHOT",
        templateType = if (selectedBackends.any { it.isMobile } && selectedBackends.none { it.isDesktop }) {
            KNodeProjectTemplateType.MOBILE_BRIDGE
        } else {
            KNodeProjectTemplateType.MULTIPLATFORM_SERVER
        },
        selectedBackends = selectedBackends.map { it.toKNodeBackend() }.toCollection(LinkedHashSet()),
        selectedModules = resolvedKNodeModules(),
        selectedExtensions = resolvedKNodeExtensions(catalog),
        lazyLoadModules = false,
        useLocalCompositeKNode = knodeLibPath.isNotBlank(),
        localKNodePath = "lib/knode"
    )

    /** True if any non-web system backend is selected (requiring `:system`). */
    fun requiresSystemModule(): Boolean =
        selectedBackends.any { it.isSystem }

    /** True if any JVM / ART backend (`swing`, `android`) is selected (requiring `:jvm`). */
    fun requiresJvmModule(): Boolean =
        selectedBackends.any { it.isJvm }

    /** True if any Apple backend (`macos`, `ios`, `ipados`) is selected (requiring `:apple`). */
    fun requiresAppleModule(): Boolean =
        selectedBackends.any { it.isApple }

    /** True if any desktop backend (`windows`, `macos`, `gtk`, `kde`, `swing`) is selected (requiring `:desktop`). */
    fun requiresDesktopModule(): Boolean =
        selectedBackends.any { it.isDesktop }

    /** True if any native desktop backend (`windows`, `macos`, `gtk`, `kde`) is selected. */
    fun requiresSharedDesktop(): Boolean =
        selectedBackends.any { it.isNativeDesktop }

    /** True if any mobile backend (`android`, `ios`, `ipados`) is selected (requiring `:mobile`). */
    fun requiresSharedMobile(): Boolean =
        selectedBackends.any { it.isMobile }

    /** True if the web backend (`web`) is selected (requiring `:web`). */
    fun requiresWebModule(): Boolean =
        GenericUiTargetBackend.WEB in selectedBackends

    /** Returns the consolidated core Gradle module paths (`:common`, `:system`, `:jvm`, `:apple`, `:desktop`, `:mobile`, `:web`, and `:tests`). */
    fun requiredCoreModules(): Set<String> =
        GenericUiTargetBackend.requiredCoreModulesFor(selectedBackends, includeTests = enableTesting)

    /** True if the selected backend set matches `allExceptSwing()`. */
    fun isAllExceptSwingSelected(): Boolean =
        selectedBackends == GenericUiTargetBackend.allExceptSwingSet()

    /** True if the selected backend set matches `allNativeDesktop()` / `allDesktopExceptSwing()`. */
    fun isDesktopExceptSwingSelected(): Boolean =
        selectedBackends == GenericUiTargetBackend.desktopExceptSwingSet()

    /** True if all 9 backends are selected (`all()`). */
    fun isAllBackendsSelected(): Boolean =
        selectedBackends == GenericUiTargetBackend.allSet()

    companion object {
        val CORE_KNODE_MODULES: Set<String> = linkedSetOf(
            "fs",
            "path",
            "http",
            "https",
            "dgram",
            "net",
            "tls",
            "crypto",
            "zlib",
            "dns",
            "url"
        )
    }
}
