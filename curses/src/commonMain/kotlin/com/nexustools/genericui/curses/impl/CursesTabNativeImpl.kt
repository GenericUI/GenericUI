package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.tabs.Tab
import com.nexustools.genericui.component.tabs.TabIconPlacement
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl

/**
 * Pure-text Curses [TabNativeImpl] maintaining tab header metadata, dirty/pinned/badge/closable
 * indicators, and close/edit callbacks for [CursesTabContainerNativeImpl].
 */
class CursesTabNativeImpl(
    val component: Tab = Tab(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:tab", "tab"),
    componentClassPrefix = "tab",
    onTriggerRelayout = onTriggerRelayout
), TabNativeImpl<CursesWidgetHandle> {

    constructor(closable: Boolean, onTriggerRelayout: () -> Unit = {}) : this(
        Tab(closable = closable),
        onTriggerRelayout
    )

    var tabIdState: String = component.tabId
        private set
    var titleState: String = component.title
        private set
    var iconState: String? = component.icon
        private set
    var closableState: Boolean = component.isCloseable
        private set
    var dirtyState: Boolean = false
        private set
    var pinnedState: Boolean = false
        private set
    var editableState: Boolean = false
        private set
    var badgeTextState: String? = null
        private set
    var selectedState: Boolean = component.isSelected
        private set

    var onCloseClickedListener: (() -> Unit)? = null
        private set
    var onTitleEditedListener: ((String) -> Unit)? = null
        private set

    init {
        syncTabAttributes()
    }

    private fun syncTabAttributes() {
        nativeWidget.titleText = titleState
        nativeWidget.attributes["tabId"] = tabIdState
        nativeWidget.attributes["title"] = titleState
        nativeWidget.attributes["closable"] = closableState.toString()
        nativeWidget.attributes["dirty"] = dirtyState.toString()
        nativeWidget.attributes["pinned"] = pinnedState.toString()
        if (badgeTextState != null) nativeWidget.attributes["badge"] = badgeTextState!! else nativeWidget.attributes.remove("badge")
        nativeWidget.attributes["selected"] = selectedState.toString()
    }

    fun formatTabHeaderLabel(): String = buildString {
        if (pinnedState) append("\u25C6 ")
        append(titleState.ifBlank { "Tab" })
        if (dirtyState) append(" *")
        badgeTextState?.takeIf { it.isNotBlank() }?.let { append(" ($it)") }
        if (closableState) append(" \u00D7")
    }

    override fun setTabIdNative(id: String) {
        tabIdState = id
        syncTabAttributes()
    }

    override fun setTitleNative(title: String) {
        titleState = title
        syncTabAttributes()
        nativeWidget.invalidate()
    }

    override fun setIconNative(icon: String?) {
        iconState = icon
    }

    override fun setIconSizePxNative(sizePx: Int) {}
    override fun setIconPlacementNative(placement: TabIconPlacement) {}
    override fun setTintImageToThemeNative(tintToTheme: Boolean) {}

    override fun setTooltipNative(tooltip: String?) {
        setTooltipText(tooltip)
    }

    override fun setClosableNative(closable: Boolean) {
        closableState = closable
        syncTabAttributes()
        nativeWidget.invalidate()
    }

    override fun setDirtyNative(dirty: Boolean) {
        dirtyState = dirty
        syncTabAttributes()
        nativeWidget.invalidate()
    }

    override fun setPinnedNative(pinned: Boolean) {
        pinnedState = pinned
        syncTabAttributes()
        nativeWidget.invalidate()
    }

    override fun setEditableNative(editable: Boolean) {
        editableState = editable
    }

    override fun setBadgeNative(badgeText: String?, variantCss: String?) {
        badgeTextState = badgeText
        syncTabAttributes()
        nativeWidget.invalidate()
    }

    override fun setSelectedNative(selected: Boolean) {
        selectedState = selected
        syncTabAttributes()
        nativeWidget.invalidate()
    }

    override fun setCustomHeaderComponentNative(customImpl: NativeImpl<*>?) {}

    override fun setOnCloseClicked(listener: (() -> Unit)?) {
        onCloseClickedListener = listener
    }

    override fun setOnTitleEdited(listener: ((String) -> Unit)?) {
        onTitleEditedListener = listener
    }
}
