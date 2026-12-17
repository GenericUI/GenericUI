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
import org.gradle.api.tasks.Copy
import org.gradle.api.tasks.TaskProvider
import org.gradle.testfixtures.ProjectBuilder
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files

private class Wave9ExposedPlugin : GenericUiGradlePlugin() {
    fun callOnAfterEvaluate(
        project: Project,
        extension: KNodeExtension,
        generatedBootstrapRoot: File,
        bootstrapTaskProvider: TaskProvider<KNodeGeneratedBootstrapTask>
    ) = onAfterEvaluate(project, extension, generatedBootstrapRoot, bootstrapTaskProvider)
}

private class Wave9HostTestBuilder {
    var includeAndroidResources: Boolean = false
    var returnDefaultValues: Boolean = false
}

private class Wave9FakeAndroidExtWithAction {
    var namespace: String = ""
    var compileSdk: Int = 0
    var minSdk: Int = 0
    val builder = Wave9HostTestBuilder()
    fun withHostTest(action: Action<Wave9HostTestBuilder>) {
        action.execute(builder)
    }
}

private class Wave9FakeAndroidExtWithFn {
    val builder = Wave9HostTestBuilder()
    fun withHostTest(fn: (Wave9HostTestBuilder) -> Unit) {
        fn(builder)
    }
}

private class Wave9FakeAndroidExtNoArg {
    var called = false
    fun withHostTest() {
        called = true
    }
}

@JestSuite
val wave9MultiplatformAndPluginSuite: JestSuiteNode = jestSuite("Wave9 Multiplatform & GradlePlugin Coverage") {

    it("GenericUiMultiplatformConfigurator covers desktop dist tasks, macOS helper bundles, Linux/Windows staging, iOS/iPadOS frameworks, Android hostTest, and sourceSet dep fallbacks", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave9_mpp_").toFile()
        try {
            val secContrib = object : GenericUiExtensionContributor {
                override val id: String = "w9-sec-helper"
                override val extensionModulePath: String = ":ext:w9sec"
                override fun contributeDesktop(context: ExtensionBuildContext) =
                    DesktopExtensionContribution(
                        secondaryExecutables = listOf(
                            SecondaryDesktopExecutableContribution(
                                binaryBaseName = "w9-helper",
                                entryPointFqn = "com.w9.helperMain",
                                macosHelperBundleSuffix = "Helper",
                                macosHelperBundleIdSuffix = "helper",
                                macosHelperLsUiElement = true,
                                legacyBinaryBaseNames = listOf("w9-legacy-helper")
                            ),
                            SecondaryDesktopExecutableContribution(
                                binaryBaseName = "w9-sidecar",
                                entryPointFqn = "com.w9.sidecarMain",
                                macosHelperBundleSuffix = null
                            )
                        )
                    )
            }
            GenericUiExtensionContributorRegistry.register(secContrib)
            try {
                val rootDir = File(tempDir, "root").apply { mkdirs() }
                val rootProj = ProjectBuilder.builder().withProjectDir(rootDir).withName("W9Root").build()
                val daemonDir = File(rootDir, "daemon").apply { mkdirs() }
                val daemonProj = ProjectBuilder.builder().withProjectDir(daemonDir).withName("daemon").withParent(rootProj).build()
                daemonProj.tasks.register("assemble")
                daemonProj.tasks.register("linkDebugExecutableMacosArm64")
                val daemonBin = File(daemonProj.layout.buildDirectory.asFile.get(), "bin/macosArm64/debugExecutable/w9daemon.kexe").apply {
                    parentFile?.mkdirs()
                    writeBytes(byteArrayOf(1, 2, 3))
                }
                expect(daemonBin.isFile).toBe(true)

                val appDir = File(rootDir, "app").apply { mkdirs() }
                File(appDir, "src/commonMain/kotlin/com/w9/App.kt").apply {
                    parentFile?.mkdirs()
                    writeText(
                        """
                        package com.w9
                        import com.nexustools.genericui.component.fragment.MainAppFragment
                        @MainAppFragment
                        class W9App
                        """.trimIndent(),
                        Charsets.UTF_8
                    )
                }
                val appProj = ProjectBuilder.builder().withProjectDir(appDir).withName("app").withParent(rootProj).build()
                appProj.group = "com.w9.app"
                appProj.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
                appProj.pluginManager.apply("com.nexustools.genericui")
                val kmp = appProj.extensions.getByType(KotlinMultiplatformExtension::class.java)
                val ext = appProj.extensions.getByType(GenericUiExtension::class.java)
                ext.application {
                    baseName = "W9App"
                    createExecutableBinaries = true
                    desktop {
                        appName = "W9App"
                        appId = "com.w9.app"
                        vendor = "W9"
                        copyright = "Copyright W9"
                        macLocalNetworkUsageDescription = "LAN"
                        bonjourServices("_w9._tcp")
                    }
                }
                ext.backends {
                    windows()
                    macos()
                    gtk()
                    kde()
                    ios()
                    ipados()
                    swing()
                    web()
                    curses { enableJvm = true }
                }
                ext.extensions {
                    media()
                    gpu()
                    daemonGui {
                        enabled = true
                        coBundleDaemon = true
                        daemonBinaryProject = ":daemon"
                        daemonId = "w9daemon"
                        daemonDisplayName = "W9 Daemon"
                    }
                    customModulePaths.add(":ext:w9sec")
                }

                // Add sourceSet specs + exercise addSpecDepsToConfig fallback chain
                ext.sourceSets {
                    linuxCommon { implementation("com.example:lin:1.0") }
                    nativeDesktopCommon { implementation("com.example:nd:1.0") }
                    desktopCommon { implementation("com.example:desk:1.0") }
                    systemCommon { implementation("com.example:sys:1.0") }
                    mobileCommon { implementation("com.example:mob:1.0") }
                    appleCommon { implementation("com.example:app:1.0") }
                    iosCommon { implementation("com.example:iosc:1.0") }
                    ipados { implementation("com.example:ipad:1.0") }
                    jvmCommon { implementation("com.example:jvmc:1.0") }
                }

                GenericUiMultiplatformConfigurator.configureMultiplatform(appProj, ext)
                GenericUiMultiplatformConfigurator.applySourceSetDependencies(appProj, ext)
                GenericUiMultiplatformConfigurator.registerBuildTargetTasks(appProj, ext)

                // Exercise addSpecDepsToConfig fallback prefixes on a minimal project
                val fbProj = ProjectBuilder.builder().withProjectDir(File(tempDir, "fb-deps").apply { mkdirs() }).build()
                fbProj.configurations.create("commonMainImplementation")
                val addSpecDeps = GenericUiMultiplatformConfigurator.Companion::class.java.getDeclaredMethod(
                    "addSpecDepsToConfig",
                    Project::class.java,
                    String::class.java,
                    List::class.java
                ).apply { isAccessible = true }
                listOf(
                    "linuxCustomImplementation",
                    "nativeDesktopCustomImplementation",
                    "desktopCustomImplementation",
                    "systemCustomImplementation",
                    "mobileCustomImplementation",
                    "appleCustomImplementation",
                    "iosCommonCustomImplementation",
                    "ipadosCustomImplementation",
                    "jvmCommonCustomImplementation",
                    "unknownCustomImplementation"
                ).forEachIndexed { idx, cfgName ->
                    addSpecDeps.invoke(GenericUiMultiplatformConfigurator.Companion, fbProj, cfgName, listOf("org.example:a-$idx:1.0"))
                }
                expect(fbProj.configurations.getByName("commonMainImplementation").dependencies.size).toBe(10)

                val bDir = appProj.layout.buildDirectory.asFile.get()

                // Stage macOS build artifacts & execute developmentMac
                val macBinDir = File(bDir, "bin/macosArm64/debugExecutable").apply { mkdirs() }
                File(macBinDir, "W9App.kexe").writeBytes(byteArrayOf(0xCF.toByte(), 0xFA.toByte(), 0xED.toByte(), 0xFE.toByte()))
                File(macBinDir, "w9-helper.kexe").writeBytes(byteArrayOf(1, 2, 3))
                File(macBinDir, "w9-sidecar.kexe").writeBytes(byteArrayOf(1, 2, 3))
                File(macBinDir, "libgenericui-macos.dylib").writeBytes(byteArrayOf(1, 2))
                File(macBinDir, "libgenericui-core.a").writeBytes(byteArrayOf(1))
                File(bDir, "generated/genericui/nativeBundle/vlc/macos/libvlc.dylib").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
                File(bDir, "generated/genericui/nativeBundle/gpu/macos/MoltenVK_icd.json").apply { parentFile?.mkdirs(); writeText("{}") }
                File(bDir, "generated/genericui/nativeBundle/gpu/macos/libMoltenVK.dylib").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
                File(bDir, "generated/genericui/desktop-resources/macos/icon.icns").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }

                val prevSignRunner = GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting
                GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = { _ -> 0 to "" }
                try {
                    val devMacTask = appProj.tasks.named("developmentMac").get()
                    devMacTask.actions.forEach { it.execute(devMacTask) }
                } finally {
                    GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = prevSignRunner
                }
                expect(File(bDir, "dist/mac/development/W9App.app/Contents/Info.plist").isFile).toBe(true)
                expect(File(bDir, "dist/mac/development/W9App.app/Contents/Helpers/W9App Helper.app/Contents/Info.plist").isFile).toBe(true)
                expect(File(bDir, "dist/mac/development/W9App.app/Contents/Resources/vulkan/icd.d/MoltenVK_icd.json").isFile).toBe(true)

                // Stage Linux GTK & KDE build artifacts & execute developmentLinuxGtk / productionLinuxKde
                val gtkBinDir = File(bDir, "bin/linuxX64/gtkDebugExecutable").apply { mkdirs() }
                File(gtkBinDir, "W9App-gtk.kexe").writeBytes(byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()))
                File(gtkBinDir, "w9-helper.kexe").writeBytes(byteArrayOf(1))
                File(gtkBinDir, "libgenericui-gtk.so").writeBytes(byteArrayOf(1))
                File(bDir, "generated/genericui/nativeBundle/vlc/linux/libvlc.so").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
                File(bDir, "generated/genericui/nativeBundle/gpu/linux/libvulkan.so").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
                val gtkDistDir = File(bDir, "dist/linux-gtk/x64/development").apply { mkdirs() }
                File(gtkDistDir, "libgenericui-kde.so").writeBytes(byteArrayOf(1))
                File(gtkDistDir, "w9-legacy-helper.kexe").writeBytes(byteArrayOf(1))
                File(gtkDistDir, "old.dll.a").writeBytes(byteArrayOf(1))
                val devGtkTask = appProj.tasks.named("developmentLinuxGtk").get()
                devGtkTask.actions.forEach { it.execute(devGtkTask) }
                expect(File(gtkDistDir, "w9-helper").isFile).toBe(true)
                expect(File(gtkDistDir, "libgenericui-kde.so").exists()).toBe(false)
                expect(File(gtkDistDir, "old.dll.a").exists()).toBe(false)

                val kdeBinDir = File(bDir, "bin/linuxX64/kdeReleaseExecutable").apply { mkdirs() }
                File(kdeBinDir, "W9App-kde.kexe").writeBytes(byteArrayOf(1))
                val kdeDistDir = File(bDir, "dist/linux-kde/x64/production").apply { mkdirs() }
                File(kdeDistDir, "libgenericui-gtk.so").writeBytes(byteArrayOf(1))
                val prodKdeTask = appProj.tasks.named("productionLinuxKde").get()
                prodKdeTask.actions.forEach { it.execute(prodKdeTask) }
                expect(File(kdeDistDir, "libgenericui-gtk.so").exists()).toBe(false)

                // Stage Windows artifacts & execute developmentWindows
                val winBinDir = File(bDir, "bin/mingwX64/debugExecutable").apply { mkdirs() }
                File(winBinDir, "W9App.exe").writeBytes(byteArrayOf(1))
                File(bDir, "generated/genericui/nativeBundle/gpu/windows/libEGL.dll").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
                val winDistDir = File(bDir, "dist/windows/x64/development").apply { mkdirs() }
                File(winDistDir, "stale.dll.a").writeBytes(byteArrayOf(1))
                File(winDistDir, "w9-legacy-helper.exe").writeBytes(byteArrayOf(1))
                val devWinTask = appProj.tasks.named("developmentWindows").get()
                devWinTask.actions.forEach { it.execute(devWinTask) }
                expect(File(winDistDir, "libEGL.dll").isFile).toBe(true)
                expect(File(winDistDir, "stale.dll.a").exists()).toBe(false)
                expect(File(winDistDir, "w9-legacy-helper.exe").exists()).toBe(false)

                // Direct reflective checks for Companion helpers:
                val compCls = GenericUiMultiplatformConfigurator.Companion::class.java
                val isMachO = compCls.getDeclaredMethod("isMachOBinary", File::class.java).apply { isAccessible = true }
                val machOFile = File(tempDir, "macho.bin").apply {
                    val bb = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
                    bb.putInt(0, 0xFEEDFACF.toInt())
                    writeBytes(bb.array())
                }
                expect(isMachO.invoke(GenericUiMultiplatformConfigurator.Companion, machOFile)).toBe(true)
                expect(isMachO.invoke(GenericUiMultiplatformConfigurator.Companion, File(tempDir, "missing.bin"))).toBe(false)

                val ensureRpath = compCls.getDeclaredMethod("ensureMacBinaryHasRpath", File::class.java, String::class.java)
                    .apply { isAccessible = true }
                ensureRpath.invoke(GenericUiMultiplatformConfigurator.Companion, machOFile, "@executable_path/../Frameworks")

                // assembleMacosAppBundle with no primaryExe (triggers writeMinimalMachOArm64Executable) & resourceCompilerInfoPlist
                val macFallbackDist = File(tempDir, "mac-fallback-dist").apply { mkdirs() }
                val resPlist = File(bDir, "generated/genericui/resources/backends/macos/Info.plist").apply {
                    parentFile?.mkdirs()
                    writeText("<plist/>")
                }
                File(bDir, "generated/genericui/desktop-resources/macos/Info.plist").delete()
                val assembleMac = compCls.getDeclaredMethod(
                    "assembleMacosAppBundle",
                    Project::class.java,
                    GenericUiExtension::class.java,
                    File::class.java,
                    File::class.java,
                    List::class.java,
                    String::class.java,
                    Boolean::class.javaPrimitiveType,
                    Boolean::class.javaPrimitiveType,
                    List::class.java
                ).apply { isAccessible = true }
                assembleMac.invoke(
                    GenericUiMultiplatformConfigurator.Companion,
                    appProj,
                    ext,
                    bDir,
                    macFallbackDist,
                    emptyList<File>(),
                    "development",
                    false,
                    false,
                    emptyList<SecondaryDesktopExecutableContribution>()
                )
                expect(File(macFallbackDist, "W9App.app/Contents/MacOS/W9App").isFile).toBe(true)
                expect(File(macFallbackDist, "W9App.app/Contents/Info.plist").readText()).toEqual("<plist/>")
                resPlist.delete()

                // ensurePosixAppResourcesObjectTask
                val ensurePosix = compCls.getDeclaredMethod(
                    "ensurePosixAppResourcesObjectTask",
                    Project::class.java,
                    String::class.java,
                    String::class.java
                ).apply { isAccessible = true }
                val pairObj = ensurePosix.invoke(
                    GenericUiMultiplatformConfigurator.Companion,
                    appProj,
                    "macos",
                    "macos_arm64"
                ) as Pair<*, *>
                val posixTask = appProj.tasks.named(pairObj.second as String).get()
                posixTask.actions.forEach { it.execute(posixTask) }
                expect(File(bDir, "generated/genericui/resources/backends/macos/genericui_app_resources.c").isFile).toBe(true)

                // configureHostTest + applyHostTestOptions (Action, Function1, no-arg)
                val cfgHostTest = compCls.getDeclaredMethod("configureHostTest", Any::class.java).apply { isAccessible = true }
                val extAction = Wave9FakeAndroidExtWithAction()
                cfgHostTest.invoke(GenericUiMultiplatformConfigurator.Companion, extAction)
                expect(extAction.builder.includeAndroidResources).toBe(true)
                expect(extAction.builder.returnDefaultValues).toBe(true)

                val extFn = Wave9FakeAndroidExtWithFn()
                cfgHostTest.invoke(GenericUiMultiplatformConfigurator.Companion, extFn)
                expect(extFn.builder.includeAndroidResources).toBe(true)

                val extNoArg = Wave9FakeAndroidExtNoArg()
                cfgHostTest.invoke(GenericUiMultiplatformConfigurator.Companion, extNoArg)
                expect(extNoArg.called).toBe(true)

                // dependsOnIfNotConnected
                val ssA = kmp.sourceSets.create("w9ChildSs")
                val ssB = kmp.sourceSets.create("w9ParentSs")
                val depIfNot = compCls.getDeclaredMethod("dependsOnIfNotConnected", Any::class.java, Any::class.java)
                    .apply { isAccessible = true }
                depIfNot.invoke(GenericUiMultiplatformConfigurator.Companion, ssA, ssB)
                depIfNot.invoke(GenericUiMultiplatformConfigurator.Companion, ssA, ssB)
                expect(ssB in ssA.dependsOn).toBe(true)
            } finally {
                GenericUiExtensionContributorRegistry.unregister(secContrib)
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiGradlePlugin covers printGenericUiConfig, desktop schema source wiring, web Copy/browser task wiring, and library module detection", timeoutMs = 45_000L) {
        val root = Files.createTempDirectory("wave9_gradle_plugin_").toFile()
        try {
            val rootProj = ProjectBuilder.builder().withProjectDir(root).withName("GenericUI").build()
            val commonDir = File(root, "common").apply { mkdirs() }
            val commonProj = ProjectBuilder.builder().withProjectDir(commonDir).withName("common").withParent(rootProj).build()
            val extGroupDir = File(root, "extensions").apply { mkdirs() }
            val extGroupProj = ProjectBuilder.builder().withProjectDir(extGroupDir).withName("extensions").withParent(rootProj).build()
            val uiDir = File(extGroupDir, "ui").apply { mkdirs() }
            val uiProj = ProjectBuilder.builder().withProjectDir(uiDir).withName("ui").withParent(extGroupProj).build()
            val extDir = File(uiDir, "custom").apply { mkdirs() }
            val extProj = ProjectBuilder.builder().withProjectDir(extDir).withName("custom").withParent(uiProj).build()

            val plugin = Wave9ExposedPlugin()
            val isLibMethod = GenericUiGradlePlugin::class.java.getDeclaredMethod("isGenericUiLibraryModule", Project::class.java)
                .apply { isAccessible = true }
            expect(isLibMethod.invoke(plugin, commonProj)).toBe(true)
            expect(isLibMethod.invoke(plugin, extProj)).toBe(true)

            // Consumer project with no theme -> resolveGeneratedThemeStyleSheetObjectFqn returns ""
            val consumerDir = File(root, "consumer").apply { mkdirs() }
            File(consumerDir, "src/webMain/resources/styles").mkdirs()
            File(consumerDir, "src/webMain/resources/styles/app.scss").writeText(".x { color: blue; }")
            val consumerProj = ProjectBuilder.builder().withProjectDir(consumerDir).withName("consumer").build()
            plugin.apply(consumerProj)

            // Register Copy processResources + jsBrowserProductionRun + custom dep task
            val depTask = consumerProj.tasks.register("myDepBuildTask").get()
            val copyRes = consumerProj.tasks.register("processResources", Copy::class.java).get()
            val jsBrowserRun = consumerProj.tasks.register("jsBrowserProductionRun").get()

            val cExt = consumerProj.extensions.getByType(GenericUiExtension::class.java)
            cExt.backends {
                swing()
                web()
                windows()
            }
            cExt.extensions {
                schema()
            }
            cExt.dependencyBuildTasks.add(depTask)
            cExt.dependencyBuildTasks.add("nonExistentTaskName")
            cExt.styles {
                sourceDir = "missing-styles-dir"
                compileSass = true
                generateWebCss = true
                precompileToKotlin = true
            }

            val resolveStyles = GenericUiGradlePlugin::class.java.getDeclaredMethod(
                "resolveStylesSourceDir",
                Project::class.java,
                String::class.java
            ).apply { isAccessible = true }
            val resolvedWebStyles = resolveStyles.invoke(plugin, consumerProj, "missing-styles-dir") as File?
            expect(resolvedWebStyles?.name).toEqual("styles")

            val knodeExt = consumerProj.extensions.getByType(KNodeExtension::class.java)
            val bootstrapTask = consumerProj.tasks.named("generateKNodeBootstrap", KNodeGeneratedBootstrapTask::class.java)
            plugin.callOnAfterEvaluate(
                consumerProj,
                knodeExt,
                File(consumerDir, "build/generated/knode/bootstrap"),
                bootstrapTask
            )

            val resolveThemeFqn = GenericUiGradlePlugin::class.java.getDeclaredMethod(
                "resolveGeneratedThemeStyleSheetObjectFqn",
                Project::class.java,
                GenericUiExtension::class.java
            ).apply { isAccessible = true }
            expect(resolveThemeFqn.invoke(plugin, consumerProj, cExt)).toEqual("")

            // Execute printGenericUiConfig task action
            val printTask = consumerProj.tasks.named("printGenericUiConfig").get()
            printTask.actions.forEach { it.execute(printTask) }

            expect(copyRes.taskDependencies.getDependencies(copyRes).any { it.name == "compileGenericUiSass" }).toBe(true)
            expect(jsBrowserRun.taskDependencies.getDependencies(jsBrowserRun).any { it.name == "compileGenericUiSass" }).toBe(true)
            val prepDeskTask = consumerProj.tasks.named("prepareGenericUiDesktopResources").get()
            expect(prepDeskTask.taskDependencies.getDependencies(prepDeskTask).any { it.name == "myDepBuildTask" }).toBe(true)

            // Non-MPP collectBinaryCodecSourceDirectories includes src/main/kotlin
            val nonMppProj = ProjectBuilder.builder().withProjectDir(File(root, "nonmpp").apply { mkdirs() }).withName("nonmpp").build()
            val collectBinCodecs = GenericUiGradlePlugin::class.java.getDeclaredMethod(
                "collectBinaryCodecSourceDirectories",
                Project::class.java,
                GenericUiExtension::class.java
            ).apply { isAccessible = true }
            val dirs = collectBinCodecs.invoke(plugin, nonMppProj, GenericUiExtension()) as List<*>
            expect(dirs.any { (it as File).invariantSeparatorsPath.endsWith("src/main/kotlin") }).toBe(true)

            // Desktop-only schema wiring (no common schema)
            val desktopSchemaProj = ProjectBuilder.builder().withProjectDir(File(root, "dschema").apply { mkdirs() }).withName("dschema").build()
            desktopSchemaProj.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
            val dKmp = desktopSchemaProj.extensions.getByType(KotlinMultiplatformExtension::class.java)
            dKmp.sourceSets.create("desktopCommon")
            val dExt = desktopSchemaProj.extensions.create("genericui", GenericUiExtension::class.java)
            dExt.backends { windows() }
            dExt.extensions {
                webView { enableMedia = true }
            }
            val wireSchema = GenericUiGradlePlugin::class.java.getDeclaredMethod(
                "wireGeneratedSchemaKotlinSources",
                Project::class.java,
                GenericUiExtension::class.java,
                String::class.java
            ).apply { isAccessible = true }
            wireSchema.invoke(plugin, desktopSchemaProj, dExt, "generateGenericUiSchemaSources")
            expect(dKmp.sourceSets.getByName("desktopCommon").kotlin.srcDirs.any { it.invariantSeparatorsPath.endsWith("generated/genericui/schema/commonMain/kotlin") }).toBe(true)
        } finally {
            root.deleteRecursively()
        }
    }
}
