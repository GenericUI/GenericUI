package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import javax.imageio.ImageIO

@JestSuite
val svgAndIconProviderDepthSuite: JestSuiteNode = jestSuite("SVG Converter and Default Icon Provider Depth") {

    it("GenericUiBuiltinSvgToVectorConverter converts shapes transforms gradients clips arcs CSS rules and reports warnings", timeoutMs = 30_000L) {
        // 1. Malformed XML & non-svg root fast-fail paths
        val badXml = GenericUiBuiltinSvgToVectorConverter.convert("<svg><broken", "broken.svg")
        expect(badXml.vectorXml).toBeNull()
        expect(badXml.fellBackToRaster).toBe(true)
        expect(badXml.warnings.isNotEmpty()).toBe(true)

        val nonSvg = GenericUiBuiltinSvgToVectorConverter.convert("<html><body/></html>", "not-svg.svg")
        expect(nonSvg.vectorXml).toBeNull()
        expect(nonSvg.warnings.any { it.contains("<html>") }).toBe(true)

        // 2. Full-featured SVG: styles, gradients, clipPath, use, transforms, primitives, arcs, unsupported element warnings
        val richSvg = """
            <svg xmlns="http://www.w3.org/2000/svg"
                 xmlns:xlink="http://www.w3.org/1999/xlink"
                 width="216" height="432" viewBox="0 0 216 432">
              <defs>
                <style>
                  .accent { fill: #2563eb; fill-rule: evenodd; stroke: currentColor; stroke-width: 2; }
                  #outlineBox { stroke-linecap: round; stroke-linejoin: join; stroke-opacity: 0.8; }
                  circle { fill: rgba(255, 100, 50, 0.75); }
                </style>
                <linearGradient id="baseGrad">
                  <stop offset="0%" stop-color="#ff0000" stop-opacity="1"/>
                  <stop offset="100%" stop-color="#0000ff" stop-opacity="0.5"/>
                </linearGradient>
                <linearGradient id="linGrad" xlink:href="#baseGrad" x1="0" y1="0" x2="216" y2="432" gradientUnits="userSpaceOnUse"/>
                <radialGradient id="radGrad" cx="50%" cy="50%" r="50%">
                  <stop offset="0" stop-color="#fff"/>
                  <stop offset="1" stop-color="rgb(0, 128, 255)"/>
                </radialGradient>
                <clipPath id="clipCircle">
                  <circle cx="108" cy="216" r="90"/>
                </clipPath>
                <rect id="reusablePill" x="10" y="10" width="80" height="30" rx="8" ry="8"/>
              </defs>
              <g clip-path="url(#clipCircle)" transform="translate(4, 8) scale(0.95) rotate(5 108 216)">
                <rect id="outlineBox" class="accent" x="20" y="20" width="120" height="60" rx="10" ry="6"/>
                <circle cx="60" cy="140" r="30"/>
                <ellipse cx="140" cy="140" rx="28" ry="16" style="fill: url(#radGrad); vector-effect: non-scaling-stroke; stroke: #111; stroke-width: 2;"/>
                <line x1="10" y1="200" x2="180" y2="220" stroke="#22c55e" stroke-width="3"/>
                <polyline points="20,240 60,260 100,240 140,265" fill="none" stroke="url(#linGrad)" stroke-width="4"/>
                <polygon points="30,300 90,320 60,360" fill="#a855f7" fill-rule="nonzero" opacity="0.9"/>
                <path d="M 20 380 L 60 380 H 90 V 400 C 100 390 120 390 130 400 S 150 410 160 400 Q 170 385 180 400 T 195 400 A 20 12 0 1 1 200 415 z"
                      fill="#14b8a6" stroke="#0f172a" stroke-width="1.5"/>
                <use xlink:href="#reusablePill" transform="matrix(1 0 0.1 1 15 250)"/>
              </g>
              <g display="none">
                <rect x="0" y="0" width="10" height="10"/>
              </g>
            </svg>
        """.trimIndent()

        val result = GenericUiBuiltinSvgToVectorConverter.convert(richSvg, "rich.svg")
        expect(result.vectorXml).toBeNotNull()
        val xml = result.vectorXml!!
        expect(xml.contains("<vector")).toBe(true)
        // 216x432 exceeds MAX_VECTOR_DP=108 -> normalized proportionally to 54x108dp
        expect(xml.contains("android:width=\"54dp\"")).toBe(true)
        expect(xml.contains("android:height=\"108dp\"")).toBe(true)
        expect(xml.contains("<clip-path")).toBe(true)
        expect(xml.contains("<gradient")).toBe(true)
        expect(xml.contains("android:fillType=\"evenOdd\"")).toBe(true)
        expect(result.fellBackToRaster).toBe(false)

        expect(GenericUiBuiltinSvgToVectorConverter.convertToXml(richSvg)).toEqual(xml)
        val (dims, paths) = GenericUiBuiltinSvgToVectorConverter.extractViewBoxAndPaths(richSvg)
        expect(dims.first).toEqual(216f)
        expect(dims.second).toEqual(432f)
        expect(paths.size >= 7).toBe(true)

        // Unsupported tags and empty-geometry SVGs fall back cleanly with actionable warnings
        val unsupported = GenericUiBuiltinSvgToVectorConverter.convert(
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><text x="1" y="2">Hi</text><filter id="b"/></svg>""",
            "unsupported.svg"
        )
        expect(unsupported.vectorXml).toBeNull()
        expect(unsupported.fellBackToRaster).toBe(true)
        expect(unsupported.warnings.any { it.contains("text", ignoreCase = true) }).toBe(true)
        expect(unsupported.warnings.any { it.contains("filter", ignoreCase = true) }).toBe(true)

        val emptySvg = GenericUiBuiltinSvgToVectorConverter.convert(
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><g/></svg>""",
            "empty.svg"
        )
        expect(emptySvg.vectorXml).toBeNull()
        expect(emptySvg.fellBackToRaster).toBe(true)
        expect(emptySvg.warnings.any { it.contains("No vector content") }).toBe(true)
    }

    it("GenericUiDefaultIconProvider generates and converts SVG PNG multi-res ICO and ICNS across custom and fallback paths", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("genericui-icon-provider-depth").toFile()
        try {
            val outDir = File(tempRoot, "out")
            val projectRepo = File(tempRoot, "project")
            File(projectRepo, "icon.svg").apply {
                parentFile.mkdirs()
                writeText(
                    """
                    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 128 128">
                      <defs>
                        <linearGradient id="bg" x1="0%" y1="0%" x2="100%" y2="100%">
                          <stop offset="0%" stop-color="#1d4ed8"/>
                          <stop offset="100%" stop-color="#7c3aed"/>
                        </linearGradient>
                        <clipPath id="roundClip"><rect x="8" y="8" width="112" height="112" rx="24" ry="24"/></clipPath>
                      </defs>
                      <g clip-path="url(#roundClip)">
                        <rect x="8" y="8" width="112" height="112" fill="url(#bg)"/>
                        <circle cx="64" cy="64" r="32" fill="#f8fafc" stroke="#0f172a" stroke-width="4"/>
                        <path d="M 40 64 Q 64 32 88 64 T 40 64 A 18 18 0 0 1 88 64 Z" fill="rgba(16, 185, 129, 0.85)"/>
                        <polyline points="32,96 64,84 96,96" fill="none" stroke="#fff" stroke-width="3"/>
                      </g>
                    </svg>
                    """.trimIndent()
                )
            }

            // Repo icon.svg resolution + fallback classpath load when projectRootDir = null
            expect(GenericUiDefaultIconProvider.loadDefaultIconSvgText(projectRepo).contains("roundClip")).toBe(true)
            expect(GenericUiDefaultIconProvider.loadDefaultIconSvgText(null).contains("<svg")).toBe(true)

            val defaultPng = GenericUiDefaultIconProvider.ensureDefaultPngIcon(projectRepo, outDir)
            expect(defaultPng.isFile).toBe(true)
            expect(ImageIO.read(defaultPng)).toBeNotNull()

            val defaultSvg = GenericUiDefaultIconProvider.ensureDefaultSvgIcon(projectRepo, outDir)
            expect(defaultSvg.isFile).toBe(true)

            val defaultIco = GenericUiDefaultIconProvider.ensureDefaultIcoIcon(projectRepo, outDir)
            val defaultIcoBytes = defaultIco.readBytes()
            expect(defaultIcoBytes[2].toInt()).toBe(1) // ICO type
            val entryCount = (defaultIcoBytes[4].toInt() and 0xFF) or ((defaultIcoBytes[5].toInt() and 0xFF) shl 8)
            expect(entryCount >= 5).toBe(true)

            // Non-square custom PNG -> Windows multi-res ICO + Apple ICNS + wrapped Apple tile PNGs
            val rectPng = File(tempRoot, "custom-rect.png").apply {
                val img = BufferedImage(320, 180, BufferedImage.TYPE_INT_ARGB).apply {
                    createGraphics().apply {
                        color = Color(0x38, 0xBD, 0xF8, 255)
                        fillRect(0, 0, 320, 180)
                        dispose()
                    }
                }
                ImageIO.write(img, "PNG", this)
            }

            val winIcoFromPng = GenericUiDefaultIconProvider.ensureWindowsIcoFromSourceOrDefault(rectPng, projectRepo, outDir, "from-png.ico")
            expect(winIcoFromPng.isFile).toBe(true)
            // Multi-res ICO passthrough branch
            val winIcoPassthrough = GenericUiDefaultIconProvider.ensureWindowsIcoFromSourceOrDefault(winIcoFromPng, projectRepo, outDir, "passthrough.ico")
            expect(winIcoPassthrough.readBytes().contentEquals(winIcoFromPng.readBytes())).toBe(true)
            // Missing source falls back cleanly
            val winIcoFallback = GenericUiDefaultIconProvider.ensureWindowsIcoFromSourceOrDefault(File(tempRoot, "missing.png"), projectRepo, outDir, "fallback.ico")
            expect(winIcoFallback.isFile).toBe(true)

            // Default ICNS with and without Apple squircle tile wrapping
            val plainIcns = GenericUiDefaultIconProvider.ensureDefaultIcnsIcon(projectRepo, outDir, "plain.icns", wrapInAppleTile = false)
            expect(String(plainIcns.readBytes(), 0, 4, Charsets.US_ASCII)).toEqual("icns")
            val tiledIcns = GenericUiDefaultIconProvider.ensureDefaultIcnsIcon(projectRepo, outDir, "tiled.icns", wrapInAppleTile = true)
            expect(String(tiledIcns.readBytes(), 0, 4, Charsets.US_ASCII)).toEqual("icns")

            // Apple ICNS from custom SVG, custom PNG, and ICNS passthrough
            val icnsFromSvg = GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(
                sourceIconFile = File(projectRepo, "icon.svg"),
                projectRootDir = projectRepo,
                outputDir = outDir,
                fileName = "from-svg.icns",
                wrapInAppleTile = true
            )
            expect(String(icnsFromSvg.readBytes(), 0, 4, Charsets.US_ASCII)).toEqual("icns")

            val icnsPassthrough = GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(
                sourceIconFile = plainIcns,
                projectRootDir = projectRepo,
                outputDir = outDir,
                fileName = "copy.icns",
                wrapInAppleTile = false
            )
            expect(icnsPassthrough.readBytes().contentEquals(plainIcns.readBytes())).toBe(true)

            // Decode largest entry from ICO and ICNS directly
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(winIcoFromPng)).toBeNotNull()
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(plainIcns)).toBeNotNull()
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(File(projectRepo, "icon.svg"))).toBeNotNull()
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(File(tempRoot, "does-not-exist.png"))).toBeNull()

            // PNG conversion sizes (1024, 192, requestedSizeOverride=96) and Apple tile composition
            val png192 = GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(
                sourceIconFile = rectPng,
                projectRootDir = projectRepo,
                outputDir = outDir,
                fileName = "icon-192.png",
                wrapInAppleTile = true,
                fullBleedSquare = true
            )
            val decoded192 = ImageIO.read(png192)
            expect(decoded192.width).toBe(192)
            expect(decoded192.height).toBe(192)

            val png96 = GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(
                sourceIconFile = File(projectRepo, "icon.svg"),
                projectRootDir = projectRepo,
                outputDir = outDir,
                fileName = "custom.png",
                requestedSizeOverride = 96
            )
            val decoded96 = ImageIO.read(png96)
            expect(decoded96.width).toBe(96)
            expect(decoded96.height).toBe(96)

            // Corrupt header handling in PNG/ICO fallback
            val bogusDir = File(tempRoot, "bogus").apply {
                mkdirs()
                File(this, "icon.png").writeBytes(byteArrayOf(1, 2, 3, 4))
                File(this, "icon.ico").writeBytes(byteArrayOf(1, 2, 3, 4))
            }
            expect(GenericUiDefaultIconProvider.loadDefaultIconPngBytes(bogusDir).size > 16).toBe(true)
            expect(GenericUiDefaultIconProvider.loadDefaultIconIcoBytes(bogusDir).size > 22).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
