package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

private fun writeZipEntries(zipFile: File, entries: List<Pair<String, ByteArray>>, storeNames: Set<String> = emptySet()) {
    zipFile.parentFile?.mkdirs()
    ZipOutputStream(zipFile.outputStream().buffered()).use { zos ->
        for ((name, bytes) in entries) {
            val entry = ZipEntry(name)
            if (name in storeNames) {
                val crc = CRC32().apply { update(bytes) }
                entry.method = ZipEntry.STORED
                entry.size = bytes.size.toLong()
                entry.compressedSize = bytes.size.toLong()
                entry.crc = crc.value
            } else {
                entry.method = ZipEntry.DEFLATED
            }
            zos.putNextEntry(entry)
            zos.write(bytes)
            zos.closeEntry()
        }
    }
}

@JestSuite
val androidApkAndToolchainDepthSuite: JestSuiteNode = jestSuite("GenericUiPackageAndroidApkTask Deep Coverage") {

    it("packageApk handles disabled flag and fails fast when manifest or SDK is unavailable", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("genericui-apk-guard").toFile()
        try {
            val outDir = File(tempDir, "build/apk-out")
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val task = project.tasks.register("packageApkDepthGuard", GenericUiPackageAndroidApkTask::class.java).get().apply {
                outputDirectory.set(outDir)
                androidEnabled.set(false)
            }

            task.packageApk()
            expect(outDir.isDirectory).toBe(true)

            // Re-enable with missing manifestFile -> throws GradleException (either missing SDK or missing manifest)
            task.androidEnabled.set(true)
            task.manifestFile.set(File(tempDir, "nonexistent/AndroidManifest.xml"))
            var thrown: GradleException? = null
            try {
                task.packageApk()
            } catch (ex: GradleException) {
                thrown = ex
            }
            expect(thrown).toBeNotNull()
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("extractManifestRequiredClasses and verifyRequiredClassesInMergedJarAndDex validate manifest JAR and DEX classes", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("genericui-apk-verify").toFile()
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val task = project.tasks.register("packageApkVerify", GenericUiPackageAndroidApkTask::class.java).get()

            val manifestXml = """
                <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.example.demo">
                    <application android:name=".DemoApplication">
                        <activity android:name="MainActivity"/>
                        <service android:name="com.ext.SyncService"/>
                        <receiver android:name=".BootReceiver"/>
                        <provider android:name="com.ext.DataProvider"/>
                    </application>
                </manifest>
            """.trimIndent()

            val extracted = task.extractManifestRequiredClasses(manifestXml, "com.fallback.pkg")
            expect(extracted).toEqual(
                listOf(
                    "com.example.demo.DemoApplication",
                    "com.example.demo.MainActivity",
                    "com.ext.SyncService",
                    "com.example.demo.BootReceiver",
                    "com.ext.DataProvider"
                )
            )

            // Fallback package when package attribute is absent
            val noPkgClasses = task.extractManifestRequiredClasses(
                """<manifest><application android:name=".App"><activity android:name="Home"/></application></manifest>""",
                "org.fallback"
            )
            expect(noPkgClasses).toEqual(listOf("org.fallback.App", "org.fallback.Home"))

            val manifestFile = File(tempDir, "AndroidManifest.xml").apply { writeText(manifestXml) }
            val mergedJar = File(tempDir, "merged-program.jar")
            val dexDir = File(tempDir, "dex").apply { mkdirs() }

            // 1. Missing mergedProgramJar -> fail fast
            var missingJarErr: GradleException? = null
            try {
                task.verifyRequiredClassesInMergedJarAndDex(manifestFile, "com.example.demo", mergedJar, dexDir)
            } catch (ex: GradleException) {
                missingJarErr = ex
            }
            expect(missingJarErr?.message?.contains("does not exist") == true).toBe(true)

            // 2. Write complete merged JAR + DEX descriptors -> succeeds
            val allRequired = extracted + listOf(
                "com.nexustools.genericui.android.GenericUiAndroidApplication",
                "com.nexustools.genericui.android.GenericUiFragmentActivity",
                "com.nexustools.genericui.android.AndroidNativeFactory",
                "com.nexustools.genericui.core.GenericUI",
                "com.nexustools.genericui.component.fragment.Fragment"
            )
            JarOutputStream(mergedJar.outputStream().buffered()).use { jos ->
                for (fqcn in allRequired) {
                    jos.putNextEntry(JarEntry("${fqcn.replace('.', '/')}.class"))
                    jos.write(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
                    jos.closeEntry()
                }
            }

            // Missing dex -> fail fast
            var missingDexErr: GradleException? = null
            try {
                task.verifyRequiredClassesInMergedJarAndDex(manifestFile, "com.example.demo", mergedJar, dexDir)
            } catch (ex: GradleException) {
                missingDexErr = ex
            }
            expect(missingDexErr?.message?.contains("no classes*.dex files found") == true).toBe(true)

            val dexFile = File(dexDir, "classes.dex")
            dexFile.writeText(allRequired.joinToString("\n") { "L${it.replace('.', '/')};" })
            task.verifyRequiredClassesInMergedJarAndDex(manifestFile, "com.example.demo", mergedJar, dexDir)

            // Missing one class from DEX -> fail fast
            dexFile.writeText("Lcom/example/demo/DemoApplication;")
            var missingFromDexErr: GradleException? = null
            try {
                task.verifyRequiredClassesInMergedJarAndDex(
                    manifestFile,
                    "com.example.demo",
                    mergedJar,
                    dexDir,
                    requireGenericUiRuntimeClasses = false
                )
            } catch (ex: GradleException) {
                missingFromDexErr = ex
            }
            expect(missingFromDexErr?.message?.contains("missing from D8 DEX output") == true).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("assembleUnsignedApk merges assets services builtins and aligns multi-source JNI libraries at 16KB and 4KB", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("genericui-apk-assemble").toFile()
        try {
            val rootDir = File(tempDir, "root").apply { mkdirs() }
            val buildDir = File(rootDir, "build").apply { mkdirs() }
            val project = ProjectBuilder.builder().withProjectDir(rootDir).build()
            val task = project.tasks.register("packageApkAssemble", GenericUiPackageAndroidApkTask::class.java).get().apply {
                jniLibsDirectories.set(listOf("custom-jnilibs"))
            }

            // Linked .ap_ with STORED resources.arsc & DEFLATED manifest/layout
            val linkedAp = File(tempDir, "linked.ap_")
            writeZipEntries(
                linkedAp,
                listOf(
                    "AndroidManifest.xml" to "BINARY_MANIFEST".toByteArray(),
                    "resources.arsc" to ByteArray(64) { 1 },
                    "res/layout/main.xml" to "<LinearLayout/>".toByteArray()
                ),
                storeNames = setOf("resources.arsc")
            )

            val dexDir = File(tempDir, "dex").apply { mkdirs() }
            File(dexDir, "classes.dex").writeBytes(byteArrayOf(0x64, 0x65, 0x78, 0x0A))
            File(dexDir, "classes2.dex").writeBytes(byteArrayOf(0x64, 0x65, 0x78, 0x0B))

            // Assets in project + AAR
            File(rootDir, "src/androidMain/assets/config.json").apply { parentFile.mkdirs(); writeText("{}") }
            File(rootDir, "src/commonMain/assets/shader.glsl").apply { parentFile.mkdirs(); writeText("void main(){}") }
            val aarAssets = File(tempDir, "aar/assets").apply { File(this, "fonts/ui.ttf").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(1, 2)) } }
            val aarJni = File(tempDir, "aar/jni").apply { File(this, "arm64-v8a/libaar.so").apply { parentFile.mkdirs(); writeBytes(ByteArray(32) { 7 }) } }
            val extractedAar = GenericUiPackageAndroidApkTask.ExtractedAar(
                name = "dep-aar",
                packageName = "com.dep.aar",
                classesJars = emptyList(),
                resDir = null,
                assetsDir = aarAssets,
                jniDir = aarJni
            )

            // Multiple input JARs merging META-INF/services + .kotlin_builtins + skipping META-INF signature/license noise
            val jar1 = File(tempDir, "jar1.jar")
            writeZipEntries(
                jar1,
                listOf(
                    "META-INF/services/com.example.Provider" to "# comment\ncom.example.ImplA\n".toByteArray(),
                    "kotlin/kotlin.kotlin_builtins" to byteArrayOf(9, 8, 7),
                    "META-INF/CERT.SF" to "skip".toByteArray(),
                    "META-INF/LICENSE.txt" to "skip".toByteArray(),
                    "module-info.class" to "skip".toByteArray(),
                    "com/example/Foo.class" to "skip".toByteArray()
                )
            )
            val jar2 = File(tempDir, "jar2.jar")
            writeZipEntries(
                jar2,
                listOf(
                    "META-INF/services/com.example.Provider" to "com.example.ImplB\ncom.example.ImplA\n".toByteArray(),
                    "AndroidManifest.xml" to "skip".toByteArray()
                )
            )

            // Native .so sources across custom jniLibs, extraJniLibsDirs, consumer genericui_jni, KMP androidNativeArm64
            File(rootDir, "custom-jnilibs/arm64-v8a/libcustom.so").apply { parentFile.mkdirs(); writeBytes(ByteArray(40) { 3 }) }
            File(rootDir, "custom-jnilibs/x86/libcustom.so").apply { parentFile.mkdirs(); writeBytes(ByteArray(40) { 4 }) }
            val extraJni = File(tempDir, "extra-jni").apply {
                File(this, "arm64-v8a/libextra.so").apply { parentFile.mkdirs(); writeBytes(ByteArray(24) { 5 }) }
            }
            File(buildDir, "intermediates/genericui_jni/android/arm64-v8a/libappjni.so").apply {
                parentFile.mkdirs(); writeBytes(ByteArray(28) { 6 })
            }
            File(buildDir, "bin/androidNativeArm64/debugShared/libkn.so").apply {
                parentFile.mkdirs(); writeBytes(ByteArray(16) { 8 })
            }

            val apk16k = File(tempDir, "out-16k.apk")
            task.assembleUnsignedApk(
                linkedApFile = linkedAp,
                dexOutDir = dexDir,
                rootDir = rootDir,
                buildDir = buildDir,
                extractedAars = listOf(extractedAar),
                allInputJars = listOf(jar1, jar2),
                abiFilter = "arm64-v8a",
                unsignedApk = apk16k,
                extraJniLibsDirs = listOf(extraJni),
                alignSoTo16Kb = true
            )

            ZipFile(apk16k).use { zf ->
                expect(zf.getEntry("AndroidManifest.xml")).toBeNotNull()
                expect(zf.getEntry("resources.arsc")?.method).toBe(ZipEntry.STORED)
                expect(zf.getEntry("classes.dex")).toBeNotNull()
                expect(zf.getEntry("classes2.dex")).toBeNotNull()
                expect(zf.getEntry("assets/config.json")).toBeNotNull()
                expect(zf.getEntry("assets/shader.glsl")).toBeNotNull()
                expect(zf.getEntry("assets/fonts/ui.ttf")).toBeNotNull()
                expect(zf.getEntry("kotlin/kotlin.kotlin_builtins")).toBeNotNull()
                expect(zf.getEntry("META-INF/CERT.SF")).toBeNull()
                expect(zf.getEntry("META-INF/LICENSE.txt")).toBeNull()
                expect(zf.getEntry("module-info.class")).toBeNull()

                val spiText = zf.getInputStream(zf.getEntry("META-INF/services/com.example.Provider")).bufferedReader().readText()
                expect(spiText.contains("com.example.ImplA")).toBe(true)
                expect(spiText.contains("com.example.ImplB")).toBe(true)

                expect(zf.getEntry("lib/arm64-v8a/libcustom.so")?.method).toBe(ZipEntry.STORED)
                expect(zf.getEntry("lib/arm64-v8a/libextra.so")?.method).toBe(ZipEntry.STORED)
                expect(zf.getEntry("lib/arm64-v8a/libappjni.so")?.method).toBe(ZipEntry.STORED)
                expect(zf.getEntry("lib/arm64-v8a/libaar.so")?.method).toBe(ZipEntry.STORED)
                expect(zf.getEntry("lib/arm64-v8a/libkn.so")?.method).toBe(ZipEntry.STORED)
                expect(zf.getEntry("lib/x86/libcustom.so")).toBeNull()
            }

            // Exercise 4 KiB alignment and empty abiFilter (includes all supported ABIs)
            val apk4k = File(tempDir, "out-4k.apk")
            task.assembleUnsignedApk(
                linkedApFile = linkedAp,
                dexOutDir = dexDir,
                rootDir = rootDir,
                buildDir = buildDir,
                extractedAars = emptyList(),
                allInputJars = emptyList(),
                abiFilter = "",
                unsignedApk = apk4k,
                alignSoTo16Kb = false
            )
            ZipFile(apk4k).use { zf ->
                expect(zf.getEntry("lib/x86/libcustom.so")).toBeNotNull()
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("resolveModuleAndroidClassesJars discovers prebuilt runtime jars and packages compiled class dirs", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("genericui-apk-modjars").toFile()
        try {
            val rootDir = File(tempDir, "appRoot").apply { mkdirs() }
            val includedRepo = File(tempDir, "GenericUIRepo").apply { mkdirs() }

            // Module 1: prebuilt runtime_library_classes_jar
            val commonJar = File(includedRepo, "common/build/intermediates/runtime_library_classes_jar/androidMain/bundleAndroidMainClassesToRuntimeJar/classes.jar").apply {
                parentFile.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3, 4))
            }
            // Module 2: loose .class directory packaged into JAR on the fly (excluding module-info & META-INF/versions)
            File(includedRepo, "mobile/build/classes/kotlin/androidMain/main/com/nexustools/mobile/Stub.class").apply {
                parentFile.mkdirs()
                writeBytes(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
            }
            File(includedRepo, "mobile/build/classes/kotlin/androidMain/main/module-info.class").apply {
                writeBytes(byteArrayOf(0))
            }

            val project = ProjectBuilder.builder().withProjectDir(rootDir).build()
            val task = project.tasks.register("packageApkModJars", GenericUiPackageAndroidApkTask::class.java).get().apply {
                includedBuildRootPaths.set(listOf(includedRepo.absolutePath))
            }

            val moduleOutDir = File(tempDir, "mod-jars").apply { mkdirs() }
            val resolved = task.resolveModuleAndroidClassesJars(
                modulePaths = listOf(":GenericUI:common", "mobile", ":"),
                rootDir = rootDir,
                moduleJarsDir = moduleOutDir
            )
            expect(resolved.any { it.canonicalFile == commonJar.canonicalFile }).toBe(true)
            val packagedMobile = resolved.firstOrNull { it.name == "mobile-android-classes.jar" }
            expect(packagedMobile).toBeNotNull()
            ZipFile(packagedMobile!!).use { zf ->
                expect(zf.getEntry("com/nexustools/mobile/Stub.class")).toBeNotNull()
                expect(zf.getEntry("module-info.class")).toBeNull()
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
