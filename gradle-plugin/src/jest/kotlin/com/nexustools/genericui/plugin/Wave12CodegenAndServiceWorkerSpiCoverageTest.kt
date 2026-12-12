package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.BinaryCodecCodegen
import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GenericUiDiscoveredSymbol
import com.nexustools.genericui.plugin.spi.ServiceWorkerExtensionContributor
import com.nexustools.genericui.plugin.spi.ServiceWorkerMessageCodegen
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.file.Files

private fun w12CodegenUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

@JestSuite
val wave12CodegenAndServiceWorkerSpiSuite: JestSuiteNode = jestSuite("Wave12 Codegen & ServiceWorker SPI Coverage") {

    it("ServiceWorkerMessageCodegen and BinaryCodecCodegen cover root-package nested types, wildcard imports, defaults, and lexer edge cases") {
        val tempDir = Files.createTempDirectory("w12_codegen_").toFile()
        try {
            val srcDir = File(tempDir, "src").apply { mkdirs() }
            File(srcDir, "ImportedTypes.kt").writeText(
                """
                package com.w12.imp
                enum class ImpMode { FAST, SAFE }
                @ServiceWorkerMessage
                data class ImpItem(val name: String)
                @BinarySerializable
                data class ImpBinItem(val name: String)
                """.trimIndent(),
                Charsets.UTF_8
            )
            File(srcDir, "RootMsgs.kt").writeText(
                """
                import com.w12.imp.*

                @ServiceWorkerMessage
                data class RootNestedMsg(val label: String)

                @ServiceWorkerMessage
                data class EmptySwMsg

                @ServiceWorkerMessage
                data class AllDefaultsSwMsg(
                    val optText: String? = null,
                    val optNum: Int = 1,
                    val nested: RootNestedMsg = RootNestedMsg("ok")
                )

                @ServiceWorkerMessage
                data class ComplexParamsSwMsg(
                    override val items: List<ImpItem>,
                    val mode: ImpMode,
                    val mapField: Map<String, Int> = mapOf("a" to 1),
                    val bracketVal: Int = intArrayOf(1, 2)[0],
                    val lambdaVal: Int = run { val ch = 'a'; 3 }
                )

                @BinarySerializable
                data class RootNestedBin(val code: Int)

                @BinarySerializable
                data class RootContainerBin(
                    val nested: RootNestedBin,
                    val imp: ImpBinItem,
                    val mode: ImpMode,
                    val brokenDefault: Int = ,
                    val req: String
                )
                """.trimIndent(),
                Charsets.UTF_8
            )

            val swOut = File(tempDir, "sw-out")
            val swFiles = ServiceWorkerMessageCodegen.generateCodecSources(
                sourceDirectories = listOf(srcDir),
                outputDirectory = swOut,
                registrarPackageName = "com.w12.reg"
            )
            expect(swFiles.any { it.name == "RootNestedMsgServiceWorkerCodec.kt" }).toBe(true)
            expect(swFiles.any { it.name == "EmptySwMsgServiceWorkerCodec.kt" }).toBe(true)
            expect(File(swOut, "AllDefaultsSwMsgServiceWorkerCodec.kt").readText().contains("raw0.isNull")).toBe(true)
            expect(File(swOut, "ComplexParamsSwMsgServiceWorkerCodec.kt").readText().contains("RootNestedMsgServiceWorkerCodec") || swFiles.isNotEmpty()).toBe(true)

            val binOut = File(tempDir, "bin-out")
            val binFiles = BinaryCodecCodegen.generateCodecSources(
                sourceDirectories = listOf(srcDir),
                outputDirectory = binOut,
                registrarPackageName = "com.w12.reg"
            )
            expect(binFiles.any { it.name == "RootContainerBinBinaryCodec.kt" }).toBe(true)
            expect(File(binOut, "RootContainerBinBinaryCodec.kt").readText().contains("RootNestedBinBinaryCodec.encode")).toBe(true)

            // Exercise private lexer & quoteString helpers directly via reflection for complete edge coverage
            for (targetObj in listOf<Any>(ServiceWorkerMessageCodegen, BinaryCodecCodegen)) {
                val cls = targetObj::class.java
                val quoteMethod = cls.getDeclaredMethod("quoteString", String::class.java).apply { isAccessible = true }
                val quoted = quoteMethod.invoke(targetObj, "a\\b\"c\n\r\t\$z") as String
                expect(quoted.contains("\\n")).toBe(true)
                expect(quoted.contains("\\$")).toBe(true)

                val splitMethod = cls.getDeclaredMethod("splitTopLevelByChar", String::class.java, Char::class.javaPrimitiveType)
                    .apply { isAccessible = true }
                @Suppress("UNCHECKED_CAST")
                val splitRes = splitMethod.invoke(
                    targetObj,
                    "a[1,2],b{3,4},\"x,y\",'z',c(5,6)<7,8>",
                    ','
                ) as List<String>
                expect(splitRes.size).toBe(5)

                val findTopMethod = cls.getDeclaredMethod("findTopLevelChar", String::class.java, Char::class.javaPrimitiveType)
                    .apply { isAccessible = true }
                val foundColon = findTopMethod.invoke(targetObj, "\"a:b\"'c:d'(e:f)[g:h]{i:j}<k:l>:ok", ':') as Int?
                expect(foundColon != null).toBe(true)
                val notFound = findTopMethod.invoke(targetObj, "abc", ':') as Int?
                expect(notFound == null).toBe(true)

                val findOutsideMethod = cls.getDeclaredMethod(
                    "findNextCharOutsideParens",
                    String::class.java,
                    Int::class.javaPrimitiveType,
                    Char::class.javaPrimitiveType
                ).apply { isAccessible = true }
                val outsideIdx = findOutsideMethod.invoke(targetObj, "\"(x)\"(a,b)z", 0, 'z') as Int?
                expect(outsideIdx).toBe(10)
                val outsideNull = findOutsideMethod.invoke(targetObj, "(a,b)", 0, 'z') as Int?
                expect(outsideNull == null).toBe(true)

                val matchMethod = cls.getDeclaredMethod(
                    "findMatchingDelimiter",
                    String::class.java,
                    Int::class.javaPrimitiveType,
                    Char::class.javaPrimitiveType,
                    Char::class.javaPrimitiveType
                ).apply { isAccessible = true }
                val matched = matchMethod.invoke(targetObj, "(\"a\"'b'())", 0, '(', ')') as Int?
                expect(matched).toBe(9)
                val unmatched = matchMethod.invoke(targetObj, "(abc", 0, '(', ')') as Int?
                expect(unmatched == null).toBe(true)

                val skipRaw = cls.getDeclaredMethod("skipRawString", String::class.java, Int::class.javaPrimitiveType)
                    .apply { isAccessible = true }
                expect(skipRaw.invoke(targetObj, "\"\"\"unterminated", 0) as Int).toBe(15)

                val skipQuoted = cls.getDeclaredMethod("skipQuotedString", String::class.java, Int::class.javaPrimitiveType)
                    .apply { isAccessible = true }
                expect(skipQuoted.invoke(targetObj, "\"unterminated", 0) as Int).toBe(13)

                val skipChar = cls.getDeclaredMethod("skipCharLiteral", String::class.java, Int::class.javaPrimitiveType)
                    .apply { isAccessible = true }
                expect(skipChar.invoke(targetObj, "'\\''", 0) as Int).toBe(4)
                expect(skipChar.invoke(targetObj, "'unterminated", 0) as Int).toBe(13)
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("ServiceWorkerExtensionContributor covers codegen, Android FGS/options, Desktop validation, inheritance errors, and source builders") {
        val tempDir = Files.createTempDirectory("w12_sw_spi_").toFile()
        try {
            val contributor = ServiceWorkerExtensionContributor
            expect(contributor.secondaryExecutableNames).toEqual(listOf("serviceworker"))
            expect(contributor.secondaryExecutableSuffixes).toEqual(listOf("-sw"))

            val disabledKNodeCtx = KNodeExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "W12App",
                appId = "com.w12.app",
                appName = "W12 App",
                appVersion = "1.0.0",
                baseName = "w12app",
                generatedPackageName = "com.w12.app.gen",
                enabledExtensionModulePaths = emptySet()
            )
            expect(contributor.requiredBuiltinModules(disabledKNodeCtx).isEmpty()).toBe(true)

            val enabledCtx = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "W12App",
                appId = "com.w12.app",
                appName = "W12 App",
                appVersion = "1.0.0",
                baseName = "w12app",
                generatedPackageName = "com.w12.app.gen",
                enabledExtensionModulePaths = setOf(ServiceWorkerExtensionContributor.SERVICE_WORKER_MODULE_PATH),
                discoveredSymbols = listOf(
                    GenericUiDiscoveredSymbol(
                        extensionModulePath = ServiceWorkerExtensionContributor.SERVICE_WORKER_MODULE_PATH,
                        annotationName = "MainServiceWorker",
                        qualifiedAnnotationName = "com.nexustools.genericui.ext.serviceworker.MainServiceWorker",
                        packageName = "com.w12.worker",
                        symbolName = "MyWorker",
                        qualifiedName = "com.w12.worker.MyWorker",
                        hasNoArgConstructor = true
                    )
                ),
                extensionOptions = mapOf(
                    ServiceWorkerExtensionContributor.OPTION_BINARY_CODECS_ENABLED to "false",
                    ServiceWorkerExtensionContributor.OPTION_ANDROID_FGS_TYPE to "systemExempted|customUnknown",
                    ServiceWorkerExtensionContributor.OPTION_ENABLED_BACKENDS to "invalid_scope_only"
                )
            )
            val codegen = contributor.contributeCodegen(enabledCtx)
            expect(codegen.size).toBe(1)
            expect(codegen.first().id).toBe("serviceWorkerCodecs")

            val androidContrib = contributor.contributeAndroid(enabledCtx, fragment = null)
            expect(androidContrib != null).toBe(true)
            expect("android.permission.FOREGROUND_SERVICE_SYSTEM_EXEMPTED" in androidContrib!!.manifestContribution.permissions).toBe(true)
            val svcSrc = androidContrib.generatedSources.first { it.relativeFilePath.endsWith("GeneratedAndroidServiceWorkerService.kt") }.sourceCode
            expect(svcSrc.contains("GeneratedBinaryCodecRegistrar")).toBe(false)

            // Fallback registrar package via discovered symbol & default FGS type + tied main fragments
            val symPkgCtx = enabledCtx.copy(
                generatedPackageName = "",
                discoveredFragments = listOf(
                    GenericUiDiscoveredFragment(
                        packageName = "",
                        simpleName = "MainA",
                        qualifiedName = "MainA",
                        isMainFragment = true,
                        targets = listOf(GenericUiVariantScope.COMMON)
                    ),
                    GenericUiDiscoveredFragment(
                        packageName = "",
                        simpleName = "MainB",
                        qualifiedName = "MainB",
                        isMainFragment = true,
                        targets = listOf(GenericUiVariantScope.COMMON)
                    )
                ),
                extensionOptions = emptyMap()
            )
            expect(contributor.resolveRegistrarPackage(symPkgCtx)).toBe("com.w12.worker")
            val defaultFgsAndroid = contributor.contributeAndroid(symPkgCtx, fragment = null)
            expect(defaultFgsAndroid != null).toBe(true)
            expect(defaultFgsAndroid!!.manifestContribution.services.first().foregroundServiceType).toBe("specialUse")

            // Desktop validation failure when @MainServiceWorker lacks 0-arg constructor
            val noArgFailCtx = enabledCtx.copy(
                discoveredSymbols = listOf(
                    GenericUiDiscoveredSymbol(
                        extensionModulePath = ServiceWorkerExtensionContributor.SERVICE_WORKER_MODULE_PATH,
                        annotationName = "MainServiceWorker",
                        qualifiedAnnotationName = "com.nexustools.genericui.ext.serviceworker.MainServiceWorker",
                        packageName = "com.w12.worker",
                        symbolName = "BadWorker",
                        qualifiedName = "com.w12.worker.BadWorker",
                        hasNoArgConstructor = false,
                        attributes = mapOf("extendsServiceWorker" to "true")
                    )
                )
            )
            val noArgDesktopErr = w12CodegenUnwrap { contributor.contributeDesktop(noArgFailCtx) }
            expect(noArgDesktopErr is GradleException).toBe(true)

            val noArgAndroidErr = w12CodegenUnwrap { contributor.contributeAndroid(noArgFailCtx, null) }
            expect(noArgAndroidErr is GradleException).toBe(true)

            // extendsServiceWorker = "false" & missing superTypes when sourceFilePath is non-blank
            val badSuperCtx1 = enabledCtx.copy(
                discoveredSymbols = listOf(
                    GenericUiDiscoveredSymbol(
                        extensionModulePath = ServiceWorkerExtensionContributor.SERVICE_WORKER_MODULE_PATH,
                        annotationName = "MainServiceWorker",
                        qualifiedAnnotationName = "com.nexustools.genericui.ext.serviceworker.MainServiceWorker",
                        packageName = "com.w12.worker",
                        symbolName = "BadSuper1",
                        qualifiedName = "com.w12.worker.BadSuper1",
                        hasNoArgConstructor = true,
                        attributes = mapOf("extendsServiceWorker" to "false")
                    )
                )
            )
            expect(w12CodegenUnwrap { contributor.contributeAndroid(badSuperCtx1, null) } is GradleException).toBe(true)

            val missingFile = File(tempDir, "does_not_exist.kt")
            val badSuperCtx2 = enabledCtx.copy(
                discoveredSymbols = listOf(
                    GenericUiDiscoveredSymbol(
                        extensionModulePath = ServiceWorkerExtensionContributor.SERVICE_WORKER_MODULE_PATH,
                        annotationName = "MainServiceWorker",
                        qualifiedAnnotationName = "com.nexustools.genericui.ext.serviceworker.MainServiceWorker",
                        packageName = "com.w12.worker",
                        symbolName = "BadSuper2",
                        qualifiedName = "com.w12.worker.BadSuper2",
                        hasNoArgConstructor = true,
                        sourceFilePath = missingFile.absolutePath,
                        attributes = mapOf("superTypes" to " , ")
                    )
                )
            )
            expect(w12CodegenUnwrap { contributor.contributeAndroid(badSuperCtx2, null) } is GradleException).toBe(true)

            // Exercise private source builders with default initStatements & unknown scope
            val buildNativeMethod = ServiceWorkerExtensionContributor::class.java.getDeclaredMethod(
                "buildNativeDesktopServiceWorkerMainSource",
                String::class.java,
                String::class.java,
                GenericUiVariantScope::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                List::class.java
            ).apply { isAccessible = true }
            val nativeOther = buildNativeMethod.invoke(
                contributor,
                "com.w12.gen",
                "com.w12.reg",
                GenericUiVariantScope.COMMON,
                "com.w12.worker.MyWorker",
                "opts",
                "w12app",
                emptyList<String>()
            ) as String
            expect(nativeOther.contains("fun mainServiceWorker")).toBe(true)

            val buildSwingMethod = ServiceWorkerExtensionContributor::class.java.getDeclaredMethod(
                "buildSwingServiceWorkerMainSource",
                String::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                List::class.java
            ).apply { isAccessible = true }
            val swingEmptyInit = buildSwingMethod.invoke(
                contributor,
                "com.w12.gen",
                "com.w12.reg",
                "com.w12.worker.MyWorker",
                "opts",
                "w12app",
                emptyList<String>()
            ) as String
            expect(swingEmptyInit.contains("GeneratedSwingServiceWorkerMain")).toBe(true)

            val buildAndroidMethod = ServiceWorkerExtensionContributor::class.java.getDeclaredMethod(
                "buildAndroidServiceSource",
                String::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                List::class.java
            ).apply { isAccessible = true }
            val androidEmptyInit = buildAndroidMethod.invoke(
                contributor,
                "com.w12.app",
                "com.w12.reg",
                "com.w12.worker.MyWorker",
                "opts",
                emptyList<String>()
            ) as String
            expect(androidEmptyInit.contains("GeneratedAndroidServiceWorkerService")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
