package com.nexustools.genericui.style

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.typography.Badge
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.enums.bootstrap.BootstrapAspectRatio
import com.nexustools.genericui.enums.bootstrap.BootstrapBorderWidth
import com.nexustools.genericui.enums.bootstrap.BootstrapFlexGrow
import com.nexustools.genericui.enums.bootstrap.BootstrapFlexShrink
import com.nexustools.genericui.enums.bootstrap.BootstrapFloat
import com.nexustools.genericui.enums.bootstrap.BootstrapFontSize
import com.nexustools.genericui.enums.bootstrap.BootstrapHeight
import com.nexustools.genericui.enums.bootstrap.BootstrapLineHeight
import com.nexustools.genericui.enums.bootstrap.BootstrapObjectFit
import com.nexustools.genericui.enums.bootstrap.BootstrapOpacity
import com.nexustools.genericui.enums.bootstrap.BootstrapPointerEvents
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.BootstrapUserSelect
import com.nexustools.genericui.enums.bootstrap.BootstrapVisibility
import com.nexustools.genericui.enums.bootstrap.BootstrapWidth
import com.nexustools.genericui.enums.bootstrap.DisplayMode
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.bootstrap.JustifyContent
import com.nexustools.genericui.enums.bootstrap.ShadowElevation
import com.nexustools.genericui.enums.bootstrap.SpacingScale
import com.nexustools.genericui.enums.bootstrap.TextAlignment
import com.nexustools.genericui.enums.css.CssBorderStyle
import com.nexustools.genericui.enums.css.CssBoxSizing
import com.nexustools.genericui.enums.css.CssCursor
import com.nexustools.genericui.enums.css.CssDisplay
import com.nexustools.genericui.enums.css.CssFontStyle
import com.nexustools.genericui.enums.css.CssGenericFontFamily
import com.nexustools.genericui.enums.css.CssPointerEvents
import com.nexustools.genericui.enums.css.CssPosition
import com.nexustools.genericui.enums.css.CssTextDecoration
import com.nexustools.genericui.enums.css.CssUnit
import com.nexustools.genericui.enums.css.CssUserSelect
import com.nexustools.genericui.enums.css.CssVisibility
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.color.BootstrapColorPalette
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CompiledSelectorSegment
import com.nexustools.genericui.style.css.CompiledStyleRule
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.CssAspectRatio
import com.nexustools.genericui.style.css.CssCombinator
import com.nexustools.genericui.style.css.CssCornerRadii
import com.nexustools.genericui.style.css.CssCustomCursor
import com.nexustools.genericui.style.css.CssEdgeLengths
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssFontFamily
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssShadow
import com.nexustools.genericui.style.css.CssShadowList
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.sass.SassKotlinPrecompiler
import com.nexustools.genericui.style.theme.SystemThemeDetector
import com.nexustools.genericui.style.theme.ThemeColorSet
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val componentStyleBootstrapAndThemeSuite: JestSuiteNode = jestSuite("ComponentStyleBootstrapAndThemeTest") {

    it("testComponentStyleTypedPropertiesNullClearingAndImportantFlags") {

        val btn = Button("Styled Button")
        val s = btn.style

        s.color = RgbaColor.fromHex("#ff0000")
        s.markImportant(CssProperty.COLOR)
        s.backgroundColor = RgbaColor.fromHex("#112233")
        s.accentColor = RgbaColor.fromHex("#0d6efd")
        s.width = CssLength.px(240f)
        s.height = CssLength.px(48f)
        s.padding = CssEdgeLengths.px(verticalPx = 8f, horizontalPx = 16f)
        s.margin = CssEdgeLengths.px(4f)
        s.borderWidth = CssEdgeLengths.px(2f)
        s.borderStyle = CssBorderStyle.SOLID
        s.borderColor = RgbaColor.fromHex("#445566")
        s.borderRadius = CssCornerRadii.px(14f)
        s.markImportant(CssProperty.BORDER_RADIUS)
        s.display = CssDisplay.INLINE_FLEX
        s.visibility = CssVisibility.VISIBLE
        s.position = CssPosition.RELATIVE
        s.boxSizing = CssBoxSizing.BORDER_BOX
        s.fontSize = CssLength.px(15f)
        s.fontWeight = FontWeight.BOLD
        s.fontStyle = CssFontStyle.ITALIC
        s.fontFamily = CssFontFamily.named("Inter", CssGenericFontFamily.SANS_SERIF)
        s.textAlign = TextAlignment.CENTER
        s.textDecoration = CssTextDecoration.UNDERLINE
        s.userSelect = CssUserSelect.NONE
        s.pointerEvents = CssPointerEvents.AUTO
        s.cursor = CssCursor.POINTER
        s.boxShadow = CssShadowList.of(CssShadow.px(offsetX = 0f, offsetY = 4f, blurRadius = 12f, color = RgbaColor(0, 0, 0, 128)))
        s.filter = CssFilter.blur(CssLength.px(3f))
        s.aspectRatio = CssAspectRatio.of(16f, 9f)
        s.zIndex = 10
        s.opacity = 0.9f

        expect(s.isImportant(CssProperty.COLOR)).toBe(true)
        expect(s.isImportant(CssProperty.BORDER_RADIUS)).toBe(true)
        expect(s.isImportant(CssProperty.BACKGROUND_COLOR)).toBe(false)
        expect(s.color).toEqual(RgbaColor.fromHex("#ff0000"))
        expect(s.backgroundColor).toEqual(RgbaColor.fromHex("#112233"))
        expect(s.accentColor).toEqual(RgbaColor.fromHex("#0d6efd"))
        expect(s.width?.value).toEqual(240f)
        expect(s.height?.value).toEqual(48f)
        expect(s.borderRadius?.topLeft?.value).toEqual(14f)
        expect(s.borderStyle).toEqual(CssBorderStyle.SOLID)
        expect(s.display).toEqual(CssDisplay.INLINE_FLEX)
        expect(s.visibility).toEqual(CssVisibility.VISIBLE)
        expect(s.position).toEqual(CssPosition.RELATIVE)
        expect(s.boxSizing).toEqual(CssBoxSizing.BORDER_BOX)
        expect(s.fontWeight).toEqual(FontWeight.BOLD)
        expect(s.fontStyle).toEqual(CssFontStyle.ITALIC)
        expect(s.textAlign).toEqual(TextAlignment.CENTER)
        expect(s.textDecoration).toEqual(CssTextDecoration.UNDERLINE)
        expect(s.userSelect).toEqual(CssUserSelect.NONE)
        expect(s.pointerEvents).toEqual(CssPointerEvents.AUTO)
        expect(s.cursor).toEqual(CssCursor.POINTER)
        expect(s.zIndex).toEqual(10)
        expect(s.opacity).toEqual(0.9f)

        expect(s.hasProperty(CssProperty.COLOR)).toBe(true)
        expect(s.hasProperty(CssProperty.BORDER_RADIUS)).toBe(true)
        expect(s.hasProperty(CssProperty.BACKGROUND_COLOR)).toBe(true)

        // Verify null clearing removes declarations and !important flags
        s.color = null
        s.borderRadius = null
        s.padding = null
        s.accentColor = null
        expect(s.color).toBeNull()
        expect(s.isImportant(CssProperty.COLOR)).toBe(false)
        expect(s.borderRadius).toBeNull()
        expect(s.isImportant(CssProperty.BORDER_RADIUS)).toBe(false)
        expect(s.padding).toBeNull()
        expect(s.accentColor).toBeNull()

    }


    it("testComponentBootstrapAndStrictUserClassIsolation") {

        val container = Container()
        val b = container.bootstrap

        // Default BootstrapType is NONE
        expect(b.type).toEqual(BootstrapType.NONE)

        // Configure Bootstrap properties via bootstrap
        b.display = DisplayMode.FLEX
        b.flexDirection = FlexDirection.COLUMN
        b.justifyContent = JustifyContent.BETWEEN
        b.alignItems = AlignItems.CENTER
        b.padding = SpacingScale.S3
        b.marginTop = SpacingScale.AUTO
        b.backgroundType = BootstrapType.PRIMARY
        b.textColorType = BootstrapType.LIGHT
        b.borderType = BootstrapType.INFO
        b.borderWidth = BootstrapBorderWidth.BORDER_2
        b.shadow = ShadowElevation.LG
        b.width = BootstrapWidth.W_75
        b.height = BootstrapHeight.H_100
        b.opacity = BootstrapOpacity.OPACITY_75
        b.fontSize = BootstrapFontSize.FS_4
        b.lineHeight = BootstrapLineHeight.LH_LG
        b.flexGrow = BootstrapFlexGrow.GROW_1
        b.flexShrink = BootstrapFlexShrink.SHRINK_0
        b.floatSide = BootstrapFloat.START
        b.userSelect = BootstrapUserSelect.NONE
        b.pointerEvents = BootstrapPointerEvents.AUTO
        b.objectFit = BootstrapObjectFit.COVER
        b.aspectRatio = BootstrapAspectRatio.RATIO_16X9
        b.visibility = BootstrapVisibility.VISIBLE

        // Strict isolation: Bootstrap enum classes MUST NOT appear in getClasses(), getClass(), or hasClass()
        expect(container.getClasses().isEmpty()).toBe(true)
        expect(container.getClass()).toEqual("")
        expect(container.hasClass("d-flex")).toBe(false)
        expect(container.hasClass("p-3")).toBe(false)
        expect(container.hasClass("mt-auto")).toBe(false)
        expect(container.hasClass("bg-primary")).toBe(false)
        expect(container.hasClass("w-75")).toBe(false)
        expect(container.hasClass("container")).toBe(false)

        // User-added classes via addClass/removeClass/setClass work strictly on custom classes
        container.addClass("custom-panel featured-box")
        expect(container.getClasses()).toEqual(setOf("custom-panel", "featured-box"))
        expect(container.getClass()).toEqual("custom-panel featured-box")
        expect(container.hasClass("custom-panel")).toBe(true)
        expect(container.hasClass("featured-box")).toBe(true)

        container.removeClass("featured-box")
        expect(container.getClasses()).toEqual(setOf("custom-panel"))
        expect(container.hasClass("featured-box")).toBe(false)

        // Verify Bootstrap properties remain completely intact after user class manipulation
        expect(b.display).toEqual(DisplayMode.FLEX)
        expect(b.padding).toEqual(SpacingScale.S3)
        expect(b.marginTop).toEqual(SpacingScale.AUTO)
        expect(b.width).toEqual(BootstrapWidth.W_75)
        expect(b.height).toEqual(BootstrapHeight.H_100)
        expect(b.borderWidth).toEqual(BootstrapBorderWidth.BORDER_2)
        expect(b.opacity).toEqual(BootstrapOpacity.OPACITY_75)
        expect(b.fontSize).toEqual(BootstrapFontSize.FS_4)
        expect(b.lineHeight).toEqual(BootstrapLineHeight.LH_LG)
        expect(b.flexGrow).toEqual(BootstrapFlexGrow.GROW_1)
        expect(b.flexShrink).toEqual(BootstrapFlexShrink.SHRINK_0)
        expect(b.floatSide).toEqual(BootstrapFloat.START)
        expect(b.userSelect).toEqual(BootstrapUserSelect.NONE)
        expect(b.pointerEvents).toEqual(BootstrapPointerEvents.AUTO)
        expect(b.objectFit).toEqual(BootstrapObjectFit.COVER)
        expect(b.aspectRatio).toEqual(BootstrapAspectRatio.RATIO_16X9)
        expect(b.visibility).toEqual(BootstrapVisibility.VISIBLE)

        val enumClasses = b.toEnumClassSet()
        expect("d-flex" in enumClasses).toBe(true)
        expect("p-3" in enumClasses).toBe(true)
        expect("mt-auto" in enumClasses).toBe(true)
        expect("bg-primary" in enumClasses).toBe(true)
        expect("w-75" in enumClasses).toBe(true)
        expect("h-100" in enumClasses).toBe(true)
        expect("border-2" in enumClasses).toBe(true)
        expect("opacity-75" in enumClasses).toBe(true)
        expect("fs-4" in enumClasses).toBe(true)
        expect("lh-lg" in enumClasses).toBe(true)
        expect("flex-grow-1" in enumClasses).toBe(true)
        expect("flex-shrink-0" in enumClasses).toBe(true)
        expect("float-start" in enumClasses).toBe(true)
        expect("user-select-none" in enumClasses).toBe(true)
        expect("pe-auto" in enumClasses).toBe(true)
        expect("object-fit-cover" in enumClasses).toBe(true)
        expect("ratio-16x9" in enumClasses).toBe(true)
        expect("visible" in enumClasses).toBe(true)

        // Verify null clearing on ComponentBootstrap
        b.padding = null
        b.width = null
        expect(b.padding).toBeNull()
        expect(b.width).toBeNull()
        expect("p-3" in b.toEnumClassSet()).toBe(false)
        expect("w-75" in b.toEnumClassSet()).toBe(false)

    }


    it("testCustomCursorFromResourceImageBufferSvgAndCssStyleSheet") {

        val cursorResId = ResourceID(0x7f010099, ResourceType.DRAWABLE, "brush_cursor", "drawable/brush_cursor.png")
        val resCursor = CssCustomCursor.fromResource(
            resourceId = cursorResId,
            hotspotX = 4,
            hotspotY = 6,
            fallback = CssCursor.CROSSHAIR
        )
        expect(resCursor.resourceId).toEqual(cursorResId)
        expect(resCursor.hotspotX).toEqual(4)
        expect(resCursor.hotspotY).toEqual(6)
        expect(resCursor.fallback).toEqual(CssCursor.CROSSHAIR)

        val pixels = ImageBuffer(16, 16)
        val imgCursor = CssCustomCursor.fromImageBuffer(
            imageBuffer = pixels,
            hotspotX = 8,
            hotspotY = 8,
            fallback = CssCursor.POINTER
        )
        expect(imgCursor.imageBuffer).toBeNotNull()
        expect(imgCursor.hotspotX).toEqual(8)
        expect(imgCursor.hotspotY).toEqual(8)

        val svgCursor = CssCustomCursor.fromSvg(
            svgMarkup = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"24\" height=\"24\"><circle cx=\"12\" cy=\"12\" r=\"6\"/></svg>",
            widthPx = 24,
            heightPx = 24,
            hotspotX = 12,
            hotspotY = 12,
            fallback = CssCursor.DEFAULT
        )
        expect(svgCursor.svgMarkup).toBeNotNull()
        expect(svgCursor.resolveToImageBuffer()).toBeNotNull()

        val btn = Button("Paint")
        btn.style.cursor = resCursor
        expect(btn.style.cursor).toEqual(resCursor)
        expect(btn.resolveEffectiveStyle().cursor).toEqual(resCursor)

        val sheet = CssStyleSheet.parse(
            """
            .canvas-viewport {
                cursor: url("@drawable/brush_cursor") 3 5, crosshair;
                accent-color: #22c55e;
            }
            """.trimIndent()
        )
        val resolved = sheet.resolveStyleForClasses(setOf("canvas-viewport"))
        val parsedCursor = (resolved.cursor).also { expect(it is CssCustomCursor).toBe(true) } as CssCustomCursor
        expect(parsedCursor.hotspotX).toEqual(3)
        expect(parsedCursor.hotspotY).toEqual(5)
        expect(parsedCursor.fallback).toEqual(CssCursor.CROSSHAIR)
        expect(resolved.accentColor).toEqual(RgbaColor.fromHex("#22c55e"))

    }


    it("testCompiledStyleRulePrecompilerAndResourceReferencesInScss") {

        val primaryColorId = ResourceID(0x7f030010, ResourceType.COLOR, "brand_primary")
        val padDimenId = ResourceID(0x7f040010, ResourceType.DIMEN, "card_radius")
        Resources.activeTable.registerColor(primaryColorId, RgbaColor.fromHex("#3b82f6"))
        Resources.activeTable.registerDimen(padDimenId, 16f)

        val precompiled = SassKotlinPrecompiler.precompile(
            scssSource = """
                .brand-card {
                    background-color: @color/brand_primary;
                    border-radius: @dimen/card_radius;
                }
            """.trimIndent(),
            name = "brand",
            resourcePath = "styles/brand.scss"
        )

        expect(precompiled.compiledRules.isNotEmpty()).toBe(true)
        val resolved = precompiled.styleSheet.resolveStyleForClasses(setOf("brand-card"))
        expect(resolved.backgroundColor).toEqual(RgbaColor.fromHex("#3b82f6"))
        expect(resolved.borderRadius?.topLeft?.resolvePx()).toEqual(16f)

        // Direct CompiledStyleRule construction (used by build-time codegen)
        val compiledRule = CompiledStyleRule(
            selector = "div.compiled-box > button.action-btn",
            segments = listOf(
                CompiledSelectorSegment(tagName = "div", classes = setOf("compiled-box"), combinatorToNext = CssCombinator.CHILD),
                CompiledSelectorSegment(tagName = "button", classes = setOf("action-btn"))
            ),
            style = ComponentStyle().apply {
                backgroundColor = RgbaColor.fromHex("#10b981")
                borderRadius = CssCornerRadii.px(12f)
                markImportant(CssProperty.BORDER_RADIUS)
            }
        )
        val compiledSheet = CssStyleSheet.precompiledFromCompiledRules(listOf(compiledRule))
        val parentBox = Container("div").apply { addClass("compiled-box") }
        val childBtn = Button("Go").apply { addClass("action-btn") }
        parentBox.addChild(childBtn)

        val btnComputed = compiledSheet.resolveStyleForComponent(childBtn)
        expect(btnComputed.backgroundColor).toEqual(RgbaColor.fromHex("#10b981"))
        expect(btnComputed.borderRadius?.topLeft?.resolvePx()).toEqual(12f)

    }


    it("testApplicationStyleSheetsAndThemeModeAutoDarkLight") {

        val styleResId = ResourceID(0x7f0c0001, ResourceType.STYLE, "app_main", "styles/app_main.scss")
        expect(styleResId.type).toEqual(ResourceType.STYLE)

        val precompiled = SassKotlinPrecompiler.precompile(
            scssSource = """
                .themed-panel {
                    background-color: #1e293b;
                    border-radius: 8px;
                }
            """.trimIndent(),
            name = "app_main",
            resourcePath = "styles/app_main.scss"
        )
        Resources.activeTable.registerStyleSheet(styleResId, precompiled)

        val root = Container().apply { addClass("themed-panel") }
        val app = Application(initialContent = root, title = "Styled App")

        // Default theme mode is AUTO
        expect(app.getThemeMode()).toEqual(ThemeMode.AUTO)

        // Simulate OS theme detection for AUTO mode
        val previousProvider = SystemThemeDetector.backendDetector
        try {
            SystemThemeDetector.backendDetector = { ThemeMode.LIGHT }
            expect(app.getResolvedTheme()).toEqual(ThemeMode.LIGHT)

            SystemThemeDetector.backendDetector = { ThemeMode.DARK }
            expect(app.getResolvedTheme()).toEqual(ThemeMode.DARK)

            var observedResolvedTheme: ThemeMode? = null
            app.addThemeChangeListener { resolved ->
                observedResolvedTheme = resolved
            }

            app.setThemeMode(ThemeMode.LIGHT)
            expect(app.getThemeMode()).toEqual(ThemeMode.LIGHT)
            expect(app.getResolvedTheme()).toEqual(ThemeMode.LIGHT)
            expect(observedResolvedTheme).toEqual(ThemeMode.LIGHT)

            app.setThemeMode(ThemeMode.AUTO)
            SystemThemeDetector.notifySystemThemeChanged(ThemeMode.LIGHT)
            expect(observedResolvedTheme).toEqual(ThemeMode.LIGHT)
        } finally {
            SystemThemeDetector.backendDetector = previousProvider
        }

        // Add and remove stylesheets by ResourceID and by path
        app.addStyleSheet(styleResId)
        expect(app.hasStyleSheet(styleResId)).toBe(true)
        expect(app.hasStyleSheet("styles/app_main.scss")).toBe(true)
        expect(app.getStyleSheets().size).toEqual(1)
        expect(root.computedStyle?.backgroundColor).toEqual(RgbaColor.fromHex("#1e293b"))
        expect(root.computedStyle?.borderRadius?.topLeft?.resolvePx()).toEqual(8f)

        expect(app.removeStyleSheet(styleResId)).toBe(true)
        expect(app.hasStyleSheet(styleResId)).toBe(false)
        expect(app.getStyleSheets().isEmpty()).toBe(true)

        app.addStyleSheet("styles/app_main.scss")
        expect(app.hasStyleSheet("styles/app_main.scss")).toBe(true)
        expect(app.removeStyleSheet(precompiled)).toBe(true)
        expect(app.hasStyleSheet("styles/app_main.scss")).toBe(false)

    }


    it("testThemeConfigAndSystemComponentStyleFiltering") {

        val customTheme = com.nexustools.genericui.style.theme.ThemeConfig(
            mode = ThemeMode.DARK,
            colors = com.nexustools.genericui.style.theme.ThemeColorSet(
                primary = RgbaColor.fromHex("#ff6600"),
                onPrimary = RgbaColor.WHITE,
                info = RgbaColor.fromHex("#00b4d8")
            ),
            lightColors = com.nexustools.genericui.style.theme.ThemeColorSet(
                background = RgbaColor.fromHex("#f8fafc")
            ),
            darkColors = com.nexustools.genericui.style.theme.ThemeColorSet(
                background = RgbaColor.fromHex("#0f172a")
            )
        )

        expect(customTheme.resolveBootstrapColor(BootstrapType.PRIMARY, isDark = true)).toEqual(RgbaColor.fromHex("#ff6600"))
        expect(customTheme.resolveBootstrapForeground(BootstrapType.PRIMARY, isDark = true)).toEqual(RgbaColor.WHITE)
        expect(customTheme.resolveBootstrapColor(BootstrapType.INFO, isDark = false)).toEqual(RgbaColor.fromHex("#00b4d8"))
        expect(customTheme.resolveEffectiveColors(isDark = true).background).toEqual(RgbaColor.fromHex("#0f172a"))
        expect(customTheme.resolveEffectiveColors(isDark = false).background).toEqual(RgbaColor.fromHex("#f8fafc"))

        val webCss = customTheme.generateWebBootstrapOverrideCss()
        expect(webCss.contains("--bs-primary: #ff6600")).toBe(true)
        expect(webCss.contains(".btn-primary")).toBe(true)

        val app = Application(initialContent = Container(), title = "Themed App")
        app.setThemeConfig(customTheme)
        expect(app.getThemeConfig()).toEqual(customTheme)
        expect(com.nexustools.genericui.style.color.BootstrapColorPalette.resolveColor(BootstrapType.PRIMARY, darkMode = true, themeConfig = app.getThemeConfig())).toEqual(RgbaColor.fromHex("#ff6600"))

        // Verify system component style filtering (standard control vs text element vs StyledContainer)
        val fullStyle = ComponentStyle().apply {
            width = CssLength.px(200)
            padding = CssEdgeLengths.px(8)
            backgroundColor = RgbaColor.fromHex("#dc3545")
            borderRadius = CssCornerRadii.px(12)
            color = RgbaColor.fromHex("#10b981")
            fontSize = CssLength.px(20)
            fontWeight = FontWeight.BOLD
        }

        // 1. Standard control (allowTypography = false, allowAestheticSkin = false): keeps layout, strips typography & skin
        val standardFiltered = fullStyle.copyFilteredForSystemComponent(allowTypography = false, allowAestheticSkin = false)
        expect(standardFiltered.width?.value).toEqual(200f)
        expect(standardFiltered.padding).toBeNotNull()
        expect(standardFiltered.backgroundColor).toBeNull()
        expect(standardFiltered.borderRadius).toBeNull()
        expect(standardFiltered.color).toBeNull()
        expect(standardFiltered.fontSize).toBeNull()
        expect(standardFiltered.fontWeight).toBeNull()

        // 2. Text / Typography element (allowTypography = true, allowAestheticSkin = false): keeps layout & typography, strips skin
        val textFiltered = fullStyle.copyFilteredForSystemComponent(allowTypography = true, allowAestheticSkin = false)
        expect(textFiltered.width?.value).toEqual(200f)
        expect(textFiltered.color).toEqual(RgbaColor.fromHex("#10b981"))
        expect(textFiltered.fontSize?.value).toEqual(20f)
        expect(textFiltered.fontWeight).toEqual(FontWeight.BOLD)
        expect(textFiltered.backgroundColor).toBeNull()
        expect(textFiltered.borderRadius).toBeNull()

        // 3. StyledContainer / StyledButton (allowTypography = true, allowAestheticSkin = true): keeps everything
        val styledFiltered = fullStyle.copyFilteredForSystemComponent(allowTypography = true, allowAestheticSkin = true)
        expect(styledFiltered.backgroundColor).toEqual(RgbaColor.fromHex("#dc3545"))
        expect(styledFiltered.borderRadius?.topLeft?.value).toEqual(12f)
        expect(styledFiltered.color).toEqual(RgbaColor.fromHex("#10b981"))

    }


    it("testBadgeAndTranslucentForegroundContrastOnDarkAndOverlaySurfaces") {

        val prevApp = Application.current
        try {
            val darkHost = Container("overlay-host").apply {
                surfaceThemeOverride = ThemeMode.DARK
            }
            val directPlayPill = Badge("DIRECT PLAY", type = BootstrapType.INFO, pill = true)
            val fallbackPill = Badge("HD", type = BootstrapType.NONE, pill = true)
            darkHost.addChild(directPlayPill)
            darkHost.addChild(fallbackPill)

            expect(directPlayPill.isOnDarkSurface()).toBe(true)
            expect(fallbackPill.isOnDarkSurface()).toBe(true)

            // Even with dark/translucent pill fills, resolved foreground achieves strong contrast and never stays low-contrast black
            directPlayPill.style.update {
                backgroundColor = RgbaColor(79, 140, 255, 72)
                color = RgbaColor(33, 37, 41, 255)
            }
            val resolvedDirectFg = directPlayPill.resolveEffectivePillForegroundColor(darkTheme = true)
            val compositedDirectBg = ThemeConfig.compositeOver(
                RgbaColor(79, 140, 255, 72),
                RgbaColor(14, 16, 22, 255)
            )
            expect(resolvedDirectFg).toEqual(RgbaColor.WHITE)
            expect(ThemeConfig.contrastRatio(resolvedDirectFg, compositedDirectBg) >= 4.5).toBe(true)

            // No-type .badge fallback on dark surface uses dark surface fill and white foreground
            val fallbackBg = fallbackPill.resolveEffectivePillBackgroundColor(darkTheme = true)
            val fallbackFg = fallbackPill.resolveEffectivePillForegroundColor(darkTheme = true)
            expect(ThemeConfig.relativeLuminance(fallbackBg) < 138).toBe(true)
            expect(fallbackFg).toEqual(RgbaColor.WHITE)
            expect(ThemeConfig.contrastRatio(fallbackFg, fallbackBg) >= 4.5).toBe(true)

            // Translucent color compositing over dark backdrop vs light backdrop in ThemeConfig.autoContrastForeground
            val translucentBlue = RgbaColor(37, 99, 235, 90)
            expect(ThemeConfig.autoContrastForeground(translucentBlue, darkBackdrop = true)).toEqual(RgbaColor.WHITE)
            expect(ThemeConfig.autoContrastForeground(translucentBlue, darkBackdrop = false)).toEqual(RgbaColor(33, 37, 41))
        } finally {
            Application.current = prevApp
        }

    }

    it("testHandlerDarkPaletteAutoContrastAndBadgeForegroundSelection") {
        val handlerColors = listOf(
            BootstrapType.PRIMARY to RgbaColor.fromHex("#B8C6EE"),
            BootstrapType.SECONDARY to RgbaColor.fromHex("#A9AAB5"),
            BootstrapType.SUCCESS to RgbaColor.fromHex("#4EA889"),
            BootstrapType.DANGER to RgbaColor.fromHex("#F2B8B5"),
            BootstrapType.WARNING to RgbaColor.fromHex("#FFB74D")
        )
        val darkAutoExpected = RgbaColor(33, 37, 41)
        val darkWcagExpected = RgbaColor(18, 18, 18)
        for ((_, fill) in handlerColors) {
            val autoFg = ThemeConfig.autoContrastForeground(fill, darkBackdrop = true)
            expect(autoFg).toEqual(darkAutoExpected)
            expect(ThemeConfig.contrastRatio(autoFg, fill) >= 4.5).toBe(true)

            val wcagFg = ThemeConfig.wcagContrastForeground(fill, darkBackdrop = true)
            expect(wcagFg).toEqual(darkWcagExpected)
            expect(ThemeConfig.contrastRatio(wcagFg, fill) >= 4.5).toBe(true)
        }

        val handlerDarkTheme = ThemeConfig(
            mode = ThemeMode.DARK,
            darkColors = ThemeColorSet(
                primary = RgbaColor.fromHex("#B8C6EE"),
                secondary = RgbaColor.fromHex("#A9AAB5"),
                success = RgbaColor.fromHex("#4EA889"),
                danger = RgbaColor.fromHex("#F2B8B5"),
                warning = RgbaColor.fromHex("#FFB74D")
            )
        )
        for ((type, fill) in handlerColors) {
            val resolvedFg = BootstrapColorPalette.resolveForegroundOn(type, darkMode = true, themeConfig = handlerDarkTheme)
            expect(resolvedFg).toEqual(darkAutoExpected)
            expect(ThemeConfig.contrastRatio(resolvedFg, fill) >= 4.5).toBe(true)
        }

        val prevApp = Application.current
        val prevConfig = GenericUI.defaultThemeConfig
        try {
            Application.current = null
            GenericUI.defaultThemeConfig = handlerDarkTheme
            val darkHost = Container("handler-dark").apply {
                surfaceThemeOverride = ThemeMode.DARK
            }
            val successBadge = Badge("ACTIVE", type = BootstrapType.SUCCESS, pill = true).apply {
                style.color = RgbaColor.WHITE
            }
            darkHost.addChild(successBadge)
            val resolvedBadgeFg = successBadge.resolveEffectivePillForegroundColor(darkTheme = true)
            expect(resolvedBadgeFg).toEqual(darkAutoExpected)
            expect(ThemeConfig.contrastRatio(resolvedBadgeFg, RgbaColor.fromHex("#4EA889")) >= 4.5).toBe(true)
        } finally {
            GenericUI.defaultThemeConfig = prevConfig
            Application.current = prevApp
        }
    }


    it("testCssUnitNumberAndUnitlessLineHeightParsingAndResolution") {

        expect(CssUnit.NUMBER.symbol).toEqual("")
        expect(CssUnit.fromCss("")).toBeNull()
        expect(CssLength.number(1.5f)).toEqual(CssLength(1.5f, CssUnit.NUMBER))
        expect(CssLength.number(1.5f).resolvePx()).toEqual(1.5f)
        expect(CssLength.number(1.5f).resolveLineHeightPx(com.nexustools.genericui.style.css.CssResolveContext(parentFontSizePx = 20f))).toEqual(30f)
        expect(CssLength.number(1.5f).resolveLineHeightPx()).toEqual(24f)

        expect(CssLength.parseLineHeight("1")).toEqual(CssLength(1f, CssUnit.NUMBER))
        expect(CssLength.parseLineHeight(" 1.38 !important ")).toEqual(CssLength(1.38f, CssUnit.NUMBER))
        expect(CssLength.parseLineHeight("0")).toEqual(CssLength(0f, CssUnit.NUMBER))
        expect(CssLength.parseLineHeight("18px")).toEqual(CssLength(18f, CssUnit.PX))
        expect(CssLength.parseLineHeight("1.5em")).toEqual(CssLength(1.5f, CssUnit.EM))
        expect(CssLength.parseLineHeight("120%")).toEqual(CssLength(120f, CssUnit.PERCENT))
        expect(CssLength.parseLineHeight(null)).toBeNull()
        expect(CssLength.parseLineHeight("  ")).toBeNull()

        // CssLength.parse remains backward-compatible for non-line-height bare numeric strings
        expect(CssLength.parse("12")).toEqual(CssLength(12f, CssUnit.PX))

        val sheet = CssStyleSheet.parse(
            """
            .badge { line-height: 1; font-size: 12px; }
            .title { line-height: 1.38; font-size: 20px; }
            .fixed { line-height: 24px; }
            """.trimIndent()
        )
        val badgeContainer = Container().apply {
            addClass("badge")
            applyStyleSheet(sheet)
        }
        val titleContainer = Container().apply {
            addClass("title")
            applyStyleSheet(sheet)
        }
        val fixedContainer = Container().apply {
            addClass("fixed")
            applyStyleSheet(sheet)
        }
        expect(badgeContainer.computedStyle?.lineHeight).toEqual(CssLength(1f, CssUnit.NUMBER))
        expect(badgeContainer.computedStyle?.lineHeight?.resolveLineHeightPx(com.nexustools.genericui.style.css.CssResolveContext(parentFontSizePx = 12f))).toEqual(12f)
        expect(titleContainer.computedStyle?.lineHeight).toEqual(CssLength(1.38f, CssUnit.NUMBER))
        expect(kotlin.math.abs((titleContainer.computedStyle?.lineHeight?.resolveLineHeightPx(com.nexustools.genericui.style.css.CssResolveContext(parentFontSizePx = 20f)) ?: -1f) - (27.6f)) <= (0.001f)).toBe(true)
        expect(fixedContainer.computedStyle?.lineHeight).toEqual(CssLength(24f, CssUnit.PX))

        val precompiled = SassKotlinPrecompiler.precompile(
            scssSource = ".badge { line-height: 1; } .title { line-height: 1.38; }",
            name = "UnitlessTest"
        )
        expect(precompiled.compiledRules[0].style.lineHeight).toEqual(CssLength(1f, CssUnit.NUMBER))
        expect(precompiled.compiledRules[1].style.lineHeight).toEqual(CssLength(1.38f, CssUnit.NUMBER))

    }
}
