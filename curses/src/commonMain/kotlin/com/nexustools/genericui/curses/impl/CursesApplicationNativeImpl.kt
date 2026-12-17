package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.curses.surface.CursesPixelSurfaceInstaller
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.nativeimpl.shell.ApplicationNativeImpl
import com.nexustools.genericui.nativeimpl.shell.MenuNativeImpl
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.theme.ThemeConfig

/**
 * Pure-text Curses/ANSI implementation of [ApplicationNativeImpl].
 */
internal class CursesApplicationNativeImpl(
    val component: Application = Application(),
    val onTriggerRelayout: () -> Unit = {}
) : ApplicationNativeImpl<Any> {

    override val nativeApplication: Any = this
    override var isDisposed: Boolean = false
        private set

    private var themeModeState: ThemeMode = ThemeMode.DARK
    private var themeColorState: String? = null
    private var themeConfigState: ThemeConfig = ThemeConfig.DEFAULT
    private val styleSheets = mutableListOf<PrecompiledStyleSheet>()
    private var offlineState: Boolean = false
    private var offlineListener: ((Boolean) -> Unit)? = null
    private var systemAppMenu: MenuNativeImpl<*>? = null
    private var systemAppTitle: String? = null

    var isEventLoopActive: Boolean = false
        private set
    var lastExitCode: Int? = null
        private set

    init {
        CursesPixelSurfaceInstaller.ensureInstalled()
    }

    override fun setThemeMode(mode: ThemeMode) {
        themeModeState = mode
        onTriggerRelayout()
    }

    override fun getThemeMode(): ThemeMode = themeModeState

    override fun setThemeColor(colorHex: String?) {
        themeColorState = colorHex
    }

    override fun getThemeColor(): String? = themeColorState

    override fun setThemeConfig(config: ThemeConfig) {
        themeConfigState = config
        onTriggerRelayout()
    }

    override fun getThemeConfig(): ThemeConfig = themeConfigState

    override fun addStyleSheet(styleSheet: PrecompiledStyleSheet) {
        if (styleSheet !in styleSheets) {
            styleSheets.add(styleSheet)
            onTriggerRelayout()
        }
    }

    override fun removeStyleSheet(styleSheet: PrecompiledStyleSheet) {
        if (styleSheets.remove(styleSheet)) {
            onTriggerRelayout()
        }
    }

    override fun isOffline(): Boolean = offlineState

    override fun setOnOfflineChanged(listener: ((Boolean) -> Unit)?) {
        offlineListener = listener
    }

    fun setSimulatedOffline(offline: Boolean) {
        if (offlineState != offline) {
            offlineState = offline
            offlineListener?.invoke(offline)
        }
    }

    override fun setSystemApplicationMenu(menuImpl: MenuNativeImpl<*>?, appTitle: String?) {
        systemAppMenu = menuImpl
        systemAppTitle = appTitle
    }

    override fun runEventLoop(onStarted: () -> Unit) {
        isEventLoopActive = true
        onStarted()
    }

    override fun exitApplication(exitCode: Int) {
        lastExitCode = exitCode
        isEventLoopActive = false
    }

    override fun dispose() {
        isEventLoopActive = false
        styleSheets.clear()
        isDisposed = true
    }
}
