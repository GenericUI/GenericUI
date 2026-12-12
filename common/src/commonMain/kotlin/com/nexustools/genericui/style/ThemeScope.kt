package com.nexustools.genericui.style

import com.nexustools.genericui.core.Disposable
import com.nexustools.genericui.enums.ui.ThemeMode

/**
 * Scoped theme override and change-subscription contract for components or subtrees that
 * expose a local [ThemeMode] override.
 */
interface ThemeScope {
    val themeMode: ThemeMode?
    fun addThemeModeListener(listener: (ThemeMode?) -> Unit): Disposable
    fun removeThemeModeListener(listener: (ThemeMode?) -> Unit)
}
