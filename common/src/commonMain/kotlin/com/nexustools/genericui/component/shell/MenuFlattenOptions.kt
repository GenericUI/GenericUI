package com.nexustools.genericui.component.shell

/**
 * Options controlling how [MenuBar] and [Menu] hierarchies are flattened into a compact [ContextMenu].
 */
data class MenuFlattenOptions(
    val includeSectionTitles: Boolean = true,
    val flattenNestedSubmenus: Boolean = false,
    val omittedItemIds: Set<String> = emptySet(),
    val omittedItemLabels: Set<String> = emptySet(),
    val omittedMenuLabels: Set<String> = emptySet(),
    val itemFilter: ((MenuItem) -> Boolean)? = null,
    val menuFilter: ((Menu) -> Boolean)? = null
)
