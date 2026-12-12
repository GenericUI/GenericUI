package com.nexustools.genericui.animation

import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.tabs.TabContainer
import com.nexustools.genericui.nativeimpl.system.DefaultAnimationNativeImpl
import com.nexustools.genericui.style.transition.CssTimingFunction
import kotlin.math.abs
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class RecordingAnimationScheduler : DefaultAnimationNativeImpl() {
    val vblankActiveTransitions = mutableListOf<Boolean>()
    var nativeFrameRequests: Int = 0
        private set

    override fun onActiveVBlankWorkChanged(hasActiveWork: Boolean) {
        vblankActiveTransitions.add(hasActiveWork)
    }

    override fun onRequestNativeFrame() {
        nativeFrameRequests++
    }
}

@JestSuite
val animatorAndTransitionSuite: JestSuiteNode = jestSuite("AnimatorAndTransitionTest") {
    lateinit var scheduler: RecordingAnimationScheduler

    beforeEach {

        scheduler = RecordingAnimationScheduler()
        Animator.customScheduler = scheduler

    }

    afterEach {

        Animator.cancelAllAnimations()
        Animator.customScheduler = null
        scheduler.dispose()

    }


    it("testAnimateAndAnimateFloatProgressWithCompletionAndIdleVBlankToggle") {

        val values = mutableListOf<Float>()
        var completed = false
        var wasCancelled: Boolean? = null

        val handle = Animator.animateFloat(
            from = 10f,
            to = 110f,
            durationMs = 200,
            timingFunction = CssTimingFunction.LINEAR,
            onUpdate = { v -> values.add(v) },
            onComplete = { cancelled ->
                completed = true
                wasCancelled = cancelled
            }
        )

        expect(handle.isRunning).toBe(true)
        expect(scheduler.vblankActiveTransitions.contains(true)).toBe(true)

        Animator.advanceTimeBy(100.0)
        expect(values.isNotEmpty()).toBe(true)
        expect(abs(values.last() - 60f) < 0.01f).toBe(true)
        expect(completed).toBe(false)

        Animator.advanceTimeBy(100.0)
        expect(values.last()).toEqual(110f)
        expect(completed).toBe(true)
        expect(wasCancelled).toEqual(false)
        expect(handle.isRunning).toBe(false)
        expect(scheduler.vblankActiveTransitions.last()).toEqual(false)

    }


    it("testCancelAnimationStopsWithoutJumpingToFinalValue") {

        val values = mutableListOf<Float>()
        var wasCancelled: Boolean? = null

        val handle = Animator.animateFloat(
            from = 0f,
            to = 1f,
            durationMs = 200,
            timingFunction = CssTimingFunction.LINEAR,
            onUpdate = { v -> values.add(v) },
            onComplete = { cancelled -> wasCancelled = cancelled }
        )

        Animator.advanceTimeBy(50.0)
        val atQuarter = values.last()
        expect(abs(atQuarter - 0.25f) < 0.01f).toBe(true)

        handle.cancel()
        expect(handle.isRunning).toBe(false)
        expect(wasCancelled).toEqual(true)
        expect(values.last()).toEqual(atQuarter)
        expect(scheduler.vblankActiveTransitions.last()).toEqual(false)

        val countAfterCancel = values.size
        Animator.advanceTimeBy(200.0)
        expect(values.size).toEqual(countAfterCancel)

    }


    it("testRequestAnimationFrameCancelAndWatchVBlank") {

        val rafTimestamps = mutableListOf<Double>()
        val raf1 = Animator.requestAnimationFrame { ts -> rafTimestamps.add(ts) }
        val raf2 = Animator.requestAnimationFrame { ts -> rafTimestamps.add(ts + 1000.0) }
        expect(raf1 > 0 && raf2 > 0).toBe(true)
        Animator.cancelAnimationFrame(raf2)

        val watcherDeltas = mutableListOf<Double>()
        val watcherFrames = mutableListOf<Long>()
        val watcherId = Animator.watchVBlank { deltaMs, _, frameNumber ->
            watcherDeltas.add(deltaMs)
            watcherFrames.add(frameNumber)
        }

        Animator.stepFrame(16.0)
        expect(rafTimestamps).toEqual(listOf(16.0))
        expect(watcherDeltas).toEqual(listOf(16.0))
        expect(watcherFrames).toEqual(listOf(1L))

        Animator.stepFrame(8.0)
        expect(rafTimestamps.size).toEqual(1)
        expect(watcherDeltas).toEqual(listOf(16.0, 8.0))
        expect(watcherFrames).toEqual(listOf(1L, 2L))

        Animator.unwatchVBlank(watcherId)
        Animator.stepFrame(16.0)
        expect(watcherDeltas.size).toEqual(2)
        expect(scheduler.vblankActiveTransitions.last()).toEqual(false)

    }


    it("testAbstractComponentAnimateAutoCancelsOnDispose") {

        val comp = Container()
        val progressUpdates = mutableListOf<Float>()
        var cancelledFlag: Boolean? = null

        val handle = comp.animate(
            durationMs = 200,
            timingFunction = CssTimingFunction.LINEAR,
            onUpdate = { p -> progressUpdates.add(p) },
            onComplete = { cancelled -> cancelledFlag = cancelled }
        )
        expect(handle.isRunning).toBe(true)

        Animator.advanceTimeBy(40.0)
        expect(progressUpdates.isNotEmpty()).toBe(true)
        expect(abs(progressUpdates.last() - 0.2f) < 0.01f).toBe(true)

        comp.dispose()
        expect(handle.isRunning).toBe(false)
        expect(cancelledFlag).toEqual(true)

        val updatesAtDispose = progressUpdates.size
        Animator.advanceTimeBy(200.0)
        expect(progressUpdates.size).toEqual(updatesAtDispose)

    }


    it("testCssTransitionControllerAutoVBlankSteppingForOpacity") {

        val comp = Container()
        comp.transitionController.updateTransitionCss("opacity 200ms linear")
        comp.style.opacity = 1f
        comp.style.opacity = 0f

        expect(comp.transitionController.hasActiveSoftwareTransition("opacity")).toBe(true)
        expect(scheduler.vblankActiveTransitions.last()).toEqual(true)

        Animator.advanceTimeBy(100.0)
        val midOpacity = comp.transitionController.currentFrameState.opacity
        expect(midOpacity in 0.45f..0.55f).toBe(true)

        Animator.flushAll()
        expect(comp.transitionController.currentFrameState.opacity).toEqual(0f)
        expect(comp.transitionController.hasActiveSoftwareTransition("opacity")).toBe(false)
        expect(scheduler.vblankActiveTransitions.last()).toEqual(false)

    }


    it("testTabContainerFadeTransitionUsesAnimator") {

        val tabs = TabContainer(fadeTransition = true)
        val content0 = Container()
        val content1 = Container()
        tabs.addTab(title = "Tab 0", content = content0)
        tabs.addTab(title = "Tab 1", content = content1)

        tabs.selectedIndex = 1
        expect(content1.style.opacity).toEqual(0f)

        Animator.advanceTimeBy(90.0)
        val midTabOpacity = content1.style.opacity ?: 0f
        expect(midTabOpacity > 0.05f && midTabOpacity < 0.99f).toBe(true)

        Animator.flushAll()
        expect(content1.style.opacity).toEqual(1f)

    }
}
