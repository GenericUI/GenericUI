package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.testfixtures.ProjectBuilder
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.Base64
import javax.imageio.ImageIO

private fun createSolidPngBytes(width: Int, height: Int, rgb: Int): ByteArray {
    val img = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    for (y in 0 until height) {
        for (x in 0 until width) {
            img.setRGB(x, y, rgb)
        }
    }
    return ByteArrayOutputStream().use { baos ->
        ImageIO.write(img, "png", baos)
        baos.toByteArray()
    }
}

private fun createSolidJpgBytes(width: Int, height: Int, color: Color): ByteArray {
    val img = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
    val g = img.createGraphics()
    try {
        g.color = color
        g.fillRect(0, 0, width, height)
    } finally {
        g.dispose()
    }
    return ByteArrayOutputStream().use { baos ->
        ImageIO.write(img, "jpg", baos)
        baos.toByteArray()
    }
}

@JestSuite
val genericUiResourceZeroBakingSuite: JestSuiteNode = jestSuite("GenericUiResourceZeroBaking") {

    it("compileResources emits zero-baked GeneratedResourceRegistry.kt while preserving web staging and native payloads", timeoutMs = 45_000L) {
        val tempDir = Files.createTempDirectory("genericui-zero-bake").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val resDir = File(projDir, "src/commonMain/resources").apply { mkdirs() }

            val pngBytes = createSolidPngBytes(16, 16, 0xFF112233.toInt())
            val samplePngBytes = createSolidPngBytes(12, 12, 0xFF445566.toInt())
            val jpgBytes = createSolidJpgBytes(16, 16, Color(0x77, 0x88, 0x99))
            val svgText = "<svg viewBox='0 0 24 24'><path d='M0 0 L24 24'/></svg>"
            val binBytes = byteArrayOf(0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte(), 0x01, 0x02)
            val readmeText = "Hello zero-baking raw text payload\n"
            val fontBytes = byteArrayOf(0x00, 0x01, 0x00, 0x00, 0x10, 0x20, 0x30, 0x40)
            val xmlText = "<?xml version=\"1.0\" encoding=\"utf-8\"?><config enabled=\"true\"/>\n"
            val scssText = ".zero-bake { color: #0d6efd; }\n"

            File(resDir, "logo.png").writeBytes(pngBytes)
            File(resDir, "drawable/photo.jpg").apply {
                parentFile?.mkdirs()
                writeBytes(jpgBytes)
            }
            File(resDir, "drawable/badge.svg").apply {
                parentFile?.mkdirs()
                writeText(svgText, Charsets.UTF_8)
            }
            File(resDir, "hcc/sample.png").apply {
                parentFile?.mkdirs()
                writeBytes(samplePngBytes)
            }
            File(resDir, "raw/blob.bin").apply {
                parentFile?.mkdirs()
                writeBytes(binBytes)
            }
            File(resDir, "raw/readme.txt").apply {
                parentFile?.mkdirs()
                writeText(readmeText, Charsets.UTF_8)
            }
            File(resDir, "font/custom.ttf").apply {
                parentFile?.mkdirs()
                writeBytes(fontBytes)
            }
            File(resDir, "xml/config.xml").apply {
                parentFile?.mkdirs()
                writeText(xmlText, Charsets.UTF_8)
            }
            File(resDir, "style/app.scss").apply {
                parentFile?.mkdirs()
                writeText(scssText, Charsets.UTF_8)
            }
            File(resDir, "values/strings.xml").apply {
                parentFile?.mkdirs()
                writeText(
                    "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n    <string name=\"app_title\">ZeroBakeApp</string>\n</resources>\n",
                    Charsets.UTF_8
                )
            }

            val ktOutDir = File(tempDir, "kt-out")
            val backendOutDir = File(tempDir, "backends-out")
            val project = ProjectBuilder.builder().withProjectDir(projDir).build()
            val task = project.tasks.register("compileGenericUiResourcesTest", GenericUiResourceCompilerTask::class.java).get().apply {
                resourcesEnabled.set(true)
                projectRootPath.set(projDir.absolutePath)
                resourcePackageName.set("com.example.zerobake.res")
                candidateSourceDirs.set(listOf("src/commonMain/resources"))
                translateForAllBackends.set(true)
                themeColor.set("#0d6efd")
                appName.set("ZeroBakeApp")
                kotlinOutputDirectory.set(ktOutDir)
                backendOutputDirectory.set(backendOutDir)
            }
            task.compileResources()

            val regKt = File(ktOutDir, "com/example/zerobake/res/GeneratedResourceRegistry.kt").readText(Charsets.UTF_8)
            val rKt = File(ktOutDir, "com/example/zerobake/res/R.kt").readText(Charsets.UTF_8)
            val resourceKt = File(ktOutDir, "com/example/zerobake/res/Resource.kt").readText(Charsets.UTF_8)

            // 1. Zero-baking invariants in GeneratedResourceRegistry.kt
            expect(regKt.contains("base64Data = \"")).toBe(false)
            expect(regKt.contains("svgSource = \"")).toBe(false)
            expect(regKt.contains("svgSource = null")).toBe(false)
            expect(regKt.contains("svgPathDataList")).toBe(false)
            expect(regKt.contains("base64Data = null")).toBe(false)
            expect(regKt.contains("registerRawBase64")).toBe(false)
            expect(regKt.contains("registerRawText")).toBe(false)
            expect(regKt.contains("registerStyle(")).toBe(false)

            // Drawables use DrawableResourceID and DrawableResource without null payload fields
            expect(regKt.contains("DrawableResourceID(")).toBe(true)
            expect(regKt.contains("\"logo\", \"app/logo.png\")")).toBe(true)
            expect(regKt.contains("\"photo\", \"app/drawable/photo.jpg\")")).toBe(true)
            expect(regKt.contains("\"badge\", \"app/drawable/badge.svg\")")).toBe(true)
            expect(regKt.contains("viewBoxWidth = 24.0f, viewBoxHeight = 24.0f))")).toBe(true)

            // Nested R.<type>.<path*>.<name> object hierarchy + typed handles + registry init
            expect(rKt.contains("object hcc {")).toBe(true)
            expect(rKt.contains("val sample: DrawableResourceID")).toBe(true)
            expect(resourceKt.contains("object hcc {")).toBe(true)
            expect(resourceKt.contains("val sample: DrawableResourceID")).toBe(true)
            expect(regKt.contains("\"sample\", \"app/hcc/sample.png\")")).toBe(true)

            // RAW, FONT, XML, STYLE register typed ResourceIDs / relative paths only
            expect(regKt.contains("table.registerResourceId(RawResourceID(")).toBe(true)
            expect(regKt.contains("\"blob\", \"app/raw/blob.bin\"))")).toBe(true)
            expect(regKt.contains("\"readme\", \"app/raw/readme.txt\"))")).toBe(true)
            expect(regKt.contains("table.registerFont(FontResourceID(")).toBe(true)
            expect(regKt.contains("\"custom\", \"app/font/custom.ttf\"), \"app/font/custom.ttf\")")).toBe(true)
            expect(regKt.contains("table.registerResourceId(XmlResourceID(")).toBe(true)
            expect(regKt.contains("\"config\", \"app/xml/config.xml\"))")).toBe(true)
            expect(regKt.contains("table.registerResourceId(StyleResourceID(")).toBe(true)
            expect(regKt.contains("\"app\", \"app/style/app.css\"))")).toBe(true)
            expect(regKt.contains("app/style/app.scss")).toBe(false)

            // Scalar STRING constant is still registered with StringResourceID
            expect(regKt.contains("table.registerString(StringResourceID(")).toBe(true)
            expect(regKt.contains("\"app_title\"), \"ZeroBakeApp\")")).toBe(true)

            // 2. Individual files staged under backends/web/ and listed uniquely by canonical path in genericui-resources.json
            val webDir = File(backendOutDir, "web")
            expect(File(webDir, "app/logo.png").readBytes().contentEquals(pngBytes)).toBe(true)
            expect(File(webDir, "app/drawable/photo.jpg").readBytes().contentEquals(jpgBytes)).toBe(true)
            expect(File(webDir, "app/drawable/badge.svg").readText(Charsets.UTF_8)).toBe(svgText)
            expect(File(webDir, "app/hcc/sample.png").readBytes().contentEquals(samplePngBytes)).toBe(true)
            expect(File(webDir, "app/raw/blob.bin").readBytes().contentEquals(binBytes)).toBe(true)
            expect(File(webDir, "app/raw/readme.txt").readText(Charsets.UTF_8)).toBe(readmeText)
            expect(File(webDir, "app/font/custom.ttf").readBytes().contentEquals(fontBytes)).toBe(true)
            expect(File(webDir, "app/xml/config.xml").readText(Charsets.UTF_8)).toBe(xmlText)
            expect(File(webDir, "app/style/app.scss").exists()).toBe(false)

            val webResJson = File(webDir, "genericui-resources.json").readText(Charsets.UTF_8)
            expect(webResJson.contains("\"app/logo.png\":")).toBe(true)
            expect(webResJson.contains("\"path\": \"app/logo.png\"")).toBe(true)
            expect(webResJson.contains("\"app/drawable/photo.jpg\":")).toBe(true)
            expect(webResJson.contains("\"path\": \"app/drawable/photo.jpg\"")).toBe(true)
            expect(webResJson.contains("\"app/drawable/badge.svg\":")).toBe(true)
            expect(webResJson.contains("\"path\": \"app/drawable/badge.svg\"")).toBe(true)
            expect(webResJson.contains("\"app/hcc/sample.png\":")).toBe(true)
            expect(webResJson.contains("\"path\": \"app/hcc/sample.png\"")).toBe(true)
            expect(webResJson.contains("\"app_title\": \"ZeroBakeApp\"")).toBe(true)

            // 3. Manifest & native backends still contain full payloads
            val manifestJson = File(backendOutDir, "manifest/genericui-module-resources.json").readText(Charsets.UTF_8)
            val b64 = Base64.getEncoder()
            expect(manifestJson.contains(b64.encodeToString(pngBytes))).toBe(true)
            expect(manifestJson.contains(b64.encodeToString(jpgBytes))).toBe(true)
            expect(manifestJson.contains(b64.encodeToString(svgText.toByteArray(Charsets.UTF_8)))).toBe(true)
            expect(manifestJson.contains(b64.encodeToString(samplePngBytes))).toBe(true)
            expect(manifestJson.contains(b64.encodeToString(binBytes))).toBe(true)
            expect(manifestJson.contains(b64.encodeToString(readmeText.toByteArray(Charsets.UTF_8)))).toBe(true)
            expect(manifestJson.contains(b64.encodeToString(fontBytes))).toBe(true)
            expect(manifestJson.contains(b64.encodeToString(xmlText.toByteArray(Charsets.UTF_8)))).toBe(true)
            expect(manifestJson.contains(b64.encodeToString(scssText.toByteArray(Charsets.UTF_8)))).toBe(false)
            expect(manifestJson.contains("\"app/style/app.css\"")).toBe(true)
            expect(manifestJson.contains("\"app/style/app.scss\"")).toBe(false)

            val winDir = File(backendOutDir, "windows")
            val winRc = File(winDir, "genericui_resources.rc").readText(Charsets.UTF_8)
            expect(winRc.contains("RCDATA")).toBe(true)
            expect(winRc.contains("IDS_STRING_APP_TITLE")).toBe(true)
            expect(winRc.contains("app.scss")).toBe(false)
            expect(File(winDir, "assets/drawable/logo.png").readBytes().contentEquals(pngBytes)).toBe(true)
            expect(File(winDir, "assets/drawable/photo.jpg").readBytes().contentEquals(jpgBytes)).toBe(true)
            expect(File(winDir, "assets/drawable/badge.svg").readText(Charsets.UTF_8)).toBe(svgText)
            expect(File(winDir, "assets/raw/blob.bin").readBytes().contentEquals(binBytes)).toBe(true)
            expect(File(winDir, "assets/raw/readme.txt").readText(Charsets.UTF_8)).toBe(readmeText)
            expect(File(winDir, "assets/font/custom.ttf").readBytes().contentEquals(fontBytes)).toBe(true)
            expect(File(winDir, "assets/xml/config.xml").readText(Charsets.UTF_8)).toBe(xmlText)
            expect(File(winDir, "assets/style/app.scss").exists()).toBe(false)

            val linuxC = File(backendOutDir, "linux/genericui_app_resources.c").readText(Charsets.UTF_8)
            expect(linuxC.contains("genericui_res_lookup_app")).toBe(true)
            expect(linuxC.contains("\"logo_png\"")).toBe(true)
            expect(linuxC.contains("\"drawable_photo_jpg\"")).toBe(true)
            expect(linuxC.contains("\"drawable_badge_svg\"")).toBe(true)
            expect(linuxC.contains("\"hcc_sample_png\"")).toBe(true)
            expect(linuxC.contains("\"raw_blob_bin\"")).toBe(true)
            expect(linuxC.contains("\"raw_readme_txt\"")).toBe(true)
            expect(linuxC.contains("\"font_custom_ttf\"")).toBe(true)
            expect(linuxC.contains("\"xml_config_xml\"")).toBe(true)
            expect(linuxC.contains("\"style_app_scss\"")).toBe(false)
            expect(linuxC.contains("0xde,0xad,0xbe,0xef")).toBe(true)

            val androidResDir = File(backendOutDir, "android/res")
            expect(File(androidResDir, "drawable/app_logo.png").readBytes().contentEquals(pngBytes)).toBe(true)
            expect(File(androidResDir, "drawable/app_drawable_photo.jpg").readBytes().contentEquals(jpgBytes)).toBe(true)
            expect(File(androidResDir, "drawable/app_drawable_badge.xml").isFile).toBe(true)
            expect(File(androidResDir, "drawable/app_hcc_sample.png").readBytes().contentEquals(samplePngBytes)).toBe(true)
            expect(File(androidResDir, "raw/app_raw_blob.bin").readBytes().contentEquals(binBytes)).toBe(true)
            expect(File(androidResDir, "raw/app_raw_readme.txt").readText(Charsets.UTF_8)).toBe(readmeText)
            expect(File(androidResDir, "font/app_font_custom.ttf").readBytes().contentEquals(fontBytes)).toBe(true)
            expect(File(androidResDir, "xml/app_xml_config.xml").readText(Charsets.UTF_8)).toBe(xmlText)
            expect(File(androidResDir, "values/strings.xml").readText(Charsets.UTF_8).contains("ZeroBakeApp")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("emits nested R category trees without leaf collisions and packages unique scoped web resources with preloadMode", timeoutMs = 45_000L) {
        val tempDir = Files.createTempDirectory("genericui-nested-res-web").toFile()
        try {
            val projDir = File(tempDir, "app").apply { mkdirs() }
            val resDir = File(projDir, "src/commonMain/resources").apply { mkdirs() }
            val svgArrow = "<svg viewBox='0 0 24 24'><path d='M4 4 L20 12 L4 20 Z'/></svg>"
            File(resDir, "drawable/ic_play.svg").apply { parentFile?.mkdirs(); writeText(svgArrow) }
            File(resDir, "drawable/nav/ic_play.svg").apply { parentFile?.mkdirs(); writeText(svgArrow) }
            File(resDir, "raw/shaders/blur.glsl").apply { parentFile?.mkdirs(); writeText("void main() {}") }
            File(resDir, "audio/bell.mp3").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0x49, 0x44, 0x33)) }
            File(resDir, "video/intro.mp4").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0x00, 0x00, 0x00, 0x18)) }
            File(resDir, "font/ui/mono.ttf").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0x00, 0x01, 0x00, 0x00)) }
            File(resDir, "xml/routes/main.xml").apply { parentFile?.mkdirs(); writeText("<routes/>") }
            File(resDir, "styles/app.scss").apply { parentFile?.mkdirs(); writeText(".app-root { color: #0d6efd; }\n") }
            File(resDir, "styles/cards/panel.scss").apply { parentFile?.mkdirs(); writeText(".card-panel { padding: 8px; }\n") }

            val overlayIconB64 = Base64.getEncoder().encodeToString(svgArrow.toByteArray(Charsets.UTF_8))
            val overlayScssB64 = Base64.getEncoder().encodeToString(".gui-overlay { z-index: 100; }\n".toByteArray(Charsets.UTF_8))
            val upstreamManifest = File(tempDir, "overlay-manifest.json").apply {
                writeText(
                    """
                    {
                      "schemaVersion": 2,
                      "scopeId": "genericui-ext-ui-overlay",
                      "moduleByte": 98,
                      "moduleGroupId": "genericui-ext-overlay",
                      "scopePrefix": "gui/ext/ui/overlay",
                      "package": "com.nexustools.genericui.ext.overlay.res",
                      "entries": [
                        {"type":"DRAWABLE","name":"ic_play","id":1644232705,"relativePath":"drawable/ic_play.svg","canonicalRelativePath":"gui/ext/ui/overlay/drawable/ic_play.svg","format":"svg","viewBoxWidth":24.0,"viewBoxHeight":24.0,"svgBase64":"$overlayIconB64"},
                        {"type":"STYLE","name":"style","id":1644953601,"relativePath":"styles/style.scss","canonicalRelativePath":"gui/ext/ui/overlay/styles/style.scss","format":"scss","textBase64":"$overlayScssB64","base64Data":"$overlayScssB64"}
                      ]
                    }
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }

            val ktOutDir = File(tempDir, "kt-out")
            val backendOutDir = File(tempDir, "backends-out")
            val project = ProjectBuilder.builder().withProjectDir(projDir).build()
            val resTask = project.tasks.register("compileNestedResTest", GenericUiResourceCompilerTask::class.java).get().apply {
                resourcesEnabled.set(true)
                projectRootPath.set(projDir.absolutePath)
                resourcePackageName.set("com.example.nested.res")
                candidateSourceDirs.set(listOf("src/commonMain/resources"))
                upstreamResourceManifestPaths.set(listOf(upstreamManifest.absolutePath))
                translateForAllBackends.set(true)
                appName.set("NestedResApp")
                kotlinOutputDirectory.set(ktOutDir)
                backendOutputDirectory.set(backendOutDir)
            }
            resTask.compileResources()

            val rKt = File(ktOutDir, "com/example/nested/res/R.kt").readText(Charsets.UTF_8)
            expect(rKt.contains("object nav {")).toBe(true)
            expect(rKt.contains("val ic_play: DrawableResourceID")).toBe(true)
            expect(rKt.contains("object shaders {")).toBe(true)
            expect(rKt.contains("val blur: RawResourceID")).toBe(true)
            expect(rKt.contains("object audio {")).toBe(true)
            expect(rKt.contains("val bell: RawResourceID")).toBe(true)
            expect(rKt.contains("object video {")).toBe(true)
            expect(rKt.contains("val intro: RawResourceID")).toBe(true)
            expect(rKt.contains("object ui {")).toBe(true)
            expect(rKt.contains("val mono: FontResourceID")).toBe(true)
            expect(rKt.contains("object routes {")).toBe(true)
            expect(rKt.contains("val main: XmlResourceID")).toBe(true)
            expect(rKt.contains("object cards {")).toBe(true)
            expect(rKt.contains("val panel: StyleResourceID")).toBe(true)

            val webResJson = File(backendOutDir, "web/genericui-resources.json").readText(Charsets.UTF_8)
            expect(webResJson.contains("\"app/drawable/ic_play.svg\":")).toBe(true)
            expect(webResJson.contains("\"app/drawable/nav/ic_play.svg\":")).toBe(true)
            expect(webResJson.contains("\"gui/ext/ui/overlay/drawable/ic_play.svg\":")).toBe(true)

            // Package web distribution using staged backend/web outputs + compiled css
            val buildDir = project.layout.buildDirectory.asFile.get().apply { mkdirs() }
            val stagedBackendWeb = File(buildDir, "generated/genericui/resources/backends/web")
            File(backendOutDir, "web").copyRecursively(stagedBackendWeb, overwrite = true)
            val webCssOut = File(buildDir, "generated/genericui/web-css").apply { mkdirs() }
            File(webCssOut, "styles/app.css").apply { parentFile?.mkdirs(); writeText(".app-root { color: #0d6efd; }\n") }
            File(webCssOut, "styles/cards/panel.css").apply { parentFile?.mkdirs(); writeText(".card-panel { padding: 8px; }\n") }
            val distOut = File(tempDir, "dist-web")
            val webDistTask = project.tasks.register("packageWebNestedTest", GenericUiWebDistributionTask::class.java).get().apply {
                projectRootPath.set(projDir.absolutePath)
                projectBuildPath.set(buildDir.absolutePath)
                appName.set("NestedResApp")
                baseName.set("nested-app")
                globalStyleSheet.set("styles/app.scss")
                themeColor.set("#1166ee")
                upstreamResourceManifestPaths.set(listOf(upstreamManifest.absolutePath))
                outputDirectory.set(distOut)
            }
            webDistTask.packageWebDistribution()

            expect(File(distOut, "gui/ext/ui/overlay/styles/style.css").isFile).toBe(true)
            expect(File(distOut, "app/genericui-theme.css").exists()).toBe(false)
            val html = File(distOut, "index.html").readText(Charsets.UTF_8)
            val idxBoot = html.indexOf("gui/bootstrap.min.css?")
            val idxIcons = html.indexOf("gui/bootstrap-icons.min.css?")
            val idxCore = html.indexOf("gui/genericui.css?")
            val idxExt = html.indexOf("gui/ext/ui/overlay/styles/style.css?")
            val idxTheme = html.indexOf("gui/genericui-theme.css?")
            val idxApp = html.indexOf("app/styles/app.css?")
            expect(idxBoot in 0 until idxIcons).toBe(true)
            expect(idxIcons in 0 until idxCore).toBe(true)
            expect(idxCore in 0 until idxExt).toBe(true)
            expect(idxExt in 0 until idxTheme).toBe(true)
            expect(idxTheme in 0 until idxApp).toBe(true)

            val resourcesJson = File(distOut, "resources.json").readText(Charsets.UTF_8)
            expect(resourcesJson.contains("\"id\": \"app/drawable/ic_play\"")).toBe(true)
            expect(resourcesJson.contains("\"id\": \"app/drawable/nav/ic_play\"")).toBe(true)
            expect(resourcesJson.contains("\"id\": \"gui/ext/ui/overlay/drawable/ic_play\"")).toBe(true)
            expect(resourcesJson.contains("\"mimeType\": \"audio/mpeg\"")).toBe(true)
            expect(resourcesJson.contains("\"mimeType\": \"video/mp4\"")).toBe(true)
            expect(resourcesJson.contains("\"preloadMode\": \"image\"")).toBe(true)
            expect(resourcesJson.contains("\"preloadMode\": \"active-link\"")).toBe(true)
            expect(resourcesJson.contains("\"preloadMode\": \"preload-link\"")).toBe(true)
            expect(resourcesJson.contains("\"preloadMode\": \"none\"")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
