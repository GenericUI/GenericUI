package com.nexustools.genericui.style.layout

import com.nexustools.genericui.component.layout.AspectRatioContainer
import com.nexustools.genericui.component.layout.ColumnLayout
import com.nexustools.genericui.component.layout.FlexBox
import com.nexustools.genericui.component.layout.HStack
import com.nexustools.genericui.component.layout.HybridColumnLayout
import com.nexustools.genericui.component.layout.HybridSplitNavigationLayout
import com.nexustools.genericui.component.layout.LayerAlignment
import com.nexustools.genericui.component.layout.LayeredContainer
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.navigation.BottomNavigationBar
import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.enums.bootstrap.AlignSelf
import com.nexustools.genericui.enums.bootstrap.BootstrapAspectRatio
import com.nexustools.genericui.enums.bootstrap.BootstrapHeight
import com.nexustools.genericui.enums.bootstrap.BootstrapVisibility
import com.nexustools.genericui.enums.bootstrap.BootstrapWidth
import com.nexustools.genericui.enums.bootstrap.DisplayMode
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.bootstrap.JustifyContent
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.enums.bootstrap.SpacingScale
import com.nexustools.genericui.enums.css.CssAlignContent
import com.nexustools.genericui.enums.css.CssBoxSizing
import com.nexustools.genericui.enums.css.CssDisplay
import com.nexustools.genericui.enums.css.CssPosition
import com.nexustools.genericui.enums.css.CssUnit
import com.nexustools.genericui.enums.css.CssVisibility
import com.nexustools.genericui.geometry.EdgeInsets
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssCustomPropertyValue
import com.nexustools.genericui.style.css.CssEdgeLengths
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssResolveContext
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.css.CssTransformOp
import kotlin.math.roundToInt

/**
 * Normalized snapshot of CSS box-model, flexbox, Bootstrap 12-column grid, aspect-ratio,
 * and layer-positioning properties evaluated by [BrowserLayoutEngine].
 */
data class LayoutStyleSnapshot(
    val display: CssDisplay = CssDisplay.BLOCK,
    val visibility: CssVisibility = CssVisibility.VISIBLE,
    val position: CssPosition = CssPosition.STATIC,
    val top: CssLength? = null,
    val right: CssLength? = null,
    val bottom: CssLength? = null,
    val left: CssLength? = null,
    val boxSizing: CssBoxSizing = CssBoxSizing.BORDER_BOX,
    val width: CssLength? = null,
    val height: CssLength? = null,
    val minWidth: CssLength? = null,
    val minHeight: CssLength? = null,
    val maxWidth: CssLength? = null,
    val maxHeight: CssLength? = null,
    val aspectRatio: Float? = null,
    val marginTop: CssLength? = null,
    val marginRight: CssLength? = null,
    val marginBottom: CssLength? = null,
    val marginLeft: CssLength? = null,
    val padding: EdgeInsets = EdgeInsets.ZERO,
    val border: EdgeInsets = EdgeInsets.ZERO,
    val flexDirection: FlexDirection = FlexDirection.ROW,
    val flexWrap: FlexWrap = FlexWrap.NOWRAP,
    val justifyContent: JustifyContent = JustifyContent.START,
    val alignItems: AlignItems = AlignItems.STRETCH,
    val alignSelf: AlignSelf = AlignSelf.AUTO,
    val alignContent: CssAlignContent = CssAlignContent.STRETCH,
    val flexGrow: Float = 0f,
    val flexShrink: Float = 1f,
    val flexBasis: CssLength? = null,
    val rowGapPx: Int = 0,
    val columnGapPx: Int = 0,
    val gridColSpan: Int? = null,
    val isGridAutoCol: Boolean = false,
    val isGridRow: Boolean = false,
    val overflowX: OverflowBehavior = OverflowBehavior.VISIBLE,
    val overflowY: OverflowBehavior = OverflowBehavior.VISIBLE,
    val zIndex: Int = 0,
    val translateXPercent: Float = 0f,
    val translateYPercent: Float = 0f,
    val translateXPx: Float = 0f,
    val translateYPx: Float = 0f,
    val layerRole: String? = null,
    val layerAlignment: LayerAlignment? = null,
    val layerOffsetXPx: Int = 0,
    val layerOffsetYPx: Int = 0,
    val layerLeftPercent: Float? = null,
    val layerTopPercent: Float? = null,
    val layerRightPx: Int? = null,
    val layerBottomPx: Int? = null
) {
    companion object {
        private val WHITESPACE_REGEX = Regex("\\s+")

        private fun isAsciiFloatToken(s: String): Boolean {
            val len = s.length
            if (len == 0) return false
            var i = 0
            if (s[0] == '+' || s[0] == '-') {
                if (len == 1) return false
                i = 1
            }
            var digits = false
            var dot = false
            var exp = false
            while (i < len) {
                val c = s[i]
                when {
                    c in '0'..'9' -> digits = true
                    c == '.' && !dot && !exp -> dot = true
                    (c == 'e' || c == 'E') && digits && !exp -> {
                        exp = true
                        digits = false
                        if (i + 1 < len && (s[i + 1] == '+' || s[i + 1] == '-')) i++
                    }
                    else -> return false
                }
                i++
            }
            return digits
        }

        private fun safeToFloatOrNull(raw: String?): Float? {
            val s = raw?.trim() ?: return null
            return if (isAsciiFloatToken(s)) s.toFloatOrNull() else null
        }

        private fun safeToIntOrNull(raw: String?): Int? {
            val s = raw?.trim() ?: return null
            val len = s.length
            if (len == 0) return null
            var i = if (s[0] == '+' || s[0] == '-') 1 else 0
            if (i >= len) return null
            while (i < len) {
                if (s[i] !in '0'..'9') return null
                i++
            }
            return s.toIntOrNull()
        }
        private fun extractTransformTranslate(transform: CssTransform?, ctx: CssResolveContext): FloatArray {
            // [txPercent, tyPercent, txPx, tyPx]
            val result = FloatArray(4)
            if (transform == null || transform.isIdentity) return result
            for (op in transform.operations) {
                when (op) {
                    is CssTransformOp.Translate -> {
                        if (op.x.calc == null && op.x.unit == CssUnit.PERCENT) {
                            result[0] += op.x.value
                        } else {
                            op.x.resolvePx(ctx)?.let { result[2] += it }
                        }
                        if (op.y.calc == null && op.y.unit == CssUnit.PERCENT) {
                            result[1] += op.y.value
                        } else {
                            op.y.resolvePx(ctx)?.let { result[3] += it }
                        }
                    }
                    is CssTransformOp.Matrix -> {
                        result[2] += op.e
                        result[3] += op.f
                    }
                    else -> Unit
                }
            }
            return result
        }

        private fun parseTransformTranslate(rawTransform: String?, ctx: CssResolveContext = CssResolveContext()): FloatArray {
            if (rawTransform.isNullOrBlank() || rawTransform.equals("none", ignoreCase = true)) {
                return FloatArray(4)
            }
            return extractTransformTranslate(CssTransform.parse(rawTransform), ctx)
        }

        private fun splitAsciiWhitespace(raw: String): List<String> {
            val out = ArrayList<String>(4)
            var start = -1
            for (i in raw.indices) {
                if (raw[i] <= ' ') {
                    if (start >= 0) {
                        out.add(raw.substring(start, i))
                        start = -1
                    }
                } else if (start < 0) {
                    start = i
                }
            }
            if (start >= 0) {
                out.add(raw.substring(start))
            }
            return out
        }

        private fun matchBreakpointPrefix(cls: String, offset: Int): Pair<String, Int>? {
            val rem = cls.length - offset
            return when {
                rem >= 3 && cls.startsWith("sm-", offset, ignoreCase = true) -> "sm" to (offset + 3)
                rem >= 3 && cls.startsWith("md-", offset, ignoreCase = true) -> "md" to (offset + 3)
                rem >= 3 && cls.startsWith("lg-", offset, ignoreCase = true) -> "lg" to (offset + 3)
                rem >= 3 && cls.startsWith("xl-", offset, ignoreCase = true) -> "xl" to (offset + 3)
                rem >= 4 && cls.startsWith("xxl-", offset, ignoreCase = true) -> "xxl" to (offset + 4)
                else -> null
            }
        }

        private fun parseResponsiveDisplayClass(cls: String): Pair<String?, CssDisplay>? {
            if (cls.length < 6 || !cls.startsWith("d-", ignoreCase = true)) return null
            val bpMatch = matchBreakpointPrefix(cls, 2)
            val bp = bpMatch?.first
            val valOffset = bpMatch?.second ?: 2
            val valLen = cls.length - valOffset
            val display = when (valLen) {
                4 -> when {
                    cls.regionMatches(valOffset, "none", 0, 4, ignoreCase = true) -> CssDisplay.NONE
                    cls.regionMatches(valOffset, "grid", 0, 4, ignoreCase = true) -> CssDisplay.GRID
                    cls.regionMatches(valOffset, "flex", 0, 4, ignoreCase = true) -> CssDisplay.FLEX
                    else -> null
                }
                5 -> if (cls.regionMatches(valOffset, "block", 0, 5, ignoreCase = true)) CssDisplay.BLOCK else null
                6 -> if (cls.regionMatches(valOffset, "inline", 0, 6, ignoreCase = true)) CssDisplay.INLINE else null
                11 -> if (cls.regionMatches(valOffset, "inline-flex", 0, 11, ignoreCase = true)) CssDisplay.INLINE_FLEX else null
                12 -> if (cls.regionMatches(valOffset, "inline-block", 0, 12, ignoreCase = true)) CssDisplay.INLINE_BLOCK else null
                else -> null
            } ?: return null
            return bp to display
        }

        private fun parseColSpanClass(cls: String): Pair<String?, Int>? {
            if (cls.length < 5 || !cls.startsWith("col-", ignoreCase = true)) return null
            val bpMatch = matchBreakpointPrefix(cls, 4)
            val bp = bpMatch?.first
            val digitOffset = bpMatch?.second ?: 4
            val digitLen = cls.length - digitOffset
            if (digitLen !in 1..2) return null
            val d0 = cls[digitOffset]
            if (d0 !in '0'..'9') return null
            val value = if (digitLen == 1) {
                d0 - '0'
            } else {
                val d1 = cls[digitOffset + 1]
                if (d1 !in '0'..'9') return null
                (d0 - '0') * 10 + (d1 - '0')
            }
            return bp to value.coerceIn(1, 12)
        }

        private fun parseColAutoBreakpoint(cls: String): String? {
            if (cls.length == 3) {
                return if (cls.equals("col", ignoreCase = true)) "" else null
            }
            if (!cls.startsWith("col-", ignoreCase = true)) return null
            return when (cls.length) {
                6 -> when {
                    cls.regionMatches(4, "sm", 0, 2, ignoreCase = true) -> "sm"
                    cls.regionMatches(4, "md", 0, 2, ignoreCase = true) -> "md"
                    cls.regionMatches(4, "lg", 0, 2, ignoreCase = true) -> "lg"
                    cls.regionMatches(4, "xl", 0, 2, ignoreCase = true) -> "xl"
                    else -> null
                }
                7 -> if (cls.regionMatches(4, "xxl", 0, 3, ignoreCase = true)) "xxl" else null
                else -> null
            }
        }
        private val CONTAINER_LIKE_TAGS: Set<String> = setOf(
            "div",
            "container",
            "styledcontainer",
            "styled-container",
            "vstack",
            "hstack",
            "flexbox",
            "columnlayout",
            "column",
            "row",
            "aspectratiocontainer",
            "aspect-ratio-container",
            "layeredcontainer",
            "layered-container",
            "hybridcolumnlayout",
            "hybrid-column-layout",
            "hybridsplitnavigationlayout",
            "hybrid-split-navigation-layout",
            "tabcontainer",
            "tab-container",
            "composite",
            "styledcomponent",
            "styled-component",
            "styledslider",
            "styled-slider",
            "card",
            "alert",
            "navbar",
            "bottomnavigationbar",
            "scrollview",
            "lazylist",
            "lazygrid",
            "inputgroup",
            "input-group"
        )
        private val FULL_WIDTH_DEFAULT_TAGS: Set<String> = setOf(
            "navbar",
            "bottomnavigationbar",
            "bottom-navigation-bar",
            "aspectratiocontainer",
            "aspect-ratio-container",
            "inputgroup",
            "input-group"
        )

        private fun matchesBreakpoint(bp: String?, viewportWidthPx: Int): Boolean = when (bp?.lowercase()) {
            null, "" -> true
            "sm" -> viewportWidthPx >= 576
            "md" -> viewportWidthPx >= 768
            "lg" -> viewportWidthPx >= 992
            "xl" -> viewportWidthPx >= 1200
            "xxl" -> viewportWidthPx >= 1400
            else -> false
        }

        private fun breakpointRank(bp: String?): Int = when (bp?.lowercase()) {
            null, "" -> 0
            "sm" -> 1
            "md" -> 2
            "lg" -> 3
            "xl" -> 4
            "xxl" -> 5
            else -> -1
        }

        private fun parseLengthWithCalcOffset(raw: String?): Pair<CssLength?, Float> {
            val cleaned = raw?.trim()?.removeSuffix("!important")?.trim()?.takeIf { it.isNotEmpty() }
                ?: return null to 0f
            return CssLength.parse(cleaned) to 0f
        }

        private fun parseAspectRatioValue(raw: String?): Float? {
            val cleaned = raw?.trim()?.removeSuffix("!important")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            if (cleaned.equals("auto", ignoreCase = true)) return null
            if ('/' in cleaned) {
                val parts = cleaned.split('/')
                val w = safeToFloatOrNull(parts.getOrNull(0))
                val h = safeToFloatOrNull(parts.getOrNull(1))
                if (w != null && h != null && w > 0f && h > 0f) return w / h
            }
            return safeToFloatOrNull(cleaned)?.takeIf { it > 0f }
        }

        private fun parseBsAspectRatioVar(rawPercent: String?): Float? {
            val cleaned = safeToFloatOrNull(rawPercent?.trim()?.removeSuffix("%")) ?: return null
            if (cleaned <= 0f) return null
            return 100f / cleaned
        }

        private fun parseFlexShorthand(rawFlex: String?): Triple<Float, Float, CssLength?>? {
            val cleaned = rawFlex?.trim()?.removeSuffix("!important")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            when (cleaned.lowercase()) {
                "none" -> return Triple(0f, 0f, CssLength.AUTO)
                "auto" -> return Triple(1f, 1f, CssLength.AUTO)
                "initial" -> return Triple(0f, 1f, CssLength.AUTO)
            }
            val tokens = splitAsciiWhitespace(cleaned)
            return when (tokens.size) {
                1 -> {
                    val num = safeToFloatOrNull(tokens[0])
                    if (num != null) Triple(num, 1f, CssLength.percent(0f))
                    else CssLength.parse(tokens[0])?.let { Triple(1f, 1f, it) }
                }
                2 -> {
                    val grow = safeToFloatOrNull(tokens[0]) ?: 0f
                    val secondNum = safeToFloatOrNull(tokens[1])
                    if (secondNum != null && !tokens[1].endsWith("px") && !tokens[1].endsWith("%")) {
                        Triple(grow, secondNum, CssLength.percent(0f))
                    } else {
                        Triple(grow, 1f, CssLength.parse(tokens[1]))
                    }
                }
                else -> {
                    val grow = safeToFloatOrNull(tokens[0]) ?: 0f
                    val shrink = safeToFloatOrNull(tokens[1]) ?: 1f
                    val basis = CssLength.parse(tokens[2])
                    Triple(grow, shrink, basis)
                }
            }
        }

        private fun isContainerLikeTag(normalizedTag: String): Boolean = normalizedTag in CONTAINER_LIKE_TAGS

        private class MutableLayoutBuildState(
            var display: CssDisplay,
            var flexDirection: FlexDirection,
            var flexWrap: FlexWrap,
            var justifyContent: JustifyContent,
            var alignItems: AlignItems,
            var alignSelf: AlignSelf = AlignSelf.AUTO,
            var alignContent: CssAlignContent = CssAlignContent.STRETCH,
            var isGridRow: Boolean,
            var gridColSpan: Int? = null,
            var bestColBpRank: Int = -1,
            var isGridAutoCol: Boolean = false,
            var position: CssPosition,
            var visibility: CssVisibility = CssVisibility.VISIBLE,
            var overflowX: OverflowBehavior = OverflowBehavior.VISIBLE,
            var overflowY: OverflowBehavior = OverflowBehavior.VISIBLE,
            var flexGrow: Float = 0f,
            var flexShrink: Float = 1f,
            var flexBasis: CssLength? = null,
            var aspectRatio: Float? = null,
            var widthLength: CssLength? = null,
            var heightLength: CssLength? = null,
            var minWidthLength: CssLength? = null,
            var minHeightLength: CssLength? = null,
            var maxWidthLength: CssLength? = null,
            var maxHeightLength: CssLength? = null,
            var padTop: Int = 0,
            var padRight: Int = 0,
            var padBottom: Int = 0,
            var padLeft: Int = 0,
            var marTop: CssLength? = null,
            var marRight: CssLength? = null,
            var marBottom: CssLength? = null,
            var marLeft: CssLength? = null,
            var rowGapPx: Int = 0,
            var columnGapPx: Int = 0,
            var borderTop: Int = 0,
            var borderRight: Int = 0,
            var borderBottom: Int = 0,
            var borderLeft: Int = 0
        )

        private fun createInitialState(
            normalizedTag: String,
            normalizedClasses: Set<String>,
            attributes: Map<String, String>,
            padding: EdgeInsets,
            margin: EdgeInsets
        ): MutableLayoutBuildState {
            val isColumnStack = normalizedTag == "vstack" ||
                normalizedTag == "hybridcolumnlayout" ||
                normalizedTag == "hybrid-column-layout" ||
                normalizedTag == "hybridsplitnavigationlayout" ||
                normalizedTag == "hybrid-split-navigation-layout"
            val isInputGroup = normalizedTag == "inputgroup" ||
                normalizedTag == "input-group" ||
                "input-group" in normalizedClasses
            val display = when {
                isInputGroup -> CssDisplay.FLEX
                normalizedTag == "vstack" || normalizedTag == "hybridcolumnlayout" || normalizedTag == "hybrid-column-layout" ||
                    normalizedTag == "hybridsplitnavigationlayout" || normalizedTag == "hybrid-split-navigation-layout" ||
                    normalizedTag == "hstack" || normalizedTag == "flexbox" || normalizedTag == "navbar" ||
                    normalizedTag == "bottomnavigationbar" || normalizedTag == "bottom-navigation-bar" ||
                    normalizedTag == "columnlayout" || normalizedTag == "row" -> CssDisplay.FLEX
                normalizedTag == "span" || normalizedTag == "badge" || normalizedTag == "label" -> CssDisplay.INLINE_BLOCK
                else -> CssDisplay.BLOCK
            }
            val flexDirection = if (isColumnStack) FlexDirection.COLUMN else FlexDirection.ROW
            val flexWrap = if (normalizedTag == "columnlayout" || normalizedTag == "row") FlexWrap.WRAP else FlexWrap.NOWRAP
            val alignItems = if (normalizedTag == "navbar" || normalizedTag == "bottomnavigationbar" || normalizedTag == "bottom-navigation-bar") {
                AlignItems.CENTER
            } else {
                AlignItems.STRETCH
            }
            val position = if (normalizedTag == "aspectratiocontainer" || normalizedTag == "aspect-ratio-container" ||
                normalizedTag == "layeredcontainer" || normalizedTag == "layered-container" ||
                "gui-layered-container" in normalizedClasses ||
                attributes["isLayeredHost"]?.equals("true", ignoreCase = true) == true
            ) {
                CssPosition.RELATIVE
            } else {
                CssPosition.STATIC
            }
            val widthLength = if (normalizedTag in FULL_WIDTH_DEFAULT_TAGS) CssLength.percent(100f) else null
            return MutableLayoutBuildState(
                display = display,
                flexDirection = flexDirection,
                flexWrap = flexWrap,
                justifyContent = JustifyContent.START,
                alignItems = alignItems,
                isGridRow = normalizedTag == "columnlayout" || normalizedTag == "row",
                position = position,
                widthLength = widthLength,
                padTop = padding.top,
                padRight = padding.right,
                padBottom = padding.bottom,
                padLeft = padding.left,
                marTop = if (margin.top != 0) CssLength.px(margin.top) else null,
                marRight = if (margin.right != 0) CssLength.px(margin.right) else null,
                marBottom = if (margin.bottom != 0) CssLength.px(margin.bottom) else null,
                marLeft = if (margin.left != 0) CssLength.px(margin.left) else null
            )
        }

        private fun normalizeClasses(classes: Set<String>): LinkedHashSet<String> {
            val normalizedClasses = LinkedHashSet<String>(classes.size * 2)
            for (rawCls in classes) {
                val trimmed = rawCls.trim()
                if (trimmed.isEmpty()) continue
                var hasWs = false
                for (ch in trimmed) {
                    if (ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r') {
                        hasWs = true
                        break
                    }
                }
                if (!hasWs) {
                    normalizedClasses.add(trimmed.lowercase())
                } else {
                    for (tok in trimmed.split(WHITESPACE_REGEX)) {
                        if (tok.isNotEmpty()) normalizedClasses.add(tok.lowercase())
                    }
                }
            }
            return normalizedClasses
        }

        private fun applyBootstrapUtilityClasses(
            state: MutableLayoutBuildState,
            normalizedClasses: Set<String>,
            viewportWidthPx: Int
        ) {
            var bestDisplayBpRank = -1
            for (cls in normalizedClasses) {
                val dispMatch = parseResponsiveDisplayClass(cls)
                if (dispMatch != null) {
                    val bp = dispMatch.first
                    val rank = breakpointRank(bp)
                    if (matchesBreakpoint(bp, viewportWidthPx) && rank >= bestDisplayBpRank) {
                        bestDisplayBpRank = rank
                        state.display = dispMatch.second
                    }
                    continue
                }

                if (cls.startsWith("col", ignoreCase = true)) {
                    val colSpanMatch = parseColSpanClass(cls)
                    if (colSpanMatch != null) {
                        val bp = colSpanMatch.first
                        val rank = breakpointRank(bp)
                        val span = colSpanMatch.second
                        if (matchesBreakpoint(bp, viewportWidthPx) && rank >= state.bestColBpRank) {
                            state.bestColBpRank = rank
                            state.gridColSpan = span
                        }
                        continue
                    }

                    val colAutoBp = parseColAutoBreakpoint(cls)
                    if (colAutoBp != null) {
                        val bp = colAutoBp.takeIf { it.isNotEmpty() }
                        if (matchesBreakpoint(bp, viewportWidthPx)) {
                            state.isGridAutoCol = true
                        }
                        continue
                    }
                }

                when (cls) {
                    "row" -> {
                        state.isGridRow = true
                        if (state.display != CssDisplay.NONE) state.display = CssDisplay.FLEX
                        state.flexDirection = FlexDirection.ROW
                        if ("flex-nowrap" !in normalizedClasses) {
                            state.flexWrap = FlexWrap.WRAP
                        }
                    }
                    "vstack" -> {
                        if (state.display != CssDisplay.NONE) state.display = CssDisplay.FLEX
                        state.flexDirection = FlexDirection.COLUMN
                    }
                    "hstack" -> {
                        if (state.display != CssDisplay.NONE) state.display = CssDisplay.FLEX
                        state.flexDirection = FlexDirection.ROW
                    }
                    "flex-row" -> state.flexDirection = FlexDirection.ROW
                    "flex-row-reverse" -> state.flexDirection = FlexDirection.ROW_REVERSE
                    "flex-column" -> state.flexDirection = FlexDirection.COLUMN
                    "flex-column-reverse" -> state.flexDirection = FlexDirection.COLUMN_REVERSE
                    "flex-wrap" -> state.flexWrap = FlexWrap.WRAP
                    "flex-nowrap" -> state.flexWrap = FlexWrap.NOWRAP
                    "flex-wrap-reverse" -> state.flexWrap = FlexWrap.WRAP_REVERSE
                    "justify-content-start" -> state.justifyContent = JustifyContent.START
                    "justify-content-end" -> state.justifyContent = JustifyContent.END
                    "justify-content-center" -> state.justifyContent = JustifyContent.CENTER
                    "justify-content-between" -> state.justifyContent = JustifyContent.BETWEEN
                    "justify-content-around" -> state.justifyContent = JustifyContent.AROUND
                    "justify-content-evenly" -> state.justifyContent = JustifyContent.EVENLY
                    "align-items-start" -> state.alignItems = AlignItems.START
                    "align-items-end" -> state.alignItems = AlignItems.END
                    "align-items-center" -> state.alignItems = AlignItems.CENTER
                    "align-items-baseline" -> state.alignItems = AlignItems.BASELINE
                    "align-items-stretch" -> state.alignItems = AlignItems.STRETCH
                    "align-self-auto" -> state.alignSelf = AlignSelf.AUTO
                    "align-self-start" -> state.alignSelf = AlignSelf.START
                    "align-self-end" -> state.alignSelf = AlignSelf.END
                    "align-self-center" -> state.alignSelf = AlignSelf.CENTER
                    "align-self-baseline" -> state.alignSelf = AlignSelf.BASELINE
                    "align-self-stretch" -> state.alignSelf = AlignSelf.STRETCH
                    "flex-grow-0" -> state.flexGrow = 0f
                    "flex-grow-1", "flex-fill" -> state.flexGrow = 1f
                    "flex-shrink-0" -> state.flexShrink = 0f
                    "flex-shrink-1" -> state.flexShrink = 1f
                    "w-25" -> state.widthLength = CssLength.percent(25f)
                    "w-50" -> state.widthLength = CssLength.percent(50f)
                    "w-75" -> state.widthLength = CssLength.percent(75f)
                    "w-100", "vw-100", "min-vw-100" -> state.widthLength = CssLength.percent(100f)
                    "w-auto" -> state.widthLength = CssLength.AUTO
                    "mw-100" -> state.maxWidthLength = CssLength.percent(100f)
                    "h-25" -> state.heightLength = CssLength.percent(25f)
                    "h-50" -> state.heightLength = CssLength.percent(50f)
                    "h-75" -> state.heightLength = CssLength.percent(75f)
                    "h-100", "vh-100", "min-vh-100" -> state.heightLength = CssLength.percent(100f)
                    "h-auto" -> state.heightLength = CssLength.AUTO
                    "mh-100" -> state.maxHeightLength = CssLength.percent(100f)
                    "position-static" -> state.position = CssPosition.STATIC
                    "position-relative" -> state.position = CssPosition.RELATIVE
                    "position-absolute" -> state.position = CssPosition.ABSOLUTE
                    "position-fixed" -> state.position = CssPosition.FIXED
                    "position-sticky" -> state.position = CssPosition.STICKY
                    "overflow-auto" -> {
                        state.overflowX = OverflowBehavior.AUTO
                        state.overflowY = OverflowBehavior.AUTO
                    }
                    "overflow-hidden" -> {
                        state.overflowX = OverflowBehavior.HIDDEN
                        state.overflowY = OverflowBehavior.HIDDEN
                    }
                    "overflow-visible" -> {
                        state.overflowX = OverflowBehavior.VISIBLE
                        state.overflowY = OverflowBehavior.VISIBLE
                    }
                    "overflow-scroll" -> {
                        state.overflowX = OverflowBehavior.SCROLL
                        state.overflowY = OverflowBehavior.SCROLL
                    }
                    "overflow-clip" -> {
                        state.overflowX = OverflowBehavior.CLIP
                        state.overflowY = OverflowBehavior.CLIP
                    }
                    "visible" -> state.visibility = CssVisibility.VISIBLE
                    "invisible" -> state.visibility = CssVisibility.HIDDEN
                    "ratio" -> {
                        state.position = CssPosition.RELATIVE
                        if (state.widthLength == null) state.widthLength = CssLength.percent(100f)
                        if (state.aspectRatio == null) state.aspectRatio = 16f / 9f
                    }
                    "ratio-1x1" -> state.aspectRatio = 1f
                    "ratio-4x3" -> state.aspectRatio = 4f / 3f
                    "ratio-16x9" -> state.aspectRatio = 16f / 9f
                    "ratio-21x9" -> state.aspectRatio = 21f / 9f
                    "hybrid-columns-row", "gui-hybrid-columns-row" -> {
                        if (state.flexGrow == 0f) state.flexGrow = 1f
                        state.flexWrap = FlexWrap.NOWRAP
                    }
                    "mt-auto" -> state.marTop = CssLength.AUTO
                    "mb-auto" -> state.marBottom = CssLength.AUTO
                    "ms-auto", "ml-auto" -> state.marLeft = CssLength.AUTO
                    "me-auto", "mr-auto" -> state.marRight = CssLength.AUTO
                    "mx-auto" -> {
                        state.marLeft = CssLength.AUTO
                        state.marRight = CssLength.AUTO
                    }
                    "my-auto" -> {
                        state.marTop = CssLength.AUTO
                        state.marBottom = CssLength.AUTO
                    }
                    else -> {
                        when {
                            cls.startsWith("gap-") || cls.startsWith("g-") -> {
                                val tok = cls.substringAfter('-')
                                SpacingScale.fromToken(tok)?.toPixels()?.let {
                                    state.rowGapPx = it
                                    state.columnGapPx = it
                                }
                            }
                            cls.startsWith("row-gap-") || cls.startsWith("gy-") -> {
                                val tok = cls.substringAfterLast('-')
                                SpacingScale.fromToken(tok)?.toPixels()?.let { state.rowGapPx = it }
                            }
                            cls.startsWith("column-gap-") || cls.startsWith("gx-") -> {
                                val tok = cls.substringAfterLast('-')
                                SpacingScale.fromToken(tok)?.toPixels()?.let { state.columnGapPx = it }
                            }
                            cls.startsWith("p-") -> {
                                SpacingScale.fromToken(cls.removePrefix("p-"))?.toPixels()?.let {
                                    state.padTop = it; state.padRight = it; state.padBottom = it; state.padLeft = it
                                }
                            }
                            cls.startsWith("px-") -> {
                                SpacingScale.fromToken(cls.removePrefix("px-"))?.toPixels()?.let {
                                    state.padLeft = it; state.padRight = it
                                }
                            }
                            cls.startsWith("py-") -> {
                                SpacingScale.fromToken(cls.removePrefix("py-"))?.toPixels()?.let {
                                    state.padTop = it; state.padBottom = it
                                }
                            }
                            cls.startsWith("pt-") -> SpacingScale.fromToken(cls.removePrefix("pt-"))?.toPixels()?.let { state.padTop = it }
                            cls.startsWith("pb-") -> SpacingScale.fromToken(cls.removePrefix("pb-"))?.toPixels()?.let { state.padBottom = it }
                            cls.startsWith("ps-") -> SpacingScale.fromToken(cls.removePrefix("ps-"))?.toPixels()?.let { state.padLeft = it }
                            cls.startsWith("pe-") -> SpacingScale.fromToken(cls.removePrefix("pe-"))?.toPixels()?.let { state.padRight = it }
                            cls.startsWith("m-") -> {
                                SpacingScale.fromToken(cls.removePrefix("m-"))?.toPixels()?.let {
                                    val len = CssLength.px(it)
                                    state.marTop = len; state.marRight = len; state.marBottom = len; state.marLeft = len
                                }
                            }
                            cls.startsWith("mx-") -> {
                                SpacingScale.fromToken(cls.removePrefix("mx-"))?.toPixels()?.let {
                                    val len = CssLength.px(it)
                                    state.marLeft = len; state.marRight = len
                                }
                            }
                            cls.startsWith("my-") -> {
                                SpacingScale.fromToken(cls.removePrefix("my-"))?.toPixels()?.let {
                                    val len = CssLength.px(it)
                                    state.marTop = len; state.marBottom = len
                                }
                            }
                            cls.startsWith("mt-") -> SpacingScale.fromToken(cls.removePrefix("mt-"))?.toPixels()?.let { state.marTop = CssLength.px(it) }
                            cls.startsWith("mb-") -> SpacingScale.fromToken(cls.removePrefix("mb-"))?.toPixels()?.let { state.marBottom = CssLength.px(it) }
                            cls.startsWith("ms-") -> SpacingScale.fromToken(cls.removePrefix("ms-"))?.toPixels()?.let { state.marLeft = CssLength.px(it) }
                            cls.startsWith("me-") -> SpacingScale.fromToken(cls.removePrefix("me-"))?.toPixels()?.let { state.marRight = CssLength.px(it) }
                        }
                    }
                }
            }
        }

        private fun finalizeSnapshot(
            state: MutableLayoutBuildState,
            normalizedTag: String,
            normalizedClasses: Set<String>,
            attributes: Map<String, String>,
            topLength: CssLength?,
            rightLength: CssLength?,
            bottomLength: CssLength?,
            leftLength: CssLength?,
            boxSizing: CssBoxSizing,
            zIndex: Int,
            transforms: FloatArray,
            hasExplicitHeightStyle: Boolean,
            explicitBounds: Rect = Rect.ZERO
        ): LayoutStyleSnapshot {
            val rawLayerSizing = attributes["layerSizingMode"] ?: attributes["layerRole"]
            val layerRole = when {
                rawLayerSizing.equals("FILL", ignoreCase = true) || "gui-layer-fill" in normalizedClasses -> "fill"
                rawLayerSizing.equals("FLOAT", ignoreCase = true) ||
                    rawLayerSizing.equals("FLOATING", ignoreCase = true) ||
                    "gui-layer-float" in normalizedClasses -> "floating"
                else -> null
            }
            val layerAlignment = attributes["layerAlignment"]?.takeIf { it.isNotBlank() }?.let { raw ->
                LayerAlignment.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
            }
            val layerOffsetXPx = safeToIntOrNull(attributes["layerOffsetXPx"])
                ?: safeToIntOrNull(attributes["offsetXPx"])
                ?: 0
            val layerOffsetYPx = safeToIntOrNull(attributes["layerOffsetYPx"])
                ?: safeToIntOrNull(attributes["offsetYPx"])
                ?: 0
            val layerLeftPercent = safeToFloatOrNull(attributes["layerLeftPercent"])
                ?: safeToFloatOrNull(attributes["leftPercent"])
            val layerTopPercent = safeToFloatOrNull(attributes["layerTopPercent"])
                ?: safeToFloatOrNull(attributes["topPercent"])
            val layerRightPx = safeToIntOrNull(attributes["layerRightPx"])
                ?: safeToIntOrNull(attributes["rightPx"])
            val layerBottomPx = safeToIntOrNull(attributes["layerBottomPx"])
                ?: safeToIntOrNull(attributes["bottomPx"])

            if (layerRole != null && state.position == CssPosition.STATIC) {
                state.position = CssPosition.ABSOLUTE
            }

            val containerLike = isContainerLikeTag(normalizedTag)
            if (state.widthLength == null && explicitBounds.width > 0 && state.gridColSpan == null && !state.isGridAutoCol && state.flexGrow == 0f && !containerLike) {
                state.widthLength = CssLength.px(explicitBounds.width)
            }
            if (state.heightLength == null && explicitBounds.height > 0 && state.aspectRatio == null && state.flexGrow == 0f && !containerLike) {
                state.heightLength = CssLength.px(explicitBounds.height)
            }
            if (state.aspectRatio != null && !hasExplicitHeightStyle && "h-100" !in normalizedClasses) {
                state.heightLength = null
            }

            return LayoutStyleSnapshot(
                display = state.display,
                visibility = state.visibility,
                position = state.position,
                top = topLength,
                right = rightLength,
                bottom = bottomLength,
                left = leftLength,
                boxSizing = boxSizing,
                width = state.widthLength,
                height = state.heightLength,
                minWidth = state.minWidthLength,
                minHeight = state.minHeightLength,
                maxWidth = state.maxWidthLength,
                maxHeight = state.maxHeightLength,
                aspectRatio = state.aspectRatio,
                marginTop = state.marTop,
                marginRight = state.marRight,
                marginBottom = state.marBottom,
                marginLeft = state.marLeft,
                padding = EdgeInsets(state.padTop, state.padRight, state.padBottom, state.padLeft),
                border = EdgeInsets(state.borderTop, state.borderRight, state.borderBottom, state.borderLeft),
                flexDirection = state.flexDirection,
                flexWrap = state.flexWrap,
                justifyContent = state.justifyContent,
                alignItems = state.alignItems,
                alignSelf = state.alignSelf,
                alignContent = state.alignContent,
                flexGrow = state.flexGrow,
                flexShrink = state.flexShrink,
                flexBasis = state.flexBasis,
                rowGapPx = state.rowGapPx,
                columnGapPx = state.columnGapPx,
                gridColSpan = state.gridColSpan,
                isGridAutoCol = state.isGridAutoCol,
                isGridRow = state.isGridRow,
                overflowX = state.overflowX,
                overflowY = state.overflowY,
                zIndex = zIndex,
                translateXPercent = transforms[0],
                translateYPercent = transforms[1],
                translateXPx = transforms[2],
                translateYPx = transforms[3],
                layerRole = layerRole,
                layerAlignment = layerAlignment,
                layerOffsetXPx = layerOffsetXPx,
                layerOffsetYPx = layerOffsetYPx,
                layerLeftPercent = layerLeftPercent,
                layerTopPercent = layerTopPercent,
                layerRightPx = layerRightPx,
                layerBottomPx = layerBottomPx
            )
        }

        fun fromComponent(
            component: AbstractComponent,
            viewportWidthPx: Int = 1280,
            viewportHeightPx: Int = 800,
            densityScale: Float = 1f,
            fontScale: Float = 1f
        ): LayoutStyleSnapshot {
            if (!component.isVisible) {
                return LayoutStyleSnapshot(display = CssDisplay.NONE)
            }
            val compStyle = component.peekComponentStyle()
            val computed = if (component.computedStyle != null) component.resolveEffectiveStyle() else null

            val allClasses = LinkedHashSet<String>()
            if (component.componentClassPrefix.isNotBlank()) {
                allClasses.addAll(splitAsciiWhitespace(component.componentClassPrefix))
            }
            component.peekComponentBootstrap()?.let { bootstrap ->
                allClasses.addAll(bootstrap.toEnumClassSet(component.componentClassPrefix))
            }
            allClasses.addAll(component.getClasses())
            when (component) {
                is AspectRatioContainer -> allClasses.add("ratio")
                is LayeredContainer -> allClasses.add("gui-layered-container")
                is VStack -> {
                    allClasses.add("d-flex")
                    allClasses.add("flex-column")
                }
                is HStack -> {
                    allClasses.add("d-flex")
                    allClasses.add("flex-row")
                }
                is FlexBox -> allClasses.add("d-flex")
                is Navbar -> allClasses.add("navbar")
                is BottomNavigationBar -> allClasses.add("bottom-navigation-bar")
            }

            return buildFromTypedStyle(
                tagName = component.htmlTag,
                classes = allClasses,
                attributes = component.getAttributes(),
                computedStyle = computed,
                componentStyle = compStyle,
                visible = true,
                viewportWidthPx = viewportWidthPx,
                viewportHeightPx = viewportHeightPx,
                densityScale = densityScale,
                fontScale = fontScale,
                aspectRatioOverride = (component as? AspectRatioContainer)?.effectiveAspectRatio
            )
        }

        fun fromTypedStyle(
            tagName: String,
            classes: Set<String>,
            attributes: Map<String, String>,
            computedStyle: ComputedStyle? = null,
            componentStyle: ComponentStyle? = null,
            explicitBounds: Rect = Rect.ZERO,
            padding: EdgeInsets = EdgeInsets.ZERO,
            margin: EdgeInsets = EdgeInsets.ZERO,
            visible: Boolean = true,
            viewportWidthPx: Int = 1280,
            viewportHeightPx: Int = 800
        ): LayoutStyleSnapshot = buildFromTypedStyle(
            tagName = tagName,
            classes = classes,
            attributes = attributes,
            computedStyle = computedStyle,
            componentStyle = componentStyle,
            explicitBounds = explicitBounds,
            padding = padding,
            margin = margin,
            visible = visible,
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx
        )

        private fun buildFromTypedStyle(
            tagName: String,
            classes: Set<String>,
            attributes: Map<String, String>,
            computedStyle: ComputedStyle? = null,
            componentStyle: ComponentStyle? = null,
            explicitBounds: Rect = Rect.ZERO,
            padding: EdgeInsets = EdgeInsets.ZERO,
            margin: EdgeInsets = EdgeInsets.ZERO,
            visible: Boolean = true,
            viewportWidthPx: Int = 1280,
            viewportHeightPx: Int = 800,
            densityScale: Float = 1f,
            fontScale: Float = 1f,
            aspectRatioOverride: Float? = null
        ): LayoutStyleSnapshot {
            if (!visible) {
                return LayoutStyleSnapshot(display = CssDisplay.NONE)
            }
            val effectiveStyle: ComputedStyle? = when {
                computedStyle != null && componentStyle != null && !componentStyle.isEmpty() ->
                    componentStyle.toComputedStyle(computedStyle)
                computedStyle != null -> computedStyle
                componentStyle != null && !componentStyle.isEmpty() ->
                    componentStyle.toComputedStyle(null)
                else -> null
            }

            val normalizedTag = tagName.trim().lowercase().removePrefix("genericui:")
            val normalizedClasses = normalizeClasses(classes)
            val state = createInitialState(
                normalizedTag = normalizedTag,
                normalizedClasses = normalizedClasses,
                attributes = attributes,
                padding = padding,
                margin = margin
            )
            applyBootstrapUtilityClasses(state, normalizedClasses, viewportWidthPx)
            if (aspectRatioOverride != null) {
                state.aspectRatio = aspectRatioOverride
            }

            val resolveCtx = CssResolveContext(
                viewportWidthPx = viewportWidthPx.toFloat(),
                viewportHeightPx = viewportHeightPx.toFloat(),
                densityScale = densityScale,
                fontScale = fontScale
            )

            if (effectiveStyle != null) {
                effectiveStyle.display?.let { state.display = it }
                if ("d-none" in normalizedClasses && componentStyle?.isImportant(CssProperty.DISPLAY) != true) {
                    state.display = CssDisplay.NONE
                }
                effectiveStyle.visibility?.let { state.visibility = it }
                effectiveStyle.position?.let { state.position = it }
                effectiveStyle.flexDirection?.let { state.flexDirection = it }
                effectiveStyle.flexWrap?.let { state.flexWrap = it }
                effectiveStyle.justifyContent?.let { state.justifyContent = it }
                effectiveStyle.alignItems?.let { state.alignItems = it }
                effectiveStyle.alignSelf?.let { state.alignSelf = it }
                effectiveStyle.alignContent?.let { state.alignContent = it }
                effectiveStyle.flexGrow?.let { state.flexGrow = it }
                effectiveStyle.flexShrink?.let { state.flexShrink = it }
                effectiveStyle.flexBasis?.let { state.flexBasis = it }

                effectiveStyle.gap?.resolvePx(resolveCtx)?.roundToInt()?.let {
                    state.rowGapPx = it
                    state.columnGapPx = it
                }
                effectiveStyle.rowGap?.resolvePx(resolveCtx)?.roundToInt()?.let { state.rowGapPx = it }
                effectiveStyle.columnGap?.resolvePx(resolveCtx)?.roundToInt()?.let { state.columnGapPx = it }

                effectiveStyle.width?.let { state.widthLength = it }
                effectiveStyle.height?.let { state.heightLength = it }
                effectiveStyle.minWidth?.let { state.minWidthLength = it }
                effectiveStyle.minHeight?.let { state.minHeightLength = it }
                effectiveStyle.maxWidth?.let { state.maxWidthLength = it }
                effectiveStyle.maxHeight?.let { state.maxHeightLength = it }

                effectiveStyle.padding?.let { p ->
                    p.top.resolvePx(resolveCtx)?.roundToInt()?.let { state.padTop = it }
                    p.right.resolvePx(resolveCtx)?.roundToInt()?.let { state.padRight = it }
                    p.bottom.resolvePx(resolveCtx)?.roundToInt()?.let { state.padBottom = it }
                    p.left.resolvePx(resolveCtx)?.roundToInt()?.let { state.padLeft = it }
                }
                effectiveStyle.paddingTop?.resolvePx(resolveCtx)?.roundToInt()?.let { state.padTop = it }
                effectiveStyle.paddingRight?.resolvePx(resolveCtx)?.roundToInt()?.let { state.padRight = it }
                effectiveStyle.paddingBottom?.resolvePx(resolveCtx)?.roundToInt()?.let { state.padBottom = it }
                effectiveStyle.paddingLeft?.resolvePx(resolveCtx)?.roundToInt()?.let { state.padLeft = it }

                effectiveStyle.margin?.let { m ->
                    state.marTop = m.top
                    state.marRight = m.right
                    state.marBottom = m.bottom
                    state.marLeft = m.left
                }
                effectiveStyle.marginTop?.let { state.marTop = it }
                effectiveStyle.marginRight?.let { state.marRight = it }
                effectiveStyle.marginBottom?.let { state.marBottom = it }
                effectiveStyle.marginLeft?.let { state.marLeft = it }

                effectiveStyle.borderWidth?.let { bw ->
                    state.borderTop = bw.top.resolvePx(resolveCtx)?.roundToInt() ?: 0
                    state.borderRight = bw.right.resolvePx(resolveCtx)?.roundToInt() ?: 0
                    state.borderBottom = bw.bottom.resolvePx(resolveCtx)?.roundToInt() ?: 0
                    state.borderLeft = bw.left.resolvePx(resolveCtx)?.roundToInt() ?: 0
                }
                effectiveStyle.borderTopWidth?.resolvePx(resolveCtx)?.roundToInt()?.let { state.borderTop = it }
                effectiveStyle.borderRightWidth?.resolvePx(resolveCtx)?.roundToInt()?.let { state.borderRight = it }
                effectiveStyle.borderBottomWidth?.resolvePx(resolveCtx)?.roundToInt()?.let { state.borderBottom = it }
                effectiveStyle.borderLeftWidth?.resolvePx(resolveCtx)?.roundToInt()?.let { state.borderLeft = it }

                if (effectiveStyle.overflow != null || effectiveStyle.overflowX != null || effectiveStyle.overflowY != null) {
                    val fallbackOv = if (state.overflowX == state.overflowY) state.overflowX else OverflowBehavior.VISIBLE
                    val (effOvX, effOvY) = effectiveStyle.resolveEffectiveOverflowAxes(fallbackOv)
                    state.overflowX = effOvX
                    state.overflowY = effOvY
                }
            } else if ("d-none" in normalizedClasses) {
                state.display = CssDisplay.NONE
            }

            safeToIntOrNull(attributes["gapPx"])?.let {
                state.rowGapPx = it
                state.columnGapPx = it
            }

            val bsAspectVar = componentStyle?.customProperties?.get("--bs-aspect-ratio")
                ?: effectiveStyle?.customProperties?.get("--bs-aspect-ratio")
            when (bsAspectVar) {
                is CssCustomPropertyValue.Number -> if (bsAspectVar.length.value > 0f) {
                    state.aspectRatio = 100f / bsAspectVar.length.value
                }
                is CssCustomPropertyValue.RawTokens -> parseBsAspectRatioVar(bsAspectVar.raw)?.let { state.aspectRatio = it }
                else -> Unit
            }
            effectiveStyle?.aspectRatio?.numericRatio?.takeIf { it > 0f }?.let { state.aspectRatio = it }
            safeToFloatOrNull(attributes["aspectRatio"])?.takeIf { it > 0f }?.let { state.aspectRatio = it }

            val transforms = extractTransformTranslate(effectiveStyle?.transform, resolveCtx)
            val zIndex = effectiveStyle?.zIndex
                ?: safeToIntOrNull(attributes["layerZIndex"])
                ?: safeToIntOrNull(attributes["zIndex"])
                ?: 0

            return finalizeSnapshot(
                state = state,
                normalizedTag = normalizedTag,
                normalizedClasses = normalizedClasses,
                attributes = attributes,
                topLength = effectiveStyle?.top,
                rightLength = effectiveStyle?.right,
                bottomLength = effectiveStyle?.bottom,
                leftLength = effectiveStyle?.left,
                boxSizing = effectiveStyle?.boxSizing ?: CssBoxSizing.BORDER_BOX,
                zIndex = zIndex,
                transforms = transforms,
                hasExplicitHeightStyle = effectiveStyle?.height != null,
                explicitBounds = explicitBounds
            )
        }

        fun fromAttributesAndStyles(
            tagName: String,
            classes: Set<String>,
            attributes: Map<String, String>,
            styleProps: Map<String, String>,
            explicitBounds: Rect = Rect.ZERO,
            padding: EdgeInsets = EdgeInsets.ZERO,
            margin: EdgeInsets = EdgeInsets.ZERO,
            visible: Boolean = true,
            viewportWidthPx: Int = 1280,
            viewportHeightPx: Int = 800
        ): LayoutStyleSnapshot {
            val normalizedTag = tagName.trim().lowercase().removePrefix("genericui:")
            val normalizedClasses = normalizeClasses(classes)

            val normalizedStyle = linkedMapOf<String, String>()
            for ((k, v) in styleProps) {
                val cleanVal = v.trim().removeSuffix("!important").trim()
                if (cleanVal.isNotEmpty()) {
                    normalizedStyle[k.trim().lowercase()] = cleanVal
                }
            }

            if (!visible) {
                return LayoutStyleSnapshot(display = CssDisplay.NONE)
            }

            val state = createInitialState(normalizedTag, normalizedClasses, attributes, padding, margin)
            applyBootstrapUtilityClasses(state, normalizedClasses, viewportWidthPx)

            // 3. Apply CSS inline & stylesheet declarations (overriding class defaults unless d-none was set)
            normalizedStyle["display"]?.let { raw ->
                CssDisplay.fromCss(raw)?.let { state.display = it }
            }
            if ("d-none" in normalizedClasses) {
                state.display = CssDisplay.NONE
            }
            normalizedStyle["visibility"]?.let { raw ->
                CssVisibility.fromCss(raw)?.let { state.visibility = it }
            }
            normalizedStyle["position"]?.let { raw ->
                CssPosition.fromCss(raw)?.let { state.position = it }
            }
            val boxSizing = CssBoxSizing.fromCss(normalizedStyle["box-sizing"]) ?: CssBoxSizing.BORDER_BOX

            normalizedStyle["flex-direction"]?.let { raw ->
                when (raw.lowercase()) {
                    "row" -> state.flexDirection = FlexDirection.ROW
                    "row-reverse" -> state.flexDirection = FlexDirection.ROW_REVERSE
                    "column" -> state.flexDirection = FlexDirection.COLUMN
                    "column-reverse" -> state.flexDirection = FlexDirection.COLUMN_REVERSE
                }
            }
            normalizedStyle["flex-wrap"]?.let { raw ->
                when (raw.lowercase()) {
                    "nowrap" -> state.flexWrap = FlexWrap.NOWRAP
                    "wrap" -> state.flexWrap = FlexWrap.WRAP
                    "wrap-reverse" -> state.flexWrap = FlexWrap.WRAP_REVERSE
                }
            }
            normalizedStyle["justify-content"]?.let { raw ->
                when (raw.lowercase()) {
                    "flex-start", "start", "left" -> state.justifyContent = JustifyContent.START
                    "flex-end", "end", "right" -> state.justifyContent = JustifyContent.END
                    "center" -> state.justifyContent = JustifyContent.CENTER
                    "space-between" -> state.justifyContent = JustifyContent.BETWEEN
                    "space-around" -> state.justifyContent = JustifyContent.AROUND
                    "space-evenly" -> state.justifyContent = JustifyContent.EVENLY
                }
            }
            normalizedStyle["align-items"]?.let { raw ->
                when (raw.lowercase()) {
                    "flex-start", "start", "self-start" -> state.alignItems = AlignItems.START
                    "flex-end", "end", "self-end" -> state.alignItems = AlignItems.END
                    "center" -> state.alignItems = AlignItems.CENTER
                    "baseline" -> state.alignItems = AlignItems.BASELINE
                    "stretch" -> state.alignItems = AlignItems.STRETCH
                }
            }
            normalizedStyle["align-self"]?.let { raw ->
                when (raw.lowercase()) {
                    "auto" -> state.alignSelf = AlignSelf.AUTO
                    "flex-start", "start", "self-start" -> state.alignSelf = AlignSelf.START
                    "flex-end", "end", "self-end" -> state.alignSelf = AlignSelf.END
                    "center" -> state.alignSelf = AlignSelf.CENTER
                    "baseline" -> state.alignSelf = AlignSelf.BASELINE
                    "stretch" -> state.alignSelf = AlignSelf.STRETCH
                }
            }
            normalizedStyle["align-content"]?.let { raw ->
                CssAlignContent.fromCss(raw)?.let { state.alignContent = it }
            }

            parseFlexShorthand(normalizedStyle["flex"])?.let { (g, s, b) ->
                state.flexGrow = g
                state.flexShrink = s
                state.flexBasis = b
            }
            safeToFloatOrNull(normalizedStyle["flex-grow"])?.let { state.flexGrow = it }
            safeToFloatOrNull(normalizedStyle["flex-shrink"])?.let { state.flexShrink = it }
            normalizedStyle["flex-basis"]?.let { raw ->
                CssLength.parse(raw)?.let { state.flexBasis = it }
            }
            safeToFloatOrNull(attributes["flexGrow"])?.let { state.flexGrow = it }
            safeToFloatOrNull(attributes["flexShrink"])?.let { state.flexShrink = it }
            attributes["flexBasis"]?.let { raw -> CssLength.parse(raw)?.let { state.flexBasis = it } }

            val gapResolveCtx = CssResolveContext(
                viewportWidthPx = viewportWidthPx.toFloat(),
                viewportHeightPx = viewportHeightPx.toFloat()
            )
            normalizedStyle["gap"]?.let { raw ->
                val parts = splitAsciiWhitespace(raw)
                val r = CssLength.parse(parts.getOrNull(0))?.resolvePx(gapResolveCtx)?.roundToInt()
                val c = CssLength.parse(parts.getOrNull(1) ?: parts.getOrNull(0))?.resolvePx(gapResolveCtx)?.roundToInt()
                if (r != null) state.rowGapPx = r
                if (c != null) state.columnGapPx = c
            }
            normalizedStyle["row-gap"]?.let { raw ->
                CssLength.parse(raw)?.resolvePx(gapResolveCtx)?.roundToInt()?.let { state.rowGapPx = it }
            }
            normalizedStyle["column-gap"]?.let { raw ->
                CssLength.parse(raw)?.resolvePx(gapResolveCtx)?.roundToInt()?.let { state.columnGapPx = it }
            }
            safeToIntOrNull(attributes["gapPx"])?.let {
                state.rowGapPx = it
                state.columnGapPx = it
            }

            parseBsAspectRatioVar(normalizedStyle["--bs-aspect-ratio"])?.let { state.aspectRatio = it }
            parseAspectRatioValue(normalizedStyle["aspect-ratio"])?.let { state.aspectRatio = it }
            safeToFloatOrNull(attributes["aspectRatio"])?.takeIf { it > 0f }?.let { state.aspectRatio = it }

            normalizedStyle["width"]?.let { raw -> CssLength.parse(raw)?.let { state.widthLength = it } }
            normalizedStyle["height"]?.let { raw -> CssLength.parse(raw)?.let { state.heightLength = it } }
            normalizedStyle["min-width"]?.let { raw -> CssLength.parse(raw)?.let { state.minWidthLength = it } }
            normalizedStyle["min-height"]?.let { raw -> CssLength.parse(raw)?.let { state.minHeightLength = it } }
            normalizedStyle["max-width"]?.let { raw -> CssLength.parse(raw)?.let { state.maxWidthLength = it } }
            normalizedStyle["max-height"]?.let { raw -> CssLength.parse(raw)?.let { state.maxHeightLength = it } }

            CssEdgeLengths.parse(normalizedStyle["padding"])?.toEdgeInsets()?.let {
                state.padTop = it.top; state.padRight = it.right; state.padBottom = it.bottom; state.padLeft = it.left
            }
            CssLength.parse(normalizedStyle["padding-top"] ?: normalizedStyle["padding-block"])?.resolvePx()?.roundToInt()?.let { state.padTop = it }
            CssLength.parse(normalizedStyle["padding-right"] ?: normalizedStyle["padding-inline"])?.resolvePx()?.roundToInt()?.let { state.padRight = it }
            CssLength.parse(normalizedStyle["padding-bottom"] ?: normalizedStyle["padding-block"])?.resolvePx()?.roundToInt()?.let { state.padBottom = it }
            CssLength.parse(normalizedStyle["padding-left"] ?: normalizedStyle["padding-inline"])?.resolvePx()?.roundToInt()?.let { state.padLeft = it }

            normalizedStyle["margin"]?.let { raw ->
                val parts = raw.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }.map { CssLength.parse(it) }
                when (parts.size) {
                    1 -> { state.marTop = parts[0]; state.marRight = parts[0]; state.marBottom = parts[0]; state.marLeft = parts[0] }
                    2 -> { state.marTop = parts[0]; state.marBottom = parts[0]; state.marRight = parts[1]; state.marLeft = parts[1] }
                    3 -> { state.marTop = parts[0]; state.marRight = parts[1]; state.marLeft = parts[1]; state.marBottom = parts[2] }
                    4 -> { state.marTop = parts[0]; state.marRight = parts[1]; state.marBottom = parts[2]; state.marLeft = parts[3] }
                }
            }
            normalizedStyle["margin-top"]?.let { CssLength.parse(it)?.let { l -> state.marTop = l } }
            normalizedStyle["margin-right"]?.let { CssLength.parse(it)?.let { l -> state.marRight = l } }
            normalizedStyle["margin-bottom"]?.let { CssLength.parse(it)?.let { l -> state.marBottom = l } }
            normalizedStyle["margin-left"]?.let { CssLength.parse(it)?.let { l -> state.marLeft = l } }

            val borderBase = CssLength.parse(normalizedStyle["border-width"])?.resolvePx()?.roundToInt()
                ?: normalizedStyle["border"]?.let { raw ->
                    splitAsciiWhitespace(raw).firstNotNullOfOrNull { tok ->
                        CssLength.parse(tok)?.resolvePx()?.roundToInt()
                    }
                } ?: 0
            state.borderTop = CssLength.parse(normalizedStyle["border-top-width"])?.resolvePx()?.roundToInt() ?: borderBase
            state.borderRight = CssLength.parse(normalizedStyle["border-right-width"])?.resolvePx()?.roundToInt() ?: borderBase
            state.borderBottom = CssLength.parse(normalizedStyle["border-bottom-width"])?.resolvePx()?.roundToInt() ?: borderBase
            state.borderLeft = CssLength.parse(normalizedStyle["border-left-width"])?.resolvePx()?.roundToInt() ?: borderBase

            normalizedStyle["overflow"]?.let { raw ->
                val ov = parseOverflowValue(raw)
                if (ov != null) {
                    state.overflowX = ov
                    state.overflowY = ov
                }
            }
            normalizedStyle["overflow-x"]?.let { raw -> parseOverflowValue(raw)?.let { state.overflowX = it } }
            normalizedStyle["overflow-y"]?.let { raw -> parseOverflowValue(raw)?.let { state.overflowY = it } }

            val insetLength = CssLength.parse(normalizedStyle["inset"])
            val (parsedTop, calcTopOffsetPx) = parseLengthWithCalcOffset(normalizedStyle["top"])
            val (parsedRight, _) = parseLengthWithCalcOffset(normalizedStyle["right"])
            val (parsedBottom, _) = parseLengthWithCalcOffset(normalizedStyle["bottom"])
            val (parsedLeft, calcLeftOffsetPx) = parseLengthWithCalcOffset(normalizedStyle["left"])

            val topLength = parsedTop ?: insetLength
            val rightLength = parsedRight ?: insetLength
            val bottomLength = parsedBottom ?: insetLength
            val leftLength = parsedLeft ?: insetLength

            val transforms = parseTransformTranslate(
                normalizedStyle["transform"],
                CssResolveContext(viewportWidthPx = viewportWidthPx.toFloat(), viewportHeightPx = viewportHeightPx.toFloat())
            )
            transforms[2] += calcLeftOffsetPx
            transforms[3] += calcTopOffsetPx

            val zIndex = safeToIntOrNull(normalizedStyle["z-index"])
                ?: safeToIntOrNull(attributes["layerZIndex"])
                ?: safeToIntOrNull(attributes["zIndex"])
                ?: 0

            return finalizeSnapshot(
                state = state,
                normalizedTag = normalizedTag,
                normalizedClasses = normalizedClasses,
                attributes = attributes,
                topLength = topLength,
                rightLength = rightLength,
                bottomLength = bottomLength,
                leftLength = leftLength,
                boxSizing = boxSizing,
                zIndex = zIndex,
                transforms = transforms,
                hasExplicitHeightStyle = "height" in normalizedStyle,
                explicitBounds = explicitBounds
            )
        }

        private fun parseOverflowValue(raw: String): OverflowBehavior? = when (raw.trim().lowercase()) {
            "auto" -> OverflowBehavior.AUTO
            "hidden" -> OverflowBehavior.HIDDEN
            "visible" -> OverflowBehavior.VISIBLE
            "scroll" -> OverflowBehavior.SCROLL
            "clip" -> OverflowBehavior.CLIP
            else -> null
        }
    }
}
