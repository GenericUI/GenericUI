package com.nexustools.genericui.plugin

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.attributes.Attribute
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.Properties
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.tools.ToolProvider

/**
 * Gradle task (`packageGenericUiAndroidDevelopmentApk`, `packageGenericUiAndroidProductionApk`,
 * and architecture-specific variants) that packages, aligns, and signs an installable Android `.apk`
 * directly from `com.android.kotlin.multiplatform.library` compiled classes, generated GenericUI
 * `AndroidManifest.xml` & resources, and `androidRuntimeClasspath` `.jar`/`.aar` dependencies.
 */
@DisableCachingByDefault(because = "Packages and signs an installable Android APK")
abstract class GenericUiPackageAndroidApkTask : DefaultTask() {

    private data class SdkTools(
        val sdkDir: File,
        val buildToolsDir: File,
        val aapt2: File,
        val zipalign: File,
        val d8Jar: File,
        val apksignerJar: File,
        val androidJar: File
    )

    internal data class ExtractedAar(
        val name: String,
        val packageName: String?,
        val classesJars: List<File>,
        val resDir: File?,
        val assetsDir: File?,
        val jniDir: File?,
        val manifestFile: File? = null,
        val proguardFile: File? = null
    )

    private class CountingOutputStream(
        private val delegate: java.io.OutputStream
    ) : java.io.OutputStream() {
        var bytesWritten: Long = 0L
            private set

        override fun write(b: Int) {
            delegate.write(b)
            bytesWritten++
        }

        override fun write(b: ByteArray) {
            delegate.write(b)
            bytesWritten += b.size.toLong()
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            delegate.write(b, off, len)
            bytesWritten += len.toLong()
        }

        override fun flush() {
            delegate.flush()
        }

        override fun close() {
            delegate.close()
        }
    }

    @get:Internal
    internal var processExecutorForTesting: ((List<String>) -> Pair<Int, String>)? = null

    @get:Input
    @get:Optional
    abstract val androidEnabled: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val jniLibsDirectories: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val pageSize16Kb: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val projectRootPath: Property<String>

    @get:Input
    @get:Optional
    abstract val baseName: Property<String>

    @get:Input
    @get:Optional
    abstract val appId: Property<String>

    @get:Input
    @get:Optional
    abstract val appVersion: Property<String>

    @get:Input
    @get:Optional
    abstract val gitHash: Property<String>

    @get:Input
    @get:Optional
    abstract val versionCode: Property<Int>

    @get:Input
    @get:Optional
    abstract val minSdk: Property<Int>

    @get:Input
    @get:Optional
    abstract val compileSdk: Property<Int>

    @get:Input
    @get:Optional
    abstract val targetSdk: Property<Int>

    @get:Input
    @get:Optional
    abstract val buildVariant: Property<String>

    @get:Input
    @get:Optional
    abstract val targetAbi: Property<String>

    @get:Input
    @get:Optional
    abstract val enabledGenericUiModulePaths: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val includedBuildRootPaths: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val minifyEnabled: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val shrinkResources: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val optimizeAapt2: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val stripDebugData: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val pruneUnreferencedResources: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val convertPngToWebp: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val locales: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val targetDensities: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val keepResources: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val proguardFiles: ListProperty<String>

    @get:OutputFile
    @get:Optional
    abstract val resourceUsageReportFile: RegularFileProperty

    @get:OutputFile
    @get:Optional
    abstract val r8MappingOutputFile: RegularFileProperty

    @get:Internal
    abstract val manifestFile: RegularFileProperty

    @get:Internal
    abstract val generatedManifestResDir: DirectoryProperty

    @get:Internal
    abstract val generatedAndroidResDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @get:Internal
    abstract val secondaryOutputDirectory: DirectoryProperty

    init {
        group = GenericUiGradlePlugin.TASK_GROUP
        description = "Packages, aligns, and signs the GenericUI Android APK."
        notCompatibleWithConfigurationCache("Packages Android APK from runtime configurations and compiled classes")
        outputs.upToDateWhen { false }
    }

    @TaskAction
    fun packageApk() {
        val outDir = outputDirectory.get().asFile
        outDir.mkdirs()

        if (androidEnabled.orNull == false) {
            return
        }

        val taskStartMs = System.currentTimeMillis()
        val buildDir = project.layout.buildDirectory.asFile.get()
        val rootDir = projectRootPath.orNull?.takeIf { it.isNotBlank() }?.let { File(it) } ?: project.projectDir

        // Clean stale pre-GenericUI build/outputs/apk when AGP application tasks are not present
        if (project.tasks.findByName("assembleDebug") == null && project.tasks.findByName("assembleRelease") == null) {
            val legacyOutputsApk = File(buildDir, "outputs/apk")
            if (legacyOutputsApk.exists() && !legacyOutputsApk.deleteRecursively()) {
                logger.debug("Unable to delete stale legacy APK directory: {}", legacyOutputsApk.absolutePath)
            }
        }

        val variant = buildVariant.orNull?.trim()?.ifEmpty { "development" } ?: "development"
        val isRelease = variant.equals("production", ignoreCase = true) || variant.equals("release", ignoreCase = true)
        val effectiveMinify = minifyEnabled.orNull ?: isRelease
        val effectiveShrinkResources = shrinkResources.orNull ?: isRelease
        val effectiveOptimizeAapt2 = optimizeAapt2.orNull ?: isRelease
        val effectiveStripDebugData = stripDebugData.orNull ?: isRelease
        val effectivePruneResources = pruneUnreferencedResources.orNull ?: (isRelease && effectiveShrinkResources)
        val effectiveConvertWebp = convertPngToWebp.orNull ?: true
        val configuredLocales = locales.orNull.orEmpty()
        val configuredDensities = targetDensities.orNull.orEmpty()
        val configuredKeepResources = keepResources.orNull.orEmpty()
        val configuredProguardFiles = proguardFiles.orNull.orEmpty()

        val abiFilter = targetAbi.orNull?.trim().orEmpty()
        val resolvedBaseName = baseName.orNull?.trim()?.ifEmpty { project.name } ?: project.name
        val resolvedAppId = appId.orNull?.trim()?.ifEmpty { "com.nexustools.genericui.app" } ?: "com.nexustools.genericui.app"
        val resolvedVersion = appVersion.orNull?.trim()?.ifEmpty { "1.0.0" } ?: "1.0.0"
        val resolvedVersionCode = (versionCode.orNull ?: GenericUiAndroidManifestXmlGenerator.deriveVersionCode(resolvedVersion))
            .coerceAtLeast(1)
        val resolvedMinSdk = (minSdk.orNull ?: 24).coerceAtLeast(21)
        val resolvedCompileSdk = (compileSdk.orNull ?: 37).coerceAtLeast(resolvedMinSdk)
        val resolvedTargetSdk = (targetSdk.orNull ?: resolvedCompileSdk).coerceAtLeast(resolvedMinSdk)

        val workFolderName = if (abiFilter.isEmpty()) variant else "$variant-$abiFilter"
        val workDir = File(buildDir, "intermediates/genericui_apk/$workFolderName")
        if (workDir.exists()) {
            workDir.deleteRecursively()
        }
        workDir.mkdirs()

        // 1. Resolve Android SDK & build-tools
        val sdkDir = resolveAndroidSdkDir(rootDir)
        val sdkTools = resolveBuildTools(sdkDir, resolvedCompileSdk)

        // 2. Verify generated AndroidManifest.xml exists
        val manifest = manifestFile.orNull?.asFile
            ?: File(buildDir, "generated/genericui/android-manifest/AndroidManifest.xml")
        if (!manifest.isFile) {
            throw GradleException(
                "GenericUI AndroidManifest.xml not found at ${manifest.absolutePath}. " +
                    "Ensure 'generateGenericUiAndroidManifest' ran before '$name'."
            )
        }

        // 3. Collect the project's own compiled Android classes
        val appClassesJar = collectAppClassesJar(buildDir, workDir, effectiveStripDebugData)

        // 4. Resolve runtime JARs and AARs from androidRuntimeClasspath / composite GenericUI modules
        val (runtimeJars, aarFiles) = resolveRuntimeJarsAndAars(workDir, rootDir)
        val aarsExtractRoot = File(workDir, "aars").apply { mkdirs() }
        val extractedAars = extractAars(aarFiles, aarsExtractRoot)

        val seenPackages = HashSet<String>()
        val aarLibraryManifests = aarLibraryCandidates(extractedAars, seenPackages)
        val effectiveManifest = if (aarLibraryManifests.isNotEmpty()) {
            val mergedManifestXml = GenericUiAndroidManifestMergerRunner.merge(
                baseManifestFile = manifest,
                overlayFiles = emptyList(),
                libraryManifestFiles = aarLibraryManifests,
                placeholders = mapOf("applicationId" to resolvedAppId),
                minSdk = resolvedMinSdk,
                targetSdk = resolvedTargetSdk,
                project = null,
                logger = logger
            )
            File(workDir, "merged-AndroidManifest.xml").apply {
                writeText(mergedManifestXml)
            }
        } else {
            manifest
        }

        // 5. Stage application resources (filtering out .svg, .scss, .sass, .css, etc.)
        val stagedAppResDir = File(workDir, "staged-app-res").apply { mkdirs() }
        val genResDir = generatedAndroidResDir.orNull?.asFile
            ?: File(buildDir, "generated/genericui/resources/backends/android/res")
        val genManifestResDir = generatedManifestResDir.orNull?.asFile
            ?: File(buildDir, "generated/genericui/android-manifest/res")
        stageAppResources(
            rootDir = rootDir,
            genResDir = genResDir,
            genManifestResDir = genManifestResDir,
            stagedAppResDir = stagedAppResDir,
            extractedAars = extractedAars
        )
        val effectiveManifestXml = effectiveManifest.readText()
        GenericUiAndroidLauncherIconGenerator.deduplicateIconDrawables(stagedAppResDir, effectiveManifestXml)
        if (resolvedMinSdk >= 26) {
            omitLegacyMipmapsWhenAdaptivePresent(stagedAppResDir, configuredKeepResources)
        }
        if (isRelease && effectiveConvertWebp && resolvedMinSdk >= 18) {
            convertPngDrawablesToWebp(stagedAppResDir, sdkDir)
        }
        validateManifestResourceReferences(
            manifestFile = effectiveManifest,
            stagedAppResDir = stagedAppResDir,
            extractedAars = extractedAars
        )

        val stagedAssetsDir = File(workDir, "staged-assets").apply { mkdirs() }
        stageAppAssets(
            rootDir = rootDir,
            extractedAars = extractedAars,
            stagedAssetsDir = stagedAssetsDir,
            stripDebugData = effectiveStripDebugData
        )

        // 6. Compile AAR resources and app resources with aapt2 compile
        val compiledResDir = File(workDir, "compiled-res").apply { mkdirs() }
        val (aarFlataFiles, initialAppFlataFile) = compileResourcesWithAapt2(
            aapt2 = sdkTools.aapt2,
            extractedAars = extractedAars,
            stagedAppResDir = stagedAppResDir,
            compiledResDir = compiledResDir
        )

        // 7. Link resources and AndroidManifest.xml with aapt2 link -> linked.ap_ + R.java (+ optional ProGuard rules & stable IDs)
        val rJavaDir = File(workDir, "r-java").apply { mkdirs() }
        var linkedApFile = File(workDir, "linked-resources.ap_")
        val aapt2ProguardRulesFile = if (isRelease && effectiveMinify) File(workDir, "aapt2-proguard-rules.pro") else null
        val aapt2IdsFile = if (isRelease && effectivePruneResources) File(workDir, "aapt2-resource-ids.txt") else null
        linkResourcesWithAapt2Extended(
            aapt2 = sdkTools.aapt2,
            androidJar = sdkTools.androidJar,
            manifestFile = effectiveManifest,
            appId = resolvedAppId,
            versionCode = resolvedVersionCode,
            appVersion = resolvedVersion,
            minSdk = resolvedMinSdk,
            targetSdk = resolvedTargetSdk,
            extractedAars = extractedAars,
            aarFlataFiles = aarFlataFiles,
            appFlataFile = initialAppFlataFile,
            rJavaDir = rJavaDir,
            linkedApFile = linkedApFile,
            workDir = workDir,
            aapt2ProguardRulesOut = aapt2ProguardRulesFile,
            emitIdsOut = aapt2IdsFile
        )

        // 8. Compile generated R.java files into r-classes.jar
        val rClassesDir = File(workDir, "r-classes").apply { mkdirs() }
        val rJarFile = File(workDir, "r-classes.jar")
        compileRJavaToJar(rJavaDir, rClassesDir, rJarFile, workDir)

        // 9. Merge all program .class files (deduplicated, with app classes & R classes taking priority)
        val mergedProgramJar = File(workDir, "merged-program-classes.jar")
        val allInputJars = buildList {
            add(appClassesJar)
            if (rJarFile.isFile && rJarFile.length() > 0L) {
                add(rJarFile)
            }
            addAll(runtimeJars)
            for (aar in extractedAars) {
                addAll(aar.classesJars)
            }
        }
        buildMergedProgramJar(allInputJars, mergedProgramJar)

        // 10. Run R8 (production with minifyEnabled) or D8 (development / non-minified) into classes*.dex
        val dexOutDir = File(workDir, "dex").apply { mkdirs() }
        val r8UsageFile = File(workDir, "r8-usage.txt")
        val r8MappingOut = r8MappingOutputFile.orNull?.asFile
            ?: File(buildDir, "reports/genericui/android-r8-mapping-$workFolderName.txt")
        val usedR8 = isRelease && effectiveMinify
        if (usedR8) {
            val manifestRequiredClasses = extractManifestRequiredClasses(effectiveManifestXml, resolvedAppId)
            val serviceProviders = collectServiceProviderClasses(allInputJars)
            val userPgFiles = configuredProguardFiles.mapNotNull { raw ->
                val f = File(raw).let { if (it.isAbsolute) it else File(rootDir, raw) }
                if (!f.isFile) {
                    throw GradleException("Configured ProGuard/R8 rules file not found: ${f.absolutePath}")
                }
                f
            }
            val rulesFile = File(workDir, "genericui-r8-rules.pro")
            val consumerProguardRules = collectConsumerProguardRules(extractedAars, allInputJars)
            generateR8Rules(
                manifestClasses = manifestRequiredClasses,
                aapt2RulesFile = aapt2ProguardRulesFile,
                serviceProviders = serviceProviders,
                stripDebugData = effectiveStripDebugData,
                r8UsageOutFile = r8UsageFile,
                r8MappingOutFile = r8MappingOut,
                userProguardFiles = userPgFiles,
                rulesOutFile = rulesFile,
                consumerProguardRules = consumerProguardRules
            )
            runR8(
                d8Jar = sdkTools.d8Jar,
                androidJar = sdkTools.androidJar,
                minSdk = resolvedMinSdk,
                rulesFile = rulesFile,
                mappingOutFile = r8MappingOut,
                programJar = mergedProgramJar,
                dexOutDir = dexOutDir,
                workDir = workDir
            )
        } else {
            runD8(
                d8Jar = sdkTools.d8Jar,
                androidJar = sdkTools.androidJar,
                minSdk = resolvedMinSdk,
                isRelease = isRelease,
                programJar = mergedProgramJar,
                dexOutDir = dexOutDir,
                workDir = workDir
            )
        }

        // 10b. Verify that all manifest-declared classes (and GenericUI runtime classes when not R8-minified)
        // exist in merged-program-classes.jar and classes*.dex
        verifyRequiredClassesInMergedJarAndDex(
            manifestFile = effectiveManifest,
            fallbackAppId = resolvedAppId,
            mergedProgramJar = mergedProgramJar,
            dexOutDir = dexOutDir,
            requireGenericUiRuntimeClasses = !usedR8
        )

        // 10c. Prune unreferenced R.* / res:// assets in production
        if (isRelease && effectivePruneResources) {
            val deadUsageEntries = GenericUiAndroidResourcePruner.parseR8UsageFile(r8UsageFile)
            val classpathScanInputs = buildList {
                add(appClassesJar)
                addAll(runtimeJars)
                for (aar in extractedAars) {
                    addAll(aar.classesJars)
                }
                add(dexOutDir)
            }
            val referencedKeys = GenericUiAndroidResourcePruner.scanClasspathResourceReferences(
                classpathInputs = classpathScanInputs,
                manifestFile = effectiveManifest,
                stagedAppResDir = stagedAppResDir,
                deadUsageEntries = deadUsageEntries,
                keepPatterns = configuredKeepResources
            )
            val usageReportOut = resourceUsageReportFile.orNull?.asFile
                ?: File(buildDir, "reports/genericui/android-resource-usage.txt")
            val pruneSummary = GenericUiAndroidResourcePruner.pruneUnreferencedAssets(
                stagedAppResDir = stagedAppResDir,
                assetRoots = listOf(stagedAssetsDir),
                referencedKeys = referencedKeys,
                deadUsageEntries = deadUsageEntries,
                keepPatterns = configuredKeepResources,
                reportFile = usageReportOut
            )
            val resDirRemoved = pruneSummary.removedFiles.any { removed ->
                removed.invariantSeparatorsPath.startsWith(stagedAppResDir.invariantSeparatorsPath)
            }
            if (resDirRemoved) {
                val prunedAppFlata = File(compiledResDir, "app-res-pruned.flata")
                val hasRemainingRes = stagedAppResDir.walkTopDown().any { it.isFile }
                val effectiveAppFlata = if (hasRemainingRes) {
                    compileDirWithAapt2(sdkTools.aapt2, stagedAppResDir, prunedAppFlata)
                    prunedAppFlata.takeIf { it.isFile && it.length() > 0L }
                } else {
                    null
                }
                val filteredStableIds = filterStableIdsForExistingResources(aapt2IdsFile, stagedAppResDir, extractedAars, workDir)
                val relinkedAp = File(workDir, "linked-resources-pruned.ap_")
                val relinkRJavaDir = File(workDir, "r-java-pruned").apply { mkdirs() }
                linkResourcesWithAapt2Extended(
                    aapt2 = sdkTools.aapt2,
                    androidJar = sdkTools.androidJar,
                    manifestFile = effectiveManifest,
                    appId = resolvedAppId,
                    versionCode = resolvedVersionCode,
                    appVersion = resolvedVersion,
                    minSdk = resolvedMinSdk,
                    targetSdk = resolvedTargetSdk,
                    extractedAars = extractedAars,
                    aarFlataFiles = aarFlataFiles,
                    appFlataFile = effectiveAppFlata,
                    rJavaDir = relinkRJavaDir,
                    linkedApFile = relinkedAp,
                    workDir = workDir,
                    stableIdsIn = filteredStableIds
                )
                linkedApFile = relinkedAp
            }
        }

        // 10d. Run aapt2 optimize in production
        if (isRelease && effectiveOptimizeAapt2) {
            val optimizedAp = File(workDir, "optimized-resources.ap_")
            val resourcesCfg = writeAapt2NoCollapseConfig(
                stagedAppResDir = stagedAppResDir,
                manifestXml = effectiveManifestXml,
                keepResources = configuredKeepResources,
                configOut = File(workDir, "aapt2-resources-config.cfg")
            )
            val optimizeCmd = buildAapt2OptimizeCommand(
                aapt2 = sdkTools.aapt2,
                linkedApFile = linkedApFile,
                optimizedApFile = optimizedAp,
                minSdk = resolvedMinSdk,
                locales = configuredLocales,
                targetDensities = configuredDensities,
                resourcesConfigFile = resourcesCfg
            )
            runCommand(optimizeCmd, "aapt2 optimize")
            if (optimizedAp.isFile && optimizedAp.length() > 0L) {
                linkedApFile = optimizedAp
            }
        }

        // 11. Assemble unsigned APK (linked.ap_ + classes*.dex + assets + META-INF/services + JNI .so)
        val unsignedApk = File(workDir, "unsigned.apk")
        val unstrippedSymbolsDir = if (effectiveStripDebugData) {
            File(buildDir, "reports/genericui/android-unstripped-symbols")
        } else {
            null
        }
        assembleUnsignedApkInternal(
            linkedApFile = linkedApFile,
            dexOutDir = dexOutDir,
            rootDir = rootDir,
            buildDir = buildDir,
            extractedAars = extractedAars,
            allInputJars = allInputJars,
            abiFilter = abiFilter,
            unsignedApk = unsignedApk,
            extraJniLibsDirs = emptyList(),
            alignSoTo16Kb = pageSize16Kb.orNull != false,
            stagedAssetsDirOverride = stagedAssetsDir,
            stripDebugData = effectiveStripDebugData,
            unstrippedSymbolsOutDir = unstrippedSymbolsDir,
            workDir = workDir
        )

        // 12. Zipalign (-f -P 16 4 for 16KB page alignment on Android 15+, falling back to -f -p 4)
        val alignedApk = File(workDir, "aligned.apk")
        val use16KbPageAlign = pageSize16Kb.orNull != false
        val zipalignArgs = if (use16KbPageAlign) {
            listOf(
                sdkTools.zipalign.absolutePath,
                "-f",
                "-P",
                "16",
                "4",
                unsignedApk.absolutePath,
                alignedApk.absolutePath
            )
        } else {
            listOf(
                sdkTools.zipalign.absolutePath,
                "-f",
                "-p",
                "4",
                unsignedApk.absolutePath,
                alignedApk.absolutePath
            )
        }
        val (alignExit, alignOut) = executeProcess(zipalignArgs)
        if (alignExit != 0) {
            if (use16KbPageAlign) {
                runCommand(
                    listOf(
                        sdkTools.zipalign.absolutePath,
                        "-f",
                        "-p",
                        "4",
                        unsignedApk.absolutePath,
                        alignedApk.absolutePath
                    ),
                    "zipalign"
                )
            } else {
                throw GradleException("Android APK packaging step 'zipalign' failed (exit $alignExit):\n$alignOut")
            }
        }
        if (!alignedApk.isFile || alignedApk.length() == 0L) {
            throw GradleException("zipalign failed to produce aligned APK at ${alignedApk.absolutePath}")
        }

        // 13. Sign with apksigner using debug.keystore
        val keystoreFile = ensureDebugKeystore(workDir)
        outDir.listFiles()?.forEach { f ->
            if (f.isFile && (f.name.endsWith(".apk", ignoreCase = true) || f.name.endsWith(".idsig", ignoreCase = true))) {
                if (!f.delete()) {
                    logger.debug("Unable to delete stale APK artifact: {}", f.absolutePath)
                }
            }
        }
        val apkFileName = "$resolvedBaseName-$variant.apk"
        val finalApk = File(outDir, apkFileName)
        val baseSignArgs = listOf(
            resolveJavaExecutable().absolutePath,
            "-jar",
            sdkTools.apksignerJar.absolutePath,
            "sign",
            "--ks",
            keystoreFile.absolutePath,
            "--ks-pass",
            "pass:android",
            "--ks-key-alias",
            "androiddebugkey",
            "--key-pass",
            "pass:android",
            "--out",
            finalApk.absolutePath,
            alignedApk.absolutePath
        )
        if (use16KbPageAlign) {
            // Retain zipalign -P 16 .so entry alignment through APK v2/v3 signing when apksigner supports it.
            val preservedSignArgs = baseSignArgs.toMutableList().apply {
                add(4, "--alignment-preserved")
            }
            val (signExit, signOut) = executeProcess(preservedSignArgs)
            if (signExit != 0) {
                if (signOut.contains("alignment-preserved", ignoreCase = true)) {
                    runCommand(baseSignArgs, "apksigner")
                } else {
                    throw GradleException("Android APK packaging step 'apksigner' failed (exit $signExit):\n$signOut")
                }
            }
        } else {
            runCommand(baseSignArgs, "apksigner")
        }

        val finishedMs = System.currentTimeMillis().coerceAtLeast(taskStartMs)
        finalApk.setLastModified(finishedMs)

        if (!finalApk.isFile || finalApk.length() == 0L || finalApk.lastModified() < taskStartMs) {
            throw GradleException(
                "Failed to produce fresh signed Android APK at ${finalApk.absolutePath} " +
                    "(exists=${finalApk.exists()}, size=${finalApk.length()})."
            )
        }

        val secondaryDir = secondaryOutputDirectory.orNull?.asFile
        if (secondaryDir != null && secondaryDir.canonicalPath != outDir.canonicalPath) {
            secondaryDir.mkdirs()
            secondaryDir.listFiles()?.forEach { f ->
                if (f.isFile && (f.name.endsWith(".apk", ignoreCase = true) || f.name.endsWith(".idsig", ignoreCase = true))) {
                    if (!f.delete()) {
                        logger.debug("Unable to delete stale secondary APK artifact: {}", f.absolutePath)
                    }
                }
            }
            val secondaryApk = File(secondaryDir, apkFileName)
            finalApk.copyTo(secondaryApk, overwrite = true)
            secondaryApk.setLastModified(finishedMs)
        }
    }

    private fun resolveAndroidSdkDir(rootDir: File): File {
        val envCandidates = listOfNotNull(
            System.getenv("ANDROID_HOME")?.trim()?.takeIf { it.isNotEmpty() },
            System.getenv("ANDROID_SDK_ROOT")?.trim()?.takeIf { it.isNotEmpty() }
        ).map { File(it) }
        envCandidates.firstOrNull { it.isDirectory }?.let { return it }

        val localPropsCandidates = listOfNotNull(
            File(project.projectDir, "local.properties"),
            File(project.rootProject.projectDir, "local.properties"),
            File(rootDir, "local.properties"),
            rootDir.parentFile?.let { File(it, "local.properties") },
            rootDir.parentFile?.parentFile?.let { File(it, "local.properties") }
        ).distinctBy { it.absolutePath }

        for (propsFile in localPropsCandidates) {
            if (propsFile.isFile) {
                val props = Properties()
                try {
                    FileInputStream(propsFile).use { props.load(it) }
                } catch (e: IOException) {
                    logger.debug("Ignoring unreadable local.properties at {}: {}", propsFile.absolutePath, e.message)
                }
                val sdkDirStr = props.getProperty("sdk.dir")?.trim().orEmpty()
                if (sdkDirStr.isNotEmpty()) {
                    val sdkDir = File(sdkDirStr)
                    if (sdkDir.isDirectory) return sdkDir
                }
            }
        }

        val userHome = System.getProperty("user.home").orEmpty()
        val localAppData = System.getenv("LOCALAPPDATA").orEmpty()
        val defaultOsPaths = listOfNotNull(
            if (localAppData.isNotEmpty()) File(localAppData, "Android/Sdk") else null,
            if (userHome.isNotEmpty()) File(userHome, "AppData/Local/Android/Sdk") else null,
            if (userHome.isNotEmpty()) File(userHome, "Library/Android/sdk") else null,
            if (userHome.isNotEmpty()) File(userHome, "Android/Sdk") else null,
            File("/opt/android-sdk"),
            File("/usr/lib/android-sdk")
        )
        defaultOsPaths.firstOrNull { it.isDirectory }?.let { return it }

        throw GradleException(
            "Android SDK not found. Set ANDROID_HOME / ANDROID_SDK_ROOT or configure sdk.dir in local.properties."
        )
    }

    private fun resolveBuildTools(sdkDir: File, requestedCompileSdk: Int): SdkTools {
        val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
        val aapt2Name = if (isWin) "aapt2.exe" else "aapt2"
        val zipalignName = if (isWin) "zipalign.exe" else "zipalign"

        val buildToolsParent = File(sdkDir, "build-tools")
        val buildToolsDirs = buildToolsParent.listFiles()
            ?.filter { it.isDirectory }
            ?.sortedWith { a, b -> compareVersionStrings(b.name, a.name) }
            .orEmpty()

        val selectedBuildTools = buildToolsDirs.firstOrNull { dir ->
            File(dir, aapt2Name).isFile &&
                File(dir, zipalignName).isFile &&
                File(dir, "lib/d8.jar").isFile &&
                File(dir, "lib/apksigner.jar").isFile
        } ?: throw GradleException(
            "No complete Android SDK build-tools installation (requiring $aapt2Name, $zipalignName, lib/d8.jar, lib/apksigner.jar) " +
                "found under ${buildToolsParent.absolutePath}."
        )

        val platformsParent = File(sdkDir, "platforms")
        val platformDirs = platformsParent.listFiles()
            ?.filter { it.isDirectory && File(it, "android.jar").isFile }
            ?.sortedWith { a, b -> compareVersionStrings(b.name.removePrefix("android-"), a.name.removePrefix("android-")) }
            .orEmpty()

        val exactPlatform = File(platformsParent, "android-$requestedCompileSdk/android.jar").takeIf { it.isFile }
            ?: platformDirs.firstOrNull { dir ->
                val verStr = dir.name.removePrefix("android-")
                verStr == "$requestedCompileSdk" || verStr.startsWith("$requestedCompileSdk.")
            }?.let { File(it, "android.jar") }
            ?: platformDirs.firstOrNull()?.let { File(it, "android.jar") }
            ?: throw GradleException(
                "No Android platform android.jar found under ${platformsParent.absolutePath} (requested compileSdk=$requestedCompileSdk)."
            )

        return SdkTools(
            sdkDir = sdkDir,
            buildToolsDir = selectedBuildTools,
            aapt2 = File(selectedBuildTools, aapt2Name),
            zipalign = File(selectedBuildTools, zipalignName),
            d8Jar = File(selectedBuildTools, "lib/d8.jar"),
            apksignerJar = File(selectedBuildTools, "lib/apksigner.jar"),
            androidJar = exactPlatform
        )
    }

    private fun collectAppClassesJar(buildDir: File, workDir: File): File =
        collectAppClassesJar(buildDir = buildDir, workDir = workDir, stripDebugData = false)

    private fun collectAppClassesJar(
        buildDir: File,
        workDir: File,
        stripDebugData: Boolean = false
    ): File {
        val candidateClassDirs = listOf(
            File(buildDir, "classes/kotlin/android/main"),
            File(buildDir, "classes/java/androidMain"),
            File(buildDir, "intermediates/javac/androidMain/classes")
        ).filter { it.isDirectory }

        val candidateJars = listOf(
            File(buildDir, "intermediates/runtime_library_classes_jar/androidMain/bundleAndroidMainClassesToRuntimeJar/classes.jar"),
            File(buildDir, "intermediates/compile_library_classes_jar/androidMain/bundleAndroidMainClassesToCompileJar/classes.jar"),
            File(buildDir, "intermediates/full_jar/androidMain/createFullJarAndroidMain/full.jar")
        ).filter { it.isFile && it.length() > 0L }

        val appClassesJar = File(workDir, "app-classes.jar")
        val seenEntries = HashSet<String>()
        var classCount = 0

        JarOutputStream(BufferedOutputStream(FileOutputStream(appClassesJar))).use { jos ->
            for (dir in candidateClassDirs) {
                dir.walkTopDown().filter { it.isFile }.forEach { file ->
                    val relPath = file.relativeTo(dir).invariantSeparatorsPath.trimStart('/')
                    if (relPath.isNotEmpty() && !shouldSkipPackagingEntry(relPath, stripDebugData) && seenEntries.add(relPath)) {
                        val entry = JarEntry(relPath)
                        jos.putNextEntry(entry)
                        file.inputStream().buffered().use { it.copyTo(jos) }
                        jos.closeEntry()
                        if (relPath.endsWith(".class")) {
                            classCount++
                        }
                    }
                }
            }

            for (jarFile in candidateJars) {
                try {
                    JarFile(jarFile).use { jf ->
                        val entries = jf.entries()
                        while (entries.hasMoreElements()) {
                            val entry = entries.nextElement()
                            if (entry.isDirectory) continue
                            val name = entry.name.trimStart('/')
                            if (name.isEmpty() || shouldSkipPackagingEntry(name, stripDebugData) || !seenEntries.add(name)) continue
                            val newEntry = JarEntry(name)
                            jos.putNextEntry(newEntry)
                            jf.getInputStream(entry).use { it.copyTo(jos) }
                            jos.closeEntry()
                            if (name.endsWith(".class")) {
                                classCount++
                            }
                        }
                    }
                } catch (e: IOException) {
                    logger.debug("Skipping unreadable intermediate JAR {}: {}", jarFile.absolutePath, e.message)
                }
            }
        }

        if (classCount == 0) {
            throw GradleException(
                "No compiled Android .class files found for project '${project.path}' in " +
                    "${File(buildDir, "classes/kotlin/android/main").absolutePath} or " +
                    "${File(buildDir, "intermediates/runtime_library_classes_jar/androidMain").absolutePath}. " +
                    "Ensure 'compileAndroidMain' succeeded."
            )
        }
        return appClassesJar
    }

    private fun resolveRuntimeJarsAndAars(workDir: File, rootDir: File): Pair<List<File>, List<File>> {
        val variantName = buildVariant.orNull?.trim().orEmpty()
        val isRelease = variantName.equals("production", ignoreCase = true) ||
            variantName.equals("release", ignoreCase = true)
        val runtimeConfigNames = if (isRelease) {
            listOf("releaseRuntimeClasspath", "androidRuntimeClasspath", "runtimeClasspath", "debugRuntimeClasspath")
        } else {
            listOf("debugRuntimeClasspath", "androidRuntimeClasspath", "runtimeClasspath", "releaseRuntimeClasspath")
        }
        val compileFallbackConfigNames = if (isRelease) {
            listOf("releaseCompileClasspath", "androidCompileClasspath", "debugCompileClasspath")
        } else {
            listOf("debugCompileClasspath", "androidCompileClasspath", "releaseCompileClasspath")
        }

        val rawFiles = LinkedHashSet<File>()
        val moduleCoordsByGroupArtifact = LinkedHashMap<String, String>()
        val projectModulePaths = LinkedHashSet<String>()
        projectModulePaths.addAll(enabledGenericUiModulePaths.orNull.orEmpty())

        val artifactTypeAttr = Attribute.of("artifactType", String::class.java)
        fun collectFromConfigs(configNames: List<String>) {
            val resolvableConfigs = configNames
                .mapNotNull { project.configurations.findByName(it) }
                .filter { it.isCanBeResolved }
            for (cfg in resolvableConfigs) {
                try {
                    cfg.incoming.artifactView {
                        lenient(true)
                    }.files.forEach { file ->
                        resolveExistingOrSiblingArtifact(file)?.let { rawFiles.add(it) }
                    }
                } catch (e: GradleException) {
                    logger.debug("Ignoring unresolvable artifact view for {}: {}", cfg.name, e.message)
                } catch (e: IllegalStateException) {
                    logger.debug("Ignoring unresolvable artifact view for {}: {}", cfg.name, e.message)
                }
                for (artType in listOf("android-classes-jar", "classes-jar", "jar", "aar")) {
                    try {
                        cfg.incoming.artifactView {
                            lenient(true)
                            attributes {
                                attribute(artifactTypeAttr, artType)
                            }
                        }.files.forEach { file ->
                            resolveExistingOrSiblingArtifact(file)?.let { rawFiles.add(it) }
                        }
                    } catch (e: GradleException) {
                        logger.debug("Ignoring unresolvable typed artifact view ({}/{}) : {}", cfg.name, artType, e.message)
                    } catch (e: IllegalStateException) {
                        logger.debug("Ignoring unresolvable typed artifact view ({}/{}): {}", cfg.name, artType, e.message)
                    }
                }
                try {
                    cfg.incoming.resolutionResult.allComponents.forEach { comp ->
                        when (val id = comp.id) {
                            is ModuleComponentIdentifier -> {
                                if (id.group.isNotBlank() && id.module.isNotBlank() && id.version.isNotBlank()) {
                                    val gaKey = "${id.group}:${id.module}"
                                    if (gaKey !in moduleCoordsByGroupArtifact) {
                                        moduleCoordsByGroupArtifact[gaKey] = "$gaKey:${id.version}"
                                    }
                                }
                            }
                            is ProjectComponentIdentifier -> {
                                val projPath = id.projectPath.trim()
                                if (projPath.isNotEmpty()) {
                                    projectModulePaths.add(projPath)
                                }
                            }
                        }
                    }
                } catch (e: GradleException) {
                    logger.debug("Ignoring incomplete resolution graph for {}: {}", cfg.name, e.message)
                } catch (e: IllegalStateException) {
                    logger.debug("Ignoring incomplete resolution graph for {}: {}", cfg.name, e.message)
                }
            }
        }

        // Prefer runtime classpaths so compile-only stubs are never merged when runtime dependencies resolve.
        collectFromConfigs(runtimeConfigNames)
        if (rawFiles.isEmpty() && moduleCoordsByGroupArtifact.isEmpty()) {
            collectFromConfigs(compileFallbackConfigNames)
        }
        val moduleCoords = moduleCoordsByGroupArtifact.values.toList()

        // Resolve composite-build (includeBuild("lib/GenericUI")) and local subproject Android classes
        val moduleJarsDir = File(workDir, "module-jars").apply { mkdirs() }
        val compositeModuleJars = resolveModuleAndroidClassesJars(
            modulePaths = projectModulePaths,
            rootDir = rootDir,
            moduleJarsDir = moduleJarsDir
        )
        rawFiles.addAll(compositeModuleJars)

        // Also resolve raw Maven artifacts (.aar and .jar) via a detached configuration for every
        // ModuleComponentIdentifier in the resolved graph so external Android libraries (AppCompat, Material,
        // AndroidX Core/Fragment/Activity/Lifecycle/RecyclerView) provide their full .aar (res/ + AndroidManifest.xml + classes.jar).
        if (moduleCoords.isNotEmpty()) {
            try {
                val deps = moduleCoords.map { coord -> project.dependencies.create(coord) }.toTypedArray()
                val detached = project.configurations.detachedConfiguration(*deps)
                detached.isTransitive = false
                detached.incoming.artifactView {
                    lenient(true)
                }.files.forEach { file ->
                    if (file.isFile) {
                        rawFiles.add(file)
                    }
                }
            } catch (e: GradleException) {
                logger.debug("Detached AAR/JAR resolution skipped: {}", e.message)
            } catch (e: IllegalStateException) {
                logger.debug("Detached AAR/JAR resolution skipped: {}", e.message)
            }
        }

        val jarFiles = mutableListOf<File>()
        val aarFiles = mutableListOf<File>()
        val seenCanonical = HashSet<String>()

        for (file in rawFiles) {
            if (!file.isFile || file.length() == 0L) continue
            val canonical = try {
                file.canonicalPath
            } catch (_: IOException) {
                file.absolutePath
            }
            if (!seenCanonical.add(canonical)) continue
            when (file.extension.lowercase()) {
                "aar" -> aarFiles.add(file)
                "jar" -> jarFiles.add(file)
            }
        }

        return jarFiles to aarFiles
    }

    private fun aarLibraryCandidates(
        extractedAars: List<ExtractedAar>,
        seenPackages: MutableSet<String>
    ): List<Pair<String, File>> {
        val result = mutableListOf<Pair<String, File>>()
        for (aar in extractedAars) {
            val mf = aar.manifestFile ?: continue
            val pkg = aar.packageName?.trim()?.takeIf { it.isNotEmpty() }
            if (pkg != null && !seenPackages.add(pkg)) continue
            result.add(aar.name to mf)
        }
        return result
    }

    internal fun resolveModuleAndroidClassesJars(
        modulePaths: Collection<String>,
        rootDir: File,
        moduleJarsDir: File
    ): List<File> {
        val candidateGenericUiRoots = LinkedHashSet<File>()
        includedBuildRootPaths.orNull.orEmpty().forEach { path ->
            val f = File(path)
            if (f.isDirectory) candidateGenericUiRoots.add(f)
        }
        try {
            project.gradle.includedBuilds.forEach { ib ->
                if (ib.projectDir.isDirectory) {
                    candidateGenericUiRoots.add(ib.projectDir)
                }
            }
        } catch (e: IllegalStateException) {
            logger.debug("Skipping includedBuild projectDir lookup: {}", e.message)
        }
        listOfNotNull(
            File(project.rootProject.projectDir, "lib/GenericUI"),
            File(rootDir, "lib/GenericUI"),
            rootDir.parentFile?.let { File(it, "lib/GenericUI") },
            project.rootProject.projectDir.parentFile?.let { File(it, "GenericUI") }
        ).forEach { dir ->
            if (dir.isDirectory) candidateGenericUiRoots.add(dir)
        }
        if (project.rootProject.name.equals("GenericUI", ignoreCase = true) ||
            File(project.rootProject.projectDir, "mobile/build.gradle.kts").isFile
        ) {
            candidateGenericUiRoots.add(project.rootProject.projectDir)
        }

        val resolvedModuleDirs = LinkedHashMap<String, Pair<String, File>>()
        val currentProjectCanonical = try {
            project.projectDir.canonicalPath
        } catch (_: IOException) {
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
            } catch (e: IllegalStateException) {
                logger.debug("Skipping cross-build findProject({}): {}", trimmed, e.message)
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
                } catch (_: IOException) {
                    dir.absolutePath
                }
                if (canonical == currentProjectCanonical) continue
                resolvedModuleDirs.putIfAbsent(canonical, normalizedPath to dir)
            }
        }

        val collectedJars = mutableListOf<File>()
        for ((_, pathAndDir) in resolvedModuleDirs) {
            val (modPath, modDir) = pathAndDir
            val jars = collectModuleAndroidClassesJarsFromDir(modDir, modPath, moduleJarsDir)
            collectedJars.addAll(jars)
        }
        return collectedJars
    }

    private fun collectModuleAndroidClassesJarsFromDir(
        moduleDir: File,
        modulePath: String,
        moduleJarsDir: File
    ): List<File> {
        val modBuildDir = File(moduleDir, "build")
        if (!modBuildDir.isDirectory) return emptyList()

        val foundJars = mutableListOf<File>()
        val directCandidates = listOf(
            File(modBuildDir, "intermediates/runtime_library_classes_jar/androidMain/bundleAndroidMainClassesToRuntimeJar/classes.jar"),
            File(modBuildDir, "intermediates/compile_library_classes_jar/androidMain/bundleAndroidMainClassesToCompileJar/classes.jar"),
            File(modBuildDir, "intermediates/runtime_library_classes_jar/debug/bundleDebugClassesToRuntimeJar/classes.jar"),
            File(modBuildDir, "intermediates/compile_library_classes_jar/debug/bundleDebugClassesToCompileJar/classes.jar"),
            File(modBuildDir, "intermediates/runtime_library_classes_jar/release/bundleReleaseClassesToRuntimeJar/classes.jar"),
            File(modBuildDir, "intermediates/compile_library_classes_jar/release/bundleReleaseClassesToCompileJar/classes.jar")
        ).filter { it.isFile && it.length() > 0L }
            .sortedByDescending { it.lastModified() }

        foundJars.addAll(directCandidates)

        if (foundJars.isEmpty()) {
            listOf(
                File(modBuildDir, "intermediates/runtime_library_classes_jar"),
                File(modBuildDir, "intermediates/compile_library_classes_jar")
            ).filter { it.isDirectory }.forEach { root ->
                root.walkTopDown()
                    .filter { it.isFile && it.name == "classes.jar" && it.length() > 0L }
                    .sortedByDescending { it.lastModified() }
                    .forEach { foundJars.add(it) }
            }
        }

        val classDirs = listOf(
            File(modBuildDir, "classes/kotlin/android/main"),
            File(modBuildDir, "classes/kotlin/androidMain/main"),
            File(modBuildDir, "classes/java/androidMain"),
            File(modBuildDir, "tmp/kotlin-classes/androidMain"),
            File(modBuildDir, "tmp/kotlin-classes/debug"),
            File(modBuildDir, "tmp/kotlin-classes/release")
        ).filter { it.isDirectory }

        if (classDirs.isNotEmpty() && foundJars.isEmpty()) {
            val safeName = modulePath.trim(':').replace(':', '-').ifEmpty { moduleDir.name }
            val packagedJar = File(moduleJarsDir, "$safeName-android-classes.jar")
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
            }
            if (count > 0 && packagedJar.isFile && packagedJar.length() > 0L) {
                foundJars.add(packagedJar)
            }
        }

        return foundJars
    }

    private fun resolveExistingOrSiblingArtifact(file: File): File? {
        val normalized = file.invariantSeparatorsPath
        val candidates = mutableListOf<File>()
        if (file.isFile && file.length() > 0L) {
            candidates.add(file)
        }
        if (normalized.contains("/runtime_library_classes_jar/androidMain/")) {
            val compileSibling = File(
                normalized.replace(
                    "/runtime_library_classes_jar/androidMain/bundleAndroidMainClassesToRuntimeJar/",
                    "/compile_library_classes_jar/androidMain/bundleAndroidMainClassesToCompileJar/"
                )
            )
            if (compileSibling.isFile && compileSibling.length() > 0L) {
                candidates.add(compileSibling)
            }
        } else if (normalized.contains("/compile_library_classes_jar/androidMain/")) {
            val runtimeSibling = File(
                normalized.replace(
                    "/compile_library_classes_jar/androidMain/bundleAndroidMainClassesToCompileJar/",
                    "/runtime_library_classes_jar/androidMain/bundleAndroidMainClassesToRuntimeJar/"
                )
            )
            if (runtimeSibling.isFile && runtimeSibling.length() > 0L) {
                candidates.add(runtimeSibling)
            }
        }
        return candidates.maxByOrNull { it.lastModified() }
    }

    internal fun extractManifestRequiredClasses(manifestXml: String, fallbackPackage: String): List<String> {
        val packageAttrRegex = Regex("""\bpackage\s*=\s*"([^"]+)"""")
        val manifestPkg = packageAttrRegex.find(manifestXml)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
            ?: fallbackPackage.trim()

        val tagRegex = Regex(
            """<\s*(application|activity|service|receiver|provider)\b([^>]*)>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )
        val androidNameRegex = Regex("""\bandroid:name\s*=\s*"([^"]+)"""")
        val result = LinkedHashSet<String>()

        for (match in tagRegex.findAll(manifestXml)) {
            val attrs = match.groupValues[2]
            val rawName = androidNameRegex.find(attrs)?.groupValues?.get(1)?.trim().orEmpty()
            if (rawName.isEmpty()) continue
            val fqcn = when {
                rawName.startsWith(".") -> "$manifestPkg$rawName"
                !rawName.contains(".") -> "$manifestPkg.$rawName"
                else -> rawName
            }
            result.add(fqcn)
        }
        return result.toList()
    }

    internal fun verifyRequiredClassesInMergedJarAndDex(
        manifestFile: File,
        fallbackAppId: String,
        mergedProgramJar: File,
        dexOutDir: File,
        requireGenericUiRuntimeClasses: Boolean = true
    ) {
        val manifestXml = if (manifestFile.isFile) manifestFile.readText() else ""
        val requiredClasses = LinkedHashSet<String>()
        requiredClasses.addAll(extractManifestRequiredClasses(manifestXml, fallbackAppId))

        if (requireGenericUiRuntimeClasses) {
            requiredClasses.add("com.nexustools.genericui.android.GenericUiAndroidApplication")
            requiredClasses.add("com.nexustools.genericui.android.GenericUiFragmentActivity")
            requiredClasses.add("com.nexustools.genericui.android.AndroidNativeFactory")
            requiredClasses.add("com.nexustools.genericui.core.GenericUI")
            requiredClasses.add("com.nexustools.genericui.component.fragment.Fragment")
        }

        if (requiredClasses.isEmpty()) return

        if (!mergedProgramJar.isFile || mergedProgramJar.length() == 0L) {
            throw GradleException(
                "Android APK packaging failed: merged program JAR does not exist or is empty at ${mergedProgramJar.absolutePath}"
            )
        }

        val presentJarEntries = HashSet<String>()
        JarFile(mergedProgramJar).use { jf ->
            val entries = jf.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (!entry.isDirectory && entry.size != 0L) {
                    presentJarEntries.add(entry.name.trimStart('/'))
                }
            }
        }

        val missingFromJar = requiredClasses.filter { fqcn ->
            "${fqcn.replace('.', '/')}.class" !in presentJarEntries
        }
        if (missingFromJar.isNotEmpty()) {
            throw GradleException(
                "Android APK packaging failed: required manifest/GenericUI classes are missing from merged program classes (${mergedProgramJar.absolutePath}): " +
                    missingFromJar.joinToString(", ") + ". " +
                    "Ensure all GenericUI modules (:common, :system, :jvm, :mobile) and app classes are compiled."
            )
        }

        val dexFiles = dexOutDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("classes") && it.name.endsWith(".dex") && it.length() > 0L }
            .orEmpty()
        if (dexFiles.isEmpty()) {
            throw GradleException(
                "Android APK packaging failed: no classes*.dex files found in ${dexOutDir.absolutePath}"
            )
        }

        val dexContents = dexFiles.map { String(it.readBytes(), StandardCharsets.ISO_8859_1) }
        val missingFromDex = requiredClasses.filter { fqcn ->
            val descriptor = "L${fqcn.replace('.', '/')};"
            dexContents.none { it.contains(descriptor) }
        }
        if (missingFromDex.isNotEmpty()) {
            throw GradleException(
                "Android APK packaging failed: required manifest/GenericUI classes are missing from D8 DEX output (${dexOutDir.absolutePath}): " +
                    missingFromDex.joinToString(", ")
            )
        }
    }

    private fun extractAars(aarFiles: List<File>, aarsExtractRoot: File): List<ExtractedAar> {
        val result = mutableListOf<ExtractedAar>()
        val packageAttrRegex = Regex("""\bpackage\s*=\s*"([^"]+)"""")

        aarFiles.forEachIndexed { index, aarFile ->
            val safeName = aarFile.nameWithoutExtension.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val extractDir = File(aarsExtractRoot, "${index.toString().padStart(3, '0')}-$safeName")
            extractDir.mkdirs()

            try {
                ZipFile(aarFile).use { zip ->
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        val target = File(extractDir, entry.name)
                        if (!target.canonicalPath.startsWith(extractDir.canonicalPath)) continue
                        if (entry.isDirectory) {
                            target.mkdirs()
                        } else {
                            target.parentFile?.mkdirs()
                            zip.getInputStream(entry).use { input ->
                                FileOutputStream(target).use { output ->
                                    input.copyTo(output)
                                }
                            }
                        }
                    }
                }
            } catch (e: ZipException) {
                logger.debug("Skipping invalid AAR archive {}: {}", aarFile.absolutePath, e.message)
            } catch (e: IOException) {
                logger.debug("Skipping unreadable AAR archive {}: {}", aarFile.absolutePath, e.message)
            }

            val aarManifest = File(extractDir, "AndroidManifest.xml")
            val pkgName = if (aarManifest.isFile) {
                packageAttrRegex.find(aarManifest.readText())?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
            } else {
                null
            }

            val classesJars = mutableListOf<File>()
            val mainClassesJar = File(extractDir, "classes.jar")
            if (mainClassesJar.isFile && mainClassesJar.length() > 0L) {
                classesJars.add(mainClassesJar)
            }
            val libsDir = File(extractDir, "libs")
            if (libsDir.isDirectory) {
                libsDir.listFiles()
                    ?.filter { it.isFile && it.extension.equals("jar", ignoreCase = true) && it.length() > 0L }
                    ?.sortedBy { it.name }
                    ?.let { classesJars.addAll(it) }
            }

            val resDir = File(extractDir, "res").takeIf { dir ->
                dir.isDirectory && dir.walkTopDown().any { it.isFile }
            }
            val assetsDir = File(extractDir, "assets").takeIf { dir ->
                dir.isDirectory && dir.walkTopDown().any { it.isFile }
            }
            val jniDir = File(extractDir, "jni").takeIf { dir ->
                dir.isDirectory && dir.walkTopDown().any { it.isFile && it.extension.equals("so", ignoreCase = true) }
            }

            result.add(
                ExtractedAar(
                    name = safeName,
                    packageName = pkgName,
                    classesJars = classesJars,
                    resDir = resDir,
                    assetsDir = assetsDir,
                    jniDir = jniDir,
                    manifestFile = aarManifest.takeIf { it.isFile },
                    proguardFile = File(extractDir, "proguard.txt").takeIf { it.isFile }
                )
            )
        }

        return result
    }

    private fun stageAppResources(
        rootDir: File,
        genResDir: File?,
        genManifestResDir: File?,
        stagedAppResDir: File,
        extractedAars: List<ExtractedAar> = emptyList()
    ) {
        val validResPrefixes = setOf(
            "drawable",
            "mipmap",
            "values",
            "layout",
            "xml",
            "color",
            "anim",
            "animator",
            "interpolator",
            "menu",
            "raw",
            "font",
            "navigation",
            "transition"
        )
        val excludedExtensions = setOf(
            "svg",
            "scss",
            "sass",
            "css",
            "md",
            "cur",
            "icns",
            "ico",
            "desktop",
            "plist",
            "rc",
            "res",
            "ds_store",
            "db",
            "kt",
            "java",
            "js",
            "json"
        )
        val excludedNames = setOf(".ds_store", "thumbs.db", "desktop.ini")

        val candidateResRoots = buildList {
            add(File(rootDir, "src/androidMain/res"))
            add(File(rootDir, "src/android/res"))
            if (genResDir != null) {
                add(genResDir)
            }
            if (genManifestResDir != null) {
                add(genManifestResDir)
            }
        }.filter { it.isDirectory }

        for (resRoot in candidateResRoots) {
            val subDirs = resRoot.listFiles()?.filter { it.isDirectory }.orEmpty()
            for (subDir in subDirs) {
                val dirType = subDir.name.substringBefore('-').lowercase()
                if (dirType !in validResPrefixes) continue

                val targetSubDir = File(stagedAppResDir, subDir.name.lowercase())
                val files = subDir.listFiles()?.filter { it.isFile }
                    ?.sortedWith(compareBy<File> { it.extension.lowercase() != "xml" }.thenBy { it.name })
                    .orEmpty()

                for (file in files) {
                    val lowerName = file.name.lowercase()
                    val ext = file.extension.lowercase()
                    val isWebBootstrapOnlyAsset =
                        lowerName == "gui_xml_genericui_namespace.xml" ||
                            lowerName == "genericui-namespace.xml" ||
                            lowerName.startsWith("gui_raw_bootstrap_bundle_min") ||
                            lowerName.startsWith("bootstrap.bundle.min") ||
                            lowerName.startsWith("bootstrap-icons.woff")
                    if (lowerName in excludedNames ||
                        lowerName.startsWith(".") ||
                        ext in excludedExtensions ||
                        isWebBootstrapOnlyAsset
                    ) {
                        continue
                    }
                    if (dirType == "values" && ext != "xml") {
                        continue
                    }

                    targetSubDir.mkdirs()
                    val sanitizedStem = sanitizeAndroidResFileStem(file.nameWithoutExtension)
                    val targetFileName = if (ext.isNotEmpty()) "$sanitizedStem.$ext" else sanitizedStem

                    if (dirType != "values") {
                        // Ensure no duplicate resource with the same stem and a different extension exists in this folder
                        targetSubDir.listFiles()?.forEach { existing ->
                            if (existing.isFile &&
                                existing.nameWithoutExtension.equals(sanitizedStem, ignoreCase = true) &&
                                !existing.name.equals(targetFileName, ignoreCase = true)
                            ) {
                                if (!existing.delete()) {
                                    logger.debug("Unable to remove duplicate resource {}", existing.absolutePath)
                                }
                            }
                        }
                    }

                    val targetFile = File(targetSubDir, targetFileName)
                    if (dirType == "values" && ext == "xml") {
                        val content = file.readText()
                        val normalizedXml = if (content.trimStart().startsWith("<?xml")) {
                            content
                        } else {
                            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n$content"
                        }
                        targetFile.writeText(normalizedXml)
                    } else {
                        file.copyTo(targetFile, overwrite = true)
                    }
                }
            }
        }

        // Ensure @drawable/icon (or deduplicated @drawable/app_icon) exists in stagedAppResDir
        val hasIcon = stagedAppResDir.listFiles()
            ?.filter { it.isDirectory && (it.name.startsWith("drawable") || it.name.startsWith("mipmap")) }
            ?.any { dir ->
                dir.listFiles()?.any { f ->
                    f.isFile && (f.nameWithoutExtension == "icon" || f.nameWithoutExtension == "app_icon")
                } == true
            } == true

        if (!hasIcon) {
            val drawableDir = File(stagedAppResDir, "drawable").apply { mkdirs() }
            File(drawableDir, "icon.xml").writeText(
                """
                <?xml version="1.0" encoding="utf-8"?>
                <vector xmlns:android="http://schemas.android.com/apk/res/android"
                    android:width="108dp"
                    android:height="108dp"
                    android:viewportWidth="108"
                    android:viewportHeight="108">
                    <path
                        android:fillColor="#6650A4"
                        android:pathData="M0,0h108v108h-108z"/>
                    <path
                        android:fillColor="#FFFFFF"
                        android:pathData="M30,34h48v8h-48zM30,50h48v8h-48zM30,66h32v8h-32z"/>
                </vector>
                """.trimIndent() + "\n"
            )
        }

        val hasMaterialAar = extractedAars.any {
            it.packageName == "com.google.android.material" || it.name.contains("material-", ignoreCase = true)
        }
        val hasAppCompatAar = extractedAars.any {
            it.packageName == "androidx.appcompat" || it.name.contains("appcompat-", ignoreCase = true)
        }
        if (hasMaterialAar || hasAppCompatAar) {
            val lightParent = if (hasMaterialAar) "Theme.MaterialComponents.Light.NoActionBar" else "Theme.AppCompat.Light.NoActionBar"
            val darkParent = if (hasMaterialAar) "Theme.MaterialComponents.NoActionBar" else "Theme.AppCompat.NoActionBar"
            stagedAppResDir.listFiles()
                ?.filter { it.isDirectory && it.name.startsWith("values") }
                ?.forEach { valDir ->
                    val themesFile = File(valDir, "themes.xml")
                    if (themesFile.isFile) {
                        var xml = themesFile.readText()
                        xml = xml.replace("@android:style/Theme.Material.Light.NoActionBar", lightParent)
                        xml = xml.replace("@android:style/Theme.Material.NoActionBar", darkParent)
                        if (hasAppCompatAar && !xml.contains("name=\"colorPrimary\"")) {
                            val prefix = if (xml.contains("genericui_dark_primary")) "genericui_dark" else "genericui_light"
                            val extraItems = buildString {
                                appendLine("        <item name=\"colorPrimary\">@color/${prefix}_primary</item>")
                                appendLine("        <item name=\"colorPrimaryDark\">@color/${prefix}_primary_dark</item>")
                                appendLine("        <item name=\"colorAccent\">@color/${prefix}_accent</item>")
                                if (hasMaterialAar) {
                                    appendLine("        <item name=\"colorPrimaryVariant\">@color/${prefix}_primary_dark</item>")
                                    appendLine("        <item name=\"colorSecondary\">@color/${prefix}_accent</item>")
                                }
                            }
                            xml = xml.replace("</style>", "$extraItems    </style>")
                        }
                        themesFile.writeText(xml)
                    }
                }
        }
    }

    private fun validateManifestResourceReferences(
        manifestFile: File,
        stagedAppResDir: File,
        extractedAars: List<ExtractedAar>
    ) {
        val manifestText = manifestFile.readText()
        val refRegex = Regex("""@(drawable|mipmap|xml|color|string)/([A-Za-z0-9_.]+)""")
        val resRoots = buildList {
            if (stagedAppResDir.isDirectory) add(stagedAppResDir)
            for (aar in extractedAars) {
                val resDir = aar.resDir
                if (resDir != null && resDir.isDirectory) add(resDir)
            }
        }

        val definedFileResources = mutableSetOf<String>()
        val definedValueResources = mutableSetOf<String>()
        val valuesTagRegex = Regex("""<(string|color)\b[^>]*\bname\s*=\s*"([^"]+)"""")
        val itemTagRegex = Regex("""<item\b[^>]*\btype\s*=\s*"(string|color)"[^>]*\bname\s*=\s*"([^"]+)"|<item\b[^>]*\bname\s*=\s*"([^"]+)"[^>]*\btype\s*=\s*"(string|color)"""")

        for (root in resRoots) {
            val dirs = root.listFiles()?.filter { it.isDirectory }.orEmpty()
            for (dir in dirs) {
                val baseType = dir.name.substringBefore('-').lowercase()
                val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
                if (baseType == "values") {
                    for (xmlFile in files) {
                        if (!xmlFile.extension.equals("xml", ignoreCase = true)) continue
                        val content = try {
                            xmlFile.readText()
                        } catch (e: IOException) {
                            logger.debug("Skipping unreadable values XML {}: {}", xmlFile.absolutePath, e.message)
                            ""
                        }
                        for (m in valuesTagRegex.findAll(content)) {
                            definedValueResources.add("${m.groupValues[1].lowercase()}/${m.groupValues[2].trim()}")
                        }
                        for (m in itemTagRegex.findAll(content)) {
                            val type = m.groupValues[1].ifEmpty { m.groupValues[4] }.lowercase()
                            val name = m.groupValues[2].ifEmpty { m.groupValues[3] }.trim()
                            if (type.isNotEmpty() && name.isNotEmpty()) {
                                definedValueResources.add("$type/$name")
                            }
                        }
                    }
                } else if (baseType in setOf("drawable", "mipmap", "xml", "color")) {
                    for (resFile in files) {
                        val fileName = resFile.name
                        val stem = when {
                            fileName.endsWith(".9.png", ignoreCase = true) -> fileName.dropLast(6)
                            else -> resFile.nameWithoutExtension
                        }
                        definedFileResources.add("$baseType/$stem")
                    }
                }
            }
        }

        val missingRefs = linkedSetOf<String>()
        for (match in refRegex.findAll(manifestText)) {
            val type = match.groupValues[1].lowercase()
            val entryName = match.groupValues[2]
            val key = "$type/$entryName"
            val exists = when (type) {
                "string" -> key in definedValueResources
                "color" -> key in definedValueResources || key in definedFileResources
                else -> key in definedFileResources
            }
            if (!exists) {
                missingRefs.add("@$key")
            }
        }

        if (missingRefs.isNotEmpty()) {
            throw GradleException(
                "AndroidManifest.xml references missing resources not found in staged resources or AARs: " +
                    missingRefs.sorted().joinToString(", ") +
                    ". Staged directory: ${stagedAppResDir.absolutePath}"
            )
        }
    }

    private fun sanitizeAndroidResFileStem(stem: String): String {
        val cleaned = stem.trim().lowercase().replace(Regex("[^a-z0-9_.]"), "_")
        if (cleaned.isEmpty()) return "res_item"
        return if (cleaned.first().isDigit()) "_$cleaned" else cleaned
    }

    private fun compileResourcesWithAapt2(
        aapt2: File,
        extractedAars: List<ExtractedAar>,
        stagedAppResDir: File,
        compiledResDir: File
    ): Pair<List<File>, File?> {
        val aarFlataFiles = mutableListOf<File>()
        extractedAars.forEachIndexed { index, aar ->
            val resDir = aar.resDir ?: return@forEachIndexed
            val outFlata = File(compiledResDir, "aar-${index.toString().padStart(3, '0')}-${aar.name}.flata")
            compileDirWithAapt2(aapt2, resDir, outFlata)
            if (outFlata.isFile && outFlata.length() > 0L) {
                aarFlataFiles.add(outFlata)
            }
        }

        val hasAppRes = stagedAppResDir.walkTopDown().any { it.isFile }
        val appFlata = if (hasAppRes) {
            val outFlata = File(compiledResDir, "app-res.flata")
            compileDirWithAapt2(aapt2, stagedAppResDir, outFlata)
            outFlata.takeIf { it.isFile && it.length() > 0L }
        } else {
            null
        }

        return aarFlataFiles to appFlata
    }

    private fun compileDirWithAapt2(aapt2: File, resDir: File, outFlata: File) {
        val primaryCmd = listOf(
            aapt2.absolutePath,
            "compile",
            "--dir",
            resDir.absolutePath,
            "-o",
            outFlata.absolutePath
        )
        val primaryResult = executeProcess(primaryCmd)
        if (primaryResult.first == 0 && outFlata.isFile) {
            return
        }
        val legacyCmd = listOf(
            aapt2.absolutePath,
            "compile",
            "--legacy",
            "--dir",
            resDir.absolutePath,
            "-o",
            outFlata.absolutePath
        )
        val legacyResult = executeProcess(legacyCmd)
        if (legacyResult.first != 0 || !outFlata.isFile) {
            throw GradleException(
                "aapt2 compile failed for ${resDir.absolutePath} (exit ${legacyResult.first}):\n${legacyResult.second}"
            )
        }
    }

    private fun linkResourcesWithAapt2(
        aapt2: File,
        androidJar: File,
        manifestFile: File,
        appId: String,
        versionCode: Int,
        appVersion: String,
        minSdk: Int,
        targetSdk: Int,
        extractedAars: List<ExtractedAar>,
        aarFlataFiles: List<File>,
        appFlataFile: File?,
        rJavaDir: File,
        linkedApFile: File,
        workDir: File
    ) {
        linkResourcesWithAapt2Extended(
            aapt2 = aapt2,
            androidJar = androidJar,
            manifestFile = manifestFile,
            appId = appId,
            versionCode = versionCode,
            appVersion = appVersion,
            minSdk = minSdk,
            targetSdk = targetSdk,
            extractedAars = extractedAars,
            aarFlataFiles = aarFlataFiles,
            appFlataFile = appFlataFile,
            rJavaDir = rJavaDir,
            linkedApFile = linkedApFile,
            workDir = workDir
        )
    }

    internal fun linkResourcesWithAapt2Extended(
        aapt2: File,
        androidJar: File,
        manifestFile: File,
        appId: String,
        versionCode: Int,
        appVersion: String,
        minSdk: Int,
        targetSdk: Int,
        extractedAars: List<ExtractedAar>,
        aarFlataFiles: List<File>,
        appFlataFile: File?,
        rJavaDir: File,
        linkedApFile: File,
        workDir: File,
        aapt2ProguardRulesOut: File? = null,
        emitIdsOut: File? = null,
        stableIdsIn: File? = null
    ) {
        val packageAttrRegex = Regex("""\bpackage\s*=\s*"([^"]+)"""")
        val manifestText = manifestFile.readText()
        val manifestPkg = packageAttrRegex.find(manifestText)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
            ?: appId

        val validPkgRegex = Regex("^[a-zA-Z_][a-zA-Z0-9_]*(\\.[a-zA-Z_][a-zA-Z0-9_]*)+$")
        val extraPackages = LinkedHashSet<String>()
        if (appId != manifestPkg && validPkgRegex.matches(appId)) {
            extraPackages.add(appId)
        }
        extraPackages.add("com.nexustools.genericui.android")
        for (aar in extractedAars) {
            val pkg = aar.packageName?.trim().orEmpty()
            if (pkg.isNotEmpty() && pkg != manifestPkg && validPkgRegex.matches(pkg)) {
                extraPackages.add(pkg)
            }
        }
        extraPackages.remove(manifestPkg)

        // Write -R arguments to an @args file if there are many archives
        val rArgsFile = File(workDir, "aapt2-r-args.txt")
        val allFlata = buildList {
            addAll(aarFlataFiles)
            if (appFlataFile != null) {
                add(appFlataFile)
            }
        }
        rArgsFile.writeText(
            allFlata.joinToString(" ") { "-R ${it.absolutePath}" },
            StandardCharsets.UTF_8
        )

        val cmd = mutableListOf(
            aapt2.absolutePath,
            "link",
            "-I",
            androidJar.absolutePath,
            "--manifest",
            manifestFile.absolutePath,
            "--min-sdk-version",
            minSdk.toString(),
            "--target-sdk-version",
            targetSdk.toString(),
            "--version-code",
            versionCode.coerceAtLeast(1).toString(),
            "--version-name",
            appVersion,
            "--auto-add-overlay",
            "--java",
            rJavaDir.absolutePath,
            "-o",
            linkedApFile.absolutePath
        )
        if (aapt2ProguardRulesOut != null) {
            aapt2ProguardRulesOut.parentFile?.mkdirs()
            cmd.add("--proguard")
            cmd.add(aapt2ProguardRulesOut.absolutePath)
            cmd.add("--proguard-minimal-keep-rules")
        }
        if (emitIdsOut != null) {
            emitIdsOut.parentFile?.mkdirs()
            cmd.add("--emit-ids")
            cmd.add(emitIdsOut.absolutePath)
        }
        if (stableIdsIn != null && stableIdsIn.isFile && stableIdsIn.length() > 0L) {
            cmd.add("--stable-ids")
            cmd.add(stableIdsIn.absolutePath)
        }
        for (ext in UNCOMPRESSED_MEDIA_EXTENSIONS) {
            cmd.add("-0")
            cmd.add(".$ext")
        }
        if (extraPackages.isNotEmpty()) {
            cmd.add("--extra-packages")
            cmd.add(extraPackages.joinToString(":"))
        }
        for (flata in allFlata) {
            cmd.add("-R")
            cmd.add(flata.absolutePath)
        }

        runCommand(cmd, "aapt2 link")
        if (!linkedApFile.isFile || linkedApFile.length() == 0L) {
            throw GradleException("aapt2 link failed to produce ${linkedApFile.absolutePath}")
        }
    }

    private fun compileRJavaToJar(
        rJavaDir: File,
        rClassesDir: File,
        rJarFile: File,
        workDir: File
    ) {
        val javaFiles = rJavaDir.walkTopDown().filter { it.isFile && it.extension.equals("java", ignoreCase = true) }.toList()
        if (javaFiles.isEmpty()) {
            return
        }

        val sourcesListFile = File(workDir, "r-java-sources.txt")
        sourcesListFile.writeText(
            javaFiles.joinToString("\n") { "\"${it.absolutePath.replace("\\", "\\\\")}\"" },
            StandardCharsets.UTF_8
        )

        val javacArgs = arrayOf(
            "-source",
            "11",
            "-target",
            "11",
            "-proc:none",
            "-g:none",
            "-nowarn",
            "-d",
            rClassesDir.absolutePath,
            "@${sourcesListFile.absolutePath}"
        )

        val compiler = ToolProvider.getSystemJavaCompiler()
        if (compiler != null) {
            val outStream = ByteArrayOutputStream()
            val errStream = ByteArrayOutputStream()
            val code = compiler.run(null, outStream, errStream, *javacArgs)
            if (code != 0) {
                throw GradleException(
                    "Failed to compile generated R.java files (exit $code):\n" +
                        errStream.toString(StandardCharsets.UTF_8) + "\n" +
                        outStream.toString(StandardCharsets.UTF_8)
                )
            }
        } else {
            val javacBin = resolveJavacExecutable()
            runCommand(listOf(javacBin.absolutePath) + javacArgs.toList(), "javac R.java")
        }

        JarOutputStream(BufferedOutputStream(FileOutputStream(rJarFile))).use { jos ->
            rClassesDir.walkTopDown().filter { it.isFile && it.extension.equals("class", ignoreCase = true) }.forEach { clsFile ->
                val relPath = clsFile.relativeTo(rClassesDir).invariantSeparatorsPath.trimStart('/')
                val entry = JarEntry(relPath)
                jos.putNextEntry(entry)
                clsFile.inputStream().buffered().use { it.copyTo(jos) }
                jos.closeEntry()
            }
        }
    }

    private fun buildMergedProgramJar(inputJars: List<File>, mergedJarFile: File) {
        val seenClassEntries = HashSet<String>()
        JarOutputStream(BufferedOutputStream(FileOutputStream(mergedJarFile))).use { jos ->
            for (jarFile in inputJars) {
                if (!jarFile.isFile || jarFile.length() == 0L) continue
                try {
                    JarFile(jarFile).use { jf ->
                        val entries = jf.entries()
                        while (entries.hasMoreElements()) {
                            val entry = entries.nextElement()
                            if (entry.isDirectory) continue
                            val name = entry.name.trimStart('/')
                            if (!name.endsWith(".class")) continue
                            if (name == "module-info.class" || name.endsWith("/module-info.class")) continue
                            if (name.startsWith("META-INF/versions/")) continue
                            if (!seenClassEntries.add(name)) continue

                            val outEntry = JarEntry(name)
                            jos.putNextEntry(outEntry)
                            jf.getInputStream(entry).use { it.copyTo(jos) }
                            jos.closeEntry()
                        }
                    }
                } catch (e: IOException) {
                    logger.debug("Skipping unreadable input JAR {} during merge: {}", jarFile.absolutePath, e.message)
                }
            }
        }
    }

    private fun collectConsumerProguardRules(
        extractedAars: List<ExtractedAar>,
        inputJars: List<File>
    ): List<Pair<String, String>> {
        val disallowedPrefixes = listOf(
            "-injars",
            "-outjars",
            "-libraryjars",
            "-printmapping",
            "-printusage",
            "-printseeds",
            "-applymapping",
            "-obfuscationdictionary",
            "-classobfuscationdictionary",
            "-packageobfuscationdictionary",
            "-basedirectory"
        )
        fun sanitizeRuleText(raw: String): String =
            raw.lineSequence()
                .filterNot { line ->
                    val trimmed = line.trim().lowercase(Locale.ROOT)
                    disallowedPrefixes.any { prefix ->
                        trimmed == prefix || trimmed.startsWith("$prefix ") || trimmed.startsWith("$prefix\t")
                    }
                }
                .joinToString("\n")
                .trim()

        val collected = mutableListOf<Pair<String, String>>()
        for (aar in extractedAars) {
            val pg = aar.proguardFile ?: continue
            val sanitized = sanitizeRuleText(pg.readText(StandardCharsets.UTF_8))
            if (sanitized.isNotEmpty()) {
                collected.add("${aar.name}/proguard.txt" to sanitized)
            }
        }
        val seenJarEntries = HashSet<String>()
        for (jarFile in inputJars) {
            if (!jarFile.isFile || jarFile.length() == 0L) continue
            try {
                JarFile(jarFile).use { jf ->
                    val entries = jf.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        if (entry.isDirectory) continue
                        val name = entry.name.trimStart('/')
                        val isProRule = (name.startsWith("META-INF/proguard/") || name.startsWith("META-INF/com.android.tools/r8/")) &&
                            name.endsWith(".pro", ignoreCase = true)
                        if (!isProRule) continue
                        val key = "${jarFile.name}:$name"
                        if (!seenJarEntries.add(key)) continue
                        val raw = jf.getInputStream(entry).bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
                        val sanitized = sanitizeRuleText(raw)
                        if (sanitized.isNotEmpty()) {
                            collected.add(key to sanitized)
                        }
                    }
                }
            } catch (e: IOException) {
                logger.debug("Skipping unreadable JAR {} while collecting consumer ProGuard rules: {}", jarFile.absolutePath, e.message)
            }
        }
        return collected
    }

    internal fun generateR8Rules(
        manifestClasses: List<String>,
        aapt2RulesFile: File?,
        serviceProviders: Collection<String>,
        stripDebugData: Boolean,
        r8UsageOutFile: File,
        r8MappingOutFile: File,
        userProguardFiles: List<File>,
        rulesOutFile: File,
        consumerProguardRules: List<Pair<String, String>> = emptyList()
    ): File {
        rulesOutFile.parentFile?.mkdirs()
        r8UsageOutFile.parentFile?.mkdirs()
        r8MappingOutFile.parentFile?.mkdirs()
        val rules = buildString {
            appendLine("# Auto-generated by GenericUI Gradle Plugin (R8 Full Mode)")
            appendLine("-allowaccessmodification")
            appendLine("-repackageclasses ''")
            appendLine("-printusage \"${r8UsageOutFile.absolutePath}\"")
            appendLine("-printmapping \"${r8MappingOutFile.absolutePath}\"")
            if (stripDebugData) {
                appendLine("-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod")
            } else {
                appendLine("-keepattributes SourceFile,LineNumberTable,LocalVariableTable,LocalVariableTypeTable,*Annotation*,Signature,InnerClasses,EnclosingMethod")
            }
            appendLine()
            appendLine("# Manifest-declared Android components")
            for (cls in manifestClasses.distinct().sorted()) {
                appendLine("-keep class $cls { <init>(...); }")
            }
            appendLine()
            appendLine("# JNI native methods")
            appendLine("-keepclasseswithmembernames,includedescriptorclasses class * {")
            appendLine("    native <methods>;")
            appendLine("}")
            appendLine()
            appendLine("# Android View constructors & property setters")
            appendLine("-keepclassmembers class * extends android.view.View {")
            appendLine("    public <init>(android.content.Context);")
            appendLine("    public <init>(android.content.Context, android.util.AttributeSet);")
            appendLine("    public <init>(android.content.Context, android.util.AttributeSet, int);")
            appendLine("    public void set*(...);")
            appendLine("}")
            appendLine()
            appendLine("# Parcelable creators")
            appendLine("-keepclassmembers class * implements android.os.Parcelable {")
            appendLine("    public static final android.os.Parcelable\$Creator CREATOR;")
            appendLine("}")
            appendLine()
            if (serviceProviders.isNotEmpty()) {
                appendLine("# Discovered META-INF/services providers")
                for (provider in serviceProviders.distinct().sorted()) {
                    appendLine("-keep class $provider { <init>(); }")
                }
                appendLine()
            }
            appendLine("# Strip Kotlin runtime intrinsic null-check helpers in production")
            appendLine("-assumenosideeffects class kotlin.jvm.internal.Intrinsics {")
            appendLine("    public static void checkNotNull(...);")
            appendLine("    public static void checkNotNullParameter(...);")
            appendLine("    public static void checkNotNullExpressionValue(...);")
            appendLine("    public static void checkExpressionValueIsNotNull(...);")
            appendLine("    public static void checkReturnedValueIsNotNull(...);")
            appendLine("    public static void checkFieldIsNotNull(...);")
            appendLine("    public static void checkParameterIsNotNull(...);")
            appendLine("}")
            appendLine()
            appendLine("-dontwarn java.lang.invoke.*")
            appendLine("-dontwarn org.slf4j.**")
            appendLine("-dontwarn javax.annotation.**")
            appendLine("-dontwarn sun.misc.Unsafe")
            appendLine("-dontwarn com.google.j2objc.annotations.**")
            appendLine("-dontwarn org.checkerframework.**")
            appendLine("-dontwarn org.codehaus.mojo.animal_sniffer.**")
            appendLine("-dontwarn com.google.errorprone.annotations.**")
            if (aapt2RulesFile != null && aapt2RulesFile.isFile) {
                appendLine()
                appendLine("# aapt2 generated keep rules")
                appendLine(aapt2RulesFile.readText(StandardCharsets.UTF_8))
            }
            for ((label, ruleText) in consumerProguardRules) {
                appendLine()
                appendLine("# Consumer ProGuard rules: $label")
                appendLine(ruleText)
            }
            for (pgFile in userProguardFiles) {
                if (pgFile.isFile) {
                    appendLine()
                    appendLine("# User ProGuard rules: ${pgFile.name}")
                    appendLine(pgFile.readText(StandardCharsets.UTF_8))
                }
            }
        }
        rulesOutFile.writeText(rules, StandardCharsets.UTF_8)
        return rulesOutFile
    }

    internal fun runR8(
        d8Jar: File,
        androidJar: File,
        minSdk: Int,
        rulesFile: File,
        mappingOutFile: File,
        programJar: File,
        dexOutDir: File,
        workDir: File
    ) {
        mappingOutFile.parentFile?.mkdirs()
        dexOutDir.mkdirs()
        val r8ArgsFile = File(workDir, "r8-args.txt")
        val argsLines = listOf(
            "--release",
            "--dex",
            "--min-api",
            minSdk.toString(),
            "--lib",
            androidJar.absolutePath,
            "--pg-conf",
            rulesFile.absolutePath,
            "--pg-map-output",
            mappingOutFile.absolutePath,
            "--output",
            dexOutDir.absolutePath,
            programJar.absolutePath
        )
        r8ArgsFile.writeText(argsLines.joinToString("\n"), StandardCharsets.UTF_8)

        runCommand(
            listOf(
                resolveJavaExecutable().absolutePath,
                "-Xmx2048m",
                "-cp",
                d8Jar.absolutePath,
                "com.android.tools.r8.R8",
                "@${r8ArgsFile.absolutePath}"
            ),
            "r8"
        )

        val primaryDex = File(dexOutDir, "classes.dex")
        if (!primaryDex.isFile || primaryDex.length() == 0L) {
            throw GradleException("R8 did not produce classes.dex in ${dexOutDir.absolutePath}")
        }
    }

    internal fun buildAapt2OptimizeCommand(
        aapt2: File,
        linkedApFile: File,
        optimizedApFile: File,
        minSdk: Int,
        locales: List<String>,
        targetDensities: List<String>,
        resourcesConfigFile: File?
    ): List<String> {
        val cmd = mutableListOf(
            aapt2.absolutePath,
            "optimize",
            "--shorten-resource-paths",
            "--collapse-resource-names",
            "--deduplicate-entry-values",
            "--enable-compact-entries"
        )
        if (resourcesConfigFile != null && resourcesConfigFile.isFile && resourcesConfigFile.length() > 0L) {
            cmd.add("--resources-config-path")
            cmd.add(resourcesConfigFile.absolutePath)
        }
        if (minSdk >= 28) {
            cmd.add("--enable-sparse-encoding")
        }
        val effectiveLocales = (locales + listOf("en"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (effectiveLocales.isNotEmpty()) {
            cmd.add("-c")
            cmd.add(effectiveLocales.joinToString(","))
        }
        val cleanDensities = targetDensities.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanDensities.isNotEmpty()) {
            cmd.add("--target-densities")
            cmd.add(cleanDensities.joinToString(","))
        }
        cmd.add("-o")
        cmd.add(optimizedApFile.absolutePath)
        cmd.add(linkedApFile.absolutePath)
        return cmd
    }

    private fun writeAapt2NoCollapseConfig(
        stagedAppResDir: File,
        manifestXml: String,
        keepResources: List<String>,
        configOut: File
    ): File? {
        val protectedEntries = linkedSetOf<String>()
        val manifestRefRegex = Regex("""@(drawable|mipmap|xml|color|raw|font|style)/([A-Za-z0-9_.]+)""")
        for (m in manifestRefRegex.findAll(manifestXml)) {
            protectedEntries.add("${m.groupValues[1].lowercase(Locale.US)}/${m.groupValues[2]}")
        }
        if (stagedAppResDir.isDirectory) {
            stagedAppResDir.listFiles()?.filter { it.isDirectory }?.forEach { subDir ->
                val baseType = subDir.name.substringBefore('-').lowercase(Locale.US)
                if (baseType == "values") return@forEach
                subDir.listFiles()?.filter { it.isFile }?.forEach { file ->
                    val stem = if (file.name.endsWith(".9.png", ignoreCase = true)) {
                        file.name.dropLast(6)
                    } else {
                        file.nameWithoutExtension
                    }
                    val key = "$baseType/$stem"
                    if (keepResources.any { GenericUiAndroidResourcePruner.matchesKeepPattern(key, it) }) {
                        protectedEntries.add(key)
                    }
                }
            }
        }
        if (protectedEntries.isEmpty()) return null
        configOut.parentFile?.mkdirs()
        configOut.writeText(
            protectedEntries.sorted().joinToString("\n") { "$it#no_collapse" } + "\n",
            StandardCharsets.UTF_8
        )
        return configOut
    }

    private fun omitLegacyMipmapsWhenAdaptivePresent(stagedAppResDir: File, keepResources: List<String>) {
        val anydpiMain = File(stagedAppResDir, "mipmap-anydpi-v26/ic_launcher.xml")
        if (!anydpiMain.isFile) return
        val legacyDensities = listOf("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi")
        for (density in legacyDensities) {
            val mipDir = File(stagedAppResDir, "mipmap-$density")
            if (!mipDir.isDirectory) continue
            for (name in listOf("ic_launcher.png", "ic_launcher_round.png")) {
                val f = File(mipDir, name)
                if (!f.isFile) continue
                val key = "mipmap/${f.nameWithoutExtension}"
                val rel = "mipmap-$density/$name"
                if (keepResources.any {
                        GenericUiAndroidResourcePruner.matchesKeepPattern(key, it) ||
                            GenericUiAndroidResourcePruner.matchesKeepPattern(rel, it)
                    }
                ) {
                    continue
                }
                f.delete()
            }
            if (mipDir.listFiles().isNullOrEmpty()) {
                mipDir.delete()
            }
        }
    }

    private fun convertPngDrawablesToWebp(stagedAppResDir: File, sdkDir: File) {
        val cwebp = resolveCwebpExecutable(sdkDir) ?: return
        stagedAppResDir.listFiles()?.filter { it.isDirectory }?.forEach { subDir ->
            val baseType = subDir.name.substringBefore('-').lowercase(Locale.US)
            if (baseType != "drawable" && baseType != "mipmap") return@forEach
            subDir.listFiles()?.filter { it.isFile && it.extension.equals("png", ignoreCase = true) }?.forEach { pngFile ->
                if (pngFile.name.endsWith(".9.png", ignoreCase = true)) return@forEach
                val webpFile = File(subDir, "${pngFile.nameWithoutExtension}.webp")
                val (exit, _) = executeProcess(
                    listOf(cwebp.absolutePath, "-q", "85", pngFile.absolutePath, "-o", webpFile.absolutePath)
                )
                if (exit == 0 && webpFile.isFile && webpFile.length() in 1L until pngFile.length()) {
                    pngFile.delete()
                } else if (webpFile.isFile) {
                    webpFile.delete()
                }
            }
        }
    }

    private fun resolveCwebpExecutable(sdkDir: File): File? {
        val isWin = System.getProperty("os.name").orEmpty().lowercase(Locale.US).contains("win")
        val exeName = if (isWin) "cwebp.exe" else "cwebp"
        val candidates = mutableListOf<File>()
        val pathEnv = System.getenv("PATH").orEmpty()
        for (dir in pathEnv.split(File.pathSeparatorChar)) {
            if (dir.isNotBlank()) candidates.add(File(dir, exeName))
        }
        candidates.add(File("/opt/homebrew/bin/$exeName"))
        candidates.add(File("/usr/local/bin/$exeName"))
        candidates.add(File(sdkDir, "platform-tools/$exeName"))
        return candidates.firstOrNull { it.isFile && it.canExecute() }
    }

    private fun stageAppAssets(
        rootDir: File,
        extractedAars: List<ExtractedAar>,
        stagedAssetsDir: File,
        stripDebugData: Boolean
    ) {
        val assetDirs = buildList {
            add(File(rootDir, "src/androidMain/assets"))
            add(File(rootDir, "src/commonMain/assets"))
            for (aar in extractedAars) {
                aar.assetsDir?.let { add(it) }
            }
        }.filter { it.isDirectory }
        for (assetRoot in assetDirs) {
            assetRoot.walkTopDown().filter { it.isFile }.forEach { assetFile ->
                val relPath = assetFile.relativeTo(assetRoot).invariantSeparatorsPath.trimStart('/')
                if (relPath.isEmpty() || shouldSkipPackagingEntry("assets/$relPath", stripDebugData)) return@forEach
                val target = File(stagedAssetsDir, relPath)
                if (!target.exists()) {
                    target.parentFile?.mkdirs()
                    assetFile.copyTo(target, overwrite = false)
                }
            }
        }
    }

    private fun filterStableIdsForExistingResources(
        idsFile: File?,
        stagedAppResDir: File,
        extractedAars: List<ExtractedAar>,
        workDir: File
    ): File? {
        if (idsFile == null || !idsFile.isFile) return null
        val existingKeys = hashSetOf<String>()
        val resRoots = buildList {
            if (stagedAppResDir.isDirectory) add(stagedAppResDir)
            extractedAars.forEach { aar -> aar.resDir?.let { add(it) } }
        }
        val valuesTagRegex = Regex("""<(string|color|dimen|integer|bool|style|array|plurals|attr)\b[^>]*\bname\s*=\s*"([^"]+)"""")
        for (root in resRoots) {
            root.listFiles()?.filter { it.isDirectory }?.forEach { subDir ->
                val baseType = subDir.name.substringBefore('-').lowercase(Locale.US)
                if (baseType == "values") {
                    subDir.listFiles()?.filter { it.isFile && it.extension.equals("xml", ignoreCase = true) }?.forEach { xml ->
                        for (m in valuesTagRegex.findAll(xml.readText())) {
                            existingKeys.add("${m.groupValues[1].lowercase(Locale.US)}/${m.groupValues[2].trim()}")
                        }
                    }
                } else {
                    subDir.listFiles()?.filter { it.isFile }?.forEach { f ->
                        val stem = if (f.name.endsWith(".9.png", ignoreCase = true)) f.name.dropLast(6) else f.nameWithoutExtension
                        existingKeys.add("$baseType/$stem")
                    }
                }
            }
        }
        val filteredLines = idsFile.readLines(StandardCharsets.UTF_8).filter { line ->
            val colonType = line.substringAfter(':', "").substringBefore('/').trim().lowercase(Locale.US)
            val entryName = line.substringAfter('/', "").substringBefore('=').trim()
            if (colonType == "id" || colonType == "styleable" || colonType == "attr" || colonType == "style" || colonType == "string" || colonType == "color") {
                true
            } else if (colonType.isNotEmpty() && entryName.isNotEmpty()) {
                "$colonType/$entryName" in existingKeys
            } else {
                true
            }
        }
        val out = File(workDir, "aapt2-stable-ids.txt")
        out.writeText(filteredLines.joinToString("\n") + "\n", StandardCharsets.UTF_8)
        return out
    }

    private fun collectServiceProviderClasses(inputJars: List<File>): List<String> {
        val providers = linkedSetOf<String>()
        for (jarFile in inputJars) {
            if (!jarFile.isFile || jarFile.length() == 0L) continue
            try {
                JarFile(jarFile).use { jf ->
                    val entries = jf.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        if (entry.isDirectory) continue
                        val name = entry.name.trimStart('/')
                        if (name.startsWith("META-INF/services/") && name.length > "META-INF/services/".length) {
                            jf.getInputStream(entry).bufferedReader(StandardCharsets.UTF_8).readLines().forEach { raw ->
                                val trimmed = raw.substringBefore('#').trim()
                                if (trimmed.isNotEmpty()) {
                                    providers.add(trimmed)
                                }
                            }
                        }
                    }
                }
            } catch (e: IOException) {
                logger.debug("Skipping unreadable JAR {} while scanning services: {}", jarFile.absolutePath, e.message)
            }
        }
        return providers.toList()
    }

    private fun runD8(
        d8Jar: File,
        androidJar: File,
        minSdk: Int,
        isRelease: Boolean,
        programJar: File,
        dexOutDir: File,
        workDir: File
    ) {
        val d8ArgsFile = File(workDir, "d8-args.txt")
        val argsLines = listOf(
            if (isRelease) "--release" else "--debug",
            "--min-api",
            minSdk.toString(),
            "--lib",
            androidJar.absolutePath,
            "--output",
            dexOutDir.absolutePath,
            programJar.absolutePath
        )
        d8ArgsFile.writeText(argsLines.joinToString("\n"), StandardCharsets.UTF_8)

        runCommand(
            listOf(
                resolveJavaExecutable().absolutePath,
                "-Xmx2048m",
                "-cp",
                d8Jar.absolutePath,
                "com.android.tools.r8.D8",
                "@${d8ArgsFile.absolutePath}"
            ),
            "d8"
        )

        val primaryDex = File(dexOutDir, "classes.dex")
        if (!primaryDex.isFile || primaryDex.length() == 0L) {
            throw GradleException("D8 did not produce classes.dex in ${dexOutDir.absolutePath}")
        }
    }

    internal fun assembleUnsignedApk(
        linkedApFile: File,
        dexOutDir: File,
        rootDir: File,
        buildDir: File,
        extractedAars: List<ExtractedAar>,
        allInputJars: List<File>,
        abiFilter: String,
        unsignedApk: File,
        extraJniLibsDirs: List<File> = emptyList(),
        alignSoTo16Kb: Boolean = pageSize16Kb.orNull != false
    ) {
        assembleUnsignedApkInternal(
            linkedApFile = linkedApFile,
            dexOutDir = dexOutDir,
            rootDir = rootDir,
            buildDir = buildDir,
            extractedAars = extractedAars,
            allInputJars = allInputJars,
            abiFilter = abiFilter,
            unsignedApk = unsignedApk,
            extraJniLibsDirs = extraJniLibsDirs,
            alignSoTo16Kb = alignSoTo16Kb
        )
    }

    internal fun assembleUnsignedApkInternal(
        linkedApFile: File,
        dexOutDir: File,
        rootDir: File,
        buildDir: File,
        extractedAars: List<ExtractedAar>,
        allInputJars: List<File>,
        abiFilter: String,
        unsignedApk: File,
        extraJniLibsDirs: List<File> = emptyList(),
        alignSoTo16Kb: Boolean = pageSize16Kb.orNull != false,
        stagedAssetsDirOverride: File? = null,
        stripDebugData: Boolean = false,
        unstrippedSymbolsOutDir: File? = null,
        workDir: File? = null
    ) {
        val addedEntries = HashSet<String>()
        val serviceFiles = LinkedHashMap<String, LinkedHashSet<String>>()
        val soAlignment = if (alignSoTo16Kb) 16384 else 4096
        val llvmStrip = if (stripDebugData) resolveLlvmStripExecutable() else null

        val countingOut = CountingOutputStream(BufferedOutputStream(FileOutputStream(unsignedApk)))
        ZipOutputStream(countingOut).use { zos ->
            zos.setLevel(Deflater.BEST_COMPRESSION)

            // 1. Copy linked resources and binary AndroidManifest.xml from linked.ap_, preserving STORED entries (especially resources.arsc)
            ZipFile(linkedApFile).use { apZip ->
                val entries = apZip.entries()
                while (entries.hasMoreElements()) {
                    val srcEntry = entries.nextElement()
                    if (srcEntry.isDirectory) continue
                    val entryName = srcEntry.name.trimStart('/')
                    if (entryName.isEmpty() || !addedEntries.add(entryName)) continue

                    val bytes = apZip.getInputStream(srcEntry).use { it.readBytes() }
                    if (srcEntry.method == ZipEntry.STORED || entryName == "resources.arsc" || isUncompressedMediaEntry(entryName)) {
                        val align = if (entryName.endsWith(".so", ignoreCase = true)) soAlignment else 4
                        writeStoredEntry(zos, countingOut, entryName, bytes, align)
                    } else {
                        val dstEntry = ZipEntry(entryName)
                        dstEntry.method = ZipEntry.DEFLATED
                        zos.putNextEntry(dstEntry)
                        zos.write(bytes)
                        zos.closeEntry()
                    }
                }
            }

            // 2. Add classes*.dex files from dexOutDir
            dexOutDir.listFiles()
                ?.filter { it.isFile && it.extension.equals("dex", ignoreCase = true) }
                ?.sortedBy { it.name }
                ?.forEach { dexFile ->
                    if (addedEntries.add(dexFile.name)) {
                        val dstEntry = ZipEntry(dexFile.name)
                        dstEntry.method = ZipEntry.DEFLATED
                        zos.putNextEntry(dstEntry)
                        dexFile.inputStream().buffered().use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }

            // 3. Add assets/** from stagedAssetsDirOverride or project and AARs
            if (stagedAssetsDirOverride != null) {
                if (stagedAssetsDirOverride.isDirectory) {
                    stagedAssetsDirOverride.walkTopDown().filter { it.isFile }.sortedBy { it.invariantSeparatorsPath }.forEach { assetFile ->
                        val relPath = "assets/" + assetFile.relativeTo(stagedAssetsDirOverride).invariantSeparatorsPath.trimStart('/')
                        if (!shouldSkipPackagingEntry(relPath, stripDebugData) && addedEntries.add(relPath)) {
                            if (isUncompressedMediaEntry(relPath)) {
                                writeStoredEntry(zos, countingOut, relPath, assetFile.readBytes(), 4)
                            } else {
                                val dstEntry = ZipEntry(relPath)
                                dstEntry.method = ZipEntry.DEFLATED
                                zos.putNextEntry(dstEntry)
                                assetFile.inputStream().buffered().use { it.copyTo(zos) }
                                zos.closeEntry()
                            }
                        }
                    }
                }
            } else {
                val assetDirs = buildList {
                    add(File(rootDir, "src/androidMain/assets"))
                    add(File(rootDir, "src/commonMain/assets"))
                    for (aar in extractedAars) {
                        aar.assetsDir?.let { add(it) }
                    }
                }.filter { it.isDirectory }

                for (assetRoot in assetDirs) {
                    assetRoot.walkTopDown().filter { it.isFile }.forEach { assetFile ->
                        val relPath = "assets/" + assetFile.relativeTo(assetRoot).invariantSeparatorsPath.trimStart('/')
                        if (!shouldSkipPackagingEntry(relPath, stripDebugData) && addedEntries.add(relPath)) {
                            if (isUncompressedMediaEntry(relPath)) {
                                writeStoredEntry(zos, countingOut, relPath, assetFile.readBytes(), 4)
                            } else {
                                val dstEntry = ZipEntry(relPath)
                                dstEntry.method = ZipEntry.DEFLATED
                                zos.putNextEntry(dstEntry)
                                assetFile.inputStream().buffered().use { it.copyTo(zos) }
                                zos.closeEntry()
                            }
                        }
                    }
                }
            }

            // 4. Add Kotlin .kotlin_builtins (dev only when stripDebugData == false) and collect META-INF/services/** from runtime/AAR jars
            for (jarFile in allInputJars) {
                if (!jarFile.isFile || jarFile.length() == 0L) continue
                try {
                    JarFile(jarFile).use { jf ->
                        val entries = jf.entries()
                        while (entries.hasMoreElements()) {
                            val entry = entries.nextElement()
                            if (entry.isDirectory) continue
                            val name = entry.name.trimStart('/')
                            if (name.isEmpty() || name.endsWith(".class")) continue
                            if (name.startsWith("META-INF/services/") && name.length > "META-INF/services/".length) {
                                val lines = jf.getInputStream(entry).bufferedReader(StandardCharsets.UTF_8).readLines()
                                val set = serviceFiles.getOrPut(name) { LinkedHashSet() }
                                lines.map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { set.add(it) }
                                continue
                            }
                            if (shouldSkipPackagingEntry(name, stripDebugData)) continue
                            if (name.endsWith(".kotlin_builtins") && addedEntries.add(name)) {
                                val dstEntry = ZipEntry(name)
                                dstEntry.method = ZipEntry.DEFLATED
                                zos.putNextEntry(dstEntry)
                                jf.getInputStream(entry).use { it.copyTo(zos) }
                                zos.closeEntry()
                            }
                        }
                    }
                } catch (e: IOException) {
                    logger.debug("Skipping unreadable JAR {} during APK entry scan: {}", jarFile.absolutePath, e.message)
                }
            }

            for ((servicePath, providers) in serviceFiles) {
                if (providers.isNotEmpty() && addedEntries.add(servicePath)) {
                    val dstEntry = ZipEntry(servicePath)
                    dstEntry.method = ZipEntry.DEFLATED
                    zos.putNextEntry(dstEntry)
                    zos.write((providers.joinToString("\n") + "\n").toByteArray(StandardCharsets.UTF_8))
                    zos.closeEntry()
                }
            }

            // 5. Add JNI native libraries (lib/<abi>/*.so) from project jniLibs, configured jniLibsDirs,
            // compiled consumer JNI outputs, AARs, and Kotlin/Native outputs
            val allowedAbis = if (abiFilter.isNotEmpty()) {
                setOf(abiFilter)
            } else {
                setOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
            }

            fun stageSoBytes(abi: String, soFile: File): ByteArray {
                if (!stripDebugData) return soFile.readBytes()
                if (unstrippedSymbolsOutDir != null) {
                    val backupFile = File(unstrippedSymbolsOutDir, "$abi/${soFile.name}")
                    backupFile.parentFile?.mkdirs()
                    soFile.copyTo(backupFile, overwrite = true)
                }
                if (llvmStrip == null) return soFile.readBytes()
                val tmpRoot = workDir ?: unsignedApk.parentFile ?: File(buildDir, "tmp")
                val strippedFile = File(tmpRoot, "stripped-so/$abi/${soFile.name}")
                strippedFile.parentFile?.mkdirs()
                val (exit, _) = executeProcess(
                    listOf(llvmStrip.absolutePath, "--strip-unneeded", "-o", strippedFile.absolutePath, soFile.absolutePath)
                )
                return if (exit == 0 && strippedFile.isFile && strippedFile.length() > 0L) {
                    strippedFile.readBytes()
                } else {
                    soFile.readBytes()
                }
            }

            fun stageAbiDirectory(jniRoot: File) {
                if (!jniRoot.isDirectory) return
                jniRoot.listFiles()?.filter { it.isDirectory && it.name in allowedAbis }?.forEach { abiDir ->
                    abiDir.walkTopDown()
                        .filter { it.isFile && it.extension.equals("so", ignoreCase = true) }
                        .sortedBy { it.name }
                        .forEach { soFile ->
                            val entryPath = "lib/${abiDir.name}/${soFile.name}"
                            if (addedEntries.add(entryPath)) {
                                writeStoredEntry(zos, countingOut, entryPath, stageSoBytes(abiDir.name, soFile), soAlignment)
                            }
                        }
                }
            }

            stageAbiDirectory(File(rootDir, "src/androidMain/jniLibs"))
            stageAbiDirectory(File(rootDir, "src/android/jniLibs"))
            for (configuredPath in jniLibsDirectories.orNull.orEmpty()) {
                val dir = File(configuredPath).let { if (it.isAbsolute) it else File(rootDir, it.path) }
                stageAbiDirectory(dir)
            }
            for (extraDir in extraJniLibsDirs) {
                stageAbiDirectory(extraDir)
            }
            stageAbiDirectory(File(buildDir, "intermediates/genericui_jni/android"))

            for (aar in extractedAars) {
                val jniDir = aar.jniDir ?: continue
                stageAbiDirectory(jniDir)
            }

            val nativeTargetDirMap = mapOf(
                "x86" to "androidNativeX86",
                "x86_64" to "androidNativeX64",
                "armeabi-v7a" to "androidNativeArm32",
                "arm64-v8a" to "androidNativeArm64"
            )
            for ((abi, kmpTargetName) in nativeTargetDirMap) {
                if (abi !in allowedAbis) continue
                val binTargetDir = File(buildDir, "bin/$kmpTargetName")
                if (!binTargetDir.isDirectory) continue
                binTargetDir.walkTopDown().filter { it.isFile && it.extension.equals("so", ignoreCase = true) }.forEach { soFile ->
                    val entryPath = "lib/$abi/${soFile.name}"
                    if (addedEntries.add(entryPath)) {
                        writeStoredEntry(zos, countingOut, entryPath, stageSoBytes(abi, soFile), soAlignment)
                    }
                }
            }
        }
    }

    private fun resolveLlvmStripExecutable(): File? {
        val isWin = System.getProperty("os.name").orEmpty().lowercase(Locale.US).contains("win")
        val llvmStripName = if (isWin) "llvm-strip.exe" else "llvm-strip"
        val konanDataDir = System.getenv("KONAN_DATA_DIR")?.trim()?.takeIf { it.isNotEmpty() }
            ?: File(System.getProperty("user.home").orEmpty(), ".konan").absolutePath
        val depsDir = File(konanDataDir, "dependencies")
        if (depsDir.isDirectory) {
            depsDir.listFiles()
                ?.filter { it.isDirectory && it.name.startsWith("llvm-") }
                ?.sortedWith { a, b -> compareVersionStrings(b.name, a.name) }
                ?.forEach { llvmDir ->
                    val candidate = File(llvmDir, "bin/$llvmStripName")
                    if (candidate.isFile && candidate.canExecute()) return candidate
                }
        }
        val pathEnv = System.getenv("PATH").orEmpty()
        for (dir in pathEnv.split(File.pathSeparatorChar)) {
            if (dir.isBlank()) continue
            val candidate = File(dir, llvmStripName)
            if (candidate.isFile && candidate.canExecute()) return candidate
        }
        val homebrewCandidates = listOf(
            File("/opt/homebrew/opt/llvm/bin/$llvmStripName"),
            File("/usr/local/opt/llvm/bin/$llvmStripName")
        )
        return homebrewCandidates.firstOrNull { it.isFile && it.canExecute() }
    }

    private fun writeStoredEntry(
        zos: ZipOutputStream,
        countingOut: CountingOutputStream,
        entryName: String,
        bytes: ByteArray,
        alignment: Int = 4
    ) {
        zos.flush()
        val crc = CRC32()
        crc.update(bytes)
        val entry = ZipEntry(entryName)
        entry.method = ZipEntry.STORED
        entry.size = bytes.size.toLong()
        entry.compressedSize = bytes.size.toLong()
        entry.crc = crc.value
        if (alignment > 1) {
            val nameLen = entryName.toByteArray(StandardCharsets.UTF_8).size
            val dataBase = countingOut.bytesWritten + 30L + nameLen.toLong()
            val rem = (dataBase % alignment.toLong()).toInt()
            val rawPad = if (rem == 0) 0 else (alignment - rem)
            val extraLen = if (rawPad in 1..3) rawPad + alignment else rawPad
            if (extraLen >= 4) {
                val extra = ByteArray(extraLen)
                val dataLen = extraLen - 4
                extra[0] = 0x35.toByte()
                extra[1] = 0xD9.toByte()
                extra[2] = (dataLen and 0xFF).toByte()
                extra[3] = ((dataLen ushr 8) and 0xFF).toByte()
                entry.extra = extra
            }
        }
        zos.putNextEntry(entry)
        zos.write(bytes)
        zos.closeEntry()
    }

    @JvmOverloads
    internal fun shouldSkipPackagingEntry(name: String, stripDebugData: Boolean = false): Boolean {
        val upper = name.uppercase()
        if (upper == "ANDROIDMANIFEST.XML" || upper == "RESOURCES.ARSC") return true
        if (upper.endsWith("/MODULE-INFO.CLASS") || upper == "MODULE-INFO.CLASS") return true
        if (stripDebugData) {
            if (upper.endsWith(".KOTLIN_BUILTINS")) return true
            if (upper == "DEBUGPROBESKT.BIN" || upper.endsWith("/DEBUGPROBESKT.BIN")) return true
            if (upper.startsWith("META-INF/") && upper.endsWith(".KOTLIN_MODULE")) return true
            if (upper == "KOTLIN-TOOLING-METADATA.JSON" || upper.endsWith("/KOTLIN-TOOLING-METADATA.JSON")) return true
        }
        if (upper.startsWith("META-INF/")) {
            if (upper.endsWith(".SF") ||
                upper.endsWith(".DSA") ||
                upper.endsWith(".RSA") ||
                upper.endsWith(".EC") ||
                upper.endsWith("MANIFEST.MF") ||
                upper.endsWith(".VERSION") ||
                upper.startsWith("META-INF/MAVEN/") ||
                upper.startsWith("META-INF/PROGUARD/") ||
                upper.startsWith("META-INF/COM.ANDROID.TOOLS/") ||
                upper.startsWith("META-INF/AL2.0") ||
                upper.startsWith("META-INF/LGPL2.1") ||
                upper.startsWith("META-INF/LICENSE") ||
                upper.startsWith("META-INF/NOTICE")
            ) {
                return true
            }
        }
        return false
    }

    private fun isValidDebugKeystore(file: File): Boolean {
        if (!file.isFile || file.length() <= 32L) return false
        return try {
            val ks = java.security.KeyStore.getInstance(file, "android".toCharArray())
            ks.aliases().hasMoreElements()
        } catch (_: Exception) {
            false
        }
    }

    private fun ensureDebugKeystore(workDir: File): File {
        val userHome = System.getProperty("user.home").orEmpty()
        val defaultKeystore = if (userHome.isNotEmpty()) {
            File(userHome, ".android/debug.keystore")
        } else {
            File(workDir, "debug.keystore")
        }
        if (isValidDebugKeystore(defaultKeystore)) {
            return defaultKeystore
        }

        val targetKeystore = if (defaultKeystore.isFile) {
            logger.warn("Existing debug keystore at {} is invalid or unreadable; falling back to workDir debug.keystore", defaultKeystore.absolutePath)
            File(workDir, "debug.keystore").also { workKs ->
                if (workKs.isFile && !isValidDebugKeystore(workKs)) {
                    workKs.delete()
                }
            }
        } else {
            try {
                defaultKeystore.parentFile?.mkdirs()
                defaultKeystore
            } catch (e: SecurityException) {
                logger.debug("Falling back to workDir debug.keystore: {}", e.message)
                File(workDir, "debug.keystore")
            }
        }

        if (!targetKeystore.isFile || targetKeystore.length() == 0L) {
            val keytool = resolveKeytoolExecutable()
            runCommand(
                listOf(
                    keytool.absolutePath,
                    "-genkeypair",
                    "-v",
                    "-keystore",
                    targetKeystore.absolutePath,
                    "-storepass",
                    "android",
                    "-alias",
                    "androiddebugkey",
                    "-keypass",
                    "android",
                    "-keyalg",
                    "RSA",
                    "-keysize",
                    "2048",
                    "-validity",
                    "10000",
                    "-dname",
                    "CN=Android Debug,O=Android,C=US"
                ),
                "keytool -genkeypair"
            )
        }
        return targetKeystore
    }

    private fun resolveJavaExecutable(): File {
        val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
        val exeName = if (isWin) "java.exe" else "java"
        val javaHome = System.getProperty("java.home").orEmpty()
        if (javaHome.isNotEmpty()) {
            val candidate = File(javaHome, "bin/$exeName")
            if (candidate.isFile) return candidate
        }
        return File(exeName)
    }

    private fun resolveJavacExecutable(): File {
        val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
        val exeName = if (isWin) "javac.exe" else "javac"
        val javaHome = System.getProperty("java.home").orEmpty()
        if (javaHome.isNotEmpty()) {
            val candidate = File(javaHome, "bin/$exeName")
            if (candidate.isFile) return candidate
        }
        return File(exeName)
    }

    private fun resolveKeytoolExecutable(): File {
        val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
        val exeName = if (isWin) "keytool.exe" else "keytool"
        val javaHome = System.getProperty("java.home").orEmpty()
        if (javaHome.isNotEmpty()) {
            val candidate = File(javaHome, "bin/$exeName")
            if (candidate.isFile) return candidate
        }
        return File(exeName)
    }

    private fun runCommand(command: List<String>, stepName: String) {
        val (exitCode, output) = executeProcess(command)
        if (exitCode != 0) {
            throw GradleException("Android APK packaging step '$stepName' failed (exit $exitCode):\n$output")
        }
    }

    private fun executeProcess(command: List<String>): Pair<Int, String> {
        processExecutorForTesting?.let { return it(command) }
        val pb = ProcessBuilder(command)
        pb.redirectErrorStream(true)
        val process = pb.start()
        val output = BufferedInputStream(process.inputStream).bufferedReader(StandardCharsets.UTF_8).readText()
        val exitCode = process.waitFor()
        return exitCode to output
    }

    private fun compareVersionStrings(a: String, b: String): Int {
        val aParts = a.split('.', '-', '_').map { it.toIntOrNull() ?: 0 }
        val bParts = b.split('.', '-', '_').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(aParts.size, bParts.size)
        for (i in 0 until maxLen) {
            val av = aParts.getOrElse(i) { 0 }
            val bv = bParts.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return a.compareTo(b)
    }

    private fun isUncompressedMediaEntry(entryPath: String): Boolean {
        val fileName = entryPath.substringAfterLast('/')
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext.isNotEmpty() && ext in UNCOMPRESSED_MEDIA_EXTENSIONS
    }

    private companion object {
        val UNCOMPRESSED_MEDIA_EXTENSIONS = listOf(
            "mp4", "webm", "mkv", "mov", "m4v",
            "mp3", "wav", "ogg", "opus", "flac", "m4a", "aac"
        )
    }
}
