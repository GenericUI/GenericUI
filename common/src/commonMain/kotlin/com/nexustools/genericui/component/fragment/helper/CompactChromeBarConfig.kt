package com.nexustools.genericui.component.fragment.helper

import com.nexustools.genericui.component.shell.MenuFlattenOptions

/**
 * Configuration for [TabbedFragment]'s unified compact mobile/hybrid chrome bar and tab overview.
 */
data class CompactChromeBarConfig(
    val primaryField: CompactPrimaryFieldConfig = CompactPrimaryFieldConfig(),
    val compressMenuBar: Boolean = false,
    val menuBarFlattenOptions: MenuFlattenOptions = MenuFlattenOptions(),
    val menuBarPosition: CompactMenuBarPosition = CompactMenuBarPosition.AUTO,
    val menuButtonIconDataUrl: String? = null,
    val showTabSwitcherButton: Boolean = true,
    val defaultTabIconDataUrl: String? = null,
    val overviewTitleSingular: String = "1 Tab",
    val overviewTitlePluralFormat: String = "%d Tabs",
    val overviewNewTabLabel: String = "+ New Tab",
    val overviewDoneLabel: String = "Done",
    val hideFlankingActionsWhenPrimaryFieldFocused: Boolean = true
)
