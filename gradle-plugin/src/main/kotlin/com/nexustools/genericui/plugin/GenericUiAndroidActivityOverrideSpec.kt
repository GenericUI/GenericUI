package com.nexustools.genericui.plugin

import java.util.Objects

/**
 * Per-fragment Android `<activity>` configuration override registered via
 * `genericui { android { manifest { activity("MyFragment") { ... } } } }`.
 */
open class GenericUiAndroidActivityOverrideSpec(
    val fragmentName: String
) : GenericUiAndroidActivityDefaultsSpec() {

    /** Returns an independent deep copy of this activity override spec. */
    fun copyOverride(): GenericUiAndroidActivityOverrideSpec =
        GenericUiAndroidActivityOverrideSpec(fragmentName).also { copyInto(it) }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (!super.equals(other)) return false
        other as GenericUiAndroidActivityOverrideSpec
        return fragmentName == other.fragmentName
    }

    override fun hashCode(): Int = Objects.hash(super.hashCode(), fragmentName)
}
