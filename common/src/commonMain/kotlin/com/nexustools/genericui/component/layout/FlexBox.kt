package com.nexustools.genericui.component.layout

import com.nexustools.genericui.enums.bootstrap.DisplayMode
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.css.CssDisplay

open class FlexBox : Container("genericui:flexbox", "d-flex") {
    init {
        htmlTag = "genericui:flexbox"
        bootstrap.display = DisplayMode.FLEX
        style.display = CssDisplay.FLEX
    }

    var flexWrap: FlexWrap?
        get() = bootstrap.flexWrap ?: style.flexWrap
        set(value) {
            bootstrap.flexWrap = value
            style.flexWrap = value
        }
}
