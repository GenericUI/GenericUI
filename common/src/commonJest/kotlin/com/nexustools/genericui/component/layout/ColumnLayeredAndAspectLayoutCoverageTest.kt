package com.nexustools.genericui.component.layout

import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.bootstrap.BootstrapAspectRatio
import com.nexustools.genericui.enums.bootstrap.PositionMode
import com.nexustools.genericui.enums.bootstrap.ResponsiveBreakpoint
import com.nexustools.genericui.enums.bootstrap.SpacingScale
import com.nexustools.genericui.enums.css.CssPosition
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val columnLayeredAndAspectLayoutCoverageSuite: JestSuiteNode = jestSuite("ColumnLayeredAndAspectLayoutCoverageTest") {
    afterEach {
        GenericUI.resetForTests()
    }

    it("coversColumnPropertiesAndColumnLayoutAndColumnContainer") {
        val col = Column(span = 6, sm = 12, md = 6, lg = 4, xl = 3, xxl = 2)
        col.span = 8
        expect(col.span).toEqual(8)
        col.autoWidth = true
        expect(col.autoWidth).toBe(true)
        col.autoWidth = false
        col.sm = 10; expect(col.sm).toEqual(10)
        col.smAuto = true; expect(col.smAuto).toBe(true)
        col.md = 8; expect(col.md).toEqual(8)
        col.mdAuto = true; expect(col.mdAuto).toBe(true)
        col.lg = 6; expect(col.lg).toEqual(6)
        col.lgAuto = true; expect(col.lgAuto).toBe(true)
        col.xl = 4; expect(col.xl).toEqual(4)
        col.xlAuto = true; expect(col.xlAuto).toBe(true)
        col.xxl = 3; expect(col.xxl).toEqual(3)
        col.xxlAuto = true; expect(col.xxlAuto).toBe(true)

        col.offset = 1; expect(col.offset).toEqual(1)
        col.offsetSm = 2; expect(col.offsetSm).toEqual(2)
        col.offsetMd = 3; expect(col.offsetMd).toEqual(3)
        col.offsetLg = 4; expect(col.offsetLg).toEqual(4)
        col.offsetXl = 5; expect(col.offsetXl).toEqual(5)
        col.offsetXxl = 6; expect(col.offsetXxl).toEqual(6)

        col.order = 1; expect(col.order).toEqual(1)
        col.orderSm = 2; expect(col.orderSm).toEqual(2)
        col.orderMd = 3; expect(col.orderMd).toEqual(3)
        col.orderLg = 4; expect(col.orderLg).toEqual(4)
        col.orderXl = 5; expect(col.orderXl).toEqual(5)
        col.orderXxl = 0; expect(col.orderXxl).toEqual(0)

        expect(col.hasClass("offset-1")).toBe(true)
        expect(col.hasClass("order-1")).toBe(true)

        val row = ColumnContainer(
            gutter = SpacingScale.TWO,
            gutterX = SpacingScale.ONE,
            gutterY = SpacingScale.THREE,
            rowCols = 1,
            rowColsSm = 2,
            rowColsMd = 3,
            rowColsLg = 4,
            rowColsXl = 6,
            rowColsXxl = 12
        )
        expect(row.columns.isEmpty()).toBe(true)
        row.gutter = SpacingScale.FOUR
        expect(row.gutter).toEqual(SpacingScale.FOUR)
        row.gutterX = SpacingScale.TWO
        expect(row.gutterX).toEqual(SpacingScale.TWO)
        row.gutterY = SpacingScale.THREE
        expect(row.gutterY).toEqual(SpacingScale.THREE)
        row.rowCols = 2; expect(row.rowCols).toEqual(2)
        row.rowColsSm = 2; expect(row.rowColsSm).toEqual(2)
        row.rowColsMd = 3; expect(row.rowColsMd).toEqual(3)
        row.rowColsLg = 4; expect(row.rowColsLg).toEqual(4)
        row.rowColsXl = 5; expect(row.rowColsXl).toEqual(5)
        row.rowColsXxl = 6; expect(row.rowColsXxl).toEqual(6)

        val c1 = row.addColumn(ColumnSpec(span = 6), content = Label("C1")) { addClass("first-col") }
        val c2 = row.addColumn(span = 6, md = 4, content = Label("C2")) { addClass("second-col") }
        val c3 = row.addColumn(Column(span = 4))
        expect(row.columns.size).toEqual(3)
        expect(row.layout.resolveRowColsForBreakpoint(ResponsiveBreakpoint.MD)).toEqual(3)
        expect(row.layout.resolveRowColsForBreakpoint(ResponsiveBreakpoint.XXL)).toEqual(6)

        row.layout.updateViewport(768, 1024)
        expect(row.activeBreakpoint).toEqual(ResponsiveBreakpoint.MD)
        row.layout.applyWindowConfiguration(WindowConfiguration(widthPx = 1440, heightPx = 900))
        expect(row.activeBreakpoint).toEqual(ResponsiveBreakpoint.XXL)
        row.layout.onResize(600, 800)
        expect(row.activeBreakpoint).toEqual(ResponsiveBreakpoint.SM)

        expect(row.removeColumn(c3)).toBe(true)
        expect(row.removeChild(c2)).toBe(true)
        expect(row.columns.size).toEqual(1)
        row.clearColumns()
        expect(row.columns.isEmpty()).toBe(true)
        row.addColumn(c1)
        row.clearChildren()
        expect(row.columns.isEmpty()).toBe(true)
    }

    it("coversLayeredLayoutAllAlignmentsOffsetsAndParentContexts") {
        // AspectRatioContainer parent forces absolute fill on LayeredLayout host
        val aspectHost = AspectRatioContainer(ratio = BootstrapAspectRatio.RATIO_16X9)
        expect(aspectHost.ratio).toEqual(BootstrapAspectRatio.RATIO_16X9)
        expect(aspectHost.effectiveAspectRatio > 1.7f).toBe(true)
        aspectHost.setAspectRatio(BootstrapAspectRatio.RATIO_4X3)
        expect(aspectHost.ratio).toEqual(BootstrapAspectRatio.RATIO_4X3)
        aspectHost.setAspectRatio(21f, 9f)
        expect(aspectHost.ratio).toEqual(BootstrapAspectRatio.RATIO_21X9)
        aspectHost.setAspectRatio(5f, 4f)
        expect(aspectHost.customAspectRatio).toEqual(1.25f)
        aspectHost.customAspectRatio = 1.5f
        expect(aspectHost.customAspectRatio).toEqual(1.5f)
        val aspectByFloat = AspectRatioContainer(widthRatio = 3f, heightRatio = 2f)
        expect(aspectByFloat.effectiveAspectRatio).toEqual(1.5f)

        val layeredInAspect = LayeredContainer()
        aspectHost.addChild(layeredInAspect)
        layeredInAspect.layout.syncHostStyle()
        expect(layeredInAspect.style.position).toEqual(CssPosition.ABSOLUTE)

        // Standalone LayeredLayout with all alignment & offset modes
        val layered = LayeredLayout()
        layered.host.bootstrap.position = PositionMode.RELATIVE
        layered.host.addClass("gui-layer-item")
        layered.syncHostStyle()
        expect(layered.host.style.position).toEqual(CssPosition.ABSOLUTE)

        val bg = Label("BG")
        layered.addFillLayer(bg, zIndex = 0, passThroughPointerEvents = true)
        expect(bg.hasClass("gui-layer-pass-through")).toBe(true)
        expect(layered.layers.size).toEqual(1)
        expect(layered.layerEntries.size).toEqual(1)
        expect(layered.getLayerConstraint(bg)?.sizingMode).toEqual(LayerSizingMode.FILL)

        // Test every LayerAlignment + leftPercent/topPercent/rightPx/bottomPx + offsets
        for (align in LayerAlignment.entries) {
            val item = Label(align.name)
            layered.addFloatingLayer(
                component = item,
                alignment = align,
                offsetXPx = 8,
                offsetYPx = 6,
                zIndex = 5,
                passThroughPointerEvents = false
            )
        }
        val pctFloat = Label("PctFloat")
        layered.addFloatingLayer(
            component = pctFloat,
            alignment = LayerAlignment.BOTTOM_END,
            offsetXPx = 4,
            offsetYPx = 4,
            leftPercent = 50f,
            topPercent = 50f
        )
        val edgeFloat = Label("EdgeFloat")
        layered.addFloatingLayer(
            component = edgeFloat,
            alignment = LayerAlignment.TOP_START,
            offsetXPx = 2,
            offsetYPx = 2,
            rightPx = 12,
            bottomPx = 14
        )
        // Re-insert existing layer & switch float->fill
        layered.insertLayerAt(edgeFloat, 1, LayerConstraint.fill())
        layered.setLayerConstraint(pctFloat, LayerConstraint.fill(zIndex = 1))
        expect(pctFloat.hasClass("gui-layer-fill")).toBe(true)
        expect(pctFloat.style.transform).toBeNull()

        layered.removeLayer(edgeFloat)
        layered.clearLayers()
        expect(layered.layers.isEmpty()).toBe(true)
    }

    it("coversAdaptiveCardLayoutAndResponsiveBentoGridLayout") {
        val modeEvents = mutableListOf<Boolean>()
        val cardLayout = AdaptiveCardLayout(
            cardTitle = "Sign In",
            cardSubtitle = "Account",
            cardMode = AdaptiveCardMode.CARD_ON_LARGE_SCREENS,
            cardMaxWidthPx = 480,
            cardBreakpointDp = 600f,
            outerPadding = SpacingScale.S4,
            cardPadding = SpacingScale.S3
        )
        cardLayout.onCardModeChanged = { modeEvents.add(it) }
        expect(cardLayout.cardTitle).toEqual("Sign In")
        cardLayout.cardTitle = "Welcome"
        cardLayout.cardSubtitle = null
        expect(cardLayout.cardContainer.getAttribute("data-card-subtitle")).toBeNull()
        cardLayout.cardSubtitle = "Step 1"
        cardLayout.cardMaxWidthPx = 560
        cardLayout.cardBreakpointDp = 700f
        cardLayout.outerPadding = SpacingScale.S2
        cardLayout.cardPadding = SpacingScale.S2
        cardLayout.cardMode = AdaptiveCardMode.CARD_ON_SMALL_SCREENS
        cardLayout.cardMode = AdaptiveCardMode.CARD_ON_LARGE_SCREENS

        val field1 = Label("Username")
        val field2 = Label("Password")
        cardLayout.addContent(field1).addContent(field2)
        expect(cardLayout.contentItems.size).toEqual(2)

        cardLayout.updateViewport(viewportWidthPx = 400, viewportHeightPx = 800, densityScale = 1f)
        expect(cardLayout.isViewportKnown).toBe(true)
        expect(cardLayout.isCardActive).toBe(false)
        expect(cardLayout.inlineContentStack.isVisible).toBe(true)

        cardLayout.applyWindowConfiguration(WindowConfiguration(widthPx = 1280, heightPx = 800))
        expect(cardLayout.isCardActive).toBe(true)
        expect(cardLayout.cardContainer.isVisible).toBe(true)

        expect(cardLayout.removeContent(field2)).toBe(true)
        cardLayout.clearContent()
        expect(cardLayout.contentItems.isEmpty()).toBe(true)

        // ResponsiveBentoGridLayout
        val bento = ResponsiveBentoGridLayout(
            host = Container("genericui:responsivebentogridlayout", "gui-responsive-bento-grid"),
            breakpointSpec = HybridBreakpointSpec.DEFAULT,
            gapPx = 16
        )
        val bentoAlt = ResponsiveBentoGridLayout(gapPx = 12)
        expect(bentoAlt.gapPx).toEqual(12)

        bento.addCard(
            id = "cpu",
            title = "CPU",
            colXs = 12,
            colMd = 6,
            colLg = 4,
            colXl = 3,
            minHeightPx = 140,
            component = Label("CPU Graph")
        )
        // Replacing existing card id
        bento.addCard(
            BentoGridItemSpec(id = "cpu", title = "CPU Updated", colMd = 6, colLg = 4, colXl = 3),
            Label("CPU Graph 2")
        )
        bento.addCard(id = "mem", title = "Memory", component = Label("Mem Graph"))
        expect(bento.cardCount).toEqual(2)
        expect(bento.cardIds).toEqual(listOf("cpu", "mem"))
        expect(bento.getCardSpec("cpu")?.title).toEqual("CPU Updated")
        expect(bento.getCardComponent("mem")).toBeNotNull()

        bento.onResize(1280, 800)
        expect(bento.isSingleColumnFeed).toBe(false)
        expect(bento.activeColumnsForItem("cpu")).toEqual(3)

        bento.onConfigurationChanged(WindowConfiguration(widthPx = 420, heightPx = 760, smallestScreenWidthDp = 420))
        expect(bento.isSingleColumnFeed).toBe(true)
        expect(bento.activeColumnsForItem("cpu")).toEqual(12)

        expect(bento.removeCard("mem")).toBe(true)
        expect(bento.removeCard("missing")).toBe(false)
        expect(bento.activeColumnsForItem("missing")).toEqual(0)
    }
}
