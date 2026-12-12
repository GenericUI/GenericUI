package com.nexustools.genericui.component.media

import com.nexustools.genericui.component.content.ImageView
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.image.ImageLoader
import com.nexustools.genericui.resources.ResourceID

/**
 * Cross-platform image component (`<img>`) accepting a URL/path string or a compiled [ResourceID]
 * (`R.drawable.*` / `Resource.drawable.*`).
 */
open class Image(
    src: String = "",
    alt: String = "",
    objectFit: ObjectFit = ObjectFit.CONTAIN,
    placeholder: String = ""
) : ImageView(
    sourceUrl = src.ifEmpty { null },
    objectFit = objectFit,
    placeholderUrl = placeholder.ifEmpty { null }
) {
    init {
        if (alt.isNotEmpty()) {
            fallbackText = alt
        }
        if (placeholder.isNotEmpty() && placeholder != ImageLoader.DEFAULT_PLACEHOLDER_URI) {
            placeholderResourceId = null
        }
    }

    constructor(
        resId: ResourceID,
        alt: String = resId.name,
        placeholderResId: ResourceID? = com.nexustools.genericui.res.Resources.LOADING_IMAGE
    ) : this(
        src = "",
        alt = alt,
        placeholder = ""
    ) {
        this.resourceId = resId
        this.placeholderResourceId = placeholderResId
    }

    override fun setSource(resId: ResourceID) {
        super.setSource(resId)
    }

    fun setSource(url: String) {
        this.resourceId = null
        this.sourceUrl = url
    }
}
