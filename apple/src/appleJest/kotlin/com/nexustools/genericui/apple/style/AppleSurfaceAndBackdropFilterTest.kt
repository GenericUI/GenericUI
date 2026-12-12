@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.apple.style

import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssCornerRadii
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssShadow
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGBitmapContextCreateImage
import platform.CoreGraphics.CGContextFillRect
import platform.CoreGraphics.CGContextSetFillColorWithColor
import platform.CoreGraphics.CGImageRef
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGRectMake
import platform.CoreImage.CIImage
import platform.Foundation.NSNumber
import platform.Foundation.valueForKey
import platform.QuartzCore.CALayer
import kotlin.math.abs
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val appleSurfaceAndBackdropFilterSuite: JestSuiteNode = jestSuite("AppleSurfaceAndBackdropFilterTest") {

    it("cornerRadiiClampingScalesProportionalOverflow") {

        val clamped = AppleStyledSurfaceHelper.resolveCornerRadiiPx(
            radii = CssCornerRadii.px(60, 60, 60, 60),
            fallbackUniformPx = 0f,
            width = 40.0,
            height = 20.0
        )
        expect(clamped.size).toEqual(4)
        // Minimum side ratio = 20 / 120 = 1/6 -> 60 * (1/6) = 10
        expect(abs(clamped[0] - 10.0) < 0.01).toBe(true)
        expect(abs(clamped[2] - 10.0) < 0.01).toBe(true)

        val layer = CALayer()
        val appliedRadius = AppleStyledSurfaceHelper.applyLayerCornerRadii(
            layer = layer,
            radii = CssCornerRadii.px(12, 12, 0, 0),
            fallbackUniformPx = 0f,
            boundsWidth = 100.0,
            boundsHeight = 60.0,
            clipsToBounds = true
        )
        expect(appliedRadius).toEqual(12.0)
        expect(layer.cornerRadius).toEqual(12.0)

        val zeroWidthLayer = CALayer()
        val zeroWidthRadius = AppleStyledSurfaceHelper.applyLayerCornerRadii(
            layer = zeroWidthLayer,
            radii = CssCornerRadii.px(999, 999, 999, 999),
            fallbackUniformPx = 999f,
            boundsWidth = 0.0,
            boundsHeight = 4.0,
            clipsToBounds = true
        )
        expect(zeroWidthRadius).toEqual(0.0)
        expect(zeroWidthLayer.cornerRadius).toEqual(0.0)

    }


    it("coreImageFilterBuilderCoversAllTenW3cFunctions") {

        val fullFilter = CssFilter(
            blur = CssLength.px(10f),
            brightness = 1.2f,
            contrast = 1.1f,
            grayscale = 0.5f,
            hueRotate = CssLength.deg(45f),
            invert = 0.2f,
            opacity = 0.9f,
            saturate = 1.5f,
            sepia = 0.3f,
            dropShadow = CssShadow.px(offsetX = 4f, offsetY = 6f, blurRadius = 8f, color = RgbaColor(0, 0, 0, 180))
        )
        expect(AppleBackdropFilterController.requiresFullFilterPipeline(fullFilter)).toBe(true)
        val chain = AppleBackdropFilterController.buildCoreImageFilters(fullFilter)
        val names = chain.map { it.name }
        expect("CIAffineClamp" in names).toBe(true)
        expect("CIGaussianBlur" in names).toBe(true)
        expect("CIColorMatrix" in names).toBe(true)
        expect("CISourceOverCompositing" in names).toBe(true)

        val blurFilter = chain.firstOrNull { it.name == "CIGaussianBlur" }
        expect(blurFilter).toBeNotNull(); if (blurFilter == null) throw AssertionError("Expected blurFilter to be non-null")
        expect((blurFilter.valueForKey("inputRadius") as? NSNumber)?.doubleValue).toEqual(10.0)

    }


    it("premulBgraAndCoreImageRenderProduceFilteredPixels") {

        val width = 16
        val height = 16
        val pixels = IntArray(width * height)
        var createdCgImage: CGImageRef? = null
        val painted = AppleBackdropFilterController.renderPremulBgraToCgContext(pixels, width, height) { ctx ->
            AppleStyledSurfaceHelper.withCgColor(RgbaColor(200, 40, 20, 255)) { cgColor ->
                CGContextSetFillColorWithColor(ctx, cgColor)
                CGContextFillRect(ctx, CGRectMake(0.0, 0.0, width.toDouble(), height.toDouble()))
            }
            createdCgImage = CGBitmapContextCreateImage(ctx)
        }
        expect(painted).toBe(true)
        val cgImage = createdCgImage
        expect(cgImage).toBeNotNull(); if (cgImage == null) throw AssertionError("Expected cgImage to be non-null")
        try {
            val grayscaleFilter = CssFilter(grayscale = 1.0f, brightness = 1.0f)
            val filtered = AppleBackdropFilterController.renderCgImageWithFilterToPremulBgra(
                source = cgImage,
                filter = grayscaleFilter,
                width = width,
                height = height
            )
            expect(filtered).toBeNotNull(); if (filtered == null) throw AssertionError("Expected filtered to be non-null")
            val centerPixel = filtered[(height / 2) * width + (width / 2)]
            val r = (centerPixel ushr 16) and 0xFF
            val g = (centerPixel ushr 8) and 0xFF
            val b = centerPixel and 0xFF
            // Grayscale collapses distinct R/G/B into nearly identical channel luminance values
            expect(kotlin.math.abs(r - g) <= 2 && kotlin.math.abs(g - b) <= 2).toBe(true)

            val ciFiltered = AppleBackdropFilterController.applyToCiImage(
                source = CIImage.imageWithCGImage(cgImage),
                filter = CssFilter(
                    blur = CssLength.px(3f),
                    invert = 1.0f,
                    dropShadow = CssShadow.px(1f, 2f, 2f, color = RgbaColor(0, 0, 0, 200))
                )
            )
            expect(ciFiltered.extent.useContents { size.width > 0.0 && size.height > 0.0 }).toBe(true)
        } finally {
            CGImageRelease(cgImage)
        }

        expect(AppleBackdropFilterController.applyBackdropToPremulBgraRegion(
                filter = CssFilter(blur = CssLength.px(4f), saturate = 1.4f),
                pixels = pixels,
                strideWords = width,
                bufferWidth = width,
                bufferHeight = height,
                regionX = 0,
                regionY = 0,
                regionWidth = width,
                regionHeight = height,
                cornerRadiusPx = 4f,
                componentOpacity = 1f
            )).toBe(true)

    }
}
