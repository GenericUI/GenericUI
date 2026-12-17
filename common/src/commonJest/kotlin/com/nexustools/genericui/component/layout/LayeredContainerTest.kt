package com.nexustools.genericui.component.layout

import com.nexustools.genericui.component.fragment.helper.LayeredFragment
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.lazy.LazyGrid
import com.nexustools.genericui.component.lazy.TreeNode
import com.nexustools.genericui.component.lazy.TreeView
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.enums.css.CssUnit
import com.nexustools.genericui.geometry.EdgeInsets
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssEdgeLengths
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.policy.AestheticStylePolicy
import com.nexustools.genericui.style.sass.SassKotlinPrecompiler
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val layeredContainerSuite: JestSuiteNode = jestSuite("LayeredContainerTest") {

    it("testLayeredContainerOrderingAndConstraints") {

        val container = LayeredContainer()
        expect(container.htmlTag).toEqual("genericui:layered-container")
        expect(container.getClasses().contains("gui-layered-container")).toBe(true)
        expect(container.style.position).toBeNull()
        val coreSheet = com.nexustools.genericui.res.Resources.coreDefaultStyleSheet()
        val layeredSheet = if (coreSheet.rules.isNotEmpty()) {
            coreSheet
        } else {
            SassKotlinPrecompiler.precompile(
                scssSource = ".gui-layered-container { position: relative; }",
                name = "genericui_test_layered",
                resourcePath = "gui/styles/genericui.css"
            ).styleSheet
        }
        container.applyStyleSheet(layeredSheet)
        expect(container.resolveEffectiveStyle().position).toEqual(com.nexustools.genericui.enums.css.CssPosition.RELATIVE)

        val videoSurface = Box()
        val subtitleOverlay = Box()
        val hudControls = Box()

        container.addLayer(hudControls, LayerConstraint.fill(zIndex = 20, passThroughPointerEvents = true))
        container.addLayer(videoSurface, LayerConstraint.fill(zIndex = 1))
        container.addLayer(
            subtitleOverlay,
            LayerConstraint.float(
                alignment = LayerAlignment.BOTTOM_CENTER,
                zIndex = 10,
                bottomPx = 48,
                leftPercent = 50.0f,
                passThroughPointerEvents = true
            )
        )

        expect(container.layers.size).toEqual(3)
        expect(container.layers).toEqual(listOf(hudControls, videoSurface, subtitleOverlay))

        val subtitleConstraint = container.getLayerConstraint(subtitleOverlay)
        expect(subtitleConstraint).toBeNotNull(); if (subtitleConstraint == null) throw AssertionError("Expected subtitleConstraint to be non-null")
        expect(subtitleConstraint.sizingMode).toEqual(LayerSizingMode.FLOAT)
        expect(subtitleConstraint.alignment).toEqual(LayerAlignment.BOTTOM_CENTER)
        expect(subtitleConstraint.zIndex).toEqual(10)
        expect(subtitleConstraint.bottomPx).toEqual(48)
        expect(subtitleConstraint.leftPercent).toEqual(50.0f)
        expect(subtitleConstraint.passThroughPointerEvents).toBe(true)
        expect(subtitleOverlay.getClasses().contains("gui-layer-float")).toBe(true)
        expect(subtitleOverlay.getClasses().contains("gui-layer-pass-through")).toBe(true)
        expect(subtitleOverlay.style.pointerEvents).toEqual(com.nexustools.genericui.enums.css.CssPointerEvents.NONE)
        expect(subtitleOverlay.style.bottom).toEqual(CssLength.px(48))
        expect(subtitleOverlay.style.left).toEqual(CssLength.PERCENT_50)

        expect(videoSurface.getClasses().contains("gui-layer-fill")).toBe(true)
        expect(videoSurface.style.width).toEqual(CssLength.PERCENT_100)
        expect(videoSurface.style.height).toEqual(CssLength.PERCENT_100)
        expect(videoSurface.style.pointerEvents).toBeNull()

        container.setLayerConstraint(videoSurface, LayerConstraint.fill(zIndex = 21))
        expect(container.getLayerConstraint(videoSurface)?.zIndex).toEqual(21)

        container.removeLayer(subtitleOverlay)
        expect(container.getLayerConstraint(subtitleOverlay)).toBeNull()
        expect(container.layers.size).toEqual(2)

        container.clearLayers()
        expect(container.layers.size).toEqual(0)

        val cssOverlaySheet = com.nexustools.genericui.style.css.CssStyleSheet.parse(
            ".queue-overlay.hidden { pointer-events: none; }"
        )
        val queueOverlay = Box().apply {
            addClass("queue-overlay")
            addClass("hidden")
        }
        container.addLayer(queueOverlay, LayerConstraint.fill(zIndex = 5, passThroughPointerEvents = false))
        queueOverlay.applyStyleSheet(cssOverlaySheet)
        expect(queueOverlay.style.pointerEvents).toBeNull()
        expect(queueOverlay.resolveEffectiveStyle().pointerEventsEnabled).toBe(false)

        container.setLayerConstraint(queueOverlay, LayerConstraint.fill(zIndex = 5, passThroughPointerEvents = true))
        expect(queueOverlay.style.pointerEvents).toEqual(com.nexustools.genericui.enums.css.CssPointerEvents.NONE)
        container.setLayerConstraint(queueOverlay, LayerConstraint.fill(zIndex = 5, passThroughPointerEvents = false))
        expect(queueOverlay.style.pointerEvents).toBeNull()
        expect(queueOverlay.resolveEffectiveStyle().pointerEventsEnabled).toBe(false)
        container.clearLayers()

    }


    it("testLayeredFragmentDelegatesToLayeredLayout") {

        val fragment = object : LayeredFragment() {}
        val background = Text("Background")
        val badge = Text("Floating Badge")

        fragment.addLayer(background, LayerConstraint.fill(zIndex = 0))
        fragment.addLayer(
            badge,
            LayerConstraint.float(
                alignment = LayerAlignment.TOP_END,
                zIndex = 5,
                offsetYPx = 12,
                rightPx = 16
            )
        )

        expect(fragment.layers.size).toEqual(2)
        expect(fragment.layers).toEqual(listOf(background, badge))
        expect(fragment.getLayerConstraint(badge)?.alignment).toEqual(LayerAlignment.TOP_END)
        expect(badge.style.top).toEqual(CssLength.px(12))
        expect(badge.style.right).toEqual(CssLength.px(16))

    }


    it("testBlurredStyledContainerCaptionLayer") {

        val label = Text("Hello blurred caption")
        val captionBanner = StyledContainer().apply {
            style.update {
                backgroundColor = RgbaColor(0, 0, 0, 148)
                backdropFilter = com.nexustools.genericui.style.css.CssFilter.blur(CssLength.px(12f))
                borderRadius = com.nexustools.genericui.style.css.CssCornerRadii.px(8f)
            }
            addChild(label)
        }
        expect(AestheticStylePolicy.isStyledContainerOnly(captionBanner)).toBe(true)
        for (target in LayoutBackendTarget.entries) {
            expect(AestheticStylePolicy.supportsBackdropFilterBlur(captionBanner, target)).toBe(true)
        }
        val spec = captionBanner.resolveVisualSpec()
        expect(spec.backdropBlurPx).toEqual(12f)
        expect(spec.backgroundColor?.a).toEqual(148)
        expect(label.text).toEqual("Hello blurred caption")

    }


    it("testSpacerFillAndFixedAttributes") {

        val fillSpacer = Spacer.fill(1.5f)
        expect(fillSpacer.isFill).toBe(true)
        expect(fillSpacer.getAttribute("spacerWidthPx")).toEqual("0")
        expect(fillSpacer.getAttribute("spacerHeightPx")).toEqual("0")
        expect(fillSpacer.getAttribute("spacerWeight")).toEqual("1.5")
        expect(fillSpacer.getAttribute("spacerFill")).toEqual("true")

        val fixedHorizontal = Spacer.horizontal(8)
        expect(fixedHorizontal.isFill).toBe(false)
        expect(fixedHorizontal.getAttribute("spacerWidthPx")).toEqual("8")
        expect(fixedHorizontal.getAttribute("spacerHeightPx")).toEqual("0")
        expect(fixedHorizontal.getAttribute("spacerWeight")?.toFloatOrNull()).toEqual(0f)
        expect(fixedHorizontal.getAttribute("spacerFill")).toEqual("false")

        val fixedVertical = Spacer.vertical(12)
        expect(fixedVertical.isFill).toBe(false)
        expect(fixedVertical.getAttribute("spacerWidthPx")).toEqual("0")
        expect(fixedVertical.getAttribute("spacerHeightPx")).toEqual("12")
        expect(fixedVertical.getAttribute("spacerFill")).toEqual("false")

    }


    it("testStyledVisualSpecBoxModelResolution") {

        val compStyle = ComponentStyle().apply {
            backgroundColor = RgbaColor(0, 0, 0, 0.52f)
            borderColor = RgbaColor(255, 255, 255, 0.3f)
            borderWidth = CssEdgeLengths.px(1)
            padding = CssEdgeLengths.px(4, 14)
            width = CssLength(40f, CssUnit.PX)
            height = CssLength(40f, CssUnit.PX)
            minWidth = CssLength(32f, CssUnit.PX)
            minHeight = CssLength(32f, CssUnit.PX)
            gap = CssLength(8f, CssUnit.PX)
        }
        val computed = ComputedStyle(
            paddingTop = CssLength.px(6f),
            width = CssLength.px(64f),
            height = CssLength.px(64f),
            gap = CssLength.px(12f)
        )

        val spec = StyledVisualSpec.fromComponentAndComputed(compStyle, computed)
        expect(spec.padding).toEqual(EdgeInsets(top = 4, right = 14, bottom = 4, left = 14))
        expect(spec.widthPx).toEqual(40)
        expect(spec.heightPx).toEqual(40)
        expect(spec.minWidthPx).toEqual(32)
        expect(spec.minHeightPx).toEqual(32)
        expect(spec.gapPx).toEqual(8)

        val fromComputedOnly = StyledVisualSpec.fromComputedStyle(computed)
        expect(fromComputedOnly).toBeNotNull(); if (fromComputedOnly == null) throw AssertionError("Expected fromComputedOnly to be non-null")
        expect(fromComputedOnly.padding).toEqual(EdgeInsets(top = 6, right = 0, bottom = 0, left = 0))
        expect(fromComputedOnly.widthPx).toEqual(64)
        expect(fromComputedOnly.heightPx).toEqual(64)
        expect(fromComputedOnly.gapPx).toEqual(12)

    }


    it("testLazyGridAndTreeViewViewportVirtualization") {

        val grid = LazyGrid(columns = 3, estimatedRowHeightPx = 100f, overscanRows = 1)
        grid.setItems(count = 60, onLoadItem = { idx -> Text("Cell $idx") })

        val initialWindow = grid.activeViewportWindow
        expect(initialWindow.firstActiveIndex).toEqual(0)
        expect(initialWindow.lastActiveIndex < 59).toBe(true)

        val scrolledWindow = grid.onViewportChanged(scrollOffsetPx = 500f, viewportHeightPx = 300f)
        expect(grid.activeViewportWindow === scrolledWindow).toBe(true)
        expect(scrolledWindow.firstActiveIndex >= 12).toBe(true)
        expect(grid.loadedItemIndices.contains(scrolledWindow.firstActiveIndex)).toBe(true)
        expect(grid.loadedItemIndices.contains(0)).toBe(false)

        val tree = TreeView<String>(estimatedRowHeightPx = 30f, overscanRows = 1)
        val roots = (0 until 40).map { idx -> TreeNode(id = "node-$idx", label = "Node $idx", data = "data-$idx") }
        tree.setRootNodes(roots)
        val treeScrolled = tree.onViewportChanged(scrollOffsetPx = 300f, viewportHeightPx = 120f)
        expect(tree.activeViewportWindow === treeScrolled).toBe(true)
        expect(treeScrolled.firstActiveIndex >= 9).toBe(true)
        expect(tree.loadedRowIndices.contains(0)).toBe(false)
        expect(tree.loadedRowIndices.contains(10)).toBe(true)

    }
}
