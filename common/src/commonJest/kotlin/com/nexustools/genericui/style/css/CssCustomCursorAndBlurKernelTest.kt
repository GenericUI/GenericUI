package com.nexustools.genericui.style.css

import com.nexustools.genericui.enums.css.CssCursor
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.res.DrawableResource
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.DefaultResourceResolverNativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cssCustomCursorAndBlurKernelSuite: JestSuiteNode = jestSuite("CssCustomCursorAndBlurKernelTest") {

    it("parses standard keywords, url(...) declarations with hotspots/fallbacks, drawable refs, and invalid strings") {
        expect(CssCustomCursor.parse(null)).toBeNull()
        expect(CssCustomCursor.parse("   ")).toBeNull()
        expect(CssCustomCursor.parse("not-a-valid-cursor-spec")).toBeNull()

        val std = CssCustomCursor.parse("pointer !important")
        expect(std).toEqual(CssCursor.POINTER)

        val urlCursor = CssCustomCursor.parse("url(\"icons/pen.svg\") 6 12, crosshair !important") as? CssCustomCursor
        expect(urlCursor).toBeNotNull()
        expect(urlCursor!!.urlOrPath).toEqual("icons/pen.svg")
        expect(urlCursor.hotspotX).toEqual(6)
        expect(urlCursor.hotspotY).toEqual(12)
        expect(urlCursor.fallback).toEqual(CssCursor.CROSSHAIR)

        val singleQuoteNoFallback = CssCustomCursor.parse("url('cursors/grab.png') 4") as? CssCustomCursor
        expect(singleQuoteNoFallback).toBeNotNull()
        expect(singleQuoteNoFallback!!.hotspotX).toEqual(4)
        expect(singleQuoteNoFallback.hotspotY).toEqual(0)
        expect(singleQuoteNoFallback.fallback).toEqual(CssCursor.AUTO)

        val resRef = CssCustomCursor.parse("@drawable/wand_cursor 8 9, move") as? CssCustomCursor
        expect(resRef).toBeNotNull()
        expect(resRef!!.urlOrPath).toEqual("@drawable/wand_cursor")
        expect(resRef.hotspotX).toEqual(8)
        expect(resRef.hotspotY).toEqual(9)
        expect(resRef.fallback).toEqual(CssCursor.MOVE)

        val resUriRef = CssCustomCursor.parse("res://drawable/brush_cursor 2 3, pointer") as? CssCustomCursor
        expect(resUriRef).toBeNotNull()
        expect(resUriRef!!.urlOrPath).toEqual("res://drawable/brush_cursor")
        expect(resUriRef.hotspotX).toEqual(2)
        expect(resUriRef.hotspotY).toEqual(3)
        expect(resUriRef.fallback).toEqual(CssCursor.POINTER)
    }

    it("rasterizes SVG shapes (rect, circle, line, polygon, polyline, Bezier/quad path) and strips defs/clipPath") {
        val svg = """
            <svg viewBox="0 0 24 24">
              <defs><clipPath id="cp"><rect x="0" y="0" width="24" height="24" fill="#00ff00"/></clipPath></defs>
              <rect x="1" y="1" width="22" height="22" fill="#204060" stroke="#ffffff"/>
              <circle cx="12" cy="12" r="5" fill="#ff0000" stroke="#000000" stroke-width="2"/>
              <line x1="2" y1="22" x2="22" y2="2" stroke="#00ff00" stroke-width="2"/>
              <polyline points="2,2 8,6 14,2" stroke="#ffff00" stroke-width="1.5"/>
              <polygon points="16,16 21,16 18,21" stroke="#00ffff" stroke-width="1.5"/>
              <path d="M 3 12 L 8 12 H 12 V 16 l 2 2 h 2 v -2 C 18 14 20 12 21 10 c -1 -2 -3 -2 -4 0 Q 12 4 6 8 q -1 2 -3 4 Z" stroke="#ffffff" stroke-width="1.5"/>
            </svg>
        """.trimIndent()

        val cursor = CssCustomCursor.fromSvg(svg, widthPx = 48, heightPx = 48, hotspotX = 24, hotspotY = 24)
        val img = cursor.resolveToImageBuffer()
        expect(img).toBeNotNull()
        expect(img!!.width).toEqual(48)
        expect(img.height).toEqual(48)
        // Center circle has red fill -> painted over rect background
        val center = img.getPixel(24, 24)
        expect(center.r > 200).toBe(true)
        // Bottom-center rect area (24, 42) -> viewBox (12, 21) avoids diagonal green stroke and preserves #204060 blue tint
        val rectSample = img.getPixel(24, 42)
        expect(rectSample.b > rectSample.g).toBe(true)

        // Blank SVG with no shapes synthesizes fallback crosshair cursor
        val blankSvg = CssCustomCursor.fromSvg("<svg viewBox=\"0 0 24 24\"></svg>", widthPx = 32, heightPx = 32)
        val crosshair = blankSvg.resolveToImageBuffer()
        expect(crosshair).toBeNotNull()
        var nonTransparentCount = 0
        for (y in 0 until 32) {
            for (x in 0 until 32) {
                if (crosshair!!.getPixel(x, y).a > 0) nonTransparentCount++
            }
        }
        expect(nonTransparentCount > 10).toBe(true)
    }

    it("resolves custom cursors from ImageBuffer, ResourceID drawables/raw-SVG, and urlOrPath lookups") {
        val rawBuf = ImageBuffer(12, 12, PixelFormat.RGBA_8888).fill(RgbaColor(120, 40, 200, 1f))
        val bufCursor = CssCustomCursor.fromImageBuffer(rawBuf, hotspotX = 2, hotspotY = 3, fallback = CssCursor.GRAB)
        val resolvedBuf = bufCursor.resolveToImageBuffer()
        expect(resolvedBuf).toBeNotNull()
        expect(resolvedBuf!!.width).toEqual(12)
        expect(resolvedBuf.getPixel(5, 5)).toEqual(RgbaColor(120, 40, 200, 1f))

        val pathResId = ResourceID(0x7f780011, ResourceType.DRAWABLE, "cursor_path_icon", "drawable/cursor_path_icon.svg")
        val rawSvgBytesId = ResourceID(0x7f780012, ResourceType.RAW, "raw_svg_cursor", "raw/raw_svg_cursor.svg")
        Resources.activeTable.registerDrawable(
            DrawableResource(
                resId = pathResId,
                format = "svg",
                viewBoxWidth = 24f,
                viewBoxHeight = 24f
            )
        )
        val prevResolver = ResourceResolver.customResolver
        try {
            ResourceResolver.customResolver = object : DefaultResourceResolverNativeImpl() {
                override fun resolveBytes(resId: ResourceID): ByteArray? = when (resId) {
                    pathResId -> """<svg viewBox="0 0 24 24"><path d="M 2 2 L 22 22"/><path d="M 22 2 L 2 22"/></svg>""".encodeToByteArray()
                    rawSvgBytesId -> """<svg viewBox="0 0 16 16"><circle cx="8" cy="8" r="6" fill="#00aaff"/></svg>""".encodeToByteArray()
                    else -> null
                }
            }

            val resCursor = CssCustomCursor.fromResource(pathResId, widthPx = 24, heightPx = 24)
            val fromResId = resCursor.resolveToImageBuffer()
            expect(fromResId).toBeNotNull()
            expect(fromResId!!.width).toEqual(24)
            expect(fromResId.getPixel(12, 12).a > 0).toBe(true)

            val svgUrlCursor = CssCustomCursor.fromUrl("res://drawable/cursor_path_icon.svg", widthPx = 24, heightPx = 24)
            expect(svgUrlCursor.resolveToImageBuffer()).toBeNotNull()

            val rawSvgBuf = CssCustomCursor.fromResource(rawSvgBytesId, widthPx = 16, heightPx = 16).resolveToImageBuffer()
            expect(rawSvgBuf).toBeNotNull()
            expect(rawSvgBuf!!.getPixel(8, 8).b > 200).toBe(true)
        } finally {
            ResourceResolver.customResolver = prevResolver
        }

        val inlineSvgUrlCursor = CssCustomCursor.fromUrl("""<svg viewBox="0 0 16 16"><rect x="0" y="0" width="16" height="16" fill="#ff8800"/></svg>""", widthPx = 16, heightPx = 16)
        val inlineResolved = inlineSvgUrlCursor.resolveToImageBuffer()
        expect(inlineResolved).toBeNotNull()
        expect(inlineResolved!!.getPixel(8, 8).r > 200).toBe(true)

        val unresolvable = CssCustomCursor.fromUrl("https://example.invalid/nonexistent_cursor.cur")
        expect(unresolvable.resolveToImageBuffer()).toBeNull()
    }

    it("exercises FastBackdropBlurKernel pixel-ops-only, small/medium/heavy 4x premul blur, rounded SDF, dropShadow, and guard paths") {
        val w = 32
        val h = 32
        val argb = IntArray(w * h) { idx ->
            val x = idx % w
            if (x < 16) 0xFFFF2020.toInt() else 0xFF2020FF.toInt()
        }

        // Guard false paths: invalid dimensions, bad stride, tiny opacity, empty clipped region
        expect(FastBackdropBlurKernel.applyBackdropToArgbRegion(CssFilter.blur(CssLength.px(4f)), argb, 0, h, 0, 0, w, h)).toBe(false)
        expect(FastBackdropBlurKernel.applyBackdropToPremulBgraRegion(CssFilter.blur(CssLength.px(4f)), argb, strideWords = 8, bufferWidth = w, bufferHeight = h, regionX = 0, regionY = 0, regionWidth = w, regionHeight = h)).toBe(false)
        expect(FastBackdropBlurKernel.applyBackdropToPremulBgraRegion(CssFilter.blur(CssLength.px(4f)), argb, strideWords = w, bufferWidth = w, bufferHeight = h, regionX = 0, regionY = 0, regionWidth = w, regionHeight = h, componentOpacity = 0.001f)).toBe(false)
        expect(FastBackdropBlurKernel.applyBackdropToArgbRegion(CssFilter.blur(CssLength.px(4f)), argb, w, h, 100, 100, 10, 10)).toBe(false)

        // Pixel-ops-only path without blur or dropShadow (rounded invert + contrast + hueRotate)
        val opsOnly = CssFilter(invert = 1f, contrast = 1.1f, hueRotate = CssLength.deg(30f))
        val opsBuf = argb.copyOf()
        expect(FastBackdropBlurKernel.applyBackdropToArgbRegion(opsOnly, opsBuf, w, h, 2, 2, 28, 28, cornerRadiusPx = 8f)).toBe(true)
        // Rounded outside corner pixel untouched
        expect(opsBuf[2 * w + 2]).toEqual(0xFFFF2020.toInt())
        // Center-left inverted away from pure red
        val invR = (opsBuf[16 * w + 8] ushr 16) and 0xFF
        val invB = opsBuf[16 * w + 8] and 0xFF
        expect(invR < 80 && invB > 150).toBe(true)

        // Small blur (< 4px full-res path) + opacity + dropShadow on premul BGRA with stride > width
        val stride = 40
        val premul = IntArray(stride * h) { idx ->
            val x = idx % stride
            when {
                x >= w -> 0x0BADBEEF
                x < 16 -> 0xFFFF0000.toInt()
                else -> 0xFF00FF00.toInt()
            }
        }
        val smallShadowFilter = CssFilter(
            blur = CssLength.px(2.5f),
            dropShadow = CssShadow.px(2f, 2f, blurRadius = 3f, color = RgbaColor(0, 0, 0, 140))
        )
        expect(
            FastBackdropBlurKernel.applyBackdropToPremulBgraRegion(
                filter = smallShadowFilter,
                pixels = premul,
                strideWords = stride,
                bufferWidth = w,
                bufferHeight = h,
                regionX = 2,
                regionY = 2,
                regionWidth = 28,
                regionHeight = 28,
                cornerRadiusPx = 6f,
                componentOpacity = 0.8f
            )
        ).toBe(true)
        // Padding words past bufferWidth remain untouched
        expect(premul[5 * stride + 35]).toEqual(0x0BADBEEF)

        // Medium blur (4..9px -> 2x downsample path) on ARGB
        val medBuf = argb.copyOf()
        expect(
            FastBackdropBlurKernel.applyBackdropToArgbRegion(
                filter = CssFilter(blur = CssLength.px(6f), saturate = 1.2f, brightness = 0.9f),
                argbPixels = medBuf,
                bufferWidth = w,
                bufferHeight = h,
                regionX = 0,
                regionY = 0,
                regionWidth = w,
                regionHeight = h
            )
        ).toBe(true)
        val medSeamB = medBuf[16 * w + 14] and 0xFF
        expect(medSeamB > 30).toBe(true)

        // Heavy blur (>= 10px, !hasPixelOps, shadow == null, cap >= 16 -> fast 4x premul downsample path)
        val hw = 48
        val hh = 48
        val heavyPremul = IntArray(hw * hh) { idx ->
            val x = idx % hw
            if (x < 24) 0xFFFF0000.toInt() else 0xFF0000FF.toInt()
        }
        expect(
            FastBackdropBlurKernel.applyBackdropToPremulBgraRegion(
                filter = CssFilter.blur(CssLength.px(14f)),
                pixels = heavyPremul,
                strideWords = hw,
                bufferWidth = hw,
                bufferHeight = hh,
                regionX = 4,
                regionY = 4,
                regionWidth = 40,
                regionHeight = 40,
                cornerRadiusPx = 8f,
                componentOpacity = 1f
            )
        ).toBe(true)
        val heavySeamB = heavyPremul[24 * hw + 22] and 0xFF
        expect(heavySeamB > 35).toBe(true)
    }
}
