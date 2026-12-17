package com.nexustools.genericui.nativeimpl.layout

import com.nexustools.genericui.geometry.EdgeInsets

interface ScrollViewNativeImpl<out W> : ContainerNativeImpl<W> {
    fun scrollTo(x: Int, y: Int) {
        setScrollPosition(x, y, smooth = false)
    }
    fun scrollToBottom()
    fun setScrollContentInsets(insets: EdgeInsets) {}
    fun getScrollContentInsets(): EdgeInsets = EdgeInsets.ZERO
}
