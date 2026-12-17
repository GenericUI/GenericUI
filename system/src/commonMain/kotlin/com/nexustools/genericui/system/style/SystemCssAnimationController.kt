package com.nexustools.genericui.system.style

import com.nexustools.genericui.animation.AnimationHandle
import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.enums.css.CalcFunctionKind
import com.nexustools.genericui.enums.css.CalcOperator
import com.nexustools.genericui.enums.css.CssAnimationDirection
import com.nexustools.genericui.enums.css.CssAnimationFillMode
import com.nexustools.genericui.enums.css.CssUnit
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CalcExpression
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssAnimationSpec
import com.nexustools.genericui.style.css.CssIterationCount
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssResolveContext
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.css.CssTransformOp
import com.nexustools.genericui.style.css.CssTransitionProperty
import com.nexustools.genericui.style.css.StyleSheetRegistry
import com.nexustools.genericui.style.theme.ThemeStyleSheetRegistry
import com.nexustools.genericui.style.transition.CssTimingFunction
import com.nexustools.genericui.style.transition.CssTransitionSpec
import com.nexustools.genericui.threading.PlatformReentrantLock
import com.nexustools.genericui.threading.withLock
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Runtime CSS `@keyframes` animation engine for `:system` backends, driven strictly by
 * [Animator.animateFloat] (finite animations) and [Animator.watchVBlank] (infinite animations)
 * with zero background sleep threads or ad-hoc timers.
 */
object SystemCssAnimationController {

    private data class ParsedStop(
        val offset: Float,
        val declarations: Map<String, String>
    )

    private data class ComponentAnimationTrack(
        val component: AbstractComponent,
        var spec: CssAnimationSpec,
        val signature: String,
        val stops: List<ParsedStop>,
        var baseStyleSnapshot: ComputedStyle,
        var generation: Long = 0L,
        var elapsedActiveMs: Float = 0f,
        var delayRemainingMs: Float = 0f,
        var handle: AnimationHandle? = null,
        var vblankWatcherId: Int? = null,
        var finished: Boolean = false,
        val transitionProperty: String? = null,
        val transitionTargetValue: String? = null
    ) {
        val isTransitionTrack: Boolean
            get() = transitionProperty != null || spec.name.startsWith("__transition_")
    }

    private val trackLock = PlatformReentrantLock()
    private val activeTracksByComponent = linkedMapOf<AbstractComponent, MutableList<ComponentAnimationTrack>>()
    private var hooksInstalled: Boolean = false

    private val LAYOUT_TRANSITION_PROPERTIES = listOf(
        "width",
        "max-width",
        "min-width",
        "height",
        "max-height",
        "min-height",
        "margin-left",
        "margin-right",
        "margin-top",
        "margin-bottom",
        "left",
        "top",
        "right",
        "bottom"
    )

    init {
        ensureInstalled()
    }

    fun ensureInstalled() {
        if (hooksInstalled && AbstractComponent.systemCssAnimationHook != null) return
        hooksInstalled = true
        AbstractComponent.systemCssAnimationHook = { component, previous, current, sheet ->
            onComputedStyleApplied(component, previous, current, sheet)
        }
        AbstractComponent.systemCssAnimationDisposeHook = { component ->
            cancelForComponent(component)
        }
    }

    fun clear() {
        val entries = trackLock.withLock {
            val flattened = activeTracksByComponent.values.flatten()
            activeTracksByComponent.clear()
            flattened
        }
        for (track in entries) {
            stopTrackHandles(track)
        }
    }

    fun activeTrackCount(): Int = trackLock.withLock {
        activeTracksByComponent.values.sumOf { tracks ->
            tracks.count { !it.finished }
        }
    }

    fun cancelForComponent(component: AbstractComponent) {
        val removed = trackLock.withLock {
            activeTracksByComponent.remove(component)?.toList()
        } ?: return
        for (track in removed) {
            stopTrackHandles(track)
        }
    }

    fun onComputedStyleApplied(
        component: AbstractComponent,
        previous: ComputedStyle?,
        current: ComputedStyle,
        sheet: CssStyleSheet?
    ): ComputedStyle? {
        if (component.isDisposed) {
            cancelForComponent(component)
            return null
        }

        val resolvedSpecs = current.resolveEffectiveAnimations()
        if (resolvedSpecs.isEmpty()) {
            val sameTransitionBase = trackLock.withLock {
                val existingList = activeTracksByComponent[component]
                val transitionBase = existingList
                    ?.takeIf { list -> list.isNotEmpty() && list.all { it.isTransitionTrack } }
                    ?.firstOrNull()
                    ?.baseStyleSnapshot
                transitionBase === current
            }
            if (sameTransitionBase) {
                return null
            }
            if (previous == null) {
                cancelForComponent(component)
                return null
            }
            return reconcileTransitionTracks(
                component = component,
                previous = previous,
                current = current,
                transSpecs = current.resolveEffectiveTransitions()
            )
        }

        var matchedSnapshot: ComputedStyle? = null
        var matched = false
        val toPause = mutableListOf<ComponentAnimationTrack>()
        val toStart = mutableListOf<ComponentAnimationTrack>()

        trackLock.withLock {
            val existing = activeTracksByComponent[component]
            if (existing != null &&
                existing.size == resolvedSpecs.size &&
                existing.indices.all { idx -> specsMatchIgnoringPlayState(existing[idx].spec, resolvedSpecs[idx]) }
            ) {
                matched = true
                val currentGeneration = component.computedStyleGeneration
                for (idx in resolvedSpecs.indices) {
                    val track = existing[idx]
                    val nextSpec = resolvedSpecs[idx]
                    track.baseStyleSnapshot = current
                    track.generation = currentGeneration
                    if (track.spec.playState != nextSpec.playState) {
                        track.spec = nextSpec
                        if (nextSpec.isPaused) {
                            toPause.add(track)
                        } else if (!track.finished) {
                            toStart.add(track)
                        }
                    }
                }
                matchedSnapshot = buildTracksFrameLocked(existing, current)
            }
        }

        if (matched) {
            for (track in toPause) {
                stopTrackHandles(track)
            }
            for (track in toStart) {
                startTrackDriver(track)
            }
            return matchedSnapshot
        }

        cancelForComponent(component)
        val currentGeneration = component.computedStyleGeneration
        val newTracks = mutableListOf<ComponentAnimationTrack>()
        for (spec in resolvedSpecs) {
            val rawFrames = findKeyframesFor(spec.name, sheet) ?: continue
            val stops = parseKeyframeStops(rawFrames)
            if (stops.isEmpty()) continue
            val initialDelay = if (spec.delayMs < 0f) 0f else spec.delayMs
            val initialElapsed = if (spec.delayMs < 0f) -spec.delayMs else 0f
            val finishedImmediately = spec.durationMs <= 0f || finiteIterationCount(spec) == 0f
            val track = ComponentAnimationTrack(
                component = component,
                spec = spec,
                signature = "${spec.name}:${spec.durationMs}:${spec.iterationCount}:${spec.direction}:${spec.fillMode}:${spec.delayMs}",
                stops = stops,
                baseStyleSnapshot = current,
                generation = currentGeneration,
                elapsedActiveMs = initialElapsed,
                delayRemainingMs = initialDelay,
                finished = finishedImmediately
            )
            newTracks.add(track)
        }
        if (newTracks.isEmpty()) return null

        val initialSnapshot = trackLock.withLock {
            activeTracksByComponent[component] = newTracks
            buildTracksFrameLocked(newTracks, current)
        }
        for (track in newTracks) {
            if (!track.spec.isPaused && !track.finished) {
                startTrackDriver(track)
            }
        }
        return initialSnapshot
    }

    private fun specsMatchIgnoringPlayState(a: CssAnimationSpec, b: CssAnimationSpec): Boolean {
        return a.name == b.name &&
            a.durationMs == b.durationMs &&
            a.delayMs == b.delayMs &&
            a.iterationCount == b.iterationCount &&
            a.direction == b.direction &&
            a.fillMode == b.fillMode &&
            a.timingFunction == b.timingFunction
    }

    private fun formatInterpolableLengthForTransition(length: CssLength?): String? {
        if (length == null) return null
        if (length.calc == null) {
            when (length.unit) {
                CssUnit.AUTO,
                CssUnit.NONE,
                CssUnit.NORMAL,
                CssUnit.MIN_CONTENT,
                CssUnit.MAX_CONTENT,
                CssUnit.FIT_CONTENT -> return null
                else -> {}
            }
        }
        return formatLengthForAnimation(length)
    }

    private fun resolveTransitionPropertyValueString(prop: String, style: ComputedStyle): String? = when (prop) {
        "opacity" -> style.opacity.toString()
        "width" -> formatInterpolableLengthForTransition(style.width)
        "height" -> formatInterpolableLengthForTransition(style.height)
        "min-width" -> formatInterpolableLengthForTransition(style.minWidth)
        "min-height" -> formatInterpolableLengthForTransition(style.minHeight)
        "max-width" -> formatInterpolableLengthForTransition(style.maxWidth)
        "max-height" -> formatInterpolableLengthForTransition(style.maxHeight)
        "left" -> formatInterpolableLengthForTransition(style.left)
        "top" -> formatInterpolableLengthForTransition(style.top)
        "right" -> formatInterpolableLengthForTransition(style.right)
        "bottom" -> formatInterpolableLengthForTransition(style.bottom)
        "margin-left" -> formatInterpolableLengthForTransition(style.marginLeft)
        "margin-right" -> formatInterpolableLengthForTransition(style.marginRight)
        "margin-top" -> formatInterpolableLengthForTransition(style.marginTop)
        "margin-bottom" -> formatInterpolableLengthForTransition(style.marginBottom)
        else -> null
    }

    private fun createTransitionTrack(
        component: AbstractComponent,
        prop: String,
        spec: CssTransitionSpec,
        fromValue: String,
        toValue: String,
        current: ComputedStyle
    ): ComponentAnimationTrack = ComponentAnimationTrack(
        component = component,
        spec = CssAnimationSpec(
            name = "__transition_$prop",
            duration = CssLength.ms(spec.durationMs),
            timingFunction = spec.timingFunction,
            delay = CssLength.ms(spec.delayMs),
            iterationCount = CssIterationCount.ONCE,
            direction = CssAnimationDirection.NORMAL,
            fillMode = CssAnimationFillMode.NONE
        ),
        signature = "__transition:$prop:${spec.durationMs}:${spec.delayMs}",
        stops = listOf(
            ParsedStop(0f, mapOf(prop to fromValue)),
            ParsedStop(1f, mapOf(prop to toValue))
        ),
        baseStyleSnapshot = current,
        elapsedActiveMs = 0f,
        delayRemainingMs = spec.delayMs.coerceAtLeast(0f),
        transitionProperty = prop,
        transitionTargetValue = toValue
    )

    private fun reconcileTransitionTracks(
        component: AbstractComponent,
        previous: ComputedStyle,
        current: ComputedStyle,
        transSpecs: List<CssTransitionSpec>
    ): ComputedStyle? {
        val survivingTracks = mutableListOf<ComponentAnimationTrack>()
        val tracksToCancel = mutableListOf<ComponentAnimationTrack>()
        val preservedProps = linkedSetOf<String>()
        var hadActiveKeyframeAnim = false
        val currentGeneration = component.computedStyleGeneration

        trackLock.withLock {
            val existingList = activeTracksByComponent[component]
            if (existingList != null) {
                for (track in existingList) {
                    if (!track.isTransitionTrack) {
                        if (!track.finished) {
                            hadActiveKeyframeAnim = true
                        }
                        track.finished = true
                        tracksToCancel.add(track)
                        continue
                    }
                    val prop = track.transitionProperty
                    if (track.finished || prop == null) {
                        track.finished = true
                        tracksToCancel.add(track)
                        continue
                    }
                    val matchingSpec = CssTransitionSpec.findMatching(transSpecs, prop)?.takeIf { it.durationMs > 0f }
                    val nextTarget = resolveTransitionPropertyValueString(prop, current)
                    if (matchingSpec != null && nextTarget != null && nextTarget == track.transitionTargetValue) {
                        track.baseStyleSnapshot = current
                        track.generation = currentGeneration
                        survivingTracks.add(track)
                        preservedProps.add(prop)
                    } else {
                        track.finished = true
                        tracksToCancel.add(track)
                    }
                }
                if (survivingTracks.isEmpty()) {
                    activeTracksByComponent.remove(component)
                }
            }
        }

        val newTracks = mutableListOf<ComponentAnimationTrack>()
        if (transSpecs.isNotEmpty()) {
            for (prop in LAYOUT_TRANSITION_PROPERTIES) {
                if (prop in preservedProps) continue
                val spec = CssTransitionSpec.findMatching(transSpecs, prop) ?: continue
                if (spec.durationMs <= 0f) continue
                val fromStr = resolveTransitionPropertyValueString(prop, previous) ?: continue
                val toStr = resolveTransitionPropertyValueString(prop, current) ?: continue
                if (fromStr == toStr) continue
                newTracks.add(
                    createTransitionTrack(
                        component = component,
                        prop = prop,
                        spec = spec,
                        fromValue = fromStr,
                        toValue = toStr,
                        current = current
                    )
                )
            }
            val hasLayoutTransition = survivingTracks.any { it.transitionProperty in LAYOUT_TRANSITION_PROPERTIES } ||
                newTracks.any { it.transitionProperty in LAYOUT_TRANSITION_PROPERTIES }
            if ("opacity" !in preservedProps &&
                !component.transitionController.hasActiveNativeTransition("opacity") &&
                (hasLayoutTransition || hadActiveKeyframeAnim || !component.transitionController.hasActiveSoftwareTransition("opacity"))
            ) {
                CssTransitionSpec.findMatching(transSpecs, "opacity")?.takeIf { it.durationMs > 0f }?.let { spec ->
                    if (hasLayoutTransition || spec.property == CssTransitionProperty.Property(CssProperty.OPACITY)) {
                        val fromOp = resolveTransitionPropertyValueString("opacity", previous)
                        val toOp = resolveTransitionPropertyValueString("opacity", current)
                        if (fromOp != null && toOp != null && fromOp != toOp) {
                            newTracks.add(
                                createTransitionTrack(
                                    component = component,
                                    prop = "opacity",
                                    spec = spec,
                                    fromValue = fromOp,
                                    toValue = toOp,
                                    current = current
                                )
                            )
                        }
                    }
                }
            }
        }

        val snapshot = trackLock.withLock {
            val allActive = ArrayList<ComponentAnimationTrack>(survivingTracks.size + newTracks.size)
            allActive.addAll(survivingTracks)
            allActive.addAll(newTracks)
            if (allActive.isEmpty()) {
                activeTracksByComponent.remove(component)
                null
            } else {
                for (track in allActive) {
                    track.baseStyleSnapshot = current
                    track.generation = currentGeneration
                }
                activeTracksByComponent[component] = allActive
                buildTracksFrameLocked(allActive, current)
            }
        }

        for (track in tracksToCancel) {
            stopTrackHandles(track)
        }
        for (track in newTracks) {
            if (!track.finished) {
                startTrackDriver(track)
            }
        }
        return snapshot
    }

    private fun stopTrackHandles(track: ComponentAnimationTrack) {
        val (handle, watcherId) = trackLock.withLock {
            val h = track.handle
            val w = track.vblankWatcherId
            track.handle = null
            track.vblankWatcherId = null
            h to w
        }
        handle?.cancel()
        watcherId?.let { Animator.unwatchVBlank(it) }
    }

    private fun startTrackDriver(track: ComponentAnimationTrack) {
        val spec = trackLock.withLock {
            if (track.component.isDisposed || track.finished || track.spec.isPaused) return
            if (track.spec.durationMs <= 0f || finiteIterationCount(track.spec) == 0f) {
                track.finished = true
                return
            }
            track.spec
        }

        if (spec.isInfinite) {
            val watcherId = Animator.watchVBlank { deltaMs, _, _ ->
                var shouldStop = false
                val frameWithGen = trackLock.withLock {
                    val curSpec = track.spec
                    val activeList = activeTracksByComponent[track.component]
                    if (track.component.isDisposed ||
                        track.finished ||
                        curSpec.isPaused ||
                        activeList == null ||
                        track !in activeList ||
                        track.generation != track.component.computedStyleGeneration
                    ) {
                        shouldStop = true
                        return@withLock null
                    }
                    var dt = deltaMs.toFloat().coerceAtLeast(0f)
                    if (track.delayRemainingMs > 0f) {
                        val consumed = minOf(dt, track.delayRemainingMs)
                        track.delayRemainingMs -= consumed
                        dt -= consumed
                    }
                    if (dt > 0f || track.delayRemainingMs <= 0f) {
                        track.elapsedActiveMs += dt
                        val cyclePos = track.elapsedActiveMs / curSpec.durationMs
                        val iterIndex = floor(cyclePos.toDouble()).toInt().coerceAtLeast(0)
                        val iterFraction = (cyclePos - iterIndex).coerceIn(0f, 1f)
                        val directed = applyDirection(iterFraction, iterIndex, curSpec.direction)
                        val eased = curSpec.timingFunction.evaluate(directed)
                        buildTracksFrameLocked(activeList, track.baseStyleSnapshot, track, eased)?.let {
                            it to track.generation
                        }
                    } else {
                        null
                    }
                }
                if (shouldStop) {
                    stopTrackHandles(track)
                    return@watchVBlank
                }
                if (frameWithGen != null) {
                    val (frameToApply, trackGen) = frameWithGen
                    track.component.applyCssAnimationFrameInternal(frameToApply, expectedGeneration = trackGen)
                }
            }
            val cancelImmediately = trackLock.withLock {
                val activeList = activeTracksByComponent[track.component]
                val stillActive = !track.finished && !track.component.isDisposed && !track.spec.isPaused &&
                    activeList != null && track in activeList
                if (stillActive) {
                    track.vblankWatcherId = watcherId
                    false
                } else {
                    true
                }
            }
            if (cancelImmediately) {
                Animator.unwatchVBlank(watcherId)
            }
        } else {
            val (totalMs, startElapsed, delayMsInt, animSpanMs) = trackLock.withLock {
                val curSpec = track.spec
                val ic = finiteIterationCount(curSpec).let { if (it.isFinite()) it else 1f }
                val total = (curSpec.durationMs * ic).coerceAtLeast(1f)
                val remaining = (total - track.elapsedActiveMs).coerceAtLeast(1f)
                val delayInt = track.delayRemainingMs.roundToInt().coerceAtLeast(0)
                val spanInt = remaining.roundToInt().coerceAtLeast(1)
                TrackTimingArgs(total, track.elapsedActiveMs, delayInt, spanInt)
            }

            val handle = Animator.animateFloat(
                from = 0f,
                to = 1f,
                durationMs = animSpanMs,
                delayMs = delayMsInt,
                timingFunction = CssTimingFunction.LINEAR,
                target = track.component.nativeImpl,
                onUpdate = { linearProgress ->
                    val frameWithGen = trackLock.withLock {
                        val curSpec = track.spec
                        val activeList = activeTracksByComponent[track.component]
                        if (track.component.isDisposed ||
                            track.finished ||
                            curSpec.isPaused ||
                            activeList == null ||
                            track !in activeList ||
                            track.generation != track.component.computedStyleGeneration
                        ) {
                            return@withLock null
                        }
                        track.delayRemainingMs = 0f
                        val curTotalElapsed = startElapsed + (totalMs - startElapsed) * linearProgress.coerceIn(0f, 1f)
                        track.elapsedActiveMs = curTotalElapsed
                        val eased = evaluateActiveProgress(curTotalElapsed, curSpec)
                        buildTracksFrameLocked(activeList, track.baseStyleSnapshot, track, eased)?.let {
                            it to track.generation
                        }
                    }
                    if (frameWithGen != null) {
                        val (frameToApply, trackGen) = frameWithGen
                        track.component.applyCssAnimationFrameInternal(frameToApply, expectedGeneration = trackGen)
                    }
                },
                onComplete = { cancelled ->
                    val frameWithGen = trackLock.withLock {
                        if (track.finished) return@withLock null
                        if (cancelled && track.spec.isPaused) {
                            track.handle = null
                            return@withLock null
                        }
                        track.finished = true
                        track.handle = null
                        if (track.component.isDisposed) return@withLock null
                        val activeList = activeTracksByComponent[track.component]
                        if (activeList == null || track !in activeList) return@withLock null
                        if (track.generation != track.component.computedStyleGeneration) return@withLock null
                        val curSpec = track.spec
                        val keepForwards = curSpec.fillMode == CssAnimationFillMode.FORWARDS ||
                            curSpec.fillMode == CssAnimationFillMode.BOTH
                        val settledFrame = if (keepForwards) {
                            val eased = evaluateFinalProgress(curSpec)
                            buildTracksFrameLocked(activeList, track.baseStyleSnapshot, track, eased)
                        } else {
                            val base = track.baseStyleSnapshot
                            activeList.remove(track)
                            if (activeList.isEmpty()) {
                                activeTracksByComponent.remove(track.component)
                                base
                            } else {
                                buildTracksFrameLocked(activeList, base) ?: base
                            }
                        }
                        settledFrame?.let { it to track.generation }
                    }
                    if (frameWithGen != null) {
                        val (frameToApply, trackGen) = frameWithGen
                        track.component.applyCssAnimationFrameInternal(frameToApply, expectedGeneration = trackGen)
                    }
                }
            )
            val cancelImmediately = trackLock.withLock {
                val activeList = activeTracksByComponent[track.component]
                val stillActive = !track.finished && !track.component.isDisposed && !track.spec.isPaused &&
                    activeList != null && track in activeList
                if (stillActive) {
                    track.handle = handle
                    false
                } else {
                    true
                }
            }
            if (cancelImmediately) {
                handle.cancel()
            }
        }
    }

    private data class TrackTimingArgs(
        val totalMs: Float,
        val startElapsed: Float,
        val delayMsInt: Int,
        val animSpanMs: Int
    )

    private fun finiteIterationCount(spec: CssAnimationSpec): Float = when (val ic = spec.iterationCount) {
        is CssIterationCount.Finite -> ic.count
        CssIterationCount.Infinite -> Float.POSITIVE_INFINITY
    }

    private fun evaluateActiveProgress(elapsedMs: Float, spec: CssAnimationSpec): Float {
        if (spec.durationMs <= 0f) return spec.timingFunction.evaluate(applyDirection(1f, 0, spec.direction))
        val ic = finiteIterationCount(spec)
        val cyclePos = if (spec.isInfinite) {
            elapsedMs / spec.durationMs
        } else {
            (elapsedMs / spec.durationMs).coerceIn(0f, ic)
        }
        val rawIndex = floor(cyclePos.toDouble()).toInt().coerceAtLeast(0)
        val atExactEnd = !spec.isInfinite && kotlin.math.abs(cyclePos - ic) < 1e-4f
        val iterIndex = if (atExactEnd && cyclePos > 0f && cyclePos == floor(cyclePos.toDouble()).toFloat()) {
            (rawIndex - 1).coerceAtLeast(0)
        } else {
            rawIndex
        }
        val iterFraction = if (atExactEnd && cyclePos == floor(cyclePos.toDouble()).toFloat() && cyclePos > 0f) {
            1f
        } else {
            (cyclePos - iterIndex).coerceIn(0f, 1f)
        }
        val directed = applyDirection(iterFraction, iterIndex, spec.direction)
        return spec.timingFunction.evaluate(directed)
    }

    private fun evaluateFinalProgress(spec: CssAnimationSpec): Float {
        val ic = finiteIterationCount(spec)
        val finalIterIndex = if (ic > 0f && !spec.isInfinite) {
            (kotlin.math.ceil(ic.toDouble()).toInt() - 1).coerceAtLeast(0)
        } else {
            0
        }
        val frac = if (ic.isFinite()) ic - floor(ic.toDouble()).toFloat() else 0f
        val endIterT = if (spec.durationMs <= 0f || ic == 0f || frac <= 1e-4f) 1f else frac
        val directed = applyDirection(endIterT, finalIterIndex, spec.direction)
        return spec.timingFunction.evaluate(directed)
    }

    private fun evaluateTrackEasedT(track: ComponentAnimationTrack): Float? {
        val spec = track.spec
        val hasBackwards = spec.fillMode == CssAnimationFillMode.BACKWARDS || spec.fillMode == CssAnimationFillMode.BOTH
        val hasForwards = spec.fillMode == CssAnimationFillMode.FORWARDS || spec.fillMode == CssAnimationFillMode.BOTH
        if (track.delayRemainingMs > 0f && track.elapsedActiveMs <= 0f && !hasBackwards) {
            return null
        }
        if (spec.durationMs <= 0f || finiteIterationCount(spec) == 0f || (track.finished && !spec.isInfinite)) {
            return if (hasForwards) evaluateFinalProgress(spec) else null
        }
        return evaluateActiveProgress(track.elapsedActiveMs, spec)
    }

    private fun buildTracksFrameLocked(
        tracks: List<ComponentAnimationTrack>,
        base: ComputedStyle,
        overrideTrack: ComponentAnimationTrack? = null,
        overrideEasedT: Float? = null
    ): ComputedStyle? {
        var acc: ComputedStyle? = null
        for (track in tracks) {
            val easedT = if (track === overrideTrack && overrideEasedT != null) {
                overrideEasedT
            } else {
                evaluateTrackEasedT(track)
            } ?: continue
            acc = evaluateStopsAt(track.stops, easedT.coerceIn(0f, 1f), acc ?: base)
        }
        return acc
    }

    private fun applyDirection(iterFraction: Float, iterationIndex: Int, direction: CssAnimationDirection): Float {
        val f = iterFraction.coerceIn(0f, 1f)
        return when (direction) {
            CssAnimationDirection.REVERSE -> 1f - f
            CssAnimationDirection.ALTERNATE -> if (iterationIndex % 2 == 1) 1f - f else f
            CssAnimationDirection.ALTERNATE_REVERSE -> if (iterationIndex % 2 == 0) 1f - f else f
            CssAnimationDirection.NORMAL -> f
        }
    }

    private fun findKeyframesFor(name: String, primarySheet: CssStyleSheet?): Map<String, Map<String, String>>? {
        primarySheet?.keyframes?.get(name)?.let { return it }
        if (primarySheet != null) {
            for (child in primarySheet.composedSheets) {
                child.keyframes[name]?.let { return it }
            }
        }
        for (sheet in BlinkStyleEngine.getActiveStyleSheets()) {
            sheet.keyframes[name]?.let { return it }
            sheet.styleSheet.keyframes[name]?.let { return it }
        }
        for (themeSheet in ThemeStyleSheetRegistry.getCompiledThemeStyleSheets()) {
            themeSheet.keyframes[name]?.let { return it }
        }
        for (precompiled in StyleSheetRegistry.all()) {
            precompiled.keyframes[name]?.let { return it }
            precompiled.styleSheet.keyframes[name]?.let { return it }
        }
        return null
    }

    private fun parseKeyframeStops(rawFrames: Map<String, Map<String, String>>): List<ParsedStop> {
        val byOffset = linkedMapOf<Float, MutableMap<String, String>>()
        for ((selector, decls) in rawFrames) {
            for (part in selector.split(',')) {
                val offset = parseKeyframeOffset(part) ?: continue
                val targetMap = byOffset.getOrPut(offset) { linkedMapOf() }
                for ((k, v) in decls) {
                    targetMap[k.trim().lowercase()] = v.trim()
                }
            }
        }
        return byOffset.entries
            .sortedBy { it.key }
            .map { ParsedStop(offset = it.key, declarations = it.value) }
    }

    private fun parseKeyframeOffset(token: String): Float? {
        val lower = token.trim().lowercase()
        return when {
            lower == "from" -> 0f
            lower == "to" -> 1f
            lower.endsWith("%") -> {
                val num = lower.removeSuffix("%").trim().toFloatOrNull() ?: return null
                (num / 100f).coerceIn(0f, 1f)
            }
            else -> null
        }
    }

    private fun evaluateStopsAt(
        stops: List<ParsedStop>,
        progress: Float,
        base: ComputedStyle
    ): ComputedStyle {
        if (stops.isEmpty()) return base
        val t = progress.coerceIn(0f, 1f)

        val animatedProps = linkedSetOf<String>()
        for (stop in stops) {
            animatedProps.addAll(stop.declarations.keys)
        }
        if (animatedProps.isEmpty()) return base

        var result = base
        for (prop in animatedProps) {
            var before: Pair<Float, String>? = null
            var after: Pair<Float, String>? = null
            for (stop in stops) {
                val rawVal = stop.declarations[prop] ?: continue
                if (stop.offset <= t) {
                    before = stop.offset to rawVal
                }
                if (stop.offset >= t && after == null) {
                    after = stop.offset to rawVal
                }
            }
            val baseValStr = resolveBasePropertyValueString(prop, base)
            val startPair = before ?: (0f to (baseValStr ?: after?.second ?: continue))
            val endPair = after ?: (1f to (baseValStr ?: startPair.second))
            val span = (endPair.first - startPair.first)
            val localT = if (span <= 1e-5f) {
                if (t >= endPair.first) 1f else 0f
            } else {
                ((t - startPair.first) / span).coerceIn(0f, 1f)
            }
            result = applyInterpolatedProperty(result, prop, startPair.second, endPair.second, localT)
        }
        return result
    }

    private fun resolveBasePropertyValueString(prop: String, base: ComputedStyle): String? = when (prop) {
        "opacity" -> base.opacity.toString()
        "transform" -> base.transform?.let(::formatTransformForAnimation) ?: "none"
        "width" -> base.width?.let(::formatLengthForAnimation) ?: "0px"
        "height" -> base.height?.let(::formatLengthForAnimation) ?: "0px"
        "min-width" -> base.minWidth?.let(::formatLengthForAnimation) ?: "0px"
        "min-height" -> base.minHeight?.let(::formatLengthForAnimation) ?: "0px"
        "max-width" -> base.maxWidth?.let(::formatLengthForAnimation)
        "max-height" -> base.maxHeight?.let(::formatLengthForAnimation)
        "left" -> base.left?.let(::formatLengthForAnimation) ?: "0px"
        "top" -> base.top?.let(::formatLengthForAnimation) ?: "0px"
        "right" -> base.right?.let(::formatLengthForAnimation)
        "bottom" -> base.bottom?.let(::formatLengthForAnimation)
        "margin-left" -> base.marginLeft?.let(::formatLengthForAnimation) ?: "0px"
        "margin-right" -> base.marginRight?.let(::formatLengthForAnimation) ?: "0px"
        "margin-top" -> base.marginTop?.let(::formatLengthForAnimation) ?: "0px"
        "margin-bottom" -> base.marginBottom?.let(::formatLengthForAnimation) ?: "0px"
        "background-color" -> base.backgroundColor?.toCssRgbaString() ?: RgbaColor.TRANSPARENT.toCssRgbaString()
        "color" -> base.textColor?.toCssRgbaString()
        "border-color" -> base.borderColor?.toCssRgbaString() ?: RgbaColor.TRANSPARENT.toCssRgbaString()
        else -> null
    }

    private fun formatCalcInnerForAnimation(expr: CalcExpression): String = when (expr) {
        is CalcExpression.Literal -> formatLengthForAnimation(expr.length)
        is CalcExpression.BinaryOp -> {
            val opSym = when (expr.op) {
                CalcOperator.ADD -> "+"
                CalcOperator.SUBTRACT -> "-"
                CalcOperator.MULTIPLY -> "*"
                CalcOperator.DIVIDE -> "/"
            }
            "(${formatCalcInnerForAnimation(expr.left)} $opSym ${formatCalcInnerForAnimation(expr.right)})"
        }
        is CalcExpression.Func -> {
            val fnName = when (expr.fn) {
                CalcFunctionKind.MIN -> "min"
                CalcFunctionKind.MAX -> "max"
                CalcFunctionKind.CLAMP -> "clamp"
            }
            "$fnName(${expr.args.joinToString(", ") { formatCalcInnerForAnimation(it) }})"
        }
    }

    private fun formatLengthForAnimation(length: CssLength): String {
        val calcExpr = length.calc
        if (calcExpr != null) {
            return when (calcExpr) {
                is CalcExpression.Literal -> formatLengthForAnimation(calcExpr.length)
                is CalcExpression.Func -> formatCalcInnerForAnimation(calcExpr)
                is CalcExpression.BinaryOp -> "calc(${formatCalcInnerForAnimation(calcExpr)})"
            }
        }
        return when (length.unit) {
            CssUnit.AUTO -> "auto"
            CssUnit.NONE -> "none"
            CssUnit.NORMAL -> "normal"
            CssUnit.MIN_CONTENT -> "min-content"
            CssUnit.MAX_CONTENT -> "max-content"
            CssUnit.FIT_CONTENT -> "fit-content"
            CssUnit.NUMBER -> length.value.toString()
            else -> "${length.value}${length.unit.symbol}"
        }
    }

    private fun formatTransformForAnimation(transform: CssTransform): String {
        if (transform.operations.isEmpty()) return "none"
        return transform.operations.joinToString(" ") { op ->
            when (op) {
                is CssTransformOp.Translate ->
                    "translate(${formatLengthForAnimation(op.x)}, ${formatLengthForAnimation(op.y)})"
                is CssTransformOp.Scale -> "scale(${op.x}, ${op.y})"
                is CssTransformOp.Rotate -> "rotate(${formatLengthForAnimation(op.angle)})"
                is CssTransformOp.Skew ->
                    "skew(${formatLengthForAnimation(op.x)}, ${formatLengthForAnimation(op.y)})"
                is CssTransformOp.Matrix ->
                    "matrix(${op.a}, ${op.b}, ${op.c}, ${op.d}, ${op.e}, ${op.f})"
            }
        }
    }

    private fun applyInterpolatedProperty(
        style: ComputedStyle,
        prop: String,
        fromRaw: String,
        toRaw: String,
        localT: Float
    ): ComputedStyle = when (prop) {
        "opacity" -> {
            val fromVal = fromRaw.toFloatOrNull() ?: style.opacity
            val toVal = toRaw.toFloatOrNull() ?: fromVal
            val interp = (fromVal + (toVal - fromVal) * localT).coerceIn(0f, 1f)
            style.copy(opacity = interp)
        }
        "transform" -> {
            val fromTf = CssTransform.parse(fromRaw) ?: CssTransform.IDENTITY
            val toTf = CssTransform.parse(toRaw) ?: CssTransform.IDENTITY
            val interp = fromTf.interpolateTo(toTf, localT)
            style.copy(transform = interp)
        }
        "width" -> style.copy(width = interpolateCssLength(fromRaw, toRaw, localT))
        "height" -> style.copy(height = interpolateCssLength(fromRaw, toRaw, localT))
        "min-width" -> style.copy(minWidth = interpolateCssLength(fromRaw, toRaw, localT))
        "min-height" -> style.copy(minHeight = interpolateCssLength(fromRaw, toRaw, localT))
        "max-width" -> style.copy(maxWidth = interpolateCssLength(fromRaw, toRaw, localT))
        "max-height" -> style.copy(maxHeight = interpolateCssLength(fromRaw, toRaw, localT))
        "left" -> style.copy(left = interpolateCssLength(fromRaw, toRaw, localT))
        "top" -> style.copy(top = interpolateCssLength(fromRaw, toRaw, localT))
        "right" -> style.copy(right = interpolateCssLength(fromRaw, toRaw, localT))
        "bottom" -> style.copy(bottom = interpolateCssLength(fromRaw, toRaw, localT))
        "margin-left" -> style.copy(marginLeft = interpolateCssLength(fromRaw, toRaw, localT))
        "margin-right" -> style.copy(marginRight = interpolateCssLength(fromRaw, toRaw, localT))
        "margin-top" -> style.copy(marginTop = interpolateCssLength(fromRaw, toRaw, localT))
        "margin-bottom" -> style.copy(marginBottom = interpolateCssLength(fromRaw, toRaw, localT))
        "background-color", "background" -> {
            val fromCol = RgbaColor.fromCss(fromRaw) ?: RgbaColor.TRANSPARENT
            val toCol = RgbaColor.fromCss(toRaw) ?: fromCol
            style.copy(backgroundColor = interpolateRgba(fromCol, toCol, localT))
        }
        "color" -> {
            val fromCol = RgbaColor.fromCss(fromRaw)
            val toCol = RgbaColor.fromCss(toRaw)
            if (fromCol != null && toCol != null) {
                style.copy(textColor = interpolateRgba(fromCol, toCol, localT))
            } else style
        }
        "border-color" -> {
            val fromCol = RgbaColor.fromCss(fromRaw) ?: RgbaColor.TRANSPARENT
            val toCol = RgbaColor.fromCss(toRaw) ?: fromCol
            style.copy(borderColor = interpolateRgba(fromCol, toCol, localT))
        }
        else -> style
    }

    private fun interpolateCssLength(fromRaw: String, toRaw: String, t: Float): CssLength? {
        val fromLen = CssLength.parse(fromRaw)
        val toLen = CssLength.parse(toRaw)
        if (fromLen == null || toLen == null) return if (t < 0.5f) fromLen else toLen
        if (fromLen.calc == null && toLen.calc == null &&
            (fromLen.unit == toLen.unit || fromLen.value == 0f || toLen.value == 0f)
        ) {
            val targetUnit = if (toLen.value != 0f) toLen.unit else fromLen.unit
            val v = fromLen.value + (toLen.value - fromLen.value) * t
            return CssLength(v, targetUnit)
        }
        val ctx = CssResolveContext()
        val fromPx = fromLen.resolvePx(ctx) ?: return if (t < 0.5f) fromLen else toLen
        val toPx = toLen.resolvePx(ctx) ?: return if (t < 0.5f) fromLen else toLen
        val px = fromPx + (toPx - fromPx) * t
        return CssLength.px(px)
    }

    private fun interpolateRgba(from: RgbaColor, to: RgbaColor, t: Float): RgbaColor = RgbaColor(
        r = (from.r + (to.r - from.r) * t).roundToInt().coerceIn(0, 255),
        g = (from.g + (to.g - from.g) * t).roundToInt().coerceIn(0, 255),
        b = (from.b + (to.b - from.b) * t).roundToInt().coerceIn(0, 255),
        a = (from.a + (to.a - from.a) * t).roundToInt().coerceIn(0, 255)
    )
}
