package com.nexustools.genericui.plugin

import com.nexustools.knode.gradle.KNodeExtension
import com.nexustools.knode.gradle.KNodeExternalExecutableLinkTask
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.testfixtures.ProjectBuilder
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import java.io.File
import java.nio.file.Files
import java.util.Properties
import java.util.concurrent.TimeUnit
import java.util.jar.JarFile
import javax.tools.ToolProvider

private fun compileMinimalJvmClass(
    classOutputRoot: File,
    packageName: String,
    simpleClassName: String,
    javaBody: String
) {
    val compiler = ToolProvider.getSystemJavaCompiler()
        ?: error("JDK system Java compiler unavailable in test runtime")
    val tmpSrcDir = Files.createTempDirectory("daemongui-javac-src-").toFile()
    try {
        val pkgDir = if (packageName.isBlank()) tmpSrcDir else File(tmpSrcDir, packageName.replace('.', '/')).apply { mkdirs() }
        val javaFile = File(pkgDir, "$simpleClassName.java")
        javaFile.writeText(
            buildString {
                if (packageName.isNotBlank()) {
                    appendLine("package $packageName;")
                }
                appendLine(javaBody)
            }
        )
        classOutputRoot.mkdirs()
        val rc = compiler.run(
            null,
            null,
            null,
            "-source", "11",
            "-target", "11",
            "-d", classOutputRoot.absolutePath,
            javaFile.absolutePath
        )
        require(rc == 0) { "javac failed with exit code $rc for $packageName.$simpleClassName" }
    } finally {
        tmpSrcDir.deleteRecursively()
    }
}

@JestSuite
val daemonCoBundlingDeepSuite: JestSuiteNode = jestSuite("DaemonCoBundlingDeepTest") {

    it("GenericUiDaemonCoBundler stages Windows and macOS .app layouts with assets and rpath without sibling libs", timeoutMs = 30_000L) {
        val tmpDir = Files.createTempDirectory("daemongui-stage-layouts-").toFile()
        try {
            val assetsSrc = File(tmpDir, "daemon-proj/assets/milkdrop").apply {
                mkdirs()
                File(this, "preset.milk").writeText("preset=1")
            }

            // 1. Windows dist layout
            val winOutDir = File(tmpDir, "out-win")
            val winDistDir = File(tmpDir, "dist-win").apply {
                mkdirs()
                File(this, "knode.dll").writeText("dll")
            }
            val winDaemonExe = File(tmpDir, "linked/win/caster-daemon.exe").apply {
                parentFile.mkdirs()
                writeText("pe-daemon")
            }
            val winSharedDir = File(tmpDir, "linked/win").apply {
                File(this, "knode-ext-daemon.dll").writeText("should-not-copy")
            }
            expect(winSharedDir.isDirectory).toBe(true)

            GenericUiDaemonCoBundler.stageBundle(
                outDir = winOutDir,
                execName = "caster-daemon",
                resolvedDaemonId = "caster-daemon",
                resolvedDisplayName = "Caster Daemon",
                resolvedEndpoint = "caster-ipc",
                shouldCoBundle = true,
                autostart = false,
                remoteEnabled = false,
                cursesEnabled = true,
                tray = "",
                sourceProject = ":server:daemon",
                linkedDaemonExecutable = winDaemonExe,
                desktopDistDirectories = setOf(winDistDir),
                daemonAssets = listOf(assetsSrc to "assets/milkdrop"),
                isWindowsTarget = true,
                isMacTarget = false
            )

            expect(File(winOutDir, "bin").exists()).toBe(false)
            expect(File(winDistDir, "caster-daemon.exe").isFile).toBe(true)
            expect(File(winDistDir, "knode-ext-daemon.dll").exists()).toBe(false)
            expect(File(winDistDir, "assets/milkdrop/preset.milk").isFile).toBe(true)
            val winProps = Properties().apply {
                File(winDistDir, "daemongui-bundle.properties").inputStream().use { load(it) }
            }
            expect(winProps.getProperty("daemon.launchKind")).toBe("native")
            expect(winProps.getProperty("daemon.executableRelativePath")).toBe("caster-daemon.exe")

            // 2. macOS .app layout (Contents/MacOS + Contents/Resources + rpath)
            val macOutDir = File(tmpDir, "out-mac")
            val macDistDir = File(tmpDir, "dist-mac").apply { mkdirs() }
            val appBundle = File(macDistDir, "Caster.app").apply {
                File(this, "Contents/MacOS").mkdirs()
                File(this, "Contents/Frameworks").mkdirs()
                File(this, "Contents/Resources").mkdirs()
                File(this, "Contents/Frameworks/libknode.dylib").writeText("dylib")
            }
            val macDaemonExe = File(tmpDir, "linked/mac/caster-daemon.kexe").apply {
                parentFile.mkdirs()
                // Minimal Mach-O 64-bit magic header (0xFEEDFACF LE)
                writeBytes(byteArrayOf(0xCF.toByte(), 0xFA.toByte(), 0xED.toByte(), 0xFE.toByte(), 0, 0, 0, 0))
            }

            val rpathInvocations = mutableListOf<List<String>>()
            val prevRpathRunner = GenericUiDaemonCoBundler.rpathCommandRunnerForTesting
            val prevSignRunner = GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting
            GenericUiDaemonCoBundler.rpathCommandRunnerForTesting = { cmd ->
                rpathInvocations += cmd
                if (cmd.firstOrNull() == "otool") 0 to "" else 0 to ""
            }
            GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = { _ -> 0 to "" }
            try {
                GenericUiDaemonCoBundler.stageBundle(
                    outDir = macOutDir,
                    execName = "caster-daemon",
                    resolvedDaemonId = "caster-daemon",
                    resolvedDisplayName = "Caster Daemon",
                    resolvedEndpoint = "caster-ipc",
                    shouldCoBundle = true,
                    autostart = true,
                    remoteEnabled = false,
                    cursesEnabled = true,
                    tray = "",
                    sourceProject = ":server:daemon",
                    linkedDaemonExecutable = macDaemonExe,
                    desktopDistDirectories = setOf(macDistDir),
                    daemonAssets = listOf(assetsSrc to "assets/milkdrop"),
                    isWindowsTarget = false,
                    isMacTarget = true
                )
            } finally {
                GenericUiDaemonCoBundler.rpathCommandRunnerForTesting = prevRpathRunner
                GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = prevSignRunner
            }

            expect(File(appBundle, "Contents/MacOS/caster-daemon").isFile).toBe(true)
            expect(File(appBundle, "Contents/Helpers/caster-daemon").exists()).toBe(false)
            expect(File(appBundle, "Contents/Resources/daemongui-bundle.properties").isFile).toBe(true)
            expect(File(appBundle, "Contents/Resources/daemongui-autostart.json").isFile).toBe(true)
            expect(File(appBundle, "Contents/Resources/assets/milkdrop/preset.milk").isFile).toBe(true)
            expect(rpathInvocations.any { it.contains("install_name_tool") && it.contains("@executable_path/../Frameworks") }).toBe(true)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    it("GenericUiVerifyDaemonCoBundleTask detects missing binaries, missing required libs, duplicates, and .kexe/.dll.a files", timeoutMs = 30_000L) {
        val tmpDir = Files.createTempDirectory("daemongui-verify-").toFile()
        try {
            val winDist = File(tmpDir, "win-dist").apply {
                mkdirs()
                File(this, "my-daemon.exe").writeText("exe")
                File(this, "daemongui-bundle.properties").writeText("daemon.launchKind=native\n")
                File(this, "knode.dll").writeText("dll")
                File(this, "knode-ext-daemon.dll").writeText("dll")
            }
            val proj = ProjectBuilder.builder().withProjectDir(tmpDir).build()
            val verifyTask = proj.tasks.register("verifyWin", GenericUiVerifyDaemonCoBundleTask::class.java) {
                distDirectory.set(winDist)
                daemonExecutableName.set("my-daemon")
                requiredSharedLibraries.set(setOf("knode.dll", "knode-ext-daemon.dll"))
                windowsTarget.set(true)
                macOsTarget.set(false)
            }.get()
            verifyTask.verifyCoBundle()

            // Duplicate shared library fails
            val dupDir = File(winDist, "nested").apply { mkdirs() }
            val dupDll = File(dupDir, "knode.dll").apply { writeText("dup") }
            expect { verifyTask.verifyCoBundle() }.toThrow(GradleException::class)
            dupDll.delete()
            dupDir.delete()

            // Forbidden .dll.a or .kexe fails
            val implib = File(winDist, "knode.dll.a").apply { writeText("imp") }
            expect { verifyTask.verifyCoBundle() }.toThrow(GradleException::class)
            implib.delete()

            // Missing required shared library fails
            File(winDist, "knode-ext-daemon.dll").delete()
            expect { verifyTask.verifyCoBundle() }.toThrow(GradleException::class)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    it("wires cross-project native union klibs, KNodeExternalExecutableLinkTask, and target parity checks without requiring JVM", timeoutMs = 60_000L) {
        val tmpDir = Files.createTempDirectory("daemongui-native-wiring-").toFile()
        try {
            val root = ProjectBuilder.builder().withName("root").withProjectDir(tmpDir).build()
            val daemonProj = ProjectBuilder.builder().withName("daemon").withParent(root)
                .withProjectDir(File(tmpDir, "daemon").apply { mkdirs() }).build()
            val guiDir = File(tmpDir, "gui").apply {
                mkdirs()
                File(this, "src/commonMain/kotlin/App.kt").apply {
                    parentFile.mkdirs()
                    writeText(
                        """
                        package example.gui
                        import com.nexustools.genericui.app.MainAppFragment
                        @MainAppFragment
                        class MainScreen
                        """.trimIndent()
                    )
                }
            }
            val guiProj = ProjectBuilder.builder().withName("gui").withParent(root)
                .withProjectDir(guiDir).build()

            daemonProj.plugins.apply("org.jetbrains.kotlin.multiplatform")
            val daemonKmp = daemonProj.extensions.getByType(KotlinMultiplatformExtension::class.java)
            daemonKmp.mingwX64 {
                binaries.executable { baseName = "my-daemon" }
            }
            @Suppress("DEPRECATION")
            (daemonProj as ProjectInternal).evaluate()

            guiProj.plugins.apply("org.jetbrains.kotlin.multiplatform")
            guiProj.plugins.apply("com.nexustools.genericui")
            val guiExt = guiProj.extensions.getByType(GenericUiExtension::class.java)
            guiExt.backends {
                windows()
                windowsX64 = true
            }
            guiExt.extensions {
                daemonGui {
                    daemonBinaryProject = ":daemon"
                    daemonExecutableName = "my-daemon"
                    coBundleDaemon = true
                }
            }
            @Suppress("DEPRECATION")
            (guiProj as ProjectInternal).evaluate()

            val coLinkDebug = guiProj.tasks.findByName("linkCoBundledDaemonDebugExecutableMingwX64")
                as? KNodeExternalExecutableLinkTask
            expect(coLinkDebug).toBeNotNull()
            expect(coLinkDebug!!.sourceLinkTaskPath.get()).toBe(":daemon:linkDebugExecutableMingwX64")
            expect(coLinkDebug.stageSharedLibraries.get()).toBe(false)
            expect(coLinkDebug.outputExecutable.get().asFile.name).toBe("my-daemon.exe")

            val devWin = guiProj.tasks.getByName("developmentWindowsX64")
            val devWinDeps = devWin.taskDependencies.getDependencies(devWin).map { it.name }
            expect(devWinDeps).toContain("linkCoBundledDaemonDebugExecutableMingwX64")
            expect(guiProj.tasks.findByName("verifyGenericUiDaemonCoBundleMingwX64Debug")).toBeNotNull()

            // Target parity check: GUI adds macosArm64 that daemon lacks -> fails with GradleException
            val guiMissingDir = File(tmpDir, "guiMissing").apply {
                mkdirs()
                File(this, "src/commonMain/kotlin/App.kt").apply {
                    parentFile.mkdirs()
                    writeText(
                        """
                        package example.missing
                        import com.nexustools.genericui.app.MainAppFragment
                        @MainAppFragment
                        class MainScreen
                        """.trimIndent()
                    )
                }
            }
            val guiMissingProj = ProjectBuilder.builder().withName("guiMissing").withParent(root)
                .withProjectDir(guiMissingDir).build()
            guiMissingProj.plugins.apply("org.jetbrains.kotlin.multiplatform")
            guiMissingProj.plugins.apply("com.nexustools.genericui")
            val missingExt = guiMissingProj.extensions.getByType(GenericUiExtension::class.java)
            missingExt.backends {
                windows()
                macos()
            }
            missingExt.extensions {
                daemonGui {
                    daemonBinaryProject = ":daemon"
                    daemonExecutableName = "my-daemon"
                    coBundleDaemon = true
                }
            }
            var threwMissingTarget = false
            try {
                @Suppress("DEPRECATION")
                (guiMissingProj as ProjectInternal).evaluate()
            } catch (e: Throwable) {
                if (e.message?.contains("macos_arm64") == true || e.cause?.message?.contains("macos_arm64") == true) {
                    threwMissingTarget = true
                }
            }
            expect(threwMissingTarget).toBe(true)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    it("packages Swing GUI + JVM daemon into a single deduplicated fat JAR with bundle resource and executes daemon main", timeoutMs = 60_000L) {
        val tmpDir = Files.createTempDirectory("daemongui-swing-jar-").toFile()
        try {
            val root = ProjectBuilder.builder().withName("root").withProjectDir(tmpDir).build()
            val daemonProj = ProjectBuilder.builder().withName("daemon").withParent(root)
                .withProjectDir(File(tmpDir, "daemon").apply { mkdirs() }).build()
            val guiDir = File(tmpDir, "gui").apply {
                mkdirs()
                File(this, "src/commonMain/kotlin/App.kt").apply {
                    parentFile.mkdirs()
                    writeText(
                        """
                        package example.gui
                        import com.nexustools.genericui.app.MainAppFragment
                        @MainAppFragment
                        class MainScreen
                        """.trimIndent()
                    )
                }
            }
            val guiProj = ProjectBuilder.builder().withName("gui").withParent(root)
                .withProjectDir(guiDir).build()

            daemonProj.plugins.apply("org.jetbrains.kotlin.multiplatform")
            val daemonKmp = daemonProj.extensions.getByType(KotlinMultiplatformExtension::class.java)
            daemonKmp.jvm()
            val knodeExt = daemonProj.extensions.create("knode", KNodeExtension::class.java)
            knodeExt.app.entryPoint = "com.example.daemon.main"

            // Write compiled JVM classes for GUI + Daemon + minimal GenericUI Swing marker classes
            val guiClassRoot = File(guiProj.layout.buildDirectory.asFile.get(), "classes/kotlin/jvm/main")
            val requiredStubClasses = listOf(
                Triple("com.example.gui", "GuiMainKt", true),
                Triple("com.nexustools.genericui.swing", "SwingLauncher", false),
                Triple("com.nexustools.genericui.swing", "SwingNativeFactory", false),
                Triple("com.nexustools.genericui.swing", "SwingApplicationImpl", false),
                Triple("com.nexustools.genericui.swing", "SwingWindowImpl", false),
                Triple("com.nexustools.genericui.core", "GenericUI", false),
                Triple("com.nexustools.genericui.component.fragment", "Fragment", false),
                Triple("kotlin", "Unit", false)
            )
            for ((pkg, cls, hasMain) in requiredStubClasses) {
                val body = if (hasMain) {
                    "public class $cls { public static void main(String[] args) {} }"
                } else {
                    "public class $cls {}"
                }
                compileMinimalJvmClass(guiClassRoot, pkg, cls, body)
            }

            val markerFile = File(tmpDir, "daemon-executed.txt")
            val escapedMarker = markerFile.absolutePath.replace("\\", "\\\\")
            val daemonClassRoot = File(daemonProj.layout.buildDirectory.asFile.get(), "classes/kotlin/jvm/main")
            compileMinimalJvmClass(
                classOutputRoot = daemonClassRoot,
                packageName = "com.example.daemon",
                simpleClassName = "MainKt",
                javaBody = """
                    public class MainKt {
                        public static void main(String[] args) throws Exception {
                            try (java.io.FileWriter fw = new java.io.FileWriter("$escapedMarker")) {
                                fw.write("jvm-daemon-ok");
                            }
                        }
                    }
                """.trimIndent()
            )
            File(daemonProj.projectDir, "assets/milkdrop/p.milk").apply {
                parentFile.mkdirs()
                writeText("milk=1")
            }

            @Suppress("DEPRECATION")
            (daemonProj as ProjectInternal).evaluate()

            guiProj.plugins.apply("org.jetbrains.kotlin.multiplatform")
            guiProj.plugins.apply("com.nexustools.genericui")
            val guiExt = guiProj.extensions.getByType(GenericUiExtension::class.java)
            guiExt.application {
                baseName = "swing-demo"
                mainClass = "com.example.gui.GuiMainKt"
            }
            guiExt.backends {
                swing()
            }
            guiExt.extensions {
                daemonGui {
                    daemonBinaryProject = ":daemon"
                    daemonExecutableName = "demo-daemon"
                    daemonId = "demo-daemon"
                    daemonAssets("assets/milkdrop", "assets/milkdrop")
                    coBundleDaemon = true
                }
            }
            @Suppress("DEPRECATION")
            (guiProj as ProjectInternal).evaluate()

            val swingJarTask = guiProj.tasks.getByName("packageGenericUiSwingDevelopmentJar") as GenericUiPackageSwingJarTask
            expect(swingJarTask.daemonJvmMainClass.get()).toBe("com.example.daemon.MainKt")

            swingJarTask.packageSwingJar()

            val distDir = File(guiProj.layout.buildDirectory.asFile.get(), "dist/swing/development")
            val fatJar = File(distDir, "swing-demo-development.jar")
            expect(fatJar.isFile).toBe(true)
            expect(distDir.listFiles()?.toList()).toEqual(listOf(fatJar))

            val daemonEntryCount = JarFile(fatJar).use { jf ->
                var count = 0
                val entries = jf.entries()
                while (entries.hasMoreElements()) {
                    if (entries.nextElement().name == "com/example/daemon/MainKt.class") {
                        count++
                    }
                }
                count
            }
            expect(daemonEntryCount).toEqual(1)

            val bundleProps = JarFile(fatJar).use { jf ->
                val entry = jf.getJarEntry("META-INF/genericui/daemongui/daemongui-bundle.properties")
                expect(entry).toBeNotNull()
                Properties().apply { jf.getInputStream(entry).use { load(it) } }
            }
            expect(bundleProps.getProperty("daemon.launchKind")).toBe("jvm")
            expect(bundleProps.getProperty("daemon.jvmMainClass")).toBe("com.example.daemon.MainKt")

            val assetInJar = JarFile(fatJar).use { jf ->
                jf.getJarEntry("assets/milkdrop/p.milk") != null
            }
            expect(assetInJar).toBe(true)

            // Execute the co-bundled daemon main class directly from the packaged single fat JAR
            val javaExe = File(
                System.getProperty("java.home"),
                if (System.getProperty("os.name").lowercase().contains("win")) "bin/java.exe" else "bin/java"
            ).absolutePath
            val proc = ProcessBuilder(javaExe, "-Djava.awt.headless=true", "-cp", fatJar.absolutePath, "com.example.daemon.MainKt")
                .redirectErrorStream(true)
                .start()
            val exited = proc.waitFor(15, TimeUnit.SECONDS)
            expect(exited).toBe(true)
            expect(proc.exitValue()).toEqual(0)
            expect(markerFile.isFile).toBe(true)
            expect(markerFile.readText()).toBe("jvm-daemon-ok")

            // Verify missing JVM target on daemon fails Swing GUI configuration
            val nativeOnlyDaemon = ProjectBuilder.builder().withName("nativeOnlyDaemon").withParent(root)
                .withProjectDir(File(tmpDir, "nativeOnlyDaemon").apply { mkdirs() }).build()
            nativeOnlyDaemon.plugins.apply("org.jetbrains.kotlin.multiplatform")
            nativeOnlyDaemon.extensions.getByType(KotlinMultiplatformExtension::class.java).mingwX64()
            @Suppress("DEPRECATION")
            (nativeOnlyDaemon as ProjectInternal).evaluate()

            val swingFailingGui = ProjectBuilder.builder().withName("swingFailGui").withParent(root)
                .withProjectDir(File(tmpDir, "swingFailGui").apply { mkdirs() }).build()
            swingFailingGui.plugins.apply("org.jetbrains.kotlin.multiplatform")
            swingFailingGui.plugins.apply("com.nexustools.genericui")
            val failExt = swingFailingGui.extensions.getByType(GenericUiExtension::class.java)
            failExt.backends { swing() }
            failExt.extensions {
                daemonGui {
                    daemonBinaryProject = ":nativeOnlyDaemon"
                    coBundleDaemon = true
                }
            }
            var threwMissingJvm = false
            try {
                @Suppress("DEPRECATION")
                (swingFailingGui as ProjectInternal).evaluate()
            } catch (e: Throwable) {
                val msg = e.message.orEmpty() + "|" + e.cause?.message.orEmpty()
                if (msg.contains("must declare a JVM target")) {
                    threwMissingJvm = true
                }
            }
            expect(threwMissingJvm).toBe(true)
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}
