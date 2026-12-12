package com.nexustools.genericui.plugin

import java.io.Serializable
import java.util.Objects

/**
 * Android Auto manifest and `automotive_app_desc.xml` configuration
 * (`genericui { android { manifest { androidAuto { ... } } } }`).
 */
open class GenericUiAndroidAutoConfig : Serializable {
    internal val explicitFields: MutableSet<String> = linkedSetOf()

    var enabled: Boolean = false
        set(value) {
            field = value
            explicitFields.add("enabled")
        }

    var mediaBrowserService: String? = null
        set(value) {
            field = value
            explicitFields.add("mediaBrowserService")
        }

    val usesCapabilities: MutableSet<String> = linkedSetOf("media")

    /** Enables or disables an Android Auto `<uses name="..."/>` capability token cleanly. */
    fun capability(name: String, enabled: Boolean = true) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Android Auto capability name must not be blank." }
        explicitFields.add("usesCapabilities")
        if (enabled) {
            usesCapabilities.add(trimmed)
        } else {
            usesCapabilities.remove(trimmed)
        }
    }

    /** Replaces all Android Auto `<uses name="..."/>` capability tokens cleanly. */
    fun capabilities(vararg names: String) {
        explicitFields.add("usesCapabilities")
        usesCapabilities.clear()
        for (raw in names) {
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty()) {
                usesCapabilities.add(trimmed)
            }
        }
    }

    /** Merges explicit fields from [overlay] onto a copy of this configuration. */
    fun overlayWith(overlay: GenericUiAndroidAutoConfig): GenericUiAndroidAutoConfig =
        copySpec().apply {
            if ("enabled" in overlay.explicitFields) enabled = overlay.enabled
            if ("mediaBrowserService" in overlay.explicitFields || overlay.mediaBrowserService != null) {
                mediaBrowserService = overlay.mediaBrowserService
            }
            if ("usesCapabilities" in overlay.explicitFields) {
                usesCapabilities.clear()
                usesCapabilities.addAll(overlay.usesCapabilities)
                explicitFields.add("usesCapabilities")
            }
        }

    /** Returns an independent deep copy of this Android Auto configuration. */
    fun copySpec(): GenericUiAndroidAutoConfig = GenericUiAndroidAutoConfig().also { copy ->
        copy.enabled = enabled
        copy.mediaBrowserService = mediaBrowserService
        copy.usesCapabilities.clear()
        copy.usesCapabilities.addAll(usesCapabilities)
        copy.explicitFields.clear()
        copy.explicitFields.addAll(explicitFields)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as GenericUiAndroidAutoConfig
        return enabled == other.enabled &&
            mediaBrowserService == other.mediaBrowserService &&
            usesCapabilities == other.usesCapabilities
    }

    override fun hashCode(): Int =
        Objects.hash(enabled, mediaBrowserService, usesCapabilities)
}
