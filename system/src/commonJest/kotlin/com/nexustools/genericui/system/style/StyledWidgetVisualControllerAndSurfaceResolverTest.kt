package com.nexustools.genericui.system.style

import com.nexustools.genericui.component.layout.LayoutBackendTarget
import com.nexustools.genericui.enums.bootstrap.BootstrapBorderWidth
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.BorderRadiusStyle
import com.nexustools.genericui.enums.bootstrap.ShadowElevation
import com.nexustools.genericui.enums.bootstrap.SpacingScale
import com.nexustools.genericui.style.color.BootstrapColorPalette
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssCornerRadii
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.geometry.EdgeInsets
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.mapper.BootstrapStyleSnapshot
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val styledWidgetVisualControllerAndSurfaceResolverSuite: JestSuiteNode = jestSuite("StyledWidgetVisualControllerAndSurfaceResolverTest") {

    it("pseudoStatePrecedenceDisabledOverrideAndAnimatedOpacity") {

        val controller = StyledWidgetVisualController(allowsBootstrapTypeTint = true)
        val baseBg = RgbaColor(20, 30, 40, 255)
        val hoverBg = RgbaColor(40, 60, 80, 255)
        val focusBg = RgbaColor(60, 90, 120, 255)
        val activeBg = RgbaColor(90, 120, 150, 255)
        val disabledBg = RgbaColor(100, 100, 100, 180)

        controller.lastComputedStyle = ComputedStyle(
            backgroundColor = baseBg,
            hoverStyle = ComputedStyle(backgroundColor = hoverBg, borderRadius = CssCornerRadii.px(8f)),
            focusStyle = ComputedStyle(backgroundColor = focusBg),
            activeStyle = ComputedStyle(backgroundColor = activeBg),
            disabledStyle = ComputedStyle(backgroundColor = disabledBg)
        )
        controller.hoverVisuals = StyledVisualSpec(borderWidthPx = 2f)
        controller.focusVisuals = StyledVisualSpec(focusRingColor = RgbaColor(0, 122, 255, 255), focusRingWidthPx = 3f)

        expect(controller.resolveCurrentVisuals(isDarkTheme = true).backgroundColor).toEqual(baseBg)

        controller.hovered = true
        val hoveredSpec = controller.resolveCurrentVisuals(isDarkTheme = true)
        expect(hoveredSpec.backgroundColor).toEqual(hoverBg)
        expect(hoveredSpec.borderRadiusPx).toEqual(8f)
        expect(hoveredSpec.borderWidthPx).toEqual(2f)

        controller.focused = true
        val focusedSpec = controller.resolveCurrentVisuals(isDarkTheme = true)
        expect(focusedSpec.backgroundColor).toEqual(focusBg)
        expect(focusedSpec.focusRingWidthPx).toEqual(3f)

        controller.activePressed = true
        val activeSpec = controller.resolveCurrentVisuals(isDarkTheme = true, animatedOpacity = 0.45f)
        expect(activeSpec.backgroundColor).toEqual(activeBg)
        expect(activeSpec.opacity).toEqual(0.45f)

        controller.enabled = false
        val disabledSpec = controller.resolveCurrentVisuals(isDarkTheme = true, animatedOpacity = 0.6f)
        expect(disabledSpec.backgroundColor).toEqual(disabledBg)
        expect(disabledSpec.opacity).toEqual(0.6f)
        expect(disabledSpec.focusRingColor).toBeNull()

    }


    it("policyBlocksBootstrapTintingForNonButtonWidgetsWhilePreservingExplicitCss") {

        val dangerBg = BootstrapColorPalette.resolveColor(BootstrapType.DANGER, darkMode = false)
        val dangerFg = BootstrapColorPalette.resolveForegroundOn(BootstrapType.DANGER, darkMode = false)
        val dangerSnapshot = BootstrapStyleSnapshot(type = BootstrapType.DANGER)

        val containerController = StyledWidgetVisualController(allowsBootstrapTypeTint = false)
        containerController.bootstrapSnapshot = dangerSnapshot
        containerController.baseVisuals = StyledVisualSpec(backgroundColor = dangerBg, textColor = dangerFg)

        val resolvedContainer = containerController.resolveCurrentVisuals(
            isDarkTheme = false,
            backendTarget = LayoutBackendTarget.IOS
        )
        expect(resolvedContainer.backgroundColor).toBeNull()
        expect(resolvedContainer.textColor).toBeNull()

        val customBg = RgbaColor(12, 34, 56, 255)
        val explicitStyle = ComponentStyle().apply {
            backgroundColor = customBg
        }
        containerController.lastComponentStyle = explicitStyle
        containerController.invalidate()
        val resolvedExplicit = containerController.resolveCurrentVisuals(
            isDarkTheme = false,
            backendTarget = LayoutBackendTarget.IOS
        )
        expect(resolvedExplicit.backgroundColor).toEqual(customBg)

        val buttonController = StyledWidgetVisualController(allowsBootstrapTypeTint = true)
        buttonController.bootstrapSnapshot = dangerSnapshot
        val resolvedButton = buttonController.resolveCurrentVisuals(
            isDarkTheme = false,
            backendTarget = LayoutBackendTarget.IOS
        )
        expect(resolvedButton.backgroundColor).toEqual(dangerBg)
        expect(resolvedButton.textColor).toEqual(dangerFg)

    }


    it("effectiveBackdropAndForegroundFiltersSkipNoneAndMergeLegacyBlur") {

        val controller = StyledWidgetVisualController(allowsBootstrapTypeTint = false)
        val mergedBackdrop = controller.resolveEffectiveBackdropFilter(
            StyledVisualSpec(
                backdropBlurPx = 14f,
                backdropFilter = CssFilter(saturate = 1.6f)
            )
        )
        expect(mergedBackdrop).toBeNotNull(); if (mergedBackdrop == null) throw AssertionError("Expected mergedBackdrop to be non-null")
        expect(mergedBackdrop.blur?.value).toEqual(14f)
        expect(mergedBackdrop.saturate).toEqual(1.6f)

        expect(controller.resolveEffectiveBackdropFilter(
                StyledVisualSpec(backdropBlurPx = 14f, backdropFilter = CssFilter.NONE)
            )).toBeNull()
        expect(controller.resolveEffectiveForegroundFilter(
                StyledVisualSpec(filter = CssFilter.NONE)
            )).toBeNull()
        val fgFilter = controller.resolveEffectiveForegroundFilter(
            StyledVisualSpec(filter = CssFilter.blur(CssLength.px(6f)))
        )
        expect(fgFilter).toBeNotNull(); if (fgFilter == null) throw AssertionError("Expected fgFilter to be non-null")
        expect(fgFilter.blur?.value).toEqual(6f)

    }


    it("semanticSurfaceResolverCoversSemanticWidgetsAndReturnsNullForPlainContainers") {

        val snapshot = BootstrapStyleSnapshot(type = BootstrapType.SUCCESS)
        for (plainTag in listOf("Container", "HStack", "VStack", "FlexBox", "LayeredContainer", "Fragment")) {
            expect(SemanticSurfaceStyleResolver.resolveForTagAndClasses(
                    tagName = plainTag,
                    classTokens = emptySet(),
                    snapshot = snapshot,
                    darkTheme = false
                )).toBeNull()
        }

        val semanticCases = listOf(
            "Card" to emptySet(),
            "Alert" to emptySet(),
            "Banner" to emptySet(),
            "Toast" to emptySet(),
            "ListGroup" to emptySet(),
            "ListGroupItem" to setOf("list-group-item", "active"),
            "Jumbotron" to emptySet(),
            "Well" to emptySet(),
            "span" to setOf("badge", "rounded-pill"),
            "MdiWindow" to setOf("mdi-window", "active"),
            "MdiDesktop" to setOf("mdi-desktop-surface")
        )
        for ((tag, classes) in semanticCases) {
            val spec = SemanticSurfaceStyleResolver.resolveForTagAndClasses(
                tagName = tag,
                classTokens = classes,
                snapshot = snapshot,
                darkTheme = true
            )
            expect(spec).toBeNotNull(); if (spec == null) throw AssertionError("Expected spec to be non-null")
            expect(spec.backgroundColor).toBeNotNull()
            expect(spec.textColor).toBeNotNull()
            expect((spec.borderRadiusPx ?: 0f) >= 0f).toBe(true)
        }

    }


    it("sanitizeBootstrapSnapshotStripsSemanticColorsWhilePreservingShapeAndSpacing") {

        val controller = StyledWidgetVisualController(allowsBootstrapTypeTint = false)
        val snapshot = BootstrapStyleSnapshot(
            type = BootstrapType.DANGER,
            outline = true,
            backgroundType = BootstrapType.PRIMARY,
            textColorType = BootstrapType.SUCCESS,
            borderType = BootstrapType.WARNING,
            borderRadius = BorderRadiusStyle.LARGE,
            borderWidth = BootstrapBorderWidth.BORDER_2,
            paddingAll = SpacingScale.THREE,
            shadow = ShadowElevation.SMALL,
            gap = SpacingScale.TWO
        )

        val sanitized = (controller.sanitizeBootstrapSnapshot(snapshot, LayoutBackendTarget.WINDOWS)).also { expect(it).toBeNotNull() }!!
        expect(sanitized.type).toEqual(BootstrapType.NONE)
        expect(sanitized.outline).toBe(false)
        expect(sanitized.backgroundType).toBeNull()
        expect(sanitized.textColorType).toBeNull()
        expect(sanitized.borderType).toBeNull()
        expect(sanitized.borderRadius).toEqual(BorderRadiusStyle.LARGE)
        expect(sanitized.borderWidth).toEqual(BootstrapBorderWidth.BORDER_2)
        expect(sanitized.paddingAll).toEqual(SpacingScale.THREE)
        expect(sanitized.shadow).toEqual(ShadowElevation.SMALL)
        expect(sanitized.gap).toEqual(SpacingScale.TWO)

        controller.bootstrapSnapshot = snapshot
        val resolved = controller.resolveCurrentVisuals(
            isDarkTheme = false,
            backendTarget = LayoutBackendTarget.WINDOWS
        )
        expect(resolved.backgroundColor).toBeNull()
        expect(resolved.textColor).toBeNull()
        expect(resolved.borderColor).toBeNull()
        expect(resolved.borderRadiusPx).toEqual(8f)
        expect(resolved.borderWidthPx).toEqual(2f)
        expect(resolved.padding).toEqual(EdgeInsets(16, 16, 16, 16))
        expect(resolved.boxShadowBlurPx).toEqual(4f)
        expect(resolved.gapPx).toEqual(8)

        val webSnapshot = (controller.sanitizeBootstrapSnapshot(snapshot, LayoutBackendTarget.WEB)).also { expect(it).toBeNotNull() }!!
        expect(webSnapshot).toEqual(snapshot)
        expect(controller.sanitizeBootstrapSnapshot(null, LayoutBackendTarget.WINDOWS)).toBeNull()

    }
}
