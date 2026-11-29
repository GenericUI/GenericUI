package com.nexustools.genericui.window

import com.nexustools.genericui.component.dock.PanelWindow
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.GenericUiAppDescriptor
import com.nexustools.genericui.core.GenericUiLaunchSequence
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.image.AppleIconTileComposer
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val windowAspectRatioAndAppleIconTileSuite: JestSuiteNode = jestSuite("WindowAspectRatioAndAppleIconTileTest") {
    var savedThemeMode = GenericUI.defaultThemeMode

    var savedThemeConfig = GenericUI.defaultThemeConfig

    var savedAppName = GenericUI.applicationName

    var savedActiveFactory = GenericUI.activeFactory

    var savedAppleIconProvided = GenericUI.appleIconExplicitlyProvided

    beforeEach {

        savedThemeMode = GenericUI.defaultThemeMode
        savedThemeConfig = GenericUI.defaultThemeConfig
        savedAppName = GenericUI.applicationName
        savedActiveFactory = GenericUI.activeFactory
        savedAppleIconProvided = GenericUI.appleIconExplicitlyProvided

    }

    afterEach {

        GenericUI.defaultThemeMode = savedThemeMode
        GenericUI.defaultThemeConfig = savedThemeConfig
        GenericUI.applicationName = savedAppName
        GenericUI.activeFactory = savedActiveFactory
        GenericUI.appleIconExplicitlyProvided = savedAppleIconProvided

    }


    it("alwaysOnTopAnd16By9AspectRatioLockBehaveCorrectlyAcrossWindowedMaximizeAndFullscreen") {

        val window = Window(title = "Receiver", initialSize = Size(1280, 800))
        expect(window.isAlwaysOnTop).toBe(false)
        window.setAlwaysOnTop(true)
        expect(window.isAlwaysOnTop).toBe(true)
        window.setAlwaysOnTop(false)
        expect(window.isAlwaysOnTop).toBe(false)

        val panel = PanelWindow(title = "Tool", ownerWindow = window)
        expect(panel.isAlwaysOnTop).toBe(true)

        // Setting 16:9 clamps 1280x800 to 1280x720 while NORMAL
        window.setAspectRatio(16, 9)
        expect(kotlin.math.abs((window.getAspectRatio() ?: 0.0) - (16.0 / 9.0)) <= (1e-6)).toBe(true)
        expect(window.getWindowSize()).toEqual(Size(1280, 720))

        // Programmatic resize while NORMAL is clamped to 16:9 and respects minWindowSize
        window.setMinWindowSize(Size(640, 360))
        window.setWindowSize(Size(960, 900))
        expect(window.getWindowSize()).toEqual(Size(960, 540))

        // Maximize & Fullscreen are completely unconstrained (no 16:9 clamp!)
        window.setWindowState(WindowState.MAXIMIZED)
        window.setWindowSize(Size(1920, 1200))
        expect(window.getWindowSize()).toEqual(Size(1920, 1200))

        window.restore()
        expect(window.getWindowState()).toEqual(WindowState.NORMAL)
        expect(window.getWindowSize()).toEqual(Size(960, 540))

        window.setFullscreen(true)
        expect(window.isFullscreen()).toBe(true)
        window.setWindowSize(Size(2560, 1600))
        expect(window.getWindowSize()).toEqual(Size(2560, 1600))

        window.setFullscreen(false)
        expect(window.isFullscreen()).toBe(false)
        expect(window.getWindowState()).toEqual(WindowState.NORMAL)
        expect(window.getWindowSize()).toEqual(Size(960, 540))

        window.setAspectRatio(null)
        expect(window.getAspectRatio()).toBeNull()

    }


    it("launchSequenceAppliesWindowAlwaysOnTopAspectRatioAndAppleIconFlag") {

        class DummyFragment : Fragment()

        val descriptor = GenericUiAppDescriptor(
            appId = "com.example.caster",
            appName = "Episode Caster",
            windowTitle = "Episode Caster Receiver",
            windowWidth = 1280,
            windowHeight = 800,
            windowAlwaysOnTop = true,
            windowAspectRatio = 16.0 / 9.0,
            appleIconExplicitlyProvided = true,
            mainFragmentClass = DummyFragment::class,
            mainFragmentFactory = { _ -> DummyFragment() }
        )

        val app = GenericUiLaunchSequence.prepareApplication(
            factory = null,
            descriptor = descriptor,
            isSystemTarget = true
        )

        expect(app.mainWindow.isAlwaysOnTop).toBe(true)
        expect(kotlin.math.abs((app.mainWindow.getAspectRatio() ?: 0.0) - (16.0 / 9.0)) <= (1e-6)).toBe(true)
        expect(app.mainWindow.getWindowSize()).toEqual(Size(1280, 720))
        expect(GenericUI.appleIconExplicitlyProvided).toBe(true)

    }


    it("appleIconTileComposerWrapsArtworkOnWhiteSquircleForMacAndFullBleedForIos") {

        val srcW = 64
        val srcH = 64
        val srcRgba = ByteArray(srcW * srcH * 4)
        for (i in 0 until srcW * srcH) {
            srcRgba[i * 4] = 230.toByte()
            srcRgba[i * 4 + 1] = 57.toByte()
            srcRgba[i * 4 + 2] = 70.toByte()
            srcRgba[i * 4 + 3] = 255.toByte()
        }
        val sourceBuffer = ImageBuffer(srcW, srcH, pixelFormat = PixelFormat.RGBA_8888, bytes = srcRgba)

        // macOS Dock mode: transparent corners, white squircle rim, centered red artwork
        val macIcon = AppleIconTileComposer.composeImageBuffer(sourceBuffer, targetSize = 128, fullBleedSquare = false)
        val macBytes = macIcon.bytes
        val cornerAlpha = macBytes[3].toInt() and 0xFF
        expect(cornerAlpha).toEqual(0)

        // White border ring just inside top-center of tile (~y=14, x=64 -> pure/near white)
        val borderIdx = (16 * 128 + 64) * 4
        expect((macBytes[borderIdx].toInt() and 0xFF) >= 245).toBe(true)
        expect((macBytes[borderIdx + 1].toInt() and 0xFF) >= 245).toBe(true)
        expect((macBytes[borderIdx + 2].toInt() and 0xFF) >= 245).toBe(true)
        expect((macBytes[borderIdx + 3].toInt() and 0xFF) >= 245).toBe(true)

        // Center pixel is the source red artwork
        val centerIdx = (64 * 128 + 64) * 4
        expect((macBytes[centerIdx].toInt() and 0xFF) >= 220).toBe(true)
        expect((macBytes[centerIdx + 1].toInt() and 0xFF) <= 75).toBe(true)

        // iOS/iPadOS AppIcon mode: full-bleed opaque white at corner, red artwork centered
        val iosIcon = AppleIconTileComposer.composeImageBuffer(sourceBuffer, targetSize = 128, fullBleedSquare = true)
        val iosBytes = iosIcon.bytes
        expect(iosBytes[0].toInt() and 0xFF).toEqual(255)
        expect(iosBytes[1].toInt() and 0xFF).toEqual(255)
        expect(iosBytes[2].toInt() and 0xFF).toEqual(255)
        expect(iosBytes[3].toInt() and 0xFF).toEqual(255)

        val iosCenterIdx = (64 * 128 + 64) * 4
        expect((iosBytes[iosCenterIdx].toInt() and 0xFF) >= 220).toBe(true)
        expect((iosBytes[iosCenterIdx + 1].toInt() and 0xFF) <= 75).toBe(true)

    }


    it("appleIconTileComposerMatchesCenteredMacos27SquircleSilhouette512") {

        val srcSize = 64
        val srcRgba = ByteArray(srcSize * srcSize * 4)
        for (i in 0 until srcSize * srcSize) {
            srcRgba[i * 4] = 0x22.toByte()
            srcRgba[i * 4 + 1] = 0x99.toByte()
            srcRgba[i * 4 + 2] = 0xDD.toByte()
            srcRgba[i * 4 + 3] = 0xFF.toByte()
        }
        val sourceBuffer = ImageBuffer(srcSize, srcSize, pixelFormat = PixelFormat.RGBA_8888, bytes = srcRgba)
        val icon512 = AppleIconTileComposer.composeImageBuffer(sourceBuffer, targetSize = 512, fullBleedSquare = false)
        val bytes = icon512.bytes

        fun alphaAt(x: Int, y: Int): Int = bytes[(y * 512 + x) * 4 + 3].toInt() and 0xFF
        fun rgbaAt(x: Int, y: Int): List<Int> {
            val i = (y * 512 + x) * 4
            return listOf(
                bytes[i].toInt() and 0xFF,
                bytes[i + 1].toInt() and 0xFF,
                bytes[i + 2].toInt() and 0xFF,
                bytes[i + 3].toInt() and 0xFF
            )
        }

        // Outside the [46..465] centered silhouette must have strictly zero alpha (no drop shadow or rim bleed)
        expect(alphaAt(2, 2)).toEqual(0)
        expect(alphaAt(44, 256)).toEqual(0)
        expect(alphaAt(467, 256)).toEqual(0)
        expect(alphaAt(56, 56)).toEqual(0)
        expect(alphaAt(455, 455)).toEqual(0)

        // Inside diagonal (82, 82) and white midline border (60, 256) must be pure opaque white
        val diag = rgbaAt(82, 82)
        expect(diag[3] >= 200 && diag[0] == 255 && diag[1] == 255 && diag[2] == 255).toBe(true)
        expect(rgbaAt(60, 256)).toEqual(listOf(255, 255, 255, 255))

    }


    it("windowAspectRatioHelperEnforcesAxisDominantResize") {

        val ratio = 16.0 / 9.0
        val widthDragged = WindowAspectRatioHelper.enforceResizeDelta(
            previousSize = Size(1280, 720),
            requestedSize = Size(1600, 720),
            aspectRatio = ratio,
            minSize = Size(320, 180)
        )
        expect(widthDragged).toEqual(Size(1600, 900))

        val heightDragged = WindowAspectRatioHelper.enforceResizeDelta(
            previousSize = Size(1280, 720),
            requestedSize = Size(1280, 540),
            aspectRatio = ratio,
            minSize = Size(320, 180)
        )
        expect(heightDragged).toEqual(Size(960, 540))

    }
}
