package com.nexustools.genericui.style.css

import com.nexustools.genericui.enums.bootstrap.BorderRadiusStyle
import com.nexustools.genericui.enums.bootstrap.BootstrapBorderWidth
import com.nexustools.genericui.enums.bootstrap.BootstrapOpacity
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.SpacingScale
import com.nexustools.genericui.enums.css.CssBorderStyle
import com.nexustools.genericui.enums.css.CssUnit
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.mapper.BootstrapStyleSnapshot
import com.nexustools.genericui.style.theme.ThemeColorSet
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class W8CssNode(
    override val selectorTagName: String = "div",
    override val selectorId: String? = null,
    override val selectorClasses: Set<String> = emptySet(),
    override val selectorAttributes: Map<String, String> = emptyMap(),
    override var selectorParent: CssSelectorNode? = null,
    override val selectorChildren: MutableList<CssSelectorNode> = mutableListOf(),
    override val selectorIsHovered: Boolean = false,
    override val selectorIsFocused: Boolean = false,
    override val selectorIsActive: Boolean = false,
    override val selectorIsEnabled: Boolean = true,
    override val selectorIsChecked: Boolean = false,
    override val selectorInheritedCustomProperties: Map<String, String> = emptyMap()
) : CssSelectorNode {
    fun append(child: W8CssNode): W8CssNode {
        child.selectorParent = this
        selectorChildren.add(child)
        return child
    }
}

@JestSuite
val wave8CssMediaFilterAndThemeSuite: JestSuiteNode = jestSuite("Wave8CssMediaFilterAndThemeTest") {

    test("CssMediaQuery parses clauses, bounds, orientation, range syntax, and negation") {
        val emptyMq = CssMediaQuery.parse("@media   ")
        expect(emptyMq.clauses.isEmpty()).toBe(true)
        expect(emptyMq.matches(320, 640, false)).toBe(true)
        expect(emptyMq.minWidthBoundsPx()).toBeNull()
        expect(emptyMq.maxWidthBoundsPx()).toBeNull()

        val boundsMq = CssMediaQuery.parse(
            "@media not print and (min-width: 999px), only screen and (min-width: 400px) and (max-width: 1200px), screen and (min-width: 600px) and (max-width: 900px)"
        )
        expect(boundsMq.minWidthBoundsPx()).toBe(600)
        expect(boundsMq.maxWidthBoundsPx()).toBe(900)
        expect(boundsMq.matches(viewportWidthPx = 800, viewportHeightPx = 600, isDarkTheme = false)).toBe(true)

        val printOnly = CssMediaQuery.parse("print and (min-width: 200px)")
        expect(printOnly.matches(1000, 800, false)).toBe(false)

        val exactDim = CssMediaQuery.parse("all and (width: 800px) and (min-height: 400px) and (max-height: 900px) and (height: 600px)")
        expect(exactDim.matches(800, 600, false)).toBe(true)
        expect(exactDim.matches(801, 600, false)).toBe(false)
        expect(exactDim.matches(800, 599, false)).toBe(false)

        val orientDark = CssMediaQuery.parse("(orientation: landscape) and (prefers-color-scheme: dark) and (color) and (hover)")
        expect(orientDark.matches(1024, 768, true)).toBe(true)
        expect(orientDark.matches(600, 800, true)).toBe(false)
        expect(orientDark.matches(1024, 768, false)).toBe(false)

        val portraitLight = CssMediaQuery.parse("(orientation: portrait) and (prefers-color-scheme: light)")
        expect(portraitLight.matches(600, 800, false)).toBe(true)
        expect(portraitLight.matches(600, 800, true)).toBe(false)

        val invalidEnums = CssMediaQuery.parse("(orientation: square)")
        expect(invalidEnums.matches(800, 600, false)).toBe(false)
        expect(CssMediaQuery.parse("(prefers-color-scheme: sepia)").matches(800, 600, false)).toBe(false)

        val rangeGe = CssMediaQuery.parse("(width >= 600px) and (width <= 1200px) and (height > 400px) and (height < 900px)")
        expect(rangeGe.matches(800, 600, false)).toBe(true)
        expect(rangeGe.matches(500, 600, false)).toBe(false)

        val rangeGtLtEq = CssMediaQuery.parse("(width > 700px) and (width < 900px) and (width = 800px)")
        expect(rangeGtLtEq.matches(800, 600, false)).toBe(true)
        expect(rangeGtLtEq.matches(810, 600, false)).toBe(false)

        val unknownFeat = CssMediaQuery.parse("(custom-feature: foo)")
        expect(unknownFeat.matches(800, 600, false)).toBe(true)

        val negated = CssMediaQuery.parse("not screen and (max-width: 500px)")
        expect(negated.matches(800, 600, false)).toBe(true)
        expect(negated.matches(400, 600, false)).toBe(false)
    }

    test("CssFilter parses all functions, interpolates nulls/units, and applies effects") {
        expect(CssFilter.parse(null)).toBeNull()
        expect(CssFilter.parse("   ")).toBeNull()
        expect(CssFilter.parse("none")).toEqual(CssFilter.NONE)
        expect(CssFilter.parse("unknownFn(123)")).toBeNull()
        expect(CssFilter.parse("blur(unclosed")).toBeNull()

        val full = CssFilter.parse(
            "blur(4px) brightness(120%) contrast(1.25) grayscale(50%) hue-rotate(90deg) invert(0.25) opacity(80%) saturate(150%) sepia(30%) drop-shadow(2px 3px 4px #112233) !important"
        )
        expect(full).toBeNotNull()
        expect(full!!.hasBlur).toBe(true)
        expect(full.hasPixelOps).toBe(true)
        expect(full.hasDropShadow).toBe(true)
        expect(full.hasActiveEffects).toBe(true)
        expect(full.hueRotateDeg).toBe(90f)

        expect(CssFilter.contrast(1.4f).contrast).toBe(1.4f)
        expect(CssFilter.grayscale(0.5f).grayscale).toBe(0.5f)
        expect(CssFilter.invert().invert).toBe(1f)
        expect(CssFilter.monocolorBlack().brightness).toBe(0f)
        expect(CssFilter.monocolorWhite().invert).toBe(1f)

        expect(CssFilter.boxBlurRadiiForGaussianSigma(0f, 3).size).toBe(0)
        expect(CssFilter.boxBlurRadiiForGaussianSigma(0.2f, 3).last()).toBe(1)
        expect(CssFilter.boxBlurRadiiForGaussianSigma(6f, 3).size).toBe(3)

        // Interpolation edge cases
        expect(CssFilter.NONE.interpolateTo(CssFilter.NONE, 0.5f)).toEqual(CssFilter.NONE)
        val half = CssFilter.NONE.interpolateTo(full, 0.75f)
        expect(half.blur != null).toBe(true)
        expect(half.dropShadow).toEqual(full.dropShadow)
        val early = full.interpolateTo(CssFilter.NONE, 0.25f)
        expect(early.dropShadow).toEqual(full.dropShadow)
        expect(early.hueRotate != null).toBe(true)

        // backdropBlurOrFilter branches
        expect(CssFilter.backdropBlurOrFilter(null, null)).toBeNull()
        expect(CssFilter.backdropBlurOrFilter(5f, null)?.blur?.resolvePx()).toBe(5f)
        expect(CssFilter.backdropBlurOrFilter(null, CssFilter.contrast(1.2f))?.contrast).toBe(1.2f)

        // Apply to ImageBuffer (NONE vs no-op vs blur+dropShadow+pixelOps)
        val rgba = ByteArray(16 * 16 * 4) { i ->
            when (i % 4) {
                0 -> 200.toByte()
                1 -> 120.toByte()
                2 -> 60.toByte()
                else -> if (i < 16 * 8 * 4) 220.toByte() else 0.toByte()
            }
        }
        val buf = ImageBuffer(16, 16, PixelFormat.RGBA_8888, bytes = rgba)
        expect(CssFilter.NONE.applyToImageBuffer(buf)).toEqual(buf)
        val noop = CssFilter(brightness = 1f)
        expect(noop.applyToImageBuffer(buf).bytes).toEqual(buf.bytes)

        val appliedBuf = full.applyToImageBuffer(buf)
        expect(appliedBuf.width).toBe(16)
        expect(appliedBuf.height).toBe(16)
        val blurOnlyBytes = full.applyBlurToRgbaBytes(rgba, 16, 16, 3f)
        expect(blurOnlyBytes.size).toBe(rgba.size)
        val backdropBytes = full.applyBackdropToRgbaBytes(rgba, 16, 16)
        expect(backdropBytes.size).toBe(rgba.size)
        val backdropOnly = CssFilter.blur(CssLength.px(3f)).applyBackdropToRgbaBytes(rgba, 16, 16)
        expect(backdropOnly.size).toBe(rgba.size)
        val shadowOnly = CssFilter(dropShadow = CssShadow.px(1f, 2f, 2f, 0f, RgbaColor(10, 20, 30, 200)))
            .applyToRgbaBytes(rgba, 16, 16)
        expect(shadowOnly.size).toBe(rgba.size)

        // Empty / invalid kernel guards
        val emptyBuf = ImageBuffer(0, 0, PixelFormat.RGBA_8888, bytes = ByteArray(0))
        expect(full.applyBackdropToImageBufferRegion(emptyBuf, 0, 0, 10, 10)).toEqual(emptyBuf)
        expect(CssFilter.NONE.applyBackdropToImageBufferRegion(buf, 0, 0, 8, 8)).toEqual(buf)
        expect(full.applyBackdropToPremulBgraRegion(IntArray(4), 16, 16, 16, 0, 0, 8, 8)).toBe(false)
        expect(full.applyBackdropToPremulBgraRegion(IntArray(20 * 20), 20, 20, 20, 0, 0, 0, 0)).toBe(false)
        val bigPremul = IntArray(24 * 24) { 0x80402010.toInt() }
        expect(CssFilter.blur(CssLength.px(14f)).applyBackdropToPremulBgraRegion(bigPremul, 24, 24, 24, 0, 0, 24, 24, 4f, 0.9f)).toBe(true)
        expect(full.applyBackdropToPremulBgraRegion(bigPremul, 24, 24, 24, 2, 2, 20, 20, 4f, 0.9f)).toBe(true)
        expect(FastBackdropBlurKernel.applyBackdropToRgbaBytes(full, ByteArray(4), 16, 16).size).toBe(4)
        expect(FastBackdropBlurKernel.applyBackdropToRgbaBytes(CssFilter.NONE, rgba, 16, 16)).toEqual(rgba)
    }

    test("ThemeConfig resolves all Bootstrap types, contrast, compositing, and web CSS") {
        val def = ThemeConfig.DEFAULT
        expect(def.hasColorOverrides).toBe(false)
        expect(def.withPrimaryAccentColor("   ")).toEqual(def)

        val accented = def.withPrimaryAccentColor("#336699").withMode(ThemeMode.DARK)
        expect(accented.hasColorOverrides).toBe(true)
        expect(accented.mode).toBe(ThemeMode.DARK)

        val fullSet = ThemeColorSet(
            primary = RgbaColor(10, 90, 200),
            onPrimary = RgbaColor(255, 255, 255),
            primaryVariant = RgbaColor(8, 70, 170),
            secondary = RgbaColor(100, 110, 120),
            onSecondary = RgbaColor(250, 250, 250),
            secondaryVariant = RgbaColor(80, 90, 100),
            success = RgbaColor(30, 160, 70),
            onSuccess = RgbaColor(255, 255, 255),
            info = RgbaColor(20, 170, 200),
            onInfo = RgbaColor(0, 0, 0),
            warning = RgbaColor(240, 180, 20),
            onWarning = RgbaColor(20, 20, 20),
            danger = RgbaColor(210, 40, 50),
            onDanger = RgbaColor(255, 255, 255),
            light = RgbaColor(245, 246, 248),
            onLight = RgbaColor(30, 30, 30),
            dark = RgbaColor(25, 28, 34),
            onDark = RgbaColor(245, 245, 245),
            background = RgbaColor(250, 250, 252),
            onBackground = RgbaColor(20, 22, 26),
            surface = RgbaColor(240, 242, 245),
            onSurface = RgbaColor(25, 27, 30)
        )
        val darkOverrides = ThemeColorSet(
            background = RgbaColor(16, 18, 22),
            onBackground = RgbaColor(235, 238, 242),
            surface = RgbaColor(28, 32, 38)
        )
        val cfg = ThemeConfig(
            mode = ThemeMode.AUTO,
            colors = fullSet,
            lightColors = ThemeColorSet(accent = RgbaColor(40, 100, 220)),
            darkColors = darkOverrides,
            styleSheet = ".custom { color: red; }"
        )
        expect(cfg.hasColorOverrides).toBe(true)
        for (bt in BootstrapType.entries) {
            val col = cfg.resolveBootstrapColor(bt, isDark = false)
            val fg = cfg.resolveBootstrapForeground(bt, isDark = false)
            if (bt == BootstrapType.NONE) {
                expect(col).toBeNull()
                expect(fg).toBeNull()
            } else {
                expect(col).toBeNotNull()
                expect(fg).toBeNotNull()
            }
        }
        val autoFg = ThemeConfig(colors = ThemeColorSet(success = RgbaColor(30, 160, 70)))
            .resolveBootstrapForeground(BootstrapType.SUCCESS, isDark = true)
        expect(autoFg).toBeNotNull()

        val css = cfg.generateWebBootstrapOverrideCss()
        expect(css).toContain("--bs-body-color:")
        expect(css).toContain("--bs-tertiary-bg:")
        expect(css).toContain(".nav-pills .nav-link.active")
        expect(css).toContain(".btn-danger")

        // Empty theme CSS
        expect(ThemeConfig.DEFAULT.generateWebBootstrapOverrideCss()).toContain("GenericUI ThemeConfig")

        // Compositing and contrast
        expect(ThemeConfig.compositeOver(RgbaColor(10, 20, 30, 255), RgbaColor(200, 200, 200))).toEqual(RgbaColor(10, 20, 30, 255))
        expect(ThemeConfig.compositeOver(RgbaColor(10, 20, 30, 0), RgbaColor(200, 210, 220))).toEqual(RgbaColor(200, 210, 220, 255))
        val blended = ThemeConfig.compositeOver(RgbaColor(0, 0, 0, 128), RgbaColor(255, 255, 255, 255))
        expect(blended.r in 120..135).toBe(true)
        expect(ThemeConfig.contrastRatio(RgbaColor(255, 255, 255), RgbaColor(0, 0, 0)) > 20.0).toBe(true)
        expect(ThemeConfig.autoContrastForeground(RgbaColor(200, 200, 200, 100), darkBackdrop = true)).toEqual(RgbaColor(255, 255, 255))

        // autoContrastForeground & wcagContrastForeground always maximize WCAG contrast ratio
        val contrastSamples = listOf(
            RgbaColor.fromHex("#B8C6EE") to false,
            RgbaColor.fromHex("#A9AAB5") to true,
            RgbaColor.fromHex("#4EA889") to true,
            RgbaColor.fromHex("#F2B8B5") to true,
            RgbaColor.fromHex("#FFB74D") to true,
            RgbaColor.fromHex("#0D6EFD") to false,
            RgbaColor(37, 99, 235, 90) to true,
            RgbaColor(200, 200, 200, 100) to true
        )
        for ((bg, darkBackdrop) in contrastSamples) {
            val backdrop = if (darkBackdrop) RgbaColor(18, 20, 26) else RgbaColor(255, 255, 255)
            val effectiveBg = if (bg.a < 255) ThemeConfig.compositeOver(bg, backdrop) else bg
            val autoFg = ThemeConfig.autoContrastForeground(bg, darkBackdrop = darkBackdrop)
            val wcagFg = ThemeConfig.wcagContrastForeground(bg, darkBackdrop = darkBackdrop)
            val autoDarkContrast = ThemeConfig.contrastRatio(RgbaColor(33, 37, 41), effectiveBg)
            val autoWhiteContrast = ThemeConfig.contrastRatio(RgbaColor.WHITE, effectiveBg)
            expect(autoFg).toEqual(if (autoDarkContrast > autoWhiteContrast) RgbaColor(33, 37, 41) else RgbaColor.WHITE)

            val wcagDarkContrast = ThemeConfig.contrastRatio(RgbaColor(18, 18, 18), effectiveBg)
            expect(wcagFg).toEqual(if (wcagDarkContrast > autoWhiteContrast) RgbaColor(18, 18, 18) else RgbaColor.WHITE)
        }
    }

    test("CssStyleSheet invalidation, media buckets, node/class resolution, cascade, and comments") {
        val css = """
            /* block comment */
            :root { --brand: #224466; --op: calc(0.5 + 0.25); }
            @media (min-width: 600px) and (max-width: 1000px) {
                #hero { opacity: var(--op); }
                .panel { color: var(--brand); }
                button { opacity: 0.9; }
                .host > * { opacity: 0.85; }
            }
            @keyframes fadePulse {
                from { opacity: 0; }
                to { opacity: 1; }
            }
            .anc:hover .target { color: #aa1122; }
            .anc:focus .target2 { color: #11aa22; }
            .anc:not(.off) .target3 { color: #1122aa; }
            .empty-rule { }
            .card:hover::before { content: "hi\"there"; color: #ff0000; }
            .card:focus::after { color: #00ff00; }
            .card:active::before { color: #0000ff; }
            .card:disabled::after { opacity: 0.4; }
            .card:checked::before { opacity: 0.6; }
            .card:focus-within { opacity: 0.8; }
            .card:enabled { color: #212529; background-color: #111111; }
            #cardId:not(#otherId):not(span) { opacity: calc(0.4 + 0.1); }
            .bg-url { background-image: url("https://example.com/bg.png"); aspect-ratio: 16 / 9; }
        """.trimIndent()

        val sheet = CssStyleSheet.parse(css)
        expect(sheet.isClassReferencedInSubject("panel")).toBe(true)
        expect(sheet.isClassReferencedInAncestor("anc")).toBe(true)
        expect(sheet.isClassReferencedInAncestor("off")).toBe(true)

        val webCss = sheet.toWebCss()
        expect(webCss).toContain("@media (min-width: 600px) and (max-width: 1000px)")
        expect(webCss).toContain("@keyframes fadePulse")

        expect(sheet.resolveMediaQueryBucket(500) != sheet.resolveMediaQueryBucket(600)).toBe(true)
        expect(sheet.resolveMediaQueryBucket(600) != sheet.resolveMediaQueryBucket(800)).toBe(true)

        val subCls = linkedSetOf<String>()
        val subIds = linkedSetOf<String>()
        val subTags = linkedSetOf<String>()
        val ancCls = linkedSetOf<String>()
        val ancIds = linkedSetOf<String>()
        val ancTags = linkedSetOf<String>()
        expect(sheet.collectMediaInvalidation(800, 800, subCls, subIds, subTags)).toBe(CssStyleSheet.DESCENDANT_INVALIDATION_NONE)
        val mediaMode = sheet.collectMediaInvalidation(400, 800, subCls, subIds, subTags, ancCls, ancIds, ancTags)
        expect(mediaMode).toBe(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
        expect("hero" in subIds).toBe(true)
        expect("panel" in subCls).toBe(true)

        val universalMediaSheet = CssStyleSheet.parse("@media (min-width: 600px) { * { opacity: 0.95; } }")
        expect(
            universalMediaSheet.collectMediaInvalidation(400, 800, linkedSetOf(), linkedSetOf(), linkedSetOf())
        ).toBe(CssStyleSheet.DESCENDANT_INVALIDATION_WHOLE_SUBTREE)

        // Precompiled & combineCascade
        expect(CssStyleSheet.combineCascade(emptyList()).rules.isEmpty()).toBe(true)
        val combined = CssStyleSheet.combineCascade(listOf(CssStyleSheet.empty(), sheet))
        expect(combined.filterForBackend(BackendTarget.Web).rules.isNotEmpty()).toBe(true)
        val pre = CssStyleSheet.precompiled(sheet.rules, sheet.keyframes)
        expect(pre.rules.size).toBe(sheet.rules.size)

        // resolveStyleForNode with dark ancestor, hover/focus/active/checked, :focus-within, :enabled
        val rootNode = W8CssNode(selectorTagName = "body", selectorClasses = setOf("bs-theme-dark"))
        val cardNode = rootNode.append(
            W8CssNode(
                selectorTagName = "div",
                selectorId = "cardId",
                selectorClasses = setOf("card"),
                selectorIsHovered = true,
                selectorIsActive = true,
                selectorIsEnabled = true,
                selectorIsChecked = true
            )
        )
        cardNode.append(W8CssNode(selectorTagName = "input", selectorIsFocused = true))
        val resolvedNode = sheet.resolveStyleForNode(cardNode, viewportWidthPx = 800)
        expect(resolvedNode.beforeStyle).toBeNotNull()
        expect(resolvedNode.opacity).toBe(0.5f)

        val disabledNode = W8CssNode(
            selectorTagName = "div",
            selectorClasses = setOf("card"),
            selectorIsEnabled = false
        )
        expect(sheet.resolveStyleForNode(disabledNode, viewportWidthPx = 800).afterStyle).toBeNotNull()

        // resolveStyleForClasses with ancestorChain + id + tag + disabled
        val clsStyle = sheet.resolveStyleForClasses(
            classes = setOf("target"),
            tagName = "div",
            id = "hero",
            ancestorChain = listOf(setOf("bs-theme-dark"), setOf("anc", "pseudo:hover")),
            viewportWidthPx = 800
        )
        expect(clsStyle.textColor).toEqual(RgbaColor(0xaa, 0x11, 0x22, 255))

        val urlStyle = sheet.resolveStyleForClasses(classes = setOf("bg-url"), viewportWidthPx = 800)
        expect(urlStyle.aspectRatio?.numericRatio).toBeNotNull()
        expect(CssStyleSheet.extractUrlFromCssValue("url('https://example.com/a.png')")).toBe("https://example.com/a.png")
        expect(CssStyleSheet.extractColorFromBackgroundShorthand("linear-gradient(#112233, #445566) #778899")).toEqual(RgbaColor(0x77, 0x88, 0x99, 255))
        expect(CssStyleSheet.extractColorFromBackgroundShorthand("#abcdef")).toEqual(RgbaColor(0xab, 0xcd, 0xef, 255))
        expect(CssStyleSheet.parseAspectRatio("16 / 9")).toBeNotNull()
        expect(CssStyleSheet.resolveCssColorValue("   ", isDarkTheme = false)).toBeNull()
    }

    test("StyledVisualSpec resolves from ComputedStyle, ComponentStyle, and BootstrapStyleSnapshot") {
        expect(StyledVisualSpec.fromComputedStyle(null)).toBeNull()
        expect(StyledVisualSpec.fromComputedStyle(ComputedStyle())).toBeNull()

        val computed = CssStyleSheet.parseInlineStyle(
            "background-image: linear-gradient(#112233, #445566); color: #ffffff; border-width: 2px; border-style: dashed; border-radius: 8px; opacity: 0.85; padding: 4px 6px 8px 10px; width: 120px; height: 60px; min-width: 40px; min-height: 20px; gap: 6px; box-shadow: 1px 2px 4px #123456; backdrop-filter: blur(5px); filter: brightness(1.1); font-size: 15px; font-family: Inter; font-weight: 600; --placeholder-color: #778899;"
        )
        val spec = StyledVisualSpec.fromComputedStyle(computed)
        expect(spec).toBeNotNull()
        expect(spec!!.borderWidthPx).toBe(2f)
        expect(spec.borderStyle).toBe(CssBorderStyle.DASHED)
        expect(spec.opacity).toBe(0.85f)
        expect(spec.widthPx).toBe(120)
        expect(spec.heightPx).toBe(60)
        expect(spec.minWidthPx).toBe(40)
        expect(spec.minHeightPx).toBe(20)
        expect(spec.gapPx).toBe(6)
        expect(spec.backdropBlurPx).toBe(5f)
        expect(spec.fontSizePx).toBe(15f)
        expect(spec.fontFamily).toBe("Inter")
        expect(spec.fontWeightNumeric).toBe(600)
        expect(spec.placeholderColor).toEqual(RgbaColor(0x77, 0x88, 0x99, 255))

        val compStyle = ComponentStyle().apply {
            borderTopWidth = CssLength(3f, CssUnit.PX)
            borderTopStyle = CssBorderStyle.DOTTED
            paddingTop = CssLength(4f, CssUnit.PX)
        }
        val linkSnap = BootstrapStyleSnapshot(
            type = BootstrapType.LINK,
            borderRadius = BorderRadiusStyle.PILL,
            opacity = BootstrapOpacity.OPACITY_75,
            paddingTop = SpacingScale.S1,
            paddingBottom = SpacingScale.S2,
            paddingStart = SpacingScale.S3,
            paddingEnd = SpacingScale.S4
        )
        val linkSpec = StyledVisualSpec.fromComponentAndComputed(compStyle, null, linkSnap, darkTheme = false)
        expect(linkSpec.backgroundColor).toEqual(RgbaColor.TRANSPARENT)
        expect(linkSpec.borderRadiusPx).toBe(999f)
        expect(linkSpec.borderStyle).toBe(CssBorderStyle.DOTTED)

        val outlineSnap = BootstrapStyleSnapshot(
            type = null,
            backgroundType = BootstrapType.DANGER,
            textColorType = BootstrapType.INFO,
            borderType = BootstrapType.WARNING,
            borderWidth = BootstrapBorderWidth.BORDER_2,
            outline = true,
            borderRadius = BorderRadiusStyle.XXL,
            paddingX = SpacingScale.S2,
            paddingY = SpacingScale.S1
        )
        val outlineSpec = StyledVisualSpec.fromComponentAndComputed(null, computed, outlineSnap, darkTheme = true)
        expect(outlineSpec.borderRadiusPx).toBe(8f)

        for (rad in BorderRadiusStyle.entries) {
            val s = BootstrapStyleSnapshot(type = BootstrapType.PRIMARY, borderRadius = rad, paddingAll = SpacingScale.S2)
            expect(StyledVisualSpec.fromComponentAndComputed(null, null, s, darkTheme = true).borderRadiusPx).toBeNotNull()
        }
    }
}
