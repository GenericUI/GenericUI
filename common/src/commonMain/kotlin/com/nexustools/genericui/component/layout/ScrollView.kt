package com.nexustools.genericui.component.layout

import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.geometry.EdgeInsets
import com.nexustools.genericui.nativeimpl.layout.ScrollViewNativeImpl

open class ScrollView : AbstractContainer("overflow-auto") {

    override val defaultOverflowBehavior: OverflowBehavior
        get() = OverflowBehavior.AUTO

    var horizontalScrollEnabled: Boolean
        get() {
            val (ox, _) = resolveEffectiveOverflowAxes()
            return ox == OverflowBehavior.AUTO || ox == OverflowBehavior.SCROLL
        }
        set(value) {
            style.overflowX = if (value) OverflowBehavior.AUTO else OverflowBehavior.HIDDEN
        }

    var verticalScrollEnabled: Boolean
        get() {
            val (_, oy) = resolveEffectiveOverflowAxes()
            return oy == OverflowBehavior.AUTO || oy == OverflowBehavior.SCROLL
        }
        set(value) {
            style.overflowY = if (value) OverflowBehavior.AUTO else OverflowBehavior.HIDDEN
        }

    var scrollContentInsets: EdgeInsets = EdgeInsets.ZERO
        set(value) {
            if (field == value) return
            field = value
            runOnNativeUi { impl ->
                (impl as? ScrollViewNativeImpl<*>)?.setScrollContentInsets(value)
            }
        }

    init {
        htmlTag = "genericui:scrollview"
    }

    protected override fun createNativeImpl(factory: NativeFactory): ScrollViewNativeImpl<*> =
        factory.createScrollView()

    override fun syncStateToNative() {
        super.syncStateToNative()
        typedNative<ScrollViewNativeImpl<*>>()?.setScrollContentInsets(scrollContentInsets)
    }

    override fun scrollTo(x: Int, y: Int, smooth: Boolean) {
        val impl = typedNative<ScrollViewNativeImpl<*>>() ?: return
        impl.setScrollPosition(x, y, smooth)
    }

    fun scrollToBottom() {
        typedNative<ScrollViewNativeImpl<*>>()?.scrollToBottom()
    }
}
