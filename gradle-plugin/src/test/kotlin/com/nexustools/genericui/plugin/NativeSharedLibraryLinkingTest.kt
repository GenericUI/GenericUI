package com.nexustools.genericui.plugin

import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.jetbrains.kotlin.gradle.tasks.KotlinNativeLink
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URLClassLoader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Paths
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private fun buildMinimalElf64SharedObject(symbolNames: List<String>): ByteArray {
    val dynstr = ByteArrayOutputStream().apply { write(0) }
    val symOffsets = symbolNames.map { name ->
        val off = dynstr.size()
        dynstr.write(name.toByteArray(Charsets.UTF_8))
        dynstr.write(0)
        off
    }
    val dynstrBytes = dynstr.toByteArray()

    val symEntrySize = 24
    val dynsymBytes = ByteArray((1 + symbolNames.size) * symEntrySize)
    val symBuf = ByteBuffer.wrap(dynsymBytes).order(ByteOrder.LITTLE_ENDIAN)
    for ((index, strOff) in symOffsets.withIndex()) {
        val base = (index + 1) * symEntrySize
        symBuf.putInt(base, strOff)
        dynsymBytes[base + 4] = 0x12 // STB_GLOBAL | STT_FUNC
        symBuf.putShort(base + 6, 1) // defined in section 1
    }

    val ehdrSize = 64
    val dynstrOffset = ehdrSize
    val dynsymOffset = dynstrOffset + dynstrBytes.size
    val shOff = dynsymOffset + dynsymBytes.size
    val shEntSize = 64
    val shNum = 3
    val totalSize = shOff + shNum * shEntSize

    val out = ByteArray(totalSize)
    out[0] = 0x7f.toByte()
    out[1] = 'E'.code.toByte()
    out[2] = 'L'.code.toByte()
    out[3] = 'F'.code.toByte()
    out[4] = 2 // ELFCLASS64
    out[5] = 1 // ELFDATA2LSB
    out[6] = 1 // EV_CURRENT

    val buf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
    buf.putShort(16, 3) // ET_DYN
    buf.putShort(18, 62) // EM_X86_64
    buf.putInt(20, 1) // EV_CURRENT
    buf.putLong(40, shOff.toLong())
    buf.putShort(52, ehdrSize.toShort())
    buf.putShort(58, shEntSize.toShort())
    buf.putShort(60, shNum.toShort())

    System.arraycopy(dynstrBytes, 0, out, dynstrOffset, dynstrBytes.size)
    System.arraycopy(dynsymBytes, 0, out, dynsymOffset, dynsymBytes.size)

    // Section 1: SHT_STRTAB (3)
    val sec1 = shOff + shEntSize
    buf.putInt(sec1 + 4, 3)
    buf.putLong(sec1 + 24, dynstrOffset.toLong())
    buf.putLong(sec1 + 32, dynstrBytes.size.toLong())

    // Section 2: SHT_DYNSYM (11)
    val sec2 = shOff + 2 * shEntSize
    buf.putInt(sec2 + 4, 11)
    buf.putLong(sec2 + 24, dynsymOffset.toLong())
    buf.putLong(sec2 + 32, dynsymBytes.size.toLong())
    buf.putInt(sec2 + 40, 1) // sh_link -> .dynstr
    buf.putLong(sec2 + 56, symEntrySize.toLong())

    return out
}
private fun writeFakeKlibDir(
    rootDir: File,
    folderName: String,
    escapedUniqueName: String,
    depends: List<String>
): File {
    val dir = File(rootDir, folderName)
    val manifest = File(dir, "default/manifest")
    manifest.parentFile.mkdirs()
    manifest.writeText(
        buildString {
            appendLine("unique_name=$escapedUniqueName")
            if (depends.isNotEmpty()) {
                appendLine("depends=${depends.joinToString(" ")}")
            }
            appendLine("native_targets=macos_arm64 linux_x64 linux_arm64 mingw_x64")
        },
        Charsets.UTF_8
    )
    val zipOut = File(rootDir, "$folderName.klib")
    ZipOutputStream(zipOut.outputStream()).use { zos ->
        zos.putNextEntry(ZipEntry("default/manifest"))
        zos.write(manifest.readBytes())
        zos.closeEntry()
    }
    return dir
}
private fun findInstalledKonanHome(): File? {
    val konanDir = File(System.getProperty("user.home"), ".konan")
    if (!konanDir.isDirectory) return null
    return konanDir.listFiles()
        ?.filter {
            it.isDirectory &&
                it.name.startsWith("kotlin-native-prebuilt-") &&
                File(it, "konan/lib/kotlin-native-compiler-embeddable.jar").isFile
        }
        ?.sortedByDescending { it.name }
        ?.firstOrNull()
}

@JestSuite
val nativeSharedLibraryLinkingSuite: JestSuiteNode = jestSuite("NativeSharedLibraryLinkingTest") {

    it("classifyKlibGroup and sharedLibraryFileName cover core backends dsl njs extensions tests and consumer modules") {

        expect(GenericUiNativeSharedLibraryCatalog.isNativeDesktopKonanTarget("macos_arm64")).toBe(true)
        expect(GenericUiNativeSharedLibraryCatalog.isNativeDesktopKonanTarget("linux_x64")).toBe(true)
        expect(GenericUiNativeSharedLibraryCatalog.isNativeDesktopKonanTarget("linux_arm64")).toBe(true)
        expect(GenericUiNativeSharedLibraryCatalog.isNativeDesktopKonanTarget("mingw_x64")).toBe(true)
        expect(GenericUiNativeSharedLibraryCatalog.isNativeDesktopKonanTarget("ios_arm64")).toBe(false)
        expect(GenericUiNativeSharedLibraryCatalog.isNativeDesktopKonanTarget("ios_simulator_arm64")).toBe(false)
        expect(GenericUiNativeSharedLibraryCatalog.isNativeDesktopKonanTarget("android_arm64")).toBe(false)

        // Core group
        for (knodeCoreName in listOf(
            "stdlib",
            "org.jetbrains.kotlinx:atomicfu",
            "org.jetbrains.kotlinx:atomicfu-cinterop-interop",
            "org.jetbrains.kotlinx:kotlinx-coroutines-core",
            "com.nexustools.knode:common",
            "com.nexustools.knode:system"
        )) {
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(knodeCoreName, "macos_arm64", "macos")).toEqual("knode")
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(knodeCoreName, "linux_arm64", "gtk")).toEqual("knode")
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(knodeCoreName, "mingw_x64", "windows")).toEqual("knode")
        }
        for (coreName in listOf(
            "com.nexustools.genericui:common",
            "com.nexustools.genericui:system"
        )) {
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(coreName, "macos_arm64", "macos")).toEqual("genericui")
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(coreName, "linux_arm64", "gtk")).toEqual("genericui")
            expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(coreName, "mingw_x64", "windows")).toEqual("genericui")
        }
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:apple", "macos_arm64", "macos")).toEqual("genericui")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:apple", "ios_arm64", "ios")).toBeNull()

        // Backends (strict GTK vs KDE separation on Linux; dual-backend Linux test uses genericui-linux)
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:desktop", "macos_arm64", "macos")).toEqual("genericui-macos")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:desktop", "mingw_x64", "windows")).toEqual("genericui-windows")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:desktop", "linux_x64", "gtk")).toEqual("genericui-gtk")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:desktop", "linux_arm64", "kde")).toEqual("genericui-kde")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:desktop", "linux_arm64", "linux")).toEqual("genericui-linux")

        // NJS + extensions + DSL submodules + tests
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.njs:njs", "macos_arm64", "macos")).toEqual("njs")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui.extensions.media:media", "linux_x64", "gtk")).toEqual("genericui-ext-media")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui.extensions.media:mediacontrols", "mingw_x64", "windows")).toEqual("genericui-ext-mediacontrols")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui.extensions.graphics:canvas2d", "linux_arm64", "kde")).toEqual("genericui-ext-canvas2d")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui.extensions.ui:dsl", "macos_arm64", "macos")).toEqual("genericui-ext-dsl")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui.extensions.game.engine2d:dsl", "linux_x64", "gtk")).toEqual("genericui-ext-engine2d-dsl")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.genericui:tests", "mingw_x64", "windows")).toEqual("genericui-tests")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.nexustools.knode.jest:core", "macos_arm64", "macos")).toEqual("knode-jest")

        // Platform klibs and consumer/third-party klibs stay uncached/null
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("org.jetbrains.kotlin.native.platform.AppKit", "macos_arm64", "macos")).toBeNull()
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup("com.example:episode-caster-receiver", "macos_arm64", "macos")).toBeNull()

        // File naming rules (no 'lib' prefix on Windows)
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("genericui", "macos_arm64")).toEqual("libgenericui.dylib")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("genericui-gtk", "linux_x64")).toEqual("libgenericui-gtk.so")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("genericui-kde", "linux_arm64")).toEqual("libgenericui-kde.so")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("genericui-linux", "linux_arm64")).toEqual("libgenericui-linux.so")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("genericui", "mingw_x64")).toEqual("genericui.dll")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("genericui-windows", "mingw_x64")).toEqual("genericui-windows.dll")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("genericui-ext-media", "mingw_x64")).toEqual("genericui-ext-media.dll")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("njs", "mingw_x64")).toEqual("njs.dll")
        expect(GenericUiNativeSharedLibraryCatalog.sharedLibraryFileName("genericui-tests", "mingw_x64")).toEqual("genericui-tests.dll")
        expect(GenericUiNativeSharedLibraryCatalog.cacheArtifactFileName("org.jetbrains.kotlinx:atomicfu", "mingw_x64")).toEqual("org.jetbrains.kotlinx_atomicfu-cache.dll")

    }


    it("readManifest unescapes properties and planSharedLibraries orders topologically with closed world check") {

        val tempDir = Files.createTempDirectory("genericui-klib-plan-test").toFile()
        try {
            val stdlib = writeFakeKlibDir(tempDir, "stdlib", "stdlib", emptyList())
            val atomicfu = writeFakeKlibDir(tempDir, "atomicfu", "org.jetbrains.kotlinx\\:atomicfu", listOf("stdlib"))
            val common = writeFakeKlibDir(tempDir, "common", "com.nexustools.genericui\\:common", listOf("stdlib", "org.jetbrains.kotlinx:atomicfu"))
            val desktop = writeFakeKlibDir(tempDir, "desktop", "com.nexustools.genericui\\:desktop", listOf("stdlib", "com.nexustools.genericui:common"))
            val media = writeFakeKlibDir(tempDir, "media", "com.nexustools.genericui.extensions.media\\:media", listOf("stdlib", "com.nexustools.genericui:common", "com.nexustools.genericui:desktop"))
            val consumer = writeFakeKlibDir(tempDir, "consumer", "com.example\\:app", listOf("stdlib", "com.nexustools.genericui.extensions.media:media"))

            val atomicInfo = GenericUiNativeSharedLibraryCatalog.readManifest(atomicfu, "linux_arm64")
            expect(atomicInfo).toBeNotNull(); if (atomicInfo == null) throw AssertionError("Expected atomicInfo to be non-null")
            expect(atomicInfo.uniqueName).toEqual("org.jetbrains.kotlinx:atomicfu")

            val plan = GenericUiNativeSharedLibraryCatalog.planSharedLibraries(
                libraryFiles = listOf(consumer, media, desktop, common, atomicfu, stdlib),
                konanTargetName = "linux_arm64",
                backendVariant = "kde"
            )
            expect(plan.groupsOrdered.map { it.groupId }).toEqual(listOf("knode", "genericui", "genericui-kde", "genericui-ext-media"))
            expect(plan.uncachedKlibs.map { it.uniqueName }).toEqual(listOf("com.example:app"))
            expect(plan.groupsOrdered.last().upstreamGroupIds).toEqual(listOf("knode", "genericui", "genericui-kde"))
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("planSharedLibraries discovers reachable platform klibs and assigns them to dominating groups") {

        val tempDir = Files.createTempDirectory("genericui-platform-klib-test").toFile()
        try {
            val platformDir = File(tempDir, "platform/macos_arm64")
            writeFakeKlibDir(platformDir, "org.jetbrains.kotlin.native.platform.posix", "org.jetbrains.kotlin.native.platform.posix", listOf("stdlib"))
            writeFakeKlibDir(platformDir, "org.jetbrains.kotlin.native.platform.AppKit", "org.jetbrains.kotlin.native.platform.AppKit", listOf("stdlib", "org.jetbrains.kotlin.native.platform.posix"))
            writeFakeKlibDir(platformDir, "org.jetbrains.kotlin.native.platform.UnusedFramework", "org.jetbrains.kotlin.native.platform.UnusedFramework", listOf("stdlib"))

            val stdlib = writeFakeKlibDir(tempDir, "stdlib", "stdlib", emptyList())
            val common = writeFakeKlibDir(tempDir, "common", "com.nexustools.genericui\\:common", listOf("stdlib", "org.jetbrains.kotlin.native.platform.posix"))
            val desktop = writeFakeKlibDir(tempDir, "desktop", "com.nexustools.genericui\\:desktop", listOf("stdlib", "com.nexustools.genericui:common", "org.jetbrains.kotlin.native.platform.AppKit"))
            val consumer = writeFakeKlibDir(tempDir, "consumer", "com.example\\:app", listOf("stdlib", "com.nexustools.genericui:desktop", "org.jetbrains.kotlin.native.platform.UnusedFramework"))

            val plan = GenericUiNativeSharedLibraryCatalog.planSharedLibraries(
                libraryFiles = listOf(consumer, desktop, common, stdlib),
                konanTargetName = "macos_arm64",
                backendVariant = "macos",
                platformKlibsRootDir = platformDir
            )
            expect(plan.klibToGroupId["org.jetbrains.kotlin.native.platform.posix"]).toEqual("knode")
            expect(plan.klibToGroupId["org.jetbrains.kotlin.native.platform.AppKit"]).toEqual("genericui-macos")
            expect(plan.klibToGroupId["org.jetbrains.kotlin.native.platform.UnusedFramework"]).toBeNull()

            val knodeNames = plan.groupsOrdered.first { it.groupId == "knode" }.klibs.map { it.uniqueName }
            expect(knodeNames).toEqual(listOf("stdlib", "org.jetbrains.kotlin.native.platform.posix"))

            val coreNames = plan.groupsOrdered.first { it.groupId == "genericui" }.klibs.map { it.uniqueName }
            expect(coreNames).toEqual(listOf("com.nexustools.genericui:common"))

            val macNames = plan.groupsOrdered.first { it.groupId == "genericui-macos" }.klibs.map { it.uniqueName }
            expect(macNames).toEqual(listOf("org.jetbrains.kotlin.native.platform.AppKit", "com.nexustools.genericui:desktop"))
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("konan compiler shim produces verifiable CachedLibraries and TopLevelPhasesKt bytecode") {

        val konanHome = findInstalledKonanHome() ?: return@it
        val tempDir = Files.createTempDirectory("genericui-shim-test").toFile()
        try {
            val shimJar = GenericUiKonanCompilerShim.ensureShimJar(konanHome, tempDir)
            expect(shimJar.isFile).toBe(true)
            ZipFile(shimJar).use { zip ->
                expect(zip.getEntry("org/jetbrains/kotlin/backend/konan/CachedLibraries.class")).toBeNotNull()
                expect(zip.getEntry("org/jetbrains/kotlin/backend/konan/CachedLibraries\$Companion.class")).toBeNotNull()
                expect(zip.getEntry("org/jetbrains/kotlin/backend/konan/driver/phases/TopLevelPhasesKt.class")).toBeNotNull()
                Unit
            }

            // Re-invocation reuses stamp cleanly.
            val mtimeBefore = shimJar.lastModified()
            val secondJar = GenericUiKonanCompilerShim.ensureShimJar(konanHome, tempDir)
            expect(secondJar.absolutePath).toEqual(shimJar.absolutePath)
            expect(secondJar.lastModified()).toEqual(mtimeBefore)

            val perFileShimJar = GenericUiKonanCompilerShim.ensurePerFileOptShimJar(konanHome, tempDir)
            expect(perFileShimJar.isFile).toBe(true)

            val embeddableJar = File(konanHome, "konan/lib/kotlin-native-compiler-embeddable.jar")
            URLClassLoader(
                arrayOf(perFileShimJar.toURI().toURL(), shimJar.toURI().toURL(), embeddableJar.toURI().toURL()),
                null
            ).use { loader ->
                val cachedCls = Class.forName("org.jetbrains.kotlin.backend.konan.CachedLibraries", true, loader)
                val companionCls = Class.forName("org.jetbrains.kotlin.backend.konan.CachedLibraries\$Companion", true, loader)
                val phasesCls = Class.forName("org.jetbrains.kotlin.backend.konan.driver.phases.TopLevelPhasesKt", false, loader)
                val propInlineCls = Class.forName(
                    "org.jetbrains.kotlin.backend.common.lower.optimizations.PropertyAccessorInlineLowering",
                    true,
                    loader
                )
                expect(cachedCls.declaredMethods.firstOrNull { it.name == "getHasDynamicCaches" }).toBeNotNull()
                val companionInstance = cachedCls.getField("Companion").get(null)
                val getCachedNameMethod = companionCls.getMethod("getCachedLibraryName", String::class.java)
                expect(getCachedNameMethod.invoke(companionInstance, "org.jetbrains.kotlinx:atomicfu-cinterop-interop")).toEqual("org.jetbrains.kotlinx_atomicfu-cinterop-interop-cache")
                expect(phasesCls).toBeNotNull(); if (phasesCls == null) throw AssertionError("Expected phasesCls to be non-null")
                expect(propInlineCls.declaredMethods.any { it.name == "isSafeToInline" }).toBe(true)
                Unit
            }
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("plugin wires native desktop shared libs tasks onto desktop KotlinNativeLink without affecting iOS frameworks") {

        val projectDir = Files.createTempDirectory("genericui-plugin-shared-wiring").toFile()
        try {
            val mainFile = File(projectDir, "src/commonMain/kotlin/sample/MainApp.kt")
            mainFile.parentFile.mkdirs()
            mainFile.writeText(
                """
                package sample
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment

                @MainAppFragment
                class MainApp : Fragment() {
                    override fun onCreate() {}
                }
                """.trimIndent(),
                Charsets.UTF_8
            )

            val project = ProjectBuilder.builder()
                .withName("sample-shared-app")
                .withProjectDir(projectDir)
                .build()
            project.pluginManager.apply("com.nexustools.genericui")
            val ext = project.extensions.getByType(GenericUiExtension::class.java)
            ext.application {
                baseName = "SampleSharedApp"
            }
            ext.backends {
                allNativeDesktop()
                ios()
            }
            (project as org.gradle.api.internal.project.ProjectInternal).evaluate()

            val macLink = project.tasks.getByName("linkDebugExecutableMacosArm64") as KotlinNativeLink
            val gtkLink = project.tasks.getByName("linkGtkDebugExecutableLinuxX64") as KotlinNativeLink
            val kdeLink = project.tasks.getByName("linkKdeDebugExecutableLinuxX64") as KotlinNativeLink
            val winLink = project.tasks.getByName("linkDebugExecutableMingwX64") as KotlinNativeLink
            val testLink = project.tasks.getByName("linkDebugTestMacosArm64") as KotlinNativeLink
            val iosFrameworkLink = project.tasks.getByName("linkDebugFrameworkIosArm64") as KotlinNativeLink

            val macSharedTask = project.tasks.getByName("buildGenericUiSharedLibsForLinkDebugExecutableMacosArm64") as GenericUiBuildNativeSharedLibsTask
            val gtkSharedTask = project.tasks.getByName("buildGenericUiSharedLibsForLinkGtkDebugExecutableLinuxX64") as GenericUiBuildNativeSharedLibsTask
            val kdeSharedTask = project.tasks.getByName("buildGenericUiSharedLibsForLinkKdeDebugExecutableLinuxX64") as GenericUiBuildNativeSharedLibsTask
            val winSharedTask = project.tasks.getByName("buildGenericUiSharedLibsForLinkDebugExecutableMingwX64") as GenericUiBuildNativeSharedLibsTask
            val testSharedTask = project.tasks.getByName("buildGenericUiSharedLibsForLinkDebugTestMacosArm64") as GenericUiBuildNativeSharedLibsTask
            val linuxTestSharedTask = project.tasks.getByName("buildGenericUiSharedLibsForLinkDebugTestLinuxX64") as GenericUiBuildNativeSharedLibsTask

            expect(macSharedTask.backendVariant.get()).toEqual("macos")
            expect(gtkSharedTask.backendVariant.get()).toEqual("gtk")
            expect(kdeSharedTask.backendVariant.get()).toEqual("kde")
            expect(winSharedTask.backendVariant.get()).toEqual("windows")
            expect(testSharedTask.backendVariant.get()).toEqual("macos")
            expect(linuxTestSharedTask.backendVariant.get()).toEqual("linux")

            expect(macSharedTask in macLink.taskDependencies.getDependencies(macLink)).toBe(true)
            expect(gtkSharedTask in gtkLink.taskDependencies.getDependencies(gtkLink)).toBe(true)
            expect(kdeSharedTask in kdeLink.taskDependencies.getDependencies(kdeLink)).toBe(true)
            expect(winSharedTask in winLink.taskDependencies.getDependencies(winLink)).toBe(true)
            expect(testSharedTask in testLink.taskDependencies.getDependencies(testLink)).toBe(true)

            // iOS framework stays integrated with the app package (no shared lib build task created).
            expect(project.tasks.findByName("buildGenericUiSharedLibsForLinkDebugFrameworkIosArm64")).toBeNull()
            expect(iosFrameworkLink.taskDependencies.getDependencies(iosFrameworkLink).none {
                it is GenericUiBuildNativeSharedLibsTask
            }).toBe(true)

            // Single-backend KDE-only project resolves Linux TEST variant to "kde".
            val kdeOnlyProject = ProjectBuilder.builder()
                .withName("sample-kde-only-app")
                .withProjectDir(projectDir)
                .build()
            kdeOnlyProject.pluginManager.apply("com.nexustools.genericui")
            val kdeOnlyExt = kdeOnlyProject.extensions.getByType(GenericUiExtension::class.java)
            kdeOnlyExt.application {
                baseName = "SampleKdeOnlyApp"
            }
            kdeOnlyExt.backends {
                kde()
            }
            (kdeOnlyProject as org.gradle.api.internal.project.ProjectInternal).evaluate()
            val kdeOnlyTestTask = kdeOnlyProject.tasks.getByName("buildGenericUiSharedLibsForLinkDebugTestLinuxX64") as GenericUiBuildNativeSharedLibsTask
            expect(kdeOnlyTestTask.backendVariant.get()).toEqual("kde")
        } finally {
            projectDir.deleteRecursively()
        }

    }


    it("linux shared library symbol isolation enforces strict gtk vs kde separation") {

        expect(GenericUiBuildNativeSharedLibsTask.linuxExcludedPackageForKlib("com.nexustools.genericui:desktop", "kde")).toEqual("com.nexustools.genericui.gtk")
        expect(GenericUiBuildNativeSharedLibsTask.linuxExcludedPackageForKlib("com.nexustools.genericui:desktop", "gtk")).toEqual("com.nexustools.genericui.kde")
        expect(GenericUiBuildNativeSharedLibsTask.linuxExcludedPackageForKlib("com.nexustools.genericui:tests", "kde")).toEqual("com.nexustools.genericui.tests.gtk")
        expect(GenericUiBuildNativeSharedLibsTask.linuxExcludedPackageForKlib("com.nexustools.genericui:tests", "gtk")).toEqual("com.nexustools.genericui.tests.kde")

        val tempDir = Files.createTempDirectory("genericui-linux-isolation-test").toFile()
        try {
            val cleanGtkSo = File(tempDir, "libgenericui-gtk.so").apply {
                writeBytes(
                    buildMinimalElf64SharedObject(
                        listOf("kfun:com.nexustools.genericui.gtk.GtkLauncher#launch(){}")
                    )
                )
            }
            GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation(
                groupId = "genericui-gtk",
                backendVariant = "gtk",
                isLinuxSingleBackendVariant = true,
                soFile = cleanGtkSo
            )

            val leakedKdeInGtkSo = File(tempDir, "libgenericui-gtk-leaked.so").apply {
                writeBytes(
                    buildMinimalElf64SharedObject(
                        listOf(
                            "kfun:com.nexustools.genericui.gtk.GtkLauncher#launch(){}",
                            "kfun:com.nexustools.genericui.kde.KdeLauncher#launch(){}"
                        )
                    )
                )
            }
            val gtkFail = (run { var caughtFailure1: GradleException? = null; try { GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation(
                    groupId = "genericui-gtk",
                    backendVariant = "gtk",
                    isLinuxSingleBackendVariant = true,
                    soFile = leakedKdeInGtkSo
                ) } catch (t: GradleException) { caughtFailure1 = t }; expect(caughtFailure1).toBeNotNull(); caughtFailure1!! })
            expect(gtkFail.message.orEmpty().contains("com.nexustools.genericui.kde")).toBe(true)

            val cleanKdeSo = File(tempDir, "libgenericui-kde.so").apply {
                writeBytes(
                    buildMinimalElf64SharedObject(
                        listOf("kfun:com.nexustools.genericui.kde.KdeLauncher#launch(){}")
                    )
                )
            }
            GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation(
                groupId = "genericui-kde",
                backendVariant = "kde",
                isLinuxSingleBackendVariant = true,
                soFile = cleanKdeSo
            )

            val leakedGtkInKdeSo = File(tempDir, "libgenericui-kde-leaked.so").apply {
                writeBytes(
                    buildMinimalElf64SharedObject(
                        listOf(
                            "kfun:com.nexustools.genericui.kde.KdeLauncher#launch(){}",
                            "kfun:com.nexustools.genericui.gtk.GtkLauncher#launch(){}"
                        )
                    )
                )
            }
            val kdeFail = (run { var caughtFailure2: GradleException? = null; try { GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation(
                    groupId = "genericui-kde",
                    backendVariant = "kde",
                    isLinuxSingleBackendVariant = true,
                    soFile = leakedGtkInKdeSo
                ) } catch (t: GradleException) { caughtFailure2 = t }; expect(caughtFailure2).toBeNotNull(); caughtFailure2!! })
            expect(kdeFail.message.orEmpty().contains("com.nexustools.genericui.gtk")).toBe(true)

            val cleanKdeTestsSo = File(tempDir, "libgenericui-tests-kde.so").apply {
                writeBytes(
                    buildMinimalElf64SharedObject(
                        listOf("kfun:com.nexustools.genericui.tests.kde.KdeJestElectricBootstrap#installIfEnabled(){}")
                    )
                )
            }
            GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation(
                groupId = GenericUiNativeSharedLibraryCatalog.TESTS_GROUP_ID,
                backendVariant = "kde",
                isLinuxSingleBackendVariant = true,
                soFile = cleanKdeTestsSo
            )

            val leakedGtkTestsInKdeSo = File(tempDir, "libgenericui-tests-kde-leaked.so").apply {
                writeBytes(
                    buildMinimalElf64SharedObject(
                        listOf(
                            "kfun:com.nexustools.genericui.tests.kde.KdeJestElectricBootstrap#installIfEnabled(){}",
                            "kfun:com.nexustools.genericui.tests.gtk.GtkJestElectricBootstrap#installIfEnabled(){}"
                        )
                    )
                )
            }
            val testsFail = (run { var caughtFailure3: GradleException? = null; try { GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation(
                    groupId = GenericUiNativeSharedLibraryCatalog.TESTS_GROUP_ID,
                    backendVariant = "kde",
                    isLinuxSingleBackendVariant = true,
                    soFile = leakedGtkTestsInKdeSo
                ) } catch (t: GradleException) { caughtFailure3 = t }; expect(caughtFailure3).toBeNotNull(); caughtFailure3!! })
            expect(testsFail.message.orEmpty().contains("com.nexustools.genericui.tests.gtk")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("copyFilteredDirectoryContents preserves VLC symlinks and replaces pre-existing duplicate regular files") {

        val tempDir = Files.createTempDirectory("genericui-vlc-symlink-copy").toFile()
        try {
            val srcDir = File(tempDir, "src").apply { mkdirs() }
            val dstDir = File(tempDir, "dst").apply { mkdirs() }

            val libVlcVersioned = File(srcDir, "libvlc.5.dylib")
            val libVlcCoreVersioned = File(srcDir, "libvlccore.9.dylib")
            libVlcVersioned.writeBytes("LIBVLC_5_BINARY".encodeToByteArray())
            libVlcCoreVersioned.writeBytes("LIBVLCCORE_9_BINARY".encodeToByteArray())

            val symlinksSupported = try {
                Files.createSymbolicLink(File(srcDir, "libvlc.dylib").toPath(), Paths.get("libvlc.5.dylib"))
                Files.createSymbolicLink(File(srcDir, "libvlccore.dylib").toPath(), Paths.get("libvlccore.9.dylib"))
                true
            } catch (_: Throwable) {
                false
            }
            if (!symlinksSupported) return@it

            // Seed destination with stale dereferenced duplicate regular files
            File(dstDir, "libvlc.5.dylib").writeBytes("STALE_5".encodeToByteArray())
            File(dstDir, "libvlc.dylib").writeBytes("STALE_DUPLICATE_VLC".encodeToByteArray())
            File(dstDir, "libvlccore.9.dylib").writeBytes("STALE_9".encodeToByteArray())
            File(dstDir, "libvlccore.dylib").writeBytes("STALE_DUPLICATE_CORE".encodeToByteArray())

            GenericUiMultiplatformConfigurator.copyFilteredDirectoryContents(
                sourceDir = srcDir,
                targetDir = dstDir,
                setExecutableOnBinaries = true
            )

            val dstVlc5 = File(dstDir, "libvlc.5.dylib").toPath()
            val dstVlc = File(dstDir, "libvlc.dylib").toPath()
            val dstCore9 = File(dstDir, "libvlccore.9.dylib").toPath()
            val dstCore = File(dstDir, "libvlccore.dylib").toPath()

            expect(Files.isSymbolicLink(dstVlc5)).toBe(false)
            expect(Files.isRegularFile(dstVlc5, LinkOption.NOFOLLOW_LINKS)).toBe(true)
            expect(dstVlc5.toFile().readText()).toEqual("LIBVLC_5_BINARY")

            expect(Files.isSymbolicLink(dstCore9)).toBe(false)
            expect(Files.isRegularFile(dstCore9, LinkOption.NOFOLLOW_LINKS)).toBe(true)
            expect(dstCore9.toFile().readText()).toEqual("LIBVLCCORE_9_BINARY")

            expect(Files.isSymbolicLink(dstVlc)).toBe(true)
            expect(Files.readSymbolicLink(dstVlc)).toEqual(Paths.get("libvlc.5.dylib"))
            expect(dstVlc.toFile().readText()).toEqual("LIBVLC_5_BINARY")

            expect(Files.isSymbolicLink(dstCore)).toBe(true)
            expect(Files.readSymbolicLink(dstCore)).toEqual(Paths.get("libvlccore.9.dylib"))
            expect(dstCore.toFile().readText()).toEqual("LIBVLCCORE_9_BINARY")
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("copyFilteredDirectoryContents preserves macOS framework symlinks without duplicating Versions and excludes symlinks from codesign targets") {

        val tempDir = Files.createTempDirectory("genericui-framework-symlink-copy").toFile()
        try {
            val srcFrameworksRoot = File(tempDir, "srcFrameworks").apply { mkdirs() }
            val dstFrameworksRoot = File(tempDir, "dstFrameworks").apply { mkdirs() }

            val srcFw = File(srcFrameworksRoot, "SampleKit.framework")
            val versionABin = File(srcFw, "Versions/A/SampleKit")
            val versionAResPlist = File(srcFw, "Versions/A/Resources/Info.plist")
            val versionALib = File(srcFw, "Versions/A/Libraries/libhelper.dylib")
            versionABin.parentFile.mkdirs()
            versionAResPlist.parentFile.mkdirs()
            versionALib.parentFile.mkdirs()
            versionABin.writeBytes("SAMPLEKIT_BIN".encodeToByteArray())
            versionAResPlist.writeText("<plist/>")
            versionALib.writeBytes("HELPER_DYLIB".encodeToByteArray())

            val symlinksSupported = try {
                Files.createSymbolicLink(File(srcFw, "Versions/Current").toPath(), Paths.get("A"))
                Files.createSymbolicLink(File(srcFw, "SampleKit").toPath(), Paths.get("Versions/Current/SampleKit"))
                Files.createSymbolicLink(File(srcFw, "Resources").toPath(), Paths.get("Versions/Current/Resources"))
                Files.createSymbolicLink(
                    File(srcFw, "Versions/A/Libraries/libhelper.1.dylib").toPath(),
                    Paths.get("libhelper.dylib")
                )
                true
            } catch (_: Throwable) {
                false
            }
            if (!symlinksSupported) return@it

            GenericUiMultiplatformConfigurator.copyFilteredDirectoryContents(
                sourceDir = srcFrameworksRoot,
                targetDir = dstFrameworksRoot,
                setExecutableOnBinaries = true
            )

            val dstFw = File(dstFrameworksRoot, "SampleKit.framework")
            val dstCurrent = File(dstFw, "Versions/Current").toPath()
            val dstTopBin = File(dstFw, "SampleKit").toPath()
            val dstTopResources = File(dstFw, "Resources").toPath()
            val dstNestedLink = File(dstFw, "Versions/A/Libraries/libhelper.1.dylib").toPath()
            val dstNestedReal = File(dstFw, "Versions/A/Libraries/libhelper.dylib").toPath()
            val dstVersionAPlist = File(dstFw, "Versions/A/Resources/Info.plist").toPath()

            expect(Files.isSymbolicLink(dstCurrent)).toBe(true)
            expect(Files.readSymbolicLink(dstCurrent)).toEqual(Paths.get("A"))

            expect(Files.isSymbolicLink(dstTopBin)).toBe(true)
            expect(Files.readSymbolicLink(dstTopBin)).toEqual(Paths.get("Versions/Current/SampleKit"))

            expect(Files.isSymbolicLink(dstTopResources)).toBe(true)
            expect(Files.readSymbolicLink(dstTopResources)).toEqual(Paths.get("Versions/Current/Resources"))
            expect(File(dstFw, "Resources/Info.plist").readText()).toEqual("<plist/>")

            expect(Files.isSymbolicLink(dstNestedLink)).toBe(true)
            expect(Files.readSymbolicLink(dstNestedLink)).toEqual(Paths.get("libhelper.dylib"))

            expect(Files.isSymbolicLink(dstNestedReal)).toBe(false)
            expect(Files.isSymbolicLink(dstVersionAPlist)).toBe(false)

            val (regularBinaries, frameworkBundles) =
                GenericUiSymlinkPreservingCopy.collectMacCodeSignTargets(dstFrameworksRoot)
            expect(regularBinaries.map { it.absolutePath }).toEqual(listOf(dstNestedReal.toFile().absolutePath))
            expect(frameworkBundles.map { it.absolutePath }).toEqual(listOf(dstFw.absolutePath))
            expect(regularBinaries.none { Files.isSymbolicLink(it.toPath()) }).toBe(true)
            expect(frameworkBundles.none { Files.isSymbolicLink(it.toPath()) }).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("copyDirectoryContentsPreservingSymlinks deduplicates external multi-alias symlinks to a single binary plus relative symlink") {

        val tempDir = Files.createTempDirectory("genericui-external-alias-symlink").toFile()
        try {
            val cellarDir = File(tempDir, "cellar").apply { mkdirs() }
            val optDir = File(tempDir, "opt").apply { mkdirs() }
            val outDir = File(tempDir, "out").apply { mkdirs() }

            val cellarVersioned = File(cellarDir, "libfoo.1.dylib")
            cellarVersioned.writeBytes("LIBFOO_REAL_BYTES".encodeToByteArray())

            val symlinksSupported = try {
                Files.createSymbolicLink(File(cellarDir, "libfoo.dylib").toPath(), Paths.get("libfoo.1.dylib"))
                Files.createSymbolicLink(File(optDir, "libfoo.1.dylib").toPath(), Paths.get("../cellar/libfoo.1.dylib"))
                Files.createSymbolicLink(File(optDir, "libfoo.dylib").toPath(), Paths.get("../cellar/libfoo.dylib"))
                true
            } catch (_: Throwable) {
                false
            }
            if (!symlinksSupported) return@it

            GenericUiSymlinkPreservingCopy.copyDirectoryContentsPreservingSymlinks(
                sourceDir = optDir,
                targetDir = outDir,
                sourceRoot = optDir,
                setExecutableOnBinaries = true
            )

            val outVersioned = File(outDir, "libfoo.1.dylib").toPath()
            val outAlias = File(outDir, "libfoo.dylib").toPath()

            expect(Files.isSymbolicLink(outVersioned)).toBe(false)
            expect(Files.isRegularFile(outVersioned, LinkOption.NOFOLLOW_LINKS)).toBe(true)
            expect(outVersioned.toFile().readText()).toEqual("LIBFOO_REAL_BYTES")

            expect(Files.isSymbolicLink(outAlias)).toBe(true)
            expect(Files.readSymbolicLink(outAlias)).toEqual(Paths.get("libfoo.1.dylib"))
            expect(outAlias.toFile().readText()).toEqual("LIBFOO_REAL_BYTES")
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("windows coff partitioner isolates dead MinGW imports so linked DLL loads cleanly") {

        val osName = System.getProperty("os.name").orEmpty().lowercase()
        if (!osName.contains("win")) return@it
        val konanHome = findInstalledKonanHome() ?: return@it
        val konanDataDir = System.getenv("KONAN_DATA_DIR")?.takeIf { it.isNotBlank() }?.let { File(it) }
            ?: File(System.getProperty("user.home"), ".konan")
        val depsDir = File(konanDataDir, "dependencies")
        val llvmDir = depsDir.listFiles()
            ?.firstOrNull { it.isDirectory && File(it, "bin/clang.exe").isFile && File(it, "bin/ld.lld.exe").isFile }
            ?: return@it
        val sysRoot = File(depsDir, "msys2-mingw-w64-x86_64-2")
        if (!sysRoot.isDirectory) return@it

        val clangExe = File(llvmDir, "bin/clang.exe")
        val llvmArExe = File(llvmDir, "bin/llvm-ar.exe")
        val ldLldExe = File(llvmDir, "bin/ld.lld.exe")

        val tempDir = Files.createTempDirectory("genericui-coff-partition-test").toFile()
        try {
            val libSrc = File(tempDir, "lib_monolith.c").apply {
                writeText(
                    """
                    extern int _getdllprocaddr(void);
                    int used_fn(void) { return 7; }
                    int dead_fn(void) { return _getdllprocaddr(); }
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            val callerSrc = File(tempDir, "caller.c").apply {
                writeText(
                    """
                    extern int used_fn(void);
                    __declspec(dllexport) int caller_entry(void) { return used_fn(); }
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            val libObj = File(tempDir, "lib_monolith.o")
            val callerObj = File(tempDir, "caller.o")
            val archive = File(tempDir, "libpartitioned.a")
            val outDll = File(tempDir, "partition_probe.dll")

            fun runTool(args: List<String>) {
                val proc = ProcessBuilder(args).redirectErrorStream(true).start()
                val out = proc.inputStream.bufferedReader().readText()
                expect(proc.waitFor()).toEqual(0)
            }

            runTool(
                listOf(
                    clangExe.absolutePath,
                    "-target", "x86_64-pc-windows-gnu",
                    "-ffunction-sections", "-fdata-sections",
                    "-c", libSrc.absolutePath,
                    "-o", libObj.absolutePath
                )
            )
            runTool(
                listOf(
                    clangExe.absolutePath,
                    "-target", "x86_64-pc-windows-gnu",
                    "-ffunction-sections", "-fdata-sections",
                    "-c", callerSrc.absolutePath,
                    "-o", callerObj.absolutePath
                )
            )

            WindowsCoffObjectPartitioner.partitionObjectsIntoArchive(
                objectFiles = listOf(libObj),
                llvmArExecutable = llvmArExe,
                targetArchive = archive
            )
            expect(archive.isFile && archive.length() > 0L).toBe(true)

            runTool(
                listOf(
                    clangExe.absolutePath,
                    "--sysroot", sysRoot.absolutePath,
                    "-target", "x86_64-pc-windows-gnu",
                    "-shared",
                    "-fuse-ld=${ldLldExe.absolutePath}",
                    "-Wl,--gc-sections",
                    "-o", outDll.absolutePath,
                    callerObj.absolutePath,
                    archive.absolutePath,
                    "-lmsvcrt"
                )
            )
            expect(outDll.isFile && outDll.length() > 0L).toBe(true)

            // Fails immediately with UnsatisfiedLinkError if _getdllprocaddr was pulled into msvcrt imports.
            System.load(outDll.absolutePath)
            expect(konanHome).toBeNotNull(); if (konanHome == null) throw AssertionError("Expected konanHome to be non-null")
        } finally {
            try {
                tempDir.deleteRecursively()
            } catch (_: Throwable) {
            }
        }

    }
}
