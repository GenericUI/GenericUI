package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionIncludedBuildJvmDependency
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.attributes.Attribute
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.jar.Attributes
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream
import java.util.jar.Manifest

/**
 * Gradle task (`packageGenericUiSwingDevelopmentJar` and `packageGenericUiSwingProductionJar`)
 * that packages the application's compiled JVM classes, processed resources, desktop icons,
 * all GenericUI Swing/Desktop/System/Common module classes, and all JVM runtime dependency
 * libraries (`kotlin-stdlib`, `kotlinx-coroutines-core-jvm`, `kotlinx-coroutines-swing`, LWJGL, etc.)
 * into a single self-contained, executable fat `.jar` in `build/dist/swing/<variant>/`.
 */
@DisableCachingByDefault(because = "Packages a self-contained executable Swing fat JAR from runtime configurations and compiled classes")
abstract class GenericUiPackageSwingJarTask : DefaultTask() {

    @get:Input
    @get:Optional
    abstract val swingEnabled: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val projectRootPath: Property<String>

    @get:Input
    @get:Optional
    abstract val baseName: Property<String>

    @get:Input
    @get:Optional
    abstract val appName: Property<String>

    @get:Input
    @get:Optional
    abstract val appVersion: Property<String>

    @get:Input
    @get:Optional
    abstract val gitHash: Property<String>

    @get:Input
    @get:Optional
    abstract val mainClass: Property<String>

    @get:Input
    @get:Optional
    abstract val generatedLauncherPackage: Property<String>

    @get:Input
    @get:Optional
    abstract val buildVariant: Property<String>

    @get:Input
    @get:Optional
    abstract val enabledGenericUiModulePaths: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val includedBuildRootPaths: ListProperty<String>

    @get:InputFile
    @get:Optional
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val bundledNativeLibrariesManifest: RegularFileProperty

    @get:Input
    @get:Optional
    abstract val jniLibsDirectories: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val includedBuildJvmDependencySpecs: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val requiredSwingRuntimeClasses: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val requireGenericUiRuntime: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val daemonProjectPath: Property<String>

    @get:Input
    @get:Optional
    abstract val daemonProjectRootPath: Property<String>

    @get:Input
    @get:Optional
    abstract val daemonId: Property<String>

    @get:Input
    @get:Optional
    abstract val daemonDisplayName: Property<String>

    @get:Input
    @get:Optional
    abstract val daemonExecutableName: Property<String>

    @get:Input
    @get:Optional
    abstract val daemonIpcEndpointName: Property<String>

    @get:Input
    @get:Optional
    abstract val daemonJvmMainClass: Property<String>

    @get:Input
    @get:Optional
    abstract val daemonAutoStartOnLogin: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val daemonEnableRemoteBridge: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val daemonEnableCursesAttach: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val daemonTrayIcon: Property<String>

    @get:Input
    @get:Optional
    abstract val daemonAssetsSpecs: ListProperty<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    init {
        group = GenericUiGradlePlugin.TASK_GROUP
        description = "Packages all classes, resources, GenericUI modules, and JVM runtime libraries into a single executable Swing fat JAR."
        notCompatibleWithConfigurationCache("Packages Swing fat JAR from runtime configurations and compiled classes")
        outputs.upToDateWhen { false }
        includedBuildJvmDependencySpecs.convention(emptyList())
        requiredSwingRuntimeClasses.convention(emptyList())
        requireGenericUiRuntime.convention(true)
        daemonAssetsSpecs.convention(emptyList())
    }

    @TaskAction
    fun packageSwingJar() {
        val outDir = outputDirectory.get().asFile
        outDir.mkdirs()

        if (swingEnabled.orNull == false) {
            return
        }

        val taskStartMs = System.currentTimeMillis()
        val buildDir = project.layout.buildDirectory.asFile.get()
        val rootDir = projectRootPath.orNull?.takeIf { it.isNotBlank() }?.let { File(it) } ?: project.projectDir
        val variant = buildVariant.orNull?.trim()?.ifEmpty { "development" } ?: "development"
        val resolvedBaseName = baseName.orNull?.trim()?.ifEmpty { project.name } ?: project.name
        val resolvedAppName = appName.orNull?.trim()?.ifEmpty { resolvedBaseName } ?: resolvedBaseName
        val resolvedVersion = appVersion.orNull?.trim()?.ifEmpty { "1.0.0" } ?: "1.0.0"
        val resolvedGitHash = gitHash.orNull?.trim().orEmpty()

        val workDir = File(buildDir, "intermediates/genericui_swing_jar/$variant")
        if (workDir.exists()) {
            workDir.deleteRecursively()
        }
        workDir.mkdirs()

        // 1. Collect the project's own compiled JVM classes & resources
        val appClassesJar = collectAppJvmClassesAndResourcesJar(buildDir, rootDir, workDir)

        // 2. Resolve Main-Class
        val resolvedMainClass = resolveEffectiveMainClass(buildDir, appClassesJar)

        // 3. Resolve all runtime JARs (composite GenericUI modules, local subprojects, and Maven libraries)
        val runtimeJars = resolveJvmRuntimeJars(project, workDir, rootDir)

        // 3b. Optional co-bundled JVM daemon classes, runtime JARs, bundle properties, and assets
        val coBundleDaemonPath = daemonProjectPath.orNull?.trim()?.takeIf { it.isNotEmpty() }
        val coBundleDaemonRoot = daemonProjectRootPath.orNull?.trim()?.takeIf { it.isNotEmpty() }?.let { File(it) }
        val daemonAdditionalJars = mutableListOf<File>()
        val additionalByteEntries = LinkedHashMap<String, ByteArray>()
        val extraRequiredClasses = mutableListOf<String>()
        val extraRequiredResources = mutableListOf<String>()
        val daemonAssetEntries = LinkedHashMap<String, File>()

        if (coBundleDaemonPath != null && coBundleDaemonRoot != null) {
            val daemonProj = project.rootProject.findProject(coBundleDaemonPath)
                ?: project.findProject(coBundleDaemonPath)
            val daemonBuildDir = daemonProj?.layout?.buildDirectory?.asFile?.orNull
                ?: File(coBundleDaemonRoot, "build")
            val daemonClassesJar = collectProjectJvmClassesAndResourcesJar(
                targetProject = daemonProj,
                targetProjectPath = coBundleDaemonPath,
                buildDir = daemonBuildDir,
                workDir = workDir,
                jarFileName = "daemon-jvm-classes-and-resources.jar",
                includeGenericUiHierarchicalResources = false
            )
            checkNoClassCollisions(appClassesJar, daemonClassesJar, coBundleDaemonPath)
            daemonAdditionalJars += daemonClassesJar
            if (daemonProj != null) {
                daemonAdditionalJars += resolveJvmRuntimeJars(daemonProj, workDir, coBundleDaemonRoot)
            }

            val resolvedDaemonMain = resolveEffectiveDaemonJvmMainClass(daemonClassesJar, daemonProj)
            extraRequiredClasses += resolvedDaemonMain
            extraRequiredResources += GenericUiDaemonCoBundler.JVM_BUNDLE_RESOURCE_PATH

            val resolvedDaemonId = daemonId.orNull?.trim()?.ifEmpty { "daemon" } ?: "daemon"
            val resolvedExecName = daemonExecutableName.orNull?.trim()?.ifEmpty { resolvedDaemonId } ?: resolvedDaemonId
            val resolvedDisplayName = daemonDisplayName.orNull?.trim()?.ifEmpty { "Daemon" } ?: "Daemon"
            val resolvedEndpoint = daemonIpcEndpointName.orNull?.trim()?.ifEmpty { resolvedDaemonId } ?: resolvedDaemonId
            val bundlePropsText = GenericUiDaemonCoBundler.renderJvmBundleProperties(
                resolvedDaemonId = resolvedDaemonId,
                resolvedDisplayName = resolvedDisplayName,
                sourceProject = coBundleDaemonPath,
                execName = resolvedExecName,
                jvmMainClass = resolvedDaemonMain,
                autostart = daemonAutoStartOnLogin.getOrElse(false),
                resolvedEndpoint = resolvedEndpoint,
                remoteEnabled = daemonEnableRemoteBridge.getOrElse(false),
                cursesEnabled = daemonEnableCursesAttach.getOrElse(true),
                tray = daemonTrayIcon.orNull?.trim().orEmpty()
            )
            additionalByteEntries[GenericUiDaemonCoBundler.JVM_BUNDLE_RESOURCE_PATH] =
                bundlePropsText.toByteArray(StandardCharsets.UTF_8)

            val parsedAssets = GenericUiDaemonGuiExtensionSpec.parseDaemonAssets(
                daemonAssetsSpecs.getOrElse(emptyList()).joinToString("\n")
            )
            for (asset in parsedAssets) {
                val srcDir = File(asset.sourceRelativePath).let { f ->
                    if (f.isAbsolute) f else File(coBundleDaemonRoot, f.path)
                }
                if (!srcDir.exists()) {
                    throw GradleException(
                        "Configured daemonAssets source directory does not exist: '${srcDir.absolutePath}'."
                    )
                }
                val prefix = asset.distRelativePath.trim().trim('/')
                if (srcDir.isDirectory) {
                    srcDir.walkTopDown().filter { it.isFile }.forEach { f ->
                        val rel = f.relativeTo(srcDir).invariantSeparatorsPath.trimStart('/')
                        val entryName = if (prefix.isEmpty()) rel else "$prefix/$rel"
                        daemonAssetEntries.putIfAbsent(entryName, f)
                    }
                } else {
                    val entryName = if (prefix.isEmpty()) srcDir.name else "$prefix/${srcDir.name}"
                    daemonAssetEntries.putIfAbsent(entryName, srcDir)
                }
            }
        }

        // 4. Clean output directory so only the single executable fat JAR remains
        outDir.listFiles()?.forEach { child ->
            try {
                if (child.isDirectory) {
                    child.deleteRecursively()
                } else {
                    child.delete()
                }
            } catch (_: Throwable) {
                // Ignore stale output cleanup failures.
            }
        }

        val jarFileName = "$resolvedBaseName-$variant.jar"
        val finalJar = File(outDir, jarFileName)

        // 5. Merge app classes/resources + daemon classes + runtime JARs + bundled JNI libraries into a single executable fat JAR
        val allInputJars = deduplicateJarFiles(
            buildList {
                add(appClassesJar)
                addAll(daemonAdditionalJars)
                addAll(runtimeJars)
            }
        )
        val nativeJarEntries = collectBundledNativeEntries(buildDir, rootDir)
        val combinedFileEntries = LinkedHashMap<String, File>().apply {
            putAll(nativeJarEntries)
            putAll(daemonAssetEntries)
        }
        buildFatSwingJar(
            inputJars = allInputJars,
            mainClass = resolvedMainClass,
            appTitle = resolvedAppName,
            appVersion = resolvedVersion,
            gitHash = resolvedGitHash,
            outputJarFile = finalJar,
            additionalEntries = combinedFileEntries,
            additionalByteEntries = additionalByteEntries
        )

        val finishedMs = System.currentTimeMillis().coerceAtLeast(taskStartMs)
        finalJar.setLastModified(finishedMs)

        // 6. Verify that the fat JAR contains Main-Class, GenericUI Swing runtime classes, contributor runtime classes, and Kotlin stdlib
        val activeExtPaths = enabledGenericUiModulePaths.orNull.orEmpty()
            .map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val parsedIncludedDeps = includedBuildJvmDependencySpecs.getOrElse(emptyList())
            .mapNotNull { ExtensionIncludedBuildJvmDependency.fromJsonString(it) }
        val contributorRequiredClasses = (
            requiredSwingRuntimeClasses.getOrElse(emptyList()) +
                parsedIncludedDeps.flatMap { it.requiredClasses } +
                GenericUiExtensionContributorRegistry.collectRequiredSwingRuntimeClasses(activeExtPaths, rootDir) +
                extraRequiredClasses
            ).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        verifySwingFatJar(
            jarFile = finalJar,
            expectedMainClass = resolvedMainClass,
            requireGenericUiRuntimeClasses = requireGenericUiRuntime.getOrElse(true),
            requiredCustomClasses = contributorRequiredClasses,
            requiredResources = extraRequiredResources
        )
        if (coBundleDaemonPath != null) {
            verifyNoNativeDaemonInJvmDist(outDir, finalJar)
        }
    }

    private fun collectAppJvmClassesAndResourcesJar(
        buildDir: File,
        rootDir: File,
        workDir: File
    ): File = collectProjectJvmClassesAndResourcesJar(
        targetProject = project,
        targetProjectPath = project.path,
        buildDir = buildDir,
        workDir = workDir,
        jarFileName = "app-jvm-classes-and-resources.jar",
        includeGenericUiHierarchicalResources = true
    )

    private fun collectProjectJvmClassesAndResourcesJar(
        targetProject: Project?,
        targetProjectPath: String,
        buildDir: File,
        workDir: File,
        jarFileName: String,
        includeGenericUiHierarchicalResources: Boolean
    ): File {
        val outJar = File(workDir, jarFileName)
        val seenEntries = HashSet<String>()
        var classCount = 0

        val classDirs = listOf(
            File(buildDir, "classes/kotlin/jvm/main"),
            File(buildDir, "classes/java/jvmMain"),
            File(buildDir, "classes/kotlin/main"),
            File(buildDir, "classes/java/main")
        ).filter { it.isDirectory }

        val hierarchicalResDir = File(buildDir, "generated/genericui/resources/backends/web")
        val resourceDirs = buildList {
            if (includeGenericUiHierarchicalResources) {
                add(hierarchicalResDir)
                add(File(buildDir, "generated/genericui/desktop-resources/runtime-assets"))
            }
            add(File(buildDir, "processedResources/jvm/main"))
            add(File(buildDir, "resources/main"))
        }.filter { it.isDirectory }

        JarOutputStream(BufferedOutputStream(FileOutputStream(outJar))).use { jos ->
            for (dir in classDirs) {
                dir.walkTopDown().filter { it.isFile }.forEach { file ->
                    val relPath = file.relativeTo(dir).invariantSeparatorsPath.trimStart('/')
                    if (relPath.isNotEmpty() &&
                        !relPath.startsWith("META-INF/versions/") &&
                        !relPath.endsWith("module-info.class") &&
                        seenEntries.add(relPath)
                    ) {
                        jos.putNextEntry(JarEntry(relPath))
                        file.inputStream().buffered().use { it.copyTo(jos) }
                        jos.closeEntry()
                        if (relPath.endsWith(".class")) {
                            classCount++
                        }
                    }
                }
            }

            if (classCount == 0) {
                // Fallback to build/libs/<project>-jvm*.jar if classes dir was not populated directly
                val libsDir = File(buildDir, "libs")
                val candidateLibJars = libsDir.listFiles()
                    ?.filter { f ->
                        f.isFile &&
                            f.extension.equals("jar", ignoreCase = true) &&
                            !f.name.endsWith("-sources.jar", ignoreCase = true) &&
                            !f.name.endsWith("-javadoc.jar", ignoreCase = true) &&
                            !f.name.endsWith("-metadata.jar", ignoreCase = true)
                    }
                    ?.sortedByDescending { it.lastModified() }
                    .orEmpty()
                for (jarFile in candidateLibJars) {
                    try {
                        JarFile(jarFile).use { jf ->
                            val entries = jf.entries()
                            while (entries.hasMoreElements()) {
                                val entry = entries.nextElement()
                                if (entry.isDirectory) continue
                                val name = entry.name.trimStart('/')
                                if (name.isEmpty() ||
                                    name.equals("META-INF/MANIFEST.MF", ignoreCase = true) ||
                                    name.startsWith("META-INF/versions/") ||
                                    name.endsWith("module-info.class") ||
                                    !seenEntries.add(name)
                                ) {
                                    continue
                                }
                                jos.putNextEntry(JarEntry(name))
                                jf.getInputStream(entry).use { it.copyTo(jos) }
                                jos.closeEntry()
                                if (name.endsWith(".class")) {
                                    classCount++
                                }
                            }
                        }
                    } catch (_: Throwable) {
                        // Ignore unreadable or corrupt intermediate library JARs.
                    }
                }
            }

            for (resDir in resourceDirs) {
                val isHierarchicalStagingDir = includeGenericUiHierarchicalResources && resDir == hierarchicalResDir
                resDir.walkTopDown().filter { it.isFile }.forEach { file ->
                    val relPath = file.relativeTo(resDir).invariantSeparatorsPath.trimStart('/')
                    if (isHierarchicalStagingDir && (
                            relPath.startsWith("assets/") ||
                                relPath in setOf("genericui-resources.json", "genericui-resource-vars.css")
                            )
                    ) {
                        return@forEach
                    }
                    if (relPath.isNotEmpty() &&
                        !relPath.equals("META-INF/MANIFEST.MF", ignoreCase = true) &&
                        seenEntries.add(relPath)
                    ) {
                        jos.putNextEntry(JarEntry(relPath))
                        file.inputStream().buffered().use { it.copyTo(jos) }
                        jos.closeEntry()
                    }
                }
            }
        }

        if (classCount == 0) {
            throw GradleException(
                "No compiled JVM .class files found for project '$targetProjectPath' in " +
                    "${File(buildDir, "classes/kotlin/jvm/main").absolutePath}. " +
                    "Ensure 'compileKotlinJvm' succeeded."
            )
        }
        return outJar
    }

    private fun checkNoClassCollisions(appJar: File, daemonJar: File, daemonPath: String) {
        val appClasses = HashSet<String>()
        JarFile(appJar).use { jf ->
            val entries = jf.entries()
            while (entries.hasMoreElements()) {
                val e = entries.nextElement()
                if (!e.isDirectory && e.name.endsWith(".class")) {
                    appClasses.add(e.name.trimStart('/'))
                }
            }
        }
        JarFile(daemonJar).use { jf ->
            val entries = jf.entries()
            while (entries.hasMoreElements()) {
                val e = entries.nextElement()
                val name = e.name.trimStart('/')
                if (!e.isDirectory && name.endsWith(".class") && name in appClasses) {
                    throw GradleException(
                        "Co-bundled daemon '$daemonPath' defines duplicate class '$name' already present in '${project.path}'."
                    )
                }
            }
        }
    }

    private fun resolveEffectiveDaemonJvmMainClass(daemonClassesJar: File, daemonProj: Project?): String {
        val explicit = daemonJvmMainClass.orNull?.trim()?.takeIf { it.isNotEmpty() }
        if (explicit != null) return explicit

        val derived = if (daemonProj != null) {
            GenericUiDaemonNativeCoBundleWiring.resolveDefaultJvmMainClassFromDaemonProject(daemonProj)
        } else {
            "MainKt"
        }
        val derivedEntry = "${derived.replace('.', '/')}.class"
        val mainCandidates = mutableListOf<String>()
        JarFile(daemonClassesJar).use { jf ->
            if (jf.getEntry(derivedEntry) != null) {
                return derived
            }
            val entries = jf.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory || !entry.name.endsWith(".class")) continue
                val bytes = jf.getInputStream(entry).use { it.readBytes() }
                if (hasPublicStaticMainMethod(bytes)) {
                    mainCandidates += entry.name.trimStart('/').removeSuffix(".class").replace('/', '.')
                }
            }
        }
        val expectedPkg = derived.substringBeforeLast('.', missingDelimiterValue = "")
        return mainCandidates.firstOrNull { expectedPkg.isNotEmpty() && it.startsWith("$expectedPkg.") }
            ?: mainCandidates.firstOrNull()
            ?: derived
    }

    private fun hasPublicStaticMainMethod(classBytes: ByteArray): Boolean {
        return try {
            DataInputStream(ByteArrayInputStream(classBytes)).use { dis ->
                if (dis.readInt() != 0xCAFEBABE.toInt()) return false
                dis.readUnsignedShort() // minor
                dis.readUnsignedShort() // major
                val cpCount = dis.readUnsignedShort()
                val utf8Pool = arrayOfNulls<String>(cpCount)
                var i = 1
                while (i < cpCount) {
                    when (val tag = dis.readUnsignedByte()) {
                        1 -> utf8Pool[i] = dis.readUTF()
                        3, 4 -> dis.skipBytes(4)
                        5, 6 -> {
                            dis.skipBytes(8)
                            i++ // long/double occupy 2 slots
                        }
                        7, 8, 16, 19, 20 -> dis.skipBytes(2)
                        9, 10, 11, 12, 17, 18 -> dis.skipBytes(4)
                        15 -> dis.skipBytes(3)
                        else -> return false
                    }
                    i++
                }
                dis.readUnsignedShort() // access_flags
                dis.readUnsignedShort() // this_class
                dis.readUnsignedShort() // super_class
                val ifacesCount = dis.readUnsignedShort()
                dis.skipBytes(ifacesCount * 2)

                fun skipMembers() {
                    val count = dis.readUnsignedShort()
                    repeat(count) {
                        dis.readUnsignedShort() // access
                        dis.readUnsignedShort() // name
                        dis.readUnsignedShort() // desc
                        val attrs = dis.readUnsignedShort()
                        repeat(attrs) {
                            dis.readUnsignedShort() // attr name
                            val len = dis.readInt()
                            dis.skipBytes(len)
                        }
                    }
                }
                skipMembers() // fields

                val methodsCount = dis.readUnsignedShort()
                repeat(methodsCount) {
                    val access = dis.readUnsignedShort()
                    val nameIdx = dis.readUnsignedShort()
                    val descIdx = dis.readUnsignedShort()
                    val attrs = dis.readUnsignedShort()
                    repeat(attrs) {
                        dis.readUnsignedShort()
                        val len = dis.readInt()
                        dis.skipBytes(len)
                    }
                    if ((access and 0x0009) == 0x0009 &&
                        utf8Pool.getOrNull(nameIdx) == "main" &&
                        utf8Pool.getOrNull(descIdx) == "([Ljava/lang/String;)V"
                    ) {
                        return true
                    }
                }
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun deduplicateJarFiles(jars: List<File>): List<File> {
        val result = mutableListOf<File>()
        val seenCanonical = HashSet<String>()
        for (file in jars) {
            if (!file.isFile || file.length() == 0L) continue
            val canonical = try {
                file.canonicalPath
            } catch (_: Throwable) {
                file.absolutePath
            }
            if (seenCanonical.add(canonical)) {
                result.add(file)
            }
        }
        return result
    }

    private fun verifyNoNativeDaemonInJvmDist(outDir: File, finalJar: File) {
        outDir.listFiles()?.forEach { child ->
            if (child != finalJar) {
                throw GradleException(
                    "JVM dist packaging verification failed: unexpected file '${child.absolutePath}' next to single JAR '${finalJar.name}'."
                )
            }
        }
        JarFile(finalJar).use { jf ->
            val entries = jf.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val name = entry.name.trimStart('/')
                if (name.startsWith("META-INF/native/")) {
                    val fileName = name.substringAfterLast('/')
                    if (GenericUiBuildNativeSharedLibsTask.isManagedSharedLibraryFileName(fileName)) {
                        throw GradleException(
                            "JVM dist packaging verification failed: native KNode/GenericUI shared library '$name' must not be packaged in JVM fat JAR '${finalJar.absolutePath}'."
                        )
                    }
                }
            }
        }
    }

    internal fun resolveEffectiveMainClass(buildDir: File, appClassesJar: File): String {
        val presentClassEntries = HashSet<String>()
        if (appClassesJar.isFile && appClassesJar.length() > 0L) {
            try {
                JarFile(appClassesJar).use { jf ->
                    val entries = jf.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        if (!entry.isDirectory && entry.name.endsWith(".class")) {
                            presentClassEntries.add(entry.name.trimStart('/'))
                        }
                    }
                }
            } catch (_: Throwable) {
                // Ignore corrupt appClassesJar inspection errors.
            }
        }

        val candidates = LinkedHashSet<String>()
        generatedLauncherPackage.orNull?.trim()?.takeIf { it.isNotEmpty() }?.let { pkg ->
            candidates.add("$pkg.GeneratedSwingMain")
        }
        mainClass.orNull?.trim()?.takeIf { it.isNotEmpty() }?.let { configured ->
            candidates.add(configured)
        }

        // First pick any candidate that exists in presentClassEntries
        for (candidate in candidates) {
            if ("${candidate.replace('.', '/')}.class" in presentClassEntries) {
                return candidate
            }
        }

        // Next scan presentClassEntries for **/GeneratedSwingMain.class
        val discoveredSwingMain = presentClassEntries
            .firstOrNull { it.endsWith("/GeneratedSwingMain.class") || it == "GeneratedSwingMain.class" }
            ?.removeSuffix(".class")
            ?.replace('/', '.')
        if (!discoveredSwingMain.isNullOrEmpty()) {
            return discoveredSwingMain
        }

        // Next scan buildDir/classes/kotlin/jvm/main for any GeneratedSwingMain.class
        val jvmClassesDir = File(buildDir, "classes/kotlin/jvm/main")
        if (jvmClassesDir.isDirectory) {
            val found = jvmClassesDir.walkTopDown()
                .firstOrNull { it.isFile && it.name == "GeneratedSwingMain.class" }
            if (found != null) {
                return found.relativeTo(jvmClassesDir)
                    .invariantSeparatorsPath
                    .trimStart('/')
                    .removeSuffix(".class")
                    .replace('/', '.')
            }
        }

        return candidates.firstOrNull() ?: "com.nexustools.genericui.generated.GeneratedSwingMain"
    }

    private fun resolveJvmRuntimeJars(
        workDir: File,
        rootDir: File
    ): List<File> = resolveJvmRuntimeJars(project, workDir, rootDir)

    private fun resolveJvmRuntimeJars(
        targetProject: Project,
        workDir: File,
        rootDir: File
    ): List<File> {
        val candidateConfigNames = listOf(
            "jvmRuntimeClasspath",
            "jvmCompileClasspath",
            "runtimeClasspath",
            "compileClasspath"
        )
        val resolvableConfigs = candidateConfigNames
            .mapNotNull { targetProject.configurations.findByName(it) }
            .filter { it.isCanBeResolved }

        val rawFiles = LinkedHashSet<File>()
        val moduleCoords = LinkedHashSet<String>()
        val projectModulePaths = LinkedHashSet<String>()
        projectModulePaths.addAll(enabledGenericUiModulePaths.orNull.orEmpty())

        val activeExtPaths = projectModulePaths.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val configuredIncludedDeps = buildMap {
            for (specJson in includedBuildJvmDependencySpecs.getOrElse(emptyList())) {
                ExtensionIncludedBuildJvmDependency.fromJsonString(specJson)?.let { dep ->
                    put("${dep.buildName}:${dep.mavenGroup}", dep)
                }
            }
            for (dep in GenericUiExtensionContributorRegistry.collectIncludedBuildJvmDependencies(activeExtPaths, rootDir)) {
                putIfAbsent("${dep.buildName}:${dep.mavenGroup}", dep)
            }
        }
        val allKnownIncludedDeps = buildMap {
            putAll(configuredIncludedDeps)
            for (contributor in GenericUiExtensionContributorRegistry.allContributors(rootDir)) {
                for (dep in contributor.includedBuildJvmDependencies) {
                    putIfAbsent("${dep.buildName}:${dep.mavenGroup}", dep)
                }
            }
        }.values.toList()
        val requestedBuildModules = LinkedHashMap<ExtensionIncludedBuildJvmDependency, LinkedHashSet<String>>()
        for (dep in configuredIncludedDeps.values) {
            val target = requestedBuildModules.getOrPut(dep) { linkedSetOf() }
            target.addAll(dep.modulePaths.map { it.trim().trim(':') }.filter { it.isNotEmpty() })
        }

        val artifactTypeAttr = Attribute.of("artifactType", String::class.java)
        for (cfg in resolvableConfigs) {
            try {
                cfg.incoming.artifactView {
                    lenient(true)
                }.files.forEach { file ->
                    if (file.isFile && file.extension.equals("jar", ignoreCase = true)) {
                        rawFiles.add(file)
                    }
                }
            } catch (_: Throwable) {
                // Ignore unresolvable artifact views.
            }
            try {
                cfg.incoming.artifactView {
                    lenient(true)
                    attributes {
                        attribute(artifactTypeAttr, "jar")
                    }
                }.files.forEach { file ->
                    if (file.isFile && file.extension.equals("jar", ignoreCase = true)) {
                        rawFiles.add(file)
                    }
                }
            } catch (_: Throwable) {
                // Ignore unresolvable JAR artifact views.
            }
            try {
                cfg.incoming.resolutionResult.allComponents.forEach { comp ->
                    when (val id = comp.id) {
                        is ModuleComponentIdentifier -> {
                            if (id.group.isNotBlank() && id.module.isNotBlank() && id.version.isNotBlank()) {
                                val matchedIncluded = allKnownIncludedDeps.firstOrNull { it.mavenGroup == id.group }
                                when {
                                    matchedIncluded != null -> {
                                        val modName = id.module.trim()
                                        if (modName.isNotEmpty()) {
                                            requestedBuildModules.getOrPut(matchedIncluded) { linkedSetOf() }.add(modName)
                                        }
                                    }
                                    id.group.startsWith("com.nexustools.genericui") -> {
                                        mapGenericUiMavenToModulePath(id.group, id.module)?.let { projectModulePaths.add(it) }
                                    }
                                    else -> {
                                        moduleCoords.add("${id.group}:${id.module}:${id.version}")
                                    }
                                }
                            }
                        }
                        is ProjectComponentIdentifier -> {
                            val projPath = id.projectPath.trim()
                            val buildPath = try {
                                id.build.buildPath.trim()
                            } catch (_: Throwable) {
                                ""
                            }
                            val matchedByBuild = allKnownIncludedDeps.firstOrNull { dep ->
                                val b = ":${dep.buildName}"
                                buildPath == b || buildPath.endsWith(b)
                            }
                            val matchedByPrefix = matchedByBuild ?: allKnownIncludedDeps.firstOrNull { dep ->
                                projPath.startsWith(":${dep.buildName}:")
                            }
                            when {
                                matchedByBuild != null -> {
                                    val modName = projPath.trim(':')
                                    if (modName.isNotEmpty()) {
                                        requestedBuildModules.getOrPut(matchedByBuild) { linkedSetOf() }.add(modName)
                                    }
                                }
                                matchedByPrefix != null -> {
                                    val modName = projPath.removePrefix(":${matchedByPrefix.buildName}:").trim(':')
                                    if (modName.isNotEmpty()) {
                                        requestedBuildModules.getOrPut(matchedByPrefix) { linkedSetOf() }.add(modName)
                                    }
                                }
                                projPath.isNotEmpty() -> {
                                    projectModulePaths.add(projPath)
                                }
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
                // Ignore incomplete resolution graphs.
            }
        }

        // Resolve composite-build (includeBuild("lib/GenericUI") / includeBuild("../../..")) and local subproject JVM classes/JARs
        val moduleJarsDir = File(workDir, "module-jars").apply { mkdirs() }
        val compositeModuleJars = resolveModuleJvmClassesJars(
            modulePaths = projectModulePaths,
            rootDir = rootDir,
            moduleJarsDir = moduleJarsDir
        )
        rawFiles.addAll(compositeModuleJars)

        for ((dep, moduleNames) in requestedBuildModules) {
            if (moduleNames.isNotEmpty()) {
                rawFiles.addAll(
                    resolveIncludedBuildJvmClassesJars(
                        dependency = dep,
                        moduleNames = moduleNames,
                        rootDir = rootDir,
                        moduleJarsDir = moduleJarsDir
                    )
                )
            }
        }

        if (moduleCoords.isNotEmpty()) {
            try {
                val deps = moduleCoords.map { coord -> targetProject.dependencies.create(coord) }.toTypedArray()
                val detached = targetProject.configurations.detachedConfiguration(*deps)
                detached.isTransitive = false
                detached.incoming.artifactView {
                    lenient(true)
                }.files.forEach { file ->
                    if (file.isFile && file.extension.equals("jar", ignoreCase = true)) {
                        rawFiles.add(file)
                    }
                }
            } catch (_: Throwable) {
                // Ignore offline or missing detached dependency downloads.
            }
        }

        val jarFiles = mutableListOf<File>()
        val seenCanonical = HashSet<String>()

        for (file in rawFiles) {
            if (!file.isFile || file.length() == 0L) continue
            if (!file.extension.equals("jar", ignoreCase = true)) continue
            if (file.name.endsWith("-sources.jar", ignoreCase = true) ||
                file.name.endsWith("-javadoc.jar", ignoreCase = true) ||
                file.name.endsWith("-metadata.jar", ignoreCase = true)
            ) {
                continue
            }
            val canonical = try {
                file.canonicalPath
            } catch (_: Throwable) {
                file.absolutePath
            }
            if (seenCanonical.add(canonical)) {
                jarFiles.add(file)
            }
        }

        return jarFiles
    }

    private fun mapGenericUiMavenToModulePath(group: String, module: String): String? {
        return when {
            group == "com.nexustools.genericui" -> ":$module"
            group.startsWith("com.nexustools.genericui.") -> {
                val subGroup = group.removePrefix("com.nexustools.genericui.").replace('.', ':')
                ":$subGroup:$module"
            }
            else -> null
        }
    }

    internal fun resolveModuleJvmClassesJars(
        modulePaths: Collection<String>,
        rootDir: File,
        moduleJarsDir: File
    ): List<File> {
        val candidateGenericUiRoots = LinkedHashSet<File>()
        fun addIfGenericUiRoot(dir: File?) {
            if (dir != null &&
                dir.isDirectory &&
                (
                    File(dir, "desktop/build.gradle.kts").isFile ||
                        File(dir, "extensions").isDirectory ||
                        dir.name.equals("GenericUI", ignoreCase = true)
                    )
            ) {
                candidateGenericUiRoots.add(dir)
            }
        }
        includedBuildRootPaths.orNull.orEmpty().forEach { path ->
            val f = File(path)
            addIfGenericUiRoot(f)
            addIfGenericUiRoot(File(f, "lib/GenericUI"))
        }
        try {
            project.gradle.includedBuilds.forEach { ib ->
                addIfGenericUiRoot(ib.projectDir)
                addIfGenericUiRoot(File(ib.projectDir, "lib/GenericUI"))
            }
        } catch (_: Throwable) {
            // Ignore composite builds without projectDir metadata.
        }
        listOfNotNull(
            File(project.rootProject.projectDir, "lib/GenericUI"),
            File(rootDir, "lib/GenericUI"),
            rootDir.parentFile?.let { File(it, "lib/GenericUI") },
            project.rootProject.projectDir.parentFile?.let { File(it, "GenericUI") },
            rootDir.parentFile?.parentFile?.parentFile?.takeIf { File(it, "desktop/build.gradle.kts").isFile }
        ).forEach { dir ->
            if (dir.isDirectory) candidateGenericUiRoots.add(dir)
        }
        if (project.rootProject.name.equals("GenericUI", ignoreCase = true) ||
            File(project.rootProject.projectDir, "desktop/build.gradle.kts").isFile
        ) {
            candidateGenericUiRoots.add(project.rootProject.projectDir)
        }

        val resolvedModuleDirs = LinkedHashMap<String, Pair<String, File>>()
        val currentProjectCanonical = try {
            project.projectDir.canonicalPath
        } catch (_: Throwable) {
            project.projectDir.absolutePath
        }

        for (rawPath in modulePaths) {
            val trimmed = rawPath.trim()
            if (trimmed.isEmpty() || trimmed == ":") continue
            val normalizedPath = when {
                trimmed.startsWith(":GenericUI:") -> ":" + trimmed.removePrefix(":GenericUI:")
                trimmed.startsWith("GenericUI:") -> ":" + trimmed.removePrefix("GenericUI:")
                trimmed.startsWith(":") -> trimmed
                else -> ":$trimmed"
            }

            val candidateDirs = mutableListOf<File>()
            try {
                project.rootProject.findProject(trimmed)?.projectDir?.let { candidateDirs.add(it) }
                if (normalizedPath != trimmed) {
                    project.rootProject.findProject(normalizedPath)?.projectDir?.let { candidateDirs.add(it) }
                }
            } catch (_: Throwable) {
                // Ignore cross-build lookup failures.
            }
            val relSubPath = normalizedPath.removePrefix(":").replace(':', '/')
            if (relSubPath.isNotEmpty()) {
                for (genericUiRoot in candidateGenericUiRoots) {
                    candidateDirs.add(File(genericUiRoot, relSubPath))
                }
                candidateDirs.add(File(project.rootProject.projectDir, relSubPath))
            }

            for (dir in candidateDirs) {
                if (!dir.isDirectory) continue
                val canonical = try {
                    dir.canonicalPath
                } catch (_: Throwable) {
                    dir.absolutePath
                }
                if (canonical == currentProjectCanonical) continue
                resolvedModuleDirs.putIfAbsent(canonical, normalizedPath to dir)
            }
        }

        val collectedJars = mutableListOf<File>()
        for ((_, pathAndDir) in resolvedModuleDirs) {
            val (modPath, modDir) = pathAndDir
            val jars = collectModuleJvmClassesJarsFromDir(modDir, modPath, moduleJarsDir)
            collectedJars.addAll(jars)
        }
        return collectedJars
    }

    internal fun resolveIncludedBuildJvmClassesJars(
        dependency: ExtensionIncludedBuildJvmDependency,
        moduleNames: Collection<String>,
        rootDir: File,
        moduleJarsDir: File
    ): List<File> {
        val candidateRoots = LinkedHashSet<File>()
        val probeSubdirs = dependency.modulePaths
            .map { "${it.trim().trim(':').replace(':', '/')}/build.gradle.kts" }
            .filter { it.isNotEmpty() }
        fun addIfMatchingRoot(dir: File?) {
            if (dir != null && dir.isDirectory &&
                (probeSubdirs.isEmpty() || probeSubdirs.all { File(dir, it).isFile })
            ) {
                candidateRoots.add(dir)
            }
        }
        val relSubdir = dependency.relativeBuildSubdir?.trim('/')?.takeIf { it.isNotEmpty() }
        includedBuildRootPaths.orNull.orEmpty().forEach { path ->
            val f = File(path)
            addIfMatchingRoot(f)
            if (relSubdir != null) addIfMatchingRoot(File(f, relSubdir))
        }
        try {
            project.gradle.includedBuilds.forEach { ib ->
                addIfMatchingRoot(ib.projectDir)
                if (relSubdir != null) addIfMatchingRoot(File(ib.projectDir, relSubdir))
            }
        } catch (_: Throwable) {
            // Ignore composite builds without projectDir metadata.
        }
        if (relSubdir != null) {
            listOfNotNull(
                File(project.rootProject.projectDir, relSubdir),
                File(rootDir, relSubdir),
                File(project.rootProject.projectDir, "lib/GenericUI/$relSubdir"),
                File(rootDir, "lib/GenericUI/$relSubdir"),
                rootDir.parentFile?.let { File(it, relSubdir) },
                project.rootProject.projectDir.parentFile?.let { File(it, "GenericUI/$relSubdir") }
            ).forEach { addIfMatchingRoot(it) }
        }

        val resolvedModuleDirs = LinkedHashMap<String, Pair<String, File>>()
        val currentProjectCanonical = try {
            project.projectDir.canonicalPath
        } catch (_: Throwable) {
            project.projectDir.absolutePath
        }
        val labelPrefix = dependency.buildName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        for (rawMod in moduleNames) {
            val cleanMod = rawMod.trim().trim(':').ifEmpty { continue }
            val candidateDirs = mutableListOf<File>()
            try {
                project.rootProject.findProject(":${dependency.buildName}:$cleanMod")?.projectDir?.let { candidateDirs.add(it) }
            } catch (_: Throwable) {
                // Ignore cross-build lookup failures.
            }
            val relSub = cleanMod.replace(':', '/')
            for (candRoot in candidateRoots) {
                candidateDirs.add(File(candRoot, relSub))
            }
            for (dir in candidateDirs) {
                if (!dir.isDirectory) continue
                val canonical = try {
                    dir.canonicalPath
                } catch (_: Throwable) {
                    dir.absolutePath
                }
                if (canonical == currentProjectCanonical) continue
                resolvedModuleDirs.putIfAbsent(canonical, "$labelPrefix-$cleanMod" to dir)
            }
        }

        val collectedJars = mutableListOf<File>()
        for ((_, pathAndDir) in resolvedModuleDirs) {
            val (modLabel, modDir) = pathAndDir
            collectedJars.addAll(collectModuleJvmClassesJarsFromDir(modDir, modLabel, moduleJarsDir))
        }
        return collectedJars
    }

    private fun collectModuleJvmClassesJarsFromDir(
        moduleDir: File,
        modulePath: String,
        moduleJarsDir: File
    ): List<File> {
        val modBuildDir = File(moduleDir, "build")
        if (!modBuildDir.isDirectory) return emptyList()

        val foundJars = mutableListOf<File>()

        val classDirs = listOf(
            File(modBuildDir, "classes/kotlin/jvm/main"),
            File(modBuildDir, "classes/java/jvmMain"),
            File(modBuildDir, "classes/kotlin/main"),
            File(modBuildDir, "classes/java/main")
        ).filter { it.isDirectory }

        val resDirs = listOf(
            File(modBuildDir, "processedResources/jvm/main"),
            File(modBuildDir, "resources/main"),
            File(moduleDir, "src/jvmMain/resources"),
            File(moduleDir, "src/swingMain/resources"),
            File(moduleDir, "src/commonMain/resources")
        ).filter { it.isDirectory }

        if (classDirs.isNotEmpty()) {
            val safeName = modulePath.trim(':').replace(':', '-').ifEmpty { moduleDir.name }
            var packagedJar = File(moduleJarsDir, "$safeName-jvm-classes.jar")
            var suffix = 1
            while (packagedJar.exists()) {
                packagedJar = File(moduleJarsDir, "$safeName-jvm-classes-$suffix.jar")
                suffix++
            }
            val seenEntries = HashSet<String>()
            var count = 0
            JarOutputStream(BufferedOutputStream(FileOutputStream(packagedJar))).use { jos ->
                for (dir in classDirs) {
                    dir.walkTopDown().filter { it.isFile }.forEach { file ->
                        val relPath = file.relativeTo(dir).invariantSeparatorsPath.trimStart('/')
                        if (relPath.isNotEmpty() &&
                            !relPath.startsWith("META-INF/versions/") &&
                            !relPath.endsWith("module-info.class") &&
                            seenEntries.add(relPath)
                        ) {
                            jos.putNextEntry(JarEntry(relPath))
                            file.inputStream().buffered().use { it.copyTo(jos) }
                            jos.closeEntry()
                            if (relPath.endsWith(".class")) count++
                        }
                    }
                }
                for (rDir in resDirs) {
                    rDir.walkTopDown().filter { it.isFile }.forEach { file ->
                        val relPath = file.relativeTo(rDir).invariantSeparatorsPath.trimStart('/')
                        if (relPath.isNotEmpty() &&
                            !relPath.equals("META-INF/MANIFEST.MF", ignoreCase = true) &&
                            seenEntries.add(relPath)
                        ) {
                            jos.putNextEntry(JarEntry(relPath))
                            file.inputStream().buffered().use { it.copyTo(jos) }
                            jos.closeEntry()
                        }
                    }
                }
            }
            if (count > 0 && packagedJar.isFile && packagedJar.length() > 0L) {
                foundJars.add(packagedJar)
            }
        }

        val libsDir = File(modBuildDir, "libs")
        if (libsDir.isDirectory) {
            libsDir.listFiles()
                ?.filter { f ->
                    f.isFile &&
                        f.extension.equals("jar", ignoreCase = true) &&
                        f.length() > 0L &&
                        !f.name.endsWith("-sources.jar", ignoreCase = true) &&
                        !f.name.endsWith("-javadoc.jar", ignoreCase = true) &&
                        !f.name.endsWith("-metadata.jar", ignoreCase = true)
                }
                ?.sortedByDescending { it.lastModified() }
                ?.forEach { foundJars.add(it) }
        }

        return foundJars
    }

    internal fun collectBundledNativeEntries(buildDir: File, rootDir: File): Map<String, File> {
        val entries = LinkedHashMap<String, File>()
        val manifest = bundledNativeLibrariesManifest.orNull?.asFile
            ?: File(buildDir, "intermediates/genericui_jni/host-bundle-manifest.txt")
        if (manifest.isFile) {
            for (line in manifest.readLines(StandardCharsets.UTF_8)) {
                val parts = line.split('\t')
                if (parts.size < 3) continue
                val osArch = parts[0].trim()
                val file = File(parts[1].trim())
                val bundle = parts[2].trim().toBooleanStrictOrNull() ?: true
                if (bundle && osArch.isNotEmpty() && file.isFile) {
                    entries.putIfAbsent("META-INF/native/$osArch/${file.name}", file)
                }
            }
        }
        val nativeDirPattern = Regex("^(windows|macos|linux)-(x86_64|aarch64|x86|arm)$")
        for (rawDir in jniLibsDirectories.orNull.orEmpty()) {
            val baseDir = File(rawDir).let { if (it.isAbsolute) it else File(rootDir, it.path) }
            if (!baseDir.isDirectory) continue
            baseDir.listFiles()?.filter { it.isDirectory && nativeDirPattern.matches(it.name) }?.forEach { osArchDir ->
                osArchDir.listFiles()
                    ?.filter { it.isFile && it.extension.lowercase() in setOf("dll", "dylib", "so") }
                    ?.forEach { libFile ->
                        entries.putIfAbsent("META-INF/native/${osArchDir.name}/${libFile.name}", libFile)
                    }
            }
        }
        return entries
    }

    internal fun buildFatSwingJar(
        inputJars: List<File>,
        mainClass: String,
        appTitle: String,
        appVersion: String,
        outputJarFile: File,
        additionalEntries: Map<String, File> = emptyMap(),
        gitHash: String = "",
        additionalByteEntries: Map<String, ByteArray> = emptyMap()
    ) {
        outputJarFile.parentFile?.mkdirs()

        val manifest = Manifest().apply {
            mainAttributes[Attributes.Name.MANIFEST_VERSION] = "1.0"
            mainAttributes[Attributes.Name.MAIN_CLASS] = mainClass
            mainAttributes[Attributes.Name.IMPLEMENTATION_TITLE] = appTitle
            mainAttributes[Attributes.Name.IMPLEMENTATION_VERSION] =
                GenericUiGitVersionResolver.formatVersionWithGitHash(appVersion, gitHash)
            val cleanHash = gitHash.trim()
            if (cleanHash.isNotEmpty()) {
                mainAttributes[Attributes.Name("Implementation-Build")] = cleanHash
            }
        }

        val seenEntries = HashSet<String>()
        seenEntries.add("META-INF/MANIFEST.MF")
        val serviceFiles = LinkedHashMap<String, LinkedHashSet<String>>()

        JarOutputStream(BufferedOutputStream(FileOutputStream(outputJarFile)), manifest).use { jos ->
            for (jarFile in inputJars) {
                if (!jarFile.isFile || jarFile.length() == 0L) continue
                try {
                    JarFile(jarFile).use { jf ->
                        val entries = jf.entries()
                        while (entries.hasMoreElements()) {
                            val entry = entries.nextElement()
                            if (entry.isDirectory) continue
                            val name = entry.name.trimStart('/')
                            if (name.isEmpty()) continue

                            val upper = name.uppercase()
                            if (upper == "META-INF/MANIFEST.MF") continue
                            if (upper.startsWith("META-INF/") && (
                                    upper.endsWith(".SF") ||
                                        upper.endsWith(".DSA") ||
                                        upper.endsWith(".RSA") ||
                                        upper.substringAfter("META-INF/").startsWith("SIG-")
                                )
                            ) {
                                continue
                            }
                            if (name == "module-info.class" || name.endsWith("/module-info.class")) continue
                            if (name.startsWith("META-INF/versions/")) continue

                            if (name.startsWith("META-INF/services/")) {
                                val serviceName = name.removePrefix("META-INF/services/").trim()
                                if (serviceName.isNotEmpty() && !serviceName.contains('/')) {
                                    val lines = jf.getInputStream(entry).bufferedReader(StandardCharsets.UTF_8).readLines()
                                    val set = serviceFiles.getOrPut(name) { LinkedHashSet() }
                                    for (line in lines) {
                                        val trimmed = line.trim()
                                        if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                                            set.add(trimmed)
                                        }
                                    }
                                }
                                continue
                            }

                            if (!seenEntries.add(name)) continue

                            jos.putNextEntry(JarEntry(name))
                            jf.getInputStream(entry).use { it.copyTo(jos) }
                            jos.closeEntry()
                        }
                    }
                } catch (_: Throwable) {
                    // Ignore unreadable runtime JAR entries.
                }
            }

            for ((servicePath, providers) in serviceFiles) {
                if (providers.isEmpty() || !seenEntries.add(servicePath)) continue
                val content = (providers.joinToString("\n") + "\n").toByteArray(StandardCharsets.UTF_8)
                jos.putNextEntry(JarEntry(servicePath))
                jos.write(content)
                jos.closeEntry()
            }

            for ((entryPath, srcFile) in additionalEntries) {
                val normalized = entryPath.trimStart('/')
                if (normalized.isEmpty() || !srcFile.isFile || !seenEntries.add(normalized)) continue
                jos.putNextEntry(JarEntry(normalized))
                srcFile.inputStream().buffered().use { it.copyTo(jos) }
                jos.closeEntry()
            }

            for ((entryPath, bytes) in additionalByteEntries) {
                val normalized = entryPath.trimStart('/')
                if (normalized.isEmpty() || !seenEntries.add(normalized)) continue
                jos.putNextEntry(JarEntry(normalized))
                jos.write(bytes)
                jos.closeEntry()
            }
        }
    }

    internal fun verifySwingFatJar(
        jarFile: File,
        expectedMainClass: String,
        requireGenericUiRuntimeClasses: Boolean = true,
        requiredCustomClasses: Collection<String> = emptyList(),
        requiredResources: Collection<String> = emptyList()
    ) {
        if (!jarFile.isFile || jarFile.length() == 0L) {
            throw GradleException(
                "Swing fat JAR packaging failed: output JAR does not exist or is empty at ${jarFile.absolutePath}"
            )
        }

        val presentEntries = HashSet<String>()
        var manifestMainClass: String? = null

        JarFile(jarFile).use { jf ->
            manifestMainClass = jf.manifest?.mainAttributes?.getValue(Attributes.Name.MAIN_CLASS)?.trim()
            val entries = jf.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (!entry.isDirectory && entry.size != 0L) {
                    presentEntries.add(entry.name.trimStart('/'))
                }
            }
        }

        if (manifestMainClass.isNullOrEmpty() || manifestMainClass != expectedMainClass) {
            throw GradleException(
                "Swing fat JAR packaging failed: META-INF/MANIFEST.MF Main-Class is '$manifestMainClass', expected '$expectedMainClass' in ${jarFile.absolutePath}"
            )
        }

        val requiredClasses = LinkedHashSet<String>()
        requiredClasses.add(expectedMainClass)
        if (requireGenericUiRuntimeClasses) {
            requiredClasses.add("com.nexustools.genericui.swing.SwingLauncher")
            requiredClasses.add("com.nexustools.genericui.swing.SwingNativeFactory")
            requiredClasses.add("com.nexustools.genericui.swing.SwingApplicationImpl")
            requiredClasses.add("com.nexustools.genericui.swing.SwingWindowImpl")
            requiredClasses.add("com.nexustools.genericui.core.GenericUI")
            requiredClasses.add("com.nexustools.genericui.component.fragment.Fragment")
            requiredClasses.add("kotlin.Unit")
        }
        for (customClass in requiredCustomClasses) {
            val trimmed = customClass.trim()
            if (trimmed.isNotEmpty()) {
                requiredClasses.add(trimmed)
            }
        }

        val missingClasses = requiredClasses.filter { fqcn ->
            "${fqcn.replace('.', '/')}.class" !in presentEntries
        }
        if (missingClasses.isNotEmpty()) {
            throw GradleException(
                "Swing fat JAR packaging failed: required classes are missing from ${jarFile.absolutePath}: " +
                    missingClasses.joinToString(", ") + ". " +
                    "Ensure all GenericUI Swing modules (:common, :system, :jvm, :desktop), Kotlin stdlib, and app classes are compiled."
            )
        }

        val missingResources = requiredResources.map { it.trim().trimStart('/') }
            .filter { it.isNotEmpty() && it !in presentEntries }
        if (missingResources.isNotEmpty()) {
            throw GradleException(
                "Swing fat JAR packaging failed: required resource(s) are missing from ${jarFile.absolutePath}: " +
                    missingResources.joinToString(", ")
            )
        }
    }
}
