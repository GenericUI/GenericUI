package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.navigation.NavbarNativeImpl

/**
 * Pure-text Curses [NavbarNativeImpl] rendering the brand title and horizontally arranged navigation items.
 */
internal class CursesNavbarNativeImpl(
    val component: Navbar = Navbar(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:navbar", "navbar"),
    componentClassPrefix = "navbar",
    onTriggerRelayout = onTriggerRelayout
), NavbarNativeImpl<CursesWidgetHandle> {

    private var brandTitleState: String = component.brandTitle
    private var brandIconState: String? = component.brandIcon
    private var showBrandState: Boolean? = component.showBrand

    init {
        nativeWidget.isFocusable = false
        nativeWidget.titleText = brandTitleState
        nativeWidget.onMeasurePreferredSize = { availCols, _ -> Size(availCols.coerceAtLeast(1), 1) }
        nativeWidget.onPaint = { buffer, x, y, w, _, _ ->
            paintNavbar(buffer, x, y, w)
        }
    }

    private fun paintNavbar(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int) {
        if (w <= 0) return
        val bg = resolveWidgetBackground(nativeWidget, CURSES_PANEL_BG)
        val fg = resolveWidgetForeground(nativeWidget, CURSES_DEFAULT_FG)
        buffer.fillRect(x, y, w, 1, " ", fg, bg)
        if (isBrandVisible() && brandTitleState.isNotBlank()) {
            val brand = " ${brandTitleState.trim()} "
            buffer.drawText(x, y, truncateTextToWidth(brand, w), w, fg = CURSES_ACCENT_FG, bg = bg, bold = true)
        }
    }

    override fun setBrandTitle(title: String) {
        brandTitleState = title
        nativeWidget.titleText = title
        nativeWidget.invalidate()
    }

    override fun getBrandTitle(): String = brandTitleState

    override fun setBrandIcon(icon: String?) {
        brandIconState = icon
    }

    override fun getBrandIcon(): String? = brandIconState

    override fun setShowBrand(show: Boolean?) {
        showBrandState = show
        nativeWidget.invalidate()
    }

    override fun getShowBrand(): Boolean? = showBrandState

    override fun isBrandVisible(): Boolean = showBrandState ?: true
}
