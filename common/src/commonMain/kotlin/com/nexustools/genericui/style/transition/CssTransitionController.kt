package com.nexustools.genericui.style.transition

import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.AbstractContainerNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssTransform
import kotlin.math.roundToInt

/**
 * Coordinates CSS property transitions (`opacity`, `transform`, `left`, `top`, `width`, `height`,
 * `background-color`) for an [AbstractComponent] or [AbstractContainer].
 */
class CssTransitionController(
    private val owner: AbstractComponent
) {
    private class ActivePropertyTransition(
        val property: String,
        val spec: CssTransitionSpec,
        val fromFloat: Float = 0f,
        val toFloat: Float = 0f,
        val fromTransform: CssTransform = CssTransform.IDENTITY,
        val toTransform: CssTransform = CssTransform.IDENTITY,
        val fromColor: RgbaColor? = null,
        val toColor: RgbaColor? = null,
        var elapsedMs: Float = 0f,
        var nativeDispatched: Boolean = false
    ) {
        fun rawProgress(): Float {
            val activeTime = elapsedMs - spec.delayMs
            if (activeTime <= 0f) return 0f
            if (spec.durationMs <= 0f) return 1f
            return (activeTime / spec.durationMs).coerceIn(0f, 1f)
        }

        fun easedProgress(): Float = spec.timingFunction.evaluate(rawProgress())

        fun isComplete(): Boolean = elapsedMs >= (spec.delayMs + spec.durationMs)
    }

    var specs: List<CssTransitionSpec> = emptyList()
        private set

    private val activeTransitions = linkedMapOf<String, ActivePropertyTransition>()
    private var vblankWatcherId: Int = -1
    private var isDisposed: Boolean = false

    fun hasActiveSoftwareTransition(property: String): Boolean =
        activeTransitions[property]?.let { !it.nativeDispatched } == true

    fun hasActiveNativeTransition(property: String): Boolean =
        activeTransitions[property]?.nativeDispatched == true

    fun hasActiveTransition(property: String): Boolean =
        activeTransitions.containsKey(property)

    var currentFrameState: ContainerAnimationFrameState = ContainerAnimationFrameState()
        private set

    val isTransitioning: Boolean
        get() = activeTransitions.isNotEmpty()

    val activeTransitionProperties: Set<String>
        get() = activeTransitions.keys.toSet()

    var usingNativeTransitionBackend: Boolean = false
        private set

    var onTransitionFrame: ((ContainerAnimationFrameState) -> Unit)? = null
    var onTransitionFinished: (() -> Unit)? = null

    fun updateTransitionSpecs(newSpecs: List<CssTransitionSpec>) {
        specs = newSpecs
        owner.nativeImpl?.let { impl ->
            if (impl.supportsNativeTransitions()) {
                impl.configureNativeTransitions(specs)
            }
        }
    }

    fun updateTransitionCss(transitionCss: String?) {
        updateTransitionSpecs(CssTransitionSpec.parseList(transitionCss))
    }

    /**
     * Compares [previous] and [next] styles and begins CSS transitions for any changed properties
     * covered by [specs].
     */
    fun onStyleChanged(previous: ComputedStyle?, next: ComputedStyle) {
        val resolvedSpecs = next.resolveEffectiveTransitions()
        val prevResolvedSpecs = previous?.resolveEffectiveTransitions().orEmpty()
        if (resolvedSpecs.isNotEmpty() || prevResolvedSpecs.isNotEmpty()) {
            if (resolvedSpecs != specs) {
                updateTransitionSpecs(resolvedSpecs)
            }
        }
        if (specs.isEmpty() || previous == null) {
            if (specs.isEmpty() && prevResolvedSpecs.isNotEmpty() && activeTransitions.isNotEmpty()) {
                cancelAllTransitions(disposing = false)
            }
            currentFrameState = buildSteadyState(next)
            return
        }

        // Check opacity
        val prevOpacity = previous.opacity
        val nextOpacity = next.opacity
        if (prevOpacity != nextOpacity) {
            CssTransitionSpec.findMatching(specs, CssProperty.OPACITY)?.let { spec ->
                val existingOpacity = activeTransitions["opacity"]
                val startVal = if (existingOpacity != null) currentFrameState.opacity else prevOpacity
                startPropertyTransition(
                    ActivePropertyTransition(
                        property = "opacity",
                        spec = spec,
                        fromFloat = startVal,
                        toFloat = nextOpacity
                    ),
                    fromRaw = if (existingOpacity?.nativeDispatched == true) null else startVal.toString(),
                    toRaw = nextOpacity.toString()
                )
            }
        }

        // Check transform
        val prevTf = previous.transform ?: CssTransform.IDENTITY
        val nextTf = next.transform ?: CssTransform.IDENTITY
        if (prevTf != nextTf) {
            CssTransitionSpec.findMatching(specs, CssProperty.TRANSFORM)?.let { spec ->
                val startTf = if (activeTransitions.containsKey("transform")) {
                    currentFrameState.transform
                } else {
                    prevTf
                }
                if (startTf != nextTf) {
                    startPropertyTransition(
                        ActivePropertyTransition(
                            property = "transform",
                            spec = spec,
                            fromTransform = startTf,
                            toTransform = nextTf
                        ),
                        fromRaw = null,
                        toRaw = nextTf.toString()
                    )
                }
            }
        }

        // Check left, top, width, height
        checkNumericDimensionTransition("left", previous.left, next.left, currentFrameState.leftPx)
        checkNumericDimensionTransition("top", previous.top, next.top, currentFrameState.topPx)
        checkNumericDimensionTransition("width", previous.width, next.width, currentFrameState.widthPx)
        checkNumericDimensionTransition("height", previous.height, next.height, currentFrameState.heightPx)

        // Check background-color
        if (previous.backgroundColor != next.backgroundColor && previous.backgroundColor != null && next.backgroundColor != null) {
            CssTransitionSpec.findMatching(specs, CssProperty.BACKGROUND_COLOR)?.let { spec ->
                startPropertyTransition(
                    ActivePropertyTransition(
                        property = "background-color",
                        spec = spec,
                        fromColor = currentFrameState.backgroundColor ?: previous.backgroundColor,
                        toColor = next.backgroundColor
                    ),
                    fromRaw = previous.backgroundColor.toCssRgbaString(),
                    toRaw = next.backgroundColor.toCssRgbaString()
                )
            }
        }
    }

    private fun checkNumericDimensionTransition(
        property: String,
        prevLen: CssLength?,
        nextLen: CssLength?,
        currentAnimatedPx: Float?
    ) {
        if (prevLen == nextLen || (prevLen == null && nextLen == null)) return
        val spec = CssTransitionSpec.findMatching(specs, property) ?: return
        val prevNum = currentAnimatedPx ?: prevLen?.resolvePx() ?: return
        val nextNum = nextLen?.resolvePx() ?: return
        if (prevNum == nextNum) return

        startPropertyTransition(
            ActivePropertyTransition(
                property = property,
                spec = spec,
                fromFloat = prevNum,
                toFloat = nextNum
            ),
            fromRaw = "${prevNum}px",
            toRaw = "${nextNum}px"
        )
    }

    private fun startPropertyTransition(
        transition: ActivePropertyTransition,
        fromRaw: String?,
        toRaw: String
    ) {
        val wasEmpty = activeTransitions.isEmpty()
        val impl = owner.nativeImpl
        val nativeSupported = impl?.supportsNativeTransitions() == true
        usingNativeTransitionBackend = nativeSupported

        if (wasEmpty && owner is AbstractContainer) {
            (impl as? AbstractContainerNativeImpl<*>)?.enableHardwareLayerCache(true)
            owner.renderCache.ensurePrerenderedBuffer(owner)
        }

        activeTransitions[transition.property] = transition
        var completedSynchronously = false

        if (nativeSupported) {
            transition.nativeDispatched = impl.runNativeTransition(
                property = transition.property,
                fromValue = fromRaw,
                toValue = toRaw,
                spec = transition.spec,
                onComplete = {
                    if (activeTransitions[transition.property] === transition) {
                        completedSynchronously = true
                        activeTransitions.remove(transition.property)
                        if (activeTransitions.isEmpty()) {
                            completeAllTransitions()
                        }
                    }
                }
            )
        }

        recomputeCurrentFrameState(isInitialStart = true)

        if (!completedSynchronously && !isDisposed && !transition.nativeDispatched && vblankWatcherId <= 0) {
            vblankWatcherId = Animator.watchVBlank { deltaMs, _, _ ->
                owner.stepTransitions(deltaMs.toFloat())
            }
        }
    }

    fun step(deltaMs: Float) {
        if (activeTransitions.isEmpty()) return
        val safeDelta = deltaMs.coerceAtLeast(0f)

        val hadSoftwareOpacity = hasActiveSoftwareTransition("opacity")
        val completedKeys = mutableListOf<String>()
        for ((key, tr) in activeTransitions) {
            tr.elapsedMs += safeDelta
            if (tr.isComplete()) {
                completedKeys.add(key)
            }
        }

        recomputeCurrentFrameState(isInitialStart = false)

        if (hadSoftwareOpacity) {
            owner.applyAnimatedOpacityForTransition(currentFrameState.opacity)
        }

        if (owner is AbstractContainer) {
            val composited = owner.renderCache.compositeAnimatedFrame(owner, currentFrameState)
            (owner.nativeImpl as? AbstractContainerNativeImpl<*>)?.presentAnimatedBuffer(composited, currentFrameState)
        }

        onTransitionFrame?.invoke(currentFrameState)

        for (key in completedKeys) {
            activeTransitions.remove(key)
        }

        if (activeTransitions.isEmpty()) {
            completeAllTransitions()
        }
    }

    fun finishAllTransitions() {
        if (activeTransitions.isEmpty()) return
        val hadSoftwareOpacity = hasActiveSoftwareTransition("opacity")
        for (tr in activeTransitions.values) {
            tr.elapsedMs = tr.spec.delayMs + tr.spec.durationMs
        }
        recomputeCurrentFrameState(isInitialStart = false)
        if (hadSoftwareOpacity) {
            owner.applyAnimatedOpacityForTransition(currentFrameState.opacity)
        }
        activeTransitions.clear()
        completeAllTransitions()
    }

    fun cancelAllTransitions(disposing: Boolean = false) {
        if (disposing) {
            isDisposed = true
        }
        if (vblankWatcherId > 0) {
            Animator.unwatchVBlank(vblankWatcherId)
            vblankWatcherId = -1
        }
        val hadActive = activeTransitions.isNotEmpty()
        activeTransitions.clear()
        if (!disposing && hadActive && owner is AbstractContainer) {
            val containerImpl = owner.nativeImpl as? AbstractContainerNativeImpl<*>
            containerImpl?.enableHardwareLayerCache(false)
            containerImpl?.releaseAnimatedBuffer()
        }
    }

    private fun completeAllTransitions() {
        if (vblankWatcherId > 0) {
            Animator.unwatchVBlank(vblankWatcherId)
            vblankWatcherId = -1
        }
        currentFrameState = currentFrameState.copy(progress = 1.0f, isAnimating = false)
        if (owner is AbstractContainer) {
            val containerImpl = owner.nativeImpl as? AbstractContainerNativeImpl<*>
            containerImpl?.enableHardwareLayerCache(false)
            containerImpl?.releaseAnimatedBuffer()
        }
        onTransitionFinished?.invoke()
    }

    private fun recomputeCurrentFrameState(isInitialStart: Boolean) {
        val style = owner.computedStyle
        var opacity = style?.opacity ?: owner.currentOpacityInternal()
        var transform = style?.transform ?: CssTransform.IDENTITY
        var leftPx = style?.left?.resolvePx()
        var topPx = style?.top?.resolvePx()
        var widthPx = style?.width?.resolvePx() ?: owner.style.width?.resolvePx()
        var heightPx = style?.height?.resolvePx() ?: owner.style.height?.resolvePx()
        var bgColor = style?.backgroundColor
        var maxProgress = if (isInitialStart) 0f else 1f

        val bounds = owner.getBounds()
        val refW = bounds.width.toFloat()
        val refH = bounds.height.toFloat()

        for ((prop, tr) in activeTransitions) {
            val p = tr.easedProgress()
            maxProgress = p
            when (prop) {
                "opacity" -> opacity = lerp(tr.fromFloat, tr.toFloat, p)
                "transform" -> transform = tr.fromTransform.interpolateTo(tr.toTransform, p, refW, refH)
                "left" -> leftPx = lerp(tr.fromFloat, tr.toFloat, p)
                "top" -> topPx = lerp(tr.fromFloat, tr.toFloat, p)
                "width" -> widthPx = lerp(tr.fromFloat, tr.toFloat, p)
                "height" -> heightPx = lerp(tr.fromFloat, tr.toFloat, p)
                "background-color" -> {
                    val fc = tr.fromColor
                    val tc = tr.toColor
                    if (fc != null && tc != null) {
                        bgColor = RgbaColor(
                            r = lerp(fc.r.toFloat(), tc.r.toFloat(), p).roundToInt().coerceIn(0, 255),
                            g = lerp(fc.g.toFloat(), tc.g.toFloat(), p).roundToInt().coerceIn(0, 255),
                            b = lerp(fc.b.toFloat(), tc.b.toFloat(), p).roundToInt().coerceIn(0, 255),
                            a = lerp(fc.a.toFloat(), tc.a.toFloat(), p).roundToInt().coerceIn(0, 255)
                        )
                    }
                }
            }
        }

        currentFrameState = ContainerAnimationFrameState(
            opacity = opacity,
            transform = transform,
            leftPx = leftPx,
            topPx = topPx,
            widthPx = widthPx,
            heightPx = heightPx,
            backgroundColor = bgColor,
            progress = maxProgress,
            isAnimating = activeTransitions.isNotEmpty(),
            usingNativeTransition = usingNativeTransitionBackend
        )
    }

    private fun buildSteadyState(style: ComputedStyle): ContainerAnimationFrameState =
        ContainerAnimationFrameState(
            opacity = style.opacity,
            transform = style.transform ?: CssTransform.IDENTITY,
            leftPx = style.left?.resolvePx(),
            topPx = style.top?.resolvePx(),
            widthPx = style.width?.resolvePx() ?: owner.style.width?.resolvePx(),
            heightPx = style.height?.resolvePx() ?: owner.style.height?.resolvePx(),
            backgroundColor = style.backgroundColor,
            progress = 1.0f,
            isAnimating = false,
            usingNativeTransition = usingNativeTransitionBackend
        )

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)
}
