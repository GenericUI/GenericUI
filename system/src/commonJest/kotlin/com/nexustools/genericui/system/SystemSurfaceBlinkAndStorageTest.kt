package com.nexustools.genericui.system

import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CompiledSelectorSegment
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssCombinator
import com.nexustools.genericui.system.style.BlinkMatchedPropertiesCache
import com.nexustools.genericui.system.style.BlinkSelectorAtom
import com.nexustools.genericui.system.surface.SystemInteractiveSurfaceSpec
import com.nexustools.genericui.system.surface.SystemSurfaceHandleDescriptor
import com.nexustools.genericui.system.surface.SystemSurfaceWidgetHooks
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlin.math.abs

@JestSuite
val systemSurfaceBlinkAndStorageSuite: JestSuiteNode = jestSuite("SystemSurfaceBlinkAndStorageTest") {

    it("computesPresentationRectsHooksAttributesAndRowStridesForSystemInteractiveSurfaceSpec", timeoutMs = 10_000L) {
        val hookLog = mutableListOf<String>()
        var activelyPresenting = true
        val spec = SystemInteractiveSurfaceSpec(
            surfaceWidth = { 1600 },
            surfaceHeight = { 900 },
            swapCount = { 5L },
            acquireBgraPtr = { "ptr" to 6400 },
            captureBgra = { ByteArray(4) },
            captureRgba = { ByteArray(4) },
            resizeSurface = { _, _ -> },
            preferHardwareStretchBlit = true,
            suppressDefaultBorder = true,
            defaultAspectRatio = 16f / 9f,
            isActivelyPresenting = { activelyPresenting },
            onBeforePresentFrame = { sc, ts -> hookLog.add("primary:$sc:$ts") },
            backdropColor = RgbaColor(12, 24, 36, 255),
            paintOpaqueBackdrop = true
        )

        expect(spec.resolveContentFitMode()).toEqual(ObjectFit.CONTAIN)
        expect(abs(spec.resolveContentAspectRatio(100, 100) - (16f / 9f)) < 0.001f).toBe(true)
        expect(spec.isActivelyPresenting()).toBe(true)
        activelyPresenting = false
        expect(spec.isActivelyPresenting()).toBe(false)
        expect(spec.shouldPaintBlackBackdrop()).toBe(true)
        expect(spec.resolveBackdropColor()).toEqual(RgbaColor(12, 24, 36, 255))

        val stretchOnly = SystemInteractiveSurfaceSpec(
            surfaceWidth = { 100 },
            surfaceHeight = { 100 },
            swapCount = { 0L },
            preferHardwareStretchBlit = true
        )
        expect(stretchOnly.resolveContentFitMode()).toEqual(ObjectFit.FILL)
        expect(stretchOnly.isActivelyPresenting()).toBe(false)
        expect(stretchOnly.shouldPaintBlackBackdrop()).toBe(false)
        expect(stretchOnly.resolveBackdropColor()).toBeNull()
        expect(stretchOnly.resolveContentAspectRatio(400, 200)).toEqual(2f)

        val opaqueDefault = SystemInteractiveSurfaceSpec(
            surfaceWidth = { 100 },
            surfaceHeight = { 100 },
            swapCount = { 0L },
            paintOpaqueBackdrop = true
        )
        expect(opaqueDefault.shouldPaintBlackBackdrop()).toBe(true)
        expect(opaqueDefault.resolveBackdropColor()).toEqual(RgbaColor.BLACK)

        val translucentBackdrop = SystemInteractiveSurfaceSpec(
            surfaceWidth = { 100 },
            surfaceHeight = { 100 },
            swapCount = { 0L },
            backdropColor = RgbaColor(10, 20, 30, 128),
            paintOpaqueBackdrop = false
        )
        expect(translucentBackdrop.resolveBackdropColor()).toEqual(RgbaColor(10, 20, 30, 128))
        expect(translucentBackdrop.shouldPaintBlackBackdrop()).toBe(true)

        val forcedOpaqueBackdrop = SystemInteractiveSurfaceSpec(
            surfaceWidth = { 100 },
            surfaceHeight = { 100 },
            swapCount = { 0L },
            backdropColor = RgbaColor(10, 20, 30, 128),
            paintOpaqueBackdrop = true
        )
        expect(forcedOpaqueBackdrop.resolveBackdropColor()).toEqual(RgbaColor(10, 20, 30, 255))

        val explicitTransparentBackdrop = SystemInteractiveSurfaceSpec(
            surfaceWidth = { 100 },
            surfaceHeight = { 100 },
            swapCount = { 0L },
            suppressDefaultBorder = true,
            backdropColor = RgbaColor.TRANSPARENT,
            paintOpaqueBackdrop = false
        )
        expect(explicitTransparentBackdrop.resolveBackdropColor()).toBeNull()
        expect(explicitTransparentBackdrop.shouldPaintBlackBackdrop()).toBe(false)

        // Hook registration deduplication and swapCount deduplication
        val extraHook: (Long, Double?) -> Unit = { sc, _ -> hookLog.add("extra:$sc") }
        spec.registerBeforePresentHook(extraHook)
        spec.registerBeforePresentHook(extraHook)
        spec.dispatchBeforePresentFrame(-1L, 0.0) // ignored
        spec.dispatchBeforePresentFrame(10L, 16.6)
        spec.dispatchBeforePresentFrame(10L, 16.6) // deduplicated
        expect(hookLog).toEqual(listOf("primary:10:16.6", "extra:10"))
        spec.unregisterBeforePresentHook(extraHook)
        spec.dispatchBeforePresentFrame(11L, null)
        expect(hookLog).toEqual(listOf("primary:10:16.6", "extra:10", "primary:11:null"))

        val attrs = linkedMapOf<String, Any?>()
        spec.populateAttributes(attrs)
        expect(attrs["systemInteractiveSurfaceSpec"] === spec).toBe(true)
        expect(attrs["isActivelyPresenting"] === spec.isActivelyPresenting).toBe(true)
        expect(attrs["paintOpaqueBackdrop"]).toEqual(true)
        expect(attrs["backdropColor"]).toEqual(RgbaColor(12, 24, 36, 255))
        expect(attrs["captureBgraPtr"]).toBeNotNull()
        expect(attrs["captureBgra"]).toBeNotNull()
        expect(attrs["captureRgba"]).toBeNotNull()
        expect(attrs["resizeSurface"]).toBeNotNull()

        // Re-populating with a minimal spec removes stale optional keys
        stretchOnly.populateAttributes(attrs)
        expect(attrs["paintOpaqueBackdrop"]).toEqual(false)
        expect(attrs.containsKey("backdropColor")).toBe(false)
        expect(attrs.containsKey("captureBgraPtr")).toBe(false)
        expect(attrs.containsKey("captureBgra")).toBe(false)
        expect(attrs.containsKey("captureRgba")).toBe(false)
        expect(attrs.containsKey("resizeSurface")).toBe(false)

        // SystemSurfaceHandleDescriptor & SystemSurfaceWidgetHooks registration
        val savedHook = SystemSurfaceWidgetHooks.createInteractiveSurfaceHandle
        try {
            val defaultDescriptor = SystemSurfaceHandleDescriptor(handle = "raw-handle")
            expect(defaultDescriptor.handle).toEqual("raw-handle")
            expect(defaultDescriptor.apiName).toEqual("")

            SystemSurfaceWidgetHooks.createInteractiveSurfaceHandle = { role ->
                SystemSurfaceHandleDescriptor(handle = "surface-$role", apiName = "vulkan")
            }
            val created = SystemSurfaceWidgetHooks.createInteractiveSurfaceHandle?.invoke("stage")
            expect(created).toBeNotNull()
            expect(created?.handle).toEqual("surface-stage")
            expect(created?.apiName).toEqual("vulkan")
        } finally {
            SystemSurfaceWidgetHooks.createInteractiveSurfaceHandle = savedHook
        }

        // computePresentationRect across zero container, CONTAIN, COVER, FILL, NONE, SCALE_DOWN
        val zeroRect = SystemInteractiveSurfaceSpec.computePresentationRect(0.0, 100.0, 200, 100, 2f, ObjectFit.CONTAIN)
        expect(zeroRect.clippedDstW).toEqual(0)

        val contain = SystemInteractiveSurfaceSpec.computePresentationRect(800.0, 600.0, 1600, 900, 16f / 9f, ObjectFit.CONTAIN)
        expect(contain.dstX).toEqual(0.0)
        expect(abs(contain.dstW - 800.0) < 0.01).toBe(true)
        expect(abs(contain.dstH - 450.0) < 0.01).toBe(true)
        expect(abs(contain.dstY - 75.0) < 0.01).toBe(true)

        val cover = SystemInteractiveSurfaceSpec.computePresentationRect(400.0, 400.0, 800, 400, 2f, ObjectFit.COVER)
        expect(cover.clippedDstW).toEqual(400)
        expect(cover.clippedDstH).toEqual(400)
        expect(cover.srcX > 0).toBe(true)
        expect(cover.srcW < 800).toBe(true)

        val fill = SystemInteractiveSurfaceSpec.computePresentationRect(300.0, 200.0, 100, 100, 1f, ObjectFit.FILL)
        expect(fill.dstW).toEqual(300.0)
        expect(fill.dstH).toEqual(200.0)

        val scaleDownSmall = SystemInteractiveSurfaceSpec.computePresentationRect(500.0, 500.0, 100, 80, 1.25f, ObjectFit.SCALE_DOWN)
        expect(scaleDownSmall.dstW).toEqual(100.0)
        expect(scaleDownSmall.dstH).toEqual(80.0)

        val scaleDownLarge = SystemInteractiveSurfaceSpec.computePresentationRect(200.0, 200.0, 400, 200, 2f, ObjectFit.SCALE_DOWN)
        expect(scaleDownLarge.dstW).toEqual(200.0)
        expect(scaleDownLarge.dstH).toEqual(100.0)

        // resolveBgraRowStrideBytes
        expect(SystemInteractiveSurfaceSpec.resolveBgraRowStrideBytes(10, 10, 0)).toEqual(40)
        expect(SystemInteractiveSurfaceSpec.resolveBgraRowStrideBytes(10, 10, 480)).toEqual(48)
        expect(SystemInteractiveSurfaceSpec.resolveBgraRowStrideBytes(10, 10, 64)).toEqual(64)
    }

    it("roundTripsBlinkSelectorAtomAndCachesStylesInBlinkMatchedPropertiesCache") {
        expect(BlinkSelectorAtom.pseudoMaskForName("hover")).toEqual(BlinkSelectorAtom.PSEUDO_HOVER)
        expect(BlinkSelectorAtom.pseudoMaskForName("focus-visible")).toEqual(BlinkSelectorAtom.PSEUDO_FOCUS)
        expect(BlinkSelectorAtom.pseudoMaskForName("focus-within")).toEqual(BlinkSelectorAtom.PSEUDO_FOCUS)
        expect(BlinkSelectorAtom.pseudoMaskForName("active")).toEqual(BlinkSelectorAtom.PSEUDO_ACTIVE)
        expect(BlinkSelectorAtom.pseudoMaskForName("disabled")).toEqual(BlinkSelectorAtom.PSEUDO_DISABLED)
        expect(BlinkSelectorAtom.pseudoMaskForName("checked")).toEqual(BlinkSelectorAtom.PSEUDO_CHECKED)
        expect(BlinkSelectorAtom.pseudoMaskForName("enabled")).toEqual(BlinkSelectorAtom.PSEUDO_ENABLED)
        expect(BlinkSelectorAtom.pseudoMaskForName("unknown")).toEqual(0)

        val starAtom = BlinkSelectorAtom(tagName = "*")
        expect(starAtom.normalizedTagName).toBeNull()

        val seg = CompiledSelectorSegment(
            tagName = "genericui:button",
            id = "submit",
            classes = setOf("btn", "btn-primary"),
            pseudoClass = "hover",
            pseudoClasses = setOf("hover", "focus", "not(.disabled#old)"),
            combinatorToLeft = CssCombinator.CHILD,
            excludedClasses = setOf("hidden"),
            excludedPseudoClasses = setOf("active"),
            excludedTags = setOf("span"),
            excludedIds = setOf("skip"),
            unmatchable = false
        )
        val atom = BlinkSelectorAtom.fromCompiledSegment(seg)
        expect(atom.normalizedTagName).toEqual("genericui:button")
        expect((atom.pseudoStateMask and BlinkSelectorAtom.PSEUDO_HOVER) != 0).toBe(true)
        expect((atom.pseudoStateMask and BlinkSelectorAtom.PSEUDO_FOCUS) != 0).toBe(true)
        expect((atom.excludedPseudoStateMask and BlinkSelectorAtom.PSEUDO_ACTIVE) != 0).toBe(true)
        expect(atom.excludedClasses.toSet().containsAll(setOf("hidden", "disabled"))).toBe(true)
        expect(atom.excludedIds.toSet().containsAll(setOf("skip", "old"))).toBe(true)
        expect(atom.combinatorToLeft).toEqual(CssCombinator.CHILD)

        val back = atom.toCompiledSegment(CssCombinator.DESCENDANT)
        expect(back.id).toEqual("submit")
        expect(back.classes).toEqual(setOf("btn", "btn-primary"))
        expect(back.combinatorToNext).toEqual(CssCombinator.DESCENDANT)

        // BlinkMatchedPropertiesCache hit/miss, eviction, epoch invalidation
        BlinkMatchedPropertiesCache.invalidateAll()
        val initialEpoch = BlinkMatchedPropertiesCache.epoch
        val key1 = BlinkMatchedPropertiesCache.buildKey(1, "div", "hero", setOf("card", "active"), 3, 0, 1280, "body>main")
        val key2 = BlinkMatchedPropertiesCache.buildKey(1, "div", "hero", setOf("card", "active"), 3, 1, 1280, "body>main")
        expect(key1 != key2).toBe(true)

        expect(BlinkMatchedPropertiesCache.get(key1)).toBeNull()
        expect(BlinkMatchedPropertiesCache.missCount).toEqual(1L)
        val s1 = ComputedStyle(opacity = 0.8f)
        BlinkMatchedPropertiesCache.put(key1, s1)
        expect(BlinkMatchedPropertiesCache.get(key1)).toEqual(s1)
        expect(BlinkMatchedPropertiesCache.hitCount).toEqual(1L)

        // Eviction cap at 2048 entries
        for (i in 0 until 2055) {
            BlinkMatchedPropertiesCache.put("evict-k-$i", s1)
        }
        expect(BlinkMatchedPropertiesCache.size).toEqual(2048)

        BlinkMatchedPropertiesCache.invalidateAll()
        expect(BlinkMatchedPropertiesCache.epoch).toEqual(initialEpoch + 1L)
        expect(BlinkMatchedPropertiesCache.size).toEqual(0)
        expect(BlinkMatchedPropertiesCache.hitCount).toEqual(0L)
        expect(BlinkMatchedPropertiesCache.missCount).toEqual(0L)
    }

    it("sanitizesKeysAndPathsAndRejectsTraversalInSystemStorageKeyHelper") {
        expect(SystemStorageKeyHelper.sanitizeAppDirectoryName("   ")).toEqual("GenericUI")
        expect(SystemStorageKeyHelper.sanitizeAppDirectoryName("My:App/Name*?")).toEqual("My_App_Name__")
        expect(SystemStorageKeyHelper.sanitizeKey("  ", fallback = "fallback_key")).toEqual("fallback_key")
        expect(SystemStorageKeyHelper.sanitizeKey("user|token<1>")).toEqual("user_token_1_")

        val encoded = SystemStorageKeyHelper.encodePreferenceKeyToFileName(".hidden/pref:key")
        expect(encoded.startsWith(".")).toBe(false)
        expect(SystemStorageKeyHelper.decodePreferenceKeyFromFileName(encoded)).toEqual(".hidden/pref:key")

        expect(SystemStorageKeyHelper.normalizePath("  a\\b/c  ")).toEqual("a/b/c")
        expect(SystemStorageKeyHelper.normalizePath("   ")).toEqual("")
        expect(SystemStorageKeyHelper.validateRelativePath("/./sub\\dir/file.bin/")).toEqual("sub/dir/file.bin")
        expect(SystemStorageKeyHelper.joinPath("/var/data/", "\\cache\\img.png\\")).toEqual("/var/data/cache/img.png")
        expect(SystemStorageKeyHelper.joinPath("", "child\\item")).toEqual("child/item")
        expect(SystemStorageKeyHelper.joinPath("/base", "  ")).toEqual("/base")

        var traversalError: Throwable? = null
        try {
            SystemStorageKeyHelper.validateRelativePath("safe/../../etc/passwd")
        } catch (t: Throwable) {
            traversalError = t
        }
        expect(traversalError is IllegalArgumentException).toBe(true)
    }
}
