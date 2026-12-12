package com.nexustools.genericui.style.layout

import com.nexustools.genericui.component.layout.AspectRatioContainer
import com.nexustools.genericui.component.layout.FlexBox
import com.nexustools.genericui.component.layout.HStack
import com.nexustools.genericui.component.layout.LayerAlignment
import com.nexustools.genericui.component.layout.LayeredContainer
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.navigation.BottomNavigationBar
import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.enums.bootstrap.AlignSelf
import com.nexustools.genericui.enums.bootstrap.BootstrapAspectRatio
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.bootstrap.JustifyContent
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.enums.css.CssAlignContent
import com.nexustools.genericui.enums.css.CssBoxSizing
import com.nexustools.genericui.enums.css.CssDisplay
import com.nexustools.genericui.enums.css.CssPosition
import com.nexustools.genericui.enums.css.CssVisibility
import com.nexustools.genericui.geometry.EdgeInsets
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.style.css.CssCustomPropertyValue
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.px
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlin.math.abs

@JestSuite
val layoutStyleSnapshotSuite: JestSuiteNode = jestSuite("LayoutStyleSnapshotTest") {

    it("resolvesResponsiveDisplayAndGridColBreakpointsAndBootstrapUtilities") {
        expect(LayoutStyleSnapshot.fromAttributesAndStyles("div", emptySet(), emptyMap(), emptyMap(), visible = false).display)
            .toEqual(CssDisplay.NONE)

        val responsiveClasses = setOf("d-none", "d-sm-block", "d-md-flex", "d-lg-grid", "d-xl-inline-flex", "d-xxl-inline-block", "col-12", "col-md-6", "col-xl-4")

        // Below sm (<576)
        val xs = LayoutStyleSnapshot.fromAttributesAndStyles("div", responsiveClasses, emptyMap(), emptyMap(), viewportWidthPx = 400)
        expect(xs.display).toEqual(CssDisplay.NONE)
        expect(xs.gridColSpan).toEqual(12)

        // md (768..991)
        val md = LayoutStyleSnapshot.fromAttributesAndStyles("div", setOf("d-block", "d-md-flex", "col-12", "col-md-6", "col-xl-4"), emptyMap(), emptyMap(), viewportWidthPx = 800)
        expect(md.display).toEqual(CssDisplay.FLEX)
        expect(md.gridColSpan).toEqual(6)

        // xxl (>=1400)
        val xxl = LayoutStyleSnapshot.fromAttributesAndStyles("div", setOf("d-block", "d-xxl-inline-block", "col-12", "col-xl-4", "col-md"), emptyMap(), emptyMap(), viewportWidthPx = 1500)
        expect(xxl.display).toEqual(CssDisplay.INLINE_BLOCK)
        expect(xxl.gridColSpan).toEqual(4)
        expect(xxl.isGridAutoCol).toBe(true)

        // Utility classes: flex, spacing, position, overflow, ratio, auto margins, visibility
        val utilSnap = LayoutStyleSnapshot.fromAttributesAndStyles(
            tagName = "div",
            classes = setOf(
                "d-flex", "flex-row-reverse", "flex-wrap-reverse",
                "justify-content-evenly", "align-items-baseline", "align-self-center",
                "flex-fill", "flex-shrink-0", "w-75", "mw-100", "h-50", "mh-100",
                "position-sticky", "overflow-clip", "invisible",
                "ratio", "ratio-4x3", "mx-auto", "my-auto",
                "gap-2", "row-gap-3", "column-gap-4", "p-1", "px-2", "py-3"
            ),
            attributes = emptyMap(),
            styleProps = emptyMap()
        )
        expect(utilSnap.display).toEqual(CssDisplay.FLEX)
        expect(utilSnap.flexDirection).toEqual(FlexDirection.ROW_REVERSE)
        expect(utilSnap.flexWrap).toEqual(FlexWrap.WRAP_REVERSE)
        expect(utilSnap.justifyContent).toEqual(JustifyContent.EVENLY)
        expect(utilSnap.alignItems).toEqual(AlignItems.BASELINE)
        expect(utilSnap.alignSelf).toEqual(AlignSelf.CENTER)
        expect(utilSnap.flexGrow).toEqual(1f)
        expect(utilSnap.flexShrink).toEqual(0f)
        expect(utilSnap.width).toEqual(CssLength.percent(75f))
        expect(utilSnap.maxWidth).toEqual(CssLength.percent(100f))
        expect(utilSnap.maxHeight).toEqual(CssLength.percent(100f))
        expect(utilSnap.position).toEqual(CssPosition.RELATIVE) // "ratio" sets position: relative
        expect(
            LayoutStyleSnapshot.fromAttributesAndStyles("div", setOf("position-sticky"), emptyMap(), emptyMap()).position
        ).toEqual(CssPosition.STICKY)
        expect(utilSnap.overflowX).toEqual(OverflowBehavior.CLIP)
        expect(utilSnap.overflowY).toEqual(OverflowBehavior.CLIP)
        expect(utilSnap.visibility).toEqual(CssVisibility.HIDDEN)
        expect(abs((utilSnap.aspectRatio ?: 0f) - (4f / 3f)) < 0.001f).toBe(true)
        expect(utilSnap.height).toBeNull() // aspectRatio clears implicit height unless h-100 or explicit style height
        expect(utilSnap.marginLeft).toEqual(CssLength.AUTO)
        expect(utilSnap.marginRight).toEqual(CssLength.AUTO)
        expect(utilSnap.marginTop).toEqual(CssLength.AUTO)
        expect(utilSnap.marginBottom).toEqual(CssLength.AUTO)
        expect(utilSnap.rowGapPx).toEqual(16)
        expect(utilSnap.columnGapPx).toEqual(24)
        expect(utilSnap.padding).toEqual(EdgeInsets(16, 8, 16, 8))
    }

    it("resolvesInlineStylesShorthandsTransformsAndLayerAttributes") {
        val snap = LayoutStyleSnapshot.fromAttributesAndStyles(
            tagName = "button",
            classes = setOf("gui-layer-float"),
            attributes = mapOf(
                "layerAlignment" to "CENTER",
                "layerOffsetXPx" to "12",
                "layerOffsetYPx" to "-8",
                "layerLeftPercent" to "50",
                "layerTopPercent" to "25",
                "layerRightPx" to "16",
                "layerBottomPx" to "24",
                "layerZIndex" to "15"
            ),
            styleProps = mapOf(
                "box-sizing" to "content-box",
                "flex" to "2 3 150px",
                "align-content" to "space-between",
                "--bs-aspect-ratio" to "50%",
                "margin" to "4px 8px 12px 16px",
                "padding-block" to "6px",
                "padding-inline" to "10px",
                "border" to "2px solid #000000",
                "border-left-width" to "5px",
                "inset" to "10px",
                "top" to "20%",
                "transform" to "translate(-50%, 10px) matrix(1, 0, 0, 1, 5, 15)",
                "overflow-x" to "hidden",
                "overflow-y" to "auto"
            ),
            explicitBounds = Rect(0, 0, 120, 40)
        )

        expect(snap.position).toEqual(CssPosition.ABSOLUTE) // promoted from STATIC due to layerRole
        expect(snap.layerRole).toEqual("floating")
        expect(snap.layerAlignment).toEqual(LayerAlignment.CENTER)
        expect(snap.layerOffsetXPx).toEqual(12)
        expect(snap.layerOffsetYPx).toEqual(-8)
        expect(snap.layerLeftPercent).toEqual(50f)
        expect(snap.layerTopPercent).toEqual(25f)
        expect(snap.layerRightPx).toEqual(16)
        expect(snap.layerBottomPx).toEqual(24)
        expect(snap.zIndex).toEqual(15)
        expect(snap.boxSizing).toEqual(CssBoxSizing.CONTENT_BOX)
        expect(snap.flexGrow).toEqual(2f)
        expect(snap.flexShrink).toEqual(3f)
        expect(snap.flexBasis).toEqual(150.px)
        expect(snap.alignContent).toEqual(CssAlignContent.SPACE_BETWEEN)
        expect(snap.aspectRatio).toEqual(2f)
        expect(snap.marginTop).toEqual(4.px)
        expect(snap.marginRight).toEqual(8.px)
        expect(snap.marginBottom).toEqual(12.px)
        expect(snap.marginLeft).toEqual(16.px)
        expect(snap.padding).toEqual(EdgeInsets(6, 10, 6, 10))
        expect(snap.border).toEqual(EdgeInsets(2, 2, 2, 5))
        expect(snap.top).toEqual(CssLength.percent(20f))
        expect(snap.right).toEqual(10.px)
        expect(snap.bottom).toEqual(10.px)
        expect(snap.left).toEqual(10.px)
        expect(snap.translateXPercent).toEqual(-50f)
        expect(snap.translateXPx).toEqual(5f)
        expect(snap.translateYPx).toEqual(25f)
        expect(snap.overflowX).toEqual(OverflowBehavior.HIDDEN)
        expect(snap.overflowY).toEqual(OverflowBehavior.AUTO)
        expect(snap.width).toBeNull() // flexGrow != 0 suppresses explicitBounds fallback
    }

    it("buildsSnapshotsFromLiveComponentsIncludingContainersAspectRatioAndHidden") {
        val hiddenComp = StyledComponent().apply { isVisible = false }
        expect(LayoutStyleSnapshot.fromComponent(hiddenComp).display).toEqual(CssDisplay.NONE)

        val aspect = AspectRatioContainer(BootstrapAspectRatio.RATIO_16X9)
        val aspectSnap = LayoutStyleSnapshot.fromComponent(aspect)
        expect(aspectSnap.position).toEqual(CssPosition.RELATIVE)
        expect(abs((aspectSnap.aspectRatio ?: 0f) - (16f / 9f)) < 0.001f).toBe(true)

        val layered = LayeredContainer()
        expect(LayoutStyleSnapshot.fromComponent(layered).position).toEqual(CssPosition.RELATIVE)

        val vstack = VStack().apply {
            style.gap = 12.px
            style.setCustomProperty("--bs-aspect-ratio", CssCustomPropertyValue.RawTokens("25%"))
        }
        val vSnap = LayoutStyleSnapshot.fromComponent(vstack)
        expect(vSnap.display).toEqual(CssDisplay.FLEX)
        expect(vSnap.flexDirection).toEqual(FlexDirection.COLUMN)
        expect(vSnap.rowGapPx).toEqual(12)
        expect(vSnap.columnGapPx).toEqual(12)
        expect(vSnap.aspectRatio).toEqual(4f)

        val hstack = HStack()
        expect(LayoutStyleSnapshot.fromComponent(hstack).flexDirection).toEqual(FlexDirection.ROW)

        val flexBox = FlexBox()
        expect(LayoutStyleSnapshot.fromComponent(flexBox).display).toEqual(CssDisplay.FLEX)

        val navbar = Navbar()
        val navSnap = LayoutStyleSnapshot.fromComponent(navbar)
        expect(navSnap.alignItems).toEqual(AlignItems.CENTER)
        expect(navSnap.width).toEqual(CssLength.percent(100f))

        val bottomNav = BottomNavigationBar()
        expect(LayoutStyleSnapshot.fromComponent(bottomNav).alignItems).toEqual(AlignItems.CENTER)

        // d-none overrides non-important style.display, but !important display wins
        val dNoneOverride = StyledComponent().apply {
            addClass("d-none")
            style.display = CssDisplay.FLEX
        }
        expect(LayoutStyleSnapshot.fromComponent(dNoneOverride).display).toEqual(CssDisplay.NONE)

        dNoneOverride.style.markImportant(CssProperty.DISPLAY)
        expect(LayoutStyleSnapshot.fromComponent(dNoneOverride).display).toEqual(CssDisplay.FLEX)
    }
}
