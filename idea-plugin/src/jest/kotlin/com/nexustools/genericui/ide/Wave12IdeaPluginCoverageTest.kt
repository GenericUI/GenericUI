package com.nexustools.genericui.ide

import com.nexustools.genericui.ide.generator.GenericUiBuildFileInspector
import com.nexustools.genericui.ide.generator.GenericUiGradleScriptGenerator
import com.nexustools.genericui.ide.model.ExtensionSelection
import com.nexustools.genericui.ide.model.GenericUiDescriptorException
import com.nexustools.genericui.ide.model.GenericUiDescriptorJsonParser
import com.nexustools.genericui.ide.model.GenericUiExtensionCatalog
import com.nexustools.genericui.ide.model.GenericUiExtensionDescriptor
import com.nexustools.genericui.ide.model.GenericUiProjectConfig
import com.nexustools.genericui.ide.model.GenericUiProjectTemplateType
import com.nexustools.genericui.ide.model.GenericUiStarterSnippet
import com.nexustools.genericui.ide.model.GenericUiStarterTemplate
import com.nexustools.genericui.ide.model.GenericUiTargetBackend
import com.nexustools.genericui.ide.service.GenericUiProjectManagerService
import com.nexustools.genericui.ide.ui.GenericUiTargetCheckboxPanel
import com.nexustools.knode.idea.model.KNodeExtensionModule
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.net.URL
import java.net.URLClassLoader
import java.nio.charset.StandardCharsets
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.Collections
import java.util.Enumeration
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private fun w12CleanTempTree(root: Path) {
    if (!Files.exists(root)) return
    Files.walkFileTree(root, object : SimpleFileVisitor<Path>() {
        override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
            if (dir != root && (Files.isSymbolicLink(dir) || attrs.isOther)) {
                Files.deleteIfExists(dir)
                return FileVisitResult.SKIP_SUBTREE
            }
            return FileVisitResult.CONTINUE
        }

        override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
            Files.deleteIfExists(file)
            return FileVisitResult.CONTINUE
        }

        override fun postVisitDirectory(dir: Path, exc: java.io.IOException?): FileVisitResult {
            Files.deleteIfExists(dir)
            return FileVisitResult.CONTINUE
        }
    })
}

private fun w12AssertParseError(block: () -> Unit): GenericUiDescriptorException {
    var caught: GenericUiDescriptorException? = null
    try {
        block()
    } catch (ex: GenericUiDescriptorException) {
        caught = ex
    }
    expect(caught).toBeNotNull()
    return caught!!
}

private fun w12BuildCatalog(): GenericUiExtensionCatalog = GenericUiExtensionCatalog.fromDescriptors(
    listOf(
        GenericUiExtensionDescriptor(
            id = "gpu",
            dslMethodName = "gpu",
            dslAliases = listOf("graphicsGpu", "gpuAlias"),
            category = "Graphics",
            displayName = "GPU (:extensions:graphics:gpu)",
            modulePath = ":extensions:graphics:gpu",
            dslModulePath = ":extensions:graphics:gpu:dsl",
            alienModulePath = ":extensions:graphics:gpu:alien",
            remoteModulePath = ":extensions:graphics:gpu:remote",
            webviewModulePath = ":extensions:graphics:gpu:webview",
            companionModules = mapOf("customrole" to ":extensions:graphics:gpu:customrole"),
            requiredKNodeExtensions = listOf("ipc"),
            enablesGraphicsConfig = true,
            enablesCanvas3dOptions = true
        ),
        GenericUiExtensionDescriptor(
            id = "canvas3d",
            dslMethodName = "canvas3d",
            category = "Graphics",
            displayName = "Canvas 3D (:extensions:graphics:canvas3d)",
            modulePath = ":extensions:graphics:canvas3d",
            requiredExtensions = listOf("gpu", "nonexistent_req"),
            enablesGraphicsConfig = true,
            enablesCanvas3dOptions = true
        ),
        GenericUiExtensionDescriptor(
            id = "dsl",
            dslMethodName = "dsl",
            category = "UI",
            displayName = "DSL (:extensions:ui:dsl)",
            modulePath = ":extensions:ui:dsl",
            activatesCompanionRole = "dsl"
        ),
        GenericUiExtensionDescriptor(
            id = "notifications",
            dslMethodName = "notifications",
            category = "System",
            displayName = "Notifications (:extensions:system:notifications)",
            modulePath = ":extensions:system:notifications",
            supportedBackends = setOf(GenericUiTargetBackend.WINDOWS, GenericUiTargetBackend.MACOS)
        ),
        GenericUiExtensionDescriptor(
            id = "w12synth",
            dslMethodName = "w12synth",
            category = "Other",
            displayName = "W12 Synthetic (:extensions:w12:synth)",
            modulePath = ":extensions:w12:synth"
        ),
        GenericUiExtensionDescriptor(
            id = "media",
            dslMethodName = "media",
            category = "Media",
            displayName = "Media (:extensions:media:media)",
            modulePath = ":extensions:media:media",
            starterTemplates = listOf(
                GenericUiStarterTemplate(
                    id = "media_player",
                    displayName = "Media Player",
                    description = "Starter template with media default extension",
                    defaultExtensions = setOf(
                        ExtensionSelection(
                            extensionId = "media",
                            modulePath = ":extensions:media:media",
                            dslCallName = "media"
                        )
                    )
                )
            ),
            starterSnippets = listOf(
                GenericUiStarterSnippet(
                    id = "media_snippet",
                    imports = listOf("com.nexustools.genericui.component.media.VideoPlayer"),
                    onCreateLines = listOf("VideoPlayer()")
                )
            )
        )
    )
)

@JestSuite
val wave12IdeaPluginCoverageSuite: JestSuiteNode = jestSuite("Wave12IdeaPluginCoverageTest") {

    it("covers GenericUiDescriptorJsonParser bundle/array/index parsing, escapes, numbers, and error diagnostics", timeoutMs = 15_000L) {
        val parser = GenericUiDescriptorJsonParser()

        // Empty and root-type errors
        w12AssertParseError { parser.parseDescriptors("   ", "empty.json") }
        w12AssertParseError { parser.parseDescriptors("   ") }
        w12AssertParseError { parser.parseDescriptors("123", "root-num.json") }
        w12AssertParseError { parser.parseDescriptors("true", "root-bool.json") }
        w12AssertParseError { parser.parseDescriptors("null", "root-null.json") }
        w12AssertParseError { parser.parseDescriptors("{\"other\": 1}", "no-id.json") }
        w12AssertParseError { parser.parseDescriptors("{\"extensions\": [\"bad\"]}", "bad-bundle.json") }
        w12AssertParseError { parser.parseDescriptors("[123]", "bad-array.json") }
        w12AssertParseError { parser.parseDescriptors("{\"displayName\":\"NoPath\"}", "no-module.json") }

        // Index manifests & string-only arrays return empty descriptor list
        expect(parser.parseDescriptors("{\"files\": [\"gpu.json\"]}").isEmpty()).toBe(true)
        expect(parser.parseDescriptors("{\"descriptors\": [\"audio.json\"]}").isEmpty()).toBe(true)
        expect(parser.parseDescriptors("[\"a.json\", \"b.json\"]").isEmpty()).toBe(true)

        expect(parser.parseIndexEntries("[\" a.json \", \"\", 42]", "idx-arr.json")).toEqual(listOf("a.json"))
        expect(parser.parseIndexEntries("{\"files\": [\"f1.json\", \" \"]}")).toEqual(listOf("f1.json"))
        expect(parser.parseIndexEntries("{\"descriptors\": [\"d1.json\"]}")).toEqual(listOf("d1.json"))
        expect(parser.parseIndexEntries("{\"other\": [\"x\"]}").isEmpty()).toBe(true)
        expect(parser.parseIndexEntries("\"plain\"").isEmpty()).toBe(true)

        // Rich descriptor bundle with escapes, number variants, companionModules, templates, snippets, companionFiles
        val bundleJson = """
            {
              "extensions": [
                {
                  "id": "audio",
                  "dslMethodName": "audio()",
                  "dslAliases": ["snd", "sound"],
                  "description": "Escaped: \\ \/ \b \f \n \r \t \u0041",
                  "companionModules": {
                    "dsl": ":extensions:audio:dsl",
                    "alien": ":extensions:audio:alien",
                    "remote": ":extensions:audio:remote",
                    "webview": ":extensions:audio:webview",
                    "emptyRole": "   "
                  },
                  "activatesCompanionRole": "DSL",
                  "supportedBackends": ["windows", "swing"],
                  "enablesGraphicsConfig": "true",
                  "enablesCanvas3dOptions": false,
                  "sortOrder": "42",
                  "starterTemplates": [
                    {
                      "id": "audio_tpl",
                      "displayName": "Audio Studio",
                      "fragmentTitleSuffix": "Audio",
                      "defaultExtensions": [
                        ":extensions:ui:dsl",
                        "gpu",
                        {
                          "modulePath": ":extensions:custom:fx",
                          "dslCallName": "fx",
                          "isCustom": true,
                          "enableDslCompanion": true
                        },
                        {},
                        42
                      ]
                    },
                    {
                      "templateId": "audio_default_ext"
                    },
                    {
                      "displayName": "MissingId"
                    }
                  ],
                  "starterSnippets": [
                    {
                      "id": "s1",
                      "imports": ["a.B"],
                      "dslImports": ["c.D"]
                    }
                  ],
                  "companionFiles": [
                    {
                      "relativePath": "src/main/Helper.kt",
                      "description": "Helper",
                      "content": "class Helper",
                      "dslContent": "class DslHelper"
                    },
                    {
                      "relativePath": "",
                      "content": "ignored"
                    },
                    {
                      "relativePath": "noContent.kt"
                    }
                  ]
                },
                {
                  "modulePath": ":extensions:device:bluetooth",
                  "numberSample": -12.34e+5,
                  "expNeg": 1E-2,
                  "nothing": null,
                  "emptyObj": {}
                },
                {
                  "modulePath": ":extensions:network:ws"
                },
                {
                  "modulePath": ":extensions:media:video"
                },
                {
                  "modulePath": ":thirdparty:widgets"
                },
                {
                  "modulePath": ":"
                }
              ]
            }
        """.trimIndent()
        val parsed = parser.parseDescriptors(bundleJson, "bundle.json")
        expect(parsed.size).toBe(6)
        val audio = parsed[0]
        expect(audio.modulePath).toEqual(":extensions:audio")
        expect(audio.dslMethodName).toEqual("audio")
        expect(audio.dslAliases).toEqual(listOf("snd", "sound"))
        expect(audio.hasDslModule).toBe(true)
        expect(audio.hasAlienModule).toBe(true)
        expect(audio.hasRemoteModule).toBe(true)
        expect(audio.hasWebViewModule).toBe(true)
        expect(audio.enablesGraphicsConfig).toBe(true)
        expect(audio.sortOrder).toBe(42)
        expect(audio.starterTemplates.size).toBe(2)
        expect(audio.starterTemplates[1].defaultExtensions.first().extensionId).toEqual("audio")
        expect(audio.companionFiles.size).toBe(1)

        expect(parsed[1].category).toEqual("Device")
        expect(parsed[2].category).toEqual("Network")
        expect(parsed[3].category).toEqual("Media")
        expect(parsed[4].category).toEqual("Thirdparty")
        expect(parsed[5].category).toEqual("Other")

        // Single-object array parse
        val arrParsed = parser.parseDescriptors("[{\"modulePath\":\":extensions:data:kv\"}]")
        expect(arrParsed.size).toBe(1)

        // Malformed JSON error cases
        val badPayloads = listOf(
            "{} trailing",
            "@",
            "{\"a\" 1}",
            "{\"a\":",
            "{\"a\":1 \"b\":2}",
            "{\"a\":1",
            "[1",
            "[1 2]",
            "\"unterminated",
            "\"bad\\",
            "\"bad\\q\"",
            "\"bad\\u12\"",
            "\"bad\\uZZZZ\"",
            "truX",
            "nulX",
            "-",
            "{\"a\": \"unclosed}"
        )
        for (bad in badPayloads) {
            w12AssertParseError { parser.parseDescriptors(bad, "bad.json") }
        }
    }

    it("covers GenericUiExtensionDescriptor, GenericUiExtensionCatalog lookups/discovery/archives/classloaders, and GenericUiProjectConfig", timeoutMs = 15_000L) {
        val catalog = w12BuildCatalog()
        val gpu = catalog.findById("gpu")!!
        expect(gpu.dslAliases).toEqual(listOf("graphicsGpu", "gpuAlias"))
        expect(gpu.dslModulePath).toEqual(":extensions:graphics:gpu:dsl")
        expect(gpu.alienModulePath).toEqual(":extensions:graphics:gpu:alien")
        expect(gpu.remoteModulePath).toEqual(":extensions:graphics:gpu:remote")
        expect(gpu.webviewModulePath).toEqual(":extensions:graphics:gpu:webview")
        expect(gpu.companionModules["customrole"]).toEqual(":extensions:graphics:gpu:customrole")
        expect(gpu.requiredKNodeExtensions).toEqual(listOf("ipc"))
        expect(gpu.hasDslModule).toBe(true)
        expect(gpu.hasAlienModule).toBe(true)
        expect(gpu.hasRemoteModule).toBe(true)
        expect(gpu.hasWebViewModule).toBe(true)
        expect(gpu.companionModuleForRole("unknown")).toBeNull()

        val gpuStandalone = GenericUiExtensionDescriptor(
            id = "g2",
            dslMethodName = "g2",
            category = "Graphics",
            displayName = "G2",
            modulePath = ":extensions:graphics:g2",
            dslModulePath = ":extensions:graphics:g2:dsl",
            alienModulePath = ":extensions:graphics:g2:alien",
            remoteModulePath = ":extensions:graphics:g2:remote",
            webviewModulePath = ":extensions:graphics:g2:webview",
            supportedBackends = setOf(GenericUiTargetBackend.WINDOWS)
        )
        expect(gpuStandalone.companionModuleForRole("dsl")).toEqual(":extensions:graphics:g2:dsl")
        expect(gpuStandalone.companionModuleForRole("alien")).toEqual(":extensions:graphics:g2:alien")
        expect(gpuStandalone.companionModuleForRole("remote")).toEqual(":extensions:graphics:g2:remote")
        expect(gpuStandalone.companionModuleForRole("webview")).toEqual(":extensions:graphics:g2:webview")
        expect(gpuStandalone.isSupportedOn(GenericUiTargetBackend.WINDOWS)).toBe(true)
        expect(gpuStandalone.isSupportedOn(GenericUiTargetBackend.MACOS)).toBe(false)
        expect(gpuStandalone.supportedBackendSet()).toEqual(setOf(GenericUiTargetBackend.WINDOWS))
        expect(gpu.isSupportedOn(GenericUiTargetBackend.MACOS)).toBe(true)
        expect(gpu.supportedBackendSet()).toEqual(GenericUiTargetBackend.entries.toSet())
        expect(gpu.matchesCallName("   ")).toBe(false)
        expect(gpu.matchesIdentifier("")).toBe(false)
        expect(gpu.matchesIdentifier(":extensions:graphics:gpu:dsl")).toBe(true)
        expect(gpu.matchesIdentifier(":extensions:graphics:gpu:alien")).toBe(true)
        expect(gpu.matchesIdentifier(":extensions:graphics:gpu:remote")).toBe(true)
        expect(gpu.matchesIdentifier(":extensions:graphics:gpu:webview")).toBe(true)

        // Catalog lookup branches
        expect(catalog.findById("")).toBeNull()
        expect(catalog.findByModulePath("")).toBeNull()
        expect(catalog.findByCallName("")).toBeNull()
        expect(catalog.findByPropertyName("")).toBeNull()
        expect(catalog.findByPropertyName("gpuEnabled")?.id).toEqual("gpu")
        expect(catalog.findByPropertyName("useGpu")?.id).toEqual("gpu")
        expect(catalog.findByPropertyName("unknownFlag")).toBeNull()
        expect(catalog.find("")).toBeNull()
        expect(catalog.findTemplateById("")).toBeNull()
        expect(catalog.descriptorFor(ExtensionSelection(extensionId = "gpu", modulePath = "", dslCallName = ""))?.id).toEqual("gpu")
        expect(catalog.descriptorFor(ExtensionSelection(extensionId = "", modulePath = "", dslCallName = "gpuAlias"))?.id).toEqual("gpu")

        // Transitive + custom normalization + companion role + snippets/files
        val customWithoutFlag = ExtensionSelection(extensionId = "", modulePath = ":thirdparty:raw", dslCallName = "", enableDslCompanion = true, isCustom = false)
        val resolvedWithCustom = catalog.resolveTransitive(
            setOf(ExtensionSelection.byId("canvas3d", catalog), ExtensionSelection.byId("dsl", catalog), customWithoutFlag),
            setOf(GenericUiTargetBackend.WINDOWS)
        )
        expect(resolvedWithCustom.any { it.modulePath == ":thirdparty:raw" && it.isCustom }).toBe(true)
        expect(catalog.resolveDescriptors(resolvedWithCustom).isNotEmpty()).toBe(true)
        val modPaths = catalog.resolveModulePaths(resolvedWithCustom)
        expect(":thirdparty:raw:dsl" in modPaths).toBe(true)
        expect(catalog.isCompanionRoleEnabled("", resolvedWithCustom)).toBe(false)
        expect(catalog.isCompanionRoleEnabled("dsl", resolvedWithCustom)).toBe(true)
        expect(catalog.isCompanionRoleEnabled("dsl", setOf(ExtensionSelection.custom(":foo:dsl")))).toBe(true)
        expect(catalog.isGraphicsConfigActive(setOf(ExtensionSelection.custom(GenericUiExtensionCatalog.GRAPHICS_GPU_MODULE_PATH)))).toBe(true)
        expect(catalog.isCanvas3dOptionsActive(setOf(ExtensionSelection.custom(GenericUiExtensionCatalog.GRAPHICS_CANVAS3D_MODULE_PATH)))).toBe(true)
        expect(catalog.starterSnippetsFor(setOf(ExtensionSelection.byId("media", catalog)), "standard_fragment").size).toBe(1)
        expect(catalog.companionFilesFor(setOf(ExtensionSelection.byId("media", catalog))).isEmpty()).toBe(true)

        // GenericUiProjectConfig methods
        val cfg = GenericUiProjectConfig(
            projectName = "CfgApp",
            packageName = "com.example.cfg",
            projectRootPath = "",
            selectedBackends = setOf(GenericUiTargetBackend.SWING, GenericUiTargetBackend.WINDOWS, GenericUiTargetBackend.MACOS, GenericUiTargetBackend.ANDROID, GenericUiTargetBackend.WEB),
            selectedExtensions = setOf(ExtensionSelection.byId("gpu", catalog)),
            customExtensionPaths = setOf(":thirdparty:alpha", "  "),
            selectedExtraKNodeExtensions = setOf(KNodeExtensionModule.MYSQL),
            templateId = "media_player"
        )
        expect(cfg.isCanvas3dOptionsSelected(catalog)).toBe(true)
        expect(cfg.effectiveSwingUseVulkan(catalog)).toBe(true)
        expect(cfg.effectiveBundleAngleOnWindows(catalog)).toBe(true)
        expect(cfg.effectiveBundleMoltenVkOnApple(catalog)).toBe(true)
        expect(cfg.effectiveBundleShaderc(catalog)).toBe(true)
        expect(cfg.resolveTemplate(catalog).id).toEqual("media_player")
        expect(cfg.copy(templateId = "standard_fragment").resolveTemplate(catalog).id).toEqual("standard_fragment")
        expect(cfg.copy(templateId = "missing_tpl").resolveTemplate(catalog).id).toEqual("standard_fragment")
        expect(cfg.autoRequiredKNodeExtensionReasons(catalog).containsKey(KNodeExtensionModule.IPC)).toBe(true)
        expect(KNodeExtensionModule.IPC in cfg.autoRequiredKNodeExtensions(catalog)).toBe(true)
        expect(KNodeExtensionModule.MYSQL in cfg.resolvedKNodeExtensions(catalog)).toBe(true)
        expect(cfg.toKNodeConfig(catalog).projectName).toEqual("CfgApp")
        expect(cfg.requiresSystemModule()).toBe(true)
        expect(cfg.requiresJvmModule()).toBe(true)
        expect(cfg.requiresAppleModule()).toBe(true)
        expect(cfg.requiresDesktopModule()).toBe(true)
        expect(cfg.requiresSharedDesktop()).toBe(true)
        expect(cfg.requiresSharedMobile()).toBe(true)
        expect(cfg.requiresWebModule()).toBe(true)
        expect(cfg.isExtensionSelected(":extensions:graphics:gpu:dsl", catalog)).toBe(true)

        // Workspace + Archive + Custom ClassLoader discovery
        val tmp = Files.createTempDirectory("w12_catalog_disc_")
        try {
            val libDir = tmp.resolve("lib/GenericUI")
            val extDir = libDir.resolve("extensions/custom/build/resources/main/META-INF/genericui/extensions")
            Files.createDirectories(extDir)
            Files.writeString(
                extDir.resolve("ws_ext.json"),
                """{"modulePath":":extensions:custom:ws","id":"ws","category":"MiscCustom"}""",
                StandardCharsets.UTF_8
            )
            val genDir = libDir.resolve("extensions/sub/build/generated/genericui/META-INF/genericui/extensions")
            Files.createDirectories(genDir)
            Files.writeString(
                genDir.resolve("gen_ext.json"),
                """{"modulePath":":extensions:custom:gen","id":"gen"}""",
                StandardCharsets.UTF_8
            )
            val projResDir = tmp.resolve("src/main/resources/META-INF/genericui/extensions")
            Files.createDirectories(projResDir)
            Files.writeString(
                projResDir.resolve("proj_local.json"),
                """{"modulePath":":extensions:custom:projlocal","id":"projlocal"}""",
                StandardCharsets.UTF_8
            )

            // Direct .json / .txt / missing path discovery
            val singleJson = tmp.resolve("single.json")
            Files.writeString(singleJson, """{"modulePath":":extensions:custom:single","id":"single"}""", StandardCharsets.UTF_8)
            val ignoredTxt = tmp.resolve("ignored.txt")
            Files.writeString(ignoredTxt, "ignore", StandardCharsets.UTF_8)

            // .zip and .jar archives
            val zipFile = tmp.resolve("ext-bundle.zip")
            ZipOutputStream(Files.newOutputStream(zipFile)).use { zos ->
                zos.putNextEntry(ZipEntry("META-INF/genericui/extensions/"))
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("META-INF/genericui/extensions/from_zip.json"))
                zos.write("""{"modulePath":":extensions:custom:fromzip","id":"fromzip"}""".toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }
            val jarFile = tmp.resolve("ext-bundle.jar")
            JarOutputStream(Files.newOutputStream(jarFile)).use { jos ->
                jos.putNextEntry(JarEntry("default/resources/META-INF/genericui/extensions/from_jar.json"))
                jos.write("""{"modulePath":":extensions:custom:fromjar","id":"fromjar"}""".toByteArray(StandardCharsets.UTF_8))
                jos.closeEntry()
            }

            // Directory with spaces for URI/URL fallback paths
            val spacedDir = tmp.resolve("dir with spaces/META-INF/genericui/extensions")
            Files.createDirectories(spacedDir)
            Files.writeString(
                spacedDir.resolve("spaced.json"),
                """{"modulePath":":extensions:custom:spaced","id":"spaced"}""",
                StandardCharsets.UTF_8
            )

            val wsDiscovered = GenericUiExtensionCatalog.discover(
                genericUiLibPath = singleJson.toString(),
                projectRootDir = tmp,
                classLoader = null
            )
            expect(wsDiscovered.findById("single")).toBeNotNull()
            expect(wsDiscovered.findById("projlocal")).toBeNotNull()

            val zipDiscovered = GenericUiExtensionCatalog.discover(
                genericUiLibPath = zipFile.toString(),
                projectRootDir = null,
                classLoader = null
            )
            expect(zipDiscovered.findById("fromzip")).toBeNotNull()

            val txtDiscovered = GenericUiExtensionCatalog.discover(
                genericUiLibPath = ignoredTxt.toString(),
                projectRootDir = tmp.resolve("does_not_exist"),
                classLoader = null
            )
            expect(txtDiscovered.isEmpty()).toBe(true)

            // Custom ClassLoader serving directory URL, jar URL, index.txt, and index.json
            val customCl = object : URLClassLoader(emptyArray(), null) {
                private val resourcesMap = mapOf(
                    "${GenericUiExtensionCatalog.DESCRIPTOR_RESOURCE_DIR}/txt_entry.json" to
                        """{"modulePath":":extensions:custom:txtentry","id":"txtentry"}""",
                    "${GenericUiExtensionCatalog.DESCRIPTOR_RESOURCE_DIR}/json_entry.json" to
                        """{"modulePath":":extensions:custom:jsonentry","id":"jsonentry"}""",
                    "${GenericUiExtensionCatalog.DESCRIPTOR_RESOURCE_DIR}/index.txt" to
                        "# comment\ntxt_entry.json\n",
                    "${GenericUiExtensionCatalog.DESCRIPTOR_RESOURCE_DIR}/index.json" to
                        """["META-INF/genericui/extensions/json_entry.json"]"""
                )

                override fun getResources(name: String): Enumeration<URL> {
                    return when (name) {
                        GenericUiExtensionCatalog.DESCRIPTOR_RESOURCE_DIR -> {
                            val dirUrl = spacedDir.toUri().toURL()
                            val jarUrl = URL("jar:${jarFile.toUri().toURL()}!/${GenericUiExtensionCatalog.DESCRIPTOR_RESOURCE_DIR}")
                            Collections.enumeration(listOf(dirUrl, jarUrl))
                        }
                        "${GenericUiExtensionCatalog.DESCRIPTOR_RESOURCE_DIR}/index.txt" -> {
                            val f = tmp.resolve("index.txt")
                            Files.writeString(f, resourcesMap.getValue(name), StandardCharsets.UTF_8)
                            Collections.enumeration(listOf(f.toUri().toURL()))
                        }
                        "${GenericUiExtensionCatalog.DESCRIPTOR_RESOURCE_DIR}/index.json" -> {
                            val f = tmp.resolve("index.json")
                            Files.writeString(f, resourcesMap.getValue(name), StandardCharsets.UTF_8)
                            Collections.enumeration(listOf(f.toUri().toURL()))
                        }
                        else -> Collections.emptyEnumeration()
                    }
                }

                override fun getResourceAsStream(name: String): InputStream? =
                    resourcesMap[name]?.toByteArray(StandardCharsets.UTF_8)?.let(::ByteArrayInputStream)
            }
            customCl.use { cl ->
                val clDiscovered = GenericUiExtensionCatalog.discover(
                    genericUiLibPath = "",
                    projectRootDir = tmp,
                    classLoader = cl
                )
                expect(clDiscovered.findById("spaced")).toBeNotNull()
                expect(clDiscovered.findById("fromjar")).toBeNotNull()
                expect(clDiscovered.findById("txtentry")).toBeNotNull()
                expect(clDiscovered.findById("jsonentry")).toBeNotNull()
                expect(clDiscovered.findById("ws")).toBeNotNull()
                expect(clDiscovered.findById("gen")).toBeNotNull()
            }
        } finally {
            w12CleanTempTree(tmp)
        }
    }

    it("covers GenericUiBuildFileInspector, GenericUiGradleScriptGenerator, GenericUiProjectManagerService, and GenericUiTargetCheckboxPanel remaining branches", timeoutMs = 15_000L) {
        val catalog = w12BuildCatalog()
        val generator = GenericUiGradleScriptGenerator(catalog)
        val inspector = GenericUiBuildFileInspector(generator, catalog)

        // Backends preset calls & aliases + disabled calls/blocks/properties + configured blocks + comments
        val inspected = inspector.inspectBuildGradleKts(
            """
            genericui {
                app {
                    id = "com.w12.app"
                    name = "W12AppName"
                }
                application {
                    baseName = "W12Base"
                }
                backends {
                    allNativeDesktop()
                    windows(false)
                    allDesktop()
                    allMobile()
                    all()
                    mac()
                    mac(false)
                    ipad()
                    ipad(false)
                    swing {
                        useLwjglGL = false
                        useVulkan = false
                    }
                }
                graphics {
                    bundleAngleOnWindows = false
                    bundleMoltenVkOnApple = false
                    bundleShaderc = false
                }
                theme {
                    mode = "dark"
                    styleSheet = "styles/custom.scss"
                }
                window {
                    alwaysOnTop()
                    aspectRatio = 4 / 3
                }
                extensions {
                    // line comment
                    /* block comment */
                    gpu("custom-arg")
                    canvas3d {
                        maxLights = 4
                    }
                    gpu(false)
                    canvas3d { enabled = false }
                    media = true
                    media = false
                    unknownProp = 123
                    unknownBlock { nested { a = 1 } }
                    custom("")
                    custom(":thirdparty:dslcomp", true)
                    custom(":extensions:ui:dsl")
                    (ignoredGroup)
                    { ignoredBraces }
                }
            }
            """.trimIndent(),
            projectName = "FallbackName",
            projectRootPath = ".",
            catalog = null
        )
        val unclosedParsed = inspector.parseExtensionsBlock(
            """
            genericui {
                extensions {
                    unclosedBlock {
                }
            }
            """.trimIndent(),
            catalog = catalog
        )
        expect(unclosedParsed.selectedExtensions.isEmpty()).toBe(true)
        expect(inspected.packageName).toEqual("com.w12.app")
        expect(inspected.projectName).toEqual("W12AppName")
        expect(inspected.swingUseLwjglGL).toBe(false)
        expect(inspected.swingUseVulkan).toBe(false)
        expect(inspected.bundleAngleOnWindows).toBe(false)
        expect(inspected.bundleMoltenVkOnApple).toBe(false)
        expect(inspected.bundleShaderc).toBe(false)
        expect(inspected.themeMode).toEqual("dark")
        expect(inspected.globalStyleSheet).toEqual("styles/custom.scss")
        expect(inspected.windowAlwaysOnTop).toBe(true)
        expect(inspected.windowAspectRatioWidth).toBe(4)
        expect(inspected.windowAspectRatioHeight).toBe(3)
        expect(":thirdparty:dslcomp" in inspected.customExtensionPaths).toBe(true)

        val bareWindowScript = inspector.inspectBuildGradleKts(
            """
            genericui {
                application { baseName = "OnlyBase" }
                window {
                    alwaysOnTop
                }
            }
            """.trimIndent(),
            catalog = catalog
        )
        expect(bareWindowScript.projectName).toEqual("OnlyBase")
        expect(bareWindowScript.windowAlwaysOnTop).toBe(true)

        // parseSelectedExtensions & malformed replaceTopLevelBlock
        val selOnly = inspector.parseSelectedExtensions("genericui { extensions { media() } }", catalog)
        expect(selOnly.any { it.extensionId == "media" }).toBe(true)
        val appended = inspector.updateBuildGradleKts("// empty", inspected, catalog)
        expect(appended.contains("genericui {")).toBe(true)
        expect(inspector.updateBuildGradleKts("genericui { unclosed", inspected, catalog)).toEqual("genericui { unclosed")

        // Generator branches: knodeLibPath, custom selection with empty modulePath + configuredBlock, preserved statements
        val genCfg = GenericUiProjectConfig(
            projectName = "GenW12",
            packageName = "com.w12.gen",
            projectRootPath = "",
            knodeLibPath = "D:/knode",
            selectedExtensions = setOf(
                ExtensionSelection.byId("gpu", catalog),
                ExtensionSelection(extensionId = "inlineOnly", modulePath = "", dslCallName = "inlineOnly", isCustom = true),
                ExtensionSelection(extensionId = "plainDsl", modulePath = "", dslCallName = "plainDsl", isCustom = true)
            ),
            customExtensionPaths = setOf("", ":extensions:graphics:gpu", ":thirdparty:extra"),
            configuredExtensionBlocks = mapOf(
                "graphicsGpu" to "gpu {\n    preferDiscrete = true\n}",
                "inlineOnly" to "inlineOnly {\n    enabled = true\n}"
            ),
            preservedExtensionStatements = listOf("   ", "customPreserved()"),
            compileSass = true,
            globalStyleSheet = "styles/main.scss"
        )
        val genDsl = generator.generateGenericUiDslBlock(genCfg, null)
        expect(genDsl.contains("preferDiscrete = true")).toBe(true)
        expect(genDsl.contains("inlineOnly {")).toBe(true)
        expect(genDsl.contains("plainDsl()")).toBe(true)
        expect(genDsl.contains("custom(\":thirdparty:extra\")")).toBe(true)
        expect(genDsl.contains("customPreserved()")).toBe(true)
        val settingsText = generator.generateSettingsGradleKts(genCfg.toKNodeConfig(catalog))
        expect(settingsText.contains("includeBuild(realBuildDir(\"lib/knode\"))")).toBe(true)
        val genSettingsText = generator.generateSettingsGradleKts(genCfg)
        expect(genSettingsText.contains("includeBuild(realBuildDir(\"lib/knode\"))")).toBe(true)

        // Service resolveCatalog merge rules: discovered overrides defaultCatalog on same modulePath
        val tmpProj = Files.createTempDirectory("w12_svc_proj_")
        try {
            val svcEmptyDefault = GenericUiProjectManagerService(defaultCatalog = GenericUiExtensionCatalog.empty())
            val svcWithDefault = GenericUiProjectManagerService(defaultCatalog = catalog)

            val localDescDir = tmpProj.resolve("META-INF/genericui/extensions")
            Files.createDirectories(localDescDir)
            Files.writeString(
                localDescDir.resolve("override_gpu.json"),
                """{"id":"gpu","modulePath":":extensions:graphics:gpu","displayName":"Overridden GPU","dslMethodName":"gpu"}""",
                StandardCharsets.UTF_8
            )
            val merged = svcWithDefault.resolveCatalog(genericUiLibPath = "", projectDir = tmpProj)
            expect(merged.findById("gpu")?.displayName).toEqual("Overridden GPU")
            expect(merged.findByModulePath(":extensions:media:media")).toBeNotNull()
            expect(merged.findById("w12synth")).toBeNotNull()
            expect(svcEmptyDefault.resolveCatalog(genericUiLibPath = "", projectDir = tmpProj).findById("gpu")?.displayName).toEqual("Overridden GPU")

            val noDiscoveredDir = Files.createTempDirectory("w12_empty_proj_")
            try {
                // Using null classLoader check via discover() vs resolveCatalog with no local descriptors
                val res = svcWithDefault.resolveCatalog(genericUiLibPath = "", projectDir = noDiscoveredDir)
                expect(res.findByModulePath(":extensions:graphics:gpu")).toBeNotNull()
                expect(res.findById("w12synth")).toBeNotNull()

                // Missing build.gradle.kts in loadProjectConfig & updateProjectTargetsAndExtensions
                Files.writeString(noDiscoveredDir.resolve("settings.gradle.kts"), "// no rootProject.name", StandardCharsets.UTF_8)
                val loadedNoBuild = svcWithDefault.loadProjectConfig(noDiscoveredDir, catalog)
                expect(loadedNoBuild.projectName).toEqual(noDiscoveredDir.fileName.toString())

                svcWithDefault.updateProjectTargetsAndExtensions(
                    projectDir = noDiscoveredDir,
                    updatedBackends = setOf(GenericUiTargetBackend.WINDOWS),
                    updatedExtensions = setOf(ExtensionSelection.byId("notifications", catalog)),
                    updatedCustomExtensionPaths = setOf(":thirdparty:added", ""),
                    updatedExtraKNodeExtensions = setOf(KNodeExtensionModule.MYSQL),
                    bundleAngleOnWindows = null,
                    bundleMoltenVkOnApple = null,
                    bundleShaderc = null,
                    catalogOverride = catalog
                )
                val updatedFromScratch = svcWithDefault.loadProjectConfig(noDiscoveredDir, catalog)
                expect(updatedFromScratch.isExtensionSelected("notifications", catalog)).toBe(true)
                expect(Files.isRegularFile(noDiscoveredDir.resolve("build.gradle.kts"))).toBe(true)
            } finally {
                w12CleanTempTree(noDiscoveredDir)
            }
        } finally {
            w12CleanTempTree(tmpProj)
        }

        // GenericUiProjectTemplateType coverage
        expect(GenericUiProjectTemplateType.WIZARD_PAGE_SYSTEM.toString().isNotEmpty()).toBe(true)
        expect(GenericUiProjectTemplateType.fromId("wizard_page_system")).toEqual(GenericUiProjectTemplateType.WIZARD_PAGE_SYSTEM)

        // GenericUiTargetCheckboxPanel edge cases
        val panel = GenericUiTargetCheckboxPanel(scriptGenerator = generator, initialCatalog = catalog)
        panel.windowAspectRatioComboBox.isEditable = true
        panel.windowAspectRatioComboBox.selectedItem = "0:9"
        expect(panel.getSelectedWindowAspectRatio()).toBeNull()
        panel.windowAspectRatioComboBox.selectedItem = "16:-1"
        expect(panel.getSelectedWindowAspectRatio()).toBeNull()
        panel.windowAspectRatioComboBox.selectedItem = "bad:9"
        expect(panel.getSelectedWindowAspectRatio()).toBeNull()
        panel.windowAspectRatioComboBox.selectedItem = "9:bad"
        expect(panel.getSelectedWindowAspectRatio()).toBeNull()
        panel.setSelectedWindowAspectRatio(0, 9)
        expect(panel.getSelectedWindowAspectRatio()).toBeNull()
        panel.setSelectedWindowAspectRatio(16, -1)
        expect(panel.getSelectedWindowAspectRatio()).toBeNull()
        expect(panel.checkboxForExtension("nonexistent_ext")).toBeNull()
        panel.setSelectedExtensions(
            setOf(
                ExtensionSelection.byId("gpu", catalog),
                ExtensionSelection.custom(":thirdparty:fromSel")
            )
        )
        expect(panel.isExtensionSelected(":thirdparty:fromSel")).toBe(true)
        panel.setSelectedBackends(setOf(GenericUiTargetBackend.WINDOWS))
        panel.setExtensionSelected("canvas3d", true)
        expect(panel.isExtensionSelected("canvas3d")).toBe(true)
        panel.setSelectedBackends(setOf(GenericUiTargetBackend.GTK))
        panel.setExtensionSelected("notifications", true)
        expect(panel.isExtensionSelected("notifications")).toBe(false)
        panel.selectedTemplateId = "wizard_page_system"
        expect(panel.selectedTemplate.id).toEqual("wizard_page_system")
        panel.selectedTemplateId = "media_player"
        expect(panel.selectedTemplate.id).toEqual("media_player")
        val customTpl = GenericUiStarterTemplate(id = "custom_w12", displayName = "Custom W12", description = "W12")
        panel.selectedTemplate = customTpl
        expect(panel.selectedTemplateId).toEqual("custom_w12")
        panel.applyProjectConfig(genCfg)
        expect(panel.getDslPreviewText().contains("gpu {")).toBe(true)
    }
}
