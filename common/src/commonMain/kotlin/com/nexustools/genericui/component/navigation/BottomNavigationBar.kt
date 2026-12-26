package com.nexustools.genericui.component.navigation

import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.nativeimpl.navigation.BottomNavItem
import com.nexustools.genericui.nativeimpl.navigation.BottomNavigationBarNativeImpl
import com.nexustools.genericui.resources.ResourceID

/**
 * Mobile/adaptive bottom navigation bar (`BottomNavigationView` on Android, `UITabBar` on iOS).
 */
class BottomNavigationBar : AbstractComponent(htmlTag = "genericui:bottomnavigationbar") {
    override val supportsFocus: Boolean
        get() = true

    private val _navItems = mutableListOf<BottomNavItem>()
    val navItems: List<BottomNavItem> get() = _navItems
    val items: List<Triple<String, String, String?>>
        get() = _navItems.map { Triple(it.id, it.label, it.icon) }
    private val actionCallbacks = linkedMapOf<String, () -> Unit>()

    private var isUpdatingSelectionFromNative: Boolean = false
    private var isSettingSelectionProgrammatically: Boolean = false

    var selectedItemId: String? = null
        set(value) {
            if (value != null && actionCallbacks.containsKey(value)) {
                actionCallbacks[value]?.invoke()
                val current = field
                if (current != null) {
                    isSettingSelectionProgrammatically = true
                    try {
                        writeToNativeUi<BottomNavigationBarNativeImpl<*>> { it.setSelectedItemId(current) }
                    } finally {
                        isSettingSelectionProgrammatically = false
                    }
                }
                return
            }
            if (field == value && (isUpdatingSelectionFromNative || isSettingSelectionProgrammatically)) {
                return
            }
            field = value
            if (value != null) {
                if (!isUpdatingSelectionFromNative && !isSettingSelectionProgrammatically) {
                    isSettingSelectionProgrammatically = true
                    try {
                        writeToNativeUi<BottomNavigationBarNativeImpl<*>> { it.setSelectedItemId(value) }
                    } finally {
                        isSettingSelectionProgrammatically = false
                    }
                }
                onItemSelected?.invoke(value)
            }
        }

    var onItemSelected: ((String) -> Unit)? = null

    fun isActionItem(id: String): Boolean = actionCallbacks.containsKey(id)

    internal fun setActionCallbacks(callbacks: Map<String, () -> Unit>) {
        actionCallbacks.clear()
        actionCallbacks.putAll(callbacks)
    }

    fun setItems(newItems: List<Triple<String, String, String?>>) {
        val existingResources = _navItems.associate { it.id to it.iconRes }
        _navItems.clear()
        for ((id, label, icon) in newItems) {
            _navItems.add(BottomNavItem(id = id, label = label, icon = icon, iconRes = if (icon == null) existingResources[id] else null))
        }
        if ((selectedItemId == null || actionCallbacks.containsKey(selectedItemId)) && _navItems.isNotEmpty()) {
            selectedItemId = _navItems.firstOrNull { !actionCallbacks.containsKey(it.id) }?.id
        }
        writeToNativeUi<BottomNavigationBarNativeImpl<*>> { it.setItemsWithResources(_navItems) }
    }

    fun setNavItems(newItems: List<BottomNavItem>) {
        _navItems.clear()
        _navItems.addAll(newItems)
        if ((selectedItemId == null || actionCallbacks.containsKey(selectedItemId)) && _navItems.isNotEmpty()) {
            selectedItemId = _navItems.firstOrNull { !actionCallbacks.containsKey(it.id) }?.id
        }
        writeToNativeUi<BottomNavigationBarNativeImpl<*>> { it.setItemsWithResources(_navItems) }
    }

    fun setItemIconResource(id: String, iconRes: ResourceID?) {
        val idx = _navItems.indexOfFirst { it.id == id }
        if (idx >= 0) {
            val current = _navItems[idx]
            _navItems[idx] = current.copy(icon = null, iconRes = iconRes)
        }
        writeToNativeUi<BottomNavigationBarNativeImpl<*>> { it.setItemIconResource(id, iconRes) }
    }

    fun addItem(id: String, label: String, iconSvgOrPath: String? = null): BottomNavigationBar = apply {
        actionCallbacks.remove(id)
        _navItems.add(BottomNavItem(id = id, label = label, icon = iconSvgOrPath, iconRes = null))
        if (selectedItemId == null) selectedItemId = id
        writeToNativeUi<BottomNavigationBarNativeImpl<*>> { it.setItemsWithResources(_navItems) }
    }

    fun addItem(id: String, label: String, iconRes: ResourceID): BottomNavigationBar = apply {
        actionCallbacks.remove(id)
        _navItems.add(BottomNavItem(id = id, label = label, icon = null, iconRes = iconRes))
        if (selectedItemId == null) selectedItemId = id
        writeToNativeUi<BottomNavigationBarNativeImpl<*>> { it.setItemsWithResources(_navItems) }
    }

    fun addActionItem(
        id: String,
        label: String,
        iconSvgOrPath: String? = null,
        onClick: () -> Unit
    ): BottomNavigationBar = apply {
        actionCallbacks[id] = onClick
        _navItems.removeAll { it.id == id }
        _navItems.add(BottomNavItem(id = id, label = label, icon = iconSvgOrPath, iconRes = null))
        writeToNativeUi<BottomNavigationBarNativeImpl<*>> { it.setItemsWithResources(_navItems) }
    }

    fun addActionItem(
        id: String,
        label: String,
        iconRes: ResourceID,
        onClick: () -> Unit
    ): BottomNavigationBar = apply {
        actionCallbacks[id] = onClick
        _navItems.removeAll { it.id == id }
        _navItems.add(BottomNavItem(id = id, label = label, icon = null, iconRes = iconRes))
        writeToNativeUi<BottomNavigationBarNativeImpl<*>> { it.setItemsWithResources(_navItems) }
    }

    protected override fun createNativeImpl(factory: NativeFactory): BottomNavigationBarNativeImpl<*> =
        factory.createBottomNavigationBar()

    override fun resolveActiveFactory(): NativeFactory? =
        super.resolveActiveFactory() ?: com.nexustools.genericui.core.GenericUI.activeFactory

    fun ensureChromeNativeImpl(): BottomNavigationBarNativeImpl<*>? {
        val existing = typedNative<BottomNavigationBarNativeImpl<*>>()
        if (existing != null) return existing
        val factory = super.resolveActiveFactory() ?: com.nexustools.genericui.core.GenericUI.activeFactory ?: return null
        val created = createNativeImpl(factory)
        nativeImpl = created
        created.beginBatchAttach()
        try {
            onAttachNative(created)
            syncStateToNative()
        } finally {
            created.endBatchAttach()
        }
        return created
    }

    override fun syncStateToNative() {
        super.syncStateToNative()
        val impl = typedNative<BottomNavigationBarNativeImpl<*>>() ?: return
        impl.setItemsWithResources(_navItems)
        isSettingSelectionProgrammatically = true
        try {
            selectedItemId?.let { impl.setSelectedItemId(it) }
        } finally {
            isSettingSelectionProgrammatically = false
        }
        impl.setOnItemSelected { id ->
            if (actionCallbacks.containsKey(id)) {
                actionCallbacks[id]?.invoke()
                val current = selectedItemId
                if (current != null) {
                    isSettingSelectionProgrammatically = true
                    try {
                        impl.setSelectedItemId(current)
                    } finally {
                        isSettingSelectionProgrammatically = false
                    }
                }
                return@setOnItemSelected
            }
            if (!isSettingSelectionProgrammatically && !isUpdatingSelectionFromNative && selectedItemId != id) {
                isUpdatingSelectionFromNative = true
                try {
                    selectedItemId = id
                } finally {
                    isUpdatingSelectionFromNative = false
                }
            }
        }
    }
}
