package com.nexustools.genericui.ide.model

import com.nexustools.knode.idea.model.KNodeExtensionModule

/**
 * Metadata descriptor for a GenericUI extension module discovered dynamically from
 * `META-INF/genericui/extensions/<id>.json` descriptors inside a GenericUI workspace or classpath.
 */
data class GenericUiExtensionDescriptor(
    val id: String,
    val dslMethodName: String,
    val dslAliases: List<String> = emptyList(),
    val category: String,
    val displayName: String,
    val description: String = "",
    val modulePath: String,
    val dslModulePath: String? = null,
    val alienModulePath: String? = null,
    val remoteModulePath: String? = null,
    val webviewModulePath: String? = null,
    val companionModules: Map<String, String> = emptyMap(),
    val activatesCompanionRole: String? = null,
    val requiredExtensions: List<String> = emptyList(),
    val requiredKNodeExtensions: List<String> = emptyList(),
    val supportedBackends: Set<GenericUiTargetBackend> = emptySet(),
    val enablesGraphicsConfig: Boolean = false,
    val enablesCanvas3dOptions: Boolean = false,
    val sortOrder: Int = 1000,
    val starterTemplates: List<GenericUiStarterTemplate> = emptyList(),
    val starterSnippets: List<GenericUiStarterSnippet> = emptyList(),
    val companionFiles: List<GenericUiCompanionFileTemplate> = emptyList()
) {
    /** True when this extension provides a companion `:dsl` Gradle module. */
    val hasDslModule: Boolean
        get() = !companionModuleForRole("dsl").isNullOrBlank()

    /** True when this extension provides a companion `:alien` Gradle module. */
    val hasAlienModule: Boolean
        get() = !companionModuleForRole("alien").isNullOrBlank()

    /** True when this extension provides a companion `:remote` Gradle module. */
    val hasRemoteModule: Boolean
        get() = !companionModuleForRole("remote").isNullOrBlank()

    /** True when this extension provides a companion `:webview` Gradle module. */
    val hasWebViewModule: Boolean
        get() = !companionModuleForRole("webview").isNullOrBlank()

    /** Resolves a companion module path for [role] (`"dsl"`, `"alien"`, `"remote"`, `"webview"`, etc.). */
    fun companionModuleForRole(role: String): String? {
        val normalizedRole = role.trim().lowercase()
        val fromMap = companionModules.entries
            .firstOrNull { it.key.trim().equals(normalizedRole, ignoreCase = true) }
            ?.value
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        if (fromMap != null) return fromMap
        return when (normalizedRole) {
            "dsl" -> dslModulePath?.trim()?.takeIf { it.isNotEmpty() }
            "alien" -> alienModulePath?.trim()?.takeIf { it.isNotEmpty() }
            "remote" -> remoteModulePath?.trim()?.takeIf { it.isNotEmpty() }
            "webview" -> webviewModulePath?.trim()?.takeIf { it.isNotEmpty() }
            else -> null
        }
    }

    /** Returns true if this extension module is supported when targeting [backend]. */
    fun isSupportedOn(backend: GenericUiTargetBackend): Boolean =
        supportedBackends.isEmpty() || backend in supportedBackends

    /** Returns true if at least one backend in [backends] supports this extension (or if [backends] is empty). */
    fun supportsAnyBackend(backends: Set<GenericUiTargetBackend>): Boolean =
        backends.isEmpty() || supportedBackends.isEmpty() || backends.any { it in supportedBackends }

    /** Returns all [GenericUiTargetBackend]s on which this extension is supported. */
    fun supportedBackendSet(): Set<GenericUiTargetBackend> =
        if (supportedBackends.isEmpty()) {
            GenericUiTargetBackend.entries.toCollection(LinkedHashSet())
        } else {
            supportedBackends.toCollection(LinkedHashSet())
        }

    /** Returns the [KNodeExtensionModule]s declared as required by this descriptor. */
    fun autoRequiredKNodeExtensions(): Set<KNodeExtensionModule> =
        requiredKNodeExtensions
            .mapNotNull { KNodeExtensionModule.findByIdOrNull(it) }
            .toCollection(LinkedHashSet())

    /** Converts this descriptor into a canonical [ExtensionSelection]. */
    fun toSelection(): ExtensionSelection = ExtensionSelection(
        extensionId = id,
        modulePath = modulePath,
        dslCallName = dslMethodName,
        enableDslCompanion = false,
        isCustom = false
    )

    /** Matches a DSL call identifier or alias (`dslMethodName`, `id`, or `dslAliases`). */
    fun matchesCallName(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        return dslMethodName.equals(trimmed, ignoreCase = true) ||
            id.equals(trimmed, ignoreCase = true) ||
            dslAliases.any { it.equals(trimmed, ignoreCase = true) }
    }

    /** Matches any known identifier, alias, primary module path, or companion module path. */
    fun matchesIdentifier(token: String): Boolean {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) return false
        if (matchesCallName(trimmed)) return true
        if (modulePath.equals(trimmed, ignoreCase = true)) return true
        if (dslModulePath?.equals(trimmed, ignoreCase = true) == true) return true
        if (alienModulePath?.equals(trimmed, ignoreCase = true) == true) return true
        if (remoteModulePath?.equals(trimmed, ignoreCase = true) == true) return true
        if (webviewModulePath?.equals(trimmed, ignoreCase = true) == true) return true
        return companionModules.values.any { it.equals(trimmed, ignoreCase = true) }
    }
}
