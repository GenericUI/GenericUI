package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.style.color.BootstrapColorPalette

/**
 * Pure-text Curses [TextNativeImpl] supporting single-line and wrapped multi-line text with optional [maxLines].
 */
internal class CursesTextNativeImpl(
    val component: Label = Text(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle(component.htmlTag, component.componentClassPrefix),
    componentClassPrefix = component.componentClassPrefix,
    onTriggerRelayout = onTriggerRelayout
), TextNativeImpl<CursesWidgetHandle> {

    constructor(tagName: String, classPrefix: String = "", onTriggerRelayout: () -> Unit = {}) : this(
        Label(text = "", tagName = tagName, classPrefix = classPrefix),
        onTriggerRelayout
    )

    private var textState: String = component.text
    private var maxLinesState: Int? = component.maxLines

    init {
        nativeWidget.isFocusable = false
        nativeWidget.textContent = textState
        nativeWidget.onMeasurePreferredSize = { availCols, _ ->
            val wCap = availCols.coerceAtLeast(1)
            val lines = wrapText(textState, wCap, maxLinesState)
            val prefW = (lines.maxOfOrNull { it.length } ?: 0).coerceIn(1, wCap)
            val prefH = lines.size.coerceAtLeast(1)
            Size(prefW, prefH)
        }
        nativeWidget.onPaint = { buffer, x, y, w, h, _ ->
            paintText(buffer, x, y, w, h)
        }
    }

    private fun wrapText(src: String, width: Int, maxLines: Int?): List<String> {
        if (width <= 0) return emptyList()
        if (src.isEmpty()) return listOf("")
        val out = mutableListOf<String>()
        for (rawLine in src.split('\n')) {
            if (rawLine.isEmpty()) {
                out.add("")
            } else {
                var idx = 0
                while (idx < rawLine.length) {
                    val end = (idx + width).coerceAtMost(rawLine.length)
                    out.add(rawLine.substring(idx, end))
                    idx = end
                    if (maxLines != null && out.size >= maxLines) return out
                }
            }
            if (maxLines != null && out.size >= maxLines) return out
        }
        return if (maxLines != null && out.size > maxLines) out.take(maxLines) else out
    }

    private fun isBadgeRole(): Boolean {
        val role = nativeWidget.attributes["componentRole"]?.trim()?.lowercase()
        if (role == "badge") return true
        val tag = (nativeWidget.attributes["tagName"] ?: nativeWidget.tag)
            .trim()
            .lowercase()
            .removePrefix("genericui:")
        if (tag == "badge") return true
        if ("badge" in nativeWidget.classes) return true
        return componentClassPrefix.split(Regex("\\s+")).any { it.equals("badge", ignoreCase = true) }
    }

    private fun paintText(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val allowAesthetics = allowsAestheticStyleSkinning()
        val isBadge = isBadgeRole()
        val badgeType = if (isBadge && allowsBootstrapSemanticColors()) {
            effectiveSemanticBootstrapType() ?: BootstrapType.SECONDARY
        } else {
            null
        }
        val fg = when {
            isBadge && !allowAesthetics ->
                BootstrapColorPalette.resolveForegroundOn(badgeType ?: BootstrapType.SECONDARY, darkMode = true)
                    .toCursesColor()
                    .takeIf { it >= 0 } ?: CURSES_DEFAULT_FG
            else -> resolveWidgetForeground(nativeWidget, CURSES_DEFAULT_FG)
        }
        val bg = when {
            allowAesthetics && nativeWidget.bgColorRgb >= 0 -> nativeWidget.bgColorRgb
            badgeType != null -> BootstrapColorPalette.resolveColor(badgeType, darkMode = true).toCursesColor()
            else -> resolveWidgetBackground(nativeWidget, -1)
        }
        val effectiveMaxLines = maxLinesState?.let { minOf(it, h) } ?: h
        val lines = wrapText(textState, w, effectiveMaxLines)
        for (i in lines.indices) {
            if (i >= h) break
            buffer.drawText(
                x = x,
                y = y + i,
                text = lines[i],
                maxWidth = w,
                fg = fg,
                bg = bg,
                bold = nativeWidget.fontBold,
                underline = nativeWidget.textUnderline,
                italic = nativeWidget.fontItalic
            )
        }
    }

    override fun setText(text: String) {
        if (textState != text) {
            textState = text
            nativeWidget.textContent = text
            requestRelayoutIfNeeded()
        }
    }

    override fun getText(): String = textState

    override fun setMaxLines(maxLines: Int?) {
        maxLinesState = maxLines
        requestRelayoutIfNeeded()
    }

    override fun getMaxLines(): Int? = maxLinesState
}
