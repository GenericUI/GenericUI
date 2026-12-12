package com.nexustools.genericui.ide.model

/**
 * Metadata-driven selection reference for a GenericUI extension module or custom Gradle
 * subproject path (e.g. `":extensions:system:notifications"` or `":vendor:custom-ext"`).
 */
data class ExtensionSelection(
    val extensionId: String,
    val modulePath: String,
    val dslCallName: String = extensionId,
    val enableDslCompanion: Boolean = false,
    val isCustom: Boolean = false
) {
    /** Canonical lookup key preferring normalized [modulePath] when present, else normalized [extensionId]. */
    val canonicalKey: String
        get() {
            val path = modulePath.trim()
            return if (path.isNotEmpty()) path.lowercase() else extensionId.trim().lowercase()
        }

    /** Returns true if [token] matches this selection's [extensionId], [modulePath], or [dslCallName]. */
    fun matchesIdOrPath(token: String): Boolean {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) return false
        return extensionId.equals(trimmed, ignoreCase = true) ||
            modulePath.equals(trimmed, ignoreCase = true) ||
            dslCallName.equals(trimmed, ignoreCase = true)
    }

    /** Returns true if [other] refers to the same extension module or ID. */
    fun matches(other: ExtensionSelection): Boolean =
        canonicalKey == other.canonicalKey ||
            (extensionId.isNotBlank() && extensionId.equals(other.extensionId, ignoreCase = true)) ||
            (modulePath.isNotBlank() && modulePath.equals(other.modulePath, ignoreCase = true))

    /** Renders the Gradle `extensions { ... }` DSL call for this selection. */
    fun renderGradleDslCall(): String {
        val normalizedPath = modulePath.trim()
        return if (isCustom || dslCallName.isBlank()) {
            val targetPath = normalizedPath.ifEmpty { extensionId.trim() }
            if (enableDslCompanion) {
                "custom(\"$targetPath\", true)"
            } else {
                "custom(\"$targetPath\")"
            }
        } else {
            "${dslCallName.trim()}()"
        }
    }

    companion object {
        /** Creates an [ExtensionSelection] bound to a discovered [GenericUiExtensionDescriptor]. */
        fun forDescriptor(descriptor: GenericUiExtensionDescriptor): ExtensionSelection =
            ExtensionSelection(
                extensionId = descriptor.id,
                modulePath = descriptor.modulePath,
                dslCallName = descriptor.dslMethodName,
                enableDslCompanion = false,
                isCustom = false
            )

        /**
         * Creates an [ExtensionSelection] from an extension identifier or DSL name, enriching
         * with [catalog] metadata when available.
         */
        fun byId(
            extensionId: String,
            catalog: GenericUiExtensionCatalog? = null
        ): ExtensionSelection {
            val trimmed = extensionId.trim()
            val descriptor = catalog?.find(trimmed)
            if (descriptor != null) {
                return forDescriptor(descriptor)
            }
            return if (trimmed.startsWith(':')) {
                custom(trimmed)
            } else {
                ExtensionSelection(
                    extensionId = trimmed,
                    modulePath = "",
                    dslCallName = trimmed,
                    isCustom = false
                )
            }
        }

        /** Creates a custom module-path [ExtensionSelection] suitable for `custom(":...")` DSL emission. */
        fun custom(
            modulePath: String,
            enableDslCompanion: Boolean = false
        ): ExtensionSelection {
            val normalized = normalizeCustomModulePath(modulePath)
            val derivedId = normalized.trimStart(':').substringAfterLast(':').ifEmpty { normalized }
            return ExtensionSelection(
                extensionId = derivedId,
                modulePath = normalized,
                dslCallName = "",
                enableDslCompanion = enableDslCompanion,
                isCustom = true
            )
        }

        /** Normalizes a custom extension module path or coordinate string by trimming surrounding whitespace. */
        fun normalizeCustomModulePath(raw: String): String = raw.trim()
    }
}
