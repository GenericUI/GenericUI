package com.nexustools.genericui.plugin.packaging.config

import java.io.Serializable

/**
 * Visual styling options for the pure-JVM rendered macOS `.dmg` installer background image
 * (`genericui { packaging { mac { dmg { background { ... } } } } }`).
 */
open class MacDmgBackgroundConfig : Serializable {
    /** Whether to composite the consumer app icon inside the left drop-zone card. */
    var showAppIconPreview: Boolean = true

    /** Top color of the background gradient (`#RRGGBB`). */
    var gradientTopColor: String = "#121824"

    /** Bottom color of the background gradient (`#RRGGBB`). */
    var gradientBottomColor: String = "#1C2638"

    /** Drop-zone card fill color (`#RRGGBB` or `#AARRGGBB`). */
    var cardColor: String = "#1E293B"

    /** Accent color for the directional arrow and drop-zone borders (`#RRGGBB`). */
    var arrowColor: String = "#38BDF8"

    /** Subtitle caption rendered below the drop zones (blank omits caption). */
    var captionText: String = "Drag to Applications to install"

    /** Text color for the caption (`#RRGGBB`). */
    var captionColor: String = "#CBD5E1"

    /** Also render a `@2x` HiDPI background image (`background@2x.png`) alongside `background.png`. */
    var generateRetina2x: Boolean = false
}
