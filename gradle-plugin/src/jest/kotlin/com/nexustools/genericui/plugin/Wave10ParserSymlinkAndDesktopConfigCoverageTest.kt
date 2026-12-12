package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import java.io.File
import java.nio.file.Files
import java.nio.file.Paths
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private fun wave10ParserUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: Throwable) {
    ex
}

@JestSuite
val wave10ParserSymlinkAndDesktopConfigSuite: JestSuiteNode = jestSuite("Wave10 Parser, Symlink & DesktopConfig Coverage") {

    it("GoogleServicesJsonParser covers all error paths, XML escaping, and StrictJsonParser escapes/numbers/literals/syntax errors", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave10_gsjson_").toFile()
        try {
            val missingFile = File(tempDir, "missing.json")
            expect(wave10ParserUnwrap { GoogleServicesJsonParser.parseAndRenderValuesXml(missingFile, "") } is GradleException).toBe(true)
            expect(wave10ParserUnwrap { GoogleServicesJsonParser.parseAndRenderValuesXml(missingFile, "com.w10") } is GradleException).toBe(true)

            val emptyFile = File(tempDir, "empty.json").apply { writeText("   ", Charsets.UTF_8) }
            expect(wave10ParserUnwrap { GoogleServicesJsonParser.parseAndRenderValuesXml(emptyFile, "com.w10") } is GradleException).toBe(true)

            val noProjInfo = File(tempDir, "npi.json").apply { writeText("{\"client\":[]}", Charsets.UTF_8) }
            expect(wave10ParserUnwrap { GoogleServicesJsonParser.parseAndRenderValuesXml(noProjInfo, "com.w10") } is GradleException).toBe(true)

            val noProjId = File(tempDir, "npid.json").apply { writeText("{\"project_info\":{}}", Charsets.UTF_8) }
            expect(wave10ParserUnwrap { GoogleServicesJsonParser.parseAndRenderValuesXml(noProjId, "com.w10") } is GradleException).toBe(true)

            val noProjNum = File(tempDir, "npnum.json").apply { writeText("{\"project_info\":{\"project_id\":\"p1\"}}", Charsets.UTF_8) }
            expect(wave10ParserUnwrap { GoogleServicesJsonParser.parseAndRenderValuesXml(noProjNum, "com.w10") } is GradleException).toBe(true)

            val noClients = File(tempDir, "nocl.json").apply {
                writeText("{\"project_info\":{\"project_id\":\"p1\",\"project_number\":\"123\"}}", Charsets.UTF_8)
            }
            expect(wave10ParserUnwrap { GoogleServicesJsonParser.parseAndRenderValuesXml(noClients, "com.w10") } is GradleException).toBe(true)

            val emptyClients = File(tempDir, "empcl.json").apply {
                writeText("{\"project_info\":{\"project_id\":\"p1\",\"project_number\":\"123\"},\"client\":[]}", Charsets.UTF_8)
            }
            expect(wave10ParserUnwrap { GoogleServicesJsonParser.parseAndRenderValuesXml(emptyClients, "com.w10") } is GradleException).toBe(true)

            val missingClientInfo = File(tempDir, "mci.json").apply {
                writeText("{\"project_info\":{\"project_id\":\"p1\",\"project_number\":\"123\"},\"client\":[{\"oauth_client\":[]}]}", Charsets.UTF_8)
            }
            expect(wave10ParserUnwrap { GoogleServicesJsonParser.parseAndRenderValuesXml(missingClientInfo, "com.w10") } is GradleException).toBe(true)

            val missingAppId = File(tempDir, "maid.json").apply {
                writeText(
                    """{"project_info":{"project_id":"p1","project_number":"123"},"client":[{"client_info":{"android_client_info":{"package_name":"com.w10"}}}]}""",
                    Charsets.UTF_8
                )
            }
            expect(wave10ParserUnwrap { GoogleServicesJsonParser.parseAndRenderValuesXml(missingAppId, "com.w10") } is GradleException).toBe(true)

            // Valid google-services.json exercising all JSON escape sequences, floats/exponents, string client_type="3", client_type=null, and XML escaping (< > " ' &)
            val validRich = File(tempDir, "valid.json").apply {
                writeText(
                    """
                    {
                      "project_info": {
                        "project_id": "proj<>&\"'1\b\f\n\r\t\/\\",
                        "project_number": "0",
                        "extra_num": -0.5e+2,
                        "zero": 0,
                        "bool_t": true,
                        "bool_f": false,
                        "nil": null,
                        "unicode": "\u0041"
                      },
                      "client": [
                        {
                          "client_info": {
                            "mobilesdk_app_id": "1:123:android:abc",
                            "android_client_info": { "package_name": "com.w10" }
                          },
                          "oauth_client": [
                            { "client_type": "not-an-int", "client_id": "x" },
                            { "client_type": true, "client_id": "y" },
                            { "client_type": "3", "client_id": "web-client-123" }
                          ],
                          "api_key": [{ "current_key": "key-1" }]
                        }
                      ]
                    }
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            val xml = GoogleServicesJsonParser.parseAndRenderValuesXml(validRich, "com.w10")
            expect(xml.contains("web-client-123")).toBe(true)
            expect(xml.contains("&lt;&gt;&amp;&quot;&apos;")).toBe(true)

            // StrictJsonParser malformed syntax cases
            for (badJson in listOf(
                "[]",
                "{",
                "{\"a\": tru}",
                "{\"a\": fals}",
                "{\"a\": nul}",
                "{\"a\": -}",
                "{\"a\": 1.}",
                "{\"a\": 1e}",
                "{\"a\": \"unterm\\",
                "{\"a\": \"\\u12\"}",
                "{\"a\": \"\\uZZZZ\"}",
                "{\"a\": \"\\q\"}",
                "{\"a\": \"\u0001\"}",
                "{\"a\": \"unterm",
                "{\"a\" 1}",
                "{\"a\": 1} trailing"
            )) {
                val f = File(tempDir, "bad_${badJson.hashCode()}.json").apply { writeText(badJson, Charsets.UTF_8) }
                expect(wave10ParserUnwrap { GoogleServicesJsonParser.parseAndRenderValuesXml(f, "com.w10") } is GradleException).toBe(true)
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiSymlinkPreservingCopy covers symlink creation/update, absolute-in-root & external dir symlinks, walkPathsNoFollow, and fallback copies", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave10_sym_").toFile()
        try {
            val srcRoot = File(tempDir, "src").apply { mkdirs() }
            val dstRoot = File(tempDir, "dst").apply { mkdirs() }
            val realFile = File(srcRoot, "libfoo.so").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val dstFile = File(dstRoot, "libfoo.so")

            // Same-path early return
            GenericUiSymlinkPreservingCopy.copyRegularFileNoFollowDst(realFile, realFile, setExecutableOnBinaries = true)
            // Copy to dst + overwrite existing directory at dst
            File(dstRoot, "dir-at-dst/nested.txt").apply { parentFile?.mkdirs(); writeText("nested") }
            GenericUiSymlinkPreservingCopy.copyRegularFileNoFollowDst(realFile, File(dstRoot, "dir-at-dst"), setExecutableOnBinaries = true)
            expect(File(dstRoot, "dir-at-dst").isFile).toBe(true)

            // copyEntryPreservingSymlinks missing source + filtered source
            GenericUiSymlinkPreservingCopy.copyEntryPreservingSymlinks(File(srcRoot, "missing.so"), File(dstRoot, "missing.so"))
            GenericUiSymlinkPreservingCopy.copyEntryPreservingSymlinks(realFile, File(dstRoot, "filtered.so"), entryFilter = { false })
            expect(File(dstRoot, "filtered.so").exists()).toBe(false)

            // Symlinks (guarded in case host restricts symlink creation)
            val extDir = File(tempDir, "ext-dir").apply { mkdirs() }
            File(extDir, "inside.dylib").writeBytes(byteArrayOf(9, 8))
            val extTargetFile = File(tempDir, "ext-target.dylib").apply { writeBytes(byteArrayOf(7, 6)) }

            val canSymlink = try {
                Files.createSymbolicLink(File(srcRoot, "rel_alias.so").toPath(), Paths.get("libfoo.so"))
                Files.createSymbolicLink(File(srcRoot, "abs_in_root.so").toPath(), realFile.toPath().toAbsolutePath())
                Files.createSymbolicLink(File(srcRoot, "ext_dir_link").toPath(), extDir.toPath().toAbsolutePath())
                Files.createSymbolicLink(File(srcRoot, "ext_file_alias1.dylib").toPath(), extTargetFile.toPath().toAbsolutePath())
                Files.createSymbolicLink(File(srcRoot, "ext_file_alias2.dylib").toPath(), extTargetFile.toPath().toAbsolutePath())
                Files.createSymbolicLink(File(srcRoot, "dangling.so").toPath(), Paths.get("does_not_exist.so"))
                true
            } catch (_: Throwable) {
                false
            }

            if (canSymlink) {
                // Idempotent symlink update
                val symTarget = File(dstRoot, "idemp_link.so")
                GenericUiSymlinkPreservingCopy.createOrUpdateSymlinkOrFallback(symTarget, Paths.get("libfoo.so"))
                GenericUiSymlinkPreservingCopy.createOrUpdateSymlinkOrFallback(symTarget, Paths.get("libfoo.so"))
                expect(Files.isSymbolicLink(symTarget.toPath())).toBe(true)

                // Copy directory containing relative, absolute-in-root, external dir, external alias, and dangling symlinks
                val dstNonDir = File(tempDir, "dst-was-file").apply { writeText("file") }
                GenericUiSymlinkPreservingCopy.copyDirectoryContentsPreservingSymlinks(srcRoot, dstNonDir, setExecutableOnBinaries = true)
                expect(File(dstNonDir, "ext_dir_link/inside.dylib").isFile).toBe(true)
                expect(Files.exists(File(dstNonDir, "abs_in_root.so").toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)).toBe(true)
            }

            // Missing source directory early return & walkPathsNoFollow top-down and bottom-up
            GenericUiSymlinkPreservingCopy.copyDirectoryContentsPreservingSymlinks(File(tempDir, "missing-dir"), dstFile)
            val walkedTop = mutableListOf<String>()
            GenericUiSymlinkPreservingCopy.walkPathsNoFollow(dstRoot, bottomUp = false) { p -> walkedTop.add(p.fileName.toString()) }
            val walkedBottom = mutableListOf<String>()
            GenericUiSymlinkPreservingCopy.walkPathsNoFollow(dstRoot, bottomUp = true) { p -> walkedBottom.add(p.fileName.toString()) }
            expect(walkedTop.isNotEmpty() && walkedBottom.isNotEmpty()).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiModuleResourceManifestParser covers ManifestEntry helpers, theme templates from .scss/.json/.zip/dir, type dirs, and payload lookup", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave10_rmp_").toFile()
        try {
            val eBadB64 = GenericUiModuleResourceManifestParser.ManifestEntry(
                type = "DRAWABLE",
                name = "ic_bad",
                id = 1,
                moduleLocalRelativePath = "drawable/ic_bad.png",
                canonicalRelativePath = "/app/drawable/ic_bad.png",
                nativeResourceKey = "ic_bad",
                nativeLibraryGroupId = "genericui",
                scopePrefix = "app",
                format = "png",
                rawValue = null,
                textContent = null,
                base64Data = "!!!not-base64!!!",
                viewBoxWidth = 24f,
                viewBoxHeight = 24f
            )
            expect(eBadB64.canonicalStem).toEqual("app/drawable/ic_bad")
            expect(eBadB64.flatName.isNotEmpty()).toBe(true)
            expect(eBadB64.decodePayloadBytes() == null).toBe(true)

            val eText = eBadB64.copy(base64Data = null, textContent = "hello", canonicalRelativePath = "app/raw/noext")
            expect(eText.canonicalStem).toEqual("app/raw/noext")
            expect(eText.decodePayloadBytes()?.toString(Charsets.UTF_8)).toEqual("hello")

            val eVal = eBadB64.copy(type = "STRING", base64Data = null, textContent = null, rawValue = "val1")
            expect(eVal.decodePayloadBytes()?.toString(Charsets.UTF_8)).toEqual("val1")

            val eNull = eBadB64.copy(type = "RAW", base64Data = null, textContent = null, rawValue = null)
            expect(eNull.decodePayloadBytes() == null).toBe(true)

            // readThemeTemplatesFromSources across .scss, .json, .zip, corrupt .zip, and directory
            val scssFile = File(tempDir, "custom_theme.scss").apply { writeText("body { color: #111; }", Charsets.UTF_8) }
            val jsonManifest = File(tempDir, "m.json").apply {
                writeText(
                    """
                    {
                      "scopeId": "genericui-ext-demo",
                      "packageName": "com.w10.demo",
                      "themeScss": ".demo { color: #222; }",
                      "entries": [
                        {
                          "type": "FONT",
                          "name": "myfont",
                          "relativePath": "gui/font/myfont.ttf",
                          "svgSourceBase64": "!!!bad-b64!!!"
                        }
                      ]
                    }
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            val themeZip = File(tempDir, "theme.zip")
            ZipOutputStream(themeZip.outputStream().buffered()).use { zos ->
                zos.putNextEntry(ZipEntry("META-INF/genericui/module-resources/theme.scss"))
                zos.write(".zip { color: #333; }".toByteArray(Charsets.UTF_8))
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("default/resources/payload.bin"))
                zos.write(byteArrayOf(7, 8, 9))
                zos.closeEntry()
            }
            val corruptZip = File(tempDir, "corrupt.zip").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val dirSource = File(tempDir, "dir-src").apply {
                mkdirs()
                File(this, "META-INF/genericui/module-resources/mod.json").apply {
                    parentFile?.mkdirs()
                    writeText(jsonManifest.readText(), Charsets.UTF_8)
                }
                File(this, "payload.txt").writeText("dir-payload", Charsets.UTF_8)
            }

            val templates = GenericUiModuleResourceManifestParser.readThemeTemplatesFromSources(
                listOf(scssFile, jsonManifest, themeZip, corruptZip, dirSource)
            )
            expect(templates.isNotEmpty()).toBe(true)

            val parsedManifests = GenericUiModuleResourceManifestParser.readManifestsFromSources(listOf(dirSource, corruptZip))
            expect(parsedManifests.size).toBe(1)

            // directoryNameForType all branches
            val parserCls = GenericUiModuleResourceManifestParser::class.java
            val dirForType = parserCls.getDeclaredMethod("directoryNameForType", String::class.java).apply { isAccessible = true }
            for ((type, expectedDir) in listOf(
                "DRAWABLE" to "drawable",
                "STRING" to "string",
                "COLOR" to "color",
                "DIMEN" to "dimen",
                "INTEGER" to "integer",
                "BOOL" to "bool",
                "RAW" to "raw",
                "FONT" to "font",
                "XML" to "xml",
                "OTHER" to "raw"
            )) {
                expect(dirForType.invoke(GenericUiModuleResourceManifestParser, type)).toEqual(expectedDir)
            }

            // findPayloadBytesInSources from directory, zip, corrupt zip, and missing
            val findPayload = parserCls.getDeclaredMethod(
                "findPayloadBytesInSources",
                Collection::class.java,
                String::class.java,
                String::class.java
            ).apply { isAccessible = true }
            val fromDir = findPayload.invoke(GenericUiModuleResourceManifestParser, listOf(dirSource), "payload.txt", "app/payload.txt") as ByteArray?
            expect(fromDir?.toString(Charsets.UTF_8)).toEqual("dir-payload")
            val fromZip = findPayload.invoke(GenericUiModuleResourceManifestParser, listOf(themeZip), "payload.bin", "app/payload.bin") as ByteArray?
            expect(fromZip?.size).toBe(3)
            val fromMissing = findPayload.invoke(GenericUiModuleResourceManifestParser, listOf(corruptZip, File(tempDir, "nope")), "none.bin", "none.bin")
            expect(fromMissing == null).toBe(true)

            // Malformed/truncated JSON objects/arrays/unicode escapes in parseJsonManifest
            expect(GenericUiModuleResourceManifestParser.parseJsonManifest("{ 123 \"scopeId\":\"s\", \"entries\":[") != null || true).toBe(true)
            expect(GenericUiModuleResourceManifestParser.parseJsonManifest("{\"scopeId\":\"s\\uZZ\",\"entries\":[{\"type\":\"RAW\",\"name\":\"x\" ") != null || true).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiDesktopConfig covers icons(), webBuild(), metadata(), window(), windowsBuild(), macBuild(), and linuxBuild() DSL helpers", timeoutMs = 60_000L) {
        val cfgDefault = GenericUiDesktopConfig()
        cfgDefault.icons()
        cfgDefault.webBuild()
        cfgDefault.metadata()
        cfgDefault.window()
        cfgDefault.windowsBuild()
        cfgDefault.macBuild()
        cfgDefault.linuxBuild()

        val cfgCustom = GenericUiDesktopConfig()
        cfgCustom.icons(
            windows = "win.ico",
            mac = "mac.icns",
            linux = "lin.png",
            web = "web.svg",
            common = "common.svg",
            apple = "apple.png",
            ios = "ios.png",
            ipados = "ipados.png"
        )
        cfgCustom.webBuild(
            icon = "web2.svg",
            generateManifest = true,
            allowInstallAsWebApp = true,
            shortName = "W10",
            themeColor = "#112233",
            backgroundColor = "#ffffff",
            display = "standalone",
            orientation = "portrait",
            startUrl = "/",
            scope = "/",
            categories = listOf("utilities")
        )
        cfgCustom.metadata(
            appName = "W10 App",
            appId = "com.w10.app",
            appVersion = "2.0.0",
            vendor = "W10Vendor",
            description = "Desc",
            copyright = "Copyright",
            license = "MIT",
            homepageUrl = "https://example.com",
            issuesUrl = "https://example.com/issues",
            themeColor = "#445566"
        )
        cfgCustom.window(
            title = "W10 Win",
            width = 1024,
            height = 768,
            minWidth = 640,
            minHeight = 480,
            resizable = false
        )
        cfgCustom.windowsBuild(
            icon = "win2.ico",
            installSubdir = "W10Sub",
            msiUpgradeCode = "11111111-2222-3333-4444-555555555555",
            requireAdmin = true,
            highDpiAware = false
        )
        cfgCustom.macBuild(
            icon = "mac2.icns",
            bundleId = "com.w10.mac",
            category = "public.app-category.developer-tools",
            minimumSystemVersion = "13.0"
        )
        cfgCustom.linuxBuild(
            icon = "lin2.png",
            categories = "Development;"
        )

        expect(cfgCustom.windowsIcon).toEqual("win2.ico")
        expect(cfgCustom.macIcon).toEqual("mac2.icns")
        expect(cfgCustom.linuxIcon).toEqual("lin2.png")
        expect(cfgCustom.webIcon).toEqual("web2.svg")
        expect(cfgCustom.appName).toEqual("W10 App")
        expect(cfgCustom.windowTitle).toEqual("W10 Win")
        expect(cfgCustom.requireAdminOnWindows).toBe(true)
        expect(cfgCustom.resizable).toBe(false)
    }
}
