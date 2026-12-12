package com.nexustools.genericui.window

/**
 * Semantic role of a component participating in custom or client-managed window chrome.
 */
enum class WindowChromeRole(val attributeValue: String) {
    TITLE_BAR("title-bar"),
    TITLE_TEXT("title-text"),
    LEADING_SLOT("leading-slot"),
    CENTER_SLOT("center-slot"),
    TRAILING_SLOT("trailing-slot"),
    CONTROLS_GROUP("controls-group"),
    CLOSE_BUTTON("close-button"),
    MINIMIZE_BUTTON("minimize-button"),
    MAXIMIZE_BUTTON("maximize-button"),
    DRAG_REGION("drag-region")
}
