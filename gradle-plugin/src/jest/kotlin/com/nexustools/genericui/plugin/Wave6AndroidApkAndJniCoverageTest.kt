package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.nativebuild.GenericUiAndroidToolchain
import com.nexustools.genericui.plugin.nativebuild.GenericUiCompileJniTask
import com.nexustools.genericui.plugin.nativebuild.GenericUiHostToolchain
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniCmakeSpec
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniLibrarySpec
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniToolchainResolver
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.file.Files
import java.util.Properties
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private fun wave6AndroidUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private fun wave6JavaBin(toolName: String): File {
    val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
    val exe = if (isWin) "$toolName.exe" else toolName
    val home = System.getProperty("java.home").orEmpty()
    return File(home, "bin/$exe").takeIf { it.isFile } ?: File(exe)
}

private fun wave6WriteMinimalJar(dest: File, entryNames: List<String>) {
    dest.parentFile?.mkdirs()
    JarOutputStream(dest.outputStream().buffered()).use { jos ->
        for (name in entryNames) {
            jos.putNextEntry(JarEntry(name))
            jos.write(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
            jos.closeEntry()
        }
    }
}

private fun wave6WriteMinimalAar(dest: File, pkgName: String, includeRes: Boolean = true) {
    dest.parentFile?.mkdirs()
    ZipOutputStream(dest.outputStream().buffered()).use { zos ->
        zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
        zos.write("""<manifest package="$pkgName"/>""".toByteArray(Charsets.UTF_8))
        zos.closeEntry()
        zos.putNextEntry(ZipEntry("classes.jar"))
        val jarBytes = Files.createTempFile("wave6-aar-cls", ".jar").toFile().also { tmp ->
            wave6WriteMinimalJar(tmp, listOf("com/w6/aar/Lib.class"))
        }
        zos.write(jarBytes.readBytes())
        jarBytes.delete()
        zos.closeEntry()
        if (includeRes) {
            zos.putNextEntry(ZipEntry("res/values/values.xml"))
            zos.write("<resources><string name=\"aar_str\">ok</string></resources>".toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
    }
}

@JestSuite
val wave6AndroidApkAndJniSuite: JestSuiteNode = jestSuite("Wave6 Android APK Packaging & JNI Build Coverage") {

    it("GenericUiPackageAndroidApkTask covers build-tools resolution, app/module classes collection, runtime JAR/AAR discovery, resource validation, R.java compilation, and tool execution helpers", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave6-android-apk").toFile()
        try {
            val rootDir = File(tempDir, "root").apply { mkdirs() }
            val appDir = File(rootDir, "app").apply { mkdirs() }
            val modADir = File(rootDir, "modA").apply { mkdirs() }
            val modBDir = File(rootDir, "modB").apply { mkdirs() }

            val rootProj = ProjectBuilder.builder().withProjectDir(rootDir).withName("GenericUI").build()
            val modAProj = ProjectBuilder.builder().withParent(rootProj).withName("modA").withProjectDir(modADir).build()
            val modBProj = ProjectBuilder.builder().withParent(rootProj).withName("modB").withProjectDir(modBDir).build()
            val appProj = ProjectBuilder.builder().withParent(rootProj).withName("app").withProjectDir(appDir).build()
            expect(modAProj.name == "modA" && modBProj.name == "modB").toBe(true)

            val task = appProj.tasks.register("pkgApkW6", GenericUiPackageAndroidApkTask::class.java).get()
            val cls = GenericUiPackageAndroidApkTask::class.java
            val buildDir = appProj.layout.buildDirectory.asFile.get()
            val workDir = File(tempDir, "work").apply { mkdirs() }

            // 1. androidEnabled = false fast-path + stale legacy outputs/apk cleanup check
            task.androidEnabled.set(false)
            task.outputDirectory.set(File(tempDir, "apk-out"))
            task.packageApk()
            expect(File(tempDir, "apk-out").isDirectory).toBe(true)

            // 2. resolveBuildTools: missing build-tools, complete build-tools + version sorting + missing platforms
            val fakeSdk = File(tempDir, "sdk").apply { mkdirs() }
            val resolveBuildToolsMethod = cls.getDeclaredMethod("resolveBuildTools", File::class.java, Int::class.javaPrimitiveType)
                .apply { isAccessible = true }
            expect(wave6AndroidUnwrap { resolveBuildToolsMethod.invoke(task, fakeSdk, 35) } is GradleException).toBe(true)

            val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
            val aapt2Name = if (isWin) "aapt2.exe" else "aapt2"
            val zipalignName = if (isWin) "zipalign.exe" else "zipalign"
            val bt34 = File(fakeSdk, "build-tools/34.0.0").apply { mkdirs() }
            val bt35 = File(fakeSdk, "build-tools/35.0.1").apply { mkdirs() }
            listOf(bt34, bt35).forEach { bt ->
                File(bt, aapt2Name).writeText("aapt2")
                File(bt, zipalignName).writeText("zipalign")
                File(bt, "lib/d8.jar").apply { parentFile.mkdirs(); writeText("d8") }
                File(bt, "lib/apksigner.jar").writeText("apksigner")
            }
            // No platforms yet -> throws
            expect(wave6AndroidUnwrap { resolveBuildToolsMethod.invoke(task, fakeSdk, 35) } is GradleException).toBe(true)

            File(fakeSdk, "platforms/android-34/android.jar").apply { parentFile.mkdirs(); writeText("jar") }
            File(fakeSdk, "platforms/android-35.1/android.jar").apply { parentFile.mkdirs(); writeText("jar") }
            val sdkToolsObj = resolveBuildToolsMethod.invoke(task, fakeSdk, 35)
            expect(sdkToolsObj.toString().contains("35.0.1")).toBe(true)

            // 3. collectAppClassesJar: missing classes throws, candidateJars + classes dir + corrupt jar + META-INF/versions skipped
            val collectAppMethod = cls.getDeclaredMethod("collectAppClassesJar", File::class.java, File::class.java)
                .apply { isAccessible = true }
            expect(wave6AndroidUnwrap { collectAppMethod.invoke(task, buildDir, workDir) } is GradleException).toBe(true)

            File(buildDir, "classes/kotlin/android/main/com/w6/Main.class").apply {
                parentFile.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3))
            }
            File(buildDir, "classes/kotlin/android/main/META-INF/versions/9/Foo.class").apply {
                parentFile.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3))
            }
            val runtimeLibJar = File(buildDir, "intermediates/runtime_library_classes_jar/androidMain/bundleAndroidMainClassesToRuntimeJar/classes.jar")
            wave6WriteMinimalJar(runtimeLibJar, listOf("com/w6/Main.class", "com/w6/RuntimeExtra.class", "META-INF/versions/11/X.class"))
            File(buildDir, "intermediates/full_jar/androidMain/createFullJarAndroidMain/full.jar").apply {
                parentFile.mkdirs()
                writeText("not-a-valid-jar")
            }
            val appClassesJar = collectAppMethod.invoke(task, buildDir, workDir) as File
            expect(appClassesJar.isFile && appClassesJar.length() > 0L).toBe(true)

            // 4. resolveRuntimeJarsAndAars + collectModuleAndroidClassesJarsFromDir + resolveExistingOrSiblingArtifact
            val rtCfg = appProj.configurations.create("androidRuntimeClasspath")
            val depJar = File(tempDir, "deps/lib1.jar").apply { wave6WriteMinimalJar(this, listOf("com/w6/Dep1.class")) }
            val depAar = File(tempDir, "deps/lib2.aar").apply { wave6WriteMinimalAar(this, "com.w6.aar") }
            val siblingCompileJar = File(tempDir, "sib/compile_library_classes_jar/androidMain/bundleAndroidMainClassesToCompileJar/classes.jar").apply {
                wave6WriteMinimalJar(this, listOf("com/w6/Sib.class"))
            }
            val siblingRuntimeJar = File(tempDir, "sib/runtime_library_classes_jar/androidMain/bundleAndroidMainClassesToRuntimeJar/classes.jar")
            expect(siblingRuntimeJar.exists()).toBe(false)
            appProj.dependencies.add("androidRuntimeClasspath", appProj.files(depJar, depAar, siblingCompileJar))

            // Module A: intermediates walkTopDown fallback
            wave6WriteMinimalJar(
                File(modADir, "build/intermediates/runtime_library_classes_jar/debugVariant/classes.jar"),
                listOf("com/w6/modA/A.class")
            )
            // Module B: classes dir packaging fallback
            File(modBDir, "build/classes/kotlin/android/main/com/w6/modB/B.class").apply {
                parentFile.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3, 4))
            }
            task.enabledGenericUiModulePaths.set(listOf(":modA", "modB", ":app", ":"))

            val resolveRtMethod = cls.getDeclaredMethod("resolveRuntimeJarsAndAars", File::class.java, File::class.java)
                .apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val rtPair = resolveRtMethod.invoke(task, workDir, rootDir) as Pair<List<File>, List<File>>
            val rtJars = rtPair.first
            val rtAars = rtPair.second
            expect(rtJars.any { it.name == "lib1.jar" }).toBe(true)
            expect(rtAars.any { it.name == "lib2.aar" }).toBe(true)
            expect(rtJars.any { it.name.contains("modB") || it.name == "classes.jar" }).toBe(true)

            val resolveSibMethod = cls.getDeclaredMethod("resolveExistingOrSiblingArtifact", File::class.java)
                .apply { isAccessible = true }
            expect((resolveSibMethod.invoke(task, siblingRuntimeJar) as? File)?.canonicalPath).toBe(siblingCompileJar.canonicalPath)

            // 5. validateManifestResourceReferences (valid + missing ref error)
            val stagedRes = File(workDir, "staged-res").apply {
                File(this, "drawable/ic_launch.png").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(1)) }
                File(this, "drawable/patch.9.png").writeBytes(byteArrayOf(1))
                File(this, "xml/net_sec.xml").apply { parentFile.mkdirs(); writeText("<network-security-config/>") }
                File(this, "values/items.xml").apply {
                    parentFile.mkdirs()
                    writeText("""<resources><item type="string" name="item_str">hi</item><item name="item_clr" type="color">#ffffff</item></resources>""")
                }
            }
            val validManifest = File(workDir, "AndroidManifest-valid.xml").apply {
                writeText(
                    """<manifest package="com.w6.app"><application android:label="@string/item_str" android:accentColor="@color/item_clr" android:icon="@drawable/ic_launch" android:banner="@drawable/patch" android:networkSecurityConfig="@xml/net_sec"/></manifest>""",
                    Charsets.UTF_8
                )
            }
            val validateResMethod = cls.getDeclaredMethod("validateManifestResourceReferences", File::class.java, File::class.java, List::class.java)
                .apply { isAccessible = true }
            validateResMethod.invoke(task, validManifest, stagedRes, emptyList<Any>())

            val brokenManifest = File(workDir, "AndroidManifest-bad.xml").apply {
                writeText(
                    """<manifest package="com.w6.app"><application android:icon="@drawable/missing_icon"/></manifest>""",
                    Charsets.UTF_8
                )
            }
            expect(wave6AndroidUnwrap { validateResMethod.invoke(task, brokenManifest, stagedRes, emptyList<Any>()) } is GradleException).toBe(true)

            // 6. compileRJavaToJar (empty + real javac compilation)
            val compileRMethod = cls.getDeclaredMethod("compileRJavaToJar", File::class.java, File::class.java, File::class.java, File::class.java)
                .apply { isAccessible = true }
            val emptyRJava = File(workDir, "r-empty").apply { mkdirs() }
            val rClassesDir = File(workDir, "r-cls").apply { mkdirs() }
            val rJarOut = File(workDir, "r-out.jar")
            compileRMethod.invoke(task, emptyRJava, rClassesDir, rJarOut, workDir)
            expect(rJarOut.exists()).toBe(false)

            val realRJava = File(workDir, "r-real/com/w6/app/R.java").apply {
                parentFile.mkdirs()
                writeText("package com.w6.app;\npublic final class R { public static final class string { public static final int app_name = 0x7f010001; } }\n")
            }
            expect(realRJava.isFile).toBe(true)
            compileRMethod.invoke(task, File(workDir, "r-real"), rClassesDir, rJarOut, workDir)
            expect(rJarOut.isFile && rJarOut.length() > 0L).toBe(true)

            // 7. compileResourcesWithAapt2 / compileDirWithAapt2 / linkResourcesWithAapt2 error paths using real java executable as failing tool
            val javaExe = wave6JavaBin("java")
            val compileDirAapt2Method = cls.getDeclaredMethod("compileDirWithAapt2", File::class.java, File::class.java, File::class.java)
                .apply { isAccessible = true }
            expect(wave6AndroidUnwrap {
                compileDirAapt2Method.invoke(task, javaExe, stagedRes, File(workDir, "app.flata"))
            } is GradleException).toBe(true)

            val linkAapt2Method = cls.declaredMethods.first { it.name == "linkResourcesWithAapt2" }.apply { isAccessible = true }
            expect(wave6AndroidUnwrap {
                linkAapt2Method.invoke(
                    task,
                    javaExe,
                    File(fakeSdk, "platforms/android-35.1/android.jar"),
                    validManifest,
                    "com.w6.other",
                    1,
                    "1.0",
                    24,
                    35,
                    emptyList<Any>(),
                    emptyList<File>(),
                    null,
                    emptyRJava,
                    File(workDir, "linked.ap_"),
                    workDir
                )
            } is GradleException).toBe(true)
            expect(File(workDir, "aapt2-r-args.txt").isFile).toBe(true)

            // 8. resolveJavaExecutable / resolveJavacExecutable / resolveKeytoolExecutable / runCommand / compareVersionStrings
            val resJavaMethod = cls.getDeclaredMethod("resolveJavaExecutable").apply { isAccessible = true }
            val resJavacMethod = cls.getDeclaredMethod("resolveJavacExecutable").apply { isAccessible = true }
            val resKeytoolMethod = cls.getDeclaredMethod("resolveKeytoolExecutable").apply { isAccessible = true }
            val runCmdMethod = cls.getDeclaredMethod("runCommand", List::class.java, String::class.java).apply { isAccessible = true }
            val cmpVerMethod = cls.getDeclaredMethod("compareVersionStrings", String::class.java, String::class.java).apply { isAccessible = true }

            expect((resJavaMethod.invoke(task) as File).name.startsWith("java")).toBe(true)
            expect((resJavacMethod.invoke(task) as File).name.startsWith("javac")).toBe(true)
            expect((resKeytoolMethod.invoke(task) as File).name.startsWith("keytool")).toBe(true)
            runCmdMethod.invoke(task, listOf(javaExe.absolutePath, "-version"), "java-ver")
            expect(wave6AndroidUnwrap {
                runCmdMethod.invoke(task, listOf(javaExe.absolutePath, "-bad-flag-w6"), "bad-java")
            } is GradleException).toBe(true)
            expect((cmpVerMethod.invoke(task, "35.0.2", "35.0.1") as Int) > 0).toBe(true)
            expect((cmpVerMethod.invoke(task, "35-rc1", "35-rc2") as Int) < 0).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiJniToolchainResolver & GenericUiCompileJniTask cover zero-NDK errors, Konan Linux/MinGW sysroots, CMake command assembly, linkIncremental, and source/glob filters", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave6-jni-build").toFile()
        try {
            val resolverCls = GenericUiJniToolchainResolver::class.java
            val javaExe = wave6JavaBin("java")
            val exeSuffix = if (GenericUiJniToolchainResolver.normalizedHostOs() == "windows") ".exe" else ""

            // 1. mapHostLibraryName across platforms + runProcessOutputOrNull + compareVersionStrings
            expect(GenericUiJniToolchainResolver.mapHostLibraryName("w6")).toEqual(
                GenericUiJniToolchainResolver.mapHostLibraryName(GenericUiJniToolchainResolver.mapHostLibraryName("w6"))
            )
            val runOutOrNullMethod = resolverCls.getDeclaredMethod("runProcessOutputOrNull", List::class.java).apply { isAccessible = true }
            expect(runOutOrNullMethod.invoke(GenericUiJniToolchainResolver, listOf(javaExe.absolutePath, "-version")) != null).toBe(true)
            expect(runOutOrNullMethod.invoke(GenericUiJniToolchainResolver, listOf(javaExe.absolutePath, "-invalid-w6"))).toBeNull()
            expect(runOutOrNullMethod.invoke(GenericUiJniToolchainResolver, listOf("nonexistent_binary_w6_xyz"))).toBeNull()

            // 2. resolveKonanLlvmDir & resolveKonanLinuxSysroot (property + directory fallback for x86_64 and aarch64)
            val depsDir = File(tempDir, "konan-data/dependencies").apply { mkdirs() }
            val llvm16 = File(depsDir, "llvm-16.0.0").apply {
                File(this, "bin/clang$exeSuffix").apply { parentFile.mkdirs(); writeText("c") }
                File(this, "bin/clang++$exeSuffix").writeText("c++")
                File(this, "bin/ld.lld$exeSuffix").writeText("lld")
                File(this, "bin/llvm-ar$exeSuffix").writeText("ar")
            }
            val linX64Sysroot = File(depsDir, "x86_64-unknown-linux-gnu-gcc-8.3.0/x86_64-unknown-linux-gnu/sysroot").apply { mkdirs() }
            val linArm64Sysroot = File(depsDir, "aarch64-unknown-linux-gnu-gcc-8.3.0/aarch64-unknown-linux-gnu/sysroot").apply { mkdirs() }
            expect(llvm16.isDirectory && linX64Sysroot.isDirectory && linArm64Sysroot.isDirectory).toBe(true)

            val resLlvmMethod = resolverCls.getDeclaredMethod("resolveKonanLlvmDir", File::class.java, Properties::class.java, String::class.java)
                .apply { isAccessible = true }
            val resLinSysMethod = resolverCls.getDeclaredMethod("resolveKonanLinuxSysroot", File::class.java, Properties::class.java, String::class.java)
                .apply { isAccessible = true }
            val emptyProps = Properties()
            expect((resLlvmMethod.invoke(GenericUiJniToolchainResolver, depsDir, emptyProps, "linux_x64") as File).canonicalPath).toBe(llvm16.canonicalPath)
            expect((resLinSysMethod.invoke(GenericUiJniToolchainResolver, depsDir, emptyProps, "x86_64") as File).canonicalPath).toBe(linX64Sysroot.canonicalPath)
            expect((resLinSysMethod.invoke(GenericUiJniToolchainResolver, depsDir, emptyProps, "aarch64") as File).canonicalPath).toBe(linArm64Sysroot.canonicalPath)

            val propsWithLin = Properties().apply {
                setProperty("targetSysRoot.linux_x64", "x86_64-unknown-linux-gnu-gcc-8.3.0/x86_64-unknown-linux-gnu/sysroot")
            }
            expect((resLinSysMethod.invoke(GenericUiJniToolchainResolver, depsDir, propsWithLin, "x86_64") as File).canonicalPath).toBe(linX64Sysroot.canonicalPath)

            // 3. resolveAndroidToolchain zero-NDK error paths (when no NDK installed or if fallback runs)
            val emptyKonanHome = File(tempDir, "empty-konan-home").apply {
                File(this, "konan").mkdirs()
                File(this, "konan/konan.properties").writeText("dependenciesUrl=https://example.invalid\n")
            }
            val emptyKonanData = File(tempDir, "empty-konan-data").apply { mkdirs() }
            val projNoNdk = File(tempDir, "proj-no-ndk").apply { mkdirs() }
            if (GenericUiJniToolchainResolver.findInstalledAndroidNdk(projNoNdk) == null) {
                expect(wave6AndroidUnwrap {
                    GenericUiJniToolchainResolver.resolveAndroidToolchain(
                        projNoNdk, File(tempDir, "gh"), emptyKonanHome, emptyKonanData, allowNetworkDownload = false
                    )
                } is GradleException).toBe(true)

                // Now populate LLVM in emptyKonanData, missing sysroot -> throws sysroot error
                File(emptyKonanData, "dependencies/llvm-16/bin/clang$exeSuffix").apply { parentFile.mkdirs(); writeText("c") }
                File(emptyKonanData, "dependencies/llvm-16/bin/ld.lld$exeSuffix").writeText("lld")
                expect(wave6AndroidUnwrap {
                    GenericUiJniToolchainResolver.resolveAndroidToolchain(
                        projNoNdk, File(tempDir, "gh"), emptyKonanHome, emptyKonanData, allowNetworkDownload = false
                    )
                }?.message?.contains("Unable to resolve Konan Android sysroot") == true).toBe(true)
            }

            // 4. GenericUiCompileJniTask: direct file source, dir source, non-source file, empty exclude glob, top-level archive file
            val projDir = File(tempDir, "jni-proj").apply { mkdirs() }
            val project = ProjectBuilder.builder().withProjectDir(projDir).build()
            val jniTask = project.tasks.register("compileJniW6", GenericUiCompileJniTask::class.java).get()
            val taskCls = GenericUiCompileJniTask::class.java

            File(projDir, "native/direct.c").apply { parentFile.mkdirs(); writeText("int f() { return 1; }") }
            File(projDir, "native/skip.txt").writeText("ignored")
            File(projDir, "native/sub/a.cpp").apply { parentFile.mkdirs(); writeText("int a() { return 2; }") }
            File(projDir, "native/sub/drop_me.cc").writeText("int drop() { return 0; }")

            val libSpec = GenericUiJniLibrarySpec("w6lib").apply {
                sources("native/direct.c", "native/skip.txt", "native/sub", "native/missing_file.c", "  ")
                exclude(" ", "sub/*_me.cc")
                generateJniHeaders = true
            }
            val srcs = jniTask.resolveLibrarySources(projDir, null, libSpec)
            expect(srcs.map { it.name }.sorted()).toEqual(listOf("a.cpp", "direct.c"))

            val flatArchive = File(tempDir, "flat-archive").apply {
                mkdirs()
                File(this, "top.c").writeText("int top() { return 0; }")
            }
            val resArchiveMethod = taskCls.getDeclaredMethod("resolveEffectiveArchiveRoots", File::class.java).apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val archiveRoots = resArchiveMethod.invoke(jniTask, flatArchive) as List<File>
            expect(archiveRoots.size).toBe(1)

            // generateOptionalJniHeaders returns null when no Java files or no native methods
            val genHdrMethod = taskCls.getDeclaredMethod(
                "generateOptionalJniHeaders",
                File::class.java, File::class.java, String::class.java, GenericUiJniLibrarySpec::class.java
            ).apply { isAccessible = true }
            expect(genHdrMethod.invoke(jniTask, projDir, project.layout.buildDirectory.asFile.get(), "w6lib", libSpec)).toBeNull()
            File(projDir, "src/main/java/com/w6/Plain.java").apply {
                parentFile.mkdirs()
                writeText("package com.w6;\npublic class Plain { public int x() { return 1; } }\n")
            }
            expect(genHdrMethod.invoke(jniTask, projDir, project.layout.buildDirectory.asFile.get(), "w6lib", libSpec)).toBeNull()

            // 5. linkIncremental cache-hit skip + missing output error
            val linkIncMethod = taskCls.getDeclaredMethod(
                "linkIncremental",
                List::class.java, List::class.java, File::class.java, File::class.java, String::class.java
            ).apply { isAccessible = true }
            val objFile = File(tempDir, "tu.o").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val objDir = File(tempDir, "obj-dir").apply { mkdirs() }
            val outLib = File(tempDir, "libw6.so").apply { writeBytes(byteArrayOf(7, 8, 9)) }
            val linkCmd = listOf(javaExe.absolutePath, "-version")
            val linkFp = jniTask.computeLinkFingerprint(linkCmd, listOf(objFile))
            File(objDir, "${outLib.name}.linkhash").writeText(linkFp, Charsets.UTF_8)
            // Cache hit -> returns without running command!
            linkIncMethod.invoke(jniTask, linkCmd, listOf(objFile), outLib, objDir, "test-hit")
            // Delete output -> runs java -version (exit 0) and throws missing output library
            outLib.delete()
            expect(wave6AndroidUnwrap {
                linkIncMethod.invoke(jniTask, linkCmd, listOf(objFile), outLib, objDir, "test-missing-out")
            }?.message?.contains("output library is missing") == true).toBe(true)

            // 6. compileCmakeSpec with full-NDK & zero-NDK Android toolchain + host toolchain using javaExe as failing cmake
            val cmDir = File(projDir, "cm").apply { mkdirs() }
            File(cmDir, "CMakeLists.txt").writeText("cmake_minimum_required(VERSION 3.10)\nproject(w6 C)\n")
            val cmSpec = GenericUiJniCmakeSpec("w6cm").apply {
                listsFile("cm/CMakeLists.txt")
                abis("arm64-v8a")
                targets("w6target")
                arguments("-DFOO=1")
                pageSize16Kb = true
            }
            val fullNdkTc = GenericUiAndroidToolchain(
                isFullNdk = true,
                clang = javaExe, clangPlusPlus = javaExe, lld = javaExe, archiver = javaExe,
                sysrootDir = tempDir, ndkRoot = tempDir, cmakeExecutable = javaExe
            )
            val zeroNdkTc = fullNdkTc.copy(isFullNdk = false, ndkRoot = null)
            val hostTc = GenericUiHostToolchain(
                osName = "linux", archName = "x86_64", osArchTag = "linux-x86_64",
                clang = javaExe, clangPlusPlus = javaExe, lld = null, archiver = null,
                targetTriple = null, sysrootDir = null, jniIncludeDir = tempDir, jniMdIncludeDir = tempDir, cmakeExecutable = javaExe
            )
            val compileCmakeMethod = taskCls.declaredMethods.first { it.name == "compileCmakeSpec" }.apply { isAccessible = true }
            val buildDir = project.layout.buildDirectory.asFile.get()
            expect(wave6AndroidUnwrap {
                compileCmakeMethod.invoke(
                    jniTask, projDir, buildDir, cmSpec, true, false, fullNdkTc, null,
                    File(tempDir, "aout"), File(tempDir, "hout"), mutableSetOf<String>(), mutableSetOf<String>(), mutableSetOf<String>()
                )
            }?.message?.contains("CMake configure Android") == true).toBe(true)
            expect(wave6AndroidUnwrap {
                compileCmakeMethod.invoke(
                    jniTask, projDir, buildDir, cmSpec, true, false, zeroNdkTc, null,
                    File(tempDir, "aout"), File(tempDir, "hout"), mutableSetOf<String>(), mutableSetOf<String>(), mutableSetOf<String>()
                )
            }?.message?.contains("CMake configure Android") == true).toBe(true)
            expect(wave6AndroidUnwrap {
                compileCmakeMethod.invoke(
                    jniTask, projDir, buildDir, cmSpec, false, true, null, hostTc,
                    File(tempDir, "aout"), File(tempDir, "hout"), mutableSetOf<String>(), mutableSetOf<String>(), mutableSetOf<String>()
                )
            }?.message?.contains("CMake configure Host") == true).toBe(true)

            // resolveJavacExecutable via reflection
            val resJavacMethod = taskCls.getDeclaredMethod("resolveJavacExecutable").apply { isAccessible = true }
            expect(resJavacMethod.invoke(jniTask) != null).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
