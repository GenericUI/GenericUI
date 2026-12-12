package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.Action
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.jar.Attributes
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream
import java.util.jar.Manifest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private fun writeKlibArchive(
    dir: File,
    fileName: String,
    manifestBody: String
): File {
    val klib = File(dir, fileName)
    klib.parentFile?.mkdirs()
    ZipOutputStream(klib.outputStream()).use { zos ->
        zos.putNextEntry(ZipEntry("default/manifest"))
        zos.write(manifestBody.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }
    return klib
}

private fun writeFakeJar(jarFile: File, entries: Map<String, ByteArray>) {
    jarFile.parentFile?.mkdirs()
    JarOutputStream(FileOutputStream(jarFile)).use { jos ->
        for ((name, bytes) in entries) {
            jos.putNextEntry(JarEntry(name))
            jos.write(bytes)
            jos.closeEntry()
        }
    }
}

@JestSuite
val njsWebViewAndSwingJarDepthSuite: JestSuiteNode = jestSuite("NjsWebViewAndSwingJarDepthTest") {

    it("GenericUiNativeSharedLibraryCatalog covers jitdynamo, remote, curses, shell token parsing, klib zip manifests, and platform domination", timeoutMs = 30_000L) {
        expect(GenericUiNativeSharedLibraryCatalog.isWindowsKonanTarget("mingw_x64")).toBe(true)
        expect(GenericUiNativeSharedLibraryCatalog.isMacOsKonanTarget("macos_arm64")).toBe(true)
        expect(GenericUiNativeSharedLibraryCatalog.isLinuxKonanTarget("linux_x64")).toBe(true)
        expect(GenericUiNativeSharedLibraryCatalog.cacheStem("com.nexustools.jitdynamo:core")).toBe("com.nexustools.jitdynamo_core")

        // jitdynamo, njs, curses, -remote, -alien, -dsl classification
        for (target in listOf("macos_arm64", "linux_x64", "mingw_x64")) {
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.jitdynamo:core", target, "gtk")).toBe("jitdynamo")
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.njs:jvm", target, "gtk")).toBe("njs")
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:curses", target, "curses")).toBe("genericui-curses")
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui.extensions.graphics.svg:remote", target, "gtk")).toBe("genericui-ext-svg-remote")
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui.extensions.graphics.canvas2d:alien", target, "gtk")).toBe("genericui-ext-canvas2d-alien")
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui.extensions.media.text2speech:remote", target, "gtk")).toBe("genericui-ext-text2speech-remote")
        }
        expect(GenericUiNativeSharedLibraryCatalog.backendGroupId("linux_x64", "curses")).toBe("genericui-curses")
        var badTargetErr: IllegalArgumentException? = null
        try {
            GenericUiNativeSharedLibraryCatalog.backendGroupId("android_arm64", "android")
        } catch (ex: IllegalArgumentException) {
            badTargetErr = ex
        }
        expect(badTargetErr).toBeNotNull()

        // Shell token & whitespace token splitting
        expect(GenericUiNativeSharedLibraryCatalog.splitWhitespaceTokens("  a   b\tc ")).toEqual(listOf("a", "b", "c"))
        expect(GenericUiNativeSharedLibraryCatalog.splitWhitespaceTokens(null)).toEqual(emptyList<String>())
        expect(GenericUiNativeSharedLibraryCatalog.splitShellTokens("""-framework "Core Audio" '-lfoo bar' -L\ escaped\\""")).toEqual(
            listOf("-framework", "Core Audio", "-lfoo bar", "-L escaped\\")
        )
        expect(GenericUiNativeSharedLibraryCatalog.splitShellTokens("""-L escaped\\""")).toEqual(
            listOf("-L", "escaped\\")
        )
        expect(GenericUiNativeSharedLibraryCatalog.splitShellTokens("  ")).toEqual(emptyList<String>())

        // readManifest from .klib zip archive & invalid paths & planSharedLibraries with jitdynamo + njs + remote + platform domination
        val tempRoot = Files.createTempDirectory("genericui-njs-catalog-depth").toFile()
        try {
            expect(GenericUiNativeSharedLibraryCatalog.readManifest(File(tempRoot, "missing.klib"), "macos_arm64")).toBeNull()
            val txtFile = File(tempRoot, "notes.txt").apply { writeText("hello") }
            expect(GenericUiNativeSharedLibraryCatalog.readManifest(txtFile, "macos_arm64")).toBeNull()
            val emptyUniqueZip = writeKlibArchive(tempRoot, "no-unique.klib", "depends=stdlib\n")
            expect(GenericUiNativeSharedLibraryCatalog.readManifest(emptyUniqueZip, "macos_arm64")).toBeNull()

            val platformDir = File(tempRoot, "platform/macos_arm64").apply { mkdirs() }
            File(platformDir, "org.jetbrains.kotlin.native.platform.CoreAudio/default").apply {
                mkdirs()
                File(this, "manifest").writeText("unique_name=org.jetbrains.kotlin.native.platform.CoreAudio\ndepends=stdlib\n")
            }

            val stdlib = writeKlibArchive(tempRoot, "stdlib.klib", "unique_name=stdlib\nnative_targets=macos_arm64\n")
            val knodeCommon = writeKlibArchive(tempRoot, "knode-common.klib", "unique_name=com.nexustools.knode\\:common\ndepends=stdlib\n")
            val genericCommon = writeKlibArchive(tempRoot, "genericui-common.klib", "unique_name=com.nexustools.genericui\\:common\ndepends=stdlib com.nexustools.knode:common\n")
            val genericDesktop = writeKlibArchive(tempRoot, "genericui-desktop.klib", "unique_name=com.nexustools.genericui\\:desktop\ndepends=stdlib com.nexustools.genericui:common\n")
            val jitdynamo = writeKlibArchive(
                tempRoot,
                "jitdynamo.klib",
                """
                unique_name=com.nexustools.jitdynamo\:core
                depends=stdlib
                interop=true
                linkerOpts=-lm "-Wl,-rpath,@loader_path"
                linkerOpts.macos_arm64=-framework SystemConfiguration
                """.trimIndent()
            )
            val njs = writeKlibArchive(
                tempRoot,
                "njs.klib",
                "unique_name=com.nexustools.njs\\:njs\ndepends=stdlib com.nexustools.jitdynamo:core\n"
            )
            val webview = writeKlibArchive(
                tempRoot,
                "webview.klib",
                "unique_name=com.nexustools.genericui.extensions.ui\\:webview\ndepends=stdlib com.nexustools.genericui:desktop com.nexustools.njs:njs org.jetbrains.kotlin.native.platform.CoreAudio\n"
            )
            val svg = writeKlibArchive(
                tempRoot,
                "svg.klib",
                "unique_name=com.nexustools.genericui.extensions.graphics\\:svg\ndepends=stdlib com.nexustools.genericui:common\n"
            )
            val svgRemote = writeKlibArchive(
                tempRoot,
                "svg-remote.klib",
                "unique_name=com.nexustools.genericui.extensions.graphics.svg\\:remote\ndepends=stdlib com.nexustools.genericui.extensions.graphics:svg\n"
            )
            val testsLib = writeKlibArchive(
                tempRoot,
                "tests.klib",
                "unique_name=com.nexustools.genericui\\:tests\ndepends=stdlib com.nexustools.genericui:common\n"
            )

            val jitInfo = GenericUiNativeSharedLibraryCatalog.readManifest(jitdynamo, "macos_arm64")!!
            expect(jitInfo.isInterop).toBe(true)
            expect(jitInfo.linkerOpts).toEqual(listOf("-lm", "-Wl,-rpath,@loader_path", "-framework", "SystemConfiguration"))

            val plan = GenericUiNativeSharedLibraryCatalog.planSharedLibraries(
                libraryFiles = listOf(testsLib, svgRemote, svg, webview, njs, jitdynamo, genericDesktop, genericCommon, knodeCommon, stdlib),
                konanTargetName = "macos_arm64",
                backendVariant = "macos",
                platformKlibsRootDir = platformDir
            )
            val groupIds = plan.groupsOrdered.map { it.groupId }
            expect(groupIds.count { it == "klib" }).toBe(1)
            expect(groupIds.indexOf("klib") < groupIds.indexOf("knode")).toBe(true)
            expect(groupIds.indexOf("knode") < groupIds.indexOf("genericui")).toBe(true)
            expect(groupIds.indexOf("klib") < groupIds.indexOf("jitdynamo")).toBe(true)
            expect(groupIds.indexOf("jitdynamo") < groupIds.indexOf("njs")).toBe(true)
            expect(groupIds.indexOf("njs") < groupIds.indexOf("genericui-ext-webview")).toBe(true)
            expect(groupIds.indexOf("genericui-ext-svg") < groupIds.indexOf("genericui-ext-svg-remote")).toBe(true)
            expect(plan.klibToGroupId["org.jetbrains.kotlin.native.platform.CoreAudio"]).toBe("genericui-ext-webview")
            expect(groupIds.last()).toBe("genericui-tests")
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("GenericUiSourceSetSpec, GenericUiExtension, and GenericUiExtensionsConfig cover DSL lambdas, variants, and NJS/WebView/Remote provider calls", timeoutMs = 30_000L) {
        val ss = GenericUiSourceSetSpec("desktopCommon")
        ss.implementation("com.example:impl:1.0")
        ss.api("com.example:api:1.0")
        ss.compileOnly("com.example:co:1.0")
        ss.runtimeOnly("com.example:ro:1.0")
        ss.dependencies(Action {
            implementation("com.example:nested:1.0")
        })
        ss.kotlinSrcDir("src/extra/kotlin")
        ss.resourcesSrcDir("src/extra/resources")
        expect(ss.implementationDependencies).toEqual(listOf("com.example:impl:1.0", "com.example:nested:1.0"))
        expect(ss.apiDependencies).toEqual(listOf("com.example:api:1.0"))
        expect(ss.compileOnlyDependencies).toEqual(listOf("com.example:co:1.0"))
        expect(ss.runtimeOnlyDependencies).toEqual(listOf("com.example:ro:1.0"))
        expect(ss.kotlinSrcDirs).toEqual(listOf("src/extra/kotlin"))
        expect(ss.resourcesSrcDirs).toEqual(listOf("src/extra/resources"))

        // GenericUiExtension
        val ext = GenericUiExtension()
        var configuredCount = 0
        ext.onConfiguredCallback = { configuredCount++ }
        ext.knodeVersion = "0.2.0"
        expect(ext.knodeVersion).toBe("0.2.0")
        ext.baseName = "demoapp"
        ext.mainClass = "com.example.MainKt"
        ext.consoleApplication = true
        ext.androidNamespace = "com.example.demo"
        ext.themeColor = "#112233"
        ext.styleSheet = "styles/app.scss"
        expect(ext.globalStyleSheet).toBe("styles/app.scss")
        ext.styleSheet("styles/override.scss")
        expect(ext.styleSheet).toBe("styles/override.scss")
        ext.allowInstallAsWebApp = true
        expect(ext.allowInstallAsWebApp).toBe(true)

        ext.registerDependencyBuildTask("buildDeps")
        ext.registerGeneratedKotlinSrcDir("commonMain", "build/gen/kt")
        ext.registerGeneratedResourcesSrcDir("swingMain", "build/gen/res")
        ext.registerExternalDependency("commonMain", "com.example:ext:1.0")
        ext.onTargetsConfigured(Runnable { })
        expect("buildDeps" in ext.dependencyBuildTasks).toBe(true)
        expect(ext.generatedKotlinDirs.size).toBe(1)
        expect(ext.generatedResourcesDirs.size).toBe(1)
        expect(ext.externalTargetsConfiguredCallbacks.size).toBe(1)

        ext.backends(Action { windows(true); swing(true) })
        ext.application(Action { baseName = "app2" })
        ext.desktop(Action { windowTitle = "Desk" })
        ext.icon("c.png")
        ext.windowsIcon("w.ico")
        ext.appleIcon("a.png")
        ext.macIcon("m.icns")
        ext.macosIcon("m2.icns")
        ext.iosIcon("i.png")
        ext.ipadosIcon("ip.png")
        ext.ipadIcon("ip2.png")
        ext.linuxIcon("l.png")
        ext.webIcon("w.svg")
        ext.themeColor("#abcdef")
        ext.webManifest(Action { allowInstallAsWebApp = true })
        ext.webBuild(shortName = "App2")
        ext.icons(windows = "w2.ico")
        ext.metadata(appName = "DemoApp")
        ext.window(title = "WinTitle")
        ext.windowsBuild(requireAdmin = true)
        ext.macBuild(minimumSystemVersion = "14.0")
        ext.linuxBuild(categories = "Development")
        ext.resource("k1", "v1")
        ext.bundleResource("assets")
        ext.sourceSets(Action { common { implementation("com.example:ss:1.0") } })
        ext.graphics(Action { })
        ext.styles(Action { })
        ext.resources(Action { })
        ext.knode(Action { })
        ext.modules(Action { })
        ext.testing(Action { })
        ext.jni(Action { })
        ext.cinterops(Action { })
        ext.nativeLibraries(Action { })
        ext.app(Action {
            id = "com.example.appid"
            name = "AppName"
            version = "2.1.0"
            buildVersion = "21"
            description = "Desc"
            vendor = "Vendor"
            copyright = "Copyright"
            packageName = "com.example.pkg"
        })
        ext.window(Action { })
        ext.theme(Action { color = "#654321" })
        ext.common(Action { })
        ext.systemCommon(Action { })
        ext.appleCommon(Action { })
        ext.apple(Action { })
        ext.jvmCommon(Action { })
        ext.desktopCommon(Action { })
        ext.nativeDesktopCommon(Action { })
        @Suppress("DEPRECATION")
        ext.desktopNativeCommon(Action { })
        ext.linuxCommon(Action { })
        ext.mobileCommon(Action { })
        ext.iosCommon(Action { })
        ext.windows(Action { })
        ext.macos(Action { })
        ext.mac(Action { })
        ext.gtk(Action { })
        ext.kde(Action { })
        ext.swing(Action { })
        ext.curses(Action { })
        ext.android(Action { })
        ext.ios(Action { })
        ext.ipados(Action { })
        ext.ipad(Action { })
        ext.web(Action { })
        ext.packaging(Action { })
        ext.packaging { }
        for (scope in GenericUiVariantScope.entries) {
            expect(ext.variantConfigFor(scope)).toBeNotNull()
        }
        expect(ext.resolveVariantConfig(GenericUiVariantScope.SWING)).toBeNotNull()
        ext.syncKNodeConfiguration(isConsumerApp = true)
        expect(configuredCount > 10).toBe(true)

        // GenericUiExtensionsConfig DSL lambdas, Actions, and providerInstallerCallsForBackend
        val cfg = GenericUiExtensionsConfig()
        cfg.custom("   ", enableDsl = true)
        cfg.custom(":extensions:custom:sensor", enableDsl = true)
        cfg.option("custom.key", "custom.val")
        cfg.useCodeEditor = true
        expect(cfg.useCodeEditor).toBe(true)
        cfg.gpuProcess(Action { })
        cfg.gpuProcess { }
        cfg.webView(Action { enableWebGL = true })
        cfg.webView {
            enableSvg = true
            enableMedia = true
            enableWebSockets = true
            enableNotifications = true
            enableGpuProcess = true
        }
        cfg.webViewDevTools(Action { })
        cfg.webViewDevTools { }
        cfg.devtools(true)
        cfg.devtools(Action { })
        cfg.devtools { }
        cfg.box2d(Action { })
        cfg.box2d { }
        cfg.box3d(Action { })
        cfg.box3d { }
        cfg.serviceWorker(Action { })
        cfg.serviceWorker { }
        cfg.daemonGui(Action { })
        cfg.daemonGui { }
        cfg.engine2D(true)
        cfg.engine3D(true)
        cfg.enableAll()

        val backends = GenericUiBackendsConfig().apply { swing(true) }
        expect(cfg.isCommonSchemaEnabled()).toBe(true)
        expect(cfg.isDesktopSchemaEnabled(backends)).toBe(true)
        expect(cfg.isAnySchemaEnabled(backends)).toBe(true)

        for (scope in listOf(
            GenericUiVariantScope.WINDOWS,
            GenericUiVariantScope.MACOS,
            GenericUiVariantScope.GTK,
            GenericUiVariantScope.KDE,
            GenericUiVariantScope.SWING,
            GenericUiVariantScope.CURSES,
            GenericUiVariantScope.ANDROID,
            GenericUiVariantScope.IOS,
            GenericUiVariantScope.WEB,
            GenericUiVariantScope.DESKTOP_COMMON
        )) {
            val calls = cfg.providerInstallerCallsForBackend(scope, generatedPackageName = "com.demo.gen", baseName = "demo")
            expect(calls.isNotEmpty() || scope == GenericUiVariantScope.CURSES).toBe(true)
        }
        val swingWebViewCalls = cfg.providerInstallerCallsForBackend(
            backendScope = GenericUiVariantScope.SWING,
            extensionOverrides = mapOf("webView" to true, "gpuProcess" to false, "remote" to false)
        )
        expect("com.nexustools.genericui.ext.webview.swing.SwingWebViewExtensionProvider.install()" in swingWebViewCalls).toBe(true)
    }

    it("GenericUiPackageSwingJarTask packages classes, merges SPI services, strips signatures/module-info, bundles JNI, and verifies NJS/WebViewWorker", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("genericui-swing-jar-depth").toFile()
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempRoot).build()
            val buildDir = project.layout.buildDirectory.asFile.get()
            val outDir = File(buildDir, "dist/swing/development")

            // 1. Disabled early exit
            val disabledTask = project.tasks.register("swingJarDisabled", GenericUiPackageSwingJarTask::class.java) {
                swingEnabled.set(false)
                outputDirectory.set(outDir)
            }.get()
            disabledTask.packageSwingJar()
            expect(outDir.listFiles().orEmpty().isEmpty()).toBe(true)

            // 2. Populate app compiled classes + resources + staging filter checks + synthetic GenericUI/NJS modules + JNI
            val classesDir = File(buildDir, "classes/kotlin/jvm/main").apply { mkdirs() }
            val requiredFqcns = listOf(
                "com.example.demo.GeneratedSwingMain",
                "com.nexustools.genericui.swing.SwingLauncher",
                "com.nexustools.genericui.swing.SwingNativeFactory",
                "com.nexustools.genericui.swing.SwingApplicationImpl",
                "com.nexustools.genericui.swing.SwingWindowImpl",
                "com.nexustools.genericui.core.GenericUI",
                "com.nexustools.genericui.component.fragment.Fragment",
                "kotlin.Unit",
                "com.nexustools.njs.runtime.Global",
                "com.nexustools.njs.compiler.JavaTranspiler",
                "com.nexustools.genericui.ext.webview.desktop.process.WebViewWorkerMain"
            )
            for (fqcn in requiredFqcns) {
                val f = File(classesDir, "${fqcn.replace('.', '/')}.class")
                f.parentFile.mkdirs()
                f.writeBytes(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
            }
            // Excluded metadata files
            File(classesDir, "module-info.class").writeBytes(byteArrayOf(1, 2, 3))
            File(classesDir, "META-INF/versions/9/Extra.class").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(1)) }

            val webStagingDir = File(buildDir, "generated/genericui/resources/backends/web").apply { mkdirs() }
            File(webStagingDir, "assets/skipped.txt").apply { parentFile.mkdirs(); writeText("skip") }
            File(webStagingDir, "genericui-resources.json").writeText("{}")
            File(webStagingDir, "genericui-resource-vars.css").writeText(":root{}")
            File(webStagingDir, "kept.txt").writeText("kept")

            // Composite GenericUI & NJS sibling dirs for resolveModuleJvmClassesJars / resolveNjsJvmClassesJars
            val fakeRoot = File(tempRoot, "composite").apply { mkdirs() }
            val fakeGenericUi = File(fakeRoot, "GenericUI").apply { mkdirs() }
            File(fakeGenericUi, "desktop/build.gradle.kts").apply { parentFile.mkdirs(); writeText("") }
            File(fakeGenericUi, "common/build/classes/kotlin/jvm/main/com/nexustools/genericui/DummyMod.class").apply {
                parentFile.mkdirs(); writeBytes(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
            }
            val fakeNjs = File(fakeGenericUi, "lib/NJS").apply { mkdirs() }
            File(fakeNjs, "common/build.gradle.kts").apply { parentFile.mkdirs(); writeText("") }
            File(fakeNjs, "jvm/build.gradle.kts").apply { parentFile.mkdirs(); writeText("") }
            File(fakeNjs, "common/build/classes/kotlin/jvm/main/com/nexustools/njs/DummyNjs.class").apply {
                parentFile.mkdirs(); writeBytes(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
            }

            // Native libs manifest & jniLibs dir
            val nativeLibWin = File(tempRoot, "native-src/windows-x86_64/demo.dll").apply {
                parentFile.mkdirs(); writeBytes(byteArrayOf(0x4D, 0x5A))
            }
            val nativeLibLinux = File(tempRoot, "jniLibs/linux-x86_64/libdemo.so").apply {
                parentFile.mkdirs(); writeBytes(byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()))
            }
            val nativeManifest = File(tempRoot, "host-bundle-manifest.txt").apply {
                writeText("windows-x86_64\t${nativeLibWin.absolutePath}\ttrue\n")
            }
            File(outDir, "stale-old.jar").apply { parentFile.mkdirs(); writeText("stale") }

            val task = project.tasks.register("swingJarFull", GenericUiPackageSwingJarTask::class.java) {
                swingEnabled.set(true)
                projectRootPath.set(fakeGenericUi.absolutePath)
                baseName.set("mybrowser")
                appName.set("My Browser")
                appVersion.set("2.0.0")
                gitHash.set("abc1234")
                generatedLauncherPackage.set("com.example.demo")
                buildVariant.set("development")
                enabledGenericUiModulePaths.set(listOf(":common", ":extensions:ui:webview"))
                includedBuildRootPaths.set(listOf(fakeGenericUi.absolutePath, fakeNjs.absolutePath))
                bundledNativeLibrariesManifest.set(nativeManifest)
                jniLibsDirectories.set(listOf(nativeLibLinux.parentFile.parentFile.absolutePath))
                includedBuildJvmDependencySpecs.set(
                    com.nexustools.genericui.plugin.spi.WebViewExtensionContributor
                        .includedBuildJvmDependencies.map { it.toJsonString() }
                )
                requiredSwingRuntimeClasses.set(
                    com.nexustools.genericui.plugin.spi.WebViewExtensionContributor.requiredSwingRuntimeClasses
                )
                outputDirectory.set(outDir)
            }.get()

            task.packageSwingJar()

            val expectedJar = File(outDir, "mybrowser-development.jar")
            expect(expectedJar.isFile).toBe(true)
            expect(File(outDir, "stale-old.jar").exists()).toBe(false)

            JarFile(expectedJar).use { jf ->
                val attrs = jf.manifest.mainAttributes
                expect(attrs.getValue(Attributes.Name.MAIN_CLASS)).toBe("com.example.demo.GeneratedSwingMain")
                expect(attrs.getValue(Attributes.Name.IMPLEMENTATION_TITLE)).toBe("My Browser")
                expect(attrs.getValue("Implementation-Build")).toBe("abc1234")
                expect(jf.getEntry("kept.txt")).toBeNotNull()
                expect(jf.getEntry("assets/skipped.txt")).toBeNull()
                expect(jf.getEntry("genericui-resources.json")).toBeNull()
                expect(jf.getEntry("module-info.class")).toBeNull()
                expect(jf.getEntry("META-INF/versions/9/Extra.class")).toBeNull()
                expect(jf.getEntry("META-INF/native/windows-x86_64/demo.dll")).toBeNotNull()
                expect(jf.getEntry("META-INF/native/linux-x86_64/libdemo.so")).toBeNotNull()
                expect(jf.getEntry("com/nexustools/genericui/DummyMod.class")).toBeNotNull()
                expect(jf.getEntry("com/nexustools/njs/DummyNjs.class")).toBeNotNull()
            }

            // 3. Direct buildFatSwingJar SPI service merging, signature stripping, and verifySwingFatJar failures
            val jarA = File(tempRoot, "a.jar")
            val jarB = File(tempRoot, "b.jar")
            writeFakeJar(
                jarA,
                mapOf(
                    "META-INF/MANIFEST.MF" to "Manifest-Version: 1.0\n".toByteArray(),
                    "META-INF/CERT.SF" to byteArrayOf(1),
                    "META-INF/CERT.RSA" to byteArrayOf(1),
                    "META-INF/SIG-TEST" to byteArrayOf(1),
                    "META-INF/services/com.example.Provider" to "# comment\ncom.example.ImplA\ncom.example.Shared\n".toByteArray(),
                    "com/example/App.class" to byteArrayOf(1, 2, 3, 4)
                )
            )
            writeFakeJar(
                jarB,
                mapOf(
                    "META-INF/services/com.example.Provider" to "com.example.Shared\ncom.example.ImplB\n".toByteArray(),
                    "com/example/App.class" to byteArrayOf(9, 9, 9, 9) // duplicate skipped
                )
            )
            val mergedJar = File(tempRoot, "merged.jar")
            task.buildFatSwingJar(
                inputJars = listOf(jarA, jarB),
                mainClass = "com.example.App",
                appTitle = "Merged",
                appVersion = "1.0",
                outputJarFile = mergedJar
            )
            JarFile(mergedJar).use { jf ->
                expect(jf.getEntry("META-INF/CERT.SF")).toBeNull()
                expect(jf.getEntry("META-INF/CERT.RSA")).toBeNull()
                expect(jf.getEntry("META-INF/SIG-TEST")).toBeNull()
                val svcText = jf.getInputStream(jf.getEntry("META-INF/services/com.example.Provider")).bufferedReader().readText()
                expect(svcText.lines().filter { it.isNotBlank() }).toEqual(
                    listOf("com.example.ImplA", "com.example.Shared", "com.example.ImplB")
                )
            }

            var verifyErr: GradleException? = null
            try {
                task.verifySwingFatJar(
                    mergedJar,
                    expectedMainClass = "com.example.App",
                    requireGenericUiRuntimeClasses = true,
                    requiredCustomClasses = com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
                        .collectRequiredSwingRuntimeClasses(setOf(":extensions:ui:webview"))
                )
            } catch (ex: GradleException) {
                verifyErr = ex
            }
            expect(verifyErr).toBeNotNull()
            expect(verifyErr!!.message.orEmpty().contains("WebViewWorkerMain")).toBe(true)

            var wrongMainErr: GradleException? = null
            try {
                task.verifySwingFatJar(mergedJar, expectedMainClass = "com.example.WrongMain")
            } catch (ex: GradleException) {
                wrongMainErr = ex
            }
            expect(wrongMainErr).toBeNotNull()
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
