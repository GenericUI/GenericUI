package com.nexustools.genericui.component.action

import com.nexustools.genericui.enums.bootstrap.BootstrapSize
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.resources.ResourceID

/**
 * Compact icon-only action button supporting both string icon identifiers and typed `R.drawable.*` / `RC.drawable.*` [ResourceID]s.
 */
class IconButton(
    icon: String,
    tooltipText: String? = null,
    type: BootstrapType = BootstrapType.SECONDARY,
    size: BootstrapSize = BootstrapSize.SM
) : Button(
    text = "",
    icon = icon,
    type = type,
    size = size,
    outline = true,
    classPrefix = "btn btn-icon"
) {
    constructor(
        iconRes: ResourceID,
        tooltipText: String? = null,
        type: BootstrapType = BootstrapType.SECONDARY,
        size: BootstrapSize = BootstrapSize.SM
    ) : this(
        icon = "",
        tooltipText = tooltipText,
        type = type,
        size = size
    ) {
        this.icon = null
        this.iconRes = iconRes
    }

    init {
        if (icon.isNotEmpty()) {
            this.icon = icon
        }
        this.tooltipText = tooltipText
    }
}
