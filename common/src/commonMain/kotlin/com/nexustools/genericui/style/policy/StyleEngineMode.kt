package com.nexustools.genericui.style.policy

/**
 * Controls whether a component subtree inherits its ancestor styling engine mode,
 * enforces native system-control appearance filtering, or opts into custom styling.
 */
enum class StyleEngineMode {
    INHERIT,
    NATIVE,
    CUSTOM
}
