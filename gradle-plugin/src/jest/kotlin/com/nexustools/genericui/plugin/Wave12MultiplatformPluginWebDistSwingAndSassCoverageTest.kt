package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionIncludedBuildJvmDependency
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.Action
import org.gradle.api.DomainObjectCollection
import org.gradle.api.GradleException
import org.gradle.api.Named
import org.gradle.api.NamedDomainObjectContainer
import org.gradle.api.Project
import org.gradle.api.file.SourceDirectorySet
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream

private fun w12MppUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private class W12FakeSourceSet(
    private val ssName: String,
    val kotlin: SourceDirectorySet,
    val resources: SourceDirectorySet
) : Named {
    override fun getName(): String = ssName
}

private class W12FakeKotlinExt(
    val sourceSets: NamedDomainObjectContainer<W12FakeSourceSet>
)

private class W12ThrowingKotlinExt {
    @Suppress("unused")
    fun getSourceSets(): Any {
        throw IllegalStateException("sourceSets unavailable")
    }
}

private class W12ThrowingJsTarget {
    @Suppress("unused")
    fun browser() {
        throw IllegalStateException("js unavailable")
    }
}

private class W12FakeNativeBinaryNoExistingOpts(private val bName: String) : Named {
    val addedOpts = mutableListOf<String>()
    override fun getName(): String = bName
    @Suppress("unused")
    fun getLinkerOpts(): MutableCollection<String>? = null
    @Suppress("unused")
    fun linkerOpts(opts: Iterable<String>) {
        addedOpts.addAll(opts)
    }
}

private class W12FakeNativeTarget(project: Project) {
    val binaries: DomainObjectCollection<W12FakeNativeBinaryNoExistingOpts> =
        project.objects.domainObjectContainer(W12FakeNativeBinaryNoExistingOpts::class.java).apply {
            add(W12FakeNativeBinaryNoExistingOpts("debug"))
        }
}

private class W12FakeIosBinaries {
    var fwCreated = false
    @Suppress("unused")
    fun findFramework(@Suppress("UNUSED_PARAMETER") buildType: String): Any? = null
    @Suppress("unused")
    fun framework(action: Action<Any>) {
        fwCreated = true
        action.execute(object {
            @Suppress("unused")
            fun setBaseName(@Suppress("UNUSED_PARAMETER") name: String) = Unit
        })
    }
}

private class W12FakeIosTarget {
    val binaries = W12FakeIosBinaries()
    @Suppress("unused")
    fun getBinaries(): Any = binaries
}

@JestSuite
val wave12MultiplatformPluginWebDistSwingAndSassSuite: JestSuiteNode = jestSuite("Wave12 Multiplatform, Plugin, WebDist, SwingJar, NativeLibs & Sass Coverage") {

    it("GenericUiMultiplatformConfigurator.Companion covers KMP check, sourceSet deps fallback, JS/linker/iOS/konan helpers, Linux/Windows/Daemon staging, and task expansion") {
        val tempDir = Files.createTempDirectory("w12_mpp_").toFile()
        try {
            val projDir = File(tempDir, "app").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w12App").build()
            val compCls = GenericUiMultiplatformConfigurator.Companion::class.java

            // ensureKotlinMultiplatformApplied on isolated projects so proj stays clean for single-target sourceSet fallback
            val kmpProj = ProjectBuilder.builder()
                .withProjectDir(File(tempDir, "kmp-apply").apply { mkdirs() })
                .withName("w12KmpApply")
                .build()
            GenericUiMultiplatformConfigurator.ensureKotlinMultiplatformApplied(kmpProj, GenericUiExtension())
            GenericUiMultiplatformConfigurator.ensureKotlinMultiplatformApplied(
                kmpProj,
                GenericUiExtension().apply { configureMultiplatformTargets = false }
            )

            // applySourceSetDependencies with single-target "implementation" + extraProps + sourceSet specs fallback
            proj.configurations.maybeCreate("implementation")
            proj.configurations.maybeCreate("commonTestImplementation")
            proj.configurations.maybeCreate("linuxMainImplementation")
            proj.configurations.maybeCreate("nativeDesktopMainImplementation")
            proj.configurations.maybeCreate("desktopMainImplementation")
            proj.configurations.maybeCreate("systemMainImplementation")
            proj.configurations.maybeCreate("mobileMainImplementation")
            proj.configurations.maybeCreate("appleMainImplementation")
            proj.configurations.maybeCreate("iosCommonImplementation")
            proj.configurations.maybeCreate("ipadosMainImplementation")
            proj.configurations.maybeCreate("jvmCommonImplementation")

            val ssContainer = proj.objects.domainObjectContainer(W12FakeSourceSet::class.java)
            ssContainer.add(
                W12FakeSourceSet(
                    "commonMain",
                    proj.objects.sourceDirectorySet("kCommon", "kCommon"),
                    proj.objects.sourceDirectorySet("rCommon", "rCommon")
                )
            )
            proj.extensions.add("kotlin", W12FakeKotlinExt(ssContainer))

            proj.extensions.extraProperties.set(
                GenericUiMultiplatformConfigurator.EXTRA_GENERATED_KOTLIN_DIRS,
                listOf("commonMain" to File(projDir, "gen-kt"), "badEntry")
            )
            proj.extensions.extraProperties.set(
                GenericUiMultiplatformConfigurator.EXTRA_EXTERNAL_DEPENDENCIES,
                listOf("commonMain" to "com.example:ext:1.0", "badEntry")
            )
            proj.extensions.extraProperties.set(
                GenericUiMultiplatformConfigurator.EXTRA_DEPENDENCY_BUILD_TASKS,
                listOf("customDepTask")
            )

            val ext = GenericUiExtension().apply {
                includeCoroutines = true
                testing.enabled = true
                sourceSets.common.implementation("com.w12:common-dep:1.0")
                sourceSets.linuxCommon.implementation("com.w12:linux-dep:1.0")
                sourceSets.nativeDesktopCommon.implementation("com.w12:nativedesk-dep:1.0")
                sourceSets.desktopCommon.implementation("com.w12:desktop-dep:1.0")
                sourceSets.systemCommon.implementation("com.w12:system-dep:1.0")
                sourceSets.mobileCommon.implementation("com.w12:mobile-dep:1.0")
                sourceSets.appleCommon.implementation("com.w12:apple-dep:1.0")
                sourceSets.iosCommon.implementation("com.w12:iosc-dep:1.0")
                sourceSets.ipados.implementation("com.w12:ipados-dep:1.0")
                sourceSets.jvmCommon.implementation("com.w12:jvmc-dep:1.0")
            }
            GenericUiMultiplatformConfigurator.applySourceSetDependencies(proj, ext)
            expect(proj.configurations.getByName("implementation").dependencies.isNotEmpty()).toBe(true)

            // configureJsTarget catch & applyLinkerOptsToAllBinaries when getLinkerOpts() == null
            val cfgJs = compCls.getDeclaredMethod("configureJsTarget", Any::class.java, GenericUiApplicationConfig::class.java)
                .apply { isAccessible = true }
            cfgJs.invoke(GenericUiMultiplatformConfigurator.Companion, W12ThrowingJsTarget(), ext.application)

            val applyLinker = compCls.getDeclaredMethod("applyLinkerOptsToAllBinaries", Any::class.java, List::class.java)
                .apply { isAccessible = true }
            val fakeNativeTarget = W12FakeNativeTarget(proj)
            applyLinker.invoke(GenericUiMultiplatformConfigurator.Companion, fakeNativeTarget, listOf("-lfoo"))
            expect(fakeNativeTarget.binaries.first().addedOpts).toEqual(listOf("-lfoo"))

            // resolveKonanTargetName for macosX64, mingwX64, iosArm64, iosSimulatorArm64, camelCase
            val resolveKonan = compCls.getDeclaredMethod("resolveKonanTargetName", Any::class.java)
                .apply { isAccessible = true }
            for (pair in listOf(
                "macosX64" to "macos_x64",
                "mingwX64" to "mingw_x64",
                "iosArm64" to "ios_arm64",
                "iosSimulatorArm64" to "ios_simulator_arm64",
                "watchosX64" to "watchos_x64"
            )) {
                val targetObj = object : Named {
                    override fun getName(): String = pair.first
                }
                expect(resolveKonan.invoke(GenericUiMultiplatformConfigurator.Companion, targetObj)).toBe(pair.second)
            }

            // configureIosFrameworks with createExecutableBinaries=true + ipados only + createExecutableBinaries=false
            val cfgIos = compCls.getDeclaredMethod(
                "configureIosFrameworks",
                Project::class.java,
                GenericUiExtension::class.java,
                List::class.java
            ).apply { isAccessible = true }
            val iosTarget = W12FakeIosTarget()
            ext.backends.ios(false)
            ext.backends.ipados(true)
            cfgIos.invoke(GenericUiMultiplatformConfigurator.Companion, proj, ext, listOf(iosTarget))
            expect(iosTarget.binaries.fwCreated).toBe(true)
            ext.application.createExecutableBinaries = false
            cfgIos.invoke(GenericUiMultiplatformConfigurator.Companion, proj, ext, listOf(iosTarget))

            // ensureExtensionNativeBundleTasksRegistered -> exercise bundleGenericUiVlc providers
            val ensureBundle = compCls.getDeclaredMethod(
                "ensureExtensionNativeBundleTasksRegistered",
                Project::class.java,
                GenericUiExtension::class.java
            ).apply { isAccessible = true }
            ext.extensions.media(true)
            ensureBundle.invoke(GenericUiMultiplatformConfigurator.Companion, proj, ext)
            val vlcTask = proj.tasks.getByName("bundleGenericUiVlc") as GenericUiNativeBundleTask
            expect(vlcTask.bundleEnabled.get()).toBe(true)
            expect(vlcTask.options.get()[GenericUiNativeBundleTask.OPT_VLC_HDR_TONEMAPPING]).toBe("true")

            // stageWindowsNativeExtensionBundles + stageLinuxNativeExtensionBundles + ensureMacBinaryHasRpath
            val buildDir = proj.layout.buildDirectory.asFile.get()
            val vlcWin = File(buildDir, "generated/genericui/nativeBundle/vlc/windows").apply { mkdirs() }
            File(vlcWin, "avcodec.dll").writeBytes(byteArrayOf(1))
            val winDist = File(tempDir, "dist/windows/x64/dev").apply { mkdirs() }
            File(winDist, "old.dll.a").writeBytes(byteArrayOf(1))
            File(winDist, "legacy-sw.exe").writeBytes(byteArrayOf(1))
            GenericUiMultiplatformConfigurator.stageWindowsNativeExtensionBundles(
                buildDir = buildDir,
                distDir = winDist,
                candidateBinDirs = emptyList(),
                mode = "development",
                mediaEnabled = true,
                gpuEnabled = false,
                legacySecondaryBinaryNames = setOf("legacy-sw")
            )
            expect(File(winDist, "old.dll.a").exists()).toBe(false)
            expect(File(winDist, "legacy-sw.exe").exists()).toBe(false)

            val linuxDist = File(tempDir, "dist/linux-gtk/x64/dev").apply { mkdirs() }
            File(linuxDist, "app.kexe").writeBytes(byteArrayOf(1))
            File(linuxDist, "stale.dll.a").writeBytes(byteArrayOf(1))
            val stageLinux = compCls.getDeclaredMethod(
                "stageLinuxNativeExtensionBundles",
                File::class.java,
                File::class.java,
                List::class.java,
                String::class.java,
                Boolean::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
                Set::class.java
            ).apply { isAccessible = true }
            stageLinux.invoke(
                GenericUiMultiplatformConfigurator.Companion,
                buildDir,
                linuxDist,
                emptyList<File>(),
                "development",
                false,
                false,
                setOf("old-worker")
            )
            expect(File(linuxDist, "stale.dll.a").exists()).toBe(false)

            // ensureMacBinaryHasRpath catch paths on non-macOS / missing otool
            val ensureRpath = compCls.getDeclaredMethod("ensureMacBinaryHasRpath", File::class.java, String::class.java)
                .apply { isAccessible = true }
            ensureRpath.invoke(GenericUiMultiplatformConfigurator.Companion, File(tempDir, "dummy-macho"), "@loader_path/.")

            // expandDesktopCandidateTasks fallback to link<Sec><Mode>Executable<Target>
            proj.tasks.register("linkWorkerDebugExecutableLinuxX64")
            val expandTasks = compCls.getDeclaredMethod(
                "expandDesktopCandidateTasks",
                Project::class.java,
                List::class.java,
                List::class.java
            ).apply { isAccessible = true }
            val secExe = com.nexustools.genericui.plugin.spi.SecondaryDesktopExecutableContribution(
                binaryBaseName = "worker",
                entryPointFqn = "com.w12.mainWorker"
            )
            @Suppress("UNCHECKED_CAST")
            val expanded = expandTasks.invoke(
                GenericUiMultiplatformConfigurator.Companion,
                proj,
                listOf("linkGtkDebugExecutableLinuxX64"),
                listOf(secExe)
            ) as List<String>
            expect("linkWorkerDebugExecutableLinuxX64" in expanded).toBe(true)

            // stageDaemonCoBundleIntoDesktopDist with daemonBinaryProject = null
            ext.extensions.daemonGui(true)
            ext.extensions.daemonGuiConfig.daemonBinaryProject = null
            val stageDaemon = compCls.getDeclaredMethod(
                "stageDaemonCoBundleIntoDesktopDist",
                Project::class.java,
                GenericUiExtension::class.java,
                String::class.java,
                File::class.java,
                List::class.java,
                String::class.java
            ).apply { isAccessible = true }
            stageDaemon.invoke(
                GenericUiMultiplatformConfigurator.Companion,
                proj,
                ext,
                "dist/windows/x64/dev",
                winDist,
                emptyList<String>(),
                "developmentWindowsX64"
            )
            expect(winDist.isDirectory).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiGradlePlugin covers includeDir manifest resolution, library module detection, schema/sass/webCss sourceSet wiring, and backend configs") {
        val tempDir = Files.createTempDirectory("w12_plugin_").toFile()
        try {
            val rootDir = File(tempDir, "consumer-root").apply { mkdirs() }
            val includeDir = File(rootDir, "lib/GenericUI").apply { mkdirs() }
            File(includeDir, "common/src/commonMain/kotlin/com/nexustools/genericui").mkdirs()
            File(includeDir, "common/build/generated/genericui/module-resources/resources/META-INF/genericui/module-resources")
                .mkdirs()
            File(includeDir, "extensions/ui/demo/build/generated/genericui/module-resources/resources/META-INF/genericui/module-resources")
                .mkdirs()

            val rootProj = ProjectBuilder.builder().withProjectDir(rootDir).withName("consumer").build()
            val extProjDir = File(rootDir, "extensions/ui/demo").apply { mkdirs() }
            val extProj = ProjectBuilder.builder().withProjectDir(extProjDir).withName("demo").withParent(rootProj).build()

            val plugin = GenericUiGradlePlugin()
            val pluginCls = GenericUiGradlePlugin::class.java

            val resolveManifests = pluginCls.getDeclaredMethod("resolveUpstreamResourceManifestPaths", Project::class.java)
                .apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val manifestPaths = resolveManifests.invoke(plugin, rootProj) as List<String>
            expect(manifestPaths.any { it.contains("extensions") && it.contains("demo") }).toBe(true)

            val isLib = pluginCls.getDeclaredMethod("isGenericUiLibraryModule", Project::class.java)
                .apply { isAccessible = true }
            // Register a descriptor matching extProj.path or check false on consumer
            expect(isLib.invoke(plugin, rootProj)).toBe(false)

            // collectConfiguredExtraKotlinDirs with File & String & invalid type
            val collectExtra = pluginCls.getDeclaredMethod(
                "collectConfiguredExtraKotlinDirs",
                Project::class.java,
                GenericUiExtension::class.java
            ).apply { isAccessible = true }
            val ext = GenericUiExtension().apply {
                sourceSets.common.kotlinSrcDirs.add("rel-src")
                sourceSets.common.kotlinSrcDirs.add(File(tempDir, "abs-src"))
                sourceSets.common.kotlinSrcDirs.add(12345)
            }
            @Suppress("UNCHECKED_CAST")
            val extraDirs = collectExtra.invoke(plugin, rootProj, ext) as List<File>
            expect(extraDirs.size).toBe(2)

            // resolveSchemaRegistrarPackage with explicit option
            ext.extensions.extensionOptions["schemaRegistrarPackage"] = "com.w12.schema.reg"
            val resolveSchemaPkg = pluginCls.getDeclaredMethod(
                "resolveSchemaRegistrarPackage",
                Project::class.java,
                GenericUiExtension::class.java
            ).apply { isAccessible = true }
            expect(resolveSchemaPkg.invoke(plugin, rootProj, ext)).toBe("com.w12.schema.reg")

            // wireGeneratedKotlinSourcesToSourceSet / wirePrecompiledSassKotlinSources / wireGeneratedWebCssResources catch & main fallback
            rootProj.extensions.add("kotlin", W12ThrowingKotlinExt())
            val wireSass = pluginCls.getDeclaredMethod(
                "wirePrecompiledSassKotlinSources",
                Project::class.java,
                GenericUiExtension::class.java,
                String::class.java
            ).apply { isAccessible = true }
            wireSass.invoke(plugin, rootProj, ext, "compileGenericUiSass")

            val wireWebCss = pluginCls.getDeclaredMethod(
                "wireGeneratedWebCssResources",
                Project::class.java,
                GenericUiExtension::class.java,
                String::class.java
            ).apply { isAccessible = true }
            wireWebCss.invoke(plugin, rootProj, ext, "compileGenericUiSass")

            // With real "main" sourceSet fallback on extProj
            val ss = extProj.objects.domainObjectContainer(W12FakeSourceSet::class.java).apply {
                add(
                    W12FakeSourceSet(
                        "main",
                        extProj.objects.sourceDirectorySet("mk", "mk"),
                        extProj.objects.sourceDirectorySet("mr", "mr")
                    )
                )
            }
            extProj.extensions.add("kotlin", W12FakeKotlinExt(ss))
            wireSass.invoke(plugin, extProj, ext, "compileGenericUiSass")
            wireWebCss.invoke(plugin, extProj, ext, "compileGenericUiSass")
            expect(ss.getByName("main").kotlin.srcDirs.isNotEmpty()).toBe(true)
            expect(ss.getByName("main").resources.srcDirs.isNotEmpty()).toBe(true)

            // resolveDesktopOnlyConfigurations / resolveAndroidOnlyConfigurations non-multiplatform with webEnabled
            ext.backends.windows(true)
            ext.backends.android(true)
            ext.backends.web(true)
            val resolveDeskOnly = pluginCls.getDeclaredMethod(
                "resolveDesktopOnlyConfigurations",
                Project::class.java,
                GenericUiBackendsConfig::class.java,
                String::class.java,
                Boolean::class.javaPrimitiveType
            ).apply { isAccessible = true }
            expect((resolveDeskOnly.invoke(plugin, rootProj, ext.backends, "implementation", false) as List<*>).isEmpty()).toBe(true)

            val resolveAndOnly = pluginCls.getDeclaredMethod(
                "resolveAndroidOnlyConfigurations",
                Project::class.java,
                GenericUiBackendsConfig::class.java,
                String::class.java,
                Boolean::class.javaPrimitiveType
            ).apply { isAccessible = true }
            expect((resolveAndOnly.invoke(plugin, rootProj, ext.backends, "implementation", false) as List<*>).isEmpty()).toBe(true)

            // resolveModuleDependency with emitModuleDependency = false via META-INF/genericui/extensions/*.json
            val pluginExtJsonDir = File(rootDir, "META-INF/genericui/extensions").apply { mkdirs() }
            File(pluginExtJsonDir, "w12plugvirtual.json").writeText(
                """
                {
                  "id": "w12.plug.virtual",
                  "modulePath": ":extensions:test:w12plugvirtual",
                  "emitModuleDependency": false
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
            expect(plugin.resolveModuleDependency(rootProj, ":extensions:test:w12plugvirtual") == null).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiWebDistributionTask covers stylesheet staging/autoload, gui metadata copy, resource collision, manifest/SW builders, and LOADER_JS_SOURCE") {
        val tempDir = Files.createTempDirectory("w12_webdist_").toFile()
        try {
            val projDir = File(tempDir, "web-proj").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w12Web").build()
            val task = proj.tasks.register("w12WebDist", GenericUiWebDistributionTask::class.java).get()
            val cls = GenericUiWebDistributionTask::class.java

            expect(GenericUiWebDistributionTask.LOADER_JS_SOURCE.contains("__GENERICUI_LOADER_ACTIVE__")).toBe(true)

            val buildDir = proj.layout.buildDirectory.asFile.get()
            val webCssDir = File(buildDir, "generated/genericui/web-css").apply { mkdirs() }
            val stylesOutDir = File(buildDir, "generated/genericui/styles").apply { mkdirs() }
            val appDir = File(tempDir, "dist/app").apply { mkdirs() }

            // Duplicate root css gets deleted when mappedRel has '/'
            File(projDir, "src/commonMain/resources/styles/app.scss").apply {
                parentFile?.mkdirs()
                writeText("body { color: red; }", Charsets.UTF_8)
            }
            File(webCssDir, "app.css").writeText("body { color: red; }", Charsets.UTF_8)
            File(stylesOutDir, "app.css").writeText("body { color: blue; }", Charsets.UTF_8)
            File(appDir, "app.css").writeText("stale root css", Charsets.UTF_8)

            val resolveStyle = cls.getDeclaredMethod(
                "resolveAndStageAppStylesheet",
                File::class.java,
                File::class.java,
                File::class.java
            ).apply { isAccessible = true }

            // Configured globalStyleSheet fallback search in compiledCssDirs
            task.globalStyleSheet.set("sub/custom.scss")
            File(webCssDir, "sub/custom.css").apply {
                parentFile?.mkdirs()
                writeText(".c { display: block; }", Charsets.UTF_8)
            }
            val stagedCustom = resolveStyle.invoke(task, projDir, buildDir, appDir) as String?
            expect(stagedCustom).toBe("app/sub/custom.css")
            expect(File(appDir, "app.css").exists()).toBe(false)

            // Fallback autoload when configuredGlobal is unset
            task.globalStyleSheet.set("")
            val autoLoaded = resolveStyle.invoke(task, projDir, buildDir, appDir) as String?
            expect(autoLoaded != null).toBe(true)

            // scanPackagedResources 2nd collision (relPath.replace('/', '_'))
            val outDir = File(tempDir, "dist-scan").apply { mkdirs() }
            File(outDir, "a/logo.png").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            File(outDir, "b/logo.png").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(2)) }
            File(outDir, "c/logo.png").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(3)) }
            val scanRes = cls.getDeclaredMethod(
                "scanPackagedResources",
                File::class.java,
                String::class.java,
                String::class.java,
                Set::class.java
            ).apply { isAccessible = true }
            val scanned = scanRes.invoke(task, outDir, "manifest.webmanifest", "w12Web", emptySet<String>()) as List<*>
            expect(scanned.size).toBe(3)

            // inferResourceTypeFromExtension
            val inferType = cls.getDeclaredMethod("inferResourceTypeFromExtension", String::class.java)
                .apply { isAccessible = true }
            expect(inferType.invoke(task, "ttf")).toBe("font")
            expect(inferType.invoke(task, "bin")).toBe("raw")

            // stageServiceWorkerPluginScripts & collectOfflineResourcePaths & buildManifestJson & generateServiceWorkerJs
            val stagedPlugins = cls.getDeclaredMethod(
                "stageServiceWorkerPluginScripts",
                File::class.java,
                File::class.java,
                File::class.java,
                List::class.java,
                Map::class.java
            ).apply { isAccessible = true }.invoke(
                task,
                outDir,
                projDir,
                buildDir,
                listOf("./inline-sw.js"),
                mapOf("inline-sw.js" to "// sw")
            ) as List<*>
            expect(stagedPlugins.isNotEmpty()).toBe(true)

            File(outDir, "worker.sw.wasm").writeBytes(byteArrayOf(1))
            File(outDir, "worker.sw.js").writeText("// w")
            val collectOffline = cls.getDeclaredMethod(
                "collectOfflineResourcePaths",
                File::class.java,
                String::class.java,
                String::class.java,
                Boolean::class.javaPrimitiveType,
                String::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                List::class.java
            ).apply { isAccessible = true }
            val offlineList = collectOffline.invoke(
                task,
                outDir,
                "w12Web",
                "manifest.webmanifest",
                true,
                null,
                null,
                "app",
                "w12Web.wasm",
                "w12Web.js",
                emptyList<String>(),
                listOf("https://cdn.example.com/lib.js"),
                listOf("worker"),
                emptyList<Any>()
            ) as List<*>
            expect("worker.sw.wasm" in offlineList).toBe(true)

            val buildManifest = cls.getDeclaredMethod(
                "buildManifestJson",
                File::class.java,
                File::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                List::class.java
            ).apply { isAccessible = true }
            val manifestJson = buildManifest.invoke(task, projDir, outDir, "W12", null, "app", "#0d6efd", emptyList<String>()) as String
            expect(manifestJson.contains("\"name\"")).toBe(true)

            val swJs = task.generateServiceWorkerJs(listOf("./", "index.html"), "hash123")
            expect(swJs.contains("hash123")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiPackageSwingJarTask, GenericUiBuildNativeSharedLibsTask, and GenericUiSassCompileTask cover runtime JARs, native shared libs, and Sass edge branches") {
        val tempDir = Files.createTempDirectory("w12_swing_native_sass_").toFile()
        try {
            // 1. GenericUiPackageSwingJarTask
            val swingProjDir = File(tempDir, "swing-app").apply { mkdirs() }
            val fakeGuiRoot = File(tempDir, "fake-gui-root").apply {
                mkdirs()
                File(this, "desktop/build.gradle.kts").apply { parentFile?.mkdirs(); writeText("//") }
                File(this, "common/build/classes/kotlin/jvm/main/com/w12/C.class").apply {
                    parentFile?.mkdirs()
                    writeBytes(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
                }
            }
            val fakeKnodeRoot = File(tempDir, "fake-knode-root").apply {
                mkdirs()
                File(this, "core/build.gradle.kts").apply { parentFile?.mkdirs(); writeText("//") }
                File(this, "core/build/classes/kotlin/jvm/main/com/w12/K.class").apply {
                    parentFile?.mkdirs()
                    writeBytes(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
                }
            }
            val swingProj = ProjectBuilder.builder().withProjectDir(swingProjDir).withName("w12Swing").build()
            val swingTask = swingProj.tasks.register("w12SwingJar", GenericUiPackageSwingJarTask::class.java).get().apply {
                includedBuildRootPaths.set(listOf(fakeGuiRoot.absolutePath, fakeKnodeRoot.absolutePath))
            }
            val modJarsDir = File(tempDir, "swing-mod-jars").apply { mkdirs() }
            val modJars = swingTask.resolveModuleJvmClassesJars(
                listOf(":GenericUI:common", "GenericUI:common", ":w12Swing", "", ":"),
                swingProjDir,
                modJarsDir
            )
            expect(modJars.isNotEmpty()).toBe(true)

            val incDep = ExtensionIncludedBuildJvmDependency(
                buildName = "knode",
                mavenGroup = "com.nexustools.knode",
                modulePaths = listOf(":core")
            )
            val incJars = swingTask.resolveIncludedBuildJvmClassesJars(
                dependency = incDep,
                moduleNames = listOf("core", ":"),
                rootDir = swingProjDir,
                moduleJarsDir = modJarsDir
            )
            expect(incJars.isNotEmpty()).toBe(true)

            // resolveJvmRuntimeJars filtering -sources/-javadoc/-metadata jars & missing detached coords
            val cfg = swingProj.configurations.create("runtimeClasspath")
            val goodJar = File(tempDir, "good.jar").apply {
                JarOutputStream(outputStream().buffered()).use { jos ->
                    jos.putNextEntry(JarEntry("com/w12/Ok.class"))
                    jos.write(byteArrayOf(1, 2, 3))
                    jos.closeEntry()
                }
            }
            val srcJar = File(tempDir, "good-sources.jar").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val docJar = File(tempDir, "good-javadoc.jar").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val metaJar = File(tempDir, "good-metadata.jar").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            swingProj.dependencies.add(cfg.name, swingProj.files(goodJar, srcJar, docJar, metaJar))
            swingProj.dependencies.add(cfg.name, "com.w12.missing:ghost:9.9.9")
            val resolveJvmRt = GenericUiPackageSwingJarTask::class.java.getDeclaredMethod(
                "resolveJvmRuntimeJars",
                File::class.java,
                File::class.java
            ).apply { isAccessible = true }
            val rtJars = resolveJvmRt.invoke(swingTask, File(tempDir, "swing-work").apply { mkdirs() }, swingProjDir) as List<*>
            expect(rtJars.any { (it as File).name == "good.jar" }).toBe(true)
            expect(rtJars.none { (it as File).name.endsWith("-sources.jar") }).toBe(true)

            // 2. GenericUiBuildNativeSharedLibsTask
            val nativeTask = swingProj.tasks.register("w12Native", GenericUiBuildNativeSharedLibsTask::class.java).get().apply {
                konanTarget.set("ios_arm64")
                backendVariant.set("gtk")
                optimized.set(false)
                konanHomePath.set(File(tempDir, "konan-home").apply { mkdirs() }.absolutePath)
                outputSharedLibsDir.set(File(tempDir, "native-out"))
            }
            expect(nativeTask.processRunnerForTesting == null).toBe(true)
            val nonDesktopErr = w12MppUnwrap { nativeTask.buildSharedLibraries() }
            expect(nonDesktopErr is GradleException).toBe(true)

            // collectAllowedModuleGroupIds via reflection
            val collectAllowed = GenericUiBuildNativeSharedLibsTask::class.java.getDeclaredMethod(
                "collectAllowedModuleGroupIds",
                GenericUiNativeSharedLibraryCatalog.SharedLibraryPlan::class.java,
                Set::class.java
            ).apply { isAccessible = true }
            val dummyKlib = GenericUiNativeSharedLibraryCatalog.KlibManifestInfo(
                file = File(tempDir, "k1.klib"),
                uniqueName = "com.w12:k1",
                depends = emptyList(),
                linkerOpts = emptyList(),
                nativeTargets = listOf("linux_x64"),
                isInterop = false
            )
            val plan = GenericUiNativeSharedLibraryCatalog.SharedLibraryPlan(
                konanTargetName = "linux_x64",
                backendVariant = "gtk",
                allResolvedKlibs = listOf(dummyKlib),
                cachedKlibsOrdered = emptyList(),
                uncachedKlibs = emptyList(),
                groupsOrdered = listOf(
                    GenericUiNativeSharedLibraryCatalog.SharedLibraryGroupPlan("knode-mod-a", "liba.so", listOf(dummyKlib), listOf("knode-mod-b")),
                    GenericUiNativeSharedLibraryCatalog.SharedLibraryGroupPlan("knode-mod-b", "libb.so", emptyList(), emptyList()),
                    GenericUiNativeSharedLibraryCatalog.SharedLibraryGroupPlan("knode", "libknode.so", emptyList(), emptyList())
                ),
                klibToGroupId = emptyMap()
            )
            @Suppress("UNCHECKED_CAST")
            val allowed = collectAllowed.invoke(nativeTask, plan, setOf("knode-mod-a")) as Set<String>
            expect("knode-mod-b" in allowed).toBe(true)

            // linkOrCopyArtifact + signMacBinary
            val srcArt = File(tempDir, "art-src.so").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val dstLink = File(tempDir, "art-dst.so")
            nativeTask.linkOrCopyArtifact(srcArt, dstLink)
            expect(dstLink.exists() || Files.isSymbolicLink(dstLink.toPath())).toBe(true)

            val prevSignRunner = GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting
            try {
                GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = { cmd ->
                    expect("--identifier" in cmd).toBe(true)
                    0 to "signed"
                }
                GenericUiBuildNativeSharedLibsTask.signMacBinary(srcArt, identifier = "com.w12.app")
            } finally {
                GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = prevSignRunner
            }

            // 3. GenericUiSassCompileTask
            val sassTask = swingProj.tasks.register("w12Sass", GenericUiSassCompileTask::class.java).get()
            val stylesDir = File(tempDir, "res/styles").apply { mkdirs() }
            File(tempDir, "res/gui/drawable/badge.png").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            val resIndex = sassTask.discoverLocalResources(stylesDir)
            expect(resIndex.drawables["badge"]).toBe("gui/drawable/badge.png")

            val tokResolved = sassTask.resolveResourceTokens("background: url(@drawable/badge); font-size: 16sp;")
            expect(tokResolved.contains("res://drawable/badge")).toBe(true)

            val weirdCss = """
                ${'$'}gap: 10px;
                .w12-edge {
                    width: calc(10px + -calc(5px + 2px));
                    height: min(10px, 20px);
                    min-width: clamp(1px, 2px);
                    max-width: bogusfn(1px);
                    color: #12345;
                    background-color: rgb(100 150 200);
                    border-color: rgb(bad%, 0, 0);
                    outline-color: hsla(120deg 50% 50% / bad%);
                    cursor: url("@drawable/arrow") 4 8, pointer;
                    animation: fadeIn 200ms ease normal none;
                    grid-template-columns: minmax(10px) repeat(bad, 1fr);
                    display: bogus-display;
                    font-weight: bogus-weight;
                    text-align: bogus-align;
                    text-transform: bogus-transform;
                    white-space: bogus-ws;
                    align-items: bogus-ai;
                    justify-items: bogus-ji;
                    user-select: bogus-us;
                    margin: #{${'$'}gap};
                }
            """.trimIndent()
            val transformedSass = sassTask.transformSassToCss(
                source = weirdCss,
                minifyOutput = false,
                targetBackendMask = GenericUiBackendStyleMask.WEB
            )
            expect(transformedSass.contains(".w12-edge")).toBe(true)
            expect(transformedSass.contains("margin: 10px")).toBe(true)

            val compiledKt = sassTask.generatePrecompiledKotlinSource(
                cssText = transformedSass,
                packageName = "com.w12.styles",
                objectName = "W12EdgeStyles",
                stylesheetName = "edge"
            )
            expect(compiledKt.contains("object W12EdgeStyles")).toBe(true)
            expect(compiledKt.contains("CssAnimationDirection.NORMAL")).toBe(true)
            expect(compiledKt.contains("res://drawable/arrow")).toBe(true)

            val cursorMethod = GenericUiSassCompileTask::class.java
                .getDeclaredMethod("emitCustomCursorExpr", String::class.java)
                .apply { isAccessible = true }
            val resCursor = cursorMethod.invoke(sassTask, "res://drawable/arrow 4 8, pointer") as String?
            expect(resCursor != null && resCursor.contains("res://drawable/arrow")).toBe(true)

            val themedCss = GenericUiSassCompileTask.compileThemedScssForLightAndDarkStatic(
                source = ":root { color: ${'$'}primary; } .box { padding: 1em; color: ${'$'}primary; }",
                lightPalette = mapOf("primary" to "#111111"),
                darkPalette = mapOf("primary" to "#eeeeee"),
                themeMode = "light",
                minifyOutput = false,
                targetBackendMask = GenericUiBackendStyleMask.WEB
            )
            expect(themedCss.contains("[data-bs-theme=\"dark\"]")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
