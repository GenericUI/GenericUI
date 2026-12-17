package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.tabs.Tab
import com.nexustools.genericui.component.tabs.TabIconPlacement
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.resources.ResourceID

/**
 * Pure-text Curses [TabNativeImpl] maintaining tab header metadata, dirty/pinned/badge/closable
 * indicators, and close/edit callbacks for [CursesTabContainerNativeImpl].
 */
internal class CursesTabNativeImpl(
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
    var iconResState: ResourceID? = component.iconRes
        private set
    var iconSizePxState: Int = component.iconSizePx.coerceAtLeast(1)
        private set
    var iconPlacementState: TabIconPlacement = component.iconPlacement
        private set
    var tintImageToThemeState: Boolean = component.tintImageToTheme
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
    var customHeaderImpl: NativeImpl<*>? = null
        private set
    var customHeaderTextState: String? = null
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
        if (iconState != null) nativeWidget.attributes["icon"] = iconState!! else nativeWidget.attributes.remove("icon")
        nativeWidget.attributes["iconSizePx"] = iconSizePxState.toString()
        nativeWidget.attributes["iconPlacement"] = iconPlacementState.name
        nativeWidget.attributes["tintImageToTheme"] = tintImageToThemeState.toString()
        nativeWidget.attributes["closable"] = closableState.toString()
        nativeWidget.attributes["dirty"] = dirtyState.toString()
        nativeWidget.attributes["pinned"] = pinnedState.toString()
        if (badgeTextState != null) nativeWidget.attributes["badge"] = badgeTextState!! else nativeWidget.attributes.remove("badge")
        nativeWidget.attributes["selected"] = selectedState.toString()
        nativeWidget.attributes["hasCustomHeader"] = (customHeaderImpl != null).toString()
        if (customHeaderTextState != null) {
            nativeWidget.attributes["customHeaderText"] = customHeaderTextState!!
        } else {
            nativeWidget.attributes.remove("customHeaderText")
        }
    }

    private fun formatIconMarker(): String? {
        val raw = iconState?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val shortSymbol = !raw.contains('/') && !raw.contains('\\') && !raw.contains('.') && raw.length <= 4
        val glyph = if (shortSymbol) {
            raw
        } else {
            val stem = raw.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.')
            "[${stem.ifBlank { "icon" }.take(6)}]"
        }
        return if (iconSizePxState >= 28 && iconPlacementState == TabIconPlacement.TOP) {
            "^$glyph"
        } else {
            glyph
        }
    }

    private fun extractHandleText(handle: CursesWidgetHandle): String? {
        val parts = mutableListOf<String>()
        fun collect(node: CursesWidgetHandle) {
            if (!node.isVisible) return
            val own = node.textContent.trim().takeIf { it.isNotEmpty() }
                ?: node.titleText.trim().takeIf { it.isNotEmpty() }
                ?: node.attributes["text"]?.trim()?.takeIf { it.isNotEmpty() }
                ?: node.attributes["label"]?.trim()?.takeIf { it.isNotEmpty() }
            if (own != null) parts.add(own)
            for (child in node.children) {
                collect(child)
            }
        }
        collect(handle)
        return parts.joinToString(" ").trim().takeIf { it.isNotEmpty() }
    }

    fun resolveEffectiveHeaderText(): String {
        val customHandle = customHeaderImpl?.nativeWidget as? CursesWidgetHandle
        val liveCustomText = customHandle?.let(::extractHandleText) ?: customHeaderTextState
        return liveCustomText?.takeIf { it.isNotBlank() } ?: titleState.ifBlank { "Tab" }
    }

    fun formatTabHeaderLabel(): String = buildString {
        if (pinnedState) append("\u25C6 ")
        val iconMarker = formatIconMarker()
        val body = resolveEffectiveHeaderText()
        if (iconMarker != null) {
            when (iconPlacementState) {
                TabIconPlacement.START -> append(iconMarker).append(' ').append(body)
                TabIconPlacement.TOP -> append(iconMarker).append('|').append(body)
            }
        } else {
            append(body)
        }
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
        iconResState = null
        iconState = icon
        syncTabAttributes()
        requestRelayoutIfNeeded()
    }

    override fun setIconResourceNative(resId: ResourceID?) {
        iconResState = resId
        iconState = resId?.name
        syncTabAttributes()
        requestRelayoutIfNeeded()
    }

    override fun setIconSizePxNative(sizePx: Int) {
        iconSizePxState = sizePx.coerceAtLeast(1)
        syncTabAttributes()
        requestRelayoutIfNeeded()
    }

    override fun setIconPlacementNative(placement: TabIconPlacement) {
        iconPlacementState = placement
        syncTabAttributes()
        requestRelayoutIfNeeded()
    }

    override fun setTintImageToThemeNative(tintToTheme: Boolean) {
        tintImageToThemeState = tintToTheme
        syncTabAttributes()
        nativeWidget.invalidate()
    }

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

    override fun setCustomHeaderComponentNative(customImpl: NativeImpl<*>?) {
        val previous = customHeaderImpl
        if (previous === customImpl) {
            customHeaderTextState = (customImpl?.nativeWidget as? CursesWidgetHandle)?.let(::extractHandleText)
            syncTabAttributes()
            nativeWidget.invalidate()
            return
        }
        if (previous != null) {
            removeChildNative(previous)
        }
        customHeaderImpl = customImpl
        if (customImpl != null) {
            addChildNative(customImpl)
            val handle = customImpl.nativeWidget as? CursesWidgetHandle
            customHeaderTextState = handle?.let(::extractHandleText)
        } else {
            customHeaderTextState = null
        }
        syncTabAttributes()
        requestRelayoutIfNeeded()
    }

    override fun setOnCloseClicked(listener: (() -> Unit)?) {
        onCloseClickedListener = listener
    }

    override fun setOnTitleEdited(listener: ((String) -> Unit)?) {
        onTitleEditedListener = listener
    }
}
