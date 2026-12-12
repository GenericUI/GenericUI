package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.DesktopExtensionContribution
import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributor
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.SecondaryDesktopExecutableContribution
import com.nexustools.knode.gradle.KNodeExtension
import com.nexustools.knode.gradle.KNodeGeneratedBootstrapTask
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.Action
import org.gradle.api.Project
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.api.tasks.TaskProvider
import org.gradle.testfixtures.ProjectBuilder
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files

private class Wave10AndroidHostTestBuilder {
    var includeAndroidResources: Boolean = false
    var returnDefaultValues: Boolean = false
}

private class Wave10AndroidExtThrowingActionThenFn {
    var namespace: String = ""
    var compileSdk: Int? = null
    var minSdk: Int? = null
    val builder = Wave10AndroidHostTestBuilder()

    @Suppress("UNUSED_PARAMETER")
    fun withHostTest(action: Action<Wave10AndroidHostTestBuilder>) {
        throw IllegalStateException("Action overload unavailable")
    }

    fun withHostTest(fn: (Wave10AndroidHostTestBuilder) -> Unit) {
        fn(builder)
    }
}

private class Wave10AndroidExtThrowingFnThenNoArg {
    var called = false

    @Suppress("UNUSED_PARAMETER")
    fun withHostTest(fn: (Wave10AndroidHostTestBuilder) -> Unit) {
        throw IllegalStateException("Fn overload unavailable")
    }

    fun withHostTest() {
        called = true
    }
}

private class Wave10FakeKjestExt {
    var perTestTimeoutMs: Long = 0L
    var testTimeoutSeconds: Long = 0L
}

private class Wave10ExposedGradlePlugin : GenericUiGradlePlugin() {
    fun exposedCreateNativeSharedLibraryCatalog() = createNativeSharedLibraryCatalog()
    fun exposedRegisterNativeSharedLibraryTasks(project: Project, extension: KNodeExtension) =
        registerNativeSharedLibraryTasks(project, extension)
    fun exposedBuildSpiContext(project: Project, extension: KNodeExtension) =
        buildSpiContext(project, extension)
    fun callOnAfterEvaluate(
        project: Project,
        extension: KNodeExtension,
        generatedBootstrapRoot: File,
        bootstrapTaskProvider: TaskProvider<KNodeGeneratedBootstrapTask>
    ) {
        super.onAfterEvaluate(project, extension, generatedBootstrapRoot, bootstrapTaskProvider)
    }
}

@JestSuite
val wave10MultiplatformAndPluginSuite: JestSuiteNode = jestSuite("Wave10 Multiplatform & GradlePlugin Coverage") {

    it("GenericUiMultiplatformConfigurator covers macOS signing/helpers, Linux/Windows dist & link hooks, Android KMP target, iPadOS fallback, and curses JVM", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave10_mpp_").toFile()
        val origOs = System.getProperty("os.name")
        try {
            val helperContrib = object : GenericUiExtensionContributor {
                override val id: String = "w10-helper-contrib"
                override val extensionModulePath: String = ":ext:w10helper"
                override fun contributeDesktop(context: ExtensionBuildContext) =
                    DesktopExtensionContribution(
                        secondaryExecutables = listOf(
                            SecondaryDesktopExecutableContribution(
                                binaryBaseName = "w10-helper.exe",
                                entryPointFqn = "com.w10.helperMain",
                                macosHelperBundleSuffix = "Helper",
                                macosHelperBundleIdSuffix = "helper",
                                macosHelperLsUiElement = true,
                                legacyBinaryBaseNames = listOf("w10-old-helper")
                            )
                        )
                    )
            }
            GenericUiExtensionContributorRegistry.register(helperContrib)
            try {
                // 1) configureTargetsAndBinariesEarly with GenericUiExtension present, curses JVM sole scope, iPadOS fallback, external callback throwing
                val rootDir = File(tempDir, "root").apply { mkdirs() }
                val rootProj = ProjectBuilder.builder().withProjectDir(rootDir).withName("W10Root").build()
                val daemonDir = File(rootDir, "daemon").apply { mkdirs() }
                val daemonProj = ProjectBuilder.builder().withProjectDir(daemonDir).withName("daemon").withParent(rootProj).build()
                daemonProj.tasks.register("assemble")

                val appDir = File(rootDir, "app").apply { mkdirs() }
                val appProj = ProjectBuilder.builder().withProjectDir(appDir).withName("w10app").withParent(rootProj).build()
                appProj.group = "com.w10.app"
                appProj.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
                appProj.pluginManager.apply("com.nexustools.genericui")
                val kmp = appProj.extensions.getByType(KotlinMultiplatformExtension::class.java)
                val guiExt = appProj.extensions.getByType(GenericUiExtension::class.java)
                val knodeExt = appProj.extensions.getByType(KNodeExtension::class.java)

                val cfg = GenericUiMultiplatformConfigurator()
                cfg.configureTargetsAndBinariesEarly(appProj, knodeExt)

                guiExt.application {
                    baseName = "W10App"
                    createExecutableBinaries = true
                    desktop {
                        appName = "W10App"
                        appId = "com.w10.app"
                    }
                }
                guiExt.backends {
                    windows()
                    macos()
                    gtk()
                    kde()
                    ipados()
                    swing()
                    web()
                    curses { enableJvm = true }
                }
                guiExt.extensions {
                    media()
                    gpu()
                    daemonGui {
                        enabled = true
                        coBundleDaemon = true
                        daemonBinaryProject = ":daemon"
                        daemonId = "w10daemon"
                    }
                    customModulePaths.add(":ext:w10helper")
                }
                val relSrcDir = File(appDir, "extra-rel-src").apply { mkdirs() }
                expect(relSrcDir.isDirectory).toBe(true)
                val absSrcDir = File(tempDir, "extra-abs-src").apply { mkdirs() }
                guiExt.sourceSets {
                    common {
                        kotlinSrcDir(absSrcDir)
                        kotlinSrcDir("extra-rel-src")
                        kotlinSrcDirs.add(12345)
                        implementation("org.example:common-extra:1.0")
                    }
                    appleCommon {
                        implementation("org.example:apple-extra:1.0")
                    }
                }
                guiExt.externalTargetsConfiguredCallbacks.add(Runnable {
                    throw IllegalStateException("Simulated failing external target callback")
                })

                // Create/lookup cursesMain, appleMain, and iosArm64Main without ipadosMain so fallback branches hit
                kmp.sourceSets.maybeCreate("cursesMain")
                kmp.sourceSets.maybeCreate("appleMain")
                kmp.sourceSets.maybeCreate("iosArm64Main")
                kmp.sourceSets.maybeCreate("iosSimulatorArm64Main")

                val bootstrapRoot = File(appProj.layout.buildDirectory.asFile.get(), "generated/knode/bootstrap")
                cfg.configure(appProj, knodeExt, bootstrapRoot)
                GenericUiMultiplatformConfigurator.applySourceSetDependencies(appProj, guiExt)
                GenericUiMultiplatformConfigurator.registerBuildTargetTasks(appProj, guiExt)

                // Register fake bundle tasks + test tasks + link tasks so registerBuildTargetTasks dependsOn & Windows doFirst/doLast cover lines
                listOf(
                    "bundleGenericUiVlc",
                    "bundleGenericUiAngle",
                    "bundleGenericUiVulkan",
                    "prepareGenericUiDesktopResources",
                    "kjestMingwX64Test",
                    "kjestMacosArm64Test",
                    "kjestLinuxX64Test",
                    "kjestIosSimulatorArm64Test"
                ).forEach { tName ->
                    if (appProj.tasks.findByName(tName) == null) {
                        appProj.tasks.register(tName)
                    }
                }

                // Exercise Windows & Mac host link hook branches for registerBuildTargetTasks
                val hooksDir = File(tempDir, "hooks-proj").apply { mkdirs() }
                val hooksProj = ProjectBuilder.builder().withProjectDir(hooksDir).withName("hooks").build()
                val hooksExt = hooksProj.extensions.create("genericui", GenericUiExtension::class.java)
                hooksExt.application {
                    baseName = "W10App"
                    desktop {
                        appName = "W10App"
                        appId = "com.w10.app"
                    }
                }
                hooksExt.backends {
                    windows()
                    macos()
                }
                hooksExt.extensions {
                    media()
                    gpu()
                    customModulePaths.add(":ext:w10helper")
                }
                hooksExt.testing.visualOnWindows = true

                val linkWinExe = hooksProj.tasks.register("linkDebugExecutableMingwX64").get()
                val linkWinRelease = hooksProj.tasks.register("linkReleaseExecutableMingwX64").get()
                val linkWinJestRunner = hooksProj.tasks.register("linkJestRunnerDebugExecutableMingwX64").get()
                val linkMacJestRunner = hooksProj.tasks.register("linkJestRunnerDebugExecutableMacosArm64").get()

                val hBuildDir = hooksProj.layout.buildDirectory.asFile.get()
                val hWinBinDir = File(hBuildDir, "bin/mingwX64/debugExecutable").apply { mkdirs() }
                File(hWinBinDir, "W10App.exe").writeBytes(byteArrayOf(1, 2))
                File(hBuildDir, "bin/mingwX64/jestRunnerDebugExecutable").mkdirs()
                File(hBuildDir, "generated/genericui/nativeBundle/vlc/windows/libvlc.dll").apply {
                    parentFile?.mkdirs(); writeBytes(byteArrayOf(1))
                }
                File(hBuildDir, "generated/genericui/nativeBundle/vlc/macos/opus_fix_plugins/libopus.dylib").apply {
                    parentFile?.mkdirs(); writeBytes(byteArrayOf(1))
                }
                File(hBuildDir, "bin/macosArm64/debugExecutable").mkdirs()

                System.setProperty("os.name", "Windows 11")
                GenericUiMultiplatformConfigurator.registerBuildTargetTasks(hooksProj, hooksExt)
                linkWinExe.actions.forEach { it.execute(linkWinExe) }
                linkWinRelease.actions.forEach { it.execute(linkWinRelease) }
                linkWinJestRunner.actions.forEach { it.execute(linkWinJestRunner) }
                expect(File(hWinBinDir, "libvlc.dll").isFile).toBe(true)

                System.setProperty("os.name", "Mac OS X")
                GenericUiMultiplatformConfigurator.registerBuildTargetTasks(hooksProj, hooksExt)
                linkMacJestRunner.actions.forEach { it.execute(linkMacJestRunner) }

                val bDir = appProj.layout.buildDirectory.asFile.get()
                File(bDir, "generated/genericui/nativeBundle/vlc/windows/libvlc.dll").apply {
                    parentFile?.mkdirs(); writeBytes(byteArrayOf(1))
                }

                System.setProperty("os.name", "Linux")
                val linuxProj = ProjectBuilder.builder().withProjectDir(File(tempDir, "lin-proj").apply { mkdirs() }).withName("lin").build()
                val linExt = linuxProj.extensions.create("genericui", GenericUiExtension::class.java)
                linExt.backends { gtk(); kde() }
                GenericUiMultiplatformConfigurator.registerBuildTargetTasks(linuxProj, linExt)

                System.setProperty("os.name", "Mac OS X")
                val macProj = ProjectBuilder.builder().withProjectDir(File(tempDir, "mac-proj").apply { mkdirs() }).withName("mac").build()
                val macExt = macProj.extensions.create("genericui", GenericUiExtension::class.java)
                macExt.backends { macos(); ios(); ipados() }
                macExt.extensions { media(); gpu(); customModulePaths.add(":ext:w10helper") }
                GenericUiMultiplatformConfigurator.registerBuildTargetTasks(macProj, macExt)

                // macOS assembleMacosAppBundle with stale dylib/kexe/helper/frameworks and signCommandRunnerForTesting
                val macBinDir = File(bDir, "bin/macosArm64/debugExecutable").apply { mkdirs() }
                File(macBinDir, "W10App.kexe").writeBytes(byteArrayOf(0xCF.toByte(), 0xFA.toByte(), 0xED.toByte(), 0xFE.toByte()))
                val machOBytes = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN).apply {
                    putInt(0, 0xFEEDFACF.toInt())
                }.array()
                File(macBinDir, "w10-helper.exe").writeBytes(machOBytes)
                File(macBinDir, "libgenericui-macos.dylib").writeBytes(byteArrayOf(1, 2))
                val macDistDir = File(bDir, "dist/mac/development").apply { mkdirs() }
                val appContents = File(macDistDir, "W10App.app/Contents")
                val staleMacOsDir = File(appContents, "MacOS").apply { mkdirs() }
                File(staleMacOsDir, "stale.dylib").writeBytes(byteArrayOf(1))
                File(staleMacOsDir, "stale-other.kexe").writeBytes(byteArrayOf(1))
                File(staleMacOsDir, "W10App").writeBytes(byteArrayOf(1))
                val staleFwDir = File(appContents, "Frameworks").apply { mkdirs() }
                File(staleFwDir, "libgenericui-stale.dylib").writeBytes(byteArrayOf(1))
                val helperMacOsDir = File(appContents, "Helpers/W10App Helper.app/Contents/MacOS").apply { mkdirs() }
                File(helperMacOsDir, "stale-helper.kexe").writeBytes(byteArrayOf(1))
                File(helperMacOsDir, "w10-helper").writeBytes(byteArrayOf(1))
                File(macDistDir, "loose.kexe").writeBytes(byteArrayOf(1))

                val opusSrc = File(bDir, "generated/genericui/nativeBundle/vlc/macos/opus_fix_plugins").apply { mkdirs() }
                File(opusSrc, "libopus.dylib").writeBytes(byteArrayOf(1))

                GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = { _ -> 0 to "" }
                try {
                    val devMac = appProj.tasks.named("developmentMac").get()
                    devMac.actions.forEach { it.execute(devMac) }
                } finally {
                    GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = null
                }
                expect(File(staleMacOsDir, "stale.dylib").exists()).toBe(false)
                expect(File(staleFwDir, "libgenericui-stale.dylib").exists()).toBe(false)
                expect(File(helperMacOsDir, "stale-helper.kexe").exists()).toBe(false)
                expect(File(macDistDir, "loose.kexe").exists()).toBe(false)

                // Linux GTK/KDE dist tasks when kdeOnly/gtkOnly source dirs are empty -> fallback to expandedSourceDirs & stale cleanup
                val emptyLinuxProj = ProjectBuilder.builder().withProjectDir(File(tempDir, "empty-lin").apply { mkdirs() }).withName("elin").build()
                val emptyLinExt = emptyLinuxProj.extensions.create("genericui", GenericUiExtension::class.java)
                emptyLinExt.backends { gtk(); kde() }
                emptyLinExt.application { createExecutableBinaries = false }
                GenericUiMultiplatformConfigurator.registerBuildTargetTasks(emptyLinuxProj, emptyLinExt)
                val emptyBuildDir = emptyLinuxProj.layout.buildDirectory.asFile.get()
                val gtkDist = File(emptyBuildDir, "dist/linux-gtk/x64/development").apply { mkdirs() }
                File(gtkDist, "libgenericui-stale.so").writeBytes(byteArrayOf(1))
                File(gtkDist, "stale.dll.a").writeBytes(byteArrayOf(1))
                val eGtk = emptyLinuxProj.tasks.named("developmentLinuxGtk").get()
                eGtk.actions.forEach { it.execute(eGtk) }
                val eKde = emptyLinuxProj.tasks.named("developmentLinuxKde").get()
                eKde.actions.forEach { it.execute(eKde) }
                expect(File(gtkDist, "libgenericui-stale.so").exists()).toBe(false)
                expect(File(gtkDist, "stale.dll.a").exists()).toBe(false)

                // Daemon co-bundle fallback when daemonBuildDir doesn't exist + resolveDaemonCoBundleTasks assemble fallback
                val compCls = GenericUiMultiplatformConfigurator.Companion::class.java
                val resolveDaemon = compCls.getDeclaredMethod(
                    "resolveDaemonCoBundleTasks",
                    Project::class.java,
                    GenericUiExtension::class.java,
                    List::class.java
                ).apply { isAccessible = true }
                val daemonTasks = resolveDaemon.invoke(
                    GenericUiMultiplatformConfigurator.Companion,
                    appProj,
                    guiExt,
                    listOf("linkNonExistent")
                ) as List<*>
                expect(daemonTasks.size).toBe(1)

                // configureAndroidTargetIfPresent + configureHostTest fallback paths + invokeNoArg Action/Fn1
                val kmpAndProj = ProjectBuilder.builder().withProjectDir(File(tempDir, "kmp-and").apply { mkdirs() }).withName("kmpand").build()
                kmpAndProj.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
                val kmpAndExt = kmpAndProj.extensions.getByType(KotlinMultiplatformExtension::class.java)
                val fakeAndroid = Wave10AndroidExtThrowingActionThenFn()
                (kmpAndExt as org.gradle.api.plugins.ExtensionAware).extensions.add("android", fakeAndroid)
                val guiAndExt = GenericUiExtension().apply {
                    android {
                        manifest {
                            compileSdk = 35
                            minSdk = 26
                        }
                    }
                }
                val cfgKmpAnd = compCls.getDeclaredMethod(
                    "configureAndroidTargetIfPresent",
                    Project::class.java,
                    Any::class.java,
                    org.gradle.api.NamedDomainObjectCollection::class.java,
                    GenericUiExtension::class.java
                ).apply { isAccessible = true }
                // Early return when plugin absent
                cfgKmpAnd.invoke(
                    GenericUiMultiplatformConfigurator.Companion,
                    kmpAndProj,
                    kmpAndExt,
                    kmpAndExt.targets,
                    guiAndExt
                )
                val pluginContainerProxy = java.lang.reflect.Proxy.newProxyInstance(
                    kmpAndProj.plugins.javaClass.classLoader,
                    arrayOf(org.gradle.api.plugins.PluginContainer::class.java)
                ) { _, m, args ->
                    if (m.name == "hasPlugin" && args != null && args.size == 1 && args[0] == "com.android.kotlin.multiplatform.library") {
                        true
                    } else {
                        m.invoke(kmpAndProj.plugins, *(args ?: emptyArray()))
                    }
                } as org.gradle.api.plugins.PluginContainer
                val androidFlagProj = java.lang.reflect.Proxy.newProxyInstance(
                    Project::class.java.classLoader,
                    arrayOf(Project::class.java)
                ) { _, m, args ->
                    if (m.name == "getPlugins" && (args == null || args.isEmpty())) {
                        pluginContainerProxy
                    } else {
                        m.invoke(kmpAndProj, *(args ?: emptyArray()))
                    }
                } as Project
                cfgKmpAnd.invoke(
                    GenericUiMultiplatformConfigurator.Companion,
                    androidFlagProj,
                    kmpAndExt,
                    kmpAndExt.targets,
                    guiAndExt
                )
                expect(fakeAndroid.compileSdk).toBe(35)
                expect(fakeAndroid.minSdk).toBe(26)
                expect(fakeAndroid.builder.includeAndroidResources).toBe(true)

                val cfgHostTest = compCls.getDeclaredMethod("configureHostTest", Any::class.java).apply { isAccessible = true }
                val extNoArgFallback = Wave10AndroidExtThrowingFnThenNoArg()
                cfgHostTest.invoke(GenericUiMultiplatformConfigurator.Companion, extNoArgFallback)
                expect(extNoArgFallback.called).toBe(true)

                val invokeNoArg = compCls.getDeclaredMethod("invokeNoArg", Any::class.java, String::class.java)
                    .apply { isAccessible = true }
                val actionTarget = Wave10AndroidExtThrowingFnThenNoArg()
                val actionOnly = object {
                    var ran = false
                    fun doWork(action: Action<Any>) {
                        ran = true
                        action.execute(this)
                    }
                }
                val fn1Only = object {
                    var ran = false
                    fun doFn(fn: (Any?) -> Unit) {
                        ran = true
                        fn(this)
                    }
                }
                invokeNoArg.invoke(GenericUiMultiplatformConfigurator.Companion, actionOnly, "doWork")
                invokeNoArg.invoke(GenericUiMultiplatformConfigurator.Companion, fn1Only, "doFn")
                invokeNoArg.invoke(GenericUiMultiplatformConfigurator.Companion, actionTarget, "missingMethod")
                expect(actionOnly.ran).toBe(true)
                expect(fn1Only.ran).toBe(true)

                GenericUiMultiplatformConfigurator.registerBuildTargetTasks(kmpAndProj, guiAndExt)
                expect(kmpAndProj.tasks.findByName("testAndroid")).toBeNull()

                // check dependency evaluation on developmentWindows/developmentMac
                val devWinTask = appProj.tasks.named("developmentWindows").get()
                val deps = devWinTask.taskDependencies.getDependencies(devWinTask)
                expect(deps.isNotEmpty()).toBe(true)
            } finally {
                GenericUiExtensionContributorRegistry.unregister(helperContrib)
            }
        } finally {
            if (origOs != null) System.setProperty("os.name", origOs)
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiGradlePlugin covers catalog/spi/native fallback, theme.scss precompile, schema/sw providers, swing/android/web task wiring, and single-target configs", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave10_plugin_").toFile()
        try {
            // 1) GenericUiGradlePlugin subclass overrides without GenericUiExtension
            val bareDir = File(tempDir, "bare").apply { mkdirs() }
            val bareProj = ProjectBuilder.builder().withProjectDir(bareDir).withName("bare").build()
            val plugin = Wave10ExposedGradlePlugin()
            val knodeOnly = KNodeExtension()
            expect(plugin.exposedCreateNativeSharedLibraryCatalog() is GenericUiNativeSharedLibraryCatalog).toBe(true)
            plugin.exposedRegisterNativeSharedLibraryTasks(bareProj, knodeOnly)
            val bareSpi = plugin.exposedBuildSpiContext(bareProj, knodeOnly)
            expect(bareSpi.projectName).toEqual("bare")

            // 2) Full project with root GenericUI layout, dep project with theme.scss, swing + android + web + ios + ipados
            val rootDir = File(tempDir, "root-gui").apply { mkdirs() }
            File(rootDir, "desktop/build.gradle.kts").apply { parentFile?.mkdirs(); writeText("// root") }
            File(rootDir, "common/build/generated/genericui/module-resources/resources/META-INF/genericui/module-resources").mkdirs()
            File(rootDir, "extensions/media/vlc/build/generated/genericui/module-resources/resources/META-INF/genericui/module-resources").mkdirs()

            val rootProj = ProjectBuilder.builder().withProjectDir(rootDir).withName("GenericUI").build()
            val depDir = File(rootDir, "depmod").apply { mkdirs() }
            File(depDir, "src/commonMain/resources/theme.scss").apply {
                parentFile?.mkdirs()
                writeText("body { color: #112233; }\n", Charsets.UTF_8)
            }
            val depProj = ProjectBuilder.builder().withProjectDir(depDir).withName("depmod").withParent(rootProj).build()
            depProj.tasks.register("compileGenericUiResources")
            depProj.tasks.register("jvmJar")
            depProj.tasks.register("bundleAndroidMainClassesToRuntimeJar")
            depProj.tasks.register("bundleAndroidMainClassesToCompileJar")
            depProj.tasks.register("compileAndroidMain")

            val appDir = File(rootDir, "app").apply { mkdirs() }
            File(appDir, "lib/GenericUI").mkdirs()
            File(appDir, "src/commonMain/kotlin/com/w10/App.kt").apply {
                parentFile?.mkdirs()
                writeText("package com.w10\nclass App\n", Charsets.UTF_8)
            }
            File(appDir, "src/commonMain/resources/theme.scss").apply {
                parentFile?.mkdirs()
                writeText("body { color: #334455; }\n", Charsets.UTF_8)
            }

            val appProj = ProjectBuilder.builder().withProjectDir(appDir).withName("app").withParent(rootProj).build()
            appProj.group = "com.w10.group"
            // Pre-register bundleGenericUiVlc to cover existing-task branch
            appProj.tasks.register("bundleGenericUiVlc", GenericUiNativeBundleTask::class.java)
            // Add JVM + Android configurations & tasks before plugin apply
            val implCfg = appProj.configurations.create("commonMainImplementation")
            appProj.dependencies.add(implCfg.name, depProj)
            appProj.configurations.create("androidRuntimeClasspath")
            appProj.configurations.create("jvmRuntimeClasspath")
            appProj.tasks.register("compileKotlinJvm")
            appProj.tasks.register("compileAndroidMain")
            appProj.tasks.register("jsProcessResources")
            appProj.tasks.register("compileKotlinWasmJs")

            plugin.apply(appProj)
            val guiExt = appProj.extensions.getByType(GenericUiExtension::class.java)
            guiExt.testing.perTestTimeoutMs = 45_000L
            guiExt.testing.testTimeoutSeconds = 300
            guiExt.resources {
                enabled = true
                packageName = "com.w10.custom.res"
            }
            guiExt.knode.generateBootstrap = true
            guiExt.app.packageName = "com.w10.knodeapp"
            guiExt.styles {
                compileSass = true
                precompileToKotlin = true
                generateWebCss = true
                kotlinPackageName = "com.w10.custom.styles"
                globalStyleSheet = "app/theme.scss"
            }
            guiExt.application {
                baseName = "W10Main"
                desktop {
                    icon = "app/desk.svg"
                }
            }
            guiExt.backends {
                android()
                swing()
                web()
                ios()
                ipados()
                kde()
                gtk(false)
            }
            guiExt.extensions {
                media()
                gpu()
                schema()
                serviceWorker()
            }

            val appKnodeExt = appProj.extensions.getByType(KNodeExtension::class.java)
            val appBootstrapTask = appProj.tasks.named("generateKNodeBootstrap", KNodeGeneratedBootstrapTask::class.java)
            plugin.callOnAfterEvaluate(
                appProj,
                appKnodeExt,
                File(appDir, "build/generated/knode/bootstrap"),
                appBootstrapTask
            )

            val realKjest = appProj.extensions.getByType(com.nexustools.knode.jest.gradle.KJestExtension::class.java)
            expect(realKjest.timeoutMs.get()).toBe(45_000L)
            expect(realKjest.taskTimeoutSeconds.get()).toBe(300L)
            expect(realKjest.taskPrefix.get()).toBe("jestElectricRunner")

            // Evaluate providers on registered tasks
            val vulkanTask = appProj.tasks.named("bundleGenericUiVulkan", GenericUiNativeBundleTask::class.java).get()
            expect(vulkanTask.targetClassifiers.get().isNotEmpty()).toBe(true)
            val vlcTask = appProj.tasks.named("bundleGenericUiVlc", GenericUiNativeBundleTask::class.java).get()
            expect(vlcTask.bundleEnabled.get()).toBe(true)

            val schemaTask = appProj.tasks.named("generateGenericUiSchemas", GenericUiCodegenTask::class.java).get()
            expect(schemaTask.sourceFiles.files.any { it.name == "App.kt" }).toBe(true)
            expect(schemaTask.basePackageName.get().isNotEmpty()).toBe(true)
            expect(schemaTask.configuredRegistrarPackage.get()).toEqual("")

            val swTask = appProj.tasks.named("generateGenericUiServiceWorkerCodecs", GenericUiCodegenTask::class.java).get()
            expect(swTask.sourceDirectories.get().isNotEmpty()).toBe(true)
            expect(swTask.sourceFiles.files.any { it.name == "App.kt" }).toBe(true)
            expect(swTask.configuredRegistrarPackage.get()).toEqual("")

            val actTask = appProj.tasks.named("generateGenericUiAndroidActivities", GenericUiGenerateAndroidActivitiesTask::class.java).get()
            expect(actTask.precompiledStyleSheetObjectFqn.get()).toEqual("com.w10.custom.styles.GenericUiGeneratedThemeStyleSheet")
            expect(actTask.resourceRegistryInstallerExpression.get()).toEqual("com.w10.custom.res.GeneratedResourceRegistry.ensureInitialized()")
            expect(actTask.knodeBootstrapCall.get()).toEqual("com.w10.knodeapp.generated.KNodeGeneratedBootstrap.install()")

            val iosTask = appProj.tasks.named("generateGenericUiIosApp", GenericUiGenerateIosAppTask::class.java).get()
            expect(iosTask.fallbackIconPath.get()).toEqual("app/desk.svg")
            val ipadosTask = appProj.tasks.named("generateGenericUiIpadosApp", GenericUiGenerateIosAppTask::class.java).get()
            expect(ipadosTask.fallbackIconPath.get()).toEqual("app/desk.svg")

            val deskResTask = appProj.tasks.named("prepareGenericUiDesktopResources", GenericUiDesktopResourceTask::class.java).get()
            expect(deskResTask.linuxIconPath.get()).toEqual("app/desk.svg")

            val swingJarTask = appProj.tasks.named("packageGenericUiSwingDevelopmentJar", GenericUiPackageSwingJarTask::class.java).get()
            expect(swingJarTask.appVersion.get().isNotEmpty()).toBe(true)
            expect(swingJarTask.includedBuildJvmDependencySpecs.get()).toEqual(
                com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
                    .collectIncludedBuildJvmDependencies(
                        swingJarTask.enabledGenericUiModulePaths.get().toSet(),
                        appProj.projectDir
                    )
                    .map { it.toJsonString() }
            )
            expect(swingJarTask.requiredSwingRuntimeClasses.get()).toEqual(
                com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
                    .collectRequiredSwingRuntimeClasses(
                        swingJarTask.enabledGenericUiModulePaths.get().toSet(),
                        appProj.projectDir
                    )
            )
            expect(swingJarTask.includedBuildRootPaths.get().contains(rootDir.absolutePath)).toBe(true)
            expect(swingJarTask.taskDependencies.getDependencies(swingJarTask).isNotEmpty()).toBe(true)

            val apkTask = appProj.tasks.named("packageGenericUiAndroidDevelopmentApk", GenericUiPackageAndroidApkTask::class.java).get()
            expect(apkTask.taskDependencies.getDependencies(apkTask).isNotEmpty()).toBe(true)

            val webTask = appProj.tasks.named("packageGenericUiWebDevelopmentDistribution", GenericUiWebDistributionTask::class.java).get()
            expect(webTask.mustRunAfter.getDependencies(webTask).isNotEmpty()).toBe(true)

            // 3) Single-target JVM project + disabled styles/resources/knode + resolveStylesKotlinPackageName appPkg fallback
            val singleDir = File(tempDir, "single").apply { mkdirs() }
            val singleProj = ProjectBuilder.builder().withProjectDir(singleDir).withName("single").build()
            singleProj.pluginManager.apply("org.jetbrains.kotlin.jvm")
            singleProj.pluginManager.apply("com.nexustools.genericui")
            val singleExt = singleProj.extensions.getByType(GenericUiExtension::class.java)
            singleExt.styles.compileSass = false
            singleExt.styles.precompileToKotlin = false
            singleExt.styles.generateWebCss = false
            singleExt.resources.enabled = false
            singleExt.knode.generateBootstrap = false
            singleExt.app.packageName = "com.w10.single"
            (singleProj as ProjectInternal).evaluate()

            val pluginCls = GenericUiGradlePlugin::class.java
            val resolveStylesPkg = pluginCls.getDeclaredMethod("resolveStylesKotlinPackageName", Project::class.java, GenericUiExtension::class.java)
                .apply { isAccessible = true }
            expect(resolveStylesPkg.invoke(plugin, singleProj, singleExt)).toEqual("com.w10.single.styles")

            val resolveBackendCfgs = pluginCls.getDeclaredMethod(
                "resolveBackendConfigurations",
                Project::class.java,
                String::class.java,
                String::class.java
            ).apply { isAccessible = true }
            expect(resolveBackendCfgs.invoke(plugin, singleProj, ":jvm", "implementation")).toEqual(listOf("implementation"))
            expect(resolveBackendCfgs.invoke(plugin, singleProj, ":jvm", "missingCfg")).toEqual(emptyList<String>())
            expect(resolveBackendCfgs.invoke(plugin, appProj, ":unknown", "implementation")).toEqual(emptyList<String>())

            val resolveWebVariant = pluginCls.getDeclaredMethod("resolveWebVariant", Project::class.java, GenericUiExtension::class.java)
                .apply { isAccessible = true }
            expect(resolveWebVariant.invoke(plugin, singleProj, singleExt) is GenericUiResolvedVariantConfig).toBe(true)

            val resolvePreTheme = pluginCls.getDeclaredMethod("resolveGeneratedThemeStyleSheetObjectFqn", Project::class.java, GenericUiExtension::class.java)
                .apply { isAccessible = true }
            expect(resolvePreTheme.invoke(plugin, singleProj, singleExt)).toEqual("")
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
