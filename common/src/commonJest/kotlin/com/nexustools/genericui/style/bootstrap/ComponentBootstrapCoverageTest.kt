package com.nexustools.genericui.style.bootstrap

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.enums.bootstrap.*
import com.nexustools.genericui.style.mapper.BootstrapStyleSnapshot
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val componentBootstrapCoverageSuite: JestSuiteNode = jestSuite("ComponentBootstrapCoverageTest") {

    it("coversAllPropertyAccessorsGettersSettersAndOnChange") {
        var changeCount = 0
        val bs = ComponentBootstrap(onChange = { changeCount++ })

        bs.type = BootstrapType.PRIMARY
        expect(bs.getType()).toEqual(BootstrapType.PRIMARY)
        expect(bs.type).toEqual(BootstrapType.PRIMARY)
        bs.setType(null)
        expect(bs.getType()).toEqual(BootstrapType.NONE)

        bs.size = BootstrapSize.LARGE
        expect(bs.getSize()).toEqual(BootstrapSize.LARGE)
        expect(bs.size).toEqual(BootstrapSize.LARGE)
        bs.setSize(null)
        expect(bs.size).toBeNull()

        bs.outline = true
        expect(bs.isOutline()).toBe(true)
        expect(bs.outline).toBe(true)
        bs.setOutline(false)
        expect(bs.outline).toBe(false)

        bs.width = BootstrapWidth.W_50
        expect(bs.getWidth()).toEqual(BootstrapWidth.W_50)
        expect(bs.width).toEqual(BootstrapWidth.W_50)
        bs.setWidth(null)
        expect(bs.width).toBeNull()

        bs.height = BootstrapHeight.H_75
        expect(bs.getHeight()).toEqual(BootstrapHeight.H_75)
        expect(bs.height).toEqual(BootstrapHeight.H_75)
        bs.setHeight(null)
        expect(bs.height).toBeNull()

        bs.display = DisplayMode.FLEX
        expect(bs.getDisplay()).toEqual(DisplayMode.FLEX)
        expect(bs.display).toEqual(DisplayMode.FLEX)

        bs.flexDirection = FlexDirection.COLUMN
        expect(bs.getFlexDirection()).toEqual(FlexDirection.COLUMN)
        expect(bs.flexDirection).toEqual(FlexDirection.COLUMN)

        bs.flexWrap = FlexWrap.WRAP
        expect(bs.getFlexWrap()).toEqual(FlexWrap.WRAP)
        expect(bs.flexWrap).toEqual(FlexWrap.WRAP)

        bs.justifyContent = JustifyContent.BETWEEN
        expect(bs.getJustifyContent()).toEqual(JustifyContent.BETWEEN)
        expect(bs.justifyContent).toEqual(JustifyContent.BETWEEN)

        bs.alignItems = AlignItems.CENTER
        expect(bs.getAlignItems()).toEqual(AlignItems.CENTER)
        expect(bs.alignItems).toEqual(AlignItems.CENTER)

        bs.alignSelf = AlignSelf.STRETCH
        expect(bs.getAlignSelf()).toEqual(AlignSelf.STRETCH)
        expect(bs.alignSelf).toEqual(AlignSelf.STRETCH)

        bs.flexGrow = BootstrapFlexGrow.GROW_1
        expect(bs.getFlexGrow()).toEqual(BootstrapFlexGrow.GROW_1)
        expect(bs.flexGrow).toEqual(BootstrapFlexGrow.GROW_1)

        bs.flexShrink = BootstrapFlexShrink.SHRINK_0
        expect(bs.getFlexShrink()).toEqual(BootstrapFlexShrink.SHRINK_0)
        expect(bs.flexShrink).toEqual(BootstrapFlexShrink.SHRINK_0)

        bs.flexFill = true
        expect(bs.isFlexFill()).toBe(true)
        expect(bs.flexFill).toBe(true)

        bs.gap = SpacingScale.THREE
        expect(bs.getGap()).toEqual(SpacingScale.THREE)
        expect(bs.gap).toEqual(SpacingScale.THREE)

        bs.rowGap = SpacingScale.TWO
        expect(bs.getRowGap()).toEqual(SpacingScale.TWO)
        expect(bs.rowGap).toEqual(SpacingScale.TWO)

        bs.columnGap = SpacingScale.FOUR
        expect(bs.getColumnGap()).toEqual(SpacingScale.FOUR)
        expect(bs.columnGap).toEqual(SpacingScale.FOUR)

        expect(changeCount > 0).toBe(true)
    }

    it("coversAllSpacingColorTypographyAndMiscAccessors") {
        val bs = ComponentBootstrap()

        bs.margin = SpacingScale.ONE
        expect(bs.getMargin()).toEqual(SpacingScale.ONE)
        expect(bs.margin).toEqual(SpacingScale.ONE)
        bs.marginTop = SpacingScale.TWO
        expect(bs.getMarginTop()).toEqual(SpacingScale.TWO)
        expect(bs.marginTop).toEqual(SpacingScale.TWO)
        bs.marginBottom = SpacingScale.THREE
        expect(bs.getMarginBottom()).toEqual(SpacingScale.THREE)
        expect(bs.marginBottom).toEqual(SpacingScale.THREE)
        bs.marginStart = SpacingScale.FOUR
        expect(bs.getMarginStart()).toEqual(SpacingScale.FOUR)
        expect(bs.marginStart).toEqual(SpacingScale.FOUR)
        bs.marginEnd = SpacingScale.FIVE
        expect(bs.getMarginEnd()).toEqual(SpacingScale.FIVE)
        expect(bs.marginEnd).toEqual(SpacingScale.FIVE)
        bs.marginX = SpacingScale.AUTO
        expect(bs.getMarginX()).toEqual(SpacingScale.AUTO)
        expect(bs.marginX).toEqual(SpacingScale.AUTO)
        bs.marginY = SpacingScale.ZERO
        expect(bs.getMarginY()).toEqual(SpacingScale.ZERO)
        expect(bs.marginY).toEqual(SpacingScale.ZERO)

        bs.padding = SpacingScale.ONE
        expect(bs.getPadding()).toEqual(SpacingScale.ONE)
        expect(bs.padding).toEqual(SpacingScale.ONE)
        bs.paddingTop = SpacingScale.TWO
        expect(bs.getPaddingTop()).toEqual(SpacingScale.TWO)
        expect(bs.paddingTop).toEqual(SpacingScale.TWO)
        bs.paddingBottom = SpacingScale.THREE
        expect(bs.getPaddingBottom()).toEqual(SpacingScale.THREE)
        expect(bs.paddingBottom).toEqual(SpacingScale.THREE)
        bs.paddingStart = SpacingScale.FOUR
        expect(bs.getPaddingStart()).toEqual(SpacingScale.FOUR)
        expect(bs.paddingStart).toEqual(SpacingScale.FOUR)
        bs.paddingEnd = SpacingScale.FIVE
        expect(bs.getPaddingEnd()).toEqual(SpacingScale.FIVE)
        expect(bs.paddingEnd).toEqual(SpacingScale.FIVE)
        bs.paddingX = SpacingScale.TWO
        expect(bs.getPaddingX()).toEqual(SpacingScale.TWO)
        expect(bs.paddingX).toEqual(SpacingScale.TWO)
        bs.paddingY = SpacingScale.THREE
        expect(bs.getPaddingY()).toEqual(SpacingScale.THREE)
        expect(bs.paddingY).toEqual(SpacingScale.THREE)

        bs.backgroundType = BootstrapType.INFO
        expect(bs.getBackgroundType()).toEqual(BootstrapType.INFO)
        expect(bs.backgroundType).toEqual(BootstrapType.INFO)
        bs.textColorType = BootstrapType.DANGER
        expect(bs.getTextColorType()).toEqual(BootstrapType.DANGER)
        expect(bs.textColorType).toEqual(BootstrapType.DANGER)
        bs.borderType = BootstrapType.WARNING
        expect(bs.getBorderType()).toEqual(BootstrapType.WARNING)
        expect(bs.borderType).toEqual(BootstrapType.WARNING)
        bs.borderWidth = BootstrapBorderWidth.BORDER_3
        expect(bs.getBorderWidth()).toEqual(BootstrapBorderWidth.BORDER_3)
        expect(bs.borderWidth).toEqual(BootstrapBorderWidth.BORDER_3)
        bs.borderRadius = BorderRadiusStyle.LARGE
        expect(bs.getBorderRadius()).toEqual(BorderRadiusStyle.LARGE)
        expect(bs.borderRadius).toEqual(BorderRadiusStyle.LARGE)
        bs.shadow = ShadowElevation.LARGE
        expect(bs.getShadow()).toEqual(ShadowElevation.LARGE)
        expect(bs.shadow).toEqual(ShadowElevation.LARGE)
        bs.opacity = BootstrapOpacity.OPACITY_75
        expect(bs.getOpacity()).toEqual(BootstrapOpacity.OPACITY_75)
        expect(bs.opacity).toEqual(BootstrapOpacity.OPACITY_75)

        bs.textAlignment = TextAlignment.CENTER
        expect(bs.getTextAlignment()).toEqual(TextAlignment.CENTER)
        expect(bs.textAlignment).toEqual(TextAlignment.CENTER)
        bs.textAlign = TextAlignment.END
        expect(bs.textAlign).toEqual(TextAlignment.END)
        expect(bs.textAlignment).toEqual(TextAlignment.END)

        bs.fontWeight = FontWeight.SEMIBOLD
        expect(bs.getFontWeight()).toEqual(FontWeight.SEMIBOLD)
        expect(bs.fontWeight).toEqual(FontWeight.SEMIBOLD)
        bs.fontSize = BootstrapFontSize.FS_3
        expect(bs.getFontSize()).toEqual(BootstrapFontSize.FS_3)
        expect(bs.fontSize).toEqual(BootstrapFontSize.FS_3)
        bs.lineHeight = BootstrapLineHeight.LH_LG
        expect(bs.getLineHeight()).toEqual(BootstrapLineHeight.LH_LG)
        expect(bs.lineHeight).toEqual(BootstrapLineHeight.LH_LG)
        bs.textTransform = TextTransform.UPPERCASE
        expect(bs.getTextTransform()).toEqual(TextTransform.UPPERCASE)
        expect(bs.textTransform).toEqual(TextTransform.UPPERCASE)
        bs.textOverflow = TextOverflow.ELLIPSIS
        expect(bs.getTextOverflow()).toEqual(TextOverflow.ELLIPSIS)
        expect(bs.textOverflow).toEqual(TextOverflow.ELLIPSIS)

        bs.position = PositionMode.STICKY
        expect(bs.getPosition()).toEqual(PositionMode.STICKY)
        expect(bs.position).toEqual(PositionMode.STICKY)
        bs.overflow = OverflowBehavior.AUTO
        expect(bs.getOverflow()).toEqual(OverflowBehavior.AUTO)
        expect(bs.overflow).toEqual(OverflowBehavior.AUTO)
        bs.floatSide = BootstrapFloat.START
        expect(bs.getFloatSide()).toEqual(BootstrapFloat.START)
        expect(bs.floatSide).toEqual(BootstrapFloat.START)
        bs.float = BootstrapFloat.END
        expect(bs.float).toEqual(BootstrapFloat.END)
        expect(bs.floatSide).toEqual(BootstrapFloat.END)

        bs.userSelect = BootstrapUserSelect.NONE
        expect(bs.getUserSelect()).toEqual(BootstrapUserSelect.NONE)
        expect(bs.userSelect).toEqual(BootstrapUserSelect.NONE)
        bs.pointerEvents = BootstrapPointerEvents.NONE
        expect(bs.getPointerEvents()).toEqual(BootstrapPointerEvents.NONE)
        expect(bs.pointerEvents).toEqual(BootstrapPointerEvents.NONE)
        bs.objectFit = BootstrapObjectFit.COVER
        expect(bs.getObjectFit()).toEqual(BootstrapObjectFit.COVER)
        expect(bs.objectFit).toEqual(BootstrapObjectFit.COVER)
        bs.aspectRatio = BootstrapAspectRatio.RATIO_16X9
        expect(bs.getAspectRatio()).toEqual(BootstrapAspectRatio.RATIO_16X9)
        expect(bs.aspectRatio).toEqual(BootstrapAspectRatio.RATIO_16X9)
        bs.visibility = BootstrapVisibility.INVISIBLE
        expect(bs.getVisibility()).toEqual(BootstrapVisibility.INVISIBLE)
        expect(bs.visibility).toEqual(BootstrapVisibility.INVISIBLE)
    }

    it("coversSyncFromSnapshotToStyleSnapshotAndToEnumClassSet") {
        var notifications = 0
        val btn = Button("Save")
        val bs = ComponentBootstrap(owner = btn, onChange = { notifications++ })

        val snapshot = BootstrapStyleSnapshot(
            componentPrefix = "btn",
            type = BootstrapType.SUCCESS,
            outline = true,
            size = BootstrapSize.SMALL,
            width = BootstrapWidth.W_100,
            height = BootstrapHeight.H_50,
            backgroundType = BootstrapType.PRIMARY,
            textColorType = BootstrapType.WARNING,
            borderType = BootstrapType.INFO,
            borderWidth = BootstrapBorderWidth.BORDER_2,
            textAlignment = TextAlignment.JUSTIFY,
            fontWeight = FontWeight.BOLD,
            fontSize = BootstrapFontSize.FS_4,
            lineHeight = BootstrapLineHeight.LH_SM,
            textTransform = TextTransform.CAPITALIZE,
            textOverflow = TextOverflow.NOWRAP,
            borderRadius = BorderRadiusStyle.MEDIUM,
            shadow = ShadowElevation.SMALL,
            opacity = BootstrapOpacity.OPACITY_50,
            display = DisplayMode.INLINE_FLEX,
            flexDirection = FlexDirection.ROW_REVERSE,
            flexWrap = FlexWrap.WRAP_REVERSE,
            justifyContent = JustifyContent.AROUND,
            alignItems = AlignItems.BASELINE,
            alignSelf = AlignSelf.END,
            flexGrow = BootstrapFlexGrow.GROW_1,
            flexShrink = BootstrapFlexShrink.SHRINK_1,
            flexFill = true,
            gap = SpacingScale.TWO,
            rowGap = SpacingScale.ONE,
            columnGap = SpacingScale.THREE,
            overflow = OverflowBehavior.HIDDEN,
            position = PositionMode.RELATIVE,
            floatSide = BootstrapFloat.NONE,
            userSelect = BootstrapUserSelect.ALL,
            pointerEvents = BootstrapPointerEvents.AUTO,
            objectFit = BootstrapObjectFit.CONTAIN,
            aspectRatio = BootstrapAspectRatio.RATIO_4X3,
            visibility = BootstrapVisibility.VISIBLE,
            marginAll = SpacingScale.ONE,
            marginTop = SpacingScale.TWO,
            marginBottom = SpacingScale.THREE,
            marginStart = SpacingScale.FOUR,
            marginEnd = SpacingScale.FIVE,
            marginX = SpacingScale.ZERO,
            marginY = SpacingScale.AUTO,
            paddingAll = SpacingScale.ONE,
            paddingTop = SpacingScale.TWO,
            paddingBottom = SpacingScale.THREE,
            paddingStart = SpacingScale.FOUR,
            paddingEnd = SpacingScale.FIVE,
            paddingX = SpacingScale.TWO,
            paddingY = SpacingScale.THREE
        )

        bs.syncFromSnapshot(snapshot)
        // syncFromSnapshot suppresses onChange during sync and restores it afterwards
        expect(notifications).toEqual(0)

        val roundTrip = bs.toStyleSnapshot()
        expect(roundTrip).toEqual(snapshot)

        val classes = bs.toEnumClassSet()
        expect(classes.contains("btn-outline-success")).toBe(true)
        expect(classes.contains("btn-sm")).toBe(true)
        expect(classes.contains("w-100")).toBe(true)
        expect(classes.contains("d-inline-flex")).toBe(true)

        // Standalone without owner falls back to default prefix
        val standalone = ComponentBootstrap()
        standalone.type = BootstrapType.DANGER
        expect(standalone.toStyleSnapshot().componentPrefix).toEqual("")
        expect(standalone.toEnumClassSet().contains("btn-danger")).toBe(true)

        // Confirm onChange was restored after syncFromSnapshot
        bs.setSize(BootstrapSize.LARGE)
        expect(notifications).toEqual(1)
    }
}
