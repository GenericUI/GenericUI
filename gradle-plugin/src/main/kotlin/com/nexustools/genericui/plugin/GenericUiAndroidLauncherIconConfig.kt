package com.nexustools.genericui.plugin

import org.gradle.kotlin.dsl.GradleDsl
import java.util.Base64

/**
 * DSL configuration (`genericui { android { launcherIcon { ... } } }`) for Android adaptive
 * launcher icons, monochrome Android 13+ themed icons, and legacy `mipmap` density PNG assets.
 */
@GradleDsl
open class GenericUiAndroidLauncherIconConfig {
    var enabled: Boolean = true
    var source: String? = null
    var backgroundColor: String = "#FFFFFF"
    var backgroundColorNight: String? = null
    var backgroundDrawable: String? = null
    var foregroundInsetPercentExplicitlySet: Boolean = false
    var foregroundInsetPercent: Int = DEFAULT_FOREGROUND_INSET_PERCENT
        set(value) {
            field = value
            foregroundInsetPercentExplicitlySet = true
        }
    var monochrome: Boolean = true
    var monochromeSource: String? = null
        set(value) {
            field = value
            if (!value.isNullOrBlank()) {
                monochrome = true
            }
        }
    var roundIcon: Boolean = true
    var legacyPngs: Boolean = true

    /**
     * Serializes this configuration into a deterministic string for Gradle `@Input` tracking.
     */
    fun toSerializedString(): String = buildString {
        val effectiveMonochrome = monochrome || !monochromeSource.isNullOrBlank()
        append("v1|")
        append("enabled=").append(enabled).append('|')
        append("source=").append(encodeOptional(source)).append('|')
        append("backgroundColor=").append(encodeString(backgroundColor)).append('|')
        append("backgroundColorNight=").append(encodeOptional(backgroundColorNight)).append('|')
        append("backgroundDrawable=").append(encodeOptional(backgroundDrawable)).append('|')
        append("foregroundInsetPercent=").append(foregroundInsetPercent).append('|')
        append("foregroundInsetPercentExplicit=").append(foregroundInsetPercentExplicitlySet).append('|')
        append("monochrome=").append(effectiveMonochrome).append('|')
        append("monochromeSource=").append(encodeOptional(monochromeSource)).append('|')
        append("roundIcon=").append(roundIcon).append('|')
        append("legacyPngs=").append(legacyPngs)
    }

    companion object {
        const val DEFAULT_FOREGROUND_INSET_PERCENT: Int = 16
        const val DEFAULT_SHARED_FOREGROUND_INSET_PERCENT: Int = 27

        private val encoder: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()
        private val decoder: Base64.Decoder = Base64.getUrlDecoder()

        /**
         * Restores a [GenericUiAndroidLauncherIconConfig] previously serialized with
         * [toSerializedString], or returns default settings when [raw] is null/blank.
         */
        fun fromSerializedString(raw: String?): GenericUiAndroidLauncherIconConfig {
            val config = GenericUiAndroidLauncherIconConfig()
            val text = raw?.trim().orEmpty()
            if (text.isEmpty()) return config

            var parsedInset: Int? = null
            var parsedInsetExplicit: Boolean? = null
            val fields = text.split('|')
            for (token in fields) {
                val eqIdx = token.indexOf('=')
                if (eqIdx <= 0) continue
                val key = token.substring(0, eqIdx)
                val value = token.substring(eqIdx + 1)
                when (key) {
                    "enabled" -> config.enabled = value.toBooleanStrictOrNull() ?: true
                    "source" -> config.source = decodeOptional(value)
                    "backgroundColor" -> config.backgroundColor = decodeOptional(value) ?: "#FFFFFF"
                    "backgroundColorNight" -> config.backgroundColorNight = decodeOptional(value)
                    "backgroundDrawable" -> config.backgroundDrawable = decodeOptional(value)
                    "foregroundInsetPercent" -> {
                        val parsed = value.toIntOrNull() ?: DEFAULT_FOREGROUND_INSET_PERCENT
                        parsedInset = parsed
                        config.foregroundInsetPercent = parsed
                    }
                    "foregroundInsetPercentExplicit" -> {
                        parsedInsetExplicit = value.toBooleanStrictOrNull()
                    }
                    "monochrome" -> config.monochrome = value.toBooleanStrictOrNull() ?: true
                    "monochromeSource" -> config.monochromeSource = decodeOptional(value)
                    "roundIcon" -> config.roundIcon = value.toBooleanStrictOrNull() ?: true
                    "legacyPngs" -> config.legacyPngs = value.toBooleanStrictOrNull() ?: true
                }
            }
            if (parsedInsetExplicit != null) {
                config.foregroundInsetPercentExplicitlySet = parsedInsetExplicit
            } else if (parsedInset != null) {
                config.foregroundInsetPercentExplicitlySet = (parsedInset != DEFAULT_FOREGROUND_INSET_PERCENT)
            }
            return config
        }

        private fun encodeString(value: String): String =
            "b64:" + encoder.encodeToString(value.toByteArray(Charsets.UTF_8))

        private fun encodeOptional(value: String?): String {
            val trimmed = value?.trim()?.takeIf { it.isNotEmpty() } ?: return "null"
            return encodeString(trimmed)
        }

        private fun decodeOptional(raw: String): String? {
            if (raw == "null" || raw.isEmpty()) return null
            if (!raw.startsWith("b64:")) return raw
            return try {
                String(decoder.decode(raw.removePrefix("b64:")), Charsets.UTF_8)
                    .takeIf { it.isNotEmpty() }
            } catch (_: Throwable) {
                null
            }
        }
    }
}
