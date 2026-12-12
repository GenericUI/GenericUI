package com.nexustools.genericui.style

import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.enums.bootstrap.AlignSelf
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
import com.nexustools.genericui.enums.bootstrap.BootstrapSize
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.BootstrapUserSelect
import com.nexustools.genericui.enums.bootstrap.BootstrapVisibility
import com.nexustools.genericui.enums.bootstrap.BootstrapWidth
import com.nexustools.genericui.enums.bootstrap.BorderRadiusStyle
import com.nexustools.genericui.enums.bootstrap.DisplayMode
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.bootstrap.JustifyContent
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.enums.bootstrap.PositionMode
import com.nexustools.genericui.enums.bootstrap.ShadowElevation
import com.nexustools.genericui.enums.bootstrap.SpacingScale
import com.nexustools.genericui.enums.bootstrap.TextAlignment
import com.nexustools.genericui.enums.bootstrap.TextOverflow
import com.nexustools.genericui.enums.bootstrap.TextTransform
import com.nexustools.genericui.enums.css.CssAnimationDirection
import com.nexustools.genericui.enums.css.CssAnimationFillMode
import com.nexustools.genericui.enums.css.CssAnimationPlayState
import com.nexustools.genericui.enums.css.CssUnit
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssAnimationSpec
import com.nexustools.genericui.style.css.CssIterationCount
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssResolveContext
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.css.CssTransformOp
import com.nexustools.genericui.style.css.ch
import com.nexustools.genericui.style.css.ex
import com.nexustools.genericui.style.css.ms
import com.nexustools.genericui.style.css.pt
import com.nexustools.genericui.style.css.px
import com.nexustools.genericui.style.css.s
import com.nexustools.genericui.style.css.vh
import com.nexustools.genericui.style.css.vmax
import com.nexustools.genericui.style.css.vmin
import com.nexustools.genericui.style.mapper.BootstrapClassMapper
import com.nexustools.genericui.style.mapper.BootstrapStyleSnapshot
import com.nexustools.genericui.style.transition.ContainerAnimationFrameState
import com.nexustools.genericui.style.transition.ContainerRenderCache
import com.nexustools.genericui.style.transition.CssTimingFunction
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlin.math.PI
import kotlin.math.abs

@JestSuite
val cssMapperAnimationCacheLengthSuite: JestSuiteNode = jestSuite("CssMapperAnimationCacheLengthTest") {

    it("roundTripsBootstrapClassMapperAcrossAllEnumsBadgesOutlinesAndSpacing") {
        val full = BootstrapStyleSnapshot(
            componentPrefix = "btn",
            type = BootstrapType.DANGER,
            outline = true,
            size = BootstrapSize.LARGE,
            width = BootstrapWidth.W_50,
            height = BootstrapHeight.H_AUTO,
            backgroundType = BootstrapType.DARK,
            textColorType = BootstrapType.LIGHT,
            borderType = BootstrapType.WARNING,
            borderWidth = BootstrapBorderWidth.BORDER_3,
            textAlignment = TextAlignment.CENTER,
            fontWeight = FontWeight.BOLD,
            fontSize = BootstrapFontSize.FS_3,
            lineHeight = BootstrapLineHeight.LH_SM,
            textTransform = TextTransform.UPPERCASE,
            textOverflow = TextOverflow.ELLIPSIS,
            borderRadius = BorderRadiusStyle.PILL,
            shadow = ShadowElevation.SM,
            opacity = BootstrapOpacity.OPACITY_50,
            display = DisplayMode.INLINE_FLEX,
            flexDirection = FlexDirection.ROW_REVERSE,
            flexWrap = FlexWrap.WRAP,
            justifyContent = JustifyContent.BETWEEN,
            alignItems = AlignItems.END,
            alignSelf = AlignSelf.START,
            flexGrow = BootstrapFlexGrow.GROW_1,
            flexShrink = BootstrapFlexShrink.SHRINK_0,
            flexFill = true,
            gap = SpacingScale.S2,
            rowGap = SpacingScale.S1,
            columnGap = SpacingScale.S3,
            overflow = OverflowBehavior.AUTO,
            position = PositionMode.RELATIVE,
            floatSide = BootstrapFloat.END,
            userSelect = BootstrapUserSelect.ALL,
            pointerEvents = BootstrapPointerEvents.NONE,
            objectFit = BootstrapObjectFit.CONTAIN,
            aspectRatio = BootstrapAspectRatio.RATIO_4X3,
            visibility = BootstrapVisibility.VISIBLE,
            marginAll = SpacingScale.S1,
            marginTop = SpacingScale.S2,
            marginBottom = SpacingScale.S3,
            marginStart = SpacingScale.S4,
            marginEnd = SpacingScale.S5,
            marginX = SpacingScale.AUTO,
            marginY = SpacingScale.S0,
            paddingAll = SpacingScale.S1,
            paddingTop = SpacingScale.S2,
            paddingBottom = SpacingScale.S3,
            paddingStart = SpacingScale.S4,
            paddingEnd = SpacingScale.S5,
            paddingX = SpacingScale.S2,
            paddingY = SpacingScale.S1,
            customClasses = setOf("my-custom")
        )

        val classStr = BootstrapClassMapper.toClassString(full)
        expect(classStr.contains("btn-outline-danger")).toBe(true)
        expect(classStr.contains("btn-lg")).toBe(true)
        expect(classStr.contains("flex-fill")).toBe(true)
        expect(classStr.contains("my-custom")).toBe(true)

        val parsed = BootstrapClassMapper.fromClassString(classStr, componentPrefix = "btn")
        expect(parsed).toEqual(full)

        // Badge prefix emits text-bg-*, bg-*, badge-*
        val badgeTokens = BootstrapClassMapper.toEnumClassSet(
            BootstrapStyleSnapshot(componentPrefix = "badge rounded-pill", type = BootstrapType.SUCCESS)
        )
        expect(badgeTokens.contains("badge")).toBe(true)
        expect(badgeTokens.contains("rounded-pill")).toBe(true)
        expect(badgeTokens.contains("text-bg-success")).toBe(true)
        expect(badgeTokens.contains("bg-success")).toBe(true)
        expect(badgeTokens.contains("badge-success")).toBe(true)

        // Legacy text-left, m-zero, p-zero, standalone border without borderType, and bare prefix
        val legacy = BootstrapClassMapper.fromClassString("btn border text-left m-zero p-zero unknown-cls", componentPrefix = "btn")
        expect(legacy.textAlignment).toEqual(TextAlignment.START)
        expect(legacy.marginAll).toEqual(SpacingScale.S0)
        expect(legacy.paddingAll).toEqual(SpacingScale.S0)
        expect(legacy.customClasses.contains("btn")).toBe(true)
        expect(legacy.customClasses.contains("border")).toBe(true)
        expect(legacy.customClasses.contains("text-left")).toBe(true)
        expect(legacy.customClasses.contains("m-zero")).toBe(true)
        expect(legacy.customClasses.contains("p-zero")).toBe(true)
        expect(legacy.customClasses.contains("unknown-cls")).toBe(true)

        // Standalone "border" is stripped from customClasses when borderType or borderWidth is present
        val withBorderType = BootstrapClassMapper.fromClassString("border border-primary", componentPrefix = "")
        expect(withBorderType.borderType).toEqual(BootstrapType.PRIMARY)
        expect(withBorderType.customClasses.contains("border")).toBe(false)
    }

    it("parsesAndResolvesCssAnimationSpecsAndCycledLonghands") {
        expect(CssAnimationSpec.parseList(null).isEmpty()).toBe(true)
        expect(CssAnimationSpec.parseList("none").isEmpty()).toBe(true)
        expect(CssAnimationSpec.parseList("none 1s").isEmpty()).toBe(true)

        val specs = CssAnimationSpec.parseList(
            "fadeIn 300ms ease-in 50ms 3 alternate forwards paused !important, spin 2s cubic-bezier(0.1, 0.7, 1.0, 0.1) infinite"
        )
        expect(specs.size).toEqual(2)
        expect(specs[0].name).toEqual("fadeIn")
        expect(specs[0].durationMs).toEqual(300f)
        expect(specs[0].delayMs).toEqual(50f)
        expect(specs[0].iterationCount).toEqual(CssIterationCount.Finite(3f))
        expect(specs[0].direction).toEqual(CssAnimationDirection.ALTERNATE)
        expect(specs[0].fillMode).toEqual(CssAnimationFillMode.FORWARDS)
        expect(specs[0].isPaused).toBe(true)
        expect(specs[0].isInfinite).toBe(false)

        expect(specs[1].name).toEqual("spin")
        expect(specs[1].durationMs).toEqual(2000f)
        expect(specs[1].isInfinite).toBe(true)
        expect(specs[1].isPaused).toBe(false)

        // Negative duration clamps to 0f
        expect(CssAnimationSpec(name = "neg", duration = (-100).ms).durationMs).toEqual(0f)

        // resolveEffectiveSpecs cycles mismatched longhand lists and filters "none"
        val resolved = CssAnimationSpec.resolveEffectiveSpecs(
            animationNames = listOf("a", "none", "b", "c"),
            animationDurations = listOf(100.ms, 200.ms),
            animationTimingFunctions = listOf(CssTimingFunction.LINEAR),
            animationDelays = listOf(10.ms),
            animationIterationCounts = listOf(CssIterationCount.Infinite),
            animationDirections = listOf(CssAnimationDirection.REVERSE, CssAnimationDirection.NORMAL),
            animationFillModes = listOf(CssAnimationFillMode.BACKWARDS),
            animationPlayStates = listOf(CssAnimationPlayState.RUNNING, CssAnimationPlayState.PAUSED)
        )
        expect(resolved.size).toEqual(3)
        expect(resolved[0].name).toEqual("a")
        expect(resolved[0].durationMs).toEqual(100f)
        expect(resolved[1].name).toEqual("b")
        expect(resolved[1].durationMs).toEqual(200f)
        expect(resolved[1].isPaused).toBe(true)
        expect(resolved[2].name).toEqual("c")
        expect(resolved[2].durationMs).toEqual(100f) // cycled back to index 0
        expect(CssAnimationSpec.resolveEffectiveSpecs().isEmpty()).toBe(true)
    }

    it("cachesAndCompositesContainerRenderBuffersAcrossFrames") {
        val cache = ContainerRenderCache()
        expect(cache.cachedBuffer).toBeNull()
        expect(cache.isDirty).toBe(true)
        expect(cache.renderPassCount).toEqual(0)
        expect(cache.compositePassCount).toEqual(0)

        val container = Container().apply {
            style.width = 40.px
            style.height = 30.px
            style.backgroundColor = RgbaColor(20, 40, 60, 255)
        }
        val visibleChild = StyledComponent().apply {
            style.backgroundColor = RgbaColor(255, 0, 0, 255)
        }
        val hiddenChild = StyledComponent().apply {
            isVisible = false
            style.backgroundColor = RgbaColor(0, 255, 0, 255)
        }
        container.addChild(visibleChild)
        container.addChild(hiddenChild)

        val buf1 = cache.ensurePrerenderedBuffer(container)
        expect(buf1.width).toEqual(40)
        expect(buf1.height).toEqual(30)
        expect(cache.isDirty).toBe(false)
        expect(cache.renderPassCount).toEqual(1)
        expect(buf1.getPixel(0, 0)).toEqual(RgbaColor(255, 0, 0, 255))

        // Clean cache hit must NOT increment renderPassCount
        val buf2 = cache.ensurePrerenderedBuffer(container)
        expect(buf2 === buf1).toBe(true)
        expect(cache.renderPassCount).toEqual(1)

        // Compositing animates without re-rendering interior
        val frame1 = cache.compositeAnimatedFrame(
            container,
            ContainerAnimationFrameState(
                opacity = 0.5f,
                transform = CssTransform.of(CssTransformOp.Scale(0.5f, 0.5f))
            )
        )
        expect(cache.renderPassCount).toEqual(1)
        expect(cache.compositePassCount).toEqual(1)
        expect(frame1.width).toEqual(40)
        expect(frame1.height).toEqual(30)
        expect(frame1.getPixel(0, 0).a < 140).toBe(true)

        // Reuse lastCompositedBuffer when dimensions match
        val frame2 = cache.compositeAnimatedFrame(container, ContainerAnimationFrameState(opacity = 1.0f))
        expect(frame2 === frame1).toBe(true)
        expect(cache.compositePassCount).toEqual(2)

        // Zero opacity returns cleared transparent buffer
        val zeroAlpha = cache.compositeAnimatedFrame(container, ContainerAnimationFrameState(opacity = 0f))
        expect(zeroAlpha.getPixel(0, 0).a).toEqual(0)

        // Marking dirty triggers re-render on next frame
        cache.markDirty()
        expect(cache.isDirty).toBe(true)
        cache.compositeAnimatedFrame(container, ContainerAnimationFrameState(widthPx = 60f, heightPx = 50f))
        expect(cache.renderPassCount).toEqual(2)
        expect(cache.lastCompositedBuffer?.width).toEqual(60)
        expect(cache.lastCompositedBuffer?.height).toEqual(50)

        // Bounded default dimensions when style width/height unset
        val autoSized = Container()
        val autoBuf = cache.ensurePrerenderedBuffer(autoSized)
        expect(autoBuf.width).toEqual(128)
        expect(autoBuf.height).toEqual(128)

        cache.clear()
        expect(cache.cachedBuffer).toBeNull()
        expect(cache.lastCompositedBuffer).toBeNull()
        expect(cache.isDirty).toBe(true)
    }

    it("resolvesAllCssLengthUnitsAnglesDurationsOperatorsAndEdgeCases") {
        val ctx = CssResolveContext(
            referenceBasisPx = 200f,
            rootFontSizePx = 16f,
            parentFontSizePx = 20f,
            viewportWidthPx = 1000f,
            viewportHeightPx = 500f,
            densityScale = 2f,
            fontScale = 1.25f,
            chAdvancePx = 8f,
            exHeightPx = 10f
        )

        // Keywords & flags
        expect(CssLength.AUTO.isAuto).toBe(true)
        expect(CssLength.NONE.isNone).toBe(true)
        expect(CssLength.NORMAL.isNormal).toBe(true)
        expect(CssLength.PERCENT_50.isPercentage).toBe(true)
        expect(CssLength.MIN_CONTENT.isKeyword).toBe(true)
        expect(CssLength.ZERO.isZero).toBe(true)
        expect(CssLength.AUTO.isZero).toBe(false)
        expect(CssLength.AUTO.resolvePx(ctx)).toBeNull()
        expect(CssLength.PERCENT_50.resolvePx(CssResolveContext(referenceBasisPx = null))).toBeNull()

        // Physical & viewport units
        expect(abs(72.pt.resolvePx(ctx)!! - 192f) < 0.01f).toBe(true)
        expect(CssLength.inch(1).resolvePx(ctx)).toEqual(192f)
        expect(abs(CssLength.cm(2.54).resolvePx(ctx)!! - 192f) < 0.05f).toBe(true)
        expect(abs(CssLength.mm(25.4).resolvePx(ctx)!! - 192f) < 0.05f).toBe(true)
        expect(CssLength.pc(1).resolvePx(ctx)).toEqual(32f)
        expect(abs(CssLength.q(101.6).resolvePx(ctx)!! - 192f) < 0.05f).toBe(true)
        expect(CssLength.svw(10).resolvePx(ctx)).toEqual(100f)
        expect(CssLength.dvw(10).resolvePx(ctx)).toEqual(100f)
        expect(CssLength.lvw(10).resolvePx(ctx)).toEqual(100f)
        expect(10.vh.resolvePx(ctx)).toEqual(50f)
        expect(CssLength.svh(10).resolvePx(ctx)).toEqual(50f)
        expect(CssLength.dvh(10).resolvePx(ctx)).toEqual(50f)
        expect(CssLength.lvh(10).resolvePx(ctx)).toEqual(50f)
        expect(10.vmin.resolvePx(ctx)).toEqual(50f)
        expect(10.vmax.resolvePx(ctx)).toEqual(100f)
        expect(3.ch.resolvePx(ctx)).toEqual(24f)
        expect(2.ex.resolvePx(ctx)).toEqual(20f)
        expect(CssLength.number(12).resolvePx(ctx)).toEqual(12f)

        // Line-height resolution
        expect(CssLength.parseLineHeight("1.5")?.resolveLineHeightPx(ctx)).toEqual(30f)
        expect(CssLength.parseLineHeight("150%")?.resolveLineHeightPx(CssResolveContext(parentFontSizePx = 20f))).toEqual(30f)
        expect(CssLength.parseLineHeight("normal")).toEqual(CssLength.NORMAL)
        expect(CssLength.parseLineHeight(null)).toBeNull()

        // Angles & radians
        expect(CssLength.parseAngle("100grad !important")?.resolveDegrees()).toEqual(90f)
        expect(CssLength.parseAngle("0")?.resolveDegrees()).toEqual(0f)
        expect(CssLength.parseAngle("10")).toBeNull()
        expect(CssLength.parseAngle("calc(90deg + 0.25turn)")?.resolveDegrees()).toEqual(180f)
        expect(abs(CssLength.grad(90).resolveRadians()!! - (81f * PI.toFloat() / 180f)) < 0.001f).toBe(true)
        expect(CssLength.number(0).resolveDegrees()).toEqual(0f)
        expect(CssLength.number(5).resolveDegrees()).toBeNull()

        // Durations
        expect(CssLength.parseTime("1.5s !important")?.resolveMillis()).toEqual(1500f)
        expect(CssLength.parseTime("0")?.resolveMillis()).toEqual(0f)
        expect(CssLength.parseTime("5")).toBeNull()
        expect(CssLength.number(0).resolveMillis()).toEqual(0f)
        expect(CssLength.number(5).resolveMillis()).toBeNull()

        // Operators and calc failure modes
        val negated = -(10.px + 5.px)
        expect(negated.resolvePx(ctx)).toEqual(-15f)
        expect((-10.px).resolvePx(ctx)).toEqual(-10f)
        expect(((20.px * 2.px) / 4f).resolvePx(ctx)).toEqual(10f)
        expect((20.px / 5.px).resolvePx(ctx)).toEqual(4f)
        expect(CssLength.min(10.px, 25.px).resolvePx(ctx)).toEqual(10f)
        expect(CssLength.max(10.px, 25.px).resolvePx(ctx)).toEqual(25f)
        expect(CssLength.clamp(5.px, 15.px, 20.px).resolvePx(ctx)).toEqual(15f)

        // Division by zero & malformed input
        expect(CssLength.parse("calc(10px / 0)")?.resolvePx(ctx)).toBeNull()
        expect(CssLength.parse(null)).toBeNull()
        expect(CssLength.parse("   ")).toBeNull()
        expect(CssLength.parse("not-a-length")).toBeNull()
        expect(CssLength.parse("NaNpx")).toBeNull()
        expect(CssLength.parse("Infinitypx")).toBeNull()
        expect(CssLength.parse("fit-content")).toEqual(CssLength.FIT_CONTENT)
        expect(CssLength.parse("min-content")).toEqual(CssLength.MIN_CONTENT)
        expect(CssLength.parse("max-content")).toEqual(CssLength.MAX_CONTENT)
        expect(CssLength.parse("42")).toEqual(CssLength(42f, CssUnit.PX))
    }
}
