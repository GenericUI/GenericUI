package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.AndroidExtensionContribution
import com.nexustools.genericui.plugin.spi.AndroidManifestContribution
import com.nexustools.genericui.plugin.spi.BinaryCodecCodegen
import com.nexustools.genericui.plugin.spi.DaemonGuiExtensionContributor
import com.nexustools.genericui.plugin.spi.DesktopExtensionContribution
import com.nexustools.genericui.plugin.spi.ExtensionAnnotationScanSpec
import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.ExtensionIncludedBuildJvmDependency
import com.nexustools.genericui.plugin.spi.GenericUiDiscoveredSymbol
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributor
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.GenericUiExtensionDescriptor
import com.nexustools.genericui.plugin.spi.JsonGenericUiExtensionContributor
import com.nexustools.genericui.plugin.spi.SchemaExtensionContributor
import com.nexustools.genericui.plugin.spi.ServiceNotificationsExtensionContributor
import com.nexustools.genericui.plugin.spi.ServiceWorkerExtensionContributor
import com.nexustools.genericui.plugin.spi.ServiceWorkerMessageCodegen
import com.nexustools.genericui.plugin.spi.WebViewCompanionSpec
import com.nexustools.genericui.plugin.spi.WebViewExtensionContributor
import com.nexustools.knode.gradle.KNodeExtensionsConfig
import com.nexustools.knode.gradle.KNodeTargetScope
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.net.URLClassLoader
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream

private fun wave11SpiUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

@JestSuite
val wave11SpiAndCodegenSuite: JestSuiteNode = jestSuite("Wave11 SPI, Codegen, Descriptor & Registry Coverage") {

    it("BinaryCodecCodegen and ServiceWorkerMessageCodegen cover root-package types, wildcard imports, all Map key types, raw strings/chars/comments, and error branches", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave11_codegen_").toFile()
        try {
            val srcDir = File(tempDir, "src").apply { mkdirs() }
            val helperDir = File(srcDir, "helpers").apply { mkdirs() }
            File(helperDir, "Types.kt").writeText(
                """
                package com.w11.types
                enum class ColorMode { LIGHT, DARK }
                @BinarySerializable
                data class NestedItem(val title: String = "a\\b\"c\n\r\t${'$'}d")
                """.trimIndent(),
                Charsets.UTF_8
            )

            // Root-package data class with wildcard import, raw strings, char literals, nested block comments, all Map key types, List/Set/MutableList/MutableSet
            File(srcDir, "RootModels.kt").writeText(
                """
                import com.w11.types.*
                /* outer /* inner */ comment */
                val ignoredStr = ${'"'}${'"'}${'"'}raw "hello" ${'"'}${'"'}${'"'}
                val ignoredCh = '\''
                @BinarySerializable
                class NotADataClass(val x: Int)
                @BinarySerializable
                data class RootModel(
                    val raw: String = "a\\b\"c\n\r\t${'$'}z",
                    val reqInt: Int,
                    val optNullable: NestedItem?,
                    val items: List<String>,
                    val mList: MutableList<Int>,
                    val mSet: MutableSet<Int>,
                    val iSet: Set<Int>,
                    val bMap: Map<Boolean, Int>,
                    val byMap: Map<Byte, Int>,
                    val shMap: Map<Short, Int>,
                    val lMap: Map<Long, Int>,
                    val fMap: Map<Float, Int>,
                    val dMap: Map<Double, Int>,
                    val eMap: Map<ColorMode, NestedItem>
                )
                @BinarySerializable
                data class EmptyData
                """.trimIndent(),
                Charsets.UTF_8
            )

            val codecOut = File(tempDir, "codec-out")
            val codecFiles = BinaryCodecCodegen.generateCodecSources(
                sourceDirectories = listOf(srcDir),
                outputDirectory = codecOut,
                registrarPackageName = "   "
            )
            expect(codecFiles.any { it.name == "RootModelBinaryCodec.kt" }).toBe(true)
            expect(codecFiles.any { it.name == "GeneratedBinaryCodecRegistrar.kt" }).toBe(true)

            // Unsupported property type & unsupported Map key type errors
            val badPropDir = File(tempDir, "bad-prop").apply { mkdirs() }
            File(badPropDir, "BadProp.kt").writeText(
                """
                package com.w11.bad
                @BinarySerializable
                data class BadProp(val unknown: CustomFoo)
                """.trimIndent(),
                Charsets.UTF_8
            )
            val badPropErr = wave11SpiUnwrap {
                BinaryCodecCodegen.generateCodecSources(listOf(badPropDir), File(tempDir, "bad-prop-out"), "com.w11.bad")
            }
            expect(badPropErr is IllegalArgumentException).toBe(true)

            val badMapDir = File(tempDir, "bad-map").apply { mkdirs() }
            File(badMapDir, "BadMap.kt").writeText(
                """
                package com.w11.bad
                @BinarySerializable
                data class BadMap(val m: Map<CustomKey, String>)
                """.trimIndent(),
                Charsets.UTF_8
            )
            val badMapErr = wave11SpiUnwrap {
                BinaryCodecCodegen.generateCodecSources(listOf(badMapDir), File(tempDir, "bad-map-out"), "com.w11.bad")
            }
            expect(badMapErr is IllegalArgumentException).toBe(true)

            // ServiceWorkerMessageCodegen with nested comments, raw strings, char literals, Map/List/Set generics, and blank registrarPackageName
            val swSrc = File(tempDir, "sw-src").apply { mkdirs() }
            File(swSrc, "SwMsg.kt").writeText(
                """
                package com.w11.sw
                /* outer /* inner */ */
                val ch = '\''
                val raw = ${'"'}${'"'}${'"'}multi "line"${'"'}${'"'}${'"'}
                @ServiceWorkerMessage
                class NonDataMsg(val id: Int)
                @ServiceWorkerMessage
                data class PingMsg(
                    val text: String = "x\\y\"z\n\r\t${'$'}1",
                    val tags: List<String> = emptyList(),
                    val attrs: Map<String, List<Int>> = emptyMap()
                )
                """.trimIndent(),
                Charsets.UTF_8
            )
            val swOut = File(tempDir, "sw-out")
            val swFiles = ServiceWorkerMessageCodegen.generateCodecSources(
                sourceDirectories = listOf(swSrc),
                outputDirectory = swOut,
                registrarPackageName = "   "
            )
            expect(swFiles.any { it.name == "GeneratedServiceWorkerCodecRegistrar.kt" }).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiExtensionContributor, GenericUiExtensionContributorRegistry, GenericUiExtensionDescriptor, and JsonGenericUiExtensionContributor cover defaults, JAR META-INF loading, and option property rules", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave11_spi_reg_").toFile()
        try {
            // 1) Minimal GenericUiExtensionContributor exercising all default interface methods + every KNodeTargetScope mapping
            val minimalContrib = object : GenericUiExtensionContributor {
                override val extensionModulePath: String = ":ext:w11min"
            }
            val knodeCtx = KNodeExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "w11",
                appId = "com.w11.app",
                appName = "W11",
                appVersion = "1.0.0",
                baseName = "w11",
                generatedPackageName = "com.w11.gen",
                enabledExtensionModulePaths = setOf(":ext:w11min")
            )
            val extCtx = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "w11",
                appId = "com.w11.app",
                appName = "W11",
                appVersion = "1.0.0",
                baseName = "w11",
                generatedPackageName = "com.w11.gen",
                enabledExtensionModulePaths = setOf(":ext:w11min")
            )
            expect(minimalContrib.id).toEqual("ext.w11min")
            expect(minimalContrib.dslAlias == null).toBe(true)
            expect(minimalContrib.dslModulePath == null).toBe(true)
            expect(minimalContrib.alienModulePath == null).toBe(true)
            expect(minimalContrib.requiredExtensionModulePaths).toEqual(emptyList<String>())
            expect(minimalContrib.targetScopes).toEqual(emptyList<GenericUiVariantScope>())
            expect(minimalContrib.companionModules).toEqual(emptyMap<String, String>())
            expect(minimalContrib.requiredKNodeExtensions).toEqual(emptyList<String>())
            expect(minimalContrib.requiredSwingRuntimeClasses).toEqual(emptyList<String>())
            expect(minimalContrib.includedBuildJvmDependencies).toEqual(emptyList<ExtensionIncludedBuildJvmDependency>())
            expect(minimalContrib.trayIconOptionKeys).toEqual(emptyList<String>())
            expect(minimalContrib.macosTrayIconOptionKeys).toEqual(emptyList<String>())
            expect(minimalContrib.macosLocalNetworkDescOptionKeys).toEqual(emptyList<String>())
            expect(minimalContrib.macosBonjourServicesOptionKeys).toEqual(emptyList<String>())
            expect(minimalContrib.secondaryExecutableNames).toEqual(emptyList<String>())
            expect(minimalContrib.secondaryExecutableSuffixes).toEqual(emptyList<String>())
            expect(minimalContrib.binaryCodecScanSpecs).toEqual(emptyList<ExtensionAnnotationScanSpec>())
            expect(minimalContrib.requiredBuiltinModules(knodeCtx)).toEqual(emptyList<String>())
            expect(minimalContrib.annotationScanSpec() == null).toBe(true)
            for (scope in KNodeTargetScope.entries) {
                expect(minimalContrib.providerInstallerCalls(scope, knodeCtx)).toEqual(emptyList<String>())
                expect(minimalContrib.generateSources(scope, knodeCtx).isEmpty()).toBe(true)
                expect(minimalContrib.contributeDesktop(scope, knodeCtx) == null).toBe(true)
            }
            expect(minimalContrib.contributeAndroid(knodeCtx) == null).toBe(true)
            expect(minimalContrib.contributeNativeBundles(extCtx).isEmpty()).toBe(true)
            expect(minimalContrib.contributeMavenDependencies(extCtx).isEmpty()).toBe(true)
            expect(minimalContrib.contributeCodegen(extCtx).isEmpty()).toBe(true)
            expect(minimalContrib.contributeMainLaunchHooks(GenericUiVariantScope.COMMON, extCtx).isEmpty()).toBe(true)
            expect(minimalContrib.contributeAppDelegateBridgeMethods(extCtx).isEmpty()).toBe(true)
            expect(minimalContrib.contributeAppleMobile(extCtx) == null).toBe(true)
            expect(minimalContrib.contributeWebServiceWorker(extCtx) == null).toBe(true)
            expect(minimalContrib.contributeThemeScss(extCtx) == null).toBe(true)
            minimalContrib.validate(extCtx)

            // Contributor with non-empty annotationScanSpecs, contributeAndroid, contributeDesktop
            val richContrib = object : GenericUiExtensionContributor {
                override val extensionModulePath: String = ":ext:w11rich"
                override val annotationScanSpecs: List<ExtensionAnnotationScanSpec> = listOf(
                    ExtensionAnnotationScanSpec(
                        extensionModulePath = ":ext:w11rich",
                        simpleAnnotationNames = setOf("MyAnn"),
                        qualifiedAnnotationNames = setOf("com.w11.MyAnn")
                    )
                )
                override val trayIconOptionKeys: List<String> = listOf("rich.tray")
                override val macosTrayIconOptionKeys: List<String> = listOf("rich.macTray")
                override val macosLocalNetworkDescOptionKeys: List<String> = listOf("rich.netDesc")
                override val macosBonjourServicesOptionKeys: List<String> = listOf("rich.bonjour")
                override val secondaryExecutableNames: List<String> = listOf("rich-helper")
                override val secondaryExecutableSuffixes: List<String> = listOf("-helper")
                override val companionModules: Map<String, String> = mapOf(":ext:trigger" to ":ext:w11comp")
                override val includedBuildJvmDependencies: List<ExtensionIncludedBuildJvmDependency> = listOf(
                    ExtensionIncludedBuildJvmDependency(
                        buildName = "RichBuild",
                        mavenGroup = "com.w11",
                        modulePaths = listOf(":core"),
                        requiredClasses = listOf("com.w11.RichRt")
                    )
                )
                override fun contributeAndroid(context: ExtensionBuildContext, fragment: GenericUiDiscoveredFragment?) =
                    AndroidExtensionContribution(manifestContribution = AndroidManifestContribution(permissions = listOf("android.permission.INTERNET")))
                override fun contributeDesktop(context: ExtensionBuildContext) =
                    DesktopExtensionContribution(macosInfoPlistEntries = mapOf("LSUIElement" to true))
            }
            expect(richContrib.annotationScanSpec() != null).toBe(true)
            expect(richContrib.contributeAndroid(knodeCtx) != null).toBe(true)
            expect(richContrib.contributeDesktop(KNodeTargetScope.MACOS, knodeCtx) != null).toBe(true)

            GenericUiExtensionContributorRegistry.register(richContrib)
            try {
                val activeSet = setOf(":ext:w11rich")
                expect(GenericUiExtensionContributorRegistry.collectAppDelegateBridgeMethods(extCtx).isEmpty()).toBe(true)
                expect(GenericUiExtensionContributorRegistry.collectIncludedBuildJvmDependencies(activeSet).size).toBe(1)
                expect(GenericUiExtensionContributorRegistry.collectRequiredSwingRuntimeClasses(activeSet).contains("com.w11.RichRt")).toBe(true)
                expect(GenericUiExtensionContributorRegistry.collectSecondaryExecutableNames(activeSet).contains("rich-helper")).toBe(true)
                expect(GenericUiExtensionContributorRegistry.collectSecondaryExecutableSuffixes(activeSet).contains("-helper")).toBe(true)
                expect(GenericUiExtensionContributorRegistry.collectTrayIconOptionKeys(activeSet).contains("rich.tray")).toBe(true)
                expect(GenericUiExtensionContributorRegistry.collectMacosTrayIconOptionKeys(activeSet).contains("rich.macTray")).toBe(true)
                expect(GenericUiExtensionContributorRegistry.collectMacosLocalNetworkDescOptionKeys(activeSet).contains("rich.netDesc")).toBe(true)
                expect(GenericUiExtensionContributorRegistry.collectMacosBonjourServicesOptionKeys(activeSet).contains("rich.bonjour")).toBe(true)
                expect(GenericUiExtensionContributorRegistry.companionModulesFor(":ext:trigger", GenericUiVariantScope.COMMON)[":ext:w11rich"]).toEqual(":ext:w11comp")
            } finally {
                GenericUiExtensionContributorRegistry.unregister(richContrib)
            }

            // 2) GenericUiExtensionDescriptor + JsonGenericUiExtensionContributor + JAR URLClassLoader loading
            val jsonText = """
                {
                  "id": "ext.w11json",
                  "modulePath": ":ext:w11json",
                  "targetScopes": ["common", "desktop_common", "windows"],
                  "requiredKNodeBuiltins": ["fs"],
                  "providerInstallersByScope": {
                    "common": ["com.w11.JsonExt.install()"]
                  },
                  "optionPropertyRules": [
                    { "optionKey": "opt.bool", "propertyName": "prop.bool", "valueType": "boolean", "defaultValue": "true" },
                    { "optionKey": "opt.long", "propertyName": "prop.long", "valueType": "long", "defaultValue": "42" },
                    { "optionKey": "opt.int", "propertyName": "prop.int", "valueType": "int", "defaultValue": "7" },
                    { "optionKey": "opt.str", "propertyName": "prop.str", "valueType": "string", "defaultValue": "a\\b\"c\n\r\t${'$'}d" },
                    { "optionKey": "opt.gated", "propertyName": "prop.gated", "valueType": "string", "defaultValue": "x", "requiredActiveModulePath": ":ext:missing" }
                  ],
                  "nativeBundles": [
                    { "id": "jb", "taskName": "stageJb", "kind": "jb", "outputRelativeDir": "gen/jb", "targetScopes": ["desktop_common"] }
                  ],
                  "mavenDependencies": [
                    { "scope": "common", "group": "com.w11", "artifact": "lib", "version": "1.0.0", "classifier": "natives" }
                  ],
                  "codegenContributions": [
                    { "id": "jcg", "taskName": "genJcg", "kind": "jcg", "targetSourceSets": ["commonMain"] }
                  ],
                  "preLaunchStatementsByScope": {
                    "common": ["println(\"pre\")"]
                  },
                  "mainLaunchHooks": [
                    { "scope": "windows", "preLaunchStatements": ["println(\"win\")"], "requiresDescriptorInPreLaunch": true }
                  ],
                  "appDelegateBridgeMethods": [
                    { "kotlinBridgeMethodName": "onBridge", "kotlinParameters": "a: String", "kotlinBodyExpression": "println(a)", "swiftDelegateSignature": "func x()", "swiftDelegateBody": "return" }
                  ],
                  "macosInfoPlistEntries": { "LSUIElement": true },
                  "appleBackgroundModes": ["audio"],
                  "appleUserActivityTypes": ["com.w11.ua"],
                  "enableWebServiceWorker": true,
                  "webSwPluginUrls": ["./sw.js"],
                  "webSwBinaryBaseNames": ["worker"],
                  "webViewCapability": { "optionKey": "wv.cap", "specProperty": "enableCap", "defaultEnabled": true, "companionModulePath": ":ext:comp", "pluginRegistrarFqn": "com.w11.Cap" }
                }
            """.trimIndent()
            val descriptor = GenericUiExtensionDescriptor.parse(jsonText)!!
            val jsonContrib = JsonGenericUiExtensionContributor(descriptor)
            val jsonContrib2 = JsonGenericUiExtensionContributor(descriptor)
            expect(jsonContrib == jsonContrib2).toBe(true)
            expect(jsonContrib.hashCode()).toBe(jsonContrib2.hashCode())
            val jsonKnodeCtx = KNodeExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "w11",
                appId = "com.w11.app",
                appName = "W11",
                appVersion = "1.0.0",
                baseName = "w11",
                generatedPackageName = "com.w11.gen",
                enabledExtensionModulePaths = setOf(":ext:w11json")
            )
            expect(jsonContrib.requiredBuiltinModules(jsonKnodeCtx)).toEqual(listOf("fs"))
            val calls = jsonContrib.providerInstallerCalls(
                GenericUiVariantScope.WINDOWS,
                extCtx.copy(
                    enabledExtensionModulePaths = setOf(":ext:w11json"),
                    extensionOptions = mapOf("opt.bool" to "false", "opt.long" to "99", "opt.int" to "5")
                )
            )
            expect(calls.any { it.contains("prop.bool") && it.contains("false") }).toBe(true)
            expect(calls.any { it.contains("prop.str") }).toBe(true)
            expect(calls.none { it.contains("prop.gated") }).toBe(true)
            expect(jsonContrib.contributeDesktop(extCtx) != null).toBe(true)
            expect(jsonContrib.contributeAppleMobile(extCtx) != null).toBe(true)
            expect(jsonContrib.contributeWebServiceWorker(extCtx) != null).toBe(true)
            expect(jsonContrib.contributeCodegen(extCtx).size).toBe(1)
            expect(jsonContrib.contributeMainLaunchHooks(GenericUiVariantScope.WINDOWS, extCtx).size).toBe(2)

            // JAR META-INF/genericui/extensions/*.json loading via GenericUiExtensionContributorRegistry
            val spiJar = File(tempDir, "spi-ext.jar")
            JarOutputStream(spiJar.outputStream().buffered()).use { jos ->
                jos.putNextEntry(JarEntry("META-INF/genericui/extensions/w11json.json"))
                jos.write(jsonText.toByteArray(Charsets.UTF_8))
                jos.closeEntry()
            }
            val cl = URLClassLoader(arrayOf(spiJar.toURI().toURL()), this::class.java.classLoader)
            val loadCp = GenericUiExtensionContributorRegistry::class.java
                .getDeclaredMethod("loadClasspathEntries", ClassLoader::class.java)
                .apply { isAccessible = true }
            val loadedEntries = loadCp.invoke(GenericUiExtensionContributorRegistry, cl) as List<*>
            expect(loadedEntries.isNotEmpty()).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("SchemaExtensionContributor, WebViewExtensionContributor, DaemonGuiExtensionContributor, and ServiceNotificationsExtensionContributor cover codegen, companions, and validation errors", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave11_spi_builtins_").toFile()
        try {
            // 1) SchemaExtensionContributor
            val schemaSrc = File(tempDir, "schema-src").apply { mkdirs() }
            File(schemaSrc, "ThemePrefs.kt").writeText(
                """
                package com.w11.schema
                import com.nexustools.genericui.style.color.RgbaColor
                @SchemaData
                data class ThemePrefs(
                    val fg: RgbaColor = RgbaColor.BLACK,
                    val bg: RgbaColor? = null
                )
                """.trimIndent(),
                Charsets.UTF_8
            )
            val schemaOut = File(tempDir, "schema-out")
            val schemaFiles = SchemaExtensionContributor.generateSchemaSources(listOf(schemaSrc), schemaOut, "")
            expect(schemaFiles.isNotEmpty()).toBe(true)
            val sym = GenericUiDiscoveredSymbol(
                extensionModulePath = SchemaExtensionContributor.SCHEMA_MODULE_PATH,
                annotationName = "SchemaData",
                qualifiedAnnotationName = "com.nexustools.knode.schema.SchemaData",
                packageName = "com.w11.schema",
                symbolName = "ThemePrefs",
                qualifiedName = "com.w11.schema.ThemePrefs",
                sourceFilePath = File(schemaSrc, "ThemePrefs.kt").absolutePath
            )
            val schemaCtx = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "w11",
                appId = "com.w11.app",
                appName = "W11",
                appVersion = "1.0.0",
                baseName = "w11",
                generatedPackageName = "",
                enabledExtensionModulePaths = setOf(SchemaExtensionContributor.SCHEMA_MODULE_PATH),
                discoveredSymbols = listOf(sym)
            )
            expect(SchemaExtensionContributor.contributeCodegen(schemaCtx).size).toBe(1)
            expect(SchemaExtensionContributor.resolveRegistrarPackage(schemaCtx).isNotEmpty()).toBe(true)
            expect(SchemaExtensionContributor.contributeAndroid(schemaCtx, null) != null).toBe(true)

            // 2) WebViewExtensionContributor: registerCompanion / unregisterCompanion / knode: aliases / providerInstallerCalls
            val blankCompErr = wave11SpiUnwrap {
                WebViewExtensionContributor.registerCompanion(
                    WebViewCompanionSpec("", ":ext:comp", "com.w11.Reg")
                )
            }
            expect(blankCompErr is IllegalArgumentException).toBe(true)

            WebViewExtensionContributor.registerCompanion(
                WebViewCompanionSpec(
                    extensionModulePath = "knode:websockets-client",
                    companionModulePath = ":extensions:ui:webview:w11ws",
                    pluginRegistrarFqn = "com.w11.WsPlugin.register",
                    optionFlagKey = "wv.ws",
                    defaultEnabled = true
                )
            )
            try {
                expect(WebViewExtensionContributor.registeredCompanions().any { it.companionModulePath == ":extensions:ui:webview:w11ws" }).toBe(true)
                expect(WebViewExtensionContributor.registeredCompanionModulePaths().contains(":extensions:ui:webview:w11ws")).toBe(true)
                val activePaths = setOf(
                    WebViewExtensionContributor.WEBVIEW_MODULE_PATH,
                    KNodeExtensionsConfig.MODULE_WEBSOCKETS_CLIENT,
                    ":extensions:media:media",
                    SchemaExtensionContributor.SCHEMA_MODULE_PATH
                )
                expect(WebViewExtensionContributor.companionModulePathsFor(activePaths).contains(":extensions:ui:webview:w11ws")).toBe(true)
                expect(WebViewExtensionContributor.companionPluginRegisterCallsFor(activePaths).contains("com.w11.WsPlugin.register()")).toBe(true)

                val wvCtx = ExtensionBuildContext(
                    projectRootDir = tempDir,
                    projectName = "w11",
                    appId = "com.w11.app",
                    appName = "W11",
                    appVersion = "1.0.0",
                    baseName = "w11",
                    generatedPackageName = "",
                    enabledExtensionModulePaths = activePaths,
                    extensionOptions = mapOf(
                        GenericUiKNodeConfig.OPTION_KNODE_BOOTSTRAP_CALL to "com.w11.KNodeBoot.install()",
                        ServiceWorkerExtensionContributor.OPTION_RESOURCES_ENABLED to "true",
                        ServiceWorkerExtensionContributor.OPTION_RESOURCE_PACKAGE to "com.w11.res"
                    )
                )
                val swingCalls = WebViewExtensionContributor.providerInstallerCalls(GenericUiVariantScope.SWING, wvCtx)
                expect(swingCalls.any { it.contains("SwingWebViewExtensionProvider.install()") }).toBe(true)
                val desktopCalls = WebViewExtensionContributor.providerInstallerCalls(GenericUiVariantScope.WINDOWS, wvCtx)
                expect(desktopCalls.any { it.contains("DesktopWebViewExtensionProvider.install()") }).toBe(true)
                val deskContrib = WebViewExtensionContributor.contributeDesktop(wvCtx)
                expect(deskContrib != null).toBe(true)
                expect(deskContrib!!.generatedSources.any { it.sourceCode.contains("SwingMediaExtensionProvider.install()") }).toBe(true)
                expect(deskContrib.generatedSources.any { it.sourceCode.contains("DesktopVlcMediaExtensionProvider.install()") }).toBe(true)
                expect(deskContrib.generatedSources.any { it.sourceCode.contains("GeneratedResourceRegistry.ensureInitialized()") }).toBe(true)
                expect(WebViewExtensionContributor.resolveGeneratedPackage(wvCtx)).toEqual("com.w11.app.generated")
            } finally {
                WebViewExtensionContributor.unregisterCompanion("knode:websockets-client")
            }

            // 3) DaemonGuiExtensionContributor
            val daemonCtx = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "w11",
                appId = "com.w11.app",
                appName = "W11",
                appVersion = "1.0.0",
                baseName = "w11",
                generatedPackageName = "com.w11.gen",
                enabledExtensionModulePaths = setOf(DaemonGuiExtensionContributor.DAEMON_GUI_MODULE_PATH),
                extensionOptions = mapOf(
                    DaemonGuiExtensionContributor.OPTION_AUTO_START_ON_LOGIN to "true",
                    DaemonGuiExtensionContributor.OPTION_TRAY_ICON to "a\\b\"c\n\r\t${'$'}t",
                    DaemonGuiExtensionContributor.OPTION_MACOS_TRAY_ICON to "mac_tray.png",
                    DaemonGuiExtensionContributor.OPTION_OPEN_WINDOW_ON_LAUNCH to "true"
                )
            )
            expect(DaemonGuiExtensionContributor.dslModulePath == null).toBe(true)
            DaemonGuiExtensionContributor.validate(daemonCtx, emptyList())
            expect(DaemonGuiExtensionContributor.contributeAndroid(daemonCtx, null) == null).toBe(true)
            expect(DaemonGuiExtensionContributor.contributeAppleMobile(daemonCtx) == null).toBe(true)
            expect(DaemonGuiExtensionContributor.contributeWebServiceWorker(daemonCtx) == null).toBe(true)
            val daemonCompositeCtx = daemonCtx.copy(
                enabledExtensionModulePaths = daemonCtx.enabledExtensionModulePaths +
                    ServiceNotificationsExtensionContributor.SERVICE_NOTIFICATIONS_MODULE_PATH
            )
            expect(DaemonGuiExtensionContributor.contributeWebServiceWorker(daemonCompositeCtx) != null).toBe(true)
            expect(DaemonGuiExtensionContributor.contributeDesktop(daemonCtx) != null).toBe(true)
            val daemonCalls = DaemonGuiExtensionContributor.providerInstallerCalls(GenericUiVariantScope.LINUX_COMMON, daemonCtx)
            expect(daemonCalls.any { it.contains("DaemonGuiExtension.install") }).toBe(true)

            // 4) ServiceNotificationsExtensionContributor
            val snCtx = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "w11",
                appId = "com.w11.app",
                appName = "W11",
                appVersion = "1.0.0",
                baseName = "w11",
                generatedPackageName = "com.w11.gen",
                enabledExtensionModulePaths = setOf(ServiceNotificationsExtensionContributor.SERVICE_NOTIFICATIONS_MODULE_PATH),
                extensionOptions = mapOf(
                    ServiceWorkerExtensionContributor.OPTION_ENABLED_BACKENDS to "windows,linux"
                )
            )
            val p1 = GenericUiDiscoveredSymbol(
                extensionModulePath = ServiceNotificationsExtensionContributor.SERVICE_NOTIFICATIONS_MODULE_PATH,
                annotationName = "MainNotificationPoller",
                qualifiedAnnotationName = ServiceNotificationsExtensionContributor.MAIN_NOTIFICATION_POLLER_ANNOTATION_FQN,
                packageName = "com.w11",
                symbolName = "PollerA",
                qualifiedName = "com.w11.PollerA",
                hasNoArgConstructor = true
            )
            val p2 = GenericUiDiscoveredSymbol(
                extensionModulePath = ServiceNotificationsExtensionContributor.SERVICE_NOTIFICATIONS_MODULE_PATH,
                annotationName = "MainNotificationPoller",
                qualifiedAnnotationName = ServiceNotificationsExtensionContributor.MAIN_NOTIFICATION_POLLER_ANNOTATION_FQN,
                packageName = "com.w11",
                symbolName = "PollerB",
                qualifiedName = "com.w11.PollerB",
                hasNoArgConstructor = true
            )
            val conflictErr = wave11SpiUnwrap {
                ServiceNotificationsExtensionContributor.validate(snCtx, listOf(p1, p2))
            }
            expect(conflictErr is GradleException).toBe(true)
            expect(ServiceNotificationsExtensionContributor.providerInstallerCalls(GenericUiVariantScope.IOS, snCtx).isEmpty()).toBe(true)
            expect(ServiceNotificationsExtensionContributor.providerInstallerCalls(GenericUiVariantScope.WINDOWS, snCtx).isNotEmpty()).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
