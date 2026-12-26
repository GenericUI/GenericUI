package com.nexustools.genericui.component.form

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.DropdownButton
import com.nexustools.genericui.component.action.IconButton
import com.nexustools.genericui.component.action.SplitDropdownButton
import com.nexustools.genericui.component.action.ToggleButton
import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.css.CssDisplay
import com.nexustools.genericui.nativeimpl.layout.ContainerNativeImpl
import com.nexustools.genericui.style.css.CssLength

/**
 * Bootstrap input group container (`<div class="input-group">`) for prepending/appending
 * addons, labels, or buttons to a [TextField] or [Select].
 */
class InputGroup : AbstractContainer() {
    init {
        htmlTag = "genericui:inputgroup"
        style.display = CssDisplay.FLEX
        style.flexDirection = FlexDirection.ROW
        style.flexWrap = FlexWrap.NOWRAP
        style.alignItems = AlignItems.STRETCH
        style.width = CssLength.percent(100f)
    }

    override fun addChild(child: AbstractComponent, index: Int) {
        when (child) {
            is TextField, is Select -> {
                if (child.style.width == null && child.style.flexGrow == null) {
                    child.style.flexGrow = 1f
                    if (child.style.minWidth == null) {
                        child.style.minWidth = CssLength.ZERO
                    }
                }
            }
            is Button, is StyledButton, is IconButton, is ToggleButton,
            is DropdownButton, is SplitDropdownButton, is Label -> {
                if (child.style.flexShrink == null) {
                    child.style.flexShrink = 0f
                }
            }
        }
        super.addChild(child, index)
    }

    protected override fun createNativeImpl(factory: NativeFactory): ContainerNativeImpl<*> =
        factory.createContainer("input-group", htmlTag)
}
