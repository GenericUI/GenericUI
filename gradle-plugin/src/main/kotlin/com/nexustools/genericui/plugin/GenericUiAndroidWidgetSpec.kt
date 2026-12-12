package com.nexustools.genericui.plugin

import java.io.Serializable
import java.util.Objects

/**
 * Specification for an Android AppWidget `<receiver>` (`APPWIDGET_UPDATE`) and its generated
 * `res/xml/<widget>_info.xml` (`<appwidget-provider>`) metadata.
 */
open class GenericUiAndroidWidgetSpec(val providerClass: String) : Serializable {
    var minWidthDp: Int = 180
    var minHeightDp: Int = 110
    var updatePeriodMillis: Int = 86400000
    var previewImage: String? = null
    var initialLayout: String? = null
    var resizeMode: String = "horizontal|vertical"
    var widgetCategory: String = "home_screen"
    var descriptionRes: String? = null

    /** Returns an independent deep copy of this widget specification. */
    fun copySpec(): GenericUiAndroidWidgetSpec = GenericUiAndroidWidgetSpec(providerClass).also { copy ->
        copy.minWidthDp = minWidthDp
        copy.minHeightDp = minHeightDp
        copy.updatePeriodMillis = updatePeriodMillis
        copy.previewImage = previewImage
        copy.initialLayout = initialLayout
        copy.resizeMode = resizeMode
        copy.widgetCategory = widgetCategory
        copy.descriptionRes = descriptionRes
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as GenericUiAndroidWidgetSpec
        return providerClass == other.providerClass &&
            minWidthDp == other.minWidthDp &&
            minHeightDp == other.minHeightDp &&
            updatePeriodMillis == other.updatePeriodMillis &&
            previewImage == other.previewImage &&
            initialLayout == other.initialLayout &&
            resizeMode == other.resizeMode &&
            widgetCategory == other.widgetCategory &&
            descriptionRes == other.descriptionRes
    }

    override fun hashCode(): Int = Objects.hash(
        providerClass,
        minWidthDp,
        minHeightDp,
        updatePeriodMillis,
        previewImage,
        initialLayout,
        resizeMode,
        widgetCategory,
        descriptionRes
    )
}
