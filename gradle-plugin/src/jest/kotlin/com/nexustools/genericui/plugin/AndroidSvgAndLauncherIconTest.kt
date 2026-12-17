package com.nexustools.genericui.plugin

import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import javax.imageio.ImageIO
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private fun findHostAapt2Executable(): File? {
    val candidates = listOfNotNull(
        System.getenv("ANDROID_HOME"),
        System.getenv("ANDROID_SDK_ROOT"),
        System.getProperty("user.home")?.let { "$it/AppData/Local/Android/Sdk" }
    ).map { File(it) }.filter { it.isDirectory }
    val exeName = if (System.getProperty("os.name").lowercase().contains("win")) "aapt2.exe" else "aapt2"
    for (sdkDir in candidates) {
        val btDir = File(sdkDir, "build-tools")
        if (!btDir.isDirectory) continue
        val versions = btDir.listFiles()?.filter { it.isDirectory }?.sortedByDescending { it.name }.orEmpty()
        for (v in versions) {
            val exe = File(v, exeName)
            if (exe.isFile) return exe
        }
    }
    return null
}

@JestSuite
val androidSvgAndLauncherIconSuite: JestSuiteNode = jestSuite("AndroidSvgAndLauncherIconTest") {

    it("builtin and official converters handle stroke-only currentColor icons and shapes without black fill blobs", timeoutMs = 60_000L) {

        val strokeIconSvg = """
            <!DOCTYPE svg PUBLIC "-//W3C//DTD SVG 1.1//EN" "http://www.w3.org/Graphics/SVG/1.1/DTD/svg11.dtd">
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="24" height="24"
                 fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <circle cx="12" cy="12" r="9" />
              <line x1="8" y1="12" x2="16" y2="12" />
              <rect x="4" y="4" width="16" height="16" rx="3" />
              <g transform="translate(2, 2)">
                <polygon points="4,4 10,4 7,9" />
              </g>
            </svg>
        """.trimIndent()

        // 1. Offline built-in DOM converter
        val builtinResult = GenericUiBuiltinSvgToVectorConverter.convert(strokeIconSvg, "ic_cast.svg")
        expect(builtinResult.usedOfficialTool).toBe(false)
        expect(builtinResult.fellBackToRaster).toBe(false)
        expect(builtinResult.warnings.isEmpty()).toBe(true)
        val builtinXml = (builtinResult.vectorXml).also { expect(it).toBeNotNull() }!!
        expect(builtinXml.contains("android:width=\"24dp\"")).toBe(true)
        expect(builtinXml.contains("android:height=\"24dp\"")).toBe(true)
        expect(builtinXml.contains("android:strokeColor=\"#FF000000\"")).toBe(true)
        expect(builtinXml.contains("android:fillColor=")).toBe(false)
        expect(builtinXml.contains("android:strokeLineCap=\"round\"")).toBe(true)
        expect(builtinXml.contains("android:strokeLineJoin=\"round\"")).toBe(true)
        expect(builtinXml.contains("M6,6")).toBe(true)

        // 2. Official Svg2Vector via isolated URLClassLoader (or clean fallback if cache missing)
        val project = ProjectBuilder.builder().build()
        val cacheDir = File(project.projectDir, "build/svg-cache")
        val officialResult = GenericUiAndroidSvgConverter.convertSvgText(
            svgText = strokeIconSvg,
            sourceName = "ic_cast.svg",
            cacheDir = cacheDir,
            project = project,
            allowNetworkDownload = false
        )
        expect(officialResult.usedOfficialTool).toBe(true)
        expect(officialResult.fellBackToRaster).toBe(false)
        expect(officialResult.warnings.isEmpty()).toBe(true)
        val officialXml = (officialResult.vectorXml).also { expect(it).toBeNotNull() }!!
        expect(officialXml.contains("android:strokeColor=\"#FF000000\"")).toBe(true)
        expect(officialXml.contains("android:fillColor=")).toBe(false)

    }


    it("oversized 512x512 and rectangular SVGs clamp dp dimensions proportionally to 108dp and cache results", timeoutMs = 60_000L) {

        val wideSvg = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 256">
              <ellipse cx="256" cy="128" rx="200" ry="90" fill="#2563EB" fill-opacity="0.8" />
              <polyline points="40,200 180,80 320,160 470,40" fill="none" stroke="#FFFFFF" stroke-width="12" />
            </svg>
        """.trimIndent()

        val builtin = GenericUiBuiltinSvgToVectorConverter.convert(wideSvg, "wide.svg")
        val builtinXml = (builtin.vectorXml).also { expect(it).toBeNotNull() }!!
        expect(builtinXml.contains("android:width=\"108dp\"")).toBe(true)
        expect(builtinXml.contains("android:height=\"54dp\"")).toBe(true)
        expect(builtinXml.contains("android:viewportWidth=\"512\"")).toBe(true)
        expect(builtinXml.contains("android:viewportHeight=\"256\"")).toBe(true)

        val project = ProjectBuilder.builder().build()
        val cacheDir = File(project.projectDir, "build/svg-cache")
        val first = GenericUiAndroidSvgConverter.convertSvgText(
            svgText = wideSvg,
            sourceName = "wide.svg",
            cacheDir = cacheDir,
            project = project,
            allowNetworkDownload = false
        )
        expect(first.vectorXml).toBeNotNull()
        expect(first.vectorXml!!.contains("android:width=\"108dp\"")).toBe(true)
        expect(first.vectorXml!!.contains("android:height=\"54dp\"")).toBe(true)
        expect(cacheDir.listFiles()?.any { it.name.endsWith(".cache") } == true).toBe(true)

        val second = GenericUiAndroidSvgConverter.convertSvgText(
            svgText = wideSvg,
            sourceName = "wide.svg",
            cacheDir = cacheDir,
            project = project,
            allowNetworkDownload = false
        )
        expect(second.vectorXml).toEqual(first.vectorXml)

    }


    it("unsupported SVG elements trigger raster fallback preserving folder qualifiers or fail when strict", timeoutMs = 60_000L) {

        val project = ProjectBuilder.builder().withName("svg-fallback-app").build()
        project.group = "com.example.fallback"
        project.pluginManager.apply("com.nexustools.genericui")

        val resRoot = File(project.projectDir, "src/commonMain/resources")
        val drawableDir = File(resRoot, "drawable").apply { mkdirs() }
        val drawableNightDir = File(resRoot, "drawable-night").apply { mkdirs() }
        val mipmapAnydpiDir = File(resRoot, "mipmap-anydpi").apply { mkdirs() }

        // Clean vector drawables in both default and -night qualifiers, plus mipmap-anydpi
        File(drawableDir, "ic_play.svg").writeText(
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="6,4 20,12 6,20" /></svg>"""
        )
        File(drawableNightDir, "ic_play.svg").writeText(
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="#E2E8F0" stroke-width="2"><polygon points="6,4 20,12 6,20" /></svg>"""
        )
        File(mipmapAnydpiDir, "badge_logo.svg").writeText(
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 48 48"><circle cx="24" cy="24" r="20" fill="#0D6EFD" /></svg>"""
        )

        // Unsupported SVG with <text> and <filter> in drawable-night
        File(drawableNightDir, "hero_text_badge.svg").writeText(
            """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 32">
              <defs><filter id="blur"><feGaussianBlur stdDeviation="2"/></filter></defs>
              <rect x="0" y="0" width="64" height="32" rx="8" fill="#1E293B" filter="url(#blur)" />
              <text x="12" y="22" fill="#FFFFFF">HD</text>
            </svg>
            """.trimIndent()
        )

        val resTask = project.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
        resTask.failOnSvgConversionWarnings.set(false)
        resTask.compileResources()

        val androidResDir = File(resTask.backendOutputDirectory.get().asFile, "android/res")
        expect(File(androidResDir, "drawable/app_drawable_ic_play.xml").isFile).toBe(true)
        expect(File(androidResDir, "drawable-night/app_drawable_ic_play.xml").isFile).toBe(true)
        expect(File(androidResDir, "mipmap-anydpi/app_mipmap_anydpi_badge_logo.xml").isFile).toBe(true)

        for (density in listOf("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi")) {
            val png = File(androidResDir, "drawable-night-$density/app_drawable_night_hero_text_badge.png")
            expect(png.isFile && png.length() > 100L).toBe(true)
        }
        expect(File(androidResDir, "drawable-night/app_drawable_night_hero_text_badge.xml").exists()).toBe(false)

        // Strict mode must fail with GradleException on warnings
        resTask.failOnSvgConversionWarnings.set(true)
        var caughtFailure1: Throwable? = null
        try {
            resTask.compileResources()
        } catch (t: Throwable) {
            caughtFailure1 = t
        }
        expect(caughtFailure1 is GradleException).toBe(true)

    }


    it("launcher icon generator emits vector icon, adaptive layers, outlined monochrome, legacy mipmaps, and Material theme", timeoutMs = 60_000L) {

        val project = ProjectBuilder.builder().withName("launcher-app").build()
        project.group = "com.example.launcher"
        project.pluginManager.apply("com.nexustools.genericui")

        val resRoot = File(project.projectDir, "src/commonMain/resources")
        val drawableDir = File(resRoot, "drawable").apply { mkdirs() }
        // Outlined multi-layer artwork (paths with BOTH fill and stroke) + fill-only accent dot
        File(drawableDir, "icon.svg").writeText(
            """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">
              <rect x="48" y="96" width="416" height="320" rx="48" fill="#FF7E96" stroke="#000000" stroke-width="24" />
              <rect x="96" y="144" width="320" height="224" rx="24" fill="#181920" stroke="#000000" stroke-width="16" />
              <circle cx="256" cy="256" r="44" fill="#FFD700" />
            </svg>
            """.trimIndent()
        )

        val launcherConfig = GenericUiAndroidLauncherIconConfig().apply {
            enabled = true
            backgroundColor = "#121826"
            backgroundColorNight = "#05070B"
            foregroundInsetPercent = 18
            monochrome = true
            roundIcon = true
            legacyPngs = true
        }
        val roundTripped = GenericUiAndroidLauncherIconConfig.fromSerializedString(launcherConfig.toSerializedString())
        expect(roundTripped.enabled).toEqual(launcherConfig.enabled)
        expect(roundTripped.backgroundColor).toEqual(launcherConfig.backgroundColor)
        expect(roundTripped.backgroundColorNight).toEqual(launcherConfig.backgroundColorNight)
        expect(roundTripped.foregroundInsetPercent).toEqual(launcherConfig.foregroundInsetPercent)
        expect(roundTripped.monochrome).toEqual(launcherConfig.monochrome)
        expect(roundTripped.roundIcon).toEqual(launcherConfig.roundIcon)
        expect(roundTripped.legacyPngs).toEqual(launcherConfig.legacyPngs)

        val resTask = project.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
        resTask.androidLauncherIconConfig.set(launcherConfig.toSerializedString())
        resTask.compileResources()

        val androidRes = File(resTask.backendOutputDirectory.get().asFile, "android/res")

        // Vector drawable icon.xml without stale icon.png
        val iconXml = File(androidRes, "drawable/icon.xml")
        expect(iconXml.isFile).toBe(true)
        expect(File(androidRes, "drawable/icon.png").exists()).toBe(false)
        val iconXmlText = iconXml.readText()
        expect(iconXmlText.contains("android:width=\"108dp\"")).toBe(true)
        expect(iconXmlText.contains("android:viewportWidth=\"512\"")).toBe(true)

        // Foreground inset drawable
        val fgXml = File(androidRes, "drawable/ic_launcher_foreground.xml").readText()
        expect(fgXml.contains("android:drawable=\"@drawable/icon\"")).toBe(true)
        expect(fgXml.contains("android:inset=\"18%\"")).toBe(true)

        // Day & night background colors
        expect(File(androidRes, "values/ic_launcher_background.xml").readText().contains("#121826")).toBe(true)
        expect(File(androidRes, "values-night/ic_launcher_background.xml").readText().contains("#05070B")).toBe(true)

        // Intelligent monochrome derivation: dual fill+stroke keeps stroke=#FFFFFFFF & fill=#00000000, fill-only gets #FFFFFFFF
        val monoXml = File(androidRes, "drawable/ic_launcher_monochrome.xml").readText()
        expect(monoXml.contains("android:strokeColor=\"#FFFFFFFF\"")).toBe(true)
        expect(monoXml.contains("android:fillColor=\"#00000000\"")).toBe(true)
        expect(monoXml.contains("android:fillColor=\"#FFFFFFFF\"")).toBe(true)

        // Adaptive launcher icon XMLs
        val adaptiveMain = File(androidRes, "mipmap-anydpi-v26/ic_launcher.xml").readText()
        val adaptiveRound = File(androidRes, "mipmap-anydpi-v26/ic_launcher_round.xml").readText()
        for (xml in listOf(adaptiveMain, adaptiveRound)) {
            expect(xml.contains("<adaptive-icon")).toBe(true)
            expect(xml.contains("<background android:drawable=\"@color/ic_launcher_background\"")).toBe(true)
            expect(xml.contains("<foreground android:drawable=\"@drawable/ic_launcher_foreground\"")).toBe(true)
            expect(xml.contains("<monochrome android:drawable=\"@drawable/ic_launcher_monochrome\"")).toBe(true)
        }

        // Legacy mipmaps at exact pixel sizes with masked corners
        val expectedSizes = mapOf(
            "mdpi" to 48,
            "hdpi" to 72,
            "xhdpi" to 96,
            "xxhdpi" to 144,
            "xxxhdpi" to 192
        )
        for ((density, px) in expectedSizes) {
            val sqFile = File(androidRes, "mipmap-$density/ic_launcher.png")
            val rdFile = File(androidRes, "mipmap-$density/ic_launcher_round.png")
            expect(sqFile.isFile).toBe(true)
            expect(rdFile.isFile).toBe(true)
            val sqImg = ImageIO.read(sqFile)
            val rdImg = ImageIO.read(rdFile)
            expect(sqImg.width).toEqual(px)
            expect(sqImg.height).toEqual(px)
            expect(rdImg.width).toEqual(px)
            expect(rdImg.height).toEqual(px)
            val cornerAlpha = (rdImg.getRGB(0, 0) ushr 24) and 0xFF
            expect(cornerAlpha).toEqual(0)
            val centerAlpha = (rdImg.getRGB(px / 2, px / 2) ushr 24) and 0xFF
            expect(centerAlpha > 200).toBe(true)
        }

        // Material Components themes
        val dayTheme = File(androidRes, "values/themes.xml").readText()
        val nightTheme = File(androidRes, "values-night/themes.xml").readText()
        expect(dayTheme.contains("parent=\"Theme.MaterialComponents.Light.NoActionBar\"")).toBe(true)
        expect(nightTheme.contains("parent=\"Theme.MaterialComponents.NoActionBar\"")).toBe(true)
        for (itemName in listOf("colorPrimary", "colorPrimaryDark", "colorAccent", "colorPrimaryVariant", "colorSecondary")) {
            expect(dayTheme.contains("name=\"$itemName\"")).toBe(true)
        }

    }


    it("launcher icon supports custom backgroundDrawable, explicit monochromeSource, and toggle flags", timeoutMs = 60_000L) {

        val project = ProjectBuilder.builder().withName("custom-launcher-app").build()
        project.pluginManager.apply("com.nexustools.genericui")

        File(project.projectDir, "bg.svg").writeText(
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108"><rect x="0" y="0" width="108" height="108" fill="#1E3A8A" /></svg>"""
        )
        File(project.projectDir, "mono.svg").writeText(
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><path d="M4,4 L20,20" fill="none" stroke="#111111" stroke-width="2" /></svg>"""
        )

        val customCfg = GenericUiAndroidLauncherIconConfig().apply {
            enabled = true
            backgroundDrawable = "bg.svg"
            monochrome = true
            monochromeSource = "mono.svg"
            roundIcon = false
            legacyPngs = false
        }

        val resTask = project.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
        resTask.androidLauncherIconConfig.set(customCfg.toSerializedString())
        resTask.compileResources()

        val androidRes = File(resTask.backendOutputDirectory.get().asFile, "android/res")
        expect(File(androidRes, "drawable/ic_launcher_background_layer.xml").isFile).toBe(true)
        val adaptiveXml = File(androidRes, "mipmap-anydpi-v26/ic_launcher.xml").readText()
        expect(adaptiveXml.contains("<background android:drawable=\"@drawable/ic_launcher_background_layer\"")).toBe(true)
        expect(File(androidRes, "mipmap-anydpi-v26/ic_launcher_round.xml").exists()).toBe(false)
        expect(File(androidRes, "mipmap-xhdpi/ic_launcher.png").exists()).toBe(false)

        val monoXml = File(androidRes, "drawable/ic_launcher_monochrome.xml").readText()
        expect(monoXml.contains("android:strokeColor=\"#FFFFFFFF\"")).toBe(true)
        expect(File(androidRes, "values/ic_launcher_background.xml").takeIf { it.exists() }).toBeNull()

    }


    it("real Episode Caster SVG artwork converts cleanly and passes aapt2 compile", timeoutMs = 60_000L) {

        val project = ProjectBuilder.builder().withName("ec-svg-test").build()
        project.group = "com.example.ecsvg"
        project.pluginManager.apply("com.nexustools.genericui")

        val resRoot = File(project.projectDir, "src/commonMain/resources")
        val drawableDir = File(resRoot, "drawable").apply { mkdirs() }

        // Exact ic_cast.svg from Episode Caster (stroke="currentColor", fill="none" ONLY on root <svg>)
        File(drawableDir, "ic_cast.svg").writeText(
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24" fill="none">
              <path d="M3,8.2502V8.2002C3,7.08009 3,6.51962 3.21799,6.0918C3.40973,5.71547 3.71547,5.40973 4.0918,5.21799C4.51962,5 5.08009,5 6.2002,5H17.8002C18.9203,5 19.4796,5 19.9074,5.21799C20.2837,5.40973 20.5905,5.71547 20.7822,6.0918C21,6.5192 21,7.07899 21,8.19691V15.8031C21,16.921 21,17.48 20.7822,17.9074C20.5905,18.2837 20.2839,18.5905 19.9076,18.7822C19.4802,19 18.921,19 17.8031,19H14M5,19C5,17.8954 4.10457,17 3,17M8,19C8,16.2386 5.76142,14 3,14M11,19C11,14.5817 7.41828,11 3,11" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
            </svg>
            """.trimIndent()
        )

        // Exact icon.svg from Episode Caster (line, circle, path, rect, polygon, fill="none" on root <svg>)
        File(resRoot, "icon.svg").writeText(
            """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512" fill="none">
              <line x1="100" y1="31.5" x2="249" y2="82" stroke="#000000" stroke-width="20" stroke-linecap="round"/>
              <line x1="397.5" y1="31.5" x2="249" y2="82" stroke="#000000" stroke-width="20" stroke-linecap="round"/>
              <circle cx="100" cy="31.5" r="22" fill="#E0E7EF" stroke="#000000" stroke-width="20"/>
              <rect x="34" y="112" width="444" height="345" rx="46" fill="#FF7E96"/>
              <path d="M 118 162 Q 214 150 310 162 A 30 30 0 0 1 338 190 Q 352 284 338 378 A 30 30 0 0 1 310 406 Q 214 418 118 406 A 30 30 0 0 1 90 378 Q 76 284 90 190 A 30 30 0 0 1 118 162 Z" fill="#BEDAFF" stroke="#000000" stroke-width="20" stroke-linejoin="round"/>
              <polygon points="214,201 236,248 288,255 250,291 260,343 214,318 168,343 178,291 140,255 192,248" fill="#FFC135" stroke="#000000" stroke-width="20" stroke-linejoin="round"/>
            </svg>
            """.trimIndent()
        )

        val resTask = project.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
        resTask.configuredIconPath.set("icon.svg")
        resTask.compileResources()

        val androidRes = File(resTask.backendOutputDirectory.get().asFile, "android/res")
        val icCastXml = File(androidRes, "drawable/app_drawable_ic_cast.xml").readText()
        expect(icCastXml.contains("android:fillColor=")).toBe(false)
        expect(icCastXml.contains("android:strokeColor=\"#FF000000\"")).toBe(true)
        expect(icCastXml.contains("android:strokeWidth=\"2\"")).toBe(true)
        expect(icCastXml.contains("android:strokeLineCap=\"round\"")).toBe(true)
        expect(icCastXml.contains("android:strokeLineJoin=\"round\"")).toBe(true)

        val appIconXml = File(androidRes, "drawable/app_icon.xml").readText()
        expect(appIconXml.contains("android:viewportWidth=\"512\"")).toBe(true)
        expect(appIconXml.contains("#FFFF7E96") || appIconXml.contains("#ff7e96", ignoreCase = true)).toBe(true)
        expect(appIconXml.contains("#FFBEDAFF") || appIconXml.contains("#bedaff", ignoreCase = true)).toBe(true)
        expect(appIconXml.contains("#FFFFC135") || appIconXml.contains("#ffc135", ignoreCase = true)).toBe(true)

        val aapt2 = findHostAapt2Executable()
        if (aapt2 != null) {
            val flataOut = File(project.projectDir, "build/test-aapt2-res.flata").apply { parentFile.mkdirs() }
            val proc = ProcessBuilder(
                aapt2.absolutePath,
                "compile",
                "--dir",
                androidRes.absolutePath,
                "-o",
                flataOut.absolutePath
            ).redirectErrorStream(true).start()
            val output = proc.inputStream.bufferedReader().use { it.readText() }
            expect(proc.waitFor()).toEqual(0)
            expect(flataOut.isFile && flataOut.length() > 0L).toBe(true)
        }

    }


    it("shared application.icon defaults Android inset to 27% (18% legacy mipmap), explicit Android icon defaults to 16%, and explicit foregroundInsetPercent overrides both", timeoutMs = 60_000L) {
        // 1. Config serialization preserves foregroundInsetPercentExplicitlySet and legacy strings
        val defaultCfg = GenericUiAndroidLauncherIconConfig()
        expect(defaultCfg.foregroundInsetPercent).toEqual(GenericUiAndroidLauncherIconConfig.DEFAULT_FOREGROUND_INSET_PERCENT)
        expect(defaultCfg.foregroundInsetPercentExplicitlySet).toBe(false)
        val roundTrippedDefault = GenericUiAndroidLauncherIconConfig.fromSerializedString(defaultCfg.toSerializedString())
        expect(roundTrippedDefault.foregroundInsetPercent).toEqual(16)
        expect(roundTrippedDefault.foregroundInsetPercentExplicitlySet).toBe(false)

        val explicit16Cfg = GenericUiAndroidLauncherIconConfig().apply {
            foregroundInsetPercent = 16
        }
        expect(explicit16Cfg.foregroundInsetPercentExplicitlySet).toBe(true)
        val roundTrippedExplicit16 = GenericUiAndroidLauncherIconConfig.fromSerializedString(explicit16Cfg.toSerializedString())
        expect(roundTrippedExplicit16.foregroundInsetPercent).toEqual(16)
        expect(roundTrippedExplicit16.foregroundInsetPercentExplicitlySet).toBe(true)

        val legacyDefault = GenericUiAndroidLauncherIconConfig.fromSerializedString(
            "v1|enabled=true|source=null|backgroundColor=b64:I0ZGRkZGRg|foregroundInsetPercent=16|monochrome=true"
        )
        expect(legacyDefault.foregroundInsetPercent).toEqual(16)
        expect(legacyDefault.foregroundInsetPercentExplicitlySet).toBe(false)
        val legacyCustom = GenericUiAndroidLauncherIconConfig.fromSerializedString(
            "v1|enabled=true|source=null|backgroundColor=b64:I0ZGRkZGRg|foregroundInsetPercent=22|monochrome=true"
        )
        expect(legacyCustom.foregroundInsetPercent).toEqual(22)
        expect(legacyCustom.foregroundInsetPercentExplicitlySet).toBe(true)

        val sharedSvgText = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">
              <rect x="0" y="0" width="512" height="512" fill="#E11D48" />
            </svg>
        """.trimIndent()
        val androidOnlySvgText = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="108" height="108">
              <circle cx="54" cy="54" r="44" fill="#10B981" />
            </svg>
        """.trimIndent()
        val androidWindowSvgText = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="108" height="108">
              <rect x="16" y="16" width="76" height="76" rx="12" fill="#3B82F6" />
            </svg>
        """.trimIndent()

        // 2. Shared application.icon -> androidIconExplicitlyProvided=false -> 27% adaptive inset, 0.46 monochrome scale, 18% legacy mipmap inset
        val sharedProj = ProjectBuilder.builder().withName("shared-icon-android").build()
        sharedProj.group = "com.example.sharedicon"
        sharedProj.pluginManager.apply("com.nexustools.genericui")
        val sharedIconFile = File(sharedProj.projectDir, "shared-icon.svg").apply { writeText(sharedSvgText) }
        val sharedExt = sharedProj.extensions.getByType(GenericUiExtension::class.java)
        sharedExt.application {
            icon = "shared-icon.svg"
        }
        expect(GenericUiVariantResolver.resolve(sharedExt, GenericUiVariantScope.ANDROID).androidIconExplicitlyProvided).toBe(false)
        expect(GenericUiVariantResolver.resolve(sharedExt, GenericUiVariantScope.WINDOWS).androidIconExplicitlyProvided).toBe(false)

        val sharedTask = sharedProj.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
        expect(sharedTask.androidIconExplicitlyProvided.get()).toBe(false)
        sharedTask.compileResources()

        val sharedAndroidRes = File(sharedTask.backendOutputDirectory.get().asFile, "android/res")
        expect(File(sharedAndroidRes, "drawable/ic_launcher_foreground.xml").readText().contains("android:inset=\"27%\"")).toBe(true)
        val sharedMonoXml = File(sharedAndroidRes, "drawable/ic_launcher_monochrome.xml").readText()
        expect(sharedMonoXml.contains("android:scaleX=\"0.46\"")).toBe(true)
        expect(sharedMonoXml.contains("android:scaleY=\"0.46\"")).toBe(true)

        val expectedLegacySqBytes = GenericUiDefaultIconProvider.renderLauncherIconPngBytes(
            sourceIconFile = sharedIconFile,
            fallbackSvgText = sharedSvgText,
            targetSize = 192,
            backgroundColorHex = "#FFFFFF",
            insetPercent = 18,
            circularMask = false,
            roundedSquareMask = true
        )
        val expectedLegacyRdBytes = GenericUiDefaultIconProvider.renderLauncherIconPngBytes(
            sourceIconFile = sharedIconFile,
            fallbackSvgText = sharedSvgText,
            targetSize = 192,
            backgroundColorHex = "#FFFFFF",
            insetPercent = 18,
            circularMask = true,
            roundedSquareMask = false
        )
        expect(File(sharedAndroidRes, "mipmap-xxxhdpi/ic_launcher.png").readBytes().contentEquals(expectedLegacySqBytes)).toBe(true)
        expect(File(sharedAndroidRes, "mipmap-xxxhdpi/ic_launcher_round.png").readBytes().contentEquals(expectedLegacyRdBytes)).toBe(true)

        // Explicit foregroundInsetPercent overrides shared 27% default (including explicit 16% and custom 22% used verbatim on legacy mipmaps)
        sharedExt.android {
            launcherIcon {
                foregroundInsetPercent = 22
            }
        }
        sharedTask.compileResources()
        expect(File(sharedAndroidRes, "drawable/ic_launcher_foreground.xml").readText().contains("android:inset=\"22%\"")).toBe(true)
        val expectedExact22SqBytes = GenericUiDefaultIconProvider.renderLauncherIconPngBytes(
            sourceIconFile = sharedIconFile,
            fallbackSvgText = sharedSvgText,
            targetSize = 192,
            backgroundColorHex = "#FFFFFF",
            insetPercent = 22,
            circularMask = false,
            roundedSquareMask = true
        )
        expect(File(sharedAndroidRes, "mipmap-xxxhdpi/ic_launcher.png").readBytes().contentEquals(expectedExact22SqBytes)).toBe(true)

        // 3. Explicit android.launcherIcon.source defaults to 16% adaptive inset and can be overridden
        val launcherSourceProj = ProjectBuilder.builder().withName("explicit-launcher-source").build()
        launcherSourceProj.group = "com.example.launchersrc"
        launcherSourceProj.pluginManager.apply("com.nexustools.genericui")
        File(launcherSourceProj.projectDir, "shared-icon.svg").writeText(sharedSvgText)
        File(launcherSourceProj.projectDir, "android-launcher.svg").writeText(androidOnlySvgText)
        val launcherSourceExt = launcherSourceProj.extensions.getByType(GenericUiExtension::class.java)
        launcherSourceExt.application {
            icon = "shared-icon.svg"
        }
        launcherSourceExt.android {
            launcherIcon {
                source = "android-launcher.svg"
            }
        }
        expect(GenericUiVariantResolver.resolve(launcherSourceExt, GenericUiVariantScope.ANDROID).androidIconExplicitlyProvided).toBe(true)
        val launcherSourceTask = launcherSourceProj.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
        expect(launcherSourceTask.androidIconExplicitlyProvided.get()).toBe(true)
        launcherSourceTask.compileResources()

        val launcherSourceRes = File(launcherSourceTask.backendOutputDirectory.get().asFile, "android/res")
        expect(File(launcherSourceRes, "drawable/ic_launcher_foreground.xml").readText().contains("android:inset=\"16%\"")).toBe(true)
        expect(File(launcherSourceRes, "drawable/ic_launcher_monochrome.xml").readText().contains("android:scaleX=\"0.68\"")).toBe(true)
        expect(File(launcherSourceRes, "drawable/icon.xml").readText().contains("#FF10B981") ||
            File(launcherSourceRes, "drawable/icon.xml").readText().contains("#10b981", ignoreCase = true)).toBe(true)

        launcherSourceExt.android {
            launcherIcon {
                foregroundInsetPercent = 30
            }
        }
        launcherSourceTask.compileResources()
        expect(File(launcherSourceRes, "drawable/ic_launcher_foreground.xml").readText().contains("android:inset=\"30%\"")).toBe(true)

        // 4. Explicit android { icon(...) } and android { window { icon = ... } } default to 16% and use the Android icon
        val androidVariantProj = ProjectBuilder.builder().withName("explicit-android-variant-icon").build()
        androidVariantProj.group = "com.example.androidvariant"
        androidVariantProj.pluginManager.apply("com.nexustools.genericui")
        File(androidVariantProj.projectDir, "shared-icon.svg").writeText(sharedSvgText)
        File(androidVariantProj.projectDir, "android-variant.svg").writeText(androidOnlySvgText)
        File(androidVariantProj.projectDir, "android-window.svg").writeText(androidWindowSvgText)
        val androidVariantExt = androidVariantProj.extensions.getByType(GenericUiExtension::class.java)
        androidVariantExt.application {
            icon = "shared-icon.svg"
        }
        androidVariantExt.android {
            icon("android-variant.svg")
        }
        expect(GenericUiVariantResolver.resolve(androidVariantExt, GenericUiVariantScope.ANDROID).androidIconExplicitlyProvided).toBe(true)
        val androidVariantTask = androidVariantProj.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
        expect(androidVariantTask.androidIconExplicitlyProvided.get()).toBe(true)
        androidVariantTask.compileResources()

        val androidVariantRes = File(androidVariantTask.backendOutputDirectory.get().asFile, "android/res")
        expect(File(androidVariantRes, "drawable/ic_launcher_foreground.xml").readText().contains("android:inset=\"16%\"")).toBe(true)
        expect(File(androidVariantRes, "drawable/icon.xml").readText().contains("#FF10B981") ||
            File(androidVariantRes, "drawable/icon.xml").readText().contains("#10b981", ignoreCase = true)).toBe(true)

        val androidWinProj = ProjectBuilder.builder().withName("explicit-android-window-icon").build()
        androidWinProj.group = "com.example.androidwin"
        androidWinProj.pluginManager.apply("com.nexustools.genericui")
        File(androidWinProj.projectDir, "android-window.svg").writeText(androidWindowSvgText)
        val androidWinExt = androidWinProj.extensions.getByType(GenericUiExtension::class.java)
        androidWinExt.android {
            window {
                icon = "android-window.svg"
            }
        }
        expect(GenericUiVariantResolver.resolve(androidWinExt, GenericUiVariantScope.ANDROID).androidIconExplicitlyProvided).toBe(true)
        val androidWinTask = androidWinProj.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
        androidWinTask.compileResources()
        val androidWinRes = File(androidWinTask.backendOutputDirectory.get().asFile, "android/res")
        expect(File(androidWinRes, "drawable/ic_launcher_foreground.xml").readText().contains("android:inset=\"16%\"")).toBe(true)
        expect(File(androidWinRes, "drawable/icon.xml").readText().contains("#FF3B82F6") ||
            File(androidWinRes, "drawable/icon.xml").readText().contains("#3b82f6", ignoreCase = true)).toBe(true)
    }
}
