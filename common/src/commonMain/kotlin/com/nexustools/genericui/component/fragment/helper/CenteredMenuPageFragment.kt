package com.nexustools.genericui.component.fragment.helper

import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.enums.bootstrap.PositionMode
import com.nexustools.genericui.enums.bootstrap.TextAlignment
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.css.CssTransformOp
import com.nexustools.genericui.style.css.CssTransitionProperty
import com.nexustools.genericui.style.transition.CssTimingFunction
import com.nexustools.genericui.style.transition.CssTransitionSpec
import kotlin.math.min

/**
 * Centered `.menu` page fragment that wraps page content
 * inside a centered [menuContainer] (`left: 50%; top: 50%; transform: translate(-50%, -50%)`)
 * and proportionally scales the menu (`scale(s, s)`) on viewport resize when the viewport exceeds
 * the menu's natural dimensions.
 *
 * Uses [Container] pre-rendered buffer caching + CSS `transform` transitions so scaling or
 * `.loading` / `.created` / `.destroyed` animations do not re-render menu children unless dirtied.
 */
abstract class CenteredMenuPageFragment(
    title: String = "",
    var maxViewportRatio: Float = 0.8f
) : PageFragment(title) {

    val menuContainer: Container = Container("div", "menu").apply {
        bootstrap.position = PositionMode.ABSOLUTE
        bootstrap.textAlignment = TextAlignment.CENTER
        style.update {
            left = CssLength.PERCENT_50
            top = CssLength.PERCENT_50
            transform = CssTransform.translate(CssLength.percent(-50f), CssLength.percent(-50f))
        }
    }

    var currentScale: Float = 1.0f
        private set

    open fun menuClass(): String = ""

    abstract fun buildMenuView(menu: Container, args: List<Any?>)

    open fun onMenuController(args: List<Any?>) {}

    override fun buildPageView(args: List<Any?>) {
        val extraClass = menuClass().trim()
        if (extraClass.isNotEmpty()) {
            menuContainer.addClass(extraClass)
        }
        menuContainer.clearChildren()
        buildMenuView(menuContainer, args)
        addChild(menuContainer)
    }

    override fun onPageController(args: List<Any?>) {
        onMenuController(args)
    }

    override fun onLoadingStart() {
        super.onLoadingStart()
        menuContainer.addClass("loading")
        menuContainer.style.transform = collapsedMenuTransform()
    }

    override fun onLoadingFinished() {
        menuContainer.removeClass("loading")
        if (hasClass("created") || hasClass("destroyed")) {
            menuContainer.style.transform = collapsedMenuTransform()
        } else {
            menuContainer.style.transform = activeMenuTransform()
        }
        super.onLoadingFinished()
    }

    override fun onBeginLoadTransition(durationMs: Int) {
        super.onBeginLoadTransition(durationMs)
        menuContainer.style.update {
            transitions = transformEaseTransition(durationMs)
            transform = collapsedMenuTransform()
        }
    }

    override fun onFinishLoadTransition(durationMs: Int) {
        super.onFinishLoadTransition(durationMs)
        menuContainer.style.update {
            transitions = transformEaseTransition(durationMs)
            transform = activeMenuTransform()
        }
    }

    override fun onBeginUnloadTransition(durationMs: Int) {
        super.onBeginUnloadTransition(durationMs)
        menuContainer.style.update {
            transitions = transformEaseTransition(durationMs)
            transform = collapsedMenuTransform()
        }
    }

    override fun onBeginEnterTransition(durationMs: Int) {
        onBeginLoadTransition(durationMs)
    }

    override fun onActivateEnterTransition(durationMs: Int) {
        onFinishLoadTransition(durationMs)
    }

    override fun onBeginExitTransition(durationMs: Int) {
        onBeginUnloadTransition(durationMs)
    }

    private fun transformEaseTransition(durationMs: Int): List<CssTransitionSpec> = listOf(
        CssTransitionSpec(
            property = CssTransitionProperty.Property(CssProperty.TRANSFORM),
            duration = CssLength.ms(durationMs.toFloat()),
            timingFunction = CssTimingFunction.EASE
        )
    )

    private fun collapsedMenuTransform(): CssTransform = CssTransform.of(
        CssTransformOp.Translate(CssLength.percent(-50f), CssLength.percent(-50f)),
        CssTransformOp.Scale(0f, 0f)
    )

    private fun activeMenuTransform(): CssTransform =
        if (currentScale > 1.0f) {
            CssTransform.of(
                CssTransformOp.Translate(CssLength.percent(-50f), CssLength.percent(-50f)),
                CssTransformOp.Scale(currentScale, currentScale)
            )
        } else {
            CssTransform.translate(CssLength.percent(-50f), CssLength.percent(-50f))
        }

    override fun onResize(viewportWidth: Int, viewportHeight: Int) {
        super.onResize(viewportWidth, viewportHeight)
        if (isLoading || hasClass("destroyed") || hasClass("created")) return

        val bounds = menuContainer.getBounds()
        val fallbackW = (menuContainer.style.minWidth?.resolvePx()?.toInt() ?: 640).coerceAtLeast(1)
        val fallbackH = (menuContainer.style.minHeight?.resolvePx()?.toInt() ?: 360).coerceAtLeast(1)
        val rawW = menuContainer.style.width?.resolvePx()?.toInt() ?: bounds.width
        val rawH = menuContainer.style.height?.resolvePx()?.toInt() ?: bounds.height
        val menuW = if (rawW > 0) rawW else fallbackW
        val menuH = if (rawH > 0) rawH else fallbackH

        if (viewportWidth > menuW && viewportHeight > menuH) {
            val scaleW = viewportWidth.toFloat() / menuW.toFloat()
            val scaleH = viewportHeight.toFloat() / menuH.toFloat()
            val s = min(scaleW, scaleH) * maxViewportRatio
            if (s > 1.0f) {
                currentScale = s
                menuContainer.style.transform = CssTransform.of(
                    CssTransformOp.Translate(CssLength.percent(-50f), CssLength.percent(-50f)),
                    CssTransformOp.Scale(s, s)
                )
                return
            }
        }
        currentScale = 1.0f
        menuContainer.style.transform = CssTransform.translate(CssLength.percent(-50f), CssLength.percent(-50f))
    }
}
