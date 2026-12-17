package com.nexustools.genericui.event

/**
 * Defines DOM-aligned bubbling semantics for GenericUI input event types.
 */
object EventPropagation {
    val BUBBLING_EVENT_TYPES: Set<String> = setOf(
        "pointerdown",
        "pointermove",
        "pointerup",
        "mousedown",
        "mousemove",
        "mouseup",
        "click",
        "dblclick",
        "contextmenu",
        "wheel",
        "keydown",
        "keyup"
    )

    val NON_BUBBLING_EVENT_TYPES: Set<String> = setOf(
        "pointerenter",
        "pointerleave",
        "mouseenter",
        "mouseleave",
        "focus",
        "blur"
    )

    fun bubbles(eventType: String): Boolean =
        eventType.trim().lowercase() in BUBBLING_EVENT_TYPES
}
