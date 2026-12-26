package com.nexustools.genericui.component.fragment

import com.nexustools.genericui.core.AbstractContainerNativeImpl
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.nativeimpl.layout.ScrollViewNativeImpl

/**
 * Scrollable [Fragment] backed by [ScrollViewNativeImpl] (`factory.createScrollView()`).
 *
 * Automatically enables scrolling (`overflow-auto`) for full-page fragment layouts
 * and inherits universal [AbstractContainer] scroll controls ([scrollTo]) alongside [scrollToBottom]
 * and [onScroll].
 */
open class ScrollFragment : Fragment() {

    override val defaultOverflowBehavior: OverflowBehavior
        get() = OverflowBehavior.AUTO

    @kotlin.concurrent.Volatile
    private var cachedScrollX: Int = 0
    @kotlin.concurrent.Volatile
    private var cachedScrollY: Int = 0

    override val scrollX: Int
        get() = readFromNativeUi<AbstractContainerNativeImpl<*>, Int>(cachedScrollX) { it.getScrollX() }

    override val scrollY: Int
        get() = readFromNativeUi<AbstractContainerNativeImpl<*>, Int>(cachedScrollY) { it.getScrollY() }

    private var onScrollHandler: ((scrollX: Int, scrollY: Int) -> Unit)? = null

    init {
        htmlTag = "genericui:fragment"
        bootstrap.overflow = OverflowBehavior.AUTO
        addClass("scroll-fragment")
    }

    protected override fun createNativeImpl(factory: NativeFactory): ScrollViewNativeImpl<*> =
        factory.createScrollView(htmlTag)

    protected override fun onAttachNative(impl: NativeImpl<*>) {
        super.onAttachNative(impl)
        val scrollImpl = impl as? ScrollViewNativeImpl<*> ?: return
        if (cachedScrollX != 0 || cachedScrollY != 0) {
            scrollImpl.setScrollPosition(cachedScrollX, cachedScrollY, smooth = false)
        }
    }

    override fun scrollTo(x: Int, y: Int, smooth: Boolean) {
        val clampedX = x.coerceAtLeast(0)
        val clampedY = y.coerceAtLeast(0)
        cachedScrollX = clampedX
        cachedScrollY = clampedY
        writeToNativeUi<ScrollViewNativeImpl<*>> { it.setScrollPosition(clampedX, clampedY, smooth) }
        onScrollHandler?.invoke(clampedX, clampedY)
    }

    fun scrollToBottom() {
        writeToNativeUi<ScrollViewNativeImpl<*>> { it.scrollToBottom() }
    }

    fun onScroll(handler: (scrollX: Int, scrollY: Int) -> Unit) {
        onScrollHandler = handler
        setOnScroll { sx, sy ->
            cachedScrollX = sx
            cachedScrollY = sy
            handler(sx, sy)
        }
    }

    fun dispatchScroll(x: Int, y: Int) {
        cachedScrollX = x.coerceAtLeast(0)
        cachedScrollY = y.coerceAtLeast(0)
        onScrollHandler?.invoke(cachedScrollX, cachedScrollY)
    }
}
