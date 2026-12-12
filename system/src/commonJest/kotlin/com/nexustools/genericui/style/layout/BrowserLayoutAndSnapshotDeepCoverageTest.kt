package com.nexustools.genericui.style.layout

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.layout.LayerAlignment
import com.nexustools.genericui.component.layout.LayeredContainer
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.lazy.LazyList
import com.nexustools.genericui.component.navigation.BottomNavigationBar
import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.component.tabs.Tab
import com.nexustools.genericui.component.tabs.TabContainer
import com.nexustools.genericui.component.typography.Badge
import com.nexustools.genericui.component.typography.Heading
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.enums.bootstrap.AlignSelf
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.bootstrap.JustifyContent
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.enums.css.CssDisplay
import com.nexustools.genericui.enums.css.CssPosition
import com.nexustools.genericui.enums.css.CssUnit
import com.nexustools.genericui.enums.css.CssVisibility
import com.nexustools.genericui.geometry.EdgeInsets
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.style.css.CssCustomPropertyValue
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.css.CssTransformOp
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlin.math.abs

private class MockLayoutNode(
    val tag: String,
    val style: LayoutStyleSnapshot,
    val intrinsicSize: Size = Size(40, 20),
    val children: MutableList<MockLayoutNode> = mutableListOf(),
    val autoHeightForWidth: ((Int) -> Int)? = null
)

private class MockNodeAdapter : LayoutNodeAdapter<MockLayoutNode> {
    override fun tagNameOf(node: MockLayoutNode): String = node.tag
    override fun childrenOf(node: MockLayoutNode): List<MockLayoutNode> = node.children
    override fun layoutStyleOf(
        node: MockLayoutNode,
        viewportWidthPx: Int,
        viewportHeightPx: Int
    ): LayoutStyleSnapshot = node.style
}

private class MockIntrinsicMeasurer : IntrinsicSizeMeasurer<MockLayoutNode> {
    override fun measureIntrinsicSize(
        node: MockLayoutNode,
        availableWidthPx: Int,
        availableHeightPx: Int
    ): Size {
        val h = node.autoHeightForWidth?.invoke(availableWidthPx) ?: node.intrinsicSize.height
        return Size(node.intrinsicSize.width, h)
    }
}

@JestSuite
val browserLayoutAndSnapshotDeepCoverageSuite: JestSuiteNode = jestSuite("BrowserLayoutAndSnapshotDeepCoverageTest") {

    it("computesHiddenRootAndChildAspectRatioClipRectsAndFlexWrapJustifyAlign") {
        val engine = BrowserLayoutEngine(MockNodeAdapter(), MockIntrinsicMeasurer(), densityScale = 1f, fontScale = 1f)
        val viewport = Rect(0, 0, 400, 300)

        // 1. Root display:none produces hidden box tree recursively
        val hiddenRoot = MockLayoutNode(
            tag = "div",
            style = LayoutStyleSnapshot(display = CssDisplay.NONE),
            children = mutableListOf(MockLayoutNode("span", LayoutStyleSnapshot()))
        )
        val hiddenBox = engine.computeLayout(hiddenRoot, viewport)
        expect(hiddenBox.isVisibleInLayout).toBe(false)
        expect(hiddenBox.borderBox).toEqual(Rect.ZERO)
        expect(hiddenBox.children.size).toEqual(1)
        expect(hiddenBox.children[0].isVisibleInLayout).toBe(false)

        // 2. Root with width and aspectRatio (no explicit height) + leaf overflow clipRect
        val aspectRoot = MockLayoutNode(
            tag = "div",
            style = LayoutStyleSnapshot(
                width = CssLength.px(320),
                aspectRatio = 2f,
                overflowX = OverflowBehavior.HIDDEN,
                overflowY = OverflowBehavior.AUTO
            )
        )
        val aspectBox = engine.computeLayout(aspectRoot, viewport)
        expect(aspectBox.borderBox).toEqual(Rect(0, 0, 320, 160))
        expect(aspectBox.clipRect).toEqual(Rect(0, 0, 320, 160))

        // 3. Flex wrap with multiple lines, justify-content variants, align-self variants, relative offset
        for (justify in JustifyContent.entries) {
            val rowRoot = MockLayoutNode(
                tag = "div",
                style = LayoutStyleSnapshot(
                    display = CssDisplay.FLEX,
                    flexDirection = FlexDirection.ROW,
                    flexWrap = FlexWrap.WRAP,
                    justifyContent = justify,
                    alignItems = AlignItems.START,
                    width = CssLength.px(220),
                    height = CssLength.px(200),
                    rowGapPx = 10,
                    columnGapPx = 10
                ),
                children = mutableListOf(
                    MockLayoutNode(
                        tag = "div",
                        style = LayoutStyleSnapshot(
                            width = CssLength.px(90),
                            height = CssLength.px(30),
                            alignSelf = AlignSelf.END,
                            position = CssPosition.RELATIVE,
                            left = CssLength.px(4),
                            top = CssLength.px(2)
                        )
                    ),
                    MockLayoutNode(
                        tag = "div",
                        style = LayoutStyleSnapshot(
                            width = CssLength.px(90),
                            height = CssLength.px(40),
                            alignSelf = AlignSelf.CENTER
                        )
                    ),
                    MockLayoutNode(
                        tag = "div",
                        style = LayoutStyleSnapshot(
                            width = CssLength.px(100),
                            height = CssLength.px(25),
                            alignSelf = AlignSelf.STRETCH
                        )
                    ),
                    MockLayoutNode(
                        tag = "div",
                        style = LayoutStyleSnapshot(display = CssDisplay.NONE)
                    )
                )
            )
            val box = engine.computeLayout(rowRoot, viewport)
            expect(box.children.size).toEqual(4)
            // First 2 items fit on line 1 (90+10+90=190 <= 220), 3rd wraps to line 2
            expect(box.children[2].borderBox.y >= 40).toBe(true)
            expect(box.children[3].isVisibleInLayout).toBe(false)
            when (justify) {
                JustifyContent.START -> expect(box.children[0].borderBox.x).toEqual(4) // 0 + relative left 4
                JustifyContent.END -> expect(box.children[0].borderBox.x).toEqual(34) // leftover 30 + relative left 4
                JustifyContent.CENTER -> expect(box.children[0].borderBox.x).toEqual(19) // 15 + 4
                JustifyContent.BETWEEN -> expect(box.children[1].borderBox.x).toEqual(130) // 90 + 10 + 30
                JustifyContent.AROUND -> expect(box.children[0].borderBox.x > 4).toBe(true)
                JustifyContent.EVENLY -> expect(box.children[0].borderBox.x > 4).toBe(true)
            }
        }
    }

    it("computesFlexShrinkAutoMarginsColumnAspectRatioAndRowAutoShrinkHeightRecomputation") {
        val engine = BrowserLayoutEngine(MockNodeAdapter(), MockIntrinsicMeasurer())
        val viewport = Rect(0, 0, 500, 400)

        // Row with flexGrow + gridColSpan + isGridAutoCol + flexShrink deficit + auto margins + column aspectRatio
        val shrinkRow = MockLayoutNode(
            tag = "div",
            style = LayoutStyleSnapshot(
                display = CssDisplay.FLEX,
                flexDirection = FlexDirection.ROW,
                flexWrap = FlexWrap.NOWRAP,
                width = CssLength.px(200),
                height = CssLength.px(100),
                alignItems = AlignItems.STRETCH
            ),
            children = mutableListOf(
                MockLayoutNode(
                    tag = "div",
                    style = LayoutStyleSnapshot(
                        width = CssLength.px(160),
                        minWidth = CssLength.px(60),
                        maxWidth = CssLength.px(200),
                        flexShrink = 1f
                    )
                ),
                MockLayoutNode(
                    tag = "div",
                    style = LayoutStyleSnapshot(
                        width = CssLength.px(160),
                        flexShrink = 1f,
                        aspectRatio = 2f
                    )
                )
            )
        )
        val shrinkBox = engine.computeLayout(shrinkRow, viewport)
        expect(shrinkBox.children[0].borderBox.width + shrinkBox.children[1].borderBox.width).toEqual(200)
        // Child 1 has aspectRatio=2, so height = width / 2 = 50
        expect(shrinkBox.children[1].borderBox.height).toEqual(50)

        // Column flex with auto-margins, reverse, aspectRatio item (should not shrink along column axis), and auto-col row
        val colContainer = MockLayoutNode(
            tag = "div",
            style = LayoutStyleSnapshot(
                display = CssDisplay.FLEX,
                flexDirection = FlexDirection.COLUMN_REVERSE,
                width = CssLength.px(240),
                height = CssLength.px(300)
            ),
            children = mutableListOf(
                MockLayoutNode(
                    tag = "div",
                    style = LayoutStyleSnapshot(
                        height = CssLength.px(80),
                        marginTop = CssLength.AUTO,
                        marginBottom = CssLength.AUTO
                    )
                ),
                MockLayoutNode(
                    tag = "div",
                    style = LayoutStyleSnapshot(
                        width = CssLength.px(120),
                        aspectRatio = 2f
                    )
                )
            )
        )
        val colBox = engine.computeLayout(colContainer, viewport)
        expect(colBox.children[1].borderBox.height).toEqual(60)
        expect(colBox.children[0].borderBox.y > colBox.children[1].borderBox.y).toBe(true)

        // Auto-dimension container with nowrap row whose child shrinks and grows taller
        val autoRowHost = MockLayoutNode(
            tag = "div",
            style = LayoutStyleSnapshot(
                display = CssDisplay.FLEX,
                flexDirection = FlexDirection.COLUMN,
                width = CssLength.px(120)
            ),
            children = mutableListOf(
                MockLayoutNode(
                    tag = "div",
                    style = LayoutStyleSnapshot(
                        display = CssDisplay.FLEX,
                        flexDirection = FlexDirection.ROW,
                        flexWrap = FlexWrap.NOWRAP
                    ),
                    children = mutableListOf(
                        MockLayoutNode(
                            tag = "div",
                            style = LayoutStyleSnapshot(flexShrink = 1f),
                            intrinsicSize = Size(100, 20),
                            autoHeightForWidth = { w -> if (w < 80) 48 else 20 }
                        ),
                        MockLayoutNode(
                            tag = "div",
                            style = LayoutStyleSnapshot(width = CssLength.px(60), height = CssLength.px(20))
                        )
                    )
                )
            )
        )
        val autoRowBox = engine.computeLayout(autoRowHost, viewport)
        expect(autoRowBox.children[0].borderBox.height).toEqual(48)

        // Auto-col & gridColSpan row
        val gridRow = MockLayoutNode(
            tag = "div",
            style = LayoutStyleSnapshot(
                display = CssDisplay.FLEX,
                flexDirection = FlexDirection.ROW,
                isGridRow = true,
                width = CssLength.px(240),
                height = CssLength.px(80),
                columnGapPx = 0
            ),
            children = mutableListOf(
                MockLayoutNode("div", LayoutStyleSnapshot(gridColSpan = 6, height = CssLength.px(40))),
                MockLayoutNode("div", LayoutStyleSnapshot(isGridAutoCol = true, height = CssLength.px(40)))
            )
        )
        val gridBox = engine.computeLayout(gridRow, viewport)
        expect(gridBox.children[0].borderBox.width).toEqual(120)
        expect(gridBox.children[1].borderBox.width).toEqual(120)
    }

    it("computesAbsoluteLayerAlignmentsTagAutoSizesAndDefaultComponentMeasurer") {
        val engine = BrowserLayoutEngine(MockNodeAdapter(), MockIntrinsicMeasurer())
        val viewport = Rect(0, 0, 400, 300)

        val absParent = MockLayoutNode(
            tag = "div",
            style = LayoutStyleSnapshot(position = CssPosition.RELATIVE, width = CssLength.px(400), height = CssLength.px(300)),
            children = mutableListOf(
                // Left + right stretched width, top + bottom stretched height
                MockLayoutNode(
                    tag = "div",
                    style = LayoutStyleSnapshot(
                        position = CssPosition.ABSOLUTE,
                        left = CssLength.px(20),
                        right = CssLength.px(30),
                        top = CssLength.px(10),
                        bottom = CssLength.px(40)
                    )
                ),
                // layerLeftPercent / layerTopPercent
                MockLayoutNode(
                    tag = "div",
                    style = LayoutStyleSnapshot(
                        position = CssPosition.ABSOLUTE,
                        width = CssLength.px(80),
                        aspectRatio = 2f,
                        layerLeftPercent = 25f,
                        layerTopPercent = 50f,
                        layerOffsetXPx = 5,
                        layerOffsetYPx = -5
                    )
                ),
                // layerRightPx / layerBottomPx
                MockLayoutNode(
                    tag = "div",
                    style = LayoutStyleSnapshot(
                        position = CssPosition.ABSOLUTE,
                        width = CssLength.px(60),
                        height = CssLength.px(30),
                        layerRightPx = 12,
                        layerBottomPx = 18
                    )
                ),
                // Tag-based intrinsic sizes: tabcontainer & navbar
                MockLayoutNode("genericui:TabContainer", LayoutStyleSnapshot(), intrinsicSize = Size(0, 0)),
                MockLayoutNode("Navbar", LayoutStyleSnapshot(), intrinsicSize = Size(0, 0))
            )
        )
        for (align in LayerAlignment.entries) {
            absParent.children.add(
                MockLayoutNode(
                    tag = "div",
                    style = LayoutStyleSnapshot(
                        position = CssPosition.ABSOLUTE,
                        width = CssLength.px(40),
                        height = CssLength.px(20),
                        layerAlignment = align
                    )
                )
            )
        }

        val absBox = engine.computeLayout(absParent, viewport)
        expect(absBox.children[0].borderBox).toEqual(Rect(20, 10, 350, 250))
        expect(absBox.children[1].borderBox).toEqual(Rect(105, 145, 80, 40))
        expect(absBox.children[2].borderBox).toEqual(Rect(328, 252, 60, 30))

        // Verify BrowserLayoutEngine.forComponents + defaultComponentMeasurer on all component types
        val compEngine = BrowserLayoutEngine.forComponents()
        val lazyList = LazyList(estimatedItemExtentPx = 32f).apply {
            setItems(10, onLoadItem = { Text("Item $it") })
        }
        val root = VStack(gapPx = 4).apply {
            style.width = CssLength.px(360)
            style.height = CssLength.px(1200)
            addChild(Navbar("Title"))
            addChild(BottomNavigationBar())
            addChild(TabContainer())
            addChild(Tab("Settings"))
            addChild(StyledButton("Submit"))
            addChild(Button("Cancel"))
            addChild(Badge("New"))
            addChild(Heading("Header"))
            addChild(Text("Paragraph"))
            addChild(lazyList)
        }
        val compBox = compEngine.computeLayout(root, Rect(0, 0, 360, 1200))
        expect(compBox.children.size).toEqual(10)
        expect(compBox.children[0].borderBox.height).toEqual(56)
        expect(compBox.children[2].borderBox.height).toEqual(44)
        expect(compBox.children[3].borderBox.height).toEqual(38)
        expect(compBox.children[4].borderBox.height).toEqual(38)
        expect(compBox.children[5].borderBox.height).toEqual(38)
        expect(compBox.children[6].borderBox.height).toEqual(24)
        expect(compBox.children[7].borderBox.height).toEqual(32)
        expect(compBox.children[8].borderBox.height).toEqual(24)
        expect(compBox.children[9].borderBox.height).toEqual(240)
        expect(BrowserLayoutEngine.defaultComponentMeasurer().measureIntrinsicSize(lazyList, 360, 1200).height).toEqual(320)
    }

    it("coversLayoutStyleSnapshotUtilityClassesFlexShorthandsAndLiveComponents") {
        // Test remaining responsive display / col / utility / flex shorthand / margin / overflow / transform paths
        val snap = LayoutStyleSnapshot.fromAttributesAndStyles(
            tagName = "div",
            classes = setOf(
                "d-sm-none", "d-md-grid", "d-lg-flex", "d-xl-inline", "d-xxl-inline-flex",
                "col", "col-sm", "col-lg", "col-xl", "col-xxl",
                "col-sm-12", "col-lg-4", "col-xxl-3",
                "vstack", "flex-row", "flex-column", "flex-column-reverse", "flex-wrap", "flex-nowrap",
                "justify-content-start", "justify-content-end", "justify-content-center",
                "justify-content-between", "justify-content-around",
                "align-items-start", "align-items-end", "align-items-center", "align-items-stretch",
                "align-self-auto", "align-self-start", "align-self-end", "align-self-baseline", "align-self-stretch",
                "flex-grow-0", "flex-grow-1", "flex-shrink-1",
                "w-25", "w-50", "w-100", "w-auto",
                "h-25", "h-75", "h-100", "h-auto",
                "position-static", "position-relative", "position-absolute", "position-fixed",
                "overflow-auto", "overflow-hidden", "overflow-visible", "overflow-scroll",
                "visible", "ratio-1x1", "ratio-16x9", "ratio-21x9",
                "hybrid-columns-row", "mt-auto", "mb-auto", "ms-auto", "me-auto",
                "g-2", "gy-1", "gx-3", "pt-1", "pb-2", "ps-3", "pe-4",
                "m-1", "mx-2", "my-3", "mt-1", "mb-2", "ms-3", "me-4"
            ),
            attributes = mapOf(
                "flexGrow" to "2.5",
                "flexShrink" to "0.5",
                "flexBasis" to "120px",
                "gapPx" to "14",
                "aspectRatio" to "1.75",
                "zIndex" to "9"
            ),
            styleProps = mapOf(
                "display" to "flex",
                "visibility" to "visible",
                "position" to "relative",
                "flex-direction" to "column-reverse",
                "flex-wrap" to "wrap-reverse",
                "justify-content" to "space-evenly",
                "align-items" to "baseline",
                "align-self" to "center",
                "flex" to "auto",
                "gap" to "8px 12px",
                "row-gap" to "10px",
                "column-gap" to "16px",
                "aspect-ratio" to "auto",
                "min-width" to "20px",
                "min-height" to "30px",
                "max-width" to "500px",
                "max-height" to "400px",
                "padding-top" to "4px",
                "padding-right" to "6px",
                "padding-bottom" to "8px",
                "padding-left" to "10px",
                "margin" to "5px 10px 15px",
                "margin-top" to "2px",
                "margin-right" to "3px",
                "margin-bottom" to "4px",
                "margin-left" to "5px",
                "border-width" to "2px",
                "border-top-width" to "1px",
                "border-right-width" to "2px",
                "border-bottom-width" to "3px",
                "overflow" to "scroll",
                "transform" to "none"
            ),
            viewportWidthPx = 1500
        )
        expect(snap.display).toEqual(CssDisplay.FLEX)
        expect(snap.visibility).toEqual(CssVisibility.VISIBLE)
        expect(snap.flexDirection).toEqual(FlexDirection.COLUMN_REVERSE)
        expect(snap.flexWrap).toEqual(FlexWrap.WRAP_REVERSE)
        expect(snap.justifyContent).toEqual(JustifyContent.EVENLY)
        expect(snap.alignItems).toEqual(AlignItems.BASELINE)
        expect(snap.alignSelf).toEqual(AlignSelf.CENTER)
        expect(snap.rowGapPx).toEqual(14)
        expect(snap.columnGapPx).toEqual(14)
        expect(snap.aspectRatio).toEqual(1.75f)
        expect(snap.zIndex).toEqual(9)
        expect(snap.padding).toEqual(EdgeInsets(4, 6, 8, 10))
        expect(snap.border).toEqual(EdgeInsets(1, 2, 3, 2))
        expect(snap.overflowX).toEqual(OverflowBehavior.SCROLL)

        // flex shorthand edge cases: "none", "initial", 1-token number, 1-token length, 2-token grow+shrink, 2-token grow+basis
        val fNone = LayoutStyleSnapshot.fromAttributesAndStyles("div", emptySet(), emptyMap(), mapOf("flex" to "none"))
        expect(fNone.flexGrow).toEqual(0f)
        expect(fNone.flexShrink).toEqual(0f)
        expect(fNone.flexBasis).toEqual(CssLength.AUTO)

        val fInit = LayoutStyleSnapshot.fromAttributesAndStyles("div", emptySet(), emptyMap(), mapOf("flex" to "initial"))
        expect(fInit.flexGrow).toEqual(0f)
        expect(fInit.flexShrink).toEqual(1f)

        val fNum = LayoutStyleSnapshot.fromAttributesAndStyles("div", emptySet(), emptyMap(), mapOf("flex" to "3"))
        expect(fNum.flexGrow).toEqual(3f)
        expect(fNum.flexBasis).toEqual(CssLength.percent(0f))

        val fLen = LayoutStyleSnapshot.fromAttributesAndStyles("div", emptySet(), emptyMap(), mapOf("flex" to "150px"))
        expect(fLen.flexGrow).toEqual(1f)
        expect(fLen.flexBasis).toEqual(CssLength.px(150))

        val fTwoNum = LayoutStyleSnapshot.fromAttributesAndStyles("div", emptySet(), emptyMap(), mapOf("flex" to "2 4"))
        expect(fTwoNum.flexGrow).toEqual(2f)
        expect(fTwoNum.flexShrink).toEqual(4f)

        val fTwoLen = LayoutStyleSnapshot.fromAttributesAndStyles("div", emptySet(), emptyMap(), mapOf("flex" to "2 80px"))
        expect(fTwoLen.flexGrow).toEqual(2f)
        expect(fTwoLen.flexBasis).toEqual(CssLength.px(80))

        // Live component fromComponent covering margin/padding/border/overflow/transform/aspect-ratio
        val comp = StyledComponent().apply {
            style.margin = com.nexustools.genericui.style.css.CssEdgeLengths.all(CssLength.px(6))
            style.padding = com.nexustools.genericui.style.css.CssEdgeLengths.all(CssLength.px(4))
            style.borderWidth = com.nexustools.genericui.style.css.CssEdgeLengths.all(CssLength.px(2))
            style.overflow = OverflowBehavior.HIDDEN
            style.transform = CssTransform(
                listOf(
                    CssTransformOp.Translate(CssLength.percent(-50f), CssLength.px(10)),
                    CssTransformOp.Matrix(1f, 0f, 0f, 1f, 3f, 7f),
                    CssTransformOp.Scale(1.1f, 1.1f)
                )
            )
            style.setCustomProperty("--bs-aspect-ratio", CssCustomPropertyValue.Number(CssLength(50f, CssUnit.NUMBER)))
            setAttribute("zIndex", "12")
        }
        val compSnap = LayoutStyleSnapshot.fromComponent(comp)
        expect(compSnap.marginTop).toEqual(CssLength.px(6))
        expect(compSnap.padding).toEqual(EdgeInsets(4, 4, 4, 4))
        expect(compSnap.border).toEqual(EdgeInsets(2, 2, 2, 2))
        expect(compSnap.overflowX).toEqual(OverflowBehavior.HIDDEN)
        expect(compSnap.aspectRatio).toEqual(2f)
        expect(compSnap.translateXPercent).toEqual(-50f)
        expect(compSnap.translateXPx).toEqual(3f)
        expect(compSnap.translateYPx).toEqual(17f)
        expect(compSnap.zIndex).toEqual(12)
    }
}
