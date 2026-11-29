package com.nexustools.genericui.plugin.packaging.codecs

import com.nexustools.genericui.plugin.GenericUiDefaultIconProvider
import com.nexustools.genericui.plugin.packaging.config.MacDmgConfig
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.GradientPaint
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.GeneralPath
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO

/**
 * Pure JVM AWT renderer for the macOS `.dmg` installer window background image (default `600x400`,
 * optional `@2x` `1200x800`). Composites the real consumer application icon via [GenericUiDefaultIconProvider]
 * at `(appIconX, appIconY)`, a sleek directional arrow in the center, and a stylized macOS Applications
 * folder at `(applicationsX, applicationsY)`, or loads a custom user-supplied PNG/SVG image.
 */
object DmgSplashImageRenderer {

    fun renderDmgBackgroundPng(
        dmgConfig: MacDmgConfig,
        appIconFile: File?,
        projectRootDir: File?,
        scale: Int = 1
    ): ByteArray {
        val targetW = (dmgConfig.windowWidth.coerceAtLeast(320) * scale)
        val targetH = (dmgConfig.windowHeight.coerceAtLeast(240) * scale)

        // Check custom user-supplied background image (PNG / SVG / JPG / etc.)
        val customPath = dmgConfig.backgroundImage?.trim()?.takeIf { it.isNotEmpty() }
        if (customPath != null) {
            val customFile = resolveFile(customPath, projectRootDir)
            if (customFile != null && customFile.isFile) {
                if (customFile.extension.equals("svg", ignoreCase = true)) {
                    return GenericUiDefaultIconProvider.renderSvgTextToPngBytes(
                        customFile.readText(Charsets.UTF_8),
                        targetW,
                        targetH
                    )
                }
                val loaded = try {
                    ImageIO.read(customFile)
                } catch (_: Throwable) {
                    null
                }
                if (loaded != null) {
                    if (loaded.width == targetW && loaded.height == targetH) {
                        val out = ByteArrayOutputStream()
                        ImageIO.write(loaded, "PNG", out)
                        return out.toByteArray()
                    }
                    val scaled = BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_ARGB)
                    val g2 = scaled.createGraphics()
                    configureQualityHints(g2)
                    g2.drawImage(loaded, 0, 0, targetW, targetH, null)
                    g2.dispose()
                    val out = ByteArrayOutputStream()
                    ImageIO.write(scaled, "PNG", out)
                    return out.toByteArray()
                }
            }
        }

        val bgCfg = dmgConfig.background
        val topColor = parseColor(bgCfg.gradientTopColor, Color(0x12, 0x18, 0x24))
        val bottomColor = parseColor(bgCfg.gradientBottomColor, Color(0x1C, 0x26, 0x38))
        val cardFill = parseColor(bgCfg.cardColor, Color(30, 41, 59, 220), defaultAlpha = 220)
        val accentColor = parseColor(bgCfg.arrowColor, Color(0x38, 0xBD, 0xF8))
        val captionColor = parseColor(bgCfg.captionColor, Color(0xCB, 0xD5, 0xE1))

        val img = BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_ARGB)
        val g2 = img.createGraphics()
        configureQualityHints(g2)
        if (scale > 1) {
            g2.scale(scale.toDouble(), scale.toDouble())
        }

        val w = dmgConfig.windowWidth.coerceAtLeast(320)
        val h = dmgConfig.windowHeight.coerceAtLeast(240)

        // 1. Background gradient
        g2.paint = GradientPaint(0f, 0f, topColor, 0f, h.toFloat(), bottomColor)
        g2.fillRect(0, 0, w, h)

        val appX = dmgConfig.appIconX.toFloat()
        val appY = dmgConfig.appIconY.toFloat()
        val appsX = dmgConfig.applicationsX.toFloat()
        val appsY = dmgConfig.applicationsY.toFloat()
        val cardSize = (dmgConfig.iconSize + 56).coerceIn(104, 180).toFloat()
        val cardRadius = 22f

        // 2. Left Drop Zone Card
        drawDropZoneCard(g2, appX, appY, cardSize, cardSize, cardRadius, cardFill, accentColor)

        // Composite real consumer app icon inside left card when enabled
        if (bgCfg.showAppIconPreview) {
            val previewSize = (dmgConfig.iconSize - 6).coerceIn(48, 128)
            val appIconImg = resolveAppIconImage(appIconFile, projectRootDir, previewSize * scale)
            if (appIconImg != null) {
                val drawX = (appX - previewSize / 2f).toInt()
                val drawY = (appY - previewSize / 2f - 4f).toInt()
                g2.drawImage(appIconImg, drawX, drawY, previewSize, previewSize, null)
            }
        }

        // 3. Center Directional Arrow from Left Card to Right Card
        val midX = (appX + appsX) / 2f
        val midY = (appY + appsY) / 2f
        drawDirectionalArrow(g2, midX, midY, accentColor)

        // 4. Right Drop Zone Card + Stylized macOS Applications Folder
        drawDropZoneCard(g2, appsX, appsY, cardSize, cardSize, cardRadius, cardFill, accentColor)
        drawMacApplicationsFolder(g2, appsX, appsY - 2f, accentColor)

        // 5. Optional subtle caption below drop zones
        val caption = bgCfg.captionText.trim()
        if (caption.isNotEmpty()) {
            g2.color = captionColor
            g2.font = Font(Font.SANS_SERIF, Font.PLAIN, 13)
            val fm = g2.fontMetrics
            val textW = fm.stringWidth(caption)
            val textX = ((w - textW) / 2f).coerceAtLeast(16f)
            val textY = (maxOf(appY, appsY) + cardSize / 2f + 44f).coerceAtMost(h - 24f)
            g2.drawString(caption, textX, textY)
        }

        g2.dispose()
        val out = ByteArrayOutputStream()
        ImageIO.write(img, "PNG", out)
        return out.toByteArray()
    }

    private fun drawDropZoneCard(
        g2: Graphics2D,
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        radius: Float,
        fillColor: Color,
        borderColor: Color
    ) {
        val rect = RoundRectangle2D.Float(cx - w / 2f, cy - h / 2f, w, h, radius, radius)
        g2.color = fillColor
        g2.fill(rect)
        g2.color = Color(borderColor.red, borderColor.green, borderColor.blue, 140)
        g2.stroke = BasicStroke(2f)
        g2.draw(rect)
    }

    private fun drawDirectionalArrow(g2: Graphics2D, cx: Float, cy: Float, color: Color) {
        g2.color = color
        val shaft = RoundRectangle2D.Float(cx - 46f, cy - 6f, 66f, 12f, 6f, 6f)
        g2.fill(shaft)

        val head = GeneralPath().apply {
            moveTo((cx + 16f).toDouble(), (cy - 22f).toDouble())
            lineTo((cx + 50f).toDouble(), cy.toDouble())
            lineTo((cx + 16f).toDouble(), (cy + 22f).toDouble())
            closePath()
        }
        g2.fill(head)
    }

    private fun drawMacApplicationsFolder(g2: Graphics2D, cx: Float, cy: Float, accent: Color) {
        val tabColor = Color(
            (accent.red * 0.65f).toInt().coerceIn(0, 255),
            (accent.green * 0.78f).toInt().coerceIn(0, 255),
            (accent.blue * 0.92f).toInt().coerceIn(0, 255)
        )
        val bodyDark = Color(
            (accent.red * 0.50f).toInt().coerceIn(0, 255),
            (accent.green * 0.72f).toInt().coerceIn(0, 255),
            (accent.blue * 0.95f).toInt().coerceIn(0, 255)
        )

        g2.color = tabColor
        g2.fill(RoundRectangle2D.Float(cx - 34f, cy - 30f, 32f, 14f, 6f, 6f))

        g2.color = accent
        g2.fill(RoundRectangle2D.Float(cx - 36f, cy - 23f, 72f, 54f, 10f, 10f))

        g2.color = bodyDark
        g2.fill(RoundRectangle2D.Float(cx - 33f, cy - 17f, 66f, 45f, 8f, 8f))

        // Stylized 'A' emblem inside the folder
        g2.color = Color(255, 255, 255, 240)
        g2.stroke = BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        val aPath = GeneralPath().apply {
            moveTo((cx - 11f).toDouble(), (cy + 16f).toDouble())
            lineTo(cx.toDouble(), (cy - 10f).toDouble())
            lineTo((cx + 11f).toDouble(), (cy + 16f).toDouble())
            moveTo((cx - 7f).toDouble(), (cy + 6f).toDouble())
            lineTo((cx + 7f).toDouble(), (cy + 6f).toDouble())
        }
        g2.draw(aPath)
    }

    private fun resolveAppIconImage(
        appIconFile: File?,
        projectRootDir: File?,
        size: Int
    ): BufferedImage? {
        if (appIconFile != null && appIconFile.isFile) {
            val decoded = GenericUiDefaultIconProvider.decodeImageFromFile(appIconFile)
            if (decoded != null) return decoded
        }
        val defaultPng = GenericUiDefaultIconProvider.loadDefaultIconPngBytes(projectRootDir)
        return try {
            ImageIO.read(ByteArrayInputStream(defaultPng))
        } catch (_: Throwable) {
            val fallback = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
            val g = fallback.createGraphics()
            g.color = Color(0x0E, 0xA5, 0xE9)
            g.fillRoundRect(4, 4, size - 8, size - 8, 16, 16)
            g.dispose()
            fallback
        }
    }

    private fun resolveFile(rawPath: String, projectRootDir: File?): File? {
        val direct = File(rawPath)
        if (direct.isAbsolute || projectRootDir == null) return direct
        return File(projectRootDir, rawPath)
    }

    private fun parseColor(raw: String?, fallback: Color, defaultAlpha: Int = 255): Color {
        val parsed = GenericUiDefaultIconProvider.parseCssColorOrNull(raw, 1f) ?: return fallback
        return if (raw != null && raw.trim().length == 7 && defaultAlpha < 255) {
            Color(parsed.red, parsed.green, parsed.blue, defaultAlpha)
        } else {
            parsed
        }
    }

    private fun configureQualityHints(g2: Graphics2D) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
    }
}
