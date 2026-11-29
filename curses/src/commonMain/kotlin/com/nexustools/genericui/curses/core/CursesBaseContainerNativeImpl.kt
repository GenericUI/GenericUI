package com.nexustools.genericui.curses.core

import com.nexustools.genericui.core.AbstractContainerNativeImpl
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior

/**
 * Shared base [AbstractContainerNativeImpl] implementation for terminal/curses containers
 * (`Container`, `Window`, `ScrollView`, `DockWorkspace`, `TabContainer`, `Navbar`, etc.).
 */
open class CursesBaseContainerNativeImpl<out W : CursesWidgetHandle>(
    nativeWidget: W,
    componentClassPrefix: String = nativeWidget.classPrefix,
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<W>(nativeWidget, componentClassPrefix, onTriggerRelayout),
    AbstractContainerNativeImpl<W> {

    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {
        val childHandle = childImpl.nativeWidget as? CursesWidgetHandle ?: return
        nativeWidget.addChild(childHandle, index)
        requestRelayoutIfNeeded()
    }

    override fun removeChildNative(childImpl: NativeImpl<*>) {
        val childHandle = childImpl.nativeWidget as? CursesWidgetHandle ?: return
        nativeWidget.removeChild(childHandle)
        requestRelayoutIfNeeded()
    }

    override fun clearChildrenNative() {
        nativeWidget.clearChildren()
        requestRelayoutIfNeeded()
    }

    override fun syncOverflowPolicy(overflowX: OverflowBehavior, overflowY: OverflowBehavior) {
        nativeWidget.overflowX = overflowX
        nativeWidget.overflowY = overflowY
        requestRelayoutIfNeeded()
    }

    override fun setScrollPosition(x: Int, y: Int, smooth: Boolean) {
        val maxX = (nativeWidget.scrollWidth - nativeWidget.cellW).coerceAtLeast(0)
        val maxY = (nativeWidget.scrollHeight - nativeWidget.cellH).coerceAtLeast(0)
        val clampedX = x.coerceIn(0, maxX)
        val clampedY = y.coerceIn(0, maxY)
        if (nativeWidget.scrollX != clampedX || nativeWidget.scrollY != clampedY) {
            nativeWidget.scrollX = clampedX
            nativeWidget.scrollY = clampedY
            nativeWidget.onScroll?.invoke(clampedX, clampedY)
            nativeWidget.invalidate()
        }
    }

    override fun getScrollX(): Int = nativeWidget.scrollX

    override fun getScrollY(): Int = nativeWidget.scrollY

    override fun getScrollWidth(): Int = nativeWidget.scrollWidth

    override fun getScrollHeight(): Int = nativeWidget.scrollHeight

    override fun setOnScroll(listener: ((scrollX: Int, scrollY: Int) -> Unit)?) {
        nativeWidget.onScroll = listener
    }
}
