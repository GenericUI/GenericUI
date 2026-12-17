package com.nexustools.genericui.plugin

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.security.MessageDigest

/**
 * Packages the unified GenericUI Web distribution combining the compiled Kotlin/Wasm (`wasmJs`)
 * primary bundle, the compiled Kotlin/JS IR (`js`) fallback bundle, the project's Web icon
 * (preferring `.svg` for both the `#genericui-splash` icon and `<link rel="icon">` favicon),
 * optional W3C / MDN Progressive Web App `manifest.webmanifest` and installable WebApp `<head>` tags
 * (`allowInstallAsWebApp`), `genericui-loader.js`, and `index.html` with SHA-1 cache-busting hashes
 * appended to `<script type="loader-wasm">`, `<script type="loader-js">`, and `#genericui-loader-script`.
 */
abstract class GenericUiWebDistributionTask : DefaultTask() {

    @get:Input
    abstract val projectRootPath: Property<String>

    @get:Input
    abstract val projectBuildPath: Property<String>

    @get:Input
    abstract val baseName: Property<String>

    @get:Input
    abstract val appName: Property<String>

    @get:Input
    @get:Optional
    abstract val appVersion: Property<String>

    @get:Input
    @get:Optional
    abstract val gitHash: Property<String>

    @get:Input
    @get:Optional
    abstract val appDescription: Property<String>

    @get:Input
    @get:Optional
    abstract val themeColor: Property<String>

    @get:Input
    @get:Optional
    abstract val themeMode: Property<String>

    @get:Input
    @get:Optional
    abstract val lightThemeColors: MapProperty<String, String>

    @get:Input
    @get:Optional
    abstract val darkThemeColors: MapProperty<String, String>

    @get:Input
    @get:Optional
    abstract val hasCustomThemeOverrides: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val webIconPath: Property<String>

    @get:Input
    @get:Optional
    abstract val fallbackIconPath: Property<String>

    @get:Input
    @get:Optional
    abstract val linuxIconPath: Property<String>

    @get:Input
    @get:Optional
    abstract val macIconPath: Property<String>

    @get:Input
    @get:Optional
    abstract val windowsIconPath: Property<String>

    @get:Input
    @get:Optional
    abstract val webCssBundleFileName: Property<String>

    @get:Input
    @get:Optional
    abstract val globalStyleSheet: Property<String>

    @get:Input
    @get:Optional
    abstract val manifestEnabled: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val allowInstallAsWebApp: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val manifestFileName: Property<String>

    @get:Input
    @get:Optional
    abstract val manifestId: Property<String>

    @get:Input
    @get:Optional
    abstract val manifestName: Property<String>

    @get:Input
    @get:Optional
    abstract val manifestShortName: Property<String>

    @get:Input
    @get:Optional
    abstract val manifestDescription: Property<String>

    @get:Input
    @get:Optional
    abstract val manifestStartUrl: Property<String>

    @get:Input
    @get:Optional
    abstract val manifestScope: Property<String>

    @get:Input
    @get:Optional
    abstract val manifestDisplay: Property<String>

    @get:Input
    @get:Optional
    abstract val manifestDisplayOverride: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val manifestOrientation: Property<String>

    @get:Input
    @get:Optional
    abstract val manifestThemeColor: Property<String>

    @get:Input
    @get:Optional
    abstract val manifestBackgroundColor: Property<String>

    @get:Input
    @get:Optional
    abstract val manifestLang: Property<String>

    @get:Input
    @get:Optional
    abstract val manifestDir: Property<String>

    @get:Input
    @get:Optional
    abstract val manifestCategories: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val manifestPreferRelatedApplications: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val manifestAppleStatusBarStyle: Property<String>

    @get:Input
    @get:Optional
    abstract val manifestIcons: ListProperty<GenericUiWebManifestIconSpec>

    @get:Input
    @get:Optional
    abstract val manifestShortcuts: ListProperty<GenericUiWebManifestShortcutSpec>

    @get:Input
    @get:Optional
    abstract val buildVariant: Property<String>

    @get:Input
    @get:Optional
    abstract val includeTestScripts: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val serviceWorkerEnabled: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val serviceWorkerPluginPaths: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val serviceWorkerInlinePlugins: MapProperty<String, String>

    @get:Input
    @get:Optional
    abstract val serviceWorkerBinaryBaseNames: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val serviceWorkerOfflineUrls: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val upstreamResourceManifestPaths: ListProperty<String>

    @get:InputFiles
    @get:Optional
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val upstreamResourceClasspath: ConfigurableFileCollection

    @get:Input
    @get:Optional
    abstract val spiThemeScssChunks: ListProperty<String>

    @get:Optional
    @get:InputFiles
    abstract val jsOutputDirs: ConfigurableFileCollection

    @get:Optional
    @get:InputFiles
    abstract val jsTestOutputDirs: ConfigurableFileCollection

    @get:Optional
    @get:InputFiles
    abstract val wasmJsTestOutputDirs: ConfigurableFileCollection

    @get:Input
    @get:Optional
    abstract val enableJsRuntime: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val enableWasmRuntime: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val stripDebugData: Property<Boolean>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    init {
        includeTestScripts.convention(false)
        enableJsRuntime.convention(true)
        enableWasmRuntime.convention(true)
        stripDebugData.convention(false)
        serviceWorkerEnabled.convention(false)
        serviceWorkerPluginPaths.convention(emptyList())
        serviceWorkerInlinePlugins.convention(emptyMap())
        serviceWorkerBinaryBaseNames.convention(emptyList())
        serviceWorkerOfflineUrls.convention(emptyList())
        upstreamResourceManifestPaths.convention(emptyList())
        spiThemeScssChunks.convention(emptyList())
    }

    @TaskAction
    fun packageWebDistribution() {
        val outDir = outputDirectory.get().asFile
        outDir.mkdirs()

        val rootDir = File(projectRootPath.get())
        val buildDir = File(projectBuildPath.get())
        val resolvedBase = baseName.get().trim().ifEmpty { "app" }
        val resolvedTitle = appName.get().trim().ifEmpty { resolvedBase }
        val isInstallableWebApp = allowInstallAsWebApp.getOrElse(false)
        val isManifestActive = manifestEnabled.getOrElse(false) || isInstallableWebApp
        val swPluginSpecs = serviceWorkerPluginPaths.getOrElse(emptyList())
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val swInlinePlugins = serviceWorkerInlinePlugins.getOrElse(emptyMap())
        val swBinaryBases = serviceWorkerBinaryBaseNames.getOrElse(emptyList())
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val swOfflineUrls = serviceWorkerOfflineUrls.getOrElse(emptyList())
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val hasSwContributions = serviceWorkerEnabled.getOrElse(false) ||
            swPluginSpecs.isNotEmpty() ||
            swInlinePlugins.isNotEmpty() ||
            swBinaryBases.isNotEmpty()
        val isSwActive = isManifestActive || hasSwContributions
        val resolvedManifestFileName = manifestFileName.orNull?.trim().orEmpty().ifEmpty { "manifest.webmanifest" }

        // Clean any legacy directories/files so root dist/web only contains allowed root files + gui/ and app/
        cleanLegacyDistributionLayout(
            outDir = outDir,
            resolvedBase = resolvedBase,
            resolvedManifestFileName = resolvedManifestFileName,
            isManifestActive = isManifestActive,
            isSwActive = isSwActive,
            swBinaryBases = swBinaryBases
        )

        val guiDir = File(outDir, "gui").apply { mkdirs() }
        val appDir = File(outDir, "app").apply { mkdirs() }

        // 1. Copy packaged application resources into app/ preserving the exact folder structure of the app's resources,
        // and stage compiled GenericUI / extension resources into gui/
        copyCandidateResourcesToDistribution(rootDir, buildDir, appDir, guiDir)

        // 2. Resolve Web Icon (staging app icons into app/ and fallback GenericUI default icon into gui/)
        val projectIconFile = resolveProjectWebIconFile(rootDir)
        val iconTargetDir = if (projectIconFile != null) appDir else guiDir
        val iconPrefix = if (projectIconFile != null) "app" else "gui"
        val iconFile = projectIconFile ?: GenericUiDefaultIconProvider.ensureDefaultSvgIcon(rootDir, guiDir)
        val stagedIconFileName = if (iconFile.exists()) {
            val targetIcon = File(iconTargetDir, iconFile.name)
            if (iconFile.canonicalFile != targetIcon.canonicalFile) {
                targetIcon.parentFile?.mkdirs()
                iconFile.copyTo(targetIcon, overwrite = true)
            }
            iconFile.name
        } else {
            val defaultSvg = GenericUiDefaultIconProvider.ensureDefaultSvgIcon(rootDir, guiDir)
            defaultSvg.name
        }
        val stagedIconName = "$iconPrefix/$stagedIconFileName"

        // Ensure standard PWA & favicon icon files exist in iconTargetDir (res/ for app icon, gui/ for default icon)
        if (!File(iconTargetDir, "icon-192.png").exists()) {
            GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(iconFile, rootDir, iconTargetDir, "icon-192.png")
        }
        if (!File(iconTargetDir, "icon-512.png").exists()) {
            GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(iconFile, rootDir, iconTargetDir, "icon-512.png")
        }
        if (!File(iconTargetDir, "favicon.ico").exists()) {
            GenericUiDefaultIconProvider.ensureWindowsIcoFromSourceOrDefault(iconFile, rootDir, iconTargetDir, "favicon.ico")
        }

        // 3. Stage separated Wasm (wasm/<base>.wasm + wasm/<base>.wasm-loader.mjs) and JS-IR
        // (js/<base>.js) bundles, plus separated test-wasm/ and test-js/ bundles when requested.
        val stageJs = enableJsRuntime.getOrElse(true)
        val stageWasm = enableWasmRuntime.getOrElse(true)
        val requestedVariant = buildVariant.orNull?.trim()?.lowercase()
        val orderedWasmDirs = when (requestedVariant) {
            "development" -> listOf(
                File(buildDir, "dist/wasmJs/developmentExecutable"),
                File(buildDir, "compileSync/wasmJs/main/developmentExecutable/kotlin"),
                File(buildDir, "dist/wasmJs/productionExecutable"),
                File(buildDir, "compileSync/wasmJs/main/productionExecutable/kotlin")
            )
            "production" -> listOf(
                File(buildDir, "dist/wasmJs/productionExecutable"),
                File(buildDir, "compileSync/wasmJs/main/productionExecutable/kotlin"),
                File(buildDir, "dist/wasmJs/developmentExecutable"),
                File(buildDir, "compileSync/wasmJs/main/developmentExecutable/kotlin")
            )
            else -> listOf(
                File(buildDir, "dist/wasmJs/productionExecutable"),
                File(buildDir, "dist/wasmJs/developmentExecutable"),
                File(buildDir, "compileSync/wasmJs/main/productionExecutable/kotlin"),
                File(buildDir, "compileSync/wasmJs/main/developmentExecutable/kotlin")
            ).sortedByDescending { dir ->
                dir.listFiles()?.filter { it.isFile }?.maxOfOrNull { it.lastModified() } ?: 0L
            }
        }
        val wasmDirs = if (stageWasm) orderedWasmDirs.filter { it.exists() && it.isDirectory } else emptyList()

        val orderedJsDirs = when (requestedVariant) {
            "development" -> listOf(
                File(buildDir, "dist/js/developmentExecutable"),
                File(buildDir, "compileSync/js/main/developmentExecutable/kotlin"),
                File(buildDir, "dist/js/productionExecutable"),
                File(buildDir, "compileSync/js/main/productionExecutable/kotlin")
            )
            "production" -> listOf(
                File(buildDir, "dist/js/productionExecutable"),
                File(buildDir, "compileSync/js/main/productionExecutable/kotlin"),
                File(buildDir, "dist/js/developmentExecutable"),
                File(buildDir, "compileSync/js/main/developmentExecutable/kotlin")
            )
            else -> listOf(
                File(buildDir, "dist/js/productionExecutable"),
                File(buildDir, "dist/js/developmentExecutable"),
                File(buildDir, "compileSync/js/main/productionExecutable/kotlin"),
                File(buildDir, "compileSync/js/main/developmentExecutable/kotlin")
            ).sortedByDescending { dir ->
                dir.listFiles()?.filter { it.isFile }?.maxOfOrNull { it.lastModified() } ?: 0L
            }
        }
        val configuredJsDirs = if (stageJs) jsOutputDirs.files.filter { it.exists() && it.isDirectory } else emptyList()
        val jsDirs = (configuredJsDirs + orderedJsDirs.filter { it.exists() && it.isDirectory }).distinct()

        val stagedWasmRelPath = "wasm/$resolvedBase.wasm"
        val stagedWasmLoaderRelPath = "wasm/$resolvedBase.wasm-loader.mjs"
        val stagedJsRelPath = "js/$resolvedBase.js"
        val targetWasmFile = File(outDir, stagedWasmRelPath)
        val targetWasmLoaderFile = File(outDir, stagedWasmLoaderRelPath)
        val targetJsFile = File(outDir, stagedJsRelPath)

        var foundWasmBin: File? = null
        var foundWasmGlueJs: File? = null
        if (stageWasm) {
            for (dir in wasmDirs) {
                val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
                if (foundWasmBin == null) {
                    foundWasmBin = files.firstOrNull {
                        it.extension.equals("wasm", ignoreCase = true) && it.nameWithoutExtension.startsWith(resolvedBase)
                    } ?: files.filter { it.extension.equals("wasm", ignoreCase = true) }
                        .maxByOrNull { it.length() }
                }
                if (foundWasmGlueJs == null) {
                    foundWasmGlueJs = files.firstOrNull {
                        it.name == "$resolvedBase.wasm-loader.mjs" ||
                            it.name == "$resolvedBase.mjs" ||
                            it.name == "$resolvedBase.js" ||
                            it.name == "$resolvedBase-wasm-js.js"
                    } ?: files.firstOrNull {
                        it.extension in setOf("js", "mjs") &&
                            !it.name.endsWith(".uninstantiated.mjs") &&
                            it.name != "genericui-loader.js" &&
                            it.name != "loader.js"
                    }
                }
                if (foundWasmBin != null && foundWasmGlueJs != null) break
            }

            if (foundWasmBin != null && foundWasmBin.canonicalFile != targetWasmFile.canonicalFile) {
                targetWasmFile.parentFile?.mkdirs()
                foundWasmBin.copyTo(targetWasmFile, overwrite = true)
            }

            if (foundWasmGlueJs != null) {
                targetWasmLoaderFile.parentFile?.mkdirs()
                val stagedWasmLocalName = "$resolvedBase.wasm"
                var loaderText = foundWasmGlueJs.readText(Charsets.UTF_8)
                if (foundWasmBin != null && foundWasmBin.name != stagedWasmLocalName) {
                    loaderText = loaderText.replace(foundWasmBin.name, stagedWasmLocalName)
                }
                loaderText = Regex(""""([A-Za-z0-9_.-]+\.wasm)"""").replace(loaderText) {
                    "\"$stagedWasmLocalName\""
                }
                targetWasmLoaderFile.writeText(loaderText, Charsets.UTF_8)

                foundWasmGlueJs.parentFile?.listFiles()?.filter { companion ->
                    companion.isFile &&
                        companion.canonicalFile != foundWasmGlueJs.canonicalFile &&
                        companion.extension in setOf("mjs", "js") &&
                        companion.name != "loader.js" &&
                        companion.name != "genericui-loader.js" &&
                        (companion.name.endsWith(".uninstantiated.mjs") || companion.extension == "mjs")
                }?.forEach { companion ->
                    val dstCompanion = File(targetWasmLoaderFile.parentFile, companion.name)
                    var compText = companion.readText(Charsets.UTF_8)
                    if (foundWasmBin != null && foundWasmBin.name != stagedWasmLocalName) {
                        compText = compText.replace(foundWasmBin.name, stagedWasmLocalName)
                    }
                    compText = Regex(""""([A-Za-z0-9_.-]+\.wasm)"""").replace(compText) {
                        "\"$stagedWasmLocalName\""
                    }
                    dstCompanion.writeText(compText, Charsets.UTF_8)
                }
            }
        }

        var foundJsBundle: File? = null
        if (stageJs) {
            for (dir in jsDirs) {
                val jsFiles = dir.listFiles()?.filter {
                    it.isFile && it.extension == "js" && it.name != "genericui-loader.js" && it.name != "loader.js"
                }.orEmpty()
                foundJsBundle = jsFiles.firstOrNull { it.name == "$resolvedBase.js" }
                    ?: jsFiles.maxByOrNull { it.length() }
                if (foundJsBundle != null) break
            }
            if (foundJsBundle != null) {
                targetJsFile.parentFile?.mkdirs()
                foundJsBundle.copyTo(targetJsFile, overwrite = true)
            }
        }

        // Stage dedicated <swBase>.sw.wasm + <swBase>.sw.js worker bundles ONLY when a Web
        // @MainServiceWorker (or contributor with WebWorkerBinarySpec) opted in.
        for (swBase in swBinaryBases) {
            val targetSwWasmFile = File(outDir, "$swBase.sw.wasm")
            val targetSwJsFile = File(outDir, "$swBase.sw.js")
            val explicitSwWasm = wasmDirs.asSequence()
                .flatMap { it.listFiles()?.asSequence().orEmpty() }
                .firstOrNull { it.isFile && it.name == "$swBase.sw.wasm" }
                ?: foundWasmBin
            if (explicitSwWasm != null && explicitSwWasm.canonicalFile != targetSwWasmFile.canonicalFile) {
                explicitSwWasm.copyTo(targetSwWasmFile, overwrite = true)
            }
            val explicitSwJs = (wasmDirs + jsDirs).asSequence()
                .flatMap { it.listFiles()?.asSequence().orEmpty() }
                .firstOrNull { it.isFile && it.name == "$swBase.sw.js" }
                ?: foundWasmGlueJs
                ?: foundJsBundle
            if (explicitSwJs != null) {
                var swJsSourceText = explicitSwJs.readText(Charsets.UTF_8)
                if (explicitSwWasm != null && explicitSwWasm.name != "$swBase.sw.wasm") {
                    swJsSourceText = swJsSourceText.replace(explicitSwWasm.name, "$swBase.sw.wasm")
                }
                swJsSourceText = Regex(""""([A-Za-z0-9_.-]+\.wasm)"""").replace(swJsSourceText) {
                    "\"$swBase.sw.wasm\""
                }
                targetSwJsFile.writeText(swJsSourceText, Charsets.UTF_8)
            }
        }

        val stagedWasmSha1 = if (targetWasmFile.isFile) sha1HexOfFile(targetWasmFile) else sha1HexOfString(stagedWasmRelPath)
        val stagedWasmLoaderSha1 = if (targetWasmLoaderFile.isFile) sha1HexOfFile(targetWasmLoaderFile) else stagedWasmSha1
        val stagedJsSha1 = if (targetJsFile.isFile) sha1HexOfFile(targetJsFile) else sha1HexOfString(stagedJsRelPath)

        // 3b. When includeTestScripts is true, stage separated test-js/ and test-wasm/ bundles
        val testHarnessWasmTags = mutableListOf<String>()
        val testHarnessJsTags = mutableListOf<String>()
        if (includeTestScripts.getOrElse(false)) {
            val wasmRefRegex = Regex("""(['"])(\./)?([A-Za-z0-9_.-]+\.wasm)(['"])""")
            if (stageWasm) {
                val defaultTestWasmDirs = listOf(
                    File(buildDir, "compileSync/wasmJs/jestElectricRunner/jestElectricRunnerDevelopmentExecutable/kotlin"),
                    File(buildDir, "compileSync/wasmJs/jestElectricRunner/developmentExecutable/kotlin"),
                    File(buildDir, "dist/wasmJs/jestElectricRunnerDevelopmentExecutable"),
                    File(buildDir, "compileSync/wasmJs/kjestTest/kjestTestDevelopmentExecutable/kotlin"),
                    File(buildDir, "compileSync/wasmJs/kjestTest/developmentExecutable/kotlin"),
                    File(buildDir, "dist/wasmJs/kjestTestDevelopmentExecutable"),
                    File(buildDir, "compileSync/wasmJs/test/testDevelopmentExecutable/kotlin"),
                    File(buildDir, "compileSync/wasmJs/test/developmentExecutable/kotlin")
                )
                val candidateTestWasmDirs = (wasmJsTestOutputDirs.files + defaultTestWasmDirs)
                    .filter { it.exists() && it.isDirectory }
                    .distinctBy { it.canonicalPath }

                val wasmDirFiles = candidateTestWasmDirs.firstNotNullOfOrNull { dir ->
                    val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
                    if (files.any { it.extension.equals("wasm", ignoreCase = true) }) files else null
                }.orEmpty()

                val foundTestWasmBin: File? = wasmDirFiles.firstOrNull {
                    it.extension.equals("wasm", ignoreCase = true)
                }
                val preferredMjsName = foundTestWasmBin?.let { "${it.nameWithoutExtension}.mjs" }
                val foundTestWasmLoader: File? = wasmDirFiles.firstOrNull {
                    preferredMjsName != null && it.name == preferredMjsName
                } ?: wasmDirFiles.firstOrNull {
                    it.extension in setOf("mjs", "js") &&
                        !it.name.endsWith(".uninstantiated.mjs") &&
                        !it.name.endsWith(".import-object.mjs") &&
                        !it.name.endsWith(".js-builtins.mjs") &&
                        it.name != "custom-formatters.js" &&
                        it.name != "loader.js" &&
                        it.name != "genericui-loader.js"
                }

                val testWasmLocalName = "${resolvedBase}-test.wasm"
                val testWasmRel = "test-wasm/$testWasmLocalName"
                val testWasmLoaderRel = "test-wasm/${resolvedBase}-test.wasm-loader.mjs"
                val dstTestWasm = File(outDir, testWasmRel)
                val dstTestWasmLoader = File(outDir, testWasmLoaderRel)
                if (foundTestWasmBin != null) {
                    dstTestWasm.parentFile?.mkdirs()
                    foundTestWasmBin.copyTo(dstTestWasm, overwrite = true)
                }
                if (foundTestWasmLoader != null) {
                    dstTestWasmLoader.parentFile?.mkdirs()
                    var loaderText = foundTestWasmLoader.readText(Charsets.UTF_8)
                    if (foundTestWasmBin != null && foundTestWasmBin.name != testWasmLocalName) {
                        loaderText = loaderText.replace(foundTestWasmBin.name, testWasmLocalName)
                    }
                    loaderText = wasmRefRegex.replace(loaderText) { m ->
                        "${m.groupValues[1]}${m.groupValues[2]}$testWasmLocalName${m.groupValues[4]}"
                    }
                    dstTestWasmLoader.writeText(loaderText, Charsets.UTF_8)
                    foundTestWasmLoader.parentFile?.listFiles()?.filter { companion ->
                        companion.isFile &&
                            companion.canonicalFile != foundTestWasmLoader.canonicalFile &&
                            companion.extension in setOf("mjs", "js") &&
                            companion.name != "loader.js" &&
                            companion.name != "genericui-loader.js"
                    }?.forEach { companion ->
                        val dstComp = File(dstTestWasmLoader.parentFile, companion.name)
                        var compText = companion.readText(Charsets.UTF_8)
                        if (foundTestWasmBin != null && foundTestWasmBin.name != testWasmLocalName) {
                            compText = compText.replace(foundTestWasmBin.name, testWasmLocalName)
                        }
                        compText = wasmRefRegex.replace(compText) { m ->
                            "${m.groupValues[1]}${m.groupValues[2]}$testWasmLocalName${m.groupValues[4]}"
                        }
                        dstComp.writeText(compText, Charsets.UTF_8)
                    }
                }
                if (dstTestWasmLoader.isFile || dstTestWasm.isFile) {
                    val binSha = if (dstTestWasm.isFile) sha1HexOfFile(dstTestWasm) else sha1HexOfString(testWasmRel)
                    val loaderSha = if (dstTestWasmLoader.isFile) sha1HexOfFile(dstTestWasmLoader) else binSha
                    val srcRel = if (dstTestWasmLoader.isFile) testWasmLoaderRel else testWasmRel
                    val binAttr = if (dstTestWasm.isFile) """ data-wasm-binary="${escapeHtml(testWasmRel)}?$binSha"""" else ""
                    testHarnessWasmTags.add("""    <script type="loader-wasm" src="${escapeHtml(srcRel)}?$loaderSha"$binAttr></script>""")
                } else if (targetWasmLoaderFile.isFile || targetWasmFile.isFile) {
                    val loaderSrc = if (targetWasmLoaderFile.isFile) stagedWasmLoaderRelPath else stagedWasmRelPath
                    val binAttr = if (targetWasmFile.isFile) """ data-wasm-binary="$stagedWasmRelPath?$stagedWasmSha1"""" else ""
                    testHarnessWasmTags.add("""    <script type="loader-wasm" src="$loaderSrc?$stagedWasmLoaderSha1"$binAttr></script>""")
                }
            }

            if (stageJs) {
                val defaultTestJsDirs = listOf(
                    File(buildDir, "compileSync/js/jestElectricRunner/jestElectricRunnerDevelopmentExecutable/kotlin"),
                    File(buildDir, "compileSync/js/jestElectricRunner/developmentExecutable/kotlin"),
                    File(buildDir, "dist/js/jestElectricRunnerDevelopmentExecutable"),
                    File(buildDir, "compileSync/js/kjestTest/kjestTestDevelopmentExecutable/kotlin"),
                    File(buildDir, "compileSync/js/kjestTest/developmentExecutable/kotlin"),
                    File(buildDir, "dist/js/kjestTestDevelopmentExecutable"),
                    File(buildDir, "compileSync/js/test/testDevelopmentExecutable/kotlin"),
                    File(buildDir, "compileSync/js/test/developmentExecutable/kotlin"),
                    File(buildDir, "js/packages/${resolvedBase}-test/kotlin")
                )
                val candidateTestDirs = (jsTestOutputDirs.files + defaultTestJsDirs)
                    .filter { it.exists() && it.isDirectory }
                    .distinctBy { it.canonicalPath }

                val allFoundTestJs = candidateTestDirs.firstNotNullOfOrNull { dir ->
                    val files = dir.listFiles()?.filter {
                        it.isFile &&
                            it.extension.equals("js", ignoreCase = true) &&
                            it.name != "loader.js" &&
                            it.name != "genericui-loader.js" &&
                            it.name != "web-test-harness.js"
                    }?.sortedBy { it.name }.orEmpty()
                    files.takeIf { it.isNotEmpty() }
                }.orEmpty().distinctBy { it.name }

                val primaryTestJs = allFoundTestJs.firstOrNull { it.name.endsWith("-jestElectricRunner.js") }
                    ?: allFoundTestJs.firstOrNull { it.name.contains("jestElectricRunner", ignoreCase = true) }
                    ?: allFoundTestJs.firstOrNull { it.name == "${resolvedBase}-test.js" }
                    ?: allFoundTestJs.firstOrNull { it.name == "${resolvedBase}_test.js" }
                    ?: allFoundTestJs.firstOrNull { it.name.endsWith("-kjestTest.js") }
                    ?: allFoundTestJs.firstOrNull { it.name.contains("kjestTest", ignoreCase = true) }
                    ?: allFoundTestJs.maxByOrNull { it.length() }

                val stagedTestJsRel = "test-js/${resolvedBase}-test.js"
                if (primaryTestJs != null) {
                    val orderedTestJs = sortUmdJsFilesTopologically(allFoundTestJs, primaryTestJs)
                    for (jsFile in orderedTestJs) {
                        val isPrimary = jsFile.canonicalFile == primaryTestJs.canonicalFile
                        val relPath = if (isPrimary) stagedTestJsRel else "test-js/${jsFile.name}"
                        val dstFile = File(outDir, relPath)
                        dstFile.parentFile?.mkdirs()
                        if (jsFile.canonicalFile != dstFile.canonicalFile) {
                            jsFile.copyTo(dstFile, overwrite = true)
                        }
                        val fileHash = sha1HexOfFile(dstFile)
                        testHarnessJsTags.add("""    <script type="loader-js" src="${escapeHtml(relPath)}?$fileHash"></script>""")
                    }
                } else if (targetJsFile.isFile) {
                    testHarnessJsTags.add("""    <script type="loader-js" src="$stagedJsRelPath?$stagedJsSha1"></script>""")
                }
            }

            val harnessFile = File(outDir, "web-test-harness.js")
            harnessFile.writeText(WEB_TEST_HARNESS_JS_SOURCE, Charsets.UTF_8)
            val resolvedHarnessSha1 = sha1HexOfFile(harnessFile)
            testHarnessJsTags.add("""    <script type="loader-js" src="web-test-harness.js?$resolvedHarnessSha1"></script>""")
        }

        // 4. Stage compiled SASS/CSS app stylesheet into app/ (autoloaded via <link rel="stylesheet">),
        // compile & stage active extension stylesheets into gui/ext/<cat>/<ext>/styles/style.css,
        // and package local Bootstrap 5 + Bootstrap Icons + loading.svg into gui/
        val extensionStylesheetRelPaths = stageExtensionStyleSheets(outDir, guiDir)
        val extensionStylesheetTags = extensionStylesheetRelPaths.map { extRelPath ->
            val extFile = File(outDir, extRelPath)
            val extSha1 = if (extFile.isFile) sha1HexOfFile(extFile) else sha1HexOfString(extRelPath)
            val slug = extRelPath.removePrefix("gui/ext/").removeSuffix("/styles/style.css")
                .replace('/', '-').replace(Regex("[^a-zA-Z0-9_-]"), "-").lowercase()
            """    <link id="genericui-ext-$slug-css" rel="stylesheet" href="$extRelPath?$extSha1">"""
        }

        val appStylesheetRelPath = resolveAndStageAppStylesheet(rootDir, buildDir, appDir)
        val extraStylesheetTag = if (appStylesheetRelPath != null) {
            val dstCss = File(outDir, appStylesheetRelPath)
            val cssHash = if (dstCss.isFile) sha1HexOfFile(dstCss) else sha1HexOfString(appStylesheetRelPath)
            """    <link id="genericui-compiled-sass-css" rel="stylesheet" href="$appStylesheetRelPath?$cssHash">"""
        } else {
            ""
        }

        val (bootstrapCssSha1, bootstrapJsSha1, bootstrapIconsCssSha1) = stagePackagedBootstrapAssets(rootDir, guiDir)
        val loadingSvgFile = File(guiDir, "drawable/loading.svg")
        loadingSvgFile.parentFile?.mkdirs()
        loadingSvgFile.writeText(DEFAULT_LOADING_SVG_SOURCE, Charsets.UTF_8)

        // 5. Write loader.js and genericui-namespace.xml to root outDir, and gui/genericui.css to guiDir
        val loaderFile = File(outDir, "loader.js")
        loaderFile.writeText(LOADER_JS_SOURCE, Charsets.UTF_8)
        val loaderSha1 = sha1Hex(loaderFile)

        val namespaceXmlFile = File(outDir, "genericui-namespace.xml")
        namespaceXmlFile.writeText(NAMESPACE_XML_SOURCE, Charsets.UTF_8)
        val namespaceXmlSha1 = sha1Hex(namespaceXmlFile)

        val genericUiCssFile = File(guiDir, "genericui.css")
        val rawGenericUiCss = resolveGenericUiCssSource(rootDir)
        val genericUiCssText = if (stripDebugData.getOrElse(false)) {
            GenericUiStyleKotlinCodegen.minifyCssSafely(rawGenericUiCss)
        } else {
            rawGenericUiCss
        }
        genericUiCssFile.writeText(genericUiCssText, Charsets.UTF_8)
        val genericUiCssHash = sha1Hex(genericUiCssFile)

        // 5b. Pre-generate gui/genericui-theme.css when custom theme colors/overrides OR upstream/consumer theme.scss exist
        val buildThemeStylesheetTag = maybeGenerateBuildThemeCss(guiDir, rootDir)

        val activeHeadStylesheetPaths = linkedSetOf(
            "gui/bootstrap.min.css",
            "gui/bootstrap-icons.min.css",
            "gui/genericui.css"
        ).apply {
            addAll(extensionStylesheetRelPaths)
            if (buildThemeStylesheetTag.isNotBlank()) add("gui/genericui-theme.css")
            if (!appStylesheetRelPath.isNullOrBlank()) add(appStylesheetRelPath)
        }

        // 6. Scan packaged resources (gui/ and app/) and emit resources.json in root outDir with per-file SHA-1 hashes
        val resourceDescriptors = scanPackagedResources(outDir, resolvedManifestFileName, resolvedBase, activeHeadStylesheetPaths)
        val resourcesManifestJson = buildResourcesManifestJson(resourceDescriptors, pretty = true)
        val resourcesJsonFile = File(outDir, "resources.json")
        resourcesJsonFile.writeText(resourcesManifestJson, Charsets.UTF_8)
        val resourcesJsonSha1 = sha1HexOfFile(resourcesJsonFile)
        val inlineResourceManifestJson = buildResourcesManifestJson(resourceDescriptors, pretty = false)

        // 7. Generate W3C / MDN Progressive Web App manifest.webmanifest & unified root ./serviceworker.js if active
        val resolvedThemeColor = manifestThemeColor.orNull?.trim()?.takeIf { it.isNotEmpty() }
            ?: themeColor.orNull?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedLang = manifestLang.orNull?.trim().orEmpty().ifEmpty { "en" }
        val buildHash = sha1HexOfString("$resourcesJsonSha1:$stagedWasmSha1:$stagedJsSha1:$loaderSha1:$stagedJsRelPath").take(12)

        val resolvedSwPluginUrls = stageServiceWorkerPluginScripts(outDir, rootDir, buildDir, swPluginSpecs, swInlinePlugins)
        val offlineResourceList = collectOfflineResourcePaths(
            outDir = outDir,
            resolvedBase = resolvedBase,
            manifestFileName = resolvedManifestFileName,
            isManifestActive = isManifestActive,
            appStylesheetRelPath = appStylesheetRelPath,
            stagedIconName = stagedIconName,
            iconPrefix = iconPrefix,
            stagedWasmRelPath = stagedWasmRelPath,
            stagedJsRelPath = stagedJsRelPath,
            swPluginUrls = resolvedSwPluginUrls,
            swOfflineUrls = swOfflineUrls,
            swBinaryBases = swBinaryBases,
            resourceDescriptors = resourceDescriptors
        )

        if (isSwActive) {
            val swFile = File(outDir, "serviceworker.js")
            swFile.writeText(
                generateServiceWorkerJs(
                    offlineResources = offlineResourceList,
                    buildHash = buildHash,
                    pluginScriptUrls = resolvedSwPluginUrls,
                    wasmBaseNames = swBinaryBases
                ),
                Charsets.UTF_8
            )
        } else {
            File(outDir, "serviceworker.js").takeIf { it.exists() }?.delete()
        }

        val webManifestAndPwaLinks = run {
            val headTags = mutableListOf<String>()
            val resolvedWebAppVersion = appVersion.orNull?.trim().orEmpty()
            val resolvedWebGitHash = gitHash.orNull?.trim().orEmpty()
            if (resolvedWebAppVersion.isNotEmpty()) {
                headTags.add("""    <meta id="genericui-app-version" name="genericui-app-version" content="${escapeHtml(resolvedWebAppVersion)}">""")
            }
            if (resolvedWebGitHash.isNotEmpty()) {
                headTags.add("""    <meta id="genericui-git-commit" name="genericui-git-commit" content="${escapeHtml(resolvedWebGitHash)}">""")
            }
            headTags.add("""    <meta id="genericui-build-hash" content="${escapeHtml(buildHash)}">""")
            if (isSwActive) {
                headTags.add("""    <meta id="genericui-sw-enabled" content="true">""")
            }
            if (isManifestActive) {
                val manifestJson = generateWebManifestJson(
                    rootDir = rootDir,
                    outDir = outDir,
                    defaultTitle = resolvedTitle,
                    stagedIconName = stagedIconName,
                    iconPrefix = iconPrefix,
                    resolvedThemeColor = resolvedThemeColor ?: "#0d6efd",
                    offlineResources = offlineResourceList
                )
                val manifestFile = File(outDir, resolvedManifestFileName)
                manifestFile.writeText(manifestJson, Charsets.UTF_8)
                val manifestSha1 = sha1HexOfFile(manifestFile)

                val resolvedFullName = manifestName.orNull?.trim().orEmpty().ifEmpty { resolvedTitle }
                val resolvedShort = manifestShortName.orNull?.trim().orEmpty().ifEmpty { resolvedFullName }
                val effectiveTheme = resolvedThemeColor ?: "#0d6efd"
                val customIcons = manifestIcons.getOrElse(emptyList())
                val primaryTouchIcon = customIcons.firstOrNull()?.src?.trim()?.takeIf { it.isNotEmpty() }
                    ?: stagedIconName

                headTags.add("""    <link id="genericui-web-manifest" rel="manifest" href="${escapeHtml(resolvedManifestFileName)}?$manifestSha1" crossorigin="use-credentials">""")
                headTags.add("""    <meta id="genericui-theme-color" name="theme-color" content="${escapeHtml(effectiveTheme)}">""")
                if (isInstallableWebApp) {
                    val statusStyle = manifestAppleStatusBarStyle.orNull?.trim().orEmpty().ifEmpty { "black-translucent" }
                    headTags.add("""    <meta id="genericui-mobile-web-app-capable" name="mobile-web-app-capable" content="yes">""")
                    headTags.add("""    <meta id="genericui-apple-mobile-web-app-capable" name="apple-mobile-web-app-capable" content="yes">""")
                    headTags.add("""    <meta id="genericui-apple-mobile-web-app-status-bar-style" name="apple-mobile-web-app-status-bar-style" content="${escapeHtml(statusStyle)}">""")
                    headTags.add("""    <meta id="genericui-application-name" name="application-name" content="${escapeHtml(resolvedShort)}">""")
                    headTags.add("""    <meta id="genericui-apple-mobile-web-app-title" name="apple-mobile-web-app-title" content="${escapeHtml(resolvedShort)}">""")
                    if (!primaryTouchIcon.isNullOrBlank()) {
                        headTags.add("""    <link id="genericui-apple-touch-icon" rel="apple-touch-icon" href="${escapeHtml(primaryTouchIcon)}">""")
                    }
                }
            } else if (resolvedThemeColor != null) {
                headTags.add("""    <meta id="genericui-theme-color" name="theme-color" content="${escapeHtml(resolvedThemeColor)}">""")
            }
            headTags.joinToString("\n")
        }

        // ServiceWorker registration happens once inside loader.js after preloadAllResources() succeeds
        val serviceWorkerRegistrationScript = ""

        // 8. Generate index.html from template
        val faviconLink = if (stagedIconName.isNotBlank()) {
            val mimeType = inferIconMimeType(stagedIconName)
            """    <link id="genericui-favicon" rel="icon" type="$mimeType" href="$stagedIconName">"""
        } else {
            ""
        }

        val splashIconHtml = if (stagedIconName.isNotBlank()) {
            """            <img id="genericui-splash-icon" src="$stagedIconName" alt="Application Icon" class="genericui-splash-icon mb-3 rounded" width="64" height="64">"""
        } else {
            """            <i id="genericui-splash-icon" class="bi bi-layers-half fs-1 text-primary mb-3" aria-hidden="true"></i>"""
        }

        val resolvedThemeMode = when (themeMode.orNull?.trim()?.lowercase()) {
            "light" -> "light"
            "dark" -> "dark"
            else -> "auto"
        }

        val themeInitScript = if (resolvedThemeMode == "auto") {
            """    <script id="genericui-theme-init">(function(){var d=document.documentElement;var m=typeof window.matchMedia==="function"&&window.matchMedia("(prefers-color-scheme: dark)").matches?"dark":"light";d.setAttribute("data-bs-theme",m);d.classList.toggle("bs-theme-dark",m==="dark");d.classList.toggle("bs-theme-light",m==="light");d.style.colorScheme=m;})();</script>"""
        } else {
            ""
        }

        val resolvedWasmLoaderUrl = if (targetWasmLoaderFile.isFile) stagedWasmLoaderRelPath else stagedWasmRelPath
        val resolvedWasmBinaryAttr = if (targetWasmFile.isFile) """ data-wasm-binary="$stagedWasmRelPath?$stagedWasmSha1"""" else ""
        val wasmLoaderScriptTag = if (stageWasm) {
            """    <script type="loader-wasm" src="$resolvedWasmLoaderUrl?$stagedWasmLoaderSha1"$resolvedWasmBinaryAttr></script>"""
        } else {
            ""
        }
        val jsLoaderScriptTag = if (stageJs) {
            """    <script type="loader-js" src="$stagedJsRelPath?$stagedJsSha1"></script>"""
        } else {
            ""
        }
        val commonExtraStylesheets = (extensionStylesheetTags + listOf(buildThemeStylesheetTag, extraStylesheetTag))
            .filter { it.isNotBlank() }
            .joinToString("\n")

        val indexHtml = INDEX_HTML_TEMPLATE
            .replace("{{LANG}}", escapeHtml(resolvedLang))
            .replace("{{TITLE}}", escapeHtml(resolvedTitle))
            .replace("{{THEME_MODE}}", resolvedThemeMode)
            .replace("{{THEME_INIT_SCRIPT}}", themeInitScript)
            .replace("{{NAMESPACE_XML_URL}}", "genericui-namespace.xml")
            .replace("{{NAMESPACE_XML_HASH}}", namespaceXmlSha1)
            .replace("{{RESOURCES_JSON_URL}}", "resources.json")
            .replace("{{RESOURCES_JSON_HASH}}", resourcesJsonSha1)
            .replace("{{GENERICUI_CSS_URL}}", "gui/genericui.css")
            .replace("{{GENERICUI_CSS_HASH}}", genericUiCssHash)
            .replace("{{NAMESPACE_CSS}}", NAMESPACE_CSS_SOURCE)
            .replace("{{FAVICON_LINK}}", faviconLink)
            .replace("{{WEB_MANIFEST_AND_PWA_LINKS}}", webManifestAndPwaLinks)
            .replace("{{SPLASH_ICON}}", splashIconHtml)
            .replace("{{SPLASH_STATUS}}", "Initializing")
            .replace("{{SPLASH_PROGRESS_BAR_CLASS}}", "progress-bar progress-bar-striped progress-bar-animated")
            .replace("{{ROOT_CONTAINER_ID}}", "genericui-app")
            .replace("{{BOOTSTRAP_CSS_URL}}", "gui/bootstrap.min.css?$bootstrapCssSha1")
            .replace("{{BOOTSTRAP_CSS_INTEGRITY}}", "")
            .replace("{{BOOTSTRAP_JS_URL}}", "gui/bootstrap.bundle.min.js?$bootstrapJsSha1")
            .replace("{{BOOTSTRAP_JS_INTEGRITY}}", "")
            .replace("{{CROSSORIGIN}}", "")
            .replace(""" integrity=""""""", "")
            .replace(""" crossorigin=""""""", "")
            .replace(
                "{{BOOTSTRAP_ICONS_LINK}}",
                """    <link id="genericui-bootstrap-icons-css" rel="stylesheet" href="gui/bootstrap-icons.min.css?$bootstrapIconsCssSha1">"""
            )
            .replace("{{EXTRA_STYLESHEETS}}", commonExtraStylesheets)
            .replace("{{RESOURCE_MANIFEST_JSON}}", inlineResourceManifestJson)
            .replace("{{EXTRA_SCRIPTS}}", serviceWorkerRegistrationScript)
            .replace("""    <script type="loader-wasm" src="{{WASM_LOADER_URL}}?{{WASM_LOADER_HASH}}"{{WASM_BINARY_ATTR}}></script>""", wasmLoaderScriptTag)
            .replace("""    <script type="loader-js" src="{{JS_URL}}?{{JS_HASH}}"></script>""", jsLoaderScriptTag)
            .replace("{{WASM_LOADER_URL}}", resolvedWasmLoaderUrl)
            .replace("{{WASM_LOADER_HASH}}", stagedWasmLoaderSha1)
            .replace("{{WASM_URL}}", stagedWasmRelPath)
            .replace("{{WASM_HASH}}", stagedWasmSha1)
            .replace("{{WASM_BINARY_ATTR}}", resolvedWasmBinaryAttr)
            .replace("{{JS_URL}}", stagedJsRelPath)
            .replace("{{JS_HASH}}", stagedJsSha1)
            .replace("{{LOADER_JS_URL}}", "loader.js")
            .replace("{{LOADER_JS_HASH}}", loaderSha1)
            .lineSequence()
            .filter { line -> line.isNotBlank() || !line.contains("{{") }
            .joinToString("\n")

        File(outDir, "index.html").writeText(indexHtml, Charsets.UTF_8)

        if (includeTestScripts.getOrElse(false)) {
            val defaultPinnedRuntime = when {
                stageWasm && !stageJs -> "wasmJs"
                stageJs && !stageWasm -> "js"
                else -> ""
            }
            val testHarnessHtml = TEST_HARNESS_HTML_TEMPLATE
                .replace("{{LANG}}", escapeHtml(resolvedLang))
                .replace("{{TITLE}}", escapeHtml(resolvedTitle))
                .replace("{{THEME_MODE}}", resolvedThemeMode)
                .replace("{{THEME_INIT_SCRIPT}}", themeInitScript)
                .replace("{{NAMESPACE_XML_URL}}", "genericui-namespace.xml")
                .replace("{{NAMESPACE_XML_HASH}}", namespaceXmlSha1)
                .replace("{{RESOURCES_JSON_URL}}", "resources.json")
                .replace("{{RESOURCES_JSON_HASH}}", resourcesJsonSha1)
                .replace("{{GENERICUI_CSS_URL}}", "gui/genericui.css")
                .replace("{{GENERICUI_CSS_HASH}}", genericUiCssHash)
                .replace("{{FAVICON_LINK}}", faviconLink)
                .replace("{{SPLASH_ICON}}", splashIconHtml)
                .replace("{{SPLASH_STATUS}}", "Initializing")
                .replace("{{SPLASH_PROGRESS_BAR_CLASS}}", "progress-bar progress-bar-striped progress-bar-animated")
                .replace("{{BOOTSTRAP_CSS_URL}}", "gui/bootstrap.min.css?$bootstrapCssSha1")
                .replace("{{BOOTSTRAP_CSS_INTEGRITY}}", "")
                .replace("{{BOOTSTRAP_JS_URL}}", "gui/bootstrap.bundle.min.js?$bootstrapJsSha1")
                .replace("{{BOOTSTRAP_JS_INTEGRITY}}", "")
                .replace("{{CROSSORIGIN}}", "")
                .replace(""" integrity=""""""", "")
                .replace(""" crossorigin=""""""", "")
                .replace(
                    "{{BOOTSTRAP_ICONS_LINK}}",
                    """    <link id="genericui-bootstrap-icons-css" rel="stylesheet" href="gui/bootstrap-icons.min.css?$bootstrapIconsCssSha1">"""
                )
                .replace("{{EXTRA_STYLESHEETS}}", commonExtraStylesheets)
                .replace("{{EXTRA_SCRIPTS}}", serviceWorkerRegistrationScript)
                .replace("{{DEFAULT_TEST_RUNTIME}}", defaultPinnedRuntime)
                .replace("{{TEST_WASM_TAGS}}", testHarnessWasmTags.joinToString("\n"))
                .replace("{{TEST_JS_TAGS}}", testHarnessJsTags.joinToString("\n"))
                .replace("{{LOADER_JS_URL}}", "loader.js")
                .replace("{{LOADER_JS_HASH}}", loaderSha1)
                .lineSequence()
                .filter { line -> line.isNotBlank() || !line.contains("{{") }
                .joinToString("\n")
            File(outDir, "test-harness.html").writeText(testHarnessHtml, Charsets.UTF_8)
        }
    }

    private fun sortUmdJsFilesTopologically(
        files: List<File>,
        primaryTestFile: File
    ): List<File> {
        val uniqueFiles = files.distinctBy { it.name }.sortedBy { it.name }
        val byName = uniqueFiles.associateBy { it.name }
        val depRegex = Regex("""(?:require\(|['"])\./([A-Za-z0-9_.\-]+\.js)['"]""")
        val depsByName = HashMap<String, List<String>>(uniqueFiles.size)
        for (file in uniqueFiles) {
            val header = try {
                file.bufferedReader(Charsets.UTF_8).use { reader ->
                    val buf = CharArray(8192)
                    val read = reader.read(buf)
                    if (read > 0) String(buf, 0, read) else ""
                }
            } catch (_: Throwable) {
                ""
            }
            val deps = depRegex.findAll(header)
                .map { it.groupValues[1] }
                .filter { it != file.name && it in byName }
                .distinct()
                .sorted()
                .toList()
            depsByName[file.name] = deps
        }

        val state = HashMap<String, Int>(uniqueFiles.size) // 1 = visiting, 2 = visited
        val ordered = ArrayList<File>(uniqueFiles.size)

        fun visit(name: String) {
            when (state[name]) {
                1, 2 -> return
            }
            state[name] = 1
            for (dep in depsByName[name].orEmpty()) {
                visit(dep)
            }
            state[name] = 2
            byName[name]?.let { ordered.add(it) }
        }

        for (file in uniqueFiles) {
            if (file.name != primaryTestFile.name) {
                visit(file.name)
            }
        }
        visit(primaryTestFile.name)
        return ordered
    }

    private fun maybeGenerateBuildThemeCss(guiDir: File, rootDir: File? = null): String {
        val themeCssFile = File(guiDir, "genericui-theme.css")
        val configuredPrimary = themeColor.orNull?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedMode = themeMode.orNull?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: "auto"
        val defaultLight = GenericUiThemeConfig.defaultLightColors()
        val defaultDark = GenericUiThemeConfig.defaultDarkColors()
        val lightInput = lightThemeColors.orNull.orEmpty().filterValues { it.isNotBlank() }
        val darkInput = darkThemeColors.orNull.orEmpty().filterValues { it.isNotBlank() }

        val resolvedLight = GenericUiThemeConfig.defaultLightColors(configuredPrimary).toMutableMap().apply {
            putAll(lightInput)
        }
        val resolvedDark = GenericUiThemeConfig.defaultDarkColors(configuredPrimary).toMutableMap().apply {
            putAll(darkInput)
        }

        val hasOverrides = (hasCustomThemeOverrides.orNull == true) ||
            (configuredPrimary != null && !configuredPrimary.equals(GenericUiThemeConfig.DEFAULT_PRIMARY_COLOR, ignoreCase = true)) ||
            (lightInput.isNotEmpty() && resolvedLight != defaultLight) ||
            (darkInput.isNotEmpty() && resolvedDark != defaultDark)

        val upstreamSources = upstreamResourceManifestPaths.getOrElse(emptyList()).map(::File) +
            upstreamResourceClasspath.files
        val upstreamThemeChunks = GenericUiModuleResourceManifestParser
            .readThemeTemplatesFromSources(upstreamSources)
            .map { "/* Upstream Theme Template: ${it.scopeId} */\n${it.rawScss}" }
        val spiChunks = spiThemeScssChunks.getOrElse(emptyList())
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val consumerThemeChunks = discoverConsumerThemeScss(rootDir)
        val allThemeSources = upstreamThemeChunks + spiChunks + consumerThemeChunks

        val compiledThemeTemplatesCss = if (allThemeSources.isNotEmpty()) {
            GenericUiSassCompileTask.compileThemeTemplatesToCss(
                sources = allThemeSources,
                lightPalette = resolvedLight,
                darkPalette = resolvedDark,
                themeMode = resolvedMode,
                minifyOutput = false,
                targetBackendMask = GenericUiBackendStyleMask.WEB
            ).trim()
        } else {
            ""
        }

        if (!hasOverrides && compiledThemeTemplatesCss.isEmpty()) {
            if (themeCssFile.exists()) {
                themeCssFile.delete()
            }
            return ""
        }

        val cssText = buildString {
            if (hasOverrides) {
                append(buildThemeOverrideCss(resolvedLight, resolvedDark))
            }
            if (compiledThemeTemplatesCss.isNotEmpty()) {
                if (isNotEmpty()) appendLine()
                appendLine("/* Compiled Upstream & Consumer theme.scss Rules */")
                appendLine(compiledThemeTemplatesCss)
            }
        }
        val finalThemeCss = if (stripDebugData.getOrElse(false)) {
            GenericUiStyleKotlinCodegen.minifyCssSafely(cssText)
        } else {
            cssText
        }
        themeCssFile.parentFile?.mkdirs()
        themeCssFile.writeText(finalThemeCss, Charsets.UTF_8)
        val themeCssSha1 = sha1HexOfFile(themeCssFile)
        return """    <link id="genericui-build-theme-css" rel="stylesheet" href="gui/genericui-theme.css?$themeCssSha1">"""
    }

    private fun resolveGenericUiCssSource(rootDir: File): String {
        val localCandidates = listOf(
            File(rootDir, "web/src/commonMain/resources/templates/genericui.css"),
            File(rootDir, "lib/GenericUI/web/src/commonMain/resources/templates/genericui.css"),
            File(rootDir, "../GenericUI/web/src/commonMain/resources/templates/genericui.css")
        )
        localCandidates.firstOrNull { it.isFile }?.let { file ->
            val text = file.readText(Charsets.UTF_8)
            if (text.isNotBlank()) return text
        }
        val classpathCandidates = listOf(
            "META-INF/genericui/templates/genericui.css",
            "templates/genericui.css"
        )
        for (cpPath in classpathCandidates) {
            val stream = GenericUiWebDistributionTask::class.java.classLoader.getResourceAsStream(cpPath)
                ?: Thread.currentThread().contextClassLoader?.getResourceAsStream(cpPath)
            if (stream != null) {
                val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                if (text.isNotBlank()) return text
            }
        }
        return GENERICUI_CSS_SOURCE
    }

    private fun stageExtensionStyleSheets(outDir: File, guiDir: File): List<String> {
        val stagedRelPaths = linkedSetOf<String>()
        val extRoot = File(guiDir, "ext")
        if (extRoot.isDirectory) {
            extRoot.walkTopDown()
                .filter {
                    it.isFile &&
                        !it.name.startsWith("_") &&
                        it.nameWithoutExtension.equals("style", ignoreCase = true) &&
                        it.extension.lowercase() in setOf("scss", "sass", "css") &&
                        it.parentFile?.name.equals("styles", ignoreCase = true)
                }
                .sortedBy { it.relativeTo(outDir).invariantSeparatorsPath }
                .forEach { srcFile ->
                    val cssRel = srcFile.relativeTo(outDir).invariantSeparatorsPath
                        .replace(Regex("\\.(scss|sass)$", RegexOption.IGNORE_CASE), ".css")
                    val targetCssFile = File(outDir, cssRel)
                    val shouldStripDebug = stripDebugData.getOrElse(false)
                    if (srcFile.extension.lowercase() in setOf("scss", "sass")) {
                        val compiled = GenericUiModuleStylePrecompiler.compileScssToWebCss(srcFile, minify = shouldStripDebug)
                        targetCssFile.parentFile?.mkdirs()
                        targetCssFile.writeText(if (compiled.isEmpty()) "" else compiled + "\n", Charsets.UTF_8)
                        stagedRelPaths.add(cssRel)
                    } else if (srcFile.canonicalFile == targetCssFile.canonicalFile) {
                        if (shouldStripDebug) {
                            val minified = GenericUiStyleKotlinCodegen.minifyCssSafely(srcFile.readText(Charsets.UTF_8))
                            targetCssFile.writeText(if (minified.isEmpty()) "" else minified + "\n", Charsets.UTF_8)
                        }
                        stagedRelPaths.add(cssRel)
                    }
                }
        }

        val upstreamSources = upstreamResourceManifestPaths.getOrElse(emptyList()).map(::File) +
            upstreamResourceClasspath.files
        if (upstreamSources.isNotEmpty()) {
            val manifests = GenericUiModuleResourceManifestParser.readManifestsFromSources(upstreamSources)
            for (manifest in manifests) {
                if (!manifest.scopePrefix.startsWith("gui/ext/")) continue
                for (entry in manifest.entries) {
                    if (entry.type != "STYLE") continue
                    val canonical = entry.canonicalRelativePath.replace('\\', '/').trimStart('/')
                    if (!canonical.startsWith("gui/ext/") || canonical.contains("/_")) continue
                    val fileName = canonical.substringAfterLast('/')
                    val stem = fileName.substringBeforeLast('.', fileName)
                    if (!stem.equals("style", ignoreCase = true) || fileName.startsWith("_")) continue
                    val ext = canonical.substringAfterLast('.', "").lowercase()
                    if (ext !in setOf("scss", "sass", "css")) continue
                    val cssRel = canonical.replace(Regex("\\.(scss|sass)$", RegexOption.IGNORE_CASE), ".css")
                    val targetCssFile = File(outDir, cssRel)
                    if (!targetCssFile.isFile) {
                        val rawSource = entry.textContent
                        val shouldStripDebug = stripDebugData.getOrElse(false)
                        if (!rawSource.isNullOrBlank()) {
                            val compiled = if (ext in setOf("scss", "sass")) {
                                val light = GenericUiThemeConfig.defaultLightColors(GenericUiThemeConfig.DEFAULT_PRIMARY_COLOR)
                                val dark = GenericUiThemeConfig.defaultDarkColors(GenericUiThemeConfig.DEFAULT_PRIMARY_COLOR)
                                val vars = GenericUiSassCompileTask.buildThemeScssVariables(light, light, dark, "auto")
                                GenericUiSassCompileTask.transformSassSourceToCssStatic(
                                    source = rawSource,
                                    minifyOutput = shouldStripDebug,
                                    initialVariables = vars,
                                    targetBackendMask = GenericUiBackendStyleMask.WEB
                                ).trim()
                            } else {
                                if (shouldStripDebug) {
                                    GenericUiStyleKotlinCodegen.minifyCssSafely(rawSource).trim()
                                } else {
                                    rawSource.trim()
                                }
                            }
                            targetCssFile.parentFile?.mkdirs()
                            targetCssFile.writeText(if (compiled.isEmpty()) "" else compiled + "\n", Charsets.UTF_8)
                        }
                    }
                    if (targetCssFile.isFile) {
                        stagedRelPaths.add(cssRel)
                    }
                }
            }
        }
        return stagedRelPaths.sorted()
    }

    private fun discoverConsumerThemeScss(rootDir: File?): List<String> {
        if (rootDir == null || !rootDir.isDirectory) return emptyList()
        val candidateDirs = listOf(
            File(rootDir, "src/commonMain/resources"),
            File(rootDir, "src/common/resources"),
            File(rootDir, "src/webMain/resources"),
            File(rootDir, "resources")
        )
        val chunks = mutableListOf<String>()
        val seenRelPaths = linkedSetOf<String>()
        for (resDir in candidateDirs) {
            if (!resDir.isDirectory) continue
            resDir.walkTopDown()
                .filter {
                    it.isFile &&
                        !it.name.startsWith("_") &&
                        it.nameWithoutExtension.equals("theme", ignoreCase = true) &&
                        it.extension.lowercase() in setOf("scss", "sass", "css")
                }
                .sortedBy { it.relativeTo(resDir).invariantSeparatorsPath }
                .forEach { file ->
                    val rel = file.relativeTo(resDir).invariantSeparatorsPath
                    if (seenRelPaths.add(rel)) {
                        val content = GenericUiSassCompileTask
                            .resolveSassImportsStatic(file, mutableSetOf(file.canonicalPath))
                            .trim()
                        if (content.isNotEmpty()) {
                            chunks.add("/* Consumer Theme: $rel */\n$content")
                        }
                    }
                }
        }
        return chunks
    }

    private fun buildThemeOverrideCss(
        lightColors: Map<String, String>,
        darkColors: Map<String, String>
    ): String = buildString {
        appendLine("/* Pre-generated GenericUI Theme Stylesheet (gui/genericui-theme.css) */")
        emitWebThemeScopeCss(":root, [data-bs-theme=\"light\"]", lightColors, isDark = false)
        appendLine()
        emitWebThemeScopeCss("[data-bs-theme=\"dark\"]", darkColors, isDark = true)
    }

    private fun StringBuilder.emitWebThemeScopeCss(
        scopeSelector: String,
        palette: Map<String, String>,
        isDark: Boolean
    ) {
        val primary = normalizeCssHex(palette[GenericUiThemeConfig.KEY_PRIMARY] ?: "#0d6efd")
        val secondary = normalizeCssHex(palette[GenericUiThemeConfig.KEY_SECONDARY] ?: "#6c757d")
        val accent = normalizeCssHex(palette[GenericUiThemeConfig.KEY_ACCENT] ?: primary)
        val success = normalizeCssHex(palette[GenericUiThemeConfig.KEY_SUCCESS] ?: "#198754")
        val danger = normalizeCssHex(palette[GenericUiThemeConfig.KEY_DANGER] ?: "#dc3545")
        val warning = normalizeCssHex(palette[GenericUiThemeConfig.KEY_WARNING] ?: "#ffc107")
        val info = normalizeCssHex(palette[GenericUiThemeConfig.KEY_INFO] ?: "#0dcaf0")
        val light = normalizeCssHex(palette[GenericUiThemeConfig.KEY_LIGHT] ?: "#f8f9fa")
        val dark = normalizeCssHex(palette[GenericUiThemeConfig.KEY_DARK] ?: "#212529")
        val background = normalizeCssHex(
            palette[GenericUiThemeConfig.KEY_BACKGROUND] ?: if (isDark) "#212529" else "#ffffff"
        )
        val surface = normalizeCssHex(
            palette[GenericUiThemeConfig.KEY_SURFACE] ?: if (isDark) "#2b3035" else "#f8f9fa"
        )
        val surfaceElevated = normalizeCssHex(
            palette[GenericUiThemeConfig.KEY_SURFACE_ELEVATED]
                ?: if (isDark) GenericUiThemeConfig.DEFAULT_DARK_SURFACE_ELEVATED else GenericUiThemeConfig.DEFAULT_LIGHT_SURFACE_ELEVATED
        )
        val textPrimary = normalizeCssHex(
            palette[GenericUiThemeConfig.KEY_TEXT_PRIMARY] ?: if (isDark) "#f8f9fa" else "#212529"
        )
        val textSecondary = normalizeCssHex(
            palette[GenericUiThemeConfig.KEY_TEXT_SECONDARY] ?: if (isDark) "#adb5bd" else "#6c757d"
        )
        val border = normalizeCssHex(
            palette[GenericUiThemeConfig.KEY_BORDER] ?: if (isDark) "#495057" else "#dee2e6"
        )

        val (pr, pg, pb) = parseHexRgb(primary)
        val linkHoverHex = scaleHexRgb(pr, pg, pb, if (isDark) 1.12 else 0.88)
        val onPrimaryHex = wcagContrastOnHex(primary)
        val (tr, tg, tb) = parseHexRgb(textPrimary)
        val (br, bg, bb) = parseHexRgb(border)

        appendLine("$scopeSelector {")
        appendLine("  color-scheme: ${if (isDark) "dark" else "light"};")
        emitBsCssVar("primary", primary)
        emitBsCssVar("secondary", secondary)
        emitBsCssVar("success", success)
        emitBsCssVar("danger", danger)
        emitBsCssVar("warning", warning)
        emitBsCssVar("info", info)
        emitBsCssVar("light", light)
        emitBsCssVar("dark", dark)
        appendLine("  --bs-link-color: $primary;")
        appendLine("  --bs-link-color-rgb: ${hexToRgbTuple(primary)};")
        appendLine("  --bs-link-hover-color: $linkHoverHex;")
        appendLine("  --bs-link-hover-color-rgb: ${hexToRgbTuple(linkHoverHex)};")
        appendLine("  --bs-focus-ring-color: rgba($pr, $pg, $pb, 0.25);")
        appendLine("  --bs-body-bg: $background;")
        appendLine("  --bs-body-bg-rgb: ${hexToRgbTuple(background)};")
        appendLine("  --bs-body-color: $textPrimary;")
        appendLine("  --bs-body-color-rgb: ${hexToRgbTuple(textPrimary)};")
        appendLine("  --bs-secondary-bg: $surface;")
        appendLine("  --bs-secondary-bg-rgb: ${hexToRgbTuple(surface)};")
        appendLine("  --bs-tertiary-bg: $surfaceElevated;")
        appendLine("  --bs-tertiary-bg-rgb: ${hexToRgbTuple(surfaceElevated)};")
        appendLine("  --bs-secondary-color: $textSecondary;")
        appendLine("  --bs-secondary-color-rgb: ${hexToRgbTuple(textSecondary)};")
        appendLine("  --bs-tertiary-color: $textSecondary;")
        appendLine("  --bs-tertiary-color-rgb: ${hexToRgbTuple(textSecondary)};")
        appendLine("  --bs-emphasis-color: $textPrimary;")
        appendLine("  --bs-emphasis-color-rgb: ${hexToRgbTuple(textPrimary)};")
        appendLine("  --bs-border-color: $border;")
        appendLine("  --bs-border-color-translucent: rgba($br, $bg, $bb, ${if (isDark) "0.65" else "0.55"});")
        appendLine("  --bs-modal-bg: $surfaceElevated;")
        appendLine("  --bs-modal-color: $textPrimary;")
        appendLine("  --bs-modal-border-color: $border;")
        appendLine("  --bs-card-bg: $surface;")
        appendLine("  --bs-card-cap-bg: $surfaceElevated;")
        appendLine("  --bs-card-color: $textPrimary;")
        appendLine("  --bs-card-border-color: $border;")
        appendLine("  --bs-dropdown-bg: $surfaceElevated;")
        appendLine("  --bs-dropdown-color: $textPrimary;")
        appendLine("  --bs-dropdown-border-color: $border;")
        appendLine("  --bs-dropdown-link-color: $textPrimary;")
        appendLine("  --bs-dropdown-link-hover-bg: rgba($pr, $pg, $pb, 0.14);")
        appendLine("  --bs-dropdown-link-hover-color: $textPrimary;")
        appendLine("  --bs-dropdown-link-active-bg: $primary;")
        appendLine("  --bs-dropdown-link-active-color: $onPrimaryHex;")
        appendLine("  --bs-popover-bg: $surfaceElevated;")
        appendLine("  --bs-popover-header-bg: $surface;")
        appendLine("  --bs-popover-body-color: $textPrimary;")
        appendLine("  --bs-popover-border-color: $border;")
        appendLine("  --bs-table-bg: transparent;")
        appendLine("  --bs-table-color: $textPrimary;")
        appendLine("  --bs-table-border-color: $border;")
        appendLine("  --bs-table-striped-bg: rgba($tr, $tg, $tb, 0.04);")
        appendLine("  --bs-table-hover-bg: rgba($tr, $tg, $tb, 0.08);")
        appendLine("  --genericui-theme-color: $primary;")
        appendLine("  --genericui-accent: $accent;")
        appendLine("}")

        val semanticVariants = listOf(
            "primary" to primary,
            "secondary" to secondary,
            "success" to success,
            "danger" to danger,
            "warning" to warning,
            "info" to info,
            "light" to light,
            "dark" to dark
        )
        for ((name, colorHex) in semanticVariants) {
            emitBsComponentRules(
                isDark = isDark,
                name = name,
                baseHex = colorHex,
                surfaceHex = surface,
                textPrimaryHex = textPrimary,
                textSecondaryHex = textSecondary,
                borderHex = border
            )
        }

        appendLine("${scopedWebRuleSelector(isDark, ".form-check-input:checked")} { background-color: $primary; border-color: $primary; }")
        appendLine("${scopedWebRuleSelector(isDark, ".form-range::-webkit-slider-thumb")} { background-color: $primary; }")
        appendLine("${scopedWebRuleSelector(isDark, ".form-range::-moz-range-thumb")} { background-color: $primary; }")
        appendLine("${scopedWebRuleSelector(isDark, ".nav-pills .nav-link.active")} { background-color: $primary; color: $onPrimaryHex; }")
    }

    private fun scopedWebRuleSelector(isDark: Boolean, selector: String): String =
        if (isDark) {
            "[data-bs-theme=\"dark\"] $selector"
        } else {
            "[data-bs-theme=\"light\"] $selector, :root:not([data-bs-theme=\"dark\"]):not([data-bs-theme=\"light\"]) $selector"
        }

    private fun StringBuilder.emitBsCssVar(name: String, hex: String) {
        appendLine("  --bs-$name: $hex;")
        appendLine("  --bs-$name-rgb: ${hexToRgbTuple(hex)};")
    }

    private fun StringBuilder.emitBsComponentRules(
        isDark: Boolean,
        name: String,
        baseHex: String,
        surfaceHex: String,
        textPrimaryHex: String,
        textSecondaryHex: String,
        borderHex: String
    ) {
        val (r, g, b) = parseHexRgb(baseHex)
        val fgHex = wcagContrastOnHex(baseHex)
        val hoverHex = scaleHexRgb(r, g, b, 0.90)
        val activeHex = scaleHexRgb(r, g, b, 0.84)

        val (sr, sg, sb) = parseHexRgb(surfaceHex)
        val (tr, tg, tb) = parseHexRgb(textPrimaryHex)
        val alertBgHex = if (isDark) {
            mixHexRgb(r, g, b, sr, sg, sb, 0.80)
        } else {
            mixHexRgb(r, g, b, 255, 255, 255, 0.82)
        }
        val alertBorderHex = if (isDark) {
            mixHexRgb(r, g, b, sr, sg, sb, 0.45)
        } else {
            mixHexRgb(r, g, b, 255, 255, 255, 0.62)
        }
        val alertColorHex = if (isDark) {
            mixHexRgb(r, g, b, tr, tg, tb, 0.65)
        } else {
            scaleHexRgb(r, g, b, 0.65)
        }

        appendLine("${scopedWebRuleSelector(isDark, ".btn-$name")} {")
        appendLine("  --bs-btn-color: $fgHex;")
        appendLine("  --bs-btn-bg: $baseHex;")
        appendLine("  --bs-btn-border-color: $baseHex;")
        appendLine("  --bs-btn-hover-color: $fgHex;")
        appendLine("  --bs-btn-hover-bg: $hoverHex;")
        appendLine("  --bs-btn-hover-border-color: $hoverHex;")
        appendLine("  --bs-btn-active-color: $fgHex;")
        appendLine("  --bs-btn-active-bg: $activeHex;")
        appendLine("  --bs-btn-active-border-color: $activeHex;")
        appendLine("  --bs-btn-disabled-color: $fgHex;")
        appendLine("  --bs-btn-disabled-bg: $baseHex;")
        appendLine("  --bs-btn-disabled-border-color: $baseHex;")
        appendLine("}")

        val outlineColorHex = if (isDark && name == "secondary") textPrimaryHex else baseHex
        val outlineBorderHex = if (isDark && name == "secondary") borderHex else baseHex
        val outlineDisabledColorHex = if (isDark && name == "secondary") textSecondaryHex else baseHex
        val outlineDisabledBorderHex = if (isDark && name == "secondary") borderHex else baseHex

        appendLine("${scopedWebRuleSelector(isDark, ".btn-outline-$name")} {")
        appendLine("  --bs-btn-color: $outlineColorHex;")
        appendLine("  --bs-btn-border-color: $outlineBorderHex;")
        appendLine("  --bs-btn-hover-color: $fgHex;")
        appendLine("  --bs-btn-hover-bg: $baseHex;")
        appendLine("  --bs-btn-hover-border-color: $baseHex;")
        appendLine("  --bs-btn-active-color: $fgHex;")
        appendLine("  --bs-btn-active-bg: $activeHex;")
        appendLine("  --bs-btn-active-border-color: $activeHex;")
        appendLine("  --bs-btn-disabled-color: $outlineDisabledColorHex;")
        appendLine("  --bs-btn-disabled-border-color: $outlineDisabledBorderHex;")
        appendLine("}")

        appendLine("${scopedWebRuleSelector(isDark, ".bg-$name")} { background-color: $baseHex !important; }")
        appendLine("${scopedWebRuleSelector(isDark, ".text-$name")} { color: $baseHex !important; }")
        appendLine("${scopedWebRuleSelector(isDark, ".border-$name")} { border-color: $baseHex !important; }")
        appendLine("${scopedWebRuleSelector(isDark, ".text-bg-$name")} { color: $fgHex !important; background-color: $baseHex !important; }")
        appendLine("${scopedWebRuleSelector(isDark, ".badge.bg-$name")} { color: $fgHex; background-color: $baseHex !important; }")
        appendLine("${scopedWebRuleSelector(isDark, ".progress-bar.bg-$name")} { background-color: $baseHex !important; }")
        appendLine("${scopedWebRuleSelector(isDark, ".alert-$name")} {")
        appendLine("  --bs-alert-color: $alertColorHex;")
        appendLine("  --bs-alert-bg: $alertBgHex;")
        appendLine("  --bs-alert-border-color: $alertBorderHex;")
        appendLine("}")
    }

    private fun srgbRelativeLuminance(r: Int, g: Int, b: Int): Double {
        fun linear(channel: Int): Double {
            val c = channel.coerceIn(0, 255) / 255.0
            return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * linear(r) + 0.7152 * linear(g) + 0.0722 * linear(b)
    }

    private fun wcagContrastOnHex(hex: String): String {
        val (r, g, b) = parseHexRgb(hex)
        return if (srgbRelativeLuminance(r, g, b) > 0.30) "#121212" else "#ffffff"
    }

    private fun mixHexRgb(r1: Int, g1: Int, b1: Int, r2: Int, g2: Int, b2: Int, weightSecond: Double): String {
        val w2 = weightSecond.coerceIn(0.0, 1.0)
        val w1 = 1.0 - w2
        val mr = (r1 * w1 + r2 * w2).toInt().coerceIn(0, 255)
        val mg = (g1 * w1 + g2 * w2).toInt().coerceIn(0, 255)
        val mb = (b1 * w1 + b2 * w2).toInt().coerceIn(0, 255)
        return "#%02x%02x%02x".format(mr, mg, mb)
    }

    private fun normalizeCssHex(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "#0d6efd"
        return if (trimmed.startsWith("#")) trimmed else "#$trimmed"
    }

    private fun parseHexRgb(hex: String): Triple<Int, Int, Int> {
        val clean = hex.trim().removePrefix("#")
        val full = when (clean.length) {
            3 -> "${clean[0]}${clean[0]}${clean[1]}${clean[1]}${clean[2]}${clean[2]}"
            6 -> clean
            8 -> clean.substring(0, 6)
            else -> "0d6efd"
        }
        val r = full.substring(0, 2).toIntOrNull(16) ?: 13
        val g = full.substring(2, 4).toIntOrNull(16) ?: 110
        val b = full.substring(4, 6).toIntOrNull(16) ?: 253
        return Triple(r, g, b)
    }

    private fun hexToRgbTuple(hex: String): String {
        val (r, g, b) = parseHexRgb(hex)
        return "$r, $g, $b"
    }

    private fun scaleHexRgb(r: Int, g: Int, b: Int, factor: Double): String {
        val sr = (r * factor).toInt().coerceIn(0, 255)
        val sg = (g * factor).toInt().coerceIn(0, 255)
        val sb = (b * factor).toInt().coerceIn(0, 255)
        return "#%02x%02x%02x".format(sr, sg, sb)
    }

    private fun cleanLegacyDistributionLayout(
        outDir: File,
        resolvedBase: String,
        resolvedManifestFileName: String,
        isManifestActive: Boolean,
        isSwActive: Boolean,
        swBinaryBases: List<String> = emptyList()
    ) {
        val allowedRootEntries = buildSet {
            add("index.html")
            add("test-harness.html")
            add("web-test-harness.js")
            add("loader.js")
            add("genericui-namespace.xml")
            add("resources.json")
            add("wasm")
            add("js")
            add("test-wasm")
            add("test-js")
            add("gui")
            add("app")
            if (isManifestActive) {
                add("manifest.webmanifest")
                add(resolvedManifestFileName)
            }
            if (isSwActive) {
                add("serviceworker.js")
                swBinaryBases.forEach { swBase ->
                    add("$swBase.sw.js")
                    add("$swBase.sw.wasm")
                }
            }
        }
        outDir.listFiles()?.forEach { child ->
            if (child.name !in allowedRootEntries) {
                child.deleteRecursively()
            }
        }
        File(outDir, "res").takeIf { it.exists() }?.deleteRecursively()
        File(outDir, "gui/genericui-sw.js").takeIf { it.exists() }?.delete()
        File(outDir, "genericui-sw.js").takeIf { it.exists() }?.delete()
    }

    private fun discoverAppSassRelativePaths(rootDir: File): Map<String, String> {
        val sourceCandidateDirs = listOf(
            File(rootDir, "src/commonMain/resources"),
            File(rootDir, "src/common/resources"),
            File(rootDir, "src/webMain/resources"),
            File(rootDir, "src/web/resources"),
            File(rootDir, "src/wasmJsMain/resources"),
            File(rootDir, "src/jsMain/resources"),
            File(rootDir, "src/main/resources"),
            File(rootDir, "resources")
        )
        val stemToRelCssPath = linkedMapOf<String, String>()
        for (candidateDir in sourceCandidateDirs) {
            if (!candidateDir.exists() || !candidateDir.isDirectory) continue
            candidateDir.walkTopDown().filter { it.isFile }.forEach { srcFile ->
                val ext = srcFile.extension.lowercase()
                if (ext in setOf("scss", "sass") && !srcFile.name.startsWith("_")) {
                    val relPath = srcFile.relativeTo(candidateDir).invariantSeparatorsPath
                    val relCss = relPath.replace(Regex("\\.(scss|sass)$", RegexOption.IGNORE_CASE), ".css")
                    stemToRelCssPath.putIfAbsent(srcFile.nameWithoutExtension, relCss)
                }
            }
        }
        return stemToRelCssPath
    }

    private fun copyWebCssOrFile(srcFile: File, dstFile: File, overwrite: Boolean) {
        val shouldStripDebug = stripDebugData.getOrElse(false)
        if (srcFile.extension.equals("css", ignoreCase = true)) {
            val rawCss = srcFile.readText(Charsets.UTF_8)
            if (GenericUiBackendStyleMask.containsGenericUiBackendDirective(rawCss)) {
                val webCss = GenericUiSassCompileTask.transformSassSourceToCssStatic(
                    source = rawCss,
                    minifyOutput = shouldStripDebug,
                    targetBackendMask = GenericUiBackendStyleMask.WEB
                )
                dstFile.parentFile?.mkdirs()
                dstFile.writeText(webCss, Charsets.UTF_8)
                return
            }
            if (shouldStripDebug) {
                dstFile.parentFile?.mkdirs()
                dstFile.writeText(GenericUiStyleKotlinCodegen.minifyCssSafely(rawCss), Charsets.UTF_8)
                return
            }
        }
        dstFile.parentFile?.mkdirs()
        srcFile.copyTo(dstFile, overwrite = overwrite)
    }

    private fun copyCandidateResourcesToDistribution(
        rootDir: File,
        buildDir: File,
        appDir: File,
        guiDir: File
    ) {
        val reservedFileNames = setOf(
            "index.html",
            "index.template.html",
            "loader.js",
            "genericui-loader.js",
            "genericui-sw.js",
            "serviceworker.js",
            "manifest.webmanifest",
            "resources-manifest.json",
            "resources.json",
            "genericui-namespace.xml",
            "genericui.css",
            "genericui-theme.css",
            "genericui-styles.css",
            "bootstrap.min.css",
            "bootstrap.bundle.min.js",
            "bootstrap-icons.min.css"
        )
        val guiMetadataFileNames = setOf(
            "genericui-resources.json",
            "genericui-resource-vars.css"
        )
        val sassStemToRelCss = discoverAppSassRelativePaths(rootDir)

        val shouldStripDebug = stripDebugData.getOrElse(false)
        val generatedWebResDir = File(buildDir, "generated/genericui/resources/backends/web")
        val hasGeneratedWebRes = generatedWebResDir.exists() && generatedWebResDir.isDirectory
        if (hasGeneratedWebRes) {
            generatedWebResDir.walkTopDown().filter { it.isFile }.forEach { srcFile ->
                val fileName = srcFile.name
                val ext = srcFile.extension.lowercase()
                if (ext in setOf("scss", "sass", "php") || (shouldStripDebug && ext == "map")) {
                    return@forEach
                }
                val relPath = srcFile.relativeTo(generatedWebResDir).invariantSeparatorsPath
                if (relPath.startsWith("META-INF/", ignoreCase = true) ||
                    relPath.startsWith("templates/", ignoreCase = true)
                ) {
                    return@forEach
                }
                if (fileName in guiMetadataFileNames) {
                    val dstGuiFile = File(guiDir, fileName)
                    if (srcFile.canonicalFile != dstGuiFile.canonicalFile) {
                        copyWebCssOrFile(srcFile, dstGuiFile, overwrite = true)
                    }
                    return@forEach
                }
                if (fileName in reservedFileNames || fileName in setOf("icon.png", "icon.ico", "icon.svg")) {
                    return@forEach
                }
                val dstFile = when {
                    relPath.startsWith("gui/") -> File(guiDir, relPath.removePrefix("gui/"))
                    relPath.startsWith("app/") -> File(appDir, relPath.removePrefix("app/"))
                    else -> File(appDir, relPath)
                }
                if (srcFile.canonicalFile != dstFile.canonicalFile) {
                    copyWebCssOrFile(srcFile, dstFile, overwrite = true)
                }
            }
        }

        val sourceCandidateDirs = listOf(
            File(rootDir, "src/commonMain/resources"),
            File(rootDir, "src/common/resources"),
            File(rootDir, "src/webMain/resources"),
            File(rootDir, "src/web/resources"),
            File(rootDir, "src/wasmJsMain/resources"),
            File(rootDir, "src/jsMain/resources"),
            File(rootDir, "src/main/resources"),
            File(rootDir, "resources")
        )
        val buildResourceDirs = listOf(
            File(buildDir, "processedResources/wasmJs/main"),
            File(buildDir, "processedResources/js/main")
        )

        for (candidateDir in (sourceCandidateDirs + buildResourceDirs)) {
            if (!candidateDir.exists() || !candidateDir.isDirectory) continue
            candidateDir.walkTopDown().filter { it.isFile }.forEach { srcFile ->
                val fileName = srcFile.name
                val ext = srcFile.extension.lowercase()
                if (fileName in reservedFileNames) return@forEach
                if (ext in setOf("scss", "sass", "php", "map")) return@forEach
                val relPath = srcFile.relativeTo(candidateDir).invariantSeparatorsPath
                if (relPath.startsWith("META-INF/", ignoreCase = true) ||
                    relPath.startsWith("templates/", ignoreCase = true)
                ) {
                    return@forEach
                }
                if (fileName in guiMetadataFileNames) {
                    val dstGuiFile = File(guiDir, fileName)
                    if (srcFile.canonicalFile != dstGuiFile.canonicalFile) {
                        copyWebCssOrFile(srcFile, dstGuiFile, overwrite = true)
                    }
                    return@forEach
                }
                val mappedRelPath = if (!relPath.contains('/') && ext == "css") {
                    sassStemToRelCss[srcFile.nameWithoutExtension] ?: relPath
                } else {
                    relPath
                }
                val dstFile = when {
                    mappedRelPath.startsWith("gui/") -> File(guiDir, mappedRelPath.removePrefix("gui/"))
                    mappedRelPath.startsWith("app/") -> File(appDir, mappedRelPath.removePrefix("app/"))
                    else -> File(appDir, mappedRelPath)
                }
                if (!dstFile.exists() && srcFile.canonicalFile != dstFile.canonicalFile) {
                    copyWebCssOrFile(srcFile, dstFile, overwrite = true)
                }
            }
        }
    }

    private fun resolveAndStageAppStylesheet(rootDir: File, buildDir: File, appDir: File): String? {
        val sassStemToRelCss = discoverAppSassRelativePaths(rootDir)
        val webCssDir = File(buildDir, "generated/genericui/web-css")
        val compiledCssDirs = listOf(
            webCssDir,
            File(buildDir, "generated/genericui/styles")
        ).filter { it.exists() && it.isDirectory }
        val stagedFromWebCss = mutableSetOf<File>()

        File(appDir, "genericui-theme.css").takeIf { it.exists() }?.delete()
        val excludedCssNames = setOf(
            "genericui.css",
            "genericui-styles.css",
            "genericui-theme.css",
            "bootstrap.min.css",
            "bootstrap-icons.min.css",
            "genericui-resource-vars.css"
        )
        for (cssDir in compiledCssDirs) {
            val isWebCssDir = cssDir.canonicalFile == webCssDir.canonicalFile
            cssDir.walkTopDown().filter { it.isFile && it.extension.equals("css", ignoreCase = true) }.forEach { cssFile ->
                if (cssFile.name in excludedCssNames) {
                    return@forEach
                }
                val relInCssDir = cssFile.relativeTo(cssDir).invariantSeparatorsPath.removePrefix("app/")
                val targetRelInApp = if (!relInCssDir.contains('/')) {
                    sassStemToRelCss[cssFile.nameWithoutExtension]?.removePrefix("app/") ?: relInCssDir
                } else {
                    relInCssDir
                }
                val dstFile = File(appDir, targetRelInApp)
                val dstCanonical = dstFile.canonicalFile
                if (!isWebCssDir && dstCanonical in stagedFromWebCss) {
                    return@forEach
                }
                if (cssFile.canonicalFile != dstCanonical) {
                    copyWebCssOrFile(cssFile, dstFile, overwrite = true)
                }
                val srcMapFile = File(cssFile.parentFile, "${cssFile.name}.map")
                val dstMapFile = File(dstFile.parentFile, "${dstFile.name}.map")
                if (stripDebugData.getOrElse(false)) {
                    if (dstMapFile.exists()) dstMapFile.delete()
                } else if (isWebCssDir && srcMapFile.isFile && srcMapFile.canonicalFile != dstMapFile.canonicalFile) {
                    dstMapFile.parentFile?.mkdirs()
                    srcMapFile.copyTo(dstMapFile, overwrite = true)
                }
                if (isWebCssDir) {
                    stagedFromWebCss.add(dstCanonical)
                }
                if (targetRelInApp.contains('/')) {
                    val duplicateRootCss = File(appDir, cssFile.name)
                    if (duplicateRootCss.isFile && duplicateRootCss.canonicalFile != dstCanonical) {
                        duplicateRootCss.delete()
                    }
                }
            }
        }

        val configuredGlobal = globalStyleSheet.orNull?.trim()?.takeIf { it.isNotEmpty() }
            ?: webCssBundleFileName.orNull?.trim()?.takeIf { it.isNotEmpty() }
        if (configuredGlobal != null) {
            val cleanConfigured = configuredGlobal
                .removePrefix("./")
                .removePrefix("/")
                .removePrefix("app/")
                .removePrefix("res/")
                .replace('\\', '/')
                .replace(Regex("\\.(scss|sass)$", RegexOption.IGNORE_CASE), ".css")
            val candidateInApp = File(appDir, cleanConfigured)
            if (candidateInApp.isFile) {
                return "app/$cleanConfigured"
            }
            val stem = File(cleanConfigured).nameWithoutExtension
            val mappedRel = sassStemToRelCss[stem]?.removePrefix("app/")
            if (mappedRel != null && File(appDir, mappedRel).isFile) {
                return "app/$mappedRel"
            }
            val matchingFileInApp = appDir.walkTopDown().firstOrNull {
                it.isFile && it.name.equals(File(cleanConfigured).name, ignoreCase = true)
            }
            if (matchingFileInApp != null) {
                return "app/${matchingFileInApp.relativeTo(appDir).invariantSeparatorsPath}"
            }
            // Search compiled CSS directories if not yet in appDir
            for (cssDir in compiledCssDirs) {
                val srcCss = File(cssDir, cleanConfigured).takeIf { it.isFile }
                    ?: File(cssDir, File(cleanConfigured).name).takeIf { it.isFile }
                if (srcCss != null) {
                    val dstInApp = File(appDir, cleanConfigured)
                    copyWebCssOrFile(srcCss, dstInApp, overwrite = true)
                    return "app/$cleanConfigured"
                }
            }
        }

        // Fallback: if compiledCssDirs produced a single primary stylesheet in appDir, autoload it
        for (cssDir in compiledCssDirs) {
            val firstCompiled = cssDir.walkTopDown().firstOrNull {
                it.isFile && it.extension.equals("css", ignoreCase = true) &&
                    it.name !in excludedCssNames
            }
            if (firstCompiled != null) {
                val relInCssDir = firstCompiled.relativeTo(cssDir).invariantSeparatorsPath.removePrefix("app/")
                val targetRelInApp = if (!relInCssDir.contains('/')) {
                    sassStemToRelCss[firstCompiled.nameWithoutExtension]?.removePrefix("app/") ?: relInCssDir
                } else {
                    relInCssDir
                }
                if (File(appDir, targetRelInApp).isFile) {
                    return "app/$targetRelInApp"
                }
            }
        }

        return null
    }

    private fun stagePackagedBootstrapAssets(rootDir: File, guiDir: File): Triple<String, String, String> {
        val assetRelPaths = listOf(
            "bootstrap.min.css",
            "bootstrap.bundle.min.js",
            "bootstrap-icons.min.css",
            "fonts/bootstrap-icons.woff2",
            "fonts/bootstrap-icons.woff"
        )
        val userDir = File(System.getProperty("user.dir") ?: ".")
        for (relPath in assetRelPaths) {
            val dstFile = File(guiDir, relPath)
            val candidates = listOf(
                dstFile,
                File(rootDir, "web/src/commonMain/resources/genericui/$relPath"),
                File(rootDir, "lib/GenericUI/web/src/commonMain/resources/genericui/$relPath"),
                File(rootDir, "../web/src/commonMain/resources/genericui/$relPath"),
                File(rootDir, "../../web/src/commonMain/resources/genericui/$relPath"),
                File(rootDir, "../../../web/src/commonMain/resources/genericui/$relPath"),
                File(userDir, "web/src/commonMain/resources/genericui/$relPath"),
                File(userDir, "../web/src/commonMain/resources/genericui/$relPath"),
                File(userDir, "../../web/src/commonMain/resources/genericui/$relPath"),
                File("D:/Projects/GenericUI/web/src/commonMain/resources/genericui/$relPath")
            )
            val srcFile = candidates.firstOrNull { it.exists() && it.isFile && it.length() > 256L }
            if (srcFile != null && srcFile.canonicalFile != dstFile.canonicalFile) {
                dstFile.parentFile?.mkdirs()
                srcFile.copyTo(dstFile, overwrite = true)
            }
        }
        val cssFile = File(guiDir, "bootstrap.min.css")
        val jsFile = File(guiDir, "bootstrap.bundle.min.js")
        val iconsCssFile = File(guiDir, "bootstrap-icons.min.css")
        return Triple(
            if (cssFile.isFile) sha1HexOfFile(cssFile) else sha1HexOfString("gui/bootstrap.min.css"),
            if (jsFile.isFile) sha1HexOfFile(jsFile) else sha1HexOfString("gui/bootstrap.bundle.min.js"),
            if (iconsCssFile.isFile) sha1HexOfFile(iconsCssFile) else sha1HexOfString("gui/bootstrap-icons.min.css")
        )
    }

    private fun scanPackagedResources(
        outDir: File,
        manifestFileName: String,
        resolvedBase: String,
        activeStylesheetPaths: Set<String> = emptySet()
    ): List<GenericUiWebResourceDescriptor> {
        val excludedPaths = setOf(
            "index.html",
            "test-harness.html",
            "loader.js",
            "genericui-loader.js",
            "web-test-harness.js",
            "genericui-sw.js",
            "gui/genericui-sw.js",
            "serviceworker.js",
            "manifest.webmanifest",
            manifestFileName,
            "resources.json",
            "resources-manifest.json",
            "$resolvedBase.js",
            "$resolvedBase.wasm"
        )

        val files = outDir.walkTopDown()
            .filter { it.isFile }
            .mapNotNull { file ->
                val relPath = file.relativeTo(outDir).invariantSeparatorsPath
                if (relPath in excludedPaths) return@mapNotNull null
                val lowerRel = relPath.lowercase()
                if (lowerRel.startsWith("meta-inf/") ||
                    lowerRel.startsWith("js/") ||
                    lowerRel.startsWith("wasm/") ||
                    lowerRel.startsWith("test-js/") ||
                    lowerRel.startsWith("test-wasm/") ||
                    lowerRel.endsWith(".sw.js") || lowerRel.endsWith(".sw.wasm") ||
                    lowerRel.endsWith(".php") || lowerRel.endsWith(".map") ||
                    lowerRel.endsWith(".scss") || lowerRel.endsWith(".sass") ||
                    lowerRel.endsWith(".wasm")
                ) return@mapNotNull null
                relPath
            }
            .sorted()
            .toList()

        val seenIds = mutableSetOf<String>()
        val descriptors = mutableListOf<GenericUiWebResourceDescriptor>()
        for (relPath in files) {
            val (type, baseName) = classifyResourceTypeAndName(relPath)
            val mimeType = inferResourceMimeType(relPath)
            val lastSlash = relPath.lastIndexOf('/')
            val lastDot = relPath.lastIndexOf('.')
            val stemPath = if (lastDot > lastSlash) relPath.substring(0, lastDot) else relPath
            var candidateId = stemPath.ifEmpty { "$type/$baseName" }
            if (!seenIds.add(candidateId)) {
                candidateId = relPath
                seenIds.add(candidateId)
            }
            val preloadMode = when {
                mimeType.startsWith("image/") || type == "drawable" || type == "images" -> "image"
                relPath in activeStylesheetPaths -> "active-link"
                mimeType == "text/css" || type == "styles" -> "preload-link"
                else -> "none"
            }
            val fileOnDisk = File(outDir, relPath)
            val fileHash = if (fileOnDisk.isFile) sha1HexOfFile(fileOnDisk) else sha1HexOfString(relPath)
            val fileSize = if (fileOnDisk.isFile) fileOnDisk.length() else 0L
            descriptors.add(
                GenericUiWebResourceDescriptor(
                    id = candidateId,
                    type = type,
                    name = baseName,
                    path = relPath,
                    hash = fileHash,
                    mimeType = mimeType,
                    size = fileSize,
                    preloadMode = preloadMode
                )
            )
        }
        val wasmFile = File(outDir, "wasm/$resolvedBase.wasm")
        if (wasmFile.isFile) {
            descriptors.add(
                GenericUiWebResourceDescriptor(
                    id = "wasm/$resolvedBase",
                    type = "wasm",
                    name = resolvedBase,
                    path = "wasm/$resolvedBase.wasm",
                    hash = sha1HexOfFile(wasmFile),
                    mimeType = "application/wasm",
                    size = wasmFile.length()
                )
            )
        }
        val wasmLoaderFile = File(outDir, "wasm/$resolvedBase.wasm-loader.mjs")
        if (wasmLoaderFile.isFile) {
            descriptors.add(
                GenericUiWebResourceDescriptor(
                    id = "wasm/$resolvedBase.wasm-loader",
                    type = "js",
                    name = "$resolvedBase.wasm-loader",
                    path = "wasm/$resolvedBase.wasm-loader.mjs",
                    hash = sha1HexOfFile(wasmLoaderFile),
                    mimeType = "application/javascript",
                    size = wasmLoaderFile.length()
                )
            )
        }
        val jsFile = File(outDir, "js/$resolvedBase.js")
        if (jsFile.isFile) {
            descriptors.add(
                GenericUiWebResourceDescriptor(
                    id = "js/$resolvedBase",
                    type = "js",
                    name = resolvedBase,
                    path = "js/$resolvedBase.js",
                    hash = sha1HexOfFile(jsFile),
                    mimeType = "application/javascript",
                    size = jsFile.length()
                )
            )
        }
        return descriptors
    }

    private fun classifyResourceTypeAndName(relPath: String): Pair<String, String> {
        val normalized = relPath.replace('\\', '/').trimStart('/')
        val segments = normalized.split('/').filter { it.isNotEmpty() }
        val fileName = segments.lastOrNull() ?: normalized
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val rawName = if (fileName.contains('.')) fileName.substringBeforeLast('.') else fileName
        val name = rawName.ifEmpty { fileName }

        val folderSegments = segments.dropLast(1)
        val primaryFolder = when {
            folderSegments.size >= 5 &&
                folderSegments[0].equals("gui", ignoreCase = true) &&
                folderSegments[1].equals("ext", ignoreCase = true) ->
                folderSegments[4].lowercase()
            folderSegments.size >= 2 && folderSegments[0].lowercase() in setOf("res", "gui", "app", "resources", "assets") ->
                folderSegments[1].lowercase()
            folderSegments.size == 1 && folderSegments[0].lowercase() in setOf("res", "gui", "app", "resources", "assets") ->
                ""
            folderSegments.isNotEmpty() ->
                folderSegments[0].lowercase()
            else -> ""
        }

        val type = when (primaryFolder) {
            "drawable", "drawables", "mipmap", "icons", "cursors", "cursor" -> "drawable"
            "images", "image", "img" -> "images"
            "styles", "style", "css", "scss", "sass" -> "styles"
            "raw", "scripts", "media", "audio", "video" -> "raw"
            "font", "fonts" -> "font"
            "values", "value" -> "values"
            "xml" -> "xml"
            "layout", "layouts" -> "layout"
            "menu", "menus" -> "menu"
            "res", "gui", "app", "resources", "assets", "" -> inferResourceTypeFromExtension(ext)
            else -> primaryFolder
        }
        return type to name
    }

    private fun inferResourceTypeFromExtension(ext: String): String =
        when (ext.lowercase()) {
            "css", "scss", "sass" -> "styles"
            "svg", "png", "jpg", "jpeg", "webp", "gif", "ico", "cur", "bmp" -> "drawable"
            "ttf", "otf", "woff", "woff2" -> "font"
            "xml" -> "xml"
            "js", "mjs" -> "raw"
            else -> "raw"
        }

    private fun inferResourceMimeType(fileName: String): String {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".css") -> "text/css"
            lower.endsWith(".scss") || lower.endsWith(".sass") -> "text/x-scss"
            lower.endsWith(".js") || lower.endsWith(".mjs") -> "application/javascript"
            lower.endsWith(".json") || lower.endsWith(".webmanifest") -> "application/json"
            lower.endsWith(".xml") -> "application/xml"
            lower.endsWith(".html") || lower.endsWith(".htm") -> "text/html"
            lower.endsWith(".svg") -> "image/svg+xml"
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".gif") -> "image/gif"
            lower.endsWith(".ico") || lower.endsWith(".cur") -> "image/x-icon"
            lower.endsWith(".bmp") -> "image/bmp"
            lower.endsWith(".woff2") -> "font/woff2"
            lower.endsWith(".woff") -> "font/woff"
            lower.endsWith(".ttf") -> "font/ttf"
            lower.endsWith(".otf") -> "font/otf"
            lower.endsWith(".mp4") || lower.endsWith(".m4v") -> "video/mp4"
            lower.endsWith(".webm") -> "video/webm"
            lower.endsWith(".mkv") -> "video/x-matroska"
            lower.endsWith(".mov") -> "video/quicktime"
            lower.endsWith(".mp3") -> "audio/mpeg"
            lower.endsWith(".wav") -> "audio/wav"
            lower.endsWith(".ogg") -> "audio/ogg"
            lower.endsWith(".opus") -> "audio/opus"
            lower.endsWith(".flac") -> "audio/flac"
            lower.endsWith(".m4a") -> "audio/mp4"
            lower.endsWith(".aac") -> "audio/aac"
            lower.endsWith(".wasm") -> "application/wasm"
            lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".csv") ||
                lower.endsWith(".glsl") || lower.endsWith(".wgsl") -> "text/plain"
            else -> "application/octet-stream"
        }
    }

    private fun buildResourcesManifestJson(
        descriptors: List<GenericUiWebResourceDescriptor>,
        pretty: Boolean
    ): String {
        if (descriptors.isEmpty()) {
            return if (pretty) "[]\n" else "[]"
        }
        return if (pretty) {
            val entries = descriptors.joinToString(",\n") { d ->
                buildString {
                    append("  {\n")
                    append("""    "id": "${escapeJson(d.id)}",""").append("\n")
                    append("""    "type": "${escapeJson(d.type)}",""").append("\n")
                    append("""    "name": "${escapeJson(d.name)}",""").append("\n")
                    append("""    "path": "${escapeJson(d.path)}",""").append("\n")
                    append("""    "hash": "${escapeJson(d.hash)}",""").append("\n")
                    append("""    "mimeType": "${escapeJson(d.mimeType)}",""").append("\n")
                    append("""    "size": ${d.size},""").append("\n")
                    append("""    "preloadMode": "${escapeJson(d.preloadMode)}"""").append("\n")
                    append("  }")
                }
            }
            "[\n$entries\n]\n"
        } else {
            val entries = descriptors.joinToString(",") { d ->
                """{"id":"${escapeJson(d.id)}","type":"${escapeJson(d.type)}","name":"${escapeJson(d.name)}","path":"${escapeJson(d.path)}","hash":"${escapeJson(d.hash)}","mimeType":"${escapeJson(d.mimeType)}","size":${d.size},"preloadMode":"${escapeJson(d.preloadMode)}"}"""
            }
            "[$entries]"
        }
    }

    private fun stageServiceWorkerPluginScripts(
        outDir: File,
        rootDir: File,
        buildDir: File,
        pluginSpecs: List<String>,
        inlinePlugins: Map<String, String> = emptyMap()
    ): List<String> {
        val stagedUrls = linkedSetOf<String>()
        for ((relPathRaw, content) in inlinePlugins) {
            val cleanRel = relPathRaw.replace('\\', '/').removePrefix("./").trimStart('/')
            if (cleanRel.isEmpty()) continue
            val dst = File(outDir, cleanRel)
            dst.parentFile?.mkdirs()
            dst.writeText(content, Charsets.UTF_8)
            stagedUrls.add("./$cleanRel")
        }
        if (pluginSpecs.isEmpty()) return stagedUrls.toList()
        pluginSpecs.forEach { spec ->
            val candidateFile = File(spec).let { f ->
                when {
                    f.isAbsolute -> f
                    File(outDir, spec.removePrefix("./").removePrefix("/")).isFile -> File(outDir, spec.removePrefix("./").removePrefix("/"))
                    File(buildDir, spec).isFile -> File(buildDir, spec)
                    File(rootDir, spec).isFile -> File(rootDir, spec)
                    else -> null
                }
            }
            if (candidateFile != null && candidateFile.isFile) {
                val outCanonical = outDir.canonicalFile
                val candCanonical = candidateFile.canonicalFile
                if (candCanonical.path.startsWith(outCanonical.path + File.separator)) {
                    stagedUrls.add("./${candCanonical.relativeTo(outCanonical).invariantSeparatorsPath}")
                } else {
                    val dst = File(File(outDir, "gui/sw-plugins"), candidateFile.name)
                    dst.parentFile?.mkdirs()
                    candidateFile.copyTo(dst, overwrite = true)
                    stagedUrls.add("./gui/sw-plugins/${candidateFile.name}")
                }
            } else {
                val normalized = spec.replace('\\', '/').removePrefix("./").removePrefix("/")
                if (normalized.isNotEmpty()) {
                    stagedUrls.add("./$normalized")
                }
            }
        }
        return stagedUrls.toList()
    }

    private fun collectOfflineResourcePaths(
        outDir: File,
        resolvedBase: String,
        manifestFileName: String,
        isManifestActive: Boolean,
        appStylesheetRelPath: String?,
        stagedIconName: String?,
        iconPrefix: String,
        stagedWasmRelPath: String,
        stagedJsRelPath: String,
        swPluginUrls: List<String>,
        swOfflineUrls: List<String> = emptyList(),
        swBinaryBases: List<String> = emptyList(),
        resourceDescriptors: List<GenericUiWebResourceDescriptor>
    ): List<String> {
        val paths = linkedSetOf<String>()
        paths.add("./")
        paths.add("index.html")
        if (isManifestActive) {
            paths.add(manifestFileName)
        }
        paths.add("genericui-namespace.xml")
        paths.add("loader.js")
        paths.add("resources.json")
        paths.add("gui/genericui.css")
        if (File(outDir, "gui/genericui-theme.css").isFile) {
            paths.add("gui/genericui-theme.css")
        }
        paths.add("gui/bootstrap.min.css")
        paths.add("gui/bootstrap.bundle.min.js")
        paths.add("gui/bootstrap-icons.min.css")
        paths.add("gui/drawable/loading.svg")
        if (!appStylesheetRelPath.isNullOrBlank()) {
            paths.add(appStylesheetRelPath)
        }
        if (File(outDir, stagedWasmRelPath).isFile) paths.add(stagedWasmRelPath)
        if (File(outDir, "wasm/$resolvedBase.wasm-loader.mjs").isFile) {
            paths.add("wasm/$resolvedBase.wasm-loader.mjs")
        }
        if (File(outDir, stagedJsRelPath).isFile) paths.add(stagedJsRelPath)
        swBinaryBases.forEach { swBase ->
            if (File(outDir, "$swBase.sw.wasm").isFile) {
                paths.add("$swBase.sw.wasm")
            }
            if (File(outDir, "$swBase.sw.js").isFile) {
                paths.add("$swBase.sw.js")
            }
        }
        swPluginUrls.forEach { pluginUrl ->
            val rel = pluginUrl.removePrefix("./").removePrefix("/")
            if (rel.isNotEmpty()) paths.add(rel)
        }
        swOfflineUrls.forEach { rawUrl ->
            val rel = rawUrl.removePrefix("./").removePrefix("/")
            if (rel.isNotEmpty()) paths.add(rel)
        }

        // Include all generated & configured icon files
        if (!stagedIconName.isNullOrBlank()) {
            paths.add(stagedIconName)
        }
        paths.add("$iconPrefix/icon-192.png")
        paths.add("$iconPrefix/icon-512.png")
        paths.add("$iconPrefix/favicon.ico")
        manifestIcons.getOrElse(emptyList()).forEach { spec ->
            val cleanSrc = spec.src.trim()
            if (cleanSrc.isNotEmpty()) {
                val fileName = File(cleanSrc).name
                val inIconDir = "$iconPrefix/$fileName"
                if (File(outDir, inIconDir).exists()) {
                    paths.add(inIconDir)
                } else {
                    paths.add(cleanSrc)
                }
            }
        }

        // Include all scanned application resource files
        resourceDescriptors.forEach { d ->
            paths.add(d.path)
        }

        // Include any remaining files in outDir (excluding serviceworker.js itself)
        outDir.walkTopDown().filter { it.isFile }.forEach { f ->
            val rel = f.relativeTo(outDir).invariantSeparatorsPath
            if (rel != "serviceworker.js" &&
                rel != "genericui-sw.js" &&
                rel != "gui/genericui-sw.js" &&
                !rel.startsWith("META-INF/", ignoreCase = true)
            ) {
                paths.add(rel)
            }
        }

        // Include any extension-contributed offline cache URLs
        val explicitExternalUrls = linkedSetOf<String>()
        swOfflineUrls.forEach { rawUrl ->
            val clean = rawUrl.trim()
            if (clean.isEmpty()) return@forEach
            if (clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true)) {
                paths.add(clean)
                explicitExternalUrls.add(clean)
            } else {
                val rel = clean.removePrefix("./").removePrefix("/")
                if (rel.isNotEmpty()) paths.add(rel)
            }
        }

        // Only list files that actually exist in the distribution: a single 404 makes the service worker's
        // cache.addAll() reject. "./" and index.html (and manifestFileName when enabled) are written after this list.
        val writtenLater = buildSet {
            add("./")
            add("index.html")
            if (isManifestActive) add(manifestFileName)
        }
        return paths.filter { p ->
            p in writtenLater ||
                p in explicitExternalUrls ||
                File(outDir, p.substringBefore('?')).isFile
        }
    }

    private fun resolveProjectWebIconFile(rootDir: File): File? {
        val configuredCandidates = listOfNotNull(
            webIconPath.orNull?.trim()?.takeIf { it.isNotEmpty() },
            fallbackIconPath.orNull?.trim()?.takeIf { it.isNotEmpty() },
            linuxIconPath.orNull?.trim()?.takeIf { it.isNotEmpty() },
            macIconPath.orNull?.trim()?.takeIf { it.isNotEmpty() },
            windowsIconPath.orNull?.trim()?.takeIf { it.isNotEmpty() }
        )
        val defaultCandidates = listOf(
            "icon.svg",
            "web-icon.svg",
            "favicon.svg",
            "src/webMain/resources/icon.svg",
            "src/commonMain/resources/icon.svg",
            "favicon.ico",
            "src/webMain/resources/favicon.ico",
            "src/commonMain/resources/favicon.ico",
            "icon.png",
            "src/webMain/resources/icon.png",
            "src/commonMain/resources/icon.png",
            "icon.ico",
            "src/commonMain/resources/icon.ico"
        )
        for (rel in configuredCandidates + defaultCandidates) {
            val f = File(rel).let { if (it.isAbsolute) it else File(rootDir, rel) }
            if (f.exists() && f.isFile) {
                return f
            }
        }
        return null
    }

    private fun inferIconMimeType(fileName: String): String {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".svg") -> "image/svg+xml"
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".ico") -> "image/x-icon"
            lower.endsWith(".webp") -> "image/webp"
            else -> "image/svg+xml"
        }
    }

    private fun sha1Hex(file: File): String =
        sha1HexOfBytes(file.readBytes())

    private fun sha1HexOfFile(file: File): String =
        sha1HexOfBytes(file.readBytes())

    private fun sha1HexOfString(text: String): String =
        sha1HexOfBytes(text.toByteArray(Charsets.UTF_8))

    private fun sha1HexOfBytes(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun buildManifestJson(
        rootDir: File,
        outDir: File,
        defaultTitle: String,
        stagedIconName: String?,
        iconPrefix: String = "app",
        resolvedThemeColor: String,
        offlineResources: List<String> = emptyList()
    ): String = generateWebManifestJson(
        rootDir = rootDir,
        outDir = outDir,
        defaultTitle = defaultTitle,
        stagedIconName = stagedIconName,
        iconPrefix = iconPrefix,
        resolvedThemeColor = resolvedThemeColor,
        offlineResources = offlineResources
    )

    internal fun generateWebManifestJson(
        rootDir: File,
        outDir: File,
        defaultTitle: String,
        stagedIconName: String?,
        iconPrefix: String = "app",
        resolvedThemeColor: String,
        offlineResources: List<String> = emptyList()
    ): String {
        val resolvedFullName = manifestName.orNull?.trim().orEmpty().ifEmpty { defaultTitle }
        val resolvedShort = manifestShortName.orNull?.trim().orEmpty().ifEmpty { resolvedFullName }
        val resolvedDesc = manifestDescription.orNull?.trim().orEmpty().ifEmpty {
            appDescription.orNull?.trim().orEmpty()
        }
        val resolvedId = manifestId.orNull?.trim().orEmpty()
        val resolvedLang = manifestLang.orNull?.trim().orEmpty().ifEmpty { "en" }
        val resolvedDir = manifestDir.orNull?.trim().orEmpty().ifEmpty { "auto" }
        val resolvedStartUrl = manifestStartUrl.orNull?.trim().orEmpty().ifEmpty { "./" }
        val resolvedScope = manifestScope.orNull?.trim().orEmpty().ifEmpty { "./" }
        val resolvedDisplay = manifestDisplay.orNull?.trim().orEmpty().ifEmpty { "standalone" }
        val resolvedOverrides = manifestDisplayOverride.getOrElse(emptyList()).map { it.trim() }.filter { it.isNotEmpty() }
        val resolvedOrientation = manifestOrientation.orNull?.trim().orEmpty().ifEmpty { "any" }
        val resolvedBgColor = manifestBackgroundColor.orNull?.trim().orEmpty().ifEmpty { "#121519" }
        val preferRelated = manifestPreferRelatedApplications.getOrElse(false)
        val resolvedCategories = manifestCategories.getOrElse(emptyList()).map { it.trim() }.filter { it.isNotEmpty() }
        val customIcons = manifestIcons.getOrElse(emptyList())
        val customShortcuts = manifestShortcuts.getOrElse(emptyList())
        val targetIconSubDir = File(outDir, iconPrefix).apply { mkdirs() }

        val effectiveIcons: List<GenericUiWebManifestIconSpec> = if (customIcons.isNotEmpty()) {
            customIcons.map { spec ->
                val localFile = File(spec.src).let { if (it.isAbsolute) it else File(rootDir, spec.src) }
                val finalSrc = if (localFile.exists() && localFile.isFile) {
                    val target = File(targetIconSubDir, localFile.name)
                    if (localFile.canonicalFile != target.canonicalFile) {
                        target.parentFile?.mkdirs()
                        localFile.copyTo(target, overwrite = true)
                    }
                    "$iconPrefix/${localFile.name}"
                } else {
                    spec.src
                }
                spec.copy(
                    src = finalSrc,
                    type = spec.type.ifBlank { inferIconMimeType(finalSrc) }
                )
            }
        } else if (stagedIconName != null) {
            val mime = inferIconMimeType(stagedIconName)
            if (mime == "image/svg+xml") {
                listOf(
                    GenericUiWebManifestIconSpec(
                        src = stagedIconName,
                        sizes = "any",
                        type = mime,
                        purpose = "any maskable"
                    ),
                    GenericUiWebManifestIconSpec(
                        src = stagedIconName,
                        sizes = "192x192 512x512",
                        type = mime,
                        purpose = "any maskable"
                    ),
                    GenericUiWebManifestIconSpec(
                        src = "$iconPrefix/icon-192.png",
                        sizes = "192x192",
                        type = "image/png",
                        purpose = "any maskable"
                    ),
                    GenericUiWebManifestIconSpec(
                        src = "$iconPrefix/icon-512.png",
                        sizes = "512x512",
                        type = "image/png",
                        purpose = "any maskable"
                    )
                )
            } else {
                listOf(
                    GenericUiWebManifestIconSpec(
                        src = stagedIconName,
                        sizes = "192x192",
                        type = mime,
                        purpose = "any maskable"
                    ),
                    GenericUiWebManifestIconSpec(
                        src = stagedIconName,
                        sizes = "512x512",
                        type = mime,
                        purpose = "any maskable"
                    )
                )
            }
        } else {
            emptyList()
        }

        val lines = mutableListOf<String>()
        if (resolvedId.isNotEmpty()) {
            lines.add("""  "id": "${escapeJson(resolvedId)}"""")
        }
        lines.add("""  "name": "${escapeJson(resolvedFullName)}"""")
        lines.add("""  "short_name": "${escapeJson(resolvedShort)}"""")
        if (resolvedDesc.isNotEmpty()) {
            lines.add("""  "description": "${escapeJson(resolvedDesc)}"""")
        }
        lines.add("""  "lang": "${escapeJson(resolvedLang)}"""")
        lines.add("""  "dir": "${escapeJson(resolvedDir)}"""")
        lines.add("""  "start_url": "${escapeJson(resolvedStartUrl)}"""")
        lines.add("""  "scope": "${escapeJson(resolvedScope)}"""")
        lines.add("""  "display": "${escapeJson(resolvedDisplay)}"""")
        if (resolvedOverrides.isNotEmpty()) {
            val ovJson = resolvedOverrides.joinToString(", ") { """"${escapeJson(it)}"""" }
            lines.add("""  "display_override": [$ovJson]""")
        }
        lines.add("""  "orientation": "${escapeJson(resolvedOrientation)}"""")
        lines.add("""  "theme_color": "${escapeJson(resolvedThemeColor)}"""")
        lines.add("""  "background_color": "${escapeJson(resolvedBgColor)}"""")
        lines.add("""  "prefer_related_applications": $preferRelated""")
        lines.add("""  "offline_enabled": true""")
        if (resolvedCategories.isNotEmpty()) {
            val catJson = resolvedCategories.joinToString(", ") { """"${escapeJson(it)}"""" }
            lines.add("""  "categories": [$catJson]""")
        }
        if (effectiveIcons.isNotEmpty()) {
            val iconsJson = effectiveIcons.joinToString(",\n") { icon ->
                buildString {
                    append("    {\n")
                    append("""      "src": "${escapeJson(icon.src)}",""").append("\n")
                    append("""      "sizes": "${escapeJson(icon.sizes.ifBlank { "any" })}",""").append("\n")
                    append("""      "type": "${escapeJson(icon.type.ifBlank { inferIconMimeType(icon.src) })}",""").append("\n")
                    append("""      "purpose": "${escapeJson(icon.purpose.ifBlank { "any maskable" })}"""").append("\n")
                    append("    }")
                }
            }
            lines.add("  \"icons\": [\n$iconsJson\n  ]")
        } else {
            lines.add("  \"icons\": []")
        }
        if (customShortcuts.isNotEmpty()) {
            val shortcutsJson = customShortcuts.joinToString(",\n") { sc ->
                buildString {
                    append("    {\n")
                    append("""      "name": "${escapeJson(sc.name)}",""").append("\n")
                    if (sc.shortName.isNotBlank()) {
                        append("""      "short_name": "${escapeJson(sc.shortName)}",""").append("\n")
                    }
                    if (sc.description.isNotBlank()) {
                        append("""      "description": "${escapeJson(sc.description)}",""").append("\n")
                    }
                    append("""      "url": "${escapeJson(sc.url.ifBlank { "./" })}"""").append("\n")
                    append("    }")
                }
            }
            lines.add("  \"shortcuts\": [\n$shortcutsJson\n  ]")
        }
        val resourcesJson = offlineResources.joinToString(",\n") { res ->
            """    "${escapeJson(res)}""""
        }
        if (resourcesJson.isNotEmpty()) {
            lines.add("  \"resources\": [\n$resourcesJson\n  ]")
        } else {
            lines.add("  \"resources\": []")
        }
        return "{\n" + lines.joinToString(",\n") + "\n}\n"
    }

    internal fun generateServiceWorkerJs(offlineResources: List<String>): String =
        generateServiceWorkerJs(
            offlineResources = offlineResources,
            buildHash = "v1",
            pluginScriptUrls = emptyList(),
            wasmBaseNames = emptyList()
        )

    internal fun generateServiceWorkerJs(
        offlineResources: List<String>,
        buildHash: String,
        pluginScriptUrls: List<String> = emptyList(),
        wasmBaseNames: List<String> = emptyList()
    ): String {
        val cleanHash = buildHash.trim().ifEmpty { "v1" }
        val resourceItems = offlineResources.joinToString(",\n") { res ->
            """        "${escapeJson(res)}""""
        }
        val importPluginsCode = if (pluginScriptUrls.isNotEmpty()) {
            val quoted = pluginScriptUrls.joinToString(", ") { "\"${escapeJson(it)}\"" }
            "    try { if (typeof importScripts === \"function\") { importScripts($quoted); } } catch (e) {}\n"
        } else {
            ""
        }
        val swWasmBasesLiteral = wasmBaseNames.joinToString(", ") { "\"${escapeJson(it)}\"" }
        return """/* GenericUI Unified Web & PWA Service Worker (serviceworker.js) */
(function (self) {
    "use strict";

    const BUILD_HASH = "${escapeJson(cleanHash)}";
    const CACHE_NAME = "genericui-offline-" + BUILD_HASH;
    const OFFLINE_RESOURCES = [
$resourceItems
    ];
    const SW_WASM_BASES = [$swWasmBasesLiteral];
    const plugins = [];

    function dispatchPluginHook(hookName, arg) {
        var tasks = [];
        for (var i = 0; i < plugins.length; i++) {
            var p = plugins[i];
            if (p && typeof p[hookName] === "function") {
                try {
                    var res = p[hookName](arg);
                    if (res !== undefined) {
                        tasks.push(Promise.resolve(res));
                    }
                } catch (err) {
                }
            }
        }
        return Promise.all(tasks);
    }

    self.GenericUiServiceWorker = {
        buildHash: BUILD_HASH,
        cacheName: CACHE_NAME,
        wasmBases: SW_WASM_BASES,
        getOfflineResources: function () {
            return OFFLINE_RESOURCES.slice();
        },
        registerPlugin: function (plugin) {
            if (plugin && typeof plugin === "object") {
                plugins.push(plugin);
            }
        }
    };

${importPluginsCode}    if (SW_WASM_BASES.length > 0 && typeof importScripts === "function" && !self.__genericuiSwBundlesLoaded) {
        self.__genericuiSwBundlesLoaded = true;
        for (var i = 0; i < SW_WASM_BASES.length; i++) {
            try {
                importScripts("./" + SW_WASM_BASES[i] + ".sw.js");
            } catch (err) {
                try {
                    if (self.console && typeof self.console.warn === "function") {
                        self.console.warn("[GenericUI SW] Failed to boot worker bundle " + SW_WASM_BASES[i] + ":", err);
                    }
                } catch (ignored) {}
            }
        }
    }

    self.addEventListener("install", function (event) {
        event.waitUntil(
            caches.open(CACHE_NAME).then(function (cache) {
                return Promise.all(
                    OFFLINE_RESOURCES.map(function (url) {
                        return cache.match(url, { ignoreSearch: true }).then(function (existing) {
                            if (existing) {
                                return;
                            }
                            return fetch(url, { credentials: "same-origin" }).then(function (resp) {
                                if (resp && resp.ok && resp.type !== "opaque") {
                                    return cache.put(url, resp);
                                }
                            }).catch(function () {});
                        });
                    })
                );
            }).then(function () {
                return dispatchPluginHook("onInstall", event);
            }).then(function () {
                return self.skipWaiting();
            })
        );
    });

    self.addEventListener("activate", function (event) {
        event.waitUntil(
            caches.keys().then(function (cacheNames) {
                return Promise.all(
                    cacheNames.map(function (name) {
                        if (name !== CACHE_NAME && name.indexOf("genericui-offline-") === 0) {
                            return caches.delete(name);
                        }
                        return Promise.resolve();
                    })
                );
            }).then(function () {
                return self.clients.claim();
            }).then(function () {
                return dispatchPluginHook("onActivate", event);
            })
        );
    });

    self.addEventListener("fetch", function (event) {
        for (var i = 0; i < plugins.length; i++) {
            var p = plugins[i];
            if (p && typeof p.onFetch === "function") {
                try {
                    var handled = p.onFetch(event);
                    if (handled === true) {
                        return;
                    }
                } catch (err) {
                }
            }
        }
        if (!event.request || event.request.method !== "GET") {
            return;
        }
        event.respondWith(
            caches.match(event.request, { ignoreSearch: true }).then(function (cachedResponse) {
                if (cachedResponse) {
                    return cachedResponse;
                }
                return fetch(event.request).then(function (networkResponse) {
                    if (networkResponse && networkResponse.ok && networkResponse.type !== "opaque") {
                        var responseClone = networkResponse.clone();
                        caches.open(CACHE_NAME).then(function (cache) {
                            cache.put(event.request, responseClone);
                        });
                    }
                    return networkResponse;
                }).catch(function () {
                    if (event.request.mode === "navigate") {
                        return caches.match("index.html", { ignoreSearch: true }) ||
                            caches.match("./", { ignoreSearch: true });
                    }
                    return Response.error();
                });
            })
        );
    });

    self.addEventListener("push", function (event) {
        event.waitUntil(dispatchPluginHook("onPush", event));
    });

    self.addEventListener("notificationclick", function (event) {
        event.waitUntil(dispatchPluginHook("onNotificationClick", event));
    });

    self.addEventListener("notificationclose", function (event) {
        event.waitUntil(dispatchPluginHook("onNotificationClose", event));
    });

    self.addEventListener("sync", function (event) {
        event.waitUntil(dispatchPluginHook("onSync", event));
    });

    self.addEventListener("message", function (event) {
        var result = dispatchPluginHook("onMessage", event);
        if (event && typeof event.waitUntil === "function") {
            event.waitUntil(result);
        }
    });
})(typeof self !== "undefined" ? self : this);
"""
    }

    private fun escapeJson(text: String): String =
        text.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    companion object {
        const val INDEX_HTML_TEMPLATE: String = """<!DOCTYPE html>
<html lang="{{LANG}}" xmlns:genericui="https://nexustools.com/ns/genericui" data-bs-theme="{{THEME_MODE}}">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>{{TITLE}}</title>
{{THEME_INIT_SCRIPT}}
    <link id="genericui-namespace-spec" rel="namespace" data-namespace-prefix="genericui" data-namespace-uri="https://nexustools.com/ns/genericui" type="application/xml" href="{{NAMESPACE_XML_URL}}?{{NAMESPACE_XML_HASH}}">
    <link id="genericui-resources-manifest" rel="resources" type="application/json" href="{{RESOURCES_JSON_URL}}?{{RESOURCES_JSON_HASH}}">
{{FAVICON_LINK}}
{{WEB_MANIFEST_AND_PWA_LINKS}}
    <link id="genericui-bootstrap-css" rel="stylesheet" href="{{BOOTSTRAP_CSS_URL}}" integrity="{{BOOTSTRAP_CSS_INTEGRITY}}" crossorigin="{{CROSSORIGIN}}">
{{BOOTSTRAP_ICONS_LINK}}
    <link id="genericui-css" rel="stylesheet" href="{{GENERICUI_CSS_URL}}?{{GENERICUI_CSS_HASH}}">
{{EXTRA_STYLESHEETS}}
</head>
<body class="bg-body text-body m-0 p-0">
    <div id="genericui-splash" class="genericui-splash position-fixed top-0 start-0 w-100 h-100 d-flex flex-column align-items-center justify-content-center bg-body text-body p-4">
        <div class="genericui-splash-content d-flex flex-column align-items-center justify-content-center w-100">
{{SPLASH_ICON}}
            <div id="genericui-splash-title" class="fw-semibold fs-5 mb-2 text-center">{{TITLE}}</div>
            <div id="genericui-splash-status" class="genericui-splash-status text-body-secondary small mb-3 text-center" data-status="initializing"><span id="genericui-splash-status-icon" class="genericui-splash-status-icon spinner-border spinner-border-sm" aria-hidden="true"></span><span id="genericui-splash-status-text" class="genericui-splash-status-text">{{SPLASH_STATUS}}</span></div>
            <div id="genericui-splash-progress" class="genericui-splash-progress progress w-100 mb-2" role="progressbar" aria-label="Application loading progress" aria-valuemin="0" aria-valuemax="100" aria-valuenow="0">
                <div id="genericui-splash-progress-bar" class="{{SPLASH_PROGRESS_BAR_CLASS}}" aria-valuenow="0"></div>
            </div>
            <div id="genericui-splash-error" class="genericui-splash-error alert alert-danger d-none text-start w-100 mt-3 mb-0 shadow-sm" role="alert">
                <div class="d-flex align-items-center mb-2">
                    <i class="bi bi-exclamation-triangle-fill me-2" aria-hidden="true"></i>
                    <strong id="genericui-splash-error-title">Error</strong>
                </div>
                <div id="genericui-splash-error-message" class="genericui-splash-error-message small fw-semibold mb-2"></div>
                <pre id="genericui-splash-error-stack" class="genericui-splash-error-stack small mb-0 p-2 bg-dark text-light rounded overflow-auto"></pre>
            </div>
        </div>
    </div>
    <genericui:app></genericui:app>
    <script id="genericui-bootstrap-js" src="{{BOOTSTRAP_JS_URL}}" integrity="{{BOOTSTRAP_JS_INTEGRITY}}" crossorigin="{{CROSSORIGIN}}" defer></script>
{{EXTRA_SCRIPTS}}
    <script type="loader-wasm" src="{{WASM_LOADER_URL}}?{{WASM_LOADER_HASH}}"{{WASM_BINARY_ATTR}}></script>
    <script type="loader-js" src="{{JS_URL}}?{{JS_HASH}}"></script>
    <script id="genericui-loader-script" src="{{LOADER_JS_URL}}?{{LOADER_JS_HASH}}" defer></script>
</body>
</html>"""

        const val DEFAULT_INDEX_TEMPLATE: String = INDEX_HTML_TEMPLATE

        const val TEST_HARNESS_HTML_TEMPLATE: String = """<!DOCTYPE html>
<html lang="{{LANG}}" xmlns:genericui="https://nexustools.com/ns/genericui" data-bs-theme="{{THEME_MODE}}">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>{{TITLE}} - Test Harness</title>
{{THEME_INIT_SCRIPT}}
    <link id="genericui-namespace-spec" rel="namespace" data-namespace-prefix="genericui" data-namespace-uri="https://nexustools.com/ns/genericui" type="application/xml" href="{{NAMESPACE_XML_URL}}?{{NAMESPACE_XML_HASH}}">
    <link id="genericui-resources-manifest" rel="resources" type="application/json" href="{{RESOURCES_JSON_URL}}?{{RESOURCES_JSON_HASH}}">
{{FAVICON_LINK}}
    <link id="genericui-bootstrap-css" rel="stylesheet" href="{{BOOTSTRAP_CSS_URL}}" integrity="{{BOOTSTRAP_CSS_INTEGRITY}}" crossorigin="{{CROSSORIGIN}}">
{{BOOTSTRAP_ICONS_LINK}}
    <link id="genericui-css" rel="stylesheet" href="{{GENERICUI_CSS_URL}}?{{GENERICUI_CSS_HASH}}">
{{EXTRA_STYLESHEETS}}
    <script id="genericui-test-runtime-pin">(function(g){var q="";try{if(g.location&&typeof g.location.search==="string"&&typeof g.URLSearchParams==="function"){q=new g.URLSearchParams(g.location.search).get("runtime")||"";}}catch(e){}var r=String(q||g.__GENERICUI_TEST_RUNTIME__||"{{DEFAULT_TEST_RUNTIME}}").trim();var norm=r.toLowerCase();if(norm==="wasmjs"||norm==="wasm"||norm==="wasm-js")r="wasmJs";else if(norm==="js"||norm==="jsir"||norm==="js-ir")r="js";else r="";if(r){g.__GENERICUI_TEST_RUNTIME__=r;g.GenericUiLoaderConfig=Object.assign({},g.GenericUiLoaderConfig||{},{pinnedRuntime:r});}})(typeof window!=="undefined"?window:globalThis);</script>
</head>
<body class="bg-body text-body m-0 p-0">
    <div id="genericui-splash" class="genericui-splash position-fixed top-0 start-0 w-100 h-100 d-flex flex-column align-items-center justify-content-center bg-body text-body p-4">
        <div class="genericui-splash-content d-flex flex-column align-items-center justify-content-center w-100">
{{SPLASH_ICON}}
            <div id="genericui-splash-title" class="fw-semibold fs-5 mb-2 text-center">{{TITLE}}</div>
            <div id="genericui-splash-status" class="genericui-splash-status text-body-secondary small mb-3 text-center" data-status="initializing"><span id="genericui-splash-status-icon" class="genericui-splash-status-icon spinner-border spinner-border-sm" aria-hidden="true"></span><span id="genericui-splash-status-text" class="genericui-splash-status-text">{{SPLASH_STATUS}}</span></div>
            <div id="genericui-splash-progress" class="genericui-splash-progress progress w-100 mb-2" role="progressbar" aria-label="Application loading progress" aria-valuemin="0" aria-valuemax="100" aria-valuenow="0">
                <div id="genericui-splash-progress-bar" class="{{SPLASH_PROGRESS_BAR_CLASS}}" aria-valuenow="0"></div>
            </div>
            <div id="genericui-splash-error" class="genericui-splash-error alert alert-danger d-none text-start w-100 mt-3 mb-0 shadow-sm" role="alert">
                <div class="d-flex align-items-center mb-2">
                    <i class="bi bi-exclamation-triangle-fill me-2" aria-hidden="true"></i>
                    <strong id="genericui-splash-error-title">Error</strong>
                </div>
                <div id="genericui-splash-error-message" class="genericui-splash-error-message small fw-semibold mb-2"></div>
                <pre id="genericui-splash-error-stack" class="genericui-splash-error-stack small mb-0 p-2 bg-dark text-light rounded overflow-auto"></pre>
            </div>
        </div>
    </div>
    <genericui:app></genericui:app>
    <script id="genericui-bootstrap-js" src="{{BOOTSTRAP_JS_URL}}" integrity="{{BOOTSTRAP_JS_INTEGRITY}}" crossorigin="{{CROSSORIGIN}}" defer></script>
{{EXTRA_SCRIPTS}}
{{TEST_WASM_TAGS}}
{{TEST_JS_TAGS}}
    <script id="genericui-loader-script" src="{{LOADER_JS_URL}}?{{LOADER_JS_HASH}}" data-pinned-runtime="{{DEFAULT_TEST_RUNTIME}}" defer></script>
</body>
</html>"""

        const val GENERICUI_CSS_SOURCE: String = """/* GenericUI Default Namespace & Layout Stylesheet (genericui.css) */
html,
body {
    margin: 0;
    padding: 0;
    width: 100%;
    height: 100%;
    overflow: hidden;
}

genericui\:app {
    display: block;
    position: absolute;
    top: 0;
    left: 0;
    width: 100%;
    height: 100%;
    overflow: hidden;
    box-sizing: border-box;
}

.genericui-window,
genericui\:window {
    display: flex;
    flex-direction: column;
    position: relative;
    width: 100%;
    height: 100%;
    overflow: hidden;
    box-sizing: border-box;
}

.genericui-window-content-slot {
    position: relative;
    flex: 1 1 auto;
    width: 100%;
    height: 100%;
    overflow: hidden;
    box-sizing: border-box;
}

genericui\:fragment,
genericui\:fragment-container {
    display: block;
    position: relative;
    width: 100%;
    height: 100%;
    box-sizing: border-box;
}

/* Scrolling in a GenericUI web app requires an explicit ScrollView for cross-target uniformity */
genericui\:container,
genericui\:box,
genericui\:hstack,
genericui\:vstack,
genericui\:flexbox,
genericui\:grid,
genericui\:splitpane,
genericui\:dockarea,
genericui\:dockworkspace,
genericui\:dockgroup,
genericui\:card,
genericui\:panelwindow,
genericui\:mdiwindow,
genericui\:mdicontainer,
genericui\:mdidesktop,
genericui\:tabcontainer,
genericui\:collapsiblepanel,
genericui\:accordion,
genericui\:accordionitem,
genericui\:styled-container,
genericui\:styled-component,
genericui\:styled-slider,
genericui\:col,
genericui\:row,
genericui\:formgroup,
genericui\:radiogroup,
genericui\:aspectratiocontainer,
genericui\:banner,
genericui\:jumbotron,
genericui\:well,
genericui\:listgroup,
genericui\:listgroupitem,
genericui\:nav,
genericui\:navbar,
genericui\:sidenav,
genericui\:bottomnavigationbar,
genericui\:breadcrumb,
genericui\:pagination,
genericui\:stepper,
genericui\:toolbar,
genericui\:buttongroup,
genericui\:inputgroup,
genericui\:drawer,
genericui\:bottomsheet,
genericui\:alert,
genericui\:toast,
genericui\:toastcontainer,
genericui\:dialogwindow > .modal-dialog > .modal-content,
genericui\:modal > .modal-dialog > .modal-content {
    overflow: hidden;
    box-sizing: border-box;
}

/* Popup & Menu Chrome must remain overflow: visible so submenus & arrows are not clipped */
genericui\:popover,
.popover,
genericui\:contextmenu,
genericui\:contextmenu.dropdown-menu,
genericui\:menu,
genericui\:dropdown,
.dropdown-menu,
genericui\:tooltip {
    overflow: visible;
}

/* Overlay & Slider Overhang Chrome must remain overflow: visible so seek bubbles, knobs, and popovers never clip */
.player-overlay-bottom,
.seek-bar,
genericui\:seekbar,
.expanding-volume-slider,
genericui\:expanding-volume-slider,
.seek-hover-bubble {
    overflow: visible;
}

genericui\:scrollview,
genericui\:stepscrollview,
genericui\:fragment.scroll-fragment,
genericui\:app.scroll-fragment {
    display: block;
    overflow: auto;
    box-sizing: border-box;
}

/* Top-level MenuBar & Bootstrap Dropdown Menus inside genericui:app */
genericui\:app > genericui\:menubar,
genericui\:menubar {
    display: flex;
    flex-direction: row;
    align-items: center;
    flex-wrap: nowrap;
    position: relative;
    top: 0;
    left: 0;
    width: 100%;
    height: 2.25rem;
    min-height: 2.25rem;
    padding: 0 0.35rem;
    margin: 0;
    z-index: 1050;
    overflow: visible;
    background-color: var(--bs-tertiary-bg, var(--bs-body-bg));
    border-bottom: 1px solid var(--bs-border-color, var(--bs-border-color-translucent));
    user-select: none;
    box-sizing: border-box;
}

genericui\:menubar ~ .genericui-window,
genericui\:menubar ~ genericui\:window {
    height: calc(100% - 2.25rem) !important;
}

genericui\:menu {
    display: inline-block;
    position: relative;
    box-sizing: border-box;
}

genericui\:menu > .genericui-menu-toggle {
    display: inline-flex;
    align-items: center;
    padding: 0.25rem 0.65rem;
    font-size: 0.875rem;
    line-height: 1.25;
    border-radius: 0.25rem;
    color: var(--bs-body-color, inherit);
    background: transparent;
    border: none;
    text-decoration: none;
}

genericui\:menu:not(.disabled):not([aria-disabled="true"]) > .genericui-menu-toggle:not(.disabled):not([aria-disabled="true"]):hover,
genericui\:menu.show > .genericui-menu-toggle,
genericui\:menu > .genericui-menu-toggle.show {
    background-color: var(--bs-secondary-bg);
}

genericui\:menu > .dropdown-menu {
    position: absolute;
    top: 100%;
    left: 0;
    z-index: 1060;
    min-width: 11rem;
    padding: 0.35rem 0;
    margin: 0;
}

genericui\:menu.dropend > .dropdown-menu,
genericui\:menu.genericui-submenu > .dropdown-menu {
    top: 0;
    left: 100%;
}

genericui\:menuitem,
genericui\:checkmenuitem,
genericui\:radiomenuitem {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 1.25rem;
    padding: 0.35rem 0.85rem;
    font-size: 0.875rem;
    cursor: pointer;
    user-select: none;
    white-space: nowrap;
    box-sizing: border-box;
}

genericui\:checkmenuitem::before,
genericui\:radiomenuitem::before {
    content: "";
    display: inline-block;
    width: 1rem;
    margin-right: 0.35rem;
    text-align: center;
    font-weight: 700;
}

genericui\:checkmenuitem[aria-checked="true"]::before {
    content: "\2713";
}

genericui\:radiomenuitem[aria-checked="true"]::before {
    content: "\25CF";
}

genericui\:menuitem[data-shortcut]::after,
genericui\:checkmenuitem[data-shortcut]::after,
genericui\:radiomenuitem[data-shortcut]::after {
    content: attr(data-shortcut);
    margin-left: auto;
    padding-left: 1.5rem;
    font-size: 0.78em;
    opacity: 0.65;
}

hr.dropdown-divider,
genericui\:menuseparator {
    display: block;
    height: 0;
    margin: 0.35rem 0;
    overflow: hidden;
    border-top: 1px solid var(--bs-border-color, var(--bs-border-color-translucent));
    opacity: 1;
}

genericui\:contextmenu.dropdown-menu {
    min-width: 11rem;
    padding: 0.35rem 0;
    margin: 0;
    z-index: 2050;
}

[data-has-context-menu="true"] {
    -webkit-touch-callout: none;
}

/* Block GenericUI Custom Elements */
genericui\:component,
genericui\:composite,
genericui\:container,
genericui\:styled-container,
genericui\:styled-component,
genericui\:styled-slider,
genericui\:box,
genericui\:col,
genericui\:aspectratiocontainer,
genericui\:layered-container,
genericui\:lazylist,
genericui\:lazycolumn,
genericui\:lazygrid,
genericui\:lazygridtree,
genericui\:treeview,
genericui\:collapsiblepanel,
genericui\:accordion,
genericui\:accordionitem,
genericui\:jumbotron,
genericui\:well,
genericui\:listgroupitem,
genericui\:tabcontainer,
genericui\:formgroup,
genericui\:radiogroup,
genericui\:markdownview,
genericui\:alert,
genericui\:toast,
genericui\:skeletonplaceholder,
genericui\:modal,
genericui\:popover,
genericui\:backdrop,
genericui\:dialogwindow,
genericui\:dockpanel,
genericui\:panelwindow,
genericui\:categorizedtreeview,
genericui\:menuseparator,
genericui\:contextmenu,
genericui\:mdidesktop,
genericui\:overlay-host,
genericui\:overlay-host-root,
genericui\:overlay-persistent-root,
genericui\:desktop-video-overlay {
    display: block;
    box-sizing: border-box;
}

/* Flex GenericUI Custom Elements */
genericui\:splitpane,
genericui\:titlebar,
genericui\:statusbar,
genericui\:mdicontainer,
genericui\:mdiwindow,
genericui\:dockworkspace,
genericui\:dockarea,
genericui\:dockgroup,
genericui\:row,
genericui\:flexbox,
genericui\:hstack,
genericui\:vstack,
genericui\:lazyrow,
genericui\:card,
genericui\:listgroup,
genericui\:navbar,
genericui\:nav,
genericui\:sidenav,
genericui\:bottomnavigationbar,
genericui\:breadcrumb,
genericui\:pagination,
genericui\:stepper,
genericui\:toolbar,
genericui\:inputgroup,
genericui\:compoundunitinput,
genericui\:filedropzone,
genericui\:masterdetailstepselect,
genericui\:horizontalcarouselselector,
genericui\:banner,
genericui\:toastcontainer,
genericui\:progressbar,
genericui\:drawer,
genericui\:bottomsheet,
genericui\:seekbar {
    display: flex;
    box-sizing: border-box;
}

/* Inline-Flex GenericUI Custom Elements */
genericui\:toolpaletteitem,
genericui\:colorswatchbox,
genericui\:breadcrumbitem,
genericui\:buttongroup,
genericui\:avatar,
genericui\:expanding-volume-slider,
genericui\:volume-icon-stack {
    display: inline-flex;
    box-sizing: border-box;
}

/* Media Overlay & Control Custom Element Defaults */
genericui\:expanding-volume-slider {
    align-items: center;
    position: relative;
    overflow: visible;
}

genericui\:volume-icon-stack {
    align-items: center;
    justify-content: center;
    position: relative;
}

genericui\:seekbar {
    align-items: center;
    position: relative;
    overflow: visible;
}

genericui\:overlay-host,
genericui\:overlay-host-root,
genericui\:overlay-persistent-root,
genericui\:desktop-video-overlay {
    position: relative;
}

/* Inline-Block GenericUI Custom Elements */
genericui\:tab,
genericui\:closeabletab,
genericui\:pinnedtab,
genericui\:badgetab,
genericui\:editabletab,
genericui\:dropdown,
genericui\:spinner,
genericui\:tooltip {
    display: inline-block;
    box-sizing: border-box;
}

/* Grid GenericUI Custom Elements */
genericui\:toolpalette {
    display: grid;
    box-sizing: border-box;
}

/* Lazy Virtualized Scroll Containers & Viewports */
genericui\:lazylist,
genericui\:lazycolumn,
genericui\:lazygrid,
genericui\:lazygridtree,
genericui\:treeview {
    display: block;
    flex: 1 1 0%;
    min-width: 0;
    min-height: 0;
    width: 100%;
    max-width: 100%;
    max-height: 100%;
    overflow-y: auto;
    overflow-x: hidden;
    box-sizing: border-box;
}

.lazy-list-viewport,
.lazy-grid-viewport,
.tree-view-viewport {
    width: 100%;
    max-width: 100%;
    overflow-x: hidden;
    box-sizing: border-box;
}

/* LayeredContainer */
.gui-layered-container,
genericui\:layered-container,
genericui\:web-pip-root,
.pip-web-floating-root {
    display: block;
    position: relative;
    overflow: hidden;
    box-sizing: border-box;
}

.pip-content-slot,
genericui\:pip-content {
    display: block;
    width: 100%;
    height: 100%;
    box-sizing: border-box;
}

.pip-content-slot > * {
    display: block;
    width: 100%;
    height: 100%;
    box-sizing: border-box;
}

.ratio > .gui-layered-container,
.ratio > genericui\:layered-container {
    position: absolute;
    top: 0;
    left: 0;
    width: 100%;
    height: 100%;
}

.gui-layer-item.gui-layer-fill {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    box-sizing: border-box;
}

.gui-layer-item.gui-layer-float {
    position: absolute;
    box-sizing: border-box;
}

.gui-layer-item.gui-layer-float > * {
    pointer-events: auto;
}

.gui-layer-pass-through {
    pointer-events: none;
}

.gui-layer-pass-through a,
.gui-layer-pass-through button,
.gui-layer-pass-through input,
.gui-layer-pass-through select,
.gui-layer-pass-through textarea,
.gui-layer-pass-through [role="button"] {
    pointer-events: auto;
}

/* Splash Screen (#genericui-splash) */
#genericui-splash,
.genericui-splash {
    z-index: 2000;
    transition: opacity 0.35s ease, visibility 0.35s ease;
}

#genericui-splash.genericui-splash-hidden,
.genericui-splash.genericui-splash-hidden {
    opacity: 0;
    visibility: hidden;
    pointer-events: none;
}

.genericui-splash-content {
    max-width: 420px;
}

.genericui-splash-icon {
    object-fit: contain;
}

#genericui-splash-status,
.genericui-splash-status {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 0.5rem;
}

.genericui-splash-status-icon {
    flex: 0 0 auto;
}

.genericui-splash-status-icon.bi {
    font-size: 1rem;
    line-height: 1;
}

#genericui-splash-progress,
.genericui-splash-progress {
    height: 8px;
}

#genericui-splash-progress-bar {
    width: 0%;
}

#genericui-splash-error-stack,
.genericui-splash-error-stack {
    max-height: 240px;
    white-space: pre-wrap;
    word-break: break-word;
}

/* Splash Error Alert & Stacktrace <pre> Text Selection */
#genericui-splash-error,
#genericui-splash-error *,
.genericui-splash-error,
.genericui-splash-error * {
    -webkit-user-select: text !important;
    -moz-user-select: text !important;
    user-select: text !important;
    cursor: text;
}

/* Bootstrap Modal & Dialog Semi-Transparent Black Backdrop with Blur Filter */
.modal-backdrop,
genericui\:backdrop {
    background-color: rgba(0, 0, 0, 0.55);
    -webkit-backdrop-filter: blur(6px);
    backdrop-filter: blur(6px);
}

.modal,
genericui\:modal,
genericui\:dialogwindow.modal,
genericui\:modal.modal,
.genericui-window.modal {
    background-color: transparent;
}

.modal-content {
    background-color: var(--bs-modal-bg, var(--bs-body-bg));
    color: var(--bs-modal-color, var(--bs-body-color));
    border-color: var(--bs-modal-border-color, var(--bs-border-color));
}

/* Fit-to-content DialogWindow default sizing */
genericui\:dialogwindow > .modal-dialog {
    width: fit-content;
    max-width: calc(100vw - 2rem);
}

genericui\:dialogwindow > .modal-dialog > .modal-content {
    width: fit-content;
    min-width: 100%;
    max-width: calc(100vw - 2rem);
    height: auto;
    max-height: calc(100dvh - 2rem);
    overflow: hidden;
}

/* ProgressBar Busy Mode Bouncing Bootstrap Animation */
genericui\:progressbar.progress.genericui-progress-busy,
.progress.genericui-progress-busy {
    position: relative;
    overflow: hidden;
}

genericui\:progressbar.progress.genericui-progress-busy > .progress-bar.genericui-progress-bar-busy,
.progress.genericui-progress-busy > .progress-bar.genericui-progress-bar-busy {
    width: 30% !important;
    border-radius: inherit;
    transform-origin: 0% 50%;
    will-change: transform;
    animation: genericui-progress-busy-bounce 1.35s cubic-bezier(0.45, 0.05, 0.55, 0.95) infinite alternate !important;
}

@keyframes genericui-progress-busy-bounce {
    0% {
        transform: translateX(0%) scaleX(0.86);
    }
    8% {
        transform: translateX(0%) scaleX(1);
    }
    50% {
        transform: translateX(113.3333%) scaleX(1.06);
    }
    92% {
        transform: translateX(233.3333%) scaleX(1);
    }
    100% {
        transform: translateX(247.3333%) scaleX(0.86);
    }
}

.styled-textfield,
.styled-textarea {
    box-sizing: border-box;
    font-family: inherit;
    font-size: 1rem;
    line-height: 1.5;
    padding: 0.375rem 0.75rem;
    border-style: solid;
    border-width: 1px;
    border-color: var(--bs-border-color, #dee2e6);
    border-radius: var(--bs-border-radius, 0.375rem);
    background-color: var(--bs-body-bg, #ffffff);
    color: var(--bs-body-color, inherit);
    background-clip: padding-box;
}

.styled-textarea {
    resize: vertical;
}

.styled-textfield[data-has-placeholder-color="true"]::placeholder,
.styled-textarea[data-has-placeholder-color="true"]::placeholder {
    color: var(--gui-placeholder-color);
    opacity: 1;
}

/* StyledButton Base Reset, Sizing & Semantic Variants */
.styled-btn {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    gap: 0.375rem;
    background: transparent;
    background-color: var(--bs-btn-bg, transparent);
    border: 1px solid var(--bs-btn-border-color, transparent);
    border-radius: var(--bs-border-radius, 0.375rem);
    padding: 0.375rem 0.75rem;
    font-family: inherit;
    font-size: 1rem;
    font-weight: 400;
    line-height: 1.5;
    cursor: pointer;
    color: var(--bs-btn-color, inherit);
    text-decoration: none;
    user-select: none;
    -webkit-user-select: none;
    box-sizing: border-box;
    transition: color 0.15s ease-in-out, background-color 0.15s ease-in-out, border-color 0.15s ease-in-out, box-shadow 0.15s ease-in-out;
}

.styled-btn:hover:not(:disabled):not(.disabled):not([aria-disabled="true"]) {
    color: var(--bs-btn-hover-color, var(--bs-btn-color, inherit));
    background-color: var(--bs-btn-hover-bg, var(--bs-btn-bg, transparent));
    border-color: var(--bs-btn-hover-border-color, var(--bs-btn-border-color, transparent));
}

.styled-btn:active:not(:disabled):not(.disabled):not([aria-disabled="true"]),
.styled-btn.active {
    color: var(--bs-btn-active-color, var(--bs-btn-hover-color, var(--bs-btn-color, inherit)));
    background-color: var(--bs-btn-active-bg, var(--bs-btn-hover-bg, var(--bs-btn-bg, transparent)));
    border-color: var(--bs-btn-active-border-color, var(--bs-btn-hover-border-color, var(--bs-btn-border-color, transparent)));
}

.styled-btn:focus-visible {
    outline: 0;
    box-shadow: 0 0 0 0.25rem var(--bs-focus-ring-color, rgba(13, 110, 253, 0.25));
}

.styled-btn:disabled,
.styled-btn.disabled,
.styled-btn[aria-disabled="true"] {
    pointer-events: none;
    cursor: not-allowed;
    opacity: 0.65;
    color: var(--bs-btn-disabled-color, var(--bs-btn-color, inherit));
    background-color: var(--bs-btn-disabled-bg, var(--bs-btn-bg, transparent));
    border-color: var(--bs-btn-disabled-border-color, var(--bs-btn-border-color, transparent));
}

.styled-btn-sm {
    padding: 0.25rem 0.5rem;
    font-size: 0.875rem;
    border-radius: var(--bs-border-radius-sm, 0.25rem);
}

.styled-btn-lg {
    padding: 0.5rem 1rem;
    font-size: 1.25rem;
    border-radius: var(--bs-border-radius-lg, 0.5rem);
}

.styled-btn-primary {
    --bs-btn-color: #fff;
    --bs-btn-bg: var(--bs-primary, #0d6efd);
    --bs-btn-border-color: var(--bs-primary, #0d6efd);
    --bs-btn-hover-color: #fff;
    --bs-btn-hover-bg: var(--bs-primary, #0d6efd);
    --bs-btn-hover-border-color: var(--bs-primary, #0d6efd);
    --bs-btn-active-color: #fff;
    --bs-btn-active-bg: var(--bs-primary, #0d6efd);
    --bs-btn-active-border-color: var(--bs-primary, #0d6efd);
    --bs-btn-disabled-color: #fff;
    --bs-btn-disabled-bg: var(--bs-primary, #0d6efd);
    --bs-btn-disabled-border-color: var(--bs-primary, #0d6efd);
}

.styled-btn-secondary {
    --bs-btn-color: #fff;
    --bs-btn-bg: var(--bs-secondary, #6c757d);
    --bs-btn-border-color: var(--bs-secondary, #6c757d);
    --bs-btn-hover-color: #fff;
    --bs-btn-hover-bg: var(--bs-secondary, #6c757d);
    --bs-btn-hover-border-color: var(--bs-secondary, #6c757d);
    --bs-btn-active-color: #fff;
    --bs-btn-active-bg: var(--bs-secondary, #6c757d);
    --bs-btn-active-border-color: var(--bs-secondary, #6c757d);
    --bs-btn-disabled-color: #fff;
    --bs-btn-disabled-bg: var(--bs-secondary, #6c757d);
    --bs-btn-disabled-border-color: var(--bs-secondary, #6c757d);
}

.styled-btn-success {
    --bs-btn-color: #fff;
    --bs-btn-bg: var(--bs-success, #198754);
    --bs-btn-border-color: var(--bs-success, #198754);
    --bs-btn-hover-color: #fff;
    --bs-btn-hover-bg: var(--bs-success, #198754);
    --bs-btn-hover-border-color: var(--bs-success, #198754);
    --bs-btn-active-color: #fff;
    --bs-btn-active-bg: var(--bs-success, #198754);
    --bs-btn-active-border-color: var(--bs-success, #198754);
    --bs-btn-disabled-color: #fff;
    --bs-btn-disabled-bg: var(--bs-success, #198754);
    --bs-btn-disabled-border-color: var(--bs-success, #198754);
}

.styled-btn-danger {
    --bs-btn-color: #fff;
    --bs-btn-bg: var(--bs-danger, #dc3545);
    --bs-btn-border-color: var(--bs-danger, #dc3545);
    --bs-btn-hover-color: #fff;
    --bs-btn-hover-bg: var(--bs-danger, #dc3545);
    --bs-btn-hover-border-color: var(--bs-danger, #dc3545);
    --bs-btn-active-color: #fff;
    --bs-btn-active-bg: var(--bs-danger, #dc3545);
    --bs-btn-active-border-color: var(--bs-danger, #dc3545);
    --bs-btn-disabled-color: #fff;
    --bs-btn-disabled-bg: var(--bs-danger, #dc3545);
    --bs-btn-disabled-border-color: var(--bs-danger, #dc3545);
}

.styled-btn-warning {
    --bs-btn-color: #000;
    --bs-btn-bg: var(--bs-warning, #ffc107);
    --bs-btn-border-color: var(--bs-warning, #ffc107);
    --bs-btn-hover-color: #000;
    --bs-btn-hover-bg: var(--bs-warning, #ffc107);
    --bs-btn-hover-border-color: var(--bs-warning, #ffc107);
    --bs-btn-active-color: #000;
    --bs-btn-active-bg: var(--bs-warning, #ffc107);
    --bs-btn-active-border-color: var(--bs-warning, #ffc107);
    --bs-btn-disabled-color: #000;
    --bs-btn-disabled-bg: var(--bs-warning, #ffc107);
    --bs-btn-disabled-border-color: var(--bs-warning, #ffc107);
}

.styled-btn-info {
    --bs-btn-color: #000;
    --bs-btn-bg: var(--bs-info, #0dcaf0);
    --bs-btn-border-color: var(--bs-info, #0dcaf0);
    --bs-btn-hover-color: #000;
    --bs-btn-hover-bg: var(--bs-info, #0dcaf0);
    --bs-btn-hover-border-color: var(--bs-info, #0dcaf0);
    --bs-btn-active-color: #000;
    --bs-btn-active-bg: var(--bs-info, #0dcaf0);
    --bs-btn-active-border-color: var(--bs-info, #0dcaf0);
    --bs-btn-disabled-color: #000;
    --bs-btn-disabled-bg: var(--bs-info, #0dcaf0);
    --bs-btn-disabled-border-color: var(--bs-info, #0dcaf0);
}

.styled-btn-light {
    --bs-btn-color: #000;
    --bs-btn-bg: var(--bs-light, #f8f9fa);
    --bs-btn-border-color: var(--bs-light, #f8f9fa);
    --bs-btn-hover-color: #000;
    --bs-btn-hover-bg: var(--bs-light, #f8f9fa);
    --bs-btn-hover-border-color: var(--bs-light, #f8f9fa);
    --bs-btn-active-color: #000;
    --bs-btn-active-bg: var(--bs-light, #f8f9fa);
    --bs-btn-active-border-color: var(--bs-light, #f8f9fa);
    --bs-btn-disabled-color: #000;
    --bs-btn-disabled-bg: var(--bs-light, #f8f9fa);
    --bs-btn-disabled-border-color: var(--bs-light, #f8f9fa);
}

.styled-btn-dark {
    --bs-btn-color: #fff;
    --bs-btn-bg: var(--bs-dark, #212529);
    --bs-btn-border-color: var(--bs-dark, #212529);
    --bs-btn-hover-color: #fff;
    --bs-btn-hover-bg: var(--bs-dark, #212529);
    --bs-btn-hover-border-color: var(--bs-dark, #212529);
    --bs-btn-active-color: #fff;
    --bs-btn-active-bg: var(--bs-dark, #212529);
    --bs-btn-active-border-color: var(--bs-dark, #212529);
    --bs-btn-disabled-color: #fff;
    --bs-btn-disabled-bg: var(--bs-dark, #212529);
    --bs-btn-disabled-border-color: var(--bs-dark, #212529);
}

.styled-btn-link {
    --bs-btn-color: var(--bs-link-color, var(--bs-primary, #0d6efd));
    --bs-btn-bg: transparent;
    --bs-btn-border-color: transparent;
    --bs-btn-hover-color: var(--bs-link-hover-color, var(--bs-primary, #0d6efd));
    --bs-btn-hover-bg: transparent;
    --bs-btn-hover-border-color: transparent;
    --bs-btn-active-color: var(--bs-link-hover-color, var(--bs-primary, #0d6efd));
    --bs-btn-active-bg: transparent;
    --bs-btn-active-border-color: transparent;
    --bs-btn-disabled-color: var(--bs-secondary-color, #6c757d);
    --bs-btn-disabled-bg: transparent;
    --bs-btn-disabled-border-color: transparent;
    text-decoration: underline;
}

.styled-btn-outline-primary {
    --bs-btn-color: var(--bs-primary, #0d6efd);
    --bs-btn-bg: transparent;
    --bs-btn-border-color: var(--bs-primary, #0d6efd);
    --bs-btn-hover-color: #fff;
    --bs-btn-hover-bg: var(--bs-primary, #0d6efd);
    --bs-btn-hover-border-color: var(--bs-primary, #0d6efd);
    --bs-btn-active-color: #fff;
    --bs-btn-active-bg: var(--bs-primary, #0d6efd);
    --bs-btn-active-border-color: var(--bs-primary, #0d6efd);
    --bs-btn-disabled-color: var(--bs-primary, #0d6efd);
    --bs-btn-disabled-bg: transparent;
    --bs-btn-disabled-border-color: var(--bs-primary, #0d6efd);
}

.styled-btn-outline-secondary {
    --bs-btn-color: var(--bs-body-color, var(--bs-secondary, #6c757d));
    --bs-btn-bg: transparent;
    --bs-btn-border-color: var(--bs-border-color, var(--bs-secondary, #6c757d));
    --bs-btn-hover-color: #fff;
    --bs-btn-hover-bg: var(--bs-secondary, #6c757d);
    --bs-btn-hover-border-color: var(--bs-secondary, #6c757d);
    --bs-btn-active-color: #fff;
    --bs-btn-active-bg: var(--bs-secondary, #6c757d);
    --bs-btn-active-border-color: var(--bs-secondary, #6c757d);
    --bs-btn-disabled-color: var(--bs-secondary-color, #6c757d);
    --bs-btn-disabled-bg: transparent;
    --bs-btn-disabled-border-color: var(--bs-border-color, var(--bs-secondary, #6c757d));
}

.styled-btn-outline-success {
    --bs-btn-color: var(--bs-success, #198754);
    --bs-btn-bg: transparent;
    --bs-btn-border-color: var(--bs-success, #198754);
    --bs-btn-hover-color: #fff;
    --bs-btn-hover-bg: var(--bs-success, #198754);
    --bs-btn-hover-border-color: var(--bs-success, #198754);
    --bs-btn-active-color: #fff;
    --bs-btn-active-bg: var(--bs-success, #198754);
    --bs-btn-active-border-color: var(--bs-success, #198754);
    --bs-btn-disabled-color: var(--bs-success, #198754);
    --bs-btn-disabled-bg: transparent;
    --bs-btn-disabled-border-color: var(--bs-success, #198754);
}

.styled-btn-outline-danger {
    --bs-btn-color: var(--bs-danger, #dc3545);
    --bs-btn-bg: transparent;
    --bs-btn-border-color: var(--bs-danger, #dc3545);
    --bs-btn-hover-color: #fff;
    --bs-btn-hover-bg: var(--bs-danger, #dc3545);
    --bs-btn-hover-border-color: var(--bs-danger, #dc3545);
    --bs-btn-active-color: #fff;
    --bs-btn-active-bg: var(--bs-danger, #dc3545);
    --bs-btn-active-border-color: var(--bs-danger, #dc3545);
    --bs-btn-disabled-color: var(--bs-danger, #dc3545);
    --bs-btn-disabled-bg: transparent;
    --bs-btn-disabled-border-color: var(--bs-danger, #dc3545);
}

.styled-btn-outline-warning {
    --bs-btn-color: var(--bs-warning, #ffc107);
    --bs-btn-bg: transparent;
    --bs-btn-border-color: var(--bs-warning, #ffc107);
    --bs-btn-hover-color: #000;
    --bs-btn-hover-bg: var(--bs-warning, #ffc107);
    --bs-btn-hover-border-color: var(--bs-warning, #ffc107);
    --bs-btn-active-color: #000;
    --bs-btn-active-bg: var(--bs-warning, #ffc107);
    --bs-btn-active-border-color: var(--bs-warning, #ffc107);
    --bs-btn-disabled-color: var(--bs-warning, #ffc107);
    --bs-btn-disabled-bg: transparent;
    --bs-btn-disabled-border-color: var(--bs-warning, #ffc107);
}

.styled-btn-outline-info {
    --bs-btn-color: var(--bs-info, #0dcaf0);
    --bs-btn-bg: transparent;
    --bs-btn-border-color: var(--bs-info, #0dcaf0);
    --bs-btn-hover-color: #000;
    --bs-btn-hover-bg: var(--bs-info, #0dcaf0);
    --bs-btn-hover-border-color: var(--bs-info, #0dcaf0);
    --bs-btn-active-color: #000;
    --bs-btn-active-bg: var(--bs-info, #0dcaf0);
    --bs-btn-active-border-color: var(--bs-info, #0dcaf0);
    --bs-btn-disabled-color: var(--bs-info, #0dcaf0);
    --bs-btn-disabled-bg: transparent;
    --bs-btn-disabled-border-color: var(--bs-info, #0dcaf0);
}

.styled-btn-outline-light {
    --bs-btn-color: var(--bs-light, #f8f9fa);
    --bs-btn-bg: transparent;
    --bs-btn-border-color: var(--bs-light, #f8f9fa);
    --bs-btn-hover-color: #000;
    --bs-btn-hover-bg: var(--bs-light, #f8f9fa);
    --bs-btn-hover-border-color: var(--bs-light, #f8f9fa);
    --bs-btn-active-color: #000;
    --bs-btn-active-bg: var(--bs-light, #f8f9fa);
    --bs-btn-active-border-color: var(--bs-light, #f8f9fa);
    --bs-btn-disabled-color: var(--bs-light, #f8f9fa);
    --bs-btn-disabled-bg: transparent;
    --bs-btn-disabled-border-color: var(--bs-light, #f8f9fa);
}

.styled-btn-outline-dark {
    --bs-btn-color: var(--bs-body-color, var(--bs-dark, #212529));
    --bs-btn-bg: transparent;
    --bs-btn-border-color: var(--bs-dark, #212529);
    --bs-btn-hover-color: #fff;
    --bs-btn-hover-bg: var(--bs-dark, #212529);
    --bs-btn-hover-border-color: var(--bs-dark, #212529);
    --bs-btn-active-color: #fff;
    --bs-btn-active-bg: var(--bs-dark, #212529);
    --bs-btn-active-border-color: var(--bs-dark, #212529);
    --bs-btn-disabled-color: var(--bs-secondary-color, #6c757d);
    --bs-btn-disabled-bg: transparent;
    --bs-btn-disabled-border-color: var(--bs-dark, #212529);
}

/* StyledSlider Structural Layout */
genericui\:styled-slider,
.styled-slider {
    position: relative;
    display: flex;
    align-items: center;
    min-width: 64px;
    height: 24px;
    box-sizing: border-box;
    cursor: pointer;
    user-select: none;
    -webkit-user-select: none;
}

.styled-slider .styled-slider-track {
    position: absolute;
    top: 50%;
    left: 0;
    right: 0;
    height: 4px;
    border: none;
    padding: 0;
    border-radius: 999px;
    transform: translate(0, -50%);
    z-index: 1;
    cursor: pointer;
    background-color: var(--bs-secondary-bg, rgba(128, 128, 128, 0.35));
    transition: height 0.15s ease, background-color 0.15s ease;
}

.styled-slider .styled-slider-progress {
    position: absolute;
    top: 50%;
    left: 0;
    height: 4px;
    border-radius: 999px;
    transform: translate(0, -50%);
    pointer-events: none;
    z-index: 3;
    background-color: var(--bs-secondary, #6c757d);
    transition: height 0.15s ease, background-color 0.15s ease;
}

.styled-slider .styled-slider-knob {
    position: absolute;
    top: 50%;
    width: 14px;
    height: 14px;
    padding: 0;
    margin: 0;
    appearance: none;
    -webkit-appearance: none;
    border-radius: 999px;
    border: 2px solid var(--bs-border-color, var(--bs-secondary-color));
    background-color: var(--bs-body-bg);
    box-shadow: 0 1px 3px rgba(0, 0, 0, 0.3);
    transform: translate(-50%, -50%);
    z-index: 4;
    cursor: pointer;
    outline: none;
    transition: transform 0.15s ease, box-shadow 0.15s ease, background-color 0.15s ease;
}

.styled-slider:hover .styled-slider-knob {
    transform: translate(-50%, -50%) scale(1.15);
}

.styled-slider:active .styled-slider-knob {
    transform: translate(-50%, -50%) scale(1.22);
}

/* Tab Link & Icon Vertical Alignment */
.nav-tabs .nav-link,
.nav-pills .nav-link {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    line-height: 1.25;
}

.nav-link .tab-icon {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    line-height: 1;
}

.nav-link .tab-icon > svg {
    width: 100%;
    height: 100%;
    display: block;
}

.nav-link .tab-label,
.nav-link .tab-title {
    display: inline-flex;
    align-items: center;
    line-height: 1.25;
}

/* Theme-Tinted Mask Icons & Button Icon Sizing */
.genericui-icon-mask {
    display: inline-block;
    width: 1.15em;
    height: 1.15em;
    background-color: currentColor;
    -webkit-mask-repeat: no-repeat;
    mask-repeat: no-repeat;
    -webkit-mask-position: center;
    mask-position: center;
    -webkit-mask-size: contain;
    mask-size: contain;
    vertical-align: middle;
    flex-shrink: 0;
    pointer-events: none;
}

.genericui-btn-icon-img {
    display: inline-block;
    width: 1.15em;
    height: 1.15em;
    vertical-align: middle;
    object-fit: contain;
    flex-shrink: 0;
    pointer-events: none;
}

.nav-link .tab-icon .genericui-icon-mask {
    width: 100%;
    height: 100%;
}

.d-flex {
    min-width: 0;
    min-height: 0;
}

.w-100 {
    width: 100%;
}

/* Disabled component interaction lock */
.disabled,
[disabled],
[aria-disabled="true"] {
    pointer-events: none;
    cursor: default;
}

/* Core Hidden Visibility State */
.hidden {
    opacity: 0;
    pointer-events: none;
    cursor: none;
}
"""

        const val NAMESPACE_CSS_SOURCE: String = """genericui\:app, genericui\:component, genericui\:composite, genericui\:fragment, genericui\:fragment-container, genericui\:container, genericui\:styled-container, genericui\:layered-container, genericui\:styled-component, genericui\:styled-slider, genericui\:box, genericui\:col, genericui\:scrollview, genericui\:stepscrollview, genericui\:aspectratiocontainer, genericui\:lazylist, genericui\:lazycolumn, genericui\:lazygrid, genericui\:lazygridtree, genericui\:treeview, genericui\:collapsiblepanel, genericui\:accordion, genericui\:accordionitem, genericui\:jumbotron, genericui\:well, genericui\:listgroupitem, genericui\:tabcontainer, genericui\:formgroup, genericui\:radiogroup, genericui\:markdownview, genericui\:alert, genericui\:toast, genericui\:skeletonplaceholder, genericui\:modal, genericui\:popover, genericui\:backdrop, genericui\:dialogwindow, genericui\:dockpanel, genericui\:panelwindow, genericui\:categorizedtreeview, genericui\:menuitem, genericui\:checkmenuitem, genericui\:radiomenuitem, genericui\:menuseparator, genericui\:contextmenu, genericui\:mdidesktop { display: block; box-sizing: border-box; }
genericui\:window, genericui\:menubar, genericui\:splitpane, genericui\:titlebar, genericui\:statusbar, genericui\:mdicontainer, genericui\:mdiwindow, genericui\:dockworkspace, genericui\:dockarea, genericui\:dockgroup, genericui\:row, genericui\:flexbox, genericui\:hstack, genericui\:vstack, genericui\:lazyrow, genericui\:card, genericui\:listgroup, genericui\:navbar, genericui\:nav, genericui\:sidenav, genericui\:bottomnavigationbar, genericui\:breadcrumb, genericui\:pagination, genericui\:stepper, genericui\:toolbar, genericui\:inputgroup, genericui\:compoundunitinput, genericui\:filedropzone, genericui\:masterdetailstepselect, genericui\:horizontalcarouselselector, genericui\:banner, genericui\:toastcontainer, genericui\:progressbar, genericui\:drawer, genericui\:bottomsheet { display: flex; box-sizing: border-box; }
genericui\:toolpaletteitem, genericui\:colorswatchbox, genericui\:breadcrumbitem, genericui\:buttongroup, genericui\:avatar { display: inline-flex; box-sizing: border-box; }
genericui\:spacer, genericui\:menu, genericui\:tab, genericui\:closeabletab, genericui\:pinnedtab, genericui\:badgetab, genericui\:editabletab, genericui\:dropdown, genericui\:spinner, genericui\:tooltip { display: inline-block; box-sizing: border-box; }
genericui\:toolpalette { display: grid; box-sizing: border-box; }"""

        const val NAMESPACE_XML_SOURCE: String = """<?xml version="1.0" encoding="UTF-8"?>
<namespaceSpec xmlns="https://nexustools.com/ns/genericui/spec" prefix="genericui" uri="https://nexustools.com/ns/genericui" version="1.0">
    <commonAttributes>
        <attribute name="id" type="string" description="Unique DOM element identifier."/>
        <attribute name="class" type="string" description="Space-separated Bootstrap 5 and custom CSS class list."/>
        <attribute name="style" type="string" description="Inline CSS property declarations."/>
        <attribute name="title" type="string" description="Tooltip text displayed on hover."/>
        <attribute name="role" type="string" description="WAI-ARIA semantic role."/>
        <attribute name="data-bs-theme" type="string" description="Bootstrap color mode (dark or light)."/>
    </commonAttributes>
    <elements>
        <element name="app" tag="genericui:app" componentClass="GenericUiApplication" category="core" display="block" role="application" description="Root GenericUI application viewport container."/>
        <element name="component" tag="genericui:component" componentClass="AbstractComponent" category="core" display="block" role="generic" description="Base GenericUI component element."/>
        <element name="composite" tag="genericui:composite" componentClass="Composite" category="core" display="block" role="group" description="Self-contained multi-part UI component encapsulating internal styled primitives."/>
        <element name="fragment" tag="genericui:fragment" componentClass="Fragment" category="core" display="block" role="region" description="Modular lifecycle-aware UI fragment container."/>
        <element name="fragment-container" tag="genericui:fragment-container" componentClass="FragmentContainer" category="core" display="block" role="region" description="Host container mounting and transitioning Fragment instances."/>
        <element name="window" tag="genericui:window" componentClass="Window" category="shell" display="flex" role="region" description="Top-level GenericUI window container inside genericui:app."/>
        <element name="menubar" tag="genericui:menubar" componentClass="MenuBar" category="shell" display="flex" role="menubar" description="Top-level horizontal application menu bar."/>
        <element name="menu" tag="genericui:menu" componentClass="Menu" category="shell" display="inline-block" role="menu" description="Pull-down or cascading submenu container."/>
        <element name="menuitem" tag="genericui:menuitem" componentClass="MenuItem" category="shell" display="block" role="menuitem" description="Executable action item inside a menu or context menu."/>
        <element name="checkmenuitem" tag="genericui:checkmenuitem" componentClass="CheckMenuItem" category="shell" display="block" role="menuitemcheckbox" description="Checkable toggle menu item."/>
        <element name="radiomenuitem" tag="genericui:radiomenuitem" componentClass="RadioMenuItem" category="shell" display="block" role="menuitemradio" description="Mutually exclusive radio menu item."/>
        <element name="menuseparator" tag="genericui:menuseparator" componentClass="MenuSeparator" category="shell" display="block" role="separator" description="Visual horizontal divider between menu items."/>
        <element name="contextmenu" tag="genericui:contextmenu" componentClass="ContextMenu" category="shell" display="block" role="menu" description="Floating popup context menu anchored at pointer coordinates."/>
        <element name="splitpane" tag="genericui:splitpane" componentClass="SplitPane" category="shell" display="flex" role="group" description="Resizable two-panel horizontal or vertical split container."/>
        <element name="titlebar" tag="genericui:titlebar" componentClass="TitleBar" category="shell" display="flex" role="banner" description="Custom window title bar with window controls and title."/>
        <element name="statusbar" tag="genericui:statusbar" componentClass="StatusBar" category="shell" display="flex" role="status" description="Bottom application status bar displaying status segments and indicators."/>
        <element name="mdicontainer" tag="genericui:mdicontainer" componentClass="MdiContainer" category="shell" display="flex" role="region" description="Multi-Document Interface (MDI) workspace container."/>
        <element name="mdidesktop" tag="genericui:mdidesktop" componentClass="MdiContainer.DesktopSurface" category="shell" display="block" role="group" description="MDI desktop surface hosting internal MDI child windows."/>
        <element name="mdiwindow" tag="genericui:mdiwindow" componentClass="MdiWindow" category="shell" display="flex" role="dialog" description="Movable, resizable, minimizable, and maximizable internal MDI child window."/>
        <element name="dockworkspace" tag="genericui:dockworkspace" componentClass="DockWorkspace" category="dock" display="flex" role="main" description="Root multi-area dockable studio workspace."/>
        <element name="dockarea" tag="genericui:dockarea" componentClass="DockArea" category="dock" display="flex" role="region" description="Left, right, top, or bottom dockable panel area."/>
        <element name="dockgroup" tag="genericui:dockgroup" componentClass="DockGroup" category="dock" display="flex" role="tablist" description="Tabbed or split stack of dockable panels within a dock area."/>
        <element name="dockpanel" tag="genericui:dockpanel" componentClass="DockPanel" category="dock" display="block" role="tabpanel" description="Individual dockable studio tool or inspector panel."/>
        <element name="panelwindow" tag="genericui:panelwindow" componentClass="PanelWindow" category="dock" display="block" role="dialog" description="Floating utility panel window detached from a dock area."/>
        <element name="toolpalette" tag="genericui:toolpalette" componentClass="ToolPalette" category="dock" display="grid" role="toolbar" description="Multi-column icon tool palette with foreground/background color swatches."/>
        <element name="toolpaletteitem" tag="genericui:toolpaletteitem" componentClass="ToolPaletteItem" category="dock" display="inline-flex" role="button" description="Selectable tool button inside a tool palette."/>
        <element name="categorizedtreeview" tag="genericui:categorizedtreeview" componentClass="CategorizedTreeView" category="dock" display="block" role="tree" description="Categorized hierarchy tree view for studio presets and assets."/>
        <element name="colorswatchbox" tag="genericui:colorswatchbox" componentClass="ColorSwatchBox" category="dock" display="inline-flex" role="group" description="Foreground and background color swatch selector box."/>
        <element name="container" tag="genericui:container" componentClass="Container" category="layout" display="block" role="region" description="Responsive layout container."/>
        <element name="styled-container" tag="genericui:styled-container" componentClass="StyledContainer" category="layout" display="block" role="group" description="Custom-styled surface and layout container."/>
        <element name="spacer" tag="genericui:spacer" componentClass="Spacer" category="layout" display="inline-block" role="presentation" description="Flexible or fixed-size layout spacing element."/>
        <element name="layered-container" tag="genericui:layered-container" componentClass="LayeredContainer" category="layout" display="block" role="group" description="Multi-layer Z-ordered stacking container supporting full-bleed and floating corner/edge overlays."/>
        <element name="box" tag="genericui:box" componentClass="Box" category="layout" display="block" role="group" description="Single-purpose positioning and alignment box container."/>
        <element name="row" tag="genericui:row" componentClass="Row" category="layout" display="flex" role="group" description="12-column responsive Bootstrap grid row."/>
        <element name="col" tag="genericui:col" componentClass="Col" category="layout" display="block" role="group" description="Responsive grid column within a genericui:row."/>
        <element name="flexbox" tag="genericui:flexbox" componentClass="FlexBox" category="layout" display="flex" role="group" description="Configurable CSS Flexbox layout container."/>
        <element name="hstack" tag="genericui:hstack" componentClass="HStack" category="layout" display="flex" role="group" description="Horizontal flex stack layout container."/>
        <element name="vstack" tag="genericui:vstack" componentClass="VStack" category="layout" display="flex" role="group" description="Vertical flex stack layout container."/>
        <element name="scrollview" tag="genericui:scrollview" componentClass="ScrollView" category="layout" display="block" role="region" description="Scrollable viewport container."/>
        <element name="stepscrollview" tag="genericui:stepscrollview" componentClass="StepScrollView" category="layout" display="block" role="region" description="Discrete step-by-step scrollable container."/>
        <element name="aspectratiocontainer" tag="genericui:aspectratiocontainer" componentClass="AspectRatioContainer" category="layout" display="block" role="group" description="Bootstrap aspect-ratio layout container (.ratio)."/>
        <element name="lazylist" tag="genericui:lazylist" componentClass="LazyList" category="lazy" display="block" role="list" description="Virtualized scrolling list mounting only visible item DOM nodes."/>
        <element name="lazycolumn" tag="genericui:lazycolumn" componentClass="LazyColumn" category="lazy" display="block" role="list" description="Vertical virtualized scrolling list."/>
        <element name="lazyrow" tag="genericui:lazyrow" componentClass="LazyRow" category="lazy" display="flex" role="list" description="Horizontal virtualized scrolling list."/>
        <element name="lazygrid" tag="genericui:lazygrid" componentClass="LazyGrid" category="lazy" display="block" role="grid" description="Multi-column virtualized scrolling grid."/>
        <element name="lazygridtree" tag="genericui:lazygridtree" componentClass="LazyGridTree" category="lazy" display="block" role="treegrid" description="Virtualized multi-column collapsible tree-grid supporting text and component cells."/>
        <element name="treeview" tag="genericui:treeview" componentClass="TreeView" category="lazy" display="block" role="tree" description="Virtualized hierarchical tree view with expandable nodes."/>
        <element name="card" tag="genericui:card" componentClass="Card" category="surface" display="flex" role="region" description="Elevated surface card with optional header, body, and footer."/>
        <element name="collapsiblepanel" tag="genericui:collapsiblepanel" componentClass="CollapsiblePanel" category="surface" display="block" role="region" description="Expandable and collapsible content panel."/>
        <element name="accordion" tag="genericui:accordion" componentClass="Accordion" category="surface" display="block" role="region" description="Vertically stacked group of collapsible accordion items."/>
        <element name="accordionitem" tag="genericui:accordionitem" componentClass="AccordionItem" category="surface" display="block" role="region" description="Individual collapsible section within an accordion."/>
        <element name="jumbotron" tag="genericui:jumbotron" componentClass="Jumbotron" category="surface" display="block" role="region" description="Hero showcase surface container."/>
        <element name="well" tag="genericui:well" componentClass="Well" category="surface" display="block" role="region" description="Inset bordered surface container."/>
        <element name="listgroup" tag="genericui:listgroup" componentClass="ListGroup" category="surface" display="flex" role="list" description="Bordered vertical list group of interactive or static items."/>
        <element name="listgroupitem" tag="genericui:listgroupitem" componentClass="ListGroupItem" category="surface" display="block" role="listitem" description="Individual item within a genericui:listgroup."/>
        <element name="styled-component" tag="genericui:styled-component" componentClass="StyledComponent" category="surface" display="block" role="img" description="Stylesheet-driven non-container visual leaf component supporting full CSS styling."/>
        <element name="tabcontainer" tag="genericui:tabcontainer" componentClass="TabContainer" category="tabs" display="block" role="region" description="Multi-tab container with a navigation tab strip and tab content panes."/>
        <element name="tab" tag="genericui:tab" componentClass="Tab" category="tabs" display="inline-block" role="presentation" description="Standard tab header item within a genericui:tabcontainer."/>
        <element name="closeabletab" tag="genericui:closeabletab" componentClass="CloseableTab" category="tabs" display="inline-block" role="presentation" description="Tab header item with an interactive close button."/>
        <element name="pinnedtab" tag="genericui:pinnedtab" componentClass="PinnedTab" category="tabs" display="inline-block" role="presentation" description="Non-closeable pinned tab header item."/>
        <element name="badgetab" tag="genericui:badgetab" componentClass="BadgeTab" category="tabs" display="inline-block" role="presentation" description="Tab header item with an attached status/counter badge."/>
        <element name="editabletab" tag="genericui:editabletab" componentClass="EditableTab" category="tabs" display="inline-block" role="presentation" description="Tab header item supporting inline title renaming."/>
        <element name="navbar" tag="genericui:navbar" componentClass="Navbar" category="navigation" display="flex" role="navigation" description="Responsive top navigation bar with brand title and navigation links."/>
        <element name="nav" tag="genericui:nav" componentClass="Nav" category="navigation" display="flex" role="navigation" description="Horizontal or vertical navigation link group."/>
        <element name="sidenav" tag="genericui:sidenav" componentClass="SideNav" category="navigation" display="flex" role="navigation" description="Vertical sidebar navigation panel."/>
        <element name="bottomnavigationbar" tag="genericui:bottomnavigationbar" componentClass="BottomNavigationBar" category="navigation" display="flex" role="navigation" description="Mobile/compact bottom navigation bar with icon/label destinations."/>
        <element name="breadcrumb" tag="genericui:breadcrumb" componentClass="Breadcrumb" category="navigation" display="flex" role="navigation" description="Hierarchical page location breadcrumb trail."/>
        <element name="breadcrumbitem" tag="genericui:breadcrumbitem" componentClass="BreadcrumbItem" category="navigation" display="inline-flex" role="listitem" description="Individual step link inside a genericui:breadcrumb."/>
        <element name="pagination" tag="genericui:pagination" componentClass="Pagination" category="navigation" display="flex" role="navigation" description="Page number navigation bar."/>
        <element name="stepper" tag="genericui:stepper" componentClass="Stepper" category="navigation" display="flex" role="group" description="Multi-step wizard progress and navigation indicator."/>
        <element name="dropdown" tag="genericui:dropdown" componentClass="DropdownButton" category="action" display="inline-block" role="group" description="Button that toggles a floating action selection menu."/>
        <element name="buttongroup" tag="genericui:buttongroup" componentClass="ButtonGroup" category="action" display="inline-flex" role="group" description="Segmented horizontal or vertical group of buttons."/>
        <element name="toolbar" tag="genericui:toolbar" componentClass="Toolbar" category="action" display="flex" role="toolbar" description="Action toolbar grouping multiple button groups and controls."/>
        <element name="formgroup" tag="genericui:formgroup" componentClass="FormGroup" category="form" display="block" role="group" description="Labeled form field group with validation feedback and help text."/>
        <element name="inputgroup" tag="genericui:inputgroup" componentClass="InputGroup" category="form" display="flex" role="group" description="Composite input control with attached prefix/suffix addons or buttons."/>
        <element name="radiogroup" tag="genericui:radiogroup" componentClass="RadioGroup" category="form" display="block" role="radiogroup" description="Mutually exclusive group of radio button options."/>
        <element name="compoundunitinput" tag="genericui:compoundunitinput" componentClass="CompoundUnitInput" category="form" display="flex" role="group" description="Numeric input paired with a unit selector (e.g., px, %, em, deg)."/>
        <element name="filedropzone" tag="genericui:filedropzone" componentClass="FileDropZone" category="form" display="flex" role="region" description="Drag-and-drop file upload target zone."/>
        <element name="styled-slider" tag="genericui:styled-slider" componentClass="StyledSlider" category="form" display="block" role="slider" description="Stylesheet-driven composite range slider composing track, progress fill, and draggable knob."/>
        <element name="markdownview" tag="genericui:markdownview" componentClass="MarkdownView" category="typography" display="block" role="document" description="Formatted Markdown document viewer."/>
        <element name="avatar" tag="genericui:avatar" componentClass="Avatar" category="content" display="inline-flex" role="img" description="Circular or rounded user/entity avatar with image or initials fallback."/>
        <element name="masterdetailstepselect" tag="genericui:masterdetailstepselect" componentClass="MasterDetailStepSelect" category="content" display="flex" role="region" description="Two-pane master category and detail item selector."/>
        <element name="horizontalcarouselselector" tag="genericui:horizontalcarouselselector" componentClass="HorizontalCarouselSelector" category="content" display="flex" role="region" description="Horizontal card carousel with previous/next selection controls."/>
        <element name="alert" tag="genericui:alert" componentClass="Alert" category="feedback" display="block" role="alert" description="Contextual feedback alert banner."/>
        <element name="banner" tag="genericui:banner" componentClass="Banner" category="feedback" display="flex" role="banner" description="Full-width top announcement or warning banner."/>
        <element name="toast" tag="genericui:toast" componentClass="Toast" category="feedback" display="block" role="status" description="Transient non-modal notification toast."/>
        <element name="toastcontainer" tag="genericui:toastcontainer" componentClass="ToastContainer" category="feedback" display="flex" role="region" description="Viewport-anchored stack container for transient toasts."/>
        <element name="progressbar" tag="genericui:progressbar" componentClass="ProgressBar" category="feedback" display="flex" role="progressbar" description="Determinate or indeterminate horizontal progress bar."/>
        <element name="spinner" tag="genericui:spinner" componentClass="Spinner" category="feedback" display="inline-block" role="status" description="Animated border or grow loading spinner."/>
        <element name="skeletonplaceholder" tag="genericui:skeletonplaceholder" componentClass="SkeletonPlaceholder" category="feedback" display="block" role="status" description="Shimmering content placeholder shown while data is loading."/>
        <element name="modal" tag="genericui:modal" componentClass="Modal" category="overlay" display="block" role="dialog" description="Modal overlay container with header, body, and action footer."/>
        <element name="drawer" tag="genericui:drawer" componentClass="Drawer" category="overlay" display="flex" role="dialog" description="Slide-out offcanvas edge drawer."/>
        <element name="bottomsheet" tag="genericui:bottomsheet" componentClass="BottomSheet" category="overlay" display="flex" role="dialog" description="Bottom-anchored slide-up sheet overlay."/>
        <element name="popover" tag="genericui:popover" componentClass="Popover" category="overlay" display="block" role="tooltip" description="Anchored floating popover card."/>
        <element name="tooltip" tag="genericui:tooltip" componentClass="Tooltip" category="overlay" display="inline-block" role="tooltip" description="Floating text tooltip anchored to a target element."/>
        <element name="backdrop" tag="genericui:backdrop" componentClass="Backdrop" category="overlay" display="block" role="presentation" description="Dimmed modal or drawer background scrim."/>
        <element name="dialogwindow" tag="genericui:dialogwindow" componentClass="DialogWindow" category="dialog" display="block" role="dialog" description="Modal or non-modal dialog window."/>
    </elements>
</namespaceSpec>"""

        val LOADER_JS_SOURCE: String = """
(function (global) {
    "use strict";

    if (global.__GENERICUI_LOADER_ACTIVE__) {
        return;
    }
    global.__GENERICUI_LOADER_ACTIVE__ = true;

    const setTheme = (theme) => {
        var doc = global.document;
        if (!doc || !doc.documentElement) return;
        var root = doc.documentElement;
        root.setAttribute('data-bs-theme', theme);
        if (root.classList) {
            root.classList.toggle('bs-theme-dark', theme === 'dark');
            root.classList.toggle('bs-theme-light', theme === 'light');
        }
        if (root.style) {
            root.style.colorScheme = (theme === 'dark' || theme === 'light') ? theme : '';
        }
    };
    global.setTheme = setTheme;

    function applyInitialBrowserTheme() {
        var doc = global.document;
        if (!doc || !doc.documentElement) {
            return;
        }
        var currentTheme = (doc.documentElement.getAttribute("data-bs-theme") || "auto").toLowerCase();
        if (currentTheme === "auto") {
            const isDarkMode = typeof global.matchMedia === "function"
                ? global.matchMedia('(prefers-color-scheme: dark)').matches
                : true;
            if (global.console && typeof global.console.log === "function") {
                global.console.log(isDarkMode ? 'Dark mode' : 'Light mode');
            }
            setTheme(isDarkMode ? 'dark' : 'light');
        }
    }
    applyInitialBrowserTheme();

    var STATUS_INITIALIZING = "Initializing";
    var STATUS_LOADING_RESOURCES = "Loading Resources";
    var STATUS_LOADING_APPLICATION = "Loading Application";
    var STATUS_LOADING_FALLBACK = "Loading Fallback";
    var STATUS_ERROR = "Error";
    var STATUS_READY = "Ready";

    var ALLOWED_STATUS_MAP = {
        "Initializing": true,
        "Loading Resources": true,
        "Loading Application": true,
        "Loading Fallback": true,
        "Error": true,
        "Ready": true
    };

    if (!global.__GENERICUI_PRELOADED_RESOURCES__) {
        global.__GENERICUI_PRELOADED_RESOURCES__ = {};
    }

    function normalizeStatusMessage(statusText) {
        if (!statusText || typeof statusText !== "string") {
            return STATUS_INITIALIZING;
        }
        var trimmed = statusText.replace(/^\s+|\s+$/g, "");
        if (ALLOWED_STATUS_MAP[trimmed]) {
            return trimmed;
        }
        var lower = trimmed.toLowerCase();
        if (lower.indexOf("fallback") !== -1) {
            return STATUS_LOADING_FALLBACK;
        }
        if (lower.indexOf("error") !== -1 || lower.indexOf("fail") !== -1 || lower.indexOf("exception") !== -1) {
            return STATUS_ERROR;
        }
        if (lower.indexOf("ready") !== -1 || lower.indexOf("complete") !== -1 || lower.indexOf("finish") !== -1) {
            return STATUS_READY;
        }
        if (lower.indexOf("resource") !== -1 || lower.indexOf("preload") !== -1 || lower.indexOf("asset") !== -1) {
            return STATUS_LOADING_RESOURCES;
        }
        if (lower.indexOf("application") !== -1 || lower.indexOf("wasm") !== -1 || lower.indexOf("bundle") !== -1 || lower.indexOf("download") !== -1) {
            return STATUS_LOADING_APPLICATION;
        }
        return STATUS_INITIALIZING;
    }

    function getDomElements() {
        var doc = global.document;
        if (!doc) {
            return {};
        }
        var splash = doc.getElementById("genericui-splash") || doc.querySelector(".genericui-splash");
        var progressContainer = doc.getElementById("genericui-splash-progress") ||
            (splash ? splash.querySelector(".progress") : null);
        var progressBar = doc.getElementById("genericui-splash-progress-bar") ||
            (progressContainer ? progressContainer.querySelector(".progress-bar") : null);
        var statusLabel = doc.getElementById("genericui-splash-status") ||
            (splash ? splash.querySelector(".genericui-splash-status") : null);
        var errorBox = doc.getElementById("genericui-splash-error") ||
            (splash ? splash.querySelector(".genericui-splash-error") : null);
        var errorTitle = doc.getElementById("genericui-splash-error-title");
        var errorMessage = doc.getElementById("genericui-splash-error-message") ||
            (errorBox ? errorBox.querySelector(".genericui-splash-error-message") : null);
        var errorStack = doc.getElementById("genericui-splash-error-stack") ||
            (errorBox ? errorBox.querySelector("pre") : null);
        var loaderScript = doc.getElementById("genericui-loader-script") || doc.currentScript;
        var wasmDescriptor = doc.querySelector('script[type="loader-wasm"]');
        var jsDescriptor = doc.querySelector('script[type="loader-js"]');
        var resourcesLink = doc.querySelector('link[rel="resources"]') ||
            doc.getElementById("genericui-resources-manifest");
        var manifestScript = doc.getElementById("genericui-resource-manifest") ||
            doc.querySelector('script[type="genericui-resource-manifest"]');

        return {
            doc: doc,
            splash: splash,
            progressContainer: progressContainer,
            progressBar: progressBar,
            statusLabel: statusLabel,
            errorBox: errorBox,
            errorTitle: errorTitle,
            errorMessage: errorMessage,
            errorStack: errorStack,
            loaderScript: loaderScript,
            wasmDescriptor: wasmDescriptor,
            jsDescriptor: jsDescriptor,
            resourcesLink: resourcesLink,
            manifestScript: manifestScript
        };
    }

    var state = {
        hasError: false,
        fadedOut: false,
        currentProgress: 0,
        currentStatus: STATUS_INITIALIZING,
        wasmSupported: null,
        totalBytes: 0,
        loadedBytes: 0,
        resourceBytes: 0,
        wasmBinaryBytes: 0,
        wasmJsBytes: 0,
        jsIrBytes: 0,
        preloadedWasmBytes: {},
        lastPreloadedWasmBytes: null,
        loadingWasm: false,
        canFallbackToJs: false,
        activeWasmPromises: [],
        onWasmAsyncFailure: null,
        runtimeTarget: null,
        diagnostics: [],
        startTime: Date.now()
    };

    function resolveAbsoluteUrl(url) {
        try {
            var base = (global.document && global.document.baseURI) || (global.location && global.location.href) || undefined;
            return new global.URL(String(url), base).href;
        } catch (e) {
            return String(url);
        }
    }

    function logDiagnostic(message) {
        var line = "[+" + (Date.now() - state.startTime) + "ms] " + message;
        state.diagnostics.push(line);
        if (state.diagnostics.length > 300) {
            state.diagnostics.shift();
        }
        if (global.console && typeof global.console.debug === "function") {
            global.console.debug("[GenericUI Loader] " + line);
        }
    }

    function createLoaderError(message, cause, context) {
        var err = new Error(message);
        if (cause !== undefined && cause !== null) {
            try {
                err.cause = cause;
            } catch (e) {
            }
        }
        if (context) {
            err.genericUiContext = context;
        }
        return err;
    }

    function describeContext(ctx) {
        if (!ctx || typeof ctx !== "object") {
            return "";
        }
        var parts = [];
        var keys = Object.keys(ctx);
        for (var i = 0; i < keys.length; i++) {
            var v = ctx[keys[i]];
            if (v !== undefined && v !== null && v !== "") {
                parts.push(keys[i] + "=" + String(v));
            }
        }
        return parts.length > 0 ? " {" + parts.join(", ") + "}" : "";
    }

    var BOOTSTRAP_BG_CLASSES = [
        "bg-primary",
        "bg-secondary",
        "bg-success",
        "bg-danger",
        "bg-warning",
        "bg-info",
        "bg-light",
        "bg-dark"
    ];

    var BOOTSTRAP_TEXT_CLASSES = [
        "text-primary",
        "text-secondary",
        "text-success",
        "text-danger",
        "text-warning",
        "text-info",
        "text-light",
        "text-dark",
        "text-body-secondary",
        "fw-semibold"
    ];

    var STATUS_ICON_CLASSES = {
        "Ready": "genericui-splash-status-icon bi bi-check-circle-fill text-success",
        "Error": "genericui-splash-status-icon bi bi-dash-circle-fill text-danger"
    };
    var STATUS_SPINNER_CLASS = "genericui-splash-status-icon spinner-border spinner-border-sm";

    function ensureStatusParts(els) {
        var label = els.statusLabel;
        if (!label || !els.doc) {
            return null;
        }
        var icon = els.doc.getElementById("genericui-splash-status-icon");
        var text = els.doc.getElementById("genericui-splash-status-text");
        if (!icon || !text) {
            var existingText = label.textContent || "";
            while (label.firstChild) {
                label.removeChild(label.firstChild);
            }
            icon = els.doc.createElement("span");
            icon.id = "genericui-splash-status-icon";
            icon.setAttribute("aria-hidden", "true");
            text = els.doc.createElement("span");
            text.id = "genericui-splash-status-text";
            text.className = "genericui-splash-status-text";
            text.textContent = existingText.replace(/^\s+|\s+$/g, "");
            label.appendChild(icon);
            label.appendChild(text);
        }
        return { icon: icon, text: text };
    }

    function setStatusDisplay(els, status, bootstrapType) {
        var parts = ensureStatusParts(els);
        if (!parts) {
            return;
        }
        parts.text.textContent = status;
        var normType = (bootstrapType && typeof bootstrapType === "string")
            ? bootstrapType.toLowerCase().replace(/^\s+|\s+$/g, "")
            : "";
        var iconClass;
        if (normType === "danger" || status === STATUS_ERROR) {
            iconClass = STATUS_ICON_CLASSES["Error"];
        } else if (status === STATUS_READY || normType === "success") {
            iconClass = STATUS_ICON_CLASSES["Ready"];
        } else {
            iconClass = STATUS_SPINNER_CLASS + (normType && normType !== "none" ? " text-" + normType : "");
        }
        if (parts.icon.className !== iconClass) {
            parts.icon.className = iconClass;
        }
        if (els.statusLabel.classList) {
            for (var i = 0; i < BOOTSTRAP_TEXT_CLASSES.length; i++) {
                els.statusLabel.classList.remove(BOOTSTRAP_TEXT_CLASSES[i]);
            }
            if (normType && normType !== "none") {
                els.statusLabel.classList.add("text-" + normType);
                if (normType === "danger") {
                    els.statusLabel.classList.add("fw-semibold");
                }
            } else if (status === STATUS_ERROR) {
                els.statusLabel.classList.add("text-danger", "fw-semibold");
            } else {
                els.statusLabel.classList.add("text-body-secondary");
            }
        }
        els.statusLabel.setAttribute("data-status", status.toLowerCase().replace(/\s+/g, "-"));
    }

    function updateProgress(percent, statusText, allowCustomStatus, bootstrapType) {
        if (state.hasError) {
            return;
        }
        var clamped = Math.max(0, Math.min(100, Math.round(percent)));
        if (clamped < state.currentProgress && clamped !== 0) {
            clamped = state.currentProgress;
        }
        state.currentProgress = clamped;

        var normalizedStatus;
        if (allowCustomStatus === true && typeof statusText === "string" && statusText.replace(/^\s+|\s+$/g, "").length > 0) {
            normalizedStatus = statusText.replace(/^\s+|\s+$/g, "");
        } else {
            normalizedStatus = statusText ? normalizeStatusMessage(statusText) : state.currentStatus;
        }
        state.currentStatus = normalizedStatus;

        var els = getDomElements();
        if (els.progressBar) {
            els.progressBar.style.width = clamped + "%";
            els.progressBar.setAttribute("aria-valuenow", String(clamped));
        }
        if (els.progressContainer) {
            els.progressContainer.setAttribute("aria-valuenow", String(clamped));
        }
        if (els.statusLabel) {
            setStatusDisplay(els, normalizedStatus, bootstrapType);
        }
    }

    function setStatus(statusText, bootstrapType) {
        if (state.hasError && (!bootstrapType || String(bootstrapType).toLowerCase() !== "danger")) {
            return;
        }
        if (typeof statusText === "string" && statusText.replace(/^\s+|\s+$/g, "").length > 0) {
            state.currentStatus = statusText.replace(/^\s+|\s+$/g, "");
        }
        var els = getDomElements();
        if (els.statusLabel) {
            setStatusDisplay(els, state.currentStatus, bootstrapType);
        }
    }

    function setProgress(percent, bootstrapType) {
        if (state.hasError) {
            return;
        }
        var clamped = Math.max(0, Math.min(100, Math.round(typeof percent === "number" ? percent : state.currentProgress)));
        state.currentProgress = clamped;
        var normType = (bootstrapType && typeof bootstrapType === "string")
            ? bootstrapType.toLowerCase().replace(/^\s+|\s+$/g, "")
            : "primary";
        var els = getDomElements();
        if (els.progressBar) {
            els.progressBar.style.width = clamped + "%";
            els.progressBar.setAttribute("aria-valuenow", String(clamped));
            if (els.progressBar.classList) {
                for (var i = 0; i < BOOTSTRAP_BG_CLASSES.length; i++) {
                    els.progressBar.classList.remove(BOOTSTRAP_BG_CLASSES[i]);
                }
                var bgClass = (normType && normType !== "none") ? ("bg-" + normType) : "bg-primary";
                els.progressBar.classList.add(bgClass);
            }
        }
        if (els.progressContainer) {
            els.progressContainer.setAttribute("aria-valuenow", String(clamped));
        }
    }

    function setError(message, stackTrace, title) {
        var err = new Error(message || "Application Error");
        err.stack = (stackTrace !== undefined && stackTrace !== null) ? String(stackTrace) : "";
        showError(err, title || STATUS_ERROR);
    }

    function setApplicationStatus(statusText, percent) {
        var pct = typeof percent === "number" ? percent : Math.max(state.currentProgress, 99);
        updateProgress(pct, statusText, true);
    }

    function formatErrorDetails(err) {
        var lines = [];
        var headline = "An unknown application error occurred.";
        var queue = [{ error: err, prefix: "" }];
        var seen = [];
        var count = 0;

        while (queue.length > 0 && count < 12) {
            var item = queue.shift();
            var current = item.error;
            count++;
            if (current === undefined || current === null) {
                if (count === 1) {
                    lines.push("Error: (no error object was provided; the failure was reported as " + String(current) + ")");
                }
                continue;
            }
            if (seen.indexOf(current) !== -1) {
                continue;
            }
            seen.push(current);

            if (typeof current !== "object" && typeof current !== "function") {
                var primitiveText = item.prefix + "Thrown value (" + typeof current + "): " + String(current);
                lines.push(primitiveText);
                if (count === 1) {
                    headline = String(current);
                }
                continue;
            }

            var name = current.name || (current.constructor && current.constructor.name) || "Error";
            var message = current.message !== undefined ? String(current.message) : String(current);
            if (count === 1) {
                headline = name + ": " + message;
            }
            if (lines.length > 0) {
                lines.push("");
            }
            lines.push(item.prefix + name + ": " + message);
            if (current.genericUiContext) {
                var ctxKeys = Object.keys(current.genericUiContext);
                for (var c = 0; c < ctxKeys.length; c++) {
                    lines.push("    [context] " + ctxKeys[c] + ": " + String(current.genericUiContext[ctxKeys[c]]));
                }
            }
            if (current.genericUiWasmContext) {
                var wKeys = Object.keys(current.genericUiWasmContext);
                for (var w = 0; w < wKeys.length; w++) {
                    lines.push("    [wasm] " + wKeys[w] + ": " + String(current.genericUiWasmContext[wKeys[w]]));
                }
            }
            if (current.filename || current.lineno) {
                lines.push("    [source] " + (current.filename || "?") + ":" + (current.lineno || 0) + ":" + (current.colno || 0));
            }
            var stack = current.stack ? String(current.stack) : "";
            if (stack) {
                var stackLines = stack.split("\n");
                for (var s = 0; s < stackLines.length; s++) {
                    var sl = stackLines[s];
                    if (s === 0 && (sl.indexOf(message) !== -1 || sl === name)) {
                        continue;
                    }
                    lines.push("    " + sl.replace(/^\s+/, ""));
                }
            } else {
                lines.push("    (no stacktrace available)");
            }

            if (current.cause !== undefined && current.cause !== null) {
                queue.push({ error: current.cause, prefix: "Caused by: " });
            }
            if (current.error && current.error !== current && typeof current.error === "object") {
                queue.push({ error: current.error, prefix: "Wrapped error: " });
            }
            if (current.reason && current.reason !== current) {
                queue.push({ error: current.reason, prefix: "Rejection reason: " });
            }
            if (Array.isArray(current.suppressed)) {
                for (var p = 0; p < current.suppressed.length; p++) {
                    queue.push({ error: current.suppressed[p], prefix: "Earlier failure: " });
                }
            }
            if (Array.isArray(current.errors)) {
                for (var a = 0; a < current.errors.length; a++) {
                    queue.push({ error: current.errors[a], prefix: "Aggregated error: " });
                }
            }
        }

        lines.push("");
        lines.push("Environment:");
        lines.push("    runtimeTarget: " + (state.runtimeTarget || "(not selected yet)"));
        lines.push("    loaderStatus: " + state.currentStatus + " (" + state.currentProgress + "%)");
        lines.push("    page: " + (global.location ? global.location.href : "(unknown)"));
        lines.push("    baseURI: " + (global.document && global.document.baseURI ? global.document.baseURI : "(unknown)"));
        lines.push("    userAgent: " + (global.navigator && global.navigator.userAgent ? global.navigator.userAgent : "(unknown)"));
        lines.push("    elapsed: " + (Date.now() - state.startTime) + "ms");

        if (state.diagnostics.length > 0) {
            lines.push("");
            lines.push("Loader log (most recent last):");
            var startIdx = Math.max(0, state.diagnostics.length - 60);
            for (var d = startIdx; d < state.diagnostics.length; d++) {
                lines.push("    " + state.diagnostics[d]);
            }
        }

        return {
            message: headline,
            stack: lines.join("\n")
        };
    }

    function showError(err, phaseTitle) {
        state.hasError = true;
        state.loadingWasm = false;
        state.currentStatus = STATUS_ERROR;
        var details = formatErrorDetails(err);
        var els = getDomElements();

        if (global.console && typeof global.console.error === "function") {
            global.console.error("[GenericUI Loader] " + (phaseTitle || STATUS_ERROR) + ": " + details.message + "\n" + details.stack, err);
        }

        if (!els.doc) {
            return;
        }

        if (els.splash) {
            els.splash.classList.remove("d-none", "opacity-0", "genericui-splash-hidden");
        }

        if (els.progressBar) {
            els.progressBar.classList.remove("progress-bar-animated", "progress-bar-striped");
            els.progressBar.classList.add("bg-danger");
            els.progressBar.style.width = "100%";
        }

        if (els.statusLabel) {
            setStatusDisplay(els, STATUS_ERROR);
            els.statusLabel.classList.remove("text-body-secondary");
            els.statusLabel.classList.add("text-danger", "fw-semibold");
        }

        var errorBox = els.errorBox;
        var errorMessage = els.errorMessage;
        var errorStack = els.errorStack;

        if (!errorBox && els.splash) {
            errorBox = els.doc.createElement("div");
            errorBox.id = "genericui-splash-error";
            errorBox.className = "genericui-splash-error alert alert-danger text-start w-100 mt-3 mb-0 shadow-sm";
            errorBox.setAttribute("role", "alert");

            var headerDiv = els.doc.createElement("div");
            headerDiv.className = "fw-bold mb-1";
            headerDiv.id = "genericui-splash-error-title";
            headerDiv.textContent = phaseTitle || STATUS_ERROR;
            errorBox.appendChild(headerDiv);

            errorMessage = els.doc.createElement("div");
            errorMessage.id = "genericui-splash-error-message";
            errorMessage.className = "genericui-splash-error-message small fw-semibold mb-2";
            errorBox.appendChild(errorMessage);

            errorStack = els.doc.createElement("pre");
            errorStack.id = "genericui-splash-error-stack";
            errorStack.className = "genericui-splash-error-stack small mb-0 p-2 bg-dark text-light rounded overflow-auto";
            errorBox.appendChild(errorStack);

            var innerWrapper = els.splash.firstElementChild || els.splash;
            innerWrapper.appendChild(errorBox);
        }

        if (els.errorTitle && phaseTitle) {
            els.errorTitle.textContent = phaseTitle;
        }
        if (errorMessage) {
            errorMessage.textContent = details.message;
        }
        if (errorStack) {
            errorStack.textContent = details.stack;
        }
        if (errorBox) {
            errorBox.classList.remove("d-none");
        }
    }

    function fadeOutSplash(fadeDurationMs) {
        if (state.hasError || state.fadedOut) {
            return;
        }
        state.fadedOut = true;
        state.loadingWasm = false;
        updateProgress(100, STATUS_READY);

        var els = getDomElements();
        var splash = els.splash;
        if (!splash) {
            return;
        }
        var duration = typeof fadeDurationMs === "number" && fadeDurationMs >= 0 ? fadeDurationMs : 350;
        if (duration !== 350) {
            splash.style.transitionDuration = duration + "ms";
        }
        splash.classList.add("genericui-splash-hidden");

        function removeSplashNode() {
            if (!state.hasError && splash) {
                if (typeof splash.remove === "function") {
                    splash.remove();
                } else if (splash.parentNode) {
                    splash.parentNode.removeChild(splash);
                }
            }
        }

        if (typeof global.setTimeout === "function") {
            global.setTimeout(removeSplashNode, duration + 20);
        } else {
            removeSplashNode();
        }
    }

    function warnWasmUnsupported(reason, error) {
        if (global.console && typeof global.console.warn === "function") {
            var detail = "";
            if (error) {
                detail = " Details: " + (error.stack || error.message || String(error));
            }
            global.console.warn(
                "[GenericUI Loader] WebAssembly detected as not supported: " + reason + detail
            );
        }
    }

    function logWasmFallbackErrorSilently(error) {
        if (global.console && typeof global.console.error === "function") {
            var details = formatErrorDetails(error);
            global.console.error(
                "[GenericUI Loader] WebAssembly failed to load; falling back to the JS bundle.\n" + details.stack,
                error
            );
        }
    }

    function probeWasmCompileError(bytes) {
        if (!global.WebAssembly || typeof global.WebAssembly.Module !== "function") {
            return "";
        }
        try {
            new global.WebAssembly.Module(bytes);
            return "";
        } catch (compileErr) {
            return compileErr && compileErr.message ? compileErr.message : String(compileErr);
        }
    }

    function detectWasmSupport() {
        try {
            if (typeof global.WebAssembly !== "object" || global.WebAssembly === null) {
                warnWasmUnsupported(
                    "global WebAssembly object is missing (typeof WebAssembly === \"" + (typeof global.WebAssembly) + "\")."
                );
                return false;
            }
            if (typeof global.WebAssembly.instantiate !== "function") {
                warnWasmUnsupported(
                    "WebAssembly.instantiate is not a function (typeof WebAssembly.instantiate === \"" + (typeof global.WebAssembly.instantiate) + "\")."
                );
                return false;
            }
            if (typeof global.WebAssembly.validate !== "function") {
                warnWasmUnsupported(
                    "WebAssembly.validate is not a function (typeof WebAssembly.validate === \"" + (typeof global.WebAssembly.validate) + "\")."
                );
                return false;
            }
            var basicWasmProbe = new Uint8Array([0x00, 0x61, 0x73, 0x6d, 0x01, 0x00, 0x00, 0x00]);
            if (!global.WebAssembly.validate(basicWasmProbe)) {
                var basicError = probeWasmCompileError(basicWasmProbe);
                warnWasmUnsupported(
                    "baseline WebAssembly module header validation (WebAssembly.validate) returned false" +
                    (basicError ? " (" + basicError + ")." : ".")
                );
                return false;
            }
            var wasmGcProbe = new Uint8Array([
                0x00, 0x61, 0x73, 0x6d,
                0x01, 0x00, 0x00, 0x00,
                0x01, 0x03, 0x01, 0x5f, 0x00
            ]);
            if (global.WebAssembly.validate(wasmGcProbe)) {
                return true;
            }
            if (global.GenericUiLoaderConfig && global.GenericUiLoaderConfig.allowStandardWasm === true) {
                return true;
            }
            var gcError = probeWasmCompileError(wasmGcProbe);
            warnWasmUnsupported(
                "browser supports baseline WebAssembly, but WasmGC struct type validation (0x5f required by Kotlin/Wasm) returned false" +
                (gcError ? " (" + gcError + ")." : ".")
            );
            return false;
        } catch (err) {
            warnWasmUnsupported("an exception was thrown while probing WebAssembly support.", err);
            return false;
        }
    }

    function resolveOfflineBuildHash() {
        var doc = global.document;
        if (doc && typeof doc.getElementById === "function") {
            var hashMeta = doc.getElementById("genericui-build-hash");
            if (hashMeta) {
                var content = hashMeta.getAttribute("content");
                if (content && String(content).replace(/^\s+|\s+$/g, "")) {
                    return String(content).replace(/^\s+|\s+$/g, "");
                }
            }
            var manifestLink = doc.getElementById("genericui-resources-manifest");
            var href = manifestLink ? manifestLink.getAttribute("href") : "";
            if (href && href.indexOf("?") !== -1) {
                var queryHash = href.split("?")[1].split("#")[0];
                if (queryHash) {
                    return queryHash.slice(0, 12);
                }
            }
        }
        return "v1";
    }

    function openOfflineCacheSafe() {
        if (!global.caches || typeof global.caches.open !== "function") {
            return Promise.resolve(null);
        }
        var cacheName = "genericui-offline-" + resolveOfflineBuildHash();
        try {
            return global.caches.open(cacheName).catch(function () { return null; });
        } catch (e) {
            return Promise.resolve(null);
        }
    }

    function downloadWithProgress(url, minPct, maxPct, statusMessage, expectedBytes) {
        var resolvedStatus = normalizeStatusMessage(statusMessage);
        if (state.totalBytes <= 0) {
            updateProgress(minPct, resolvedStatus);
        } else {
            var startPct = Math.min(99, Math.round((state.loadedBytes / state.totalBytes) * 100));
            updateProgress(startPct, resolvedStatus);
        }
        if (typeof global.fetch !== "function") {
            return new Promise(function (resolve, reject) {
                var xhr = new global.XMLHttpRequest();
                xhr.open("GET", url, true);
                xhr.responseType = "arraybuffer";
                xhr.onprogress = function (ev) {
                    if (state.totalBytes > 0 && ev.loaded > 0) {
                        var inFlightBytes = (typeof expectedBytes === "number" && expectedBytes > 0)
                            ? Math.min(expectedBytes, ev.loaded)
                            : ev.loaded;
                        var bytePct = Math.min(99, Math.round(((state.loadedBytes + inFlightBytes) / state.totalBytes) * 100));
                        updateProgress(bytePct, resolvedStatus);
                    } else if (ev.lengthComputable && ev.total > 0) {
                        var ratio = ev.loaded / ev.total;
                        var pct = minPct + ratio * (maxPct - minPct);
                        updateProgress(pct, resolvedStatus);
                    }
                };
                xhr.onload = function () {
                    if (xhr.status >= 200 && xhr.status < 300) {
                        var respLen = xhr.response ? xhr.response.byteLength : 0;
                        if (state.totalBytes > 0) {
                            var doneBytes = (typeof expectedBytes === "number" && expectedBytes > 0) ? expectedBytes : respLen;
                            state.loadedBytes += doneBytes;
                            var donePct = Math.min(99, Math.round((state.loadedBytes / state.totalBytes) * 100));
                            updateProgress(donePct, resolvedStatus);
                        } else {
                            updateProgress(maxPct, resolvedStatus);
                        }
                        logDiagnostic("XHR GET " + resolveAbsoluteUrl(url) + " -> " + xhr.status + " (" + respLen + " bytes)");
                        resolve(new Uint8Array(xhr.response));
                    } else {
                        logDiagnostic("XHR GET " + resolveAbsoluteUrl(url) + " -> " + xhr.status + " " + xhr.statusText);
                        reject(createLoaderError(
                            "HTTP " + xhr.status + " " + (xhr.statusText || "") + " while downloading " + resolveAbsoluteUrl(url),
                            null,
                            {
                                phase: resolvedStatus,
                                requestedUrl: url,
                                resolvedUrl: resolveAbsoluteUrl(url),
                                httpStatus: xhr.status,
                                httpStatusText: xhr.statusText,
                                contentType: xhr.getResponseHeader ? xhr.getResponseHeader("Content-Type") : ""
                            }
                        ));
                    }
                };
                xhr.onerror = function () {
                    logDiagnostic("XHR GET " + resolveAbsoluteUrl(url) + " -> network error");
                    reject(createLoaderError(
                        "Network error while downloading " + resolveAbsoluteUrl(url) + " (offline, CORS, DNS, or connection reset)",
                        null,
                        { phase: resolvedStatus, requestedUrl: url, resolvedUrl: resolveAbsoluteUrl(url) }
                    ));
                };
                xhr.send();
            });
        }

        var absoluteUrl = resolveAbsoluteUrl(url);

        function readResponseWithProgress(response) {
            var contentLengthHeader = response.headers ? response.headers.get("Content-Length") : null;
            var totalBytes = contentLengthHeader ? parseInt(contentLengthHeader, 10) : 0;
            logDiagnostic("GET " + absoluteUrl + " -> " + response.status + " (" + (response.headers ? response.headers.get("Content-Type") : "?") + ", " + (totalBytes || "unknown") + " bytes)");

            if (!response.body || typeof response.body.getReader !== "function") {
                return response.arrayBuffer().then(function (buf) {
                    var out = new Uint8Array(buf);
                    if (state.totalBytes > 0) {
                        var doneBytes = (typeof expectedBytes === "number" && expectedBytes > 0) ? expectedBytes : out.byteLength;
                        state.loadedBytes += doneBytes;
                        var donePct = Math.min(99, Math.round((state.loadedBytes / state.totalBytes) * 100));
                        updateProgress(donePct, resolvedStatus);
                    } else {
                        updateProgress(maxPct, resolvedStatus);
                    }
                    return out;
                });
            }

            var reader = response.body.getReader();
            var chunks = [];
            var receivedBytes = 0;

            function pump() {
                return reader.read().then(function (result) {
                    if (result.done) {
                        var combined = new Uint8Array(receivedBytes);
                        var offset = 0;
                        for (var i = 0; i < chunks.length; i++) {
                            combined.set(chunks[i], offset);
                            offset += chunks[i].byteLength;
                        }
                        if (state.totalBytes > 0) {
                            var doneBytes = (typeof expectedBytes === "number" && expectedBytes > 0) ? expectedBytes : receivedBytes;
                            state.loadedBytes += doneBytes;
                            var donePct = Math.min(99, Math.round((state.loadedBytes / state.totalBytes) * 100));
                            updateProgress(donePct, resolvedStatus);
                        } else {
                            updateProgress(maxPct, resolvedStatus);
                        }
                        return combined;
                    }
                    var chunk = result.value;
                    chunks.push(chunk);
                    receivedBytes += chunk.byteLength;

                    if (state.totalBytes > 0) {
                        var inFlightBytes = (typeof expectedBytes === "number" && expectedBytes > 0)
                            ? Math.min(expectedBytes, receivedBytes)
                            : receivedBytes;
                        var bytePct = Math.min(99, Math.round(((state.loadedBytes + inFlightBytes) / state.totalBytes) * 100));
                        updateProgress(bytePct, resolvedStatus);
                    } else {
                        var fraction = totalBytes > 0
                            ? Math.min(1, receivedBytes / totalBytes)
                            : Math.min(0.95, 1 - Math.exp(-receivedBytes / (512 * 1024)));
                        var pct = minPct + fraction * (maxPct - minPct);
                        updateProgress(pct, resolvedStatus);
                    }
                    return pump();
                });
            }

            return pump();
        }

        return openOfflineCacheSafe().then(function (offlineCache) {
            var matchPromise = (offlineCache && typeof offlineCache.match === "function")
                ? offlineCache.match(url, { ignoreSearch: true }).catch(function () { return null; })
                : Promise.resolve(null);
            return matchPromise.then(function (cachedResponse) {
                if (cachedResponse) {
                    return readResponseWithProgress(cachedResponse);
                }
                return global.fetch(url, { credentials: "same-origin" }).then(function (response) {
                    if (!response.ok) {
                        var errContentType = response.headers ? response.headers.get("Content-Type") : "";
                        logDiagnostic("GET " + absoluteUrl + " -> " + response.status + " " + response.statusText + " (" + (errContentType || "no content-type") + ")");
                        throw createLoaderError(
                            "HTTP " + response.status + " " + (response.statusText || "") + " while downloading " + absoluteUrl,
                            null,
                            {
                                phase: resolvedStatus,
                                requestedUrl: url,
                                resolvedUrl: absoluteUrl,
                                responseUrl: response.url,
                                redirected: response.redirected,
                                httpStatus: response.status,
                                httpStatusText: response.statusText,
                                contentType: errContentType
                            }
                        );
                    }
                    if (offlineCache && response.type !== "opaque" && typeof response.clone === "function") {
                        try {
                            var cacheClone = response.clone();
                            var cleanUrl = url.split("?")[0].split("#")[0];
                            offlineCache.put(cleanUrl || url, cacheClone).catch(function () {});
                        } catch (cacheErr) {
                        }
                    }
                    return readResponseWithProgress(response);
                });
            });
        }).catch(function (fetchErr) {
            if (fetchErr && fetchErr.genericUiContext) {
                throw fetchErr;
            }
            logDiagnostic("GET " + absoluteUrl + " -> failed: " + (fetchErr && fetchErr.message ? fetchErr.message : String(fetchErr)));
            throw createLoaderError(
                "Request failed while downloading " + absoluteUrl + " (network error, CORS, offline, or the response stream was interrupted)",
                fetchErr,
                { phase: resolvedStatus, requestedUrl: url, resolvedUrl: absoluteUrl }
            );
        });
    }

    var BASE64_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";

    function bytesToBase64(bytes) {
        if (!bytes || bytes.length === 0) {
            return "";
        }
        if (typeof global.btoa === "function") {
            var binary = "";
            var chunkSize = 0x8000;
            for (var c = 0; c < bytes.length; c += chunkSize) {
                binary += String.fromCharCode.apply(null, bytes.subarray(c, Math.min(c + chunkSize, bytes.length)));
            }
            return global.btoa(binary);
        }
        var result = "";
        var len = bytes.length;
        var i = 0;
        while (i < len) {
            var b0 = bytes[i++] & 0xff;
            if (i === len) {
                result += BASE64_CHARS.charAt(b0 >> 2);
                result += BASE64_CHARS.charAt((b0 & 0x03) << 4);
                result += "==";
                break;
            }
            var b1 = bytes[i++] & 0xff;
            if (i === len) {
                result += BASE64_CHARS.charAt(b0 >> 2);
                result += BASE64_CHARS.charAt(((b0 & 0x03) << 4) | ((b1 & 0xf0) >> 4));
                result += BASE64_CHARS.charAt((b1 & 0x0f) << 2);
                result += "=";
                break;
            }
            var b2 = bytes[i++] & 0xff;
            result += BASE64_CHARS.charAt(b0 >> 2);
            result += BASE64_CHARS.charAt(((b0 & 0x03) << 4) | ((b1 & 0xf0) >> 4));
            result += BASE64_CHARS.charAt(((b1 & 0x0f) << 2) | ((b2 & 0xc0) >> 6));
            result += BASE64_CHARS.charAt(b2 & 0x3f);
        }
        return result;
    }

    function base64ToBytes(base64) {
        if (!base64) {
            return new Uint8Array(0);
        }
        var clean = String(base64).replace(/[^A-Za-z0-9+/=]/g, "");
        if (typeof global.atob === "function") {
            var bin = global.atob(clean);
            var out = new Uint8Array(bin.length);
            for (var i = 0; i < bin.length; i++) {
                out[i] = bin.charCodeAt(i) & 0xff;
            }
            return out;
        }
        var bytes = [];
        for (var j = 0; j < clean.length; j += 4) {
            var c0 = BASE64_CHARS.indexOf(clean.charAt(j));
            var c1 = BASE64_CHARS.indexOf(clean.charAt(j + 1));
            var c2 = clean.charAt(j + 2) === "=" ? -1 : BASE64_CHARS.indexOf(clean.charAt(j + 2));
            var c3 = clean.charAt(j + 3) === "=" ? -1 : BASE64_CHARS.indexOf(clean.charAt(j + 3));
            if (c0 < 0 || c1 < 0) {
                break;
            }
            bytes.push((c0 << 2) | (c1 >> 4));
            if (c2 >= 0) {
                bytes.push(((c1 & 15) << 4) | (c2 >> 2));
                if (c3 >= 0) {
                    bytes.push(((c2 & 3) << 6) | c3);
                }
            }
        }
        return new Uint8Array(bytes);
    }

    function utf8ToBytes(text) {
        if (typeof global.TextEncoder === "function") {
            return new global.TextEncoder().encode(text || "");
        }
        var str = String(text || "");
        var utf8 = unescape(encodeURIComponent(str));
        var arr = new Uint8Array(utf8.length);
        for (var i = 0; i < utf8.length; i++) {
            arr[i] = utf8.charCodeAt(i) & 0xff;
        }
        return arr;
    }

    function bytesToUtf8(bytes) {
        if (!bytes) {
            return "";
        }
        if (typeof global.TextDecoder === "function") {
            return new global.TextDecoder("utf-8").decode(bytes);
        }
        var s = "";
        for (var i = 0; i < bytes.length; i++) {
            s += String.fromCharCode(bytes[i]);
        }
        try {
            return decodeURIComponent(escape(s));
        } catch (e) {
            return s;
        }
    }

    function guessMimeType(pathOrName, resourceType) {
        var clean = String(pathOrName || "").split("?")[0].split("#")[0].toLowerCase();
        var dotIdx = clean.lastIndexOf(".");
        var ext = dotIdx >= 0 ? clean.substring(dotIdx + 1) : clean;
        switch (ext) {
            case "css":
            case "scss":
            case "sass":
                return "text/css";
            case "png":
                return "image/png";
            case "jpg":
            case "jpeg":
                return "image/jpeg";
            case "gif":
                return "image/gif";
            case "webp":
                return "image/webp";
            case "svg":
                return "image/svg+xml";
            case "ico":
            case "cur":
                return "image/x-icon";
            case "bmp":
                return "image/bmp";
            case "woff2":
                return "font/woff2";
            case "woff":
                return "font/woff";
            case "ttf":
                return "font/ttf";
            case "otf":
                return "font/otf";
            case "json":
            case "webmanifest":
                return "application/json";
            case "xml":
                return "application/xml";
            case "txt":
                return "text/plain";
            case "mp3":
                return "audio/mpeg";
            case "wav":
                return "audio/wav";
            case "ogg":
                return "audio/ogg";
            case "opus":
                return "audio/opus";
            case "flac":
                return "audio/flac";
            case "m4a":
                return "audio/mp4";
            case "mp4":
            case "m4v":
                return "video/mp4";
            case "webm":
                return "video/webm";
            case "mkv":
                return "video/x-matroska";
        }
        var t = String(resourceType || "").toLowerCase();
        if (t === "style" || t === "styles" || t === "stylesheet" || t === "css") {
            return "text/css";
        }
        if (t === "drawable" || t === "image" || t === "icon") {
            return "image/png";
        }
        if (t === "font") {
            return "font/ttf";
        }
        if (t === "xml") {
            return "application/xml";
        }
        if (t === "string") {
            return "text/plain";
        }
        return "application/octet-stream";
    }

    function isTextMimeType(mimeType, resourceType) {
        var m = String(mimeType || "").toLowerCase();
        var t = String(resourceType || "").toLowerCase();
        return m.indexOf("text/") === 0 ||
            m.indexOf("xml") !== -1 ||
            m.indexOf("json") !== -1 ||
            m.indexOf("svg") !== -1 ||
            m.indexOf("javascript") !== -1 ||
            t === "style" ||
            t === "styles" ||
            t === "xml" ||
            t === "string";
    }

    function inferResourceType(path) {
        var clean = String(path || "").replace(/^\.?\//, "").toLowerCase();
        if (clean.indexOf("styles/") === 0 || clean.indexOf("css/") === 0 || /\.s?css$/i.test(clean)) {
            return "style";
        }
        if (clean.indexOf("assets/drawable/") === 0 || clean.indexOf("drawable/") === 0 || /\.(png|jpe?g|gif|webp|svg|ico)$/i.test(clean)) {
            return "drawable";
        }
        if (clean.indexOf("assets/font/") === 0 || clean.indexOf("font/") === 0 || /\.(woff2?|ttf|otf)$/i.test(clean)) {
            return "font";
        }
        if (clean.indexOf("assets/xml/") === 0 || clean.indexOf("xml/") === 0 || /\.xml$/i.test(clean)) {
            return "xml";
        }
        return "raw";
    }

    function inferResourceName(path, id) {
        var clean = String(path || "").split("?")[0].split("#")[0];
        var lastSlash = clean.lastIndexOf("/");
        var file = lastSlash >= 0 ? clean.substring(lastSlash + 1) : clean;
        var dot = file.lastIndexOf(".");
        var stem = dot > 0 ? file.substring(0, dot) : file;
        return stem || String(id || "");
    }

    function registerNameKeysInStore(store, type, name, record, onlyIfAbsent) {
        if (!name) {
            return;
        }
        var variants = [name];
        var underscored = name.replace(/-/g, "_");
        if (underscored !== name) {
            variants.push(underscored);
        }
        function putKey(k) {
            if (!k) return;
            if (!onlyIfAbsent || !store[k]) {
                store[k] = record;
            }
        }
        for (var i = 0; i < variants.length; i++) {
            var n = variants[i];
            putKey(n);
            if (type) {
                putKey(type + "/" + n);
                putKey("res://" + type + "/" + n);
                putKey("@" + type + "/" + n);
                if (type === "style" || type === "styles") {
                    putKey("style/" + n);
                    putKey("res://style/" + n);
                    putKey("@style/" + n);
                    putKey("styles/" + n);
                    putKey("res://styles/" + n);
                    putKey("@styles/" + n);
                    putKey("styles/" + n + ".css");
                }
            }
        }
    }

    function stripQueryAndHash(urlOrPath) {
        return String(urlOrPath || "").split("?")[0].split("#")[0];
    }

    function computeCanonicalStem(cleanPath) {
        if (!cleanPath) {
            return "";
        }
        var lastSlash = cleanPath.lastIndexOf("/");
        var lastDot = cleanPath.lastIndexOf(".");
        return lastDot > lastSlash ? cleanPath.substring(0, lastDot) : cleanPath;
    }

    function putIfAbsent(store, key, record) {
        if (key && !store[key]) {
            store[key] = record;
        }
    }

    function registerUrlRecordKeysInStore(store, entry, hashedUrl, resolvedUrl, record) {
        if (!store || !record) {
            return;
        }
        var id = entry && entry.id != null ? String(entry.id) : (entry && entry.resourceId != null ? String(entry.resourceId) : "");
        var path = (entry && (entry.path || entry.url || entry.src || entry.href)) ? String(entry.path || entry.url || entry.src || entry.href) : "";
        var type = (entry && (entry.type || entry.resourceType)) ? String(entry.type || entry.resourceType) : inferResourceType(path);
        var name = (entry && entry.name) ? String(entry.name) : inferResourceName(path, id);

        if (resolvedUrl) {
            store[resolvedUrl] = record;
        }
        if (hashedUrl) {
            store[hashedUrl] = record;
        }
        if (id) {
            store[id] = record;
            store["res://" + id] = record;
        }
        if (path) {
            store[path] = record;
            var cleanPath = stripQueryAndHash(path).replace(/^\.?\//, "");
            if (cleanPath) {
                store[cleanPath] = record;
                store["res://" + cleanPath] = record;
                var canonicalStem = computeCanonicalStem(cleanPath);
                if (canonicalStem) {
                    store[canonicalStem] = record;
                    store["res://" + canonicalStem] = record;
                }
                if (cleanPath.indexOf("app/") !== 0 && cleanPath.indexOf("gui/") !== 0 && cleanPath.indexOf("res/") !== 0) {
                    putIfAbsent(store, "app/" + cleanPath, record);
                } else {
                    var strippedScoped = cleanPath.substring(4);
                    if (strippedScoped) {
                        putIfAbsent(store, strippedScoped, record);
                        putIfAbsent(store, "res://" + strippedScoped, record);
                    }
                }
                var lastSlashIdx = cleanPath.lastIndexOf("/");
                var fileName = lastSlashIdx >= 0 ? cleanPath.substring(lastSlashIdx + 1) : cleanPath;
                if (fileName) {
                    putIfAbsent(store, fileName, record);
                    putIfAbsent(store, "app/" + fileName, record);
                    putIfAbsent(store, "drawable/" + fileName, record);
                    putIfAbsent(store, "res://drawable/" + fileName, record);
                }
                var relForIdent = cleanPath
                    .replace(/^(?:app|res|gui)\//i, "")
                    .replace(/^ext\/[^\/]+\/[^\/]+\//i, "")
                    .replace(/^(?:drawable|mipmap|icons|images)\//i, "");
                if (relForIdent && relForIdent.indexOf("/") !== -1) {
                    var relNoExt = relForIdent.replace(/\.[^.\/]+$/, "");
                    var subdirIdent = relNoExt
                        .replace(/[-.\s\/]+/g, "_")
                        .replace(/[^A-Za-z0-9_]/g, "")
                        .toLowerCase();
                    if (subdirIdent) {
                        registerNameKeysInStore(store, type, subdirIdent, record, true);
                    }
                }
                if (/\.scss$/i.test(cleanPath)) {
                    putIfAbsent(store, cleanPath.replace(/\.scss$/i, ".css"), record);
                }
            }
        }
        registerNameKeysInStore(store, type, name, record, Boolean(path));
    }

    function applyGenericUiResourcesCatalog(jsonText) {
        if (!jsonText) {
            return;
        }
        try {
            var catalog = typeof jsonText === "string" ? JSON.parse(jsonText) : jsonText;
            if (!catalog || typeof catalog !== "object") {
                return;
            }
            state.pendingResourcesCatalog = catalog;
            var store = global.__GENERICUI_PRELOADED_RESOURCES__;
            if (!store) {
                return;
            }
            var drawables = catalog.drawables;
            if (drawables && typeof drawables === "object") {
                var keys = Object.keys(drawables);
                for (var i = 0; i < keys.length; i++) {
                    var catalogKey = keys[i];
                    var item = drawables[catalogKey];
                    if (item && typeof item === "object") {
                        var itemPath = item.path
                            ? String(item.path).replace(/^\.?\//, "")
                            : (catalogKey.indexOf("/") !== -1 ? catalogKey.replace(/^\.?\//, "") : "");
                        var itemName = item.name ? String(item.name) : inferResourceName(itemPath || catalogKey, item.id);
                        var itemStem = computeCanonicalStem(itemPath);
                        var rec = (itemPath && (store[itemPath] || store["res://" + itemPath])) ||
                            (itemStem && (store[itemStem] || store["res://" + itemStem])) ||
                            (itemPath && (store["app/" + itemPath] || store["res/" + itemPath])) ||
                            store[catalogKey] ||
                            (itemName ? (store["drawable/" + itemName] || store[itemName]) : null);
                        if (!rec && itemPath) {
                            rec = {
                                kind: "deferred",
                                id: item.id != null ? String(item.id) : "",
                                type: "drawable",
                                name: itemName,
                                path: itemPath,
                                url: resolveAbsoluteUrl(itemPath),
                                relativeUrl: itemPath,
                                mimeType: guessMimeType(itemPath, "drawable")
                            };
                        }
                        if (rec) {
                            if (item.id != null) {
                                var numId = String(item.id);
                                store[numId] = rec;
                                store["res://" + numId] = rec;
                            }
                            if (itemPath) {
                                store[itemPath] = rec;
                                store["res://" + itemPath] = rec;
                                if (itemStem) {
                                    store[itemStem] = rec;
                                    store["res://" + itemStem] = rec;
                                }
                                if (itemPath.indexOf("app/") !== 0 && itemPath.indexOf("gui/") !== 0 && itemPath.indexOf("res/") !== 0) {
                                    putIfAbsent(store, "app/" + itemPath, rec);
                                }
                            }
                            if (itemName) {
                                registerNameKeysInStore(store, "drawable", itemName, rec, true);
                            }
                        }
                    }
                }
            }
        } catch (e) {
        }
    }

    function buildHashedResourceUrl(rawUrl, hash) {
        if (!rawUrl) {
            return "";
        }
        var urlStr = String(rawUrl);
        var h = hash != null ? String(hash).replace(/^\s+|\s+$/g, "").replace(/^\?+/, "") : "";
        if (!h) {
            return urlStr;
        }
        var base = urlStr.split("?")[0].split("#")[0];
        return base + "?" + h;
    }

    function registerPreloadedResourceEntry(entry, bytes) {
        if (!global.__GENERICUI_PRELOADED_RESOURCES__) {
            global.__GENERICUI_PRELOADED_RESOURCES__ = {};
        }
        var store = global.__GENERICUI_PRELOADED_RESOURCES__;
        var id = entry && entry.id != null ? String(entry.id) : (entry && entry.resourceId != null ? String(entry.resourceId) : "");
        var path = (entry && (entry.path || entry.url || entry.src || entry.href)) ? String(entry.path || entry.url || entry.src || entry.href) : "";
        var entryHash = (entry && (entry.hash || entry.sha1 || entry.version)) ? String(entry.hash || entry.sha1 || entry.version) : "";
        var hashedUrl = buildHashedResourceUrl(path, entryHash);
        var type = (entry && (entry.type || entry.resourceType)) ? String(entry.type || entry.resourceType) : inferResourceType(path);
        var name = (entry && entry.name) ? String(entry.name) : inferResourceName(path, id);
        var mimeType = (entry && (entry.mimeType || entry.contentType)) ? String(entry.mimeType || entry.contentType) : guessMimeType(path || name, type);

        var resolvedBytes = bytes instanceof Uint8Array
            ? bytes
            : (bytes ? new Uint8Array(bytes) : new Uint8Array(0));
        var base64 = bytesToBase64(resolvedBytes);
        var dataUrl = (entry && typeof entry.dataUrl === "string" && entry.dataUrl.indexOf("data:") === 0)
            ? entry.dataUrl
            : ("data:" + mimeType + ";base64," + base64);
        var blob = typeof global.Blob === "function"
            ? new global.Blob([resolvedBytes], { type: mimeType })
            : null;
        var text = (entry && typeof entry.text === "string")
            ? entry.text
            : (isTextMimeType(mimeType, type) ? bytesToUtf8(resolvedBytes) : null);

        var record = {
            id: id,
            type: type,
            name: name,
            path: path,
            hash: entryHash,
            url: hashedUrl,
            mimeType: mimeType,
            bytes: resolvedBytes,
            blob: blob,
            dataUrl: dataUrl,
            text: text
        };

        if (mimeType && mimeType.indexOf("image/") === 0 && dataUrl && typeof global.Image === "function") {
            try {
                var eagerImg = new global.Image();
                eagerImg.decoding = "async";
                eagerImg.src = dataUrl;
                record.imageElement = eagerImg;
                if (eagerImg.complete && eagerImg.naturalWidth > 0) {
                    record.naturalWidth = eagerImg.naturalWidth;
                    record.naturalHeight = eagerImg.naturalHeight;
                }
            } catch (imgErr) {
            }
        }

        if (id) {
            store[id] = record;
            store["res://" + id] = record;
        }
        if (hashedUrl) {
            store[hashedUrl] = record;
        }
        if (path) {
            store[path] = record;
            var cleanPath = path.replace(/^\.?\//, "").split("?")[0];
            store[cleanPath] = record;
            store["res://" + cleanPath] = record;
            var canonicalStem = computeCanonicalStem(cleanPath);
            if (canonicalStem) {
                store[canonicalStem] = record;
                store["res://" + canonicalStem] = record;
            }
            if (cleanPath.indexOf("app/") !== 0 && cleanPath.indexOf("gui/") !== 0 && cleanPath.indexOf("res/") !== 0) {
                putIfAbsent(store, "app/" + cleanPath, record);
            }
            var lastSlashIdx = cleanPath.lastIndexOf("/");
            var fileName = lastSlashIdx >= 0 ? cleanPath.substring(lastSlashIdx + 1) : cleanPath;
            if (fileName) {
                putIfAbsent(store, fileName, record);
                putIfAbsent(store, "app/" + fileName, record);
                putIfAbsent(store, "drawable/" + fileName, record);
                putIfAbsent(store, "res://drawable/" + fileName, record);
            }
            if (cleanPath.indexOf("app/") === 0 || cleanPath.indexOf("gui/") === 0 || cleanPath.indexOf("res/") === 0) {
                var strippedScoped = cleanPath.substring(4);
                if (strippedScoped) {
                    putIfAbsent(store, strippedScoped, record);
                    putIfAbsent(store, "res://" + strippedScoped, record);
                }
            }
            var relForIdent = cleanPath
                .replace(/^(?:app|res|gui)\//i, "")
                .replace(/^ext\/[^\/]+\/[^\/]+\//i, "")
                .replace(/^(?:drawable|mipmap|icons|images)\//i, "");
            if (relForIdent && relForIdent.indexOf("/") !== -1) {
                var relNoExt = relForIdent.replace(/\.[^.\/]+$/, "");
                var subdirIdent = relNoExt
                    .replace(/[-.\s\/]+/g, "_")
                    .replace(/[^A-Za-z0-9_]/g, "")
                    .toLowerCase();
                if (subdirIdent) {
                    registerNameKeysInStore(store, type, subdirIdent, record, true);
                }
            }
            if (/\.scss$/i.test(cleanPath)) {
                putIfAbsent(store, cleanPath.replace(/\.scss$/i, ".css"), record);
            }
        }
        registerNameKeysInStore(store, type, name, record, Boolean(path));

        if (text && (name === "genericui-resources" || /genericui-resources\.json$/i.test(path))) {
            applyGenericUiResourcesCatalog(text);
        }

        return record;
    }

    function preloadRecordImageElement(record) {
        if (!record || !record.mimeType || record.mimeType.indexOf("image/") !== 0 || !record.dataUrl || typeof global.Image !== "function") {
            return Promise.resolve(record);
        }
        if (record.imageElement && record.imageElement.complete) {
            record.loaded = true;
            record.naturalWidth = record.imageElement.naturalWidth || 0;
            record.naturalHeight = record.imageElement.naturalHeight || 0;
            return Promise.resolve(record);
        }
        var img = record.imageElement || new global.Image();
        img.decoding = "async";
        record.imageElement = img;
        return new Promise(function (resolve) {
            var settled = false;
            var timer = typeof global.setTimeout === "function"
                ? global.setTimeout(function () {
                    if (!settled) {
                        settled = true;
                        record.naturalWidth = img.naturalWidth || 0;
                        record.naturalHeight = img.naturalHeight || 0;
                        resolve(record);
                    }
                }, 3000)
                : null;
            function finish() {
                if (settled) {
                    return;
                }
                settled = true;
                if (timer !== null && typeof global.clearTimeout === "function") {
                    global.clearTimeout(timer);
                }
                record.loaded = true;
                record.naturalWidth = img.naturalWidth || 0;
                record.naturalHeight = img.naturalHeight || 0;
                resolve(record);
            }
            img.onload = function () {
                if (typeof img.decode === "function") {
                    try {
                        var p = img.decode();
                        if (p && typeof p.then === "function") {
                            p.then(finish, finish);
                            return;
                        }
                    } catch (decErr) {
                    }
                }
                finish();
            };
            img.onerror = finish;
            if (!img.src) {
                img.src = record.dataUrl;
            }
            if (img.complete) {
                if (typeof img.decode === "function") {
                    try {
                        var dp = img.decode();
                        if (dp && typeof dp.then === "function") {
                            dp.then(finish, finish);
                            return;
                        }
                    } catch (decErr2) {
                    }
                }
                finish();
            }
        });
    }

    function getPreloadedResource(key) {
        var store = global.__GENERICUI_PRELOADED_RESOURCES__;
        if (!store || !key) {
            return null;
        }
        var k = String(key);
        if (store[k]) {
            return store[k];
        }
        var clean = k.replace(/^\.?\//, "").split("?")[0];
        if (store[clean]) {
            return store[clean];
        }
        if (store["res://" + clean]) {
            return store["res://" + clean];
        }
        if (store["app/" + clean]) {
            return store["app/" + clean];
        }
        if (store["gui/" + clean]) {
            return store["gui/" + clean];
        }
        if (store["res/" + clean]) {
            return store["res/" + clean];
        }
        return null;
    }

    function extractManifestEntries(manifestData) {
        if (!manifestData) {
            return [];
        }
        if (Array.isArray(manifestData)) {
            return manifestData;
        }
        if (Array.isArray(manifestData.resources)) {
            return manifestData.resources;
        }
        if (Array.isArray(manifestData.entries)) {
            return manifestData.entries;
        }
        if (Array.isArray(manifestData.assets)) {
            return manifestData.assets;
        }
        if (manifestData.drawables && typeof manifestData.drawables === "object") {
            var drawableList = [];
            var dKeys = Object.keys(manifestData.drawables);
            for (var d = 0; d < dKeys.length; d++) {
                var dKey = dKeys[d];
                var dItem = manifestData.drawables[dKey];
                if (dItem && dItem.path) {
                    var dName = dItem.name ? String(dItem.name) : inferResourceName(dItem.path, dItem.id);
                    drawableList.push({
                        id: dItem.id != null ? String(dItem.id) : dKey,
                        type: "drawable",
                        name: dName,
                        path: dItem.path,
                        preloadMode: "image"
                    });
                }
            }
            return drawableList;
        }
        if (typeof manifestData === "object") {
            var list = [];
            var keys = Object.keys(manifestData);
            for (var i = 0; i < keys.length; i++) {
                var k = keys[i];
                var item = manifestData[k];
                if (item && typeof item === "object") {
                    if (!item.id && !item.path) {
                        item.id = k;
                    }
                    list.push(item);
                }
            }
            return list;
        }
        return [];
    }

    function shouldSkipManifestResourcePath(path) {
        if (!path || typeof path !== "string") {
            return false;
        }
        var clean = path.split("?")[0].split("#")[0].toLowerCase();
        return /\.php$/i.test(clean) ||
            /\.map$/i.test(clean) ||
            /\.s[ac]ss$/i.test(clean);
    }

    function resolveEntryPreloadMode(item) {
        if (!item) {
            return "none";
        }
        if (item.bytes instanceof Uint8Array || Array.isArray(item.bytes) ||
            (typeof item.dataUrl === "string" && item.dataUrl.indexOf("data:") === 0) ||
            (typeof item.base64 === "string" && item.base64.length > 0) ||
            typeof item.text === "string"
        ) {
            return "inline";
        }
        var explicitMode = item.preloadMode ? String(item.preloadMode).toLowerCase() : "";
        if (explicitMode === "image" || explicitMode === "active-link" || explicitMode === "preload-link" || explicitMode === "none") {
            return explicitMode;
        }
        var itemType = String(item.type || item.resourceType || "").toLowerCase();
        var targetPath = item.path || item.url || item.src || item.href || "";
        var mimeType = String(item.mimeType || item.contentType || guessMimeType(targetPath || item.name, itemType)).toLowerCase();
        if (mimeType.indexOf("image/") === 0 || itemType === "drawable" || itemType === "images" || itemType === "image") {
            return "image";
        }
        if (mimeType === "text/css" || itemType === "style" || itemType === "styles") {
            return "preload-link";
        }
        return "none";
    }

    function filterManifestEntries(entries, config) {
        if (!Array.isArray(entries)) {
            return [];
        }
        state.resourceBytes = 0;
        state.wasmBinaryBytes = 0;
        state.wasmJsBytes = 0;
        state.jsIrBytes = 0;
        state.loadedBytes = 0;
        var filtered = [];
        for (var i = 0; i < entries.length; i++) {
            var item = entries[i];
            if (!item) {
                continue;
            }
            var itemType = String(item.type || item.resourceType || "").toLowerCase();
            var targetPath = item.path || item.url || item.src || item.href || "";
            var itemSize = (typeof item.size === "number" && item.size > 0) ? item.size : 0;
            if (itemType === "wasm" || /\.wasm(\?.*)?$/i.test(targetPath)) {
                if (itemSize > 0) {
                    state.wasmBinaryBytes = itemSize;
                }
                continue;
            }
            if (itemType === "js") {
                if (itemSize > 0) {
                    state.wasmJsBytes = itemSize;
                    state.jsIrBytes = itemSize;
                }
                continue;
            }
            if (targetPath && shouldSkipManifestResourcePath(targetPath) && !item.bytes && !item.dataUrl && !item.base64 && typeof item.text !== "string") {
                continue;
            }
            var mode = resolveEntryPreloadMode(item);
            if (mode !== "none") {
                state.resourceBytes += itemSize;
            }
            filtered.push(item);
        }
        var wasmSupported = state.wasmSupported !== null ? state.wasmSupported : detectWasmSupport();
        var useWasm = Boolean(wasmSupported && config && config.wasmJsUrl);
        var appBundleBytes = useWasm ? (state.wasmBinaryBytes + state.wasmJsBytes) : state.jsIrBytes;
        state.totalBytes = state.resourceBytes + appBundleBytes;
        return filtered;
    }

    function fetchResourcesCatalogIfNeeded() {
        if (state.pendingResourcesCatalog || typeof global.fetch !== "function") {
            return Promise.resolve(state.pendingResourcesCatalog || null);
        }
        return global.fetch("./gui/genericui-resources.json", { credentials: "same-origin" })
            .then(function (resp) {
                if (!resp || !resp.ok) {
                    return null;
                }
                return resp.text();
            })
            .then(function (text) {
                if (text && text.replace(/^\s+|\s+$/g, "")) {
                    applyGenericUiResourcesCatalog(text);
                }
                return state.pendingResourcesCatalog || null;
            })
            .catch(function () {
                return null;
            });
    }

    function endsWithString(str, suffix) {
        if (!str || !suffix || str.length < suffix.length) {
            return false;
        }
        return str.indexOf(suffix, str.length - suffix.length) !== -1;
    }

    function normalizeRelUrlForCompare(url) {
        return stripQueryAndHash(url).replace(/^\.?\//, "").replace(/^\/+/, "");
    }

    function findMatchingHeadLink(doc, relValue, rawTargetUrl, hashedUrl) {
        if (!doc || !doc.head || typeof doc.head.querySelectorAll !== "function") {
            return null;
        }
        var targetNorm = normalizeRelUrlForCompare(rawTargetUrl || hashedUrl);
        var absTarget = resolveAbsoluteUrl(hashedUrl || rawTargetUrl);
        var absTargetBase = stripQueryAndHash(absTarget);
        var links = doc.head.querySelectorAll('link[rel="' + relValue + '"]');
        for (var i = 0; i < links.length; i++) {
            var link = links[i];
            if (!link) continue;
            var hrefAttr = typeof link.getAttribute === "function" ? (link.getAttribute("href") || "") : (link.href || "");
            var hrefProp = link.href || hrefAttr;
            if (hrefAttr === hashedUrl || hrefAttr === rawTargetUrl || hrefProp === absTarget) {
                return link;
            }
            var candBase = stripQueryAndHash(hrefProp);
            var attrNorm = normalizeRelUrlForCompare(hrefAttr);
            if (absTargetBase && candBase && candBase === absTargetBase) {
                return link;
            }
            if (targetNorm && attrNorm && (attrNorm === targetNorm || endsWithString(attrNorm, "/" + targetNorm) || endsWithString(targetNorm, "/" + attrNorm))) {
                return link;
            }
        }
        return null;
    }

    function registerDeferredResourceEntry(entry, rawTargetUrl, hashedUrl, resolvedAbsoluteUrl) {
        if (!global.__GENERICUI_PRELOADED_RESOURCES__) {
            global.__GENERICUI_PRELOADED_RESOURCES__ = {};
        }
        var store = global.__GENERICUI_PRELOADED_RESOURCES__;
        var id = entry && entry.id != null ? String(entry.id) : (entry && entry.resourceId != null ? String(entry.resourceId) : "");
        var type = (entry && (entry.type || entry.resourceType)) ? String(entry.type || entry.resourceType) : inferResourceType(rawTargetUrl);
        var name = (entry && entry.name) ? String(entry.name) : inferResourceName(rawTargetUrl, id);
        var mimeType = (entry && (entry.mimeType || entry.contentType)) ? String(entry.mimeType || entry.contentType) : guessMimeType(rawTargetUrl || name, type);
        var record = {
            kind: "deferred",
            id: id,
            type: type,
            name: name,
            path: rawTargetUrl,
            hash: entry && (entry.hash || entry.sha1 || entry.version) ? String(entry.hash || entry.sha1 || entry.version) : "",
            url: resolvedAbsoluteUrl,
            relativeUrl: hashedUrl,
            mimeType: mimeType
        };
        registerUrlRecordKeysInStore(store, entry, hashedUrl, resolvedAbsoluteUrl, record);
        return record;
    }

    function resolveManifestEntries(config) {
        if (global.__GENERICUI_RESOURCE_MANIFEST__) {
            var inlineEntries = filterManifestEntries(extractManifestEntries(global.__GENERICUI_RESOURCE_MANIFEST__), config);
            if (inlineEntries.length > 0) {
                return Promise.resolve(inlineEntries);
            }
        }
        var els = getDomElements();
        if (els.manifestScript && els.manifestScript.textContent) {
            var scriptText = els.manifestScript.textContent.replace(/^\s+|\s+$/g, "");
            if (scriptText.length > 0 && scriptText.indexOf("window.__GENERICUI_RESOURCE_MANIFEST__") === -1) {
                try {
                    var parsedInline = JSON.parse(scriptText);
                    global.__GENERICUI_RESOURCE_MANIFEST__ = parsedInline;
                    return Promise.resolve(filterManifestEntries(extractManifestEntries(parsedInline), config));
                } catch (parseErr) {
                    return Promise.reject(parseErr);
                }
            }
        }
        var linkHref = (els.resourcesLink && typeof els.resourcesLink.getAttribute === "function")
            ? cleanTemplateAttr(els.resourcesLink.getAttribute("href"))
            : "";
        var manifestUrl = (config && config.resourceManifestUrl)
            ? config.resourceManifestUrl
            : (linkHref || "./resources.json");
        if (typeof global.fetch !== "function" && typeof global.XMLHttpRequest !== "function") {
            return Promise.resolve([]);
        }
        return downloadWithProgress(manifestUrl, 0, 5, STATUS_LOADING_RESOURCES, 0)
            .then(function (bytes) {
                var jsonText = bytesToUtf8(bytes);
                if (!jsonText || !jsonText.replace(/^\s+|\s+$/g, "")) {
                    return [];
                }
                var parsed = JSON.parse(jsonText);
                global.__GENERICUI_RESOURCE_MANIFEST__ = parsed;
                return filterManifestEntries(extractManifestEntries(parsed), config);
            })
            .catch(function (err) {
                if (config && config.requireResourceManifest === true) {
                    throw err;
                }
                return downloadWithProgress("./gui/genericui-resources.json", 0, 5, STATUS_LOADING_RESOURCES, 0)
                    .then(function (bytes) {
                        var jsonText = bytesToUtf8(bytes);
                        if (!jsonText || !jsonText.replace(/^\s+|\s+$/g, "")) {
                            return [];
                        }
                        var parsed = JSON.parse(jsonText);
                        return filterManifestEntries(extractManifestEntries(parsed), config);
                    })
                    .catch(function () {
                        return [];
                    });
            });
    }

    function preloadSingleResource(entry, minPct, maxPct, config) {
        if (!entry) {
            updateProgress(maxPct, STATUS_LOADING_RESOURCES);
            return Promise.resolve(null);
        }
        if (!global.__GENERICUI_PRELOADED_RESOURCES__) {
            global.__GENERICUI_PRELOADED_RESOURCES__ = {};
        }
        var store = global.__GENERICUI_PRELOADED_RESOURCES__;
        var entrySize = (typeof entry.size === "number" && entry.size > 0) ? entry.size : 0;
        function advanceInlineBytes(bytesLen) {
            if (state.totalBytes > 0) {
                state.loadedBytes += entrySize > 0 ? entrySize : bytesLen;
                var pct = Math.min(99, Math.round((state.loadedBytes / state.totalBytes) * 100));
                updateProgress(pct, STATUS_LOADING_RESOURCES);
            } else {
                updateProgress(maxPct, STATUS_LOADING_RESOURCES);
            }
        }
        if (entry.bytes instanceof Uint8Array) {
            var recBytes = registerPreloadedResourceEntry(entry, entry.bytes);
            advanceInlineBytes(entry.bytes.byteLength);
            return preloadRecordImageElement(recBytes);
        }
        if (Array.isArray(entry.bytes)) {
            var arrBytes = new Uint8Array(entry.bytes);
            var recArr = registerPreloadedResourceEntry(entry, arrBytes);
            advanceInlineBytes(arrBytes.byteLength);
            return preloadRecordImageElement(recArr);
        }
        if (typeof entry.dataUrl === "string" && entry.dataUrl.indexOf("data:") === 0) {
            var commaIdx = entry.dataUrl.indexOf(",");
            var payload = commaIdx >= 0 ? entry.dataUrl.substring(commaIdx + 1) : "";
            var decoded = entry.dataUrl.indexOf(";base64,") !== -1
                ? base64ToBytes(payload)
                : utf8ToBytes(decodeURIComponent(payload));
            var recDataUrl = registerPreloadedResourceEntry(entry, decoded);
            advanceInlineBytes(decoded.byteLength);
            return preloadRecordImageElement(recDataUrl);
        }
        if (typeof entry.base64 === "string" && entry.base64.length > 0) {
            var b64Bytes = base64ToBytes(entry.base64);
            var recB64 = registerPreloadedResourceEntry(entry, b64Bytes);
            advanceInlineBytes(b64Bytes.byteLength);
            return preloadRecordImageElement(recB64);
        }
        if (typeof entry.text === "string") {
            var txtBytes = utf8ToBytes(entry.text);
            var recText = registerPreloadedResourceEntry(entry, txtBytes);
            advanceInlineBytes(txtBytes.byteLength);
            return Promise.resolve(recText);
        }
        var rawTargetUrl = entry.path || entry.url || entry.src || entry.href;
        if (!rawTargetUrl) {
            var recEmpty = registerPreloadedResourceEntry(entry, new Uint8Array(0));
            advanceInlineBytes(0);
            return Promise.resolve(recEmpty);
        }
        var entryHash = entry.hash || entry.sha1 || entry.version || "";
        var hashedUrl = buildHashedResourceUrl(rawTargetUrl, entryHash);
        var resolvedAbsoluteUrl = resolveAbsoluteUrl(hashedUrl);
        var id = entry.id != null ? String(entry.id) : (entry.resourceId != null ? String(entry.resourceId) : "");
        var type = (entry.type || entry.resourceType) ? String(entry.type || entry.resourceType) : inferResourceType(rawTargetUrl);
        var name = entry.name ? String(entry.name) : inferResourceName(rawTargetUrl, id);
        var mimeType = (entry.mimeType || entry.contentType) ? String(entry.mimeType || entry.contentType) : guessMimeType(rawTargetUrl || name, type);
        var mode = resolveEntryPreloadMode(entry);

        if (mode === "none") {
            return Promise.resolve(registerDeferredResourceEntry(entry, rawTargetUrl, hashedUrl, resolvedAbsoluteUrl));
        }

        if (mode === "image") {
            var imgRecord = {
                kind: "image",
                id: id,
                type: type,
                name: name,
                path: rawTargetUrl,
                hash: entryHash,
                url: resolvedAbsoluteUrl,
                relativeUrl: hashedUrl,
                imageElement: null,
                loaded: false,
                naturalWidth: 0,
                naturalHeight: 0,
                mimeType: mimeType
            };
            registerUrlRecordKeysInStore(store, entry, hashedUrl, resolvedAbsoluteUrl, imgRecord);
            if (typeof global.Image !== "function") {
                advanceInlineBytes(0);
                return Promise.resolve(imgRecord);
            }
            return new Promise(function (resolve) {
                var img = new global.Image();
                img.decoding = "async";
                imgRecord.imageElement = img;
                var settled = false;
                var timer = typeof global.setTimeout === "function"
                    ? global.setTimeout(function () {
                        if (!settled) {
                            settled = true;
                            imgRecord.loaded = false;
                            logDiagnostic("image preload timed out for " + resolvedAbsoluteUrl);
                            advanceInlineBytes(0);
                            resolve(imgRecord);
                        }
                    }, 8000)
                    : null;
                function finishImage(isLoaded) {
                    if (settled) {
                        return;
                    }
                    settled = true;
                    if (timer !== null && typeof global.clearTimeout === "function") {
                        global.clearTimeout(timer);
                    }
                    imgRecord.url = img.src || resolvedAbsoluteUrl;
                    imgRecord.loaded = isLoaded;
                    imgRecord.naturalWidth = img.naturalWidth || 0;
                    imgRecord.naturalHeight = img.naturalHeight || 0;
                    registerUrlRecordKeysInStore(store, entry, hashedUrl, imgRecord.url, imgRecord);
                    advanceInlineBytes(0);
                    resolve(imgRecord);
                }
                img.onload = function () {
                    if (typeof img.decode === "function") {
                        try {
                            var decPromise = img.decode();
                            if (decPromise && typeof decPromise.then === "function") {
                                decPromise.then(function () { finishImage(true); }, function () { finishImage(true); });
                                return;
                            }
                        } catch (decErr) {
                        }
                    }
                    finishImage(true);
                };
                img.onerror = function () {
                    logDiagnostic("image preload error for " + resolvedAbsoluteUrl);
                    finishImage(false);
                };
                img.src = hashedUrl;
                if (img.complete) {
                    if (typeof img.decode === "function") {
                        try {
                            var syncDec = img.decode();
                            if (syncDec && typeof syncDec.then === "function") {
                                syncDec.then(function () { finishImage(true); }, function () { finishImage(true); });
                                return;
                            }
                        } catch (syncDecErr) {
                        }
                    }
                    finishImage(true);
                }
            });
        }

        if (mode === "active-link") {
            var els = getDomElements();
            var existingLink = findMatchingHeadLink(els.doc, "stylesheet", rawTargetUrl, hashedUrl);
            var activeStyleRecord = {
                kind: "style",
                id: id,
                type: type,
                name: name,
                path: rawTargetUrl,
                hash: entryHash,
                url: (existingLink && existingLink.href) ? existingLink.href : resolvedAbsoluteUrl,
                relativeUrl: hashedUrl,
                linkElement: existingLink || null,
                loaded: true,
                mimeType: "text/css"
            };
            registerUrlRecordKeysInStore(store, entry, hashedUrl, activeStyleRecord.url, activeStyleRecord);
            if (!existingLink || existingLink.sheet) {
                advanceInlineBytes(0);
                return Promise.resolve(activeStyleRecord);
            }
            return new Promise(function (resolve) {
                var settled = false;
                var timer = typeof global.setTimeout === "function"
                    ? global.setTimeout(function () {
                        if (!settled) {
                            settled = true;
                            advanceInlineBytes(0);
                            resolve(activeStyleRecord);
                        }
                    }, 8000)
                    : null;
                function finishLink(ok) {
                    if (settled) {
                        return;
                    }
                    settled = true;
                    if (timer !== null && typeof global.clearTimeout === "function") {
                        global.clearTimeout(timer);
                    }
                    activeStyleRecord.loaded = ok;
                    activeStyleRecord.url = existingLink.href || resolvedAbsoluteUrl;
                    registerUrlRecordKeysInStore(store, entry, hashedUrl, activeStyleRecord.url, activeStyleRecord);
                    advanceInlineBytes(0);
                    resolve(activeStyleRecord);
                }
                existingLink.addEventListener("load", function () { finishLink(true); }, { once: true });
                existingLink.addEventListener("error", function () { finishLink(false); }, { once: true });
                if (existingLink.sheet) {
                    finishLink(true);
                }
            });
        }

        if (mode === "preload-link") {
            var pEls = getDomElements();
            var doc = pEls.doc;
            var preloadRecord = {
                kind: "style",
                id: id,
                type: type,
                name: name,
                path: rawTargetUrl,
                hash: entryHash,
                url: resolvedAbsoluteUrl,
                relativeUrl: hashedUrl,
                preloadLink: null,
                loaded: false,
                mimeType: "text/css"
            };
            registerUrlRecordKeysInStore(store, entry, hashedUrl, resolvedAbsoluteUrl, preloadRecord);
            if (!doc || !doc.head || typeof doc.createElement !== "function") {
                preloadRecord.loaded = true;
                advanceInlineBytes(0);
                return Promise.resolve(preloadRecord);
            }
            var existingPreload = findMatchingHeadLink(doc, "preload", rawTargetUrl, hashedUrl);
            if (existingPreload) {
                preloadRecord.preloadLink = existingPreload;
                preloadRecord.url = existingPreload.href || resolvedAbsoluteUrl;
                preloadRecord.loaded = true;
                registerUrlRecordKeysInStore(store, entry, hashedUrl, preloadRecord.url, preloadRecord);
                advanceInlineBytes(0);
                return Promise.resolve(preloadRecord);
            }
            var preloadLink = doc.createElement("link");
            preloadLink.setAttribute("rel", "preload");
            preloadLink.setAttribute("as", "style");
            preloadLink.setAttribute("href", hashedUrl);
            preloadRecord.preloadLink = preloadLink;
            return new Promise(function (resolve) {
                var settled = false;
                var timer = typeof global.setTimeout === "function"
                    ? global.setTimeout(function () {
                        if (!settled) {
                            settled = true;
                            preloadRecord.loaded = false;
                            advanceInlineBytes(0);
                            resolve(preloadRecord);
                        }
                    }, 8000)
                    : null;
                function finishPreload(ok) {
                    if (settled) {
                        return;
                    }
                    settled = true;
                    if (timer !== null && typeof global.clearTimeout === "function") {
                        global.clearTimeout(timer);
                    }
                    preloadRecord.loaded = ok;
                    preloadRecord.url = preloadLink.href || resolvedAbsoluteUrl;
                    registerUrlRecordKeysInStore(store, entry, hashedUrl, preloadRecord.url, preloadRecord);
                    advanceInlineBytes(0);
                    resolve(preloadRecord);
                }
                preloadLink.addEventListener("load", function () { finishPreload(true); }, { once: true });
                preloadLink.addEventListener("error", function () { finishPreload(false); }, { once: true });
                doc.head.appendChild(preloadLink);
            });
        }

        advanceInlineBytes(0);
        return Promise.resolve(null);
    }

    function preloadAllResources(config) {
        updateProgress(0, STATUS_LOADING_RESOURCES);
        return Promise.all([
            resolveManifestEntries(config),
            fetchResourcesCatalogIfNeeded()
        ]).then(function (results) {
            var entries = results[0];
            if (!entries || entries.length === 0) {
                if (state.pendingResourcesCatalog) {
                    applyGenericUiResourcesCatalog(state.pendingResourcesCatalog);
                }
                if (state.totalBytes <= 0) {
                    updateProgress(50, STATUS_LOADING_RESOURCES);
                }
                return global.__GENERICUI_PRELOADED_RESOURCES__;
            }
            var preloadEntries = [];
            for (var i = 0; i < entries.length; i++) {
                var item = entries[i];
                if (!item) continue;
                var mode = resolveEntryPreloadMode(item);
                if (mode === "none") {
                    var rawUrl = item.path || item.url || item.src || item.href;
                    if (rawUrl) {
                        var h = item.hash || item.sha1 || item.version || "";
                        var hUrl = buildHashedResourceUrl(rawUrl, h);
                        registerDeferredResourceEntry(item, rawUrl, hUrl, resolveAbsoluteUrl(hUrl));
                    }
                } else {
                    preloadEntries.push(item);
                }
            }
            if (preloadEntries.length === 0) {
                if (state.pendingResourcesCatalog) {
                    applyGenericUiResourcesCatalog(state.pendingResourcesCatalog);
                }
                if (state.totalBytes <= 0) {
                    updateProgress(50, STATUS_LOADING_RESOURCES);
                } else {
                    var onlyDeferredPct = Math.min(99, Math.round((state.loadedBytes / state.totalBytes) * 100));
                    updateProgress(onlyDeferredPct, STATUS_LOADING_RESOURCES);
                }
                return global.__GENERICUI_PRELOADED_RESOURCES__;
            }
            var count = preloadEntries.length;
            var nextIndex = 0;
            var completed = 0;
            var concurrency = Math.max(1, Math.min(6, count));

            function runWorker() {
                if (nextIndex >= count) {
                    return Promise.resolve();
                }
                var item = preloadEntries[nextIndex++];
                return preloadSingleResource(item, 5, 5, config).then(function () {
                    completed++;
                    if (state.totalBytes <= 0) {
                        updateProgress(5 + Math.floor((completed / count) * 45), STATUS_LOADING_RESOURCES);
                    }
                    return runWorker();
                });
            }

            var workers = [];
            for (var w = 0; w < concurrency; w++) {
                workers.push(runWorker());
            }
            return Promise.all(workers).then(function () {
                if (state.pendingResourcesCatalog) {
                    applyGenericUiResourcesCatalog(state.pendingResourcesCatalog);
                }
                if (state.totalBytes > 0) {
                    var resDonePct = Math.min(99, Math.round((state.loadedBytes / state.totalBytes) * 100));
                    updateProgress(resDonePct, STATUS_LOADING_RESOURCES);
                } else {
                    updateProgress(50, STATUS_LOADING_RESOURCES);
                }
                return global.__GENERICUI_PRELOADED_RESOURCES__;
            });
        });
    }

    function installWasmHooks() {
        if (!global.__GENERICUI_WASM_FETCH_HOOKED__ && typeof global.fetch === "function") {
            global.__GENERICUI_WASM_FETCH_HOOKED__ = true;
            var originalFetch = global.fetch.bind(global);
            global.fetch = function (input, init) {
                var reqUrl = typeof input === "string"
                    ? input
                    : (input && typeof input.url === "string"
                        ? input.url
                        : (input && typeof input.href === "string" ? input.href : String(input || "")));
                var reqClean = reqUrl.split("?")[0];
                var reqFile = reqClean.split("/").pop();
                var isWasmRequest = /\.wasm$/i.test(reqClean);
                var cached = state.preloadedWasmBytes[reqUrl] ||
                    state.preloadedWasmBytes[reqClean] ||
                    (reqFile ? state.preloadedWasmBytes[reqFile] : null) ||
                    (isWasmRequest ? state.preloadedWasmBytes["*"] : null);
                if (cached && typeof global.Response === "function") {
                    logDiagnostic("fetch " + resolveAbsoluteUrl(reqUrl) + " -> served from preloaded Wasm bytes (" + cached.byteLength + " bytes)");
                    var slice = cached.buffer.slice(cached.byteOffset, cached.byteOffset + cached.byteLength);
                    return Promise.resolve(new global.Response(slice, {
                        status: 200,
                        headers: { "Content-Type": "application/wasm" }
                    }));
                }
                if (isWasmRequest) {
                    var preloadedNames = Object.keys(state.preloadedWasmBytes).join(", ") || "(none)";
                    logDiagnostic("fetch " + resolveAbsoluteUrl(reqUrl) + " -> not in preloaded Wasm cache (preloaded: " + preloadedNames + "); requesting from network");
                }
                function logWasmResponse(label, res) {
                    if (isWasmRequest && res) {
                        logDiagnostic(label + " " + (res.url || resolveAbsoluteUrl(reqUrl)) + " -> " + res.status + " " + (res.statusText || "") + " (" + (res.headers ? res.headers.get("Content-Type") : "?") + ")");
                    }
                    return res;
                }
                if (isWasmRequest) {
                    return originalFetch(input, init).then(function (res) {
                        return logWasmResponse("fetch", res);
                    });
                }
                return originalFetch(input, init);
            };
        }

        if (!global.__GENERICUI_WASM_COMPILE_HOOKED__ && typeof global.WebAssembly === "object" && global.WebAssembly !== null) {
            global.__GENERICUI_WASM_COMPILE_HOOKED__ = true;
            var wasmObj = global.WebAssembly;
            var methods = ["instantiateStreaming", "compileStreaming", "instantiate", "compile"];
            for (var i = 0; i < methods.length; i++) {
                (function (methodName) {
                    var orig = wasmObj[methodName];
                    if (typeof orig === "function") {
                        var boundOrig = orig.bind(wasmObj);
                        try {
                            wasmObj[methodName] = function () {
                                var args = arguments;
                                var source = args.length > 0 ? args[0] : undefined;
                                var sourceInfo = { method: "WebAssembly." + methodName };

                                function describeResponse(res) {
                                    if (res && typeof res === "object" && typeof res.status === "number") {
                                        sourceInfo.responseUrl = res.url || "(constructed Response, no URL)";
                                        sourceInfo.httpStatus = res.status + " " + (res.statusText || "");
                                        sourceInfo.contentType = res.headers ? res.headers.get("Content-Type") : "";
                                    }
                                }

                                if (source && typeof source.then === "function") {
                                    source.then(describeResponse, function (srcErr) {
                                        sourceInfo.sourcePromiseRejected = srcErr && srcErr.message ? srcErr.message : String(srcErr);
                                    });
                                } else if (source && typeof source.byteLength === "number") {
                                    sourceInfo.inputBytes = source.byteLength;
                                } else if (source && typeof source === "object" && typeof source.status === "number") {
                                    describeResponse(source);
                                } else if (source && typeof global.WebAssembly.Module === "function" && source instanceof global.WebAssembly.Module) {
                                    sourceInfo.input = "WebAssembly.Module";
                                }

                                logDiagnostic(sourceInfo.method + " called" + describeContext({ inputBytes: sourceInfo.inputBytes, input: sourceInfo.input }));
                                var p = boundOrig.apply(wasmObj, args);
                                if (p && typeof p.then === "function") {
                                    p.then(function () {
                                        logDiagnostic(sourceInfo.method + " succeeded" + describeContext({ responseUrl: sourceInfo.responseUrl, httpStatus: sourceInfo.httpStatus }));
                                    }, function (wasmErr) {
                                        logDiagnostic(sourceInfo.method + " failed: " + (wasmErr && wasmErr.name ? wasmErr.name + ": " : "") + (wasmErr && wasmErr.message ? wasmErr.message : String(wasmErr)) + describeContext(sourceInfo));
                                        if (wasmErr && typeof wasmErr === "object") {
                                            try {
                                                wasmErr.genericUiWasmContext = sourceInfo;
                                            } catch (annotateErr) {
                                            }
                                        }
                                    });
                                    if (state.loadingWasm) {
                                        p.catch(function () {});
                                        state.activeWasmPromises.push(p);
                                    }
                                }
                                return p;
                            };
                        } catch (e) {
                        }
                    }
                })(methods[i]);
            }
        }
    }

    function registerPreloadedWasmBinary(wasmUrl, wasmBytes) {
        if (!wasmUrl || !wasmBytes) {
            return;
        }
        installWasmHooks();
        var cleanUrl = wasmUrl.split("?")[0];
        var cleanName = cleanUrl.split("/").pop();
        state.preloadedWasmBytes[wasmUrl] = wasmBytes;
        state.preloadedWasmBytes[cleanUrl] = wasmBytes;
        state.preloadedWasmBytes["*"] = wasmBytes;
        if (cleanName) {
            state.preloadedWasmBytes[cleanName] = wasmBytes;
        }
        logDiagnostic("registered preloaded Wasm binary " + cleanName + " (" + wasmBytes.byteLength + " bytes) from " + resolveAbsoluteUrl(wasmUrl));
    }

    function snapshotGlobalPromiseExports(beforeKeys) {
        var found = [];
        try {
            var currentKeys = Object.keys(global);
            for (var i = 0; i < currentKeys.length; i++) {
                var k = currentKeys[i];
                if (!beforeKeys[k]) {
                    var val = global[k];
                    if (val && (typeof val === "object" || typeof val === "function") && typeof val.then === "function") {
                        val.catch(function () {});
                        found.push(val);
                    }
                }
            }
        } catch (e) {
        }
        return found;
    }

    function executeDownloadedScript(jsBytes, sourceUrl, isWasm) {
        return new Promise(function (resolve, reject) {
            var settled = false;
            function settleResolve() {
                if (!settled) {
                    settled = true;
                    state.onWasmAsyncFailure = null;
                    resolve();
                }
            }
            function settleReject(err) {
                if (!settled) {
                    settled = true;
                    state.onWasmAsyncFailure = null;
                    reject(err);
                }
            }

            if (isWasm) {
                state.activeWasmPromises = [];
                state.onWasmAsyncFailure = settleReject;
            }

            function finalizeExecution(beforeKeys) {
                if (!isWasm) {
                    settleResolve();
                    return;
                }
                var exportedPromises = snapshotGlobalPromiseExports(beforeKeys);
                var allPromises = state.activeWasmPromises.concat(exportedPromises);
                logDiagnostic("executed " + resolveAbsoluteUrl(sourceUrl) + "; awaiting " + allPromises.length + " Wasm initialization promise(s)");
                if (allPromises.length > 0) {
                    Promise.all(allPromises).then(function () {
                        logDiagnostic("Kotlin/Wasm module initialized successfully");
                        settleResolve();
                    }).catch(function (wasmErr) {
                        settleReject(createLoaderError(
                            "Kotlin/Wasm module failed to initialize after executing " + resolveAbsoluteUrl(sourceUrl),
                            wasmErr,
                            { phase: "Wasm initialization", glueScript: resolveAbsoluteUrl(sourceUrl) }
                        ));
                    });
                } else {
                    settleResolve();
                }
            }

            try {
                var code = bytesToUtf8(jsBytes);
                var els = getDomElements();
                if (!els.doc) {
                    settleResolve();
                    return;
                }

                var beforeKeys = {};
                if (isWasm) {
                    try {
                        var keys = Object.keys(global);
                        for (var i = 0; i < keys.length; i++) {
                            beforeKeys[keys[i]] = true;
                        }
                    } catch (e) {
                    }
                }

                var cleanUrl = sourceUrl.split("?")[0];
                var isEsModule = /\.mjs$/i.test(cleanUrl) ||
                    /(?:^|\n)\s*(?:import|export)\s+/m.test(code);

                if (isWasm && !isEsModule && sourceUrl) {
                    var wasmGlueScript = els.doc.createElement("script");
                    wasmGlueScript.src = sourceUrl;
                    wasmGlueScript.onload = function () {
                        finalizeExecution(beforeKeys);
                    };
                    wasmGlueScript.onerror = function () {
                        settleReject(createLoaderError(
                            "Failed to load Wasm glue script " + resolveAbsoluteUrl(sourceUrl) + " via <script src> (HTTP error, blocked by CSP, or network failure)",
                            null,
                            { phase: "Wasm glue script", scriptUrl: resolveAbsoluteUrl(sourceUrl) }
                        ));
                    };
                    logDiagnostic("executing Wasm glue script " + resolveAbsoluteUrl(sourceUrl) + " via <script src> (keeps webpack publicPath at the script's directory)");
                    (els.doc.body || els.doc.head || els.doc.documentElement).appendChild(wasmGlueScript);
                    return;
                }

                if (isEsModule) {
                    if (sourceUrl) {
                        var directModScript = els.doc.createElement("script");
                        directModScript.type = "module";
                        directModScript.src = sourceUrl;
                        directModScript.onload = function () {
                            finalizeExecution(beforeKeys);
                        };
                        directModScript.onerror = function () {
                            settleReject(createLoaderError(
                                "Failed to execute ES module script " + resolveAbsoluteUrl(sourceUrl),
                                null,
                                { phase: isWasm ? "Wasm glue script" : "JS bundle", scriptUrl: resolveAbsoluteUrl(sourceUrl), bytes: jsBytes ? jsBytes.byteLength : 0 }
                            ));
                        };
                        logDiagnostic("executing ES module script " + resolveAbsoluteUrl(sourceUrl) + " via <script type=\"module\" src>");
                        (els.doc.body || els.doc.head || els.doc.documentElement).appendChild(directModScript);
                        return;
                    }
                    if (typeof global.Blob === "function" && global.URL && typeof global.URL.createObjectURL === "function") {
                        var blob = new global.Blob([code], { type: "text/javascript" });
                        var blobUrl = global.URL.createObjectURL(blob);
                        var modScript = els.doc.createElement("script");
                        modScript.type = "module";
                        modScript.src = blobUrl;
                        modScript.onload = function () {
                            global.URL.revokeObjectURL(blobUrl);
                            finalizeExecution(beforeKeys);
                        };
                        modScript.onerror = function () {
                            global.URL.revokeObjectURL(blobUrl);
                            settleReject(createLoaderError(
                                "Failed to execute ES module script " + resolveAbsoluteUrl(sourceUrl),
                                null,
                                { phase: isWasm ? "Wasm glue script" : "JS bundle", scriptUrl: resolveAbsoluteUrl(sourceUrl), bytes: jsBytes ? jsBytes.byteLength : 0 }
                            ));
                        };
                        (els.doc.body || els.doc.head || els.doc.documentElement).appendChild(modScript);
                        return;
                    }
                }

                if (code.length > 0) {
                    var inlineScript = els.doc.createElement("script");
                    inlineScript.type = "text/javascript";
                    inlineScript.text = code + "\n//# sourceURL=" + sourceUrl;
                    logDiagnostic("executing " + (isWasm ? "Wasm glue" : "JS bundle") + " " + resolveAbsoluteUrl(sourceUrl) + " inline (" + jsBytes.byteLength + " bytes)");
                    (els.doc.body || els.doc.head || els.doc.documentElement).appendChild(inlineScript);
                    finalizeExecution(beforeKeys);
                } else {
                    var extScript = els.doc.createElement("script");
                    extScript.src = sourceUrl;
                    extScript.onload = function () {
                        finalizeExecution(beforeKeys);
                    };
                    extScript.onerror = function () {
                        settleReject(createLoaderError(
                            "Failed to load script " + resolveAbsoluteUrl(sourceUrl) + " (downloaded body was empty and <script src> also failed)",
                            null,
                            { phase: isWasm ? "Wasm glue script" : "JS bundle", scriptUrl: resolveAbsoluteUrl(sourceUrl) }
                        ));
                    };
                    (els.doc.body || els.doc.head || els.doc.documentElement).appendChild(extScript);
                }
            } catch (err) {
                settleReject(createLoaderError(
                    "Exception while executing " + resolveAbsoluteUrl(sourceUrl),
                    err,
                    { phase: isWasm ? "Wasm glue script" : "JS bundle", scriptUrl: resolveAbsoluteUrl(sourceUrl) }
                ));
            }
        });
    }

    function cleanTemplateAttr(val) {
        if (!val || val.indexOf("{{") !== -1) {
            return "";
        }
        if (val.charAt(0) === "?") {
            return "";
        }
        return val;
    }

    function normalizePinnedRuntime(raw) {
        if (!raw) {
            return "";
        }
        var lower = String(raw).replace(/^\s+|\s+$/g, "").toLowerCase();
        if (lower === "wasm" || lower === "wasmjs" || lower === "wasm-js") {
            return "wasmJs";
        }
        if (lower === "js" || lower === "jsir" || lower === "js-ir") {
            return "js";
        }
        return "";
    }

    function readQueryRuntimeParam() {
        try {
            if (global.location && typeof global.location.search === "string" && typeof global.URLSearchParams === "function") {
                var params = new global.URLSearchParams(global.location.search);
                return params.get("runtime") || "";
            }
        } catch (e) {
        }
        return "";
    }

    function resolveLoaderConfig() {
        var cfg = global.GenericUiLoaderConfig || {};
        var els = getDomElements();
        var wasmTag = els.wasmDescriptor;
        var jsTag = els.jsDescriptor;
        var scriptEl = els.loaderScript;
        var splashEl = els.splash;

        function readTagAttr(el, attrName) {
            if (el && typeof el.getAttribute === "function") {
                return cleanTemplateAttr(el.getAttribute(attrName));
            }
            return "";
        }

        var pinnedRuntime = normalizePinnedRuntime(
            readQueryRuntimeParam() ||
            global.__GENERICUI_TEST_RUNTIME__ ||
            cfg.pinnedRuntime ||
            readTagAttr(scriptEl, "data-pinned-runtime")
        );

        var rawWasmSrc = readTagAttr(wasmTag, "src");
        var isDirectWasmBinary = /\.wasm(\?.*)?$/i.test(rawWasmSrc);

        var jsIrUrl = cfg.jsIrUrl ||
            readTagAttr(jsTag, "src") ||
            readTagAttr(scriptEl, "data-js-ir-url") ||
            readTagAttr(splashEl, "data-js-ir-url") ||
            cfg.appBundleUrl ||
            readTagAttr(scriptEl, "data-app-bundle-url");

        var additionalJsUrls = [];
        if (els.doc && typeof els.doc.querySelectorAll === "function") {
            var allJsTags = els.doc.querySelectorAll('script[type="loader-js"]');
            for (var j = 1; j < allJsTags.length; j++) {
                var extraSrc = readTagAttr(allJsTags[j], "src");
                if (extraSrc) {
                    if (pinnedRuntime === "wasmJs" && /(?:^|\/)(?:js|test-js)\//i.test(extraSrc)) {
                        continue;
                    }
                    additionalJsUrls.push(extraSrc);
                }
            }
        }

        var wasmJsUrl = cfg.wasmJsUrl ||
            (isDirectWasmBinary ? "" : rawWasmSrc) ||
            readTagAttr(scriptEl, "data-wasm-js-url") ||
            readTagAttr(splashEl, "data-wasm-js-url");

        var wasmBinaryUrl = cfg.wasmBinaryUrl ||
            readTagAttr(wasmTag, "data-wasm-binary") ||
            readTagAttr(wasmTag, "data-wasm-binary-src") ||
            (isDirectWasmBinary ? rawWasmSrc : "") ||
            readTagAttr(scriptEl, "data-wasm-binary-url") ||
            readTagAttr(splashEl, "data-wasm-binary-url");

        if (pinnedRuntime === "js") {
            wasmJsUrl = "";
            wasmBinaryUrl = "";
        } else if (pinnedRuntime === "wasmJs") {
            jsIrUrl = "";
        }

        var resourcesLink = els.resourcesLink;
        var resourceManifestUrl = cfg.resourceManifestUrl ||
            readTagAttr(resourcesLink, "href") ||
            readTagAttr(scriptEl, "data-resource-manifest-url") ||
            readTagAttr(splashEl, "data-resource-manifest-url") ||
            "./resources.json";

        var fadeDurationMs = typeof cfg.fadeDurationMs === "number"
            ? cfg.fadeDurationMs
            : (parseInt(readTagAttr(scriptEl, "data-fade-duration-ms") || readTagAttr(splashEl, "data-fade-duration-ms"), 10) || 350);

        return {
            pinnedRuntime: pinnedRuntime,
            wasmJsUrl: wasmJsUrl,
            wasmBinaryUrl: wasmBinaryUrl,
            jsIrUrl: jsIrUrl,
            additionalJsUrls: additionalJsUrls,
            resourceManifestUrl: resourceManifestUrl,
            requireResourceManifest: cfg.requireResourceManifest === true,
            fadeDurationMs: fadeDurationMs
        };
    }

    function loadAdditionalJsScriptsSequentially(additionalUrls) {
        if (!additionalUrls || additionalUrls.length === 0) {
            return Promise.resolve();
        }
        var chain = Promise.resolve();
        for (var i = 0; i < additionalUrls.length; i++) {
            (function (scriptUrl) {
                chain = chain.then(function () {
                    return downloadWithProgress(scriptUrl, 95, 99, STATUS_LOADING_APPLICATION, 0)
                        .then(function (scriptBytes) {
                            return executeDownloadedScript(scriptBytes, scriptUrl, false);
                        });
                });
            })(additionalUrls[i]);
        }
        return chain;
    }

    function loadJsIrFallback(config, statusOverride, priorWasmError) {
        if (!config.jsIrUrl) {
            throw createLoaderError(
                "Neither a supported WebAssembly bundle nor a fallback JS IR bundle URL was configured.",
                priorWasmError || null,
                { wasmJsUrl: config.wasmJsUrl, wasmBinaryUrl: config.wasmBinaryUrl, jsIrUrl: config.jsIrUrl }
            );
        }
        var statusMsg = statusOverride || STATUS_LOADING_APPLICATION;
        state.loadingWasm = false;
        state.runtimeTarget = "js-ir";
        global.__GENERICUI_WEB_RUNTIME__ = "js-ir";
        logDiagnostic("loading JS IR bundle " + resolveAbsoluteUrl(config.jsIrUrl) + (priorWasmError ? " (fallback after WebAssembly failure)" : ""));
        if (state.resourceBytes + state.jsIrBytes > 0) {
            state.totalBytes = state.resourceBytes + state.jsIrBytes;
            state.loadedBytes = state.resourceBytes;
            var jsStartPct = Math.min(99, Math.round((state.loadedBytes / state.totalBytes) * 100));
            updateProgress(jsStartPct, statusMsg);
        } else {
            updateProgress(50, statusMsg);
        }
        return downloadWithProgress(config.jsIrUrl, 55, 95, statusMsg, state.jsIrBytes)
            .then(function (jsBytes) {
                updateProgress(99, statusMsg);
                return executeDownloadedScript(jsBytes, config.jsIrUrl, false);
            })
            .catch(function (jsErr) {
                if (priorWasmError) {
                    var combined = createLoaderError(
                        "Both the WebAssembly bundle and the JS fallback bundle failed to load",
                        jsErr,
                        { jsIrUrl: resolveAbsoluteUrl(config.jsIrUrl), wasmJsUrl: resolveAbsoluteUrl(config.wasmJsUrl || "") }
                    );
                    combined.suppressed = [priorWasmError];
                    throw combined;
                }
                throw jsErr;
            });
    }

    function loadWasmPrimaryWithFallback(config) {
        var strictWasmOnly = config.pinnedRuntime === "wasmJs";
        var strictJsOnly = config.pinnedRuntime === "js";
        var canFallback = !strictWasmOnly && Boolean(config.jsIrUrl && config.jsIrUrl !== config.wasmJsUrl);
        state.canFallbackToJs = canFallback;
        logDiagnostic("config" + describeContext({
            pinnedRuntime: config.pinnedRuntime || "(auto)",
            wasmJsUrl: config.wasmJsUrl ? resolveAbsoluteUrl(config.wasmJsUrl) : "",
            wasmBinaryUrl: config.wasmBinaryUrl ? resolveAbsoluteUrl(config.wasmBinaryUrl) : "",
            jsIrUrl: config.jsIrUrl ? resolveAbsoluteUrl(config.jsIrUrl) : "",
            canFallbackToJs: canFallback
        }));
        if (strictJsOnly) {
            return loadJsIrFallback(config, STATUS_LOADING_APPLICATION, null);
        }
        var wasmSupported = state.wasmSupported !== null ? state.wasmSupported : detectWasmSupport();
        logDiagnostic("WebAssembly + WasmGC support detected: " + wasmSupported);
        if (strictWasmOnly && !wasmSupported) {
            return Promise.reject(createLoaderError(
                "Strict wasmJs runtime pinned, but WebAssembly (with WasmGC) is not supported in this runtime.",
                null,
                { pinnedRuntime: "wasmJs", userAgent: global.navigator ? global.navigator.userAgent : "" }
            ));
        }
        if (strictWasmOnly && !config.wasmJsUrl) {
            return Promise.reject(createLoaderError(
                "Strict wasmJs runtime pinned, but no WasmJS bundle loader URL was configured.",
                null,
                { pinnedRuntime: "wasmJs", wasmBinaryUrl: config.wasmBinaryUrl || "" }
            ));
        }
        if (wasmSupported && config.wasmJsUrl) {
            installWasmHooks();
            state.loadingWasm = true;
            state.runtimeTarget = "wasm";
            global.__GENERICUI_WEB_RUNTIME__ = "wasm";
            if (state.totalBytes > 0) {
                var wasmStartPct = Math.min(99, Math.round((state.loadedBytes / state.totalBytes) * 100));
                updateProgress(wasmStartPct, STATUS_LOADING_APPLICATION);
            } else {
                updateProgress(50, STATUS_LOADING_APPLICATION);
            }

            var wasmChain = Promise.resolve();
            if (config.wasmBinaryUrl) {
                wasmChain = downloadWithProgress(config.wasmBinaryUrl, 50, 80, STATUS_LOADING_APPLICATION, state.wasmBinaryBytes)
                    .then(function (wasmBytes) {
                        registerPreloadedWasmBinary(config.wasmBinaryUrl, wasmBytes);
                    });
            }

            return wasmChain
                .then(function () {
                    var startPct = config.wasmBinaryUrl ? 80 : 55;
                    return downloadWithProgress(config.wasmJsUrl, startPct, 95, STATUS_LOADING_APPLICATION, state.wasmJsBytes);
                })
                .then(function (wasmJsBytes) {
                    updateProgress(99, STATUS_LOADING_APPLICATION);
                    return executeDownloadedScript(wasmJsBytes, config.wasmJsUrl, true);
                })
                .then(function () {
                    state.loadingWasm = false;
                })
                .catch(function (wasmErr) {
                    state.loadingWasm = false;
                    logWasmFallbackErrorSilently(wasmErr);
                    if (canFallback && !state.hasError) {
                        state.currentProgress = state.totalBytes > 0
                            ? Math.min(99, Math.round((state.resourceBytes / Math.max(1, state.resourceBytes + state.jsIrBytes)) * 100))
                            : 50;
                        updateProgress(state.currentProgress, STATUS_LOADING_FALLBACK);
                        return loadJsIrFallback(config, STATUS_LOADING_FALLBACK, wasmErr);
                    }
                    throw wasmErr;
                });
        }

        if (config.wasmJsUrl && canFallback) {
            var unsupportedErr = createLoaderError(
                "WebAssembly (with WasmGC) is not supported in this browser; loading JS fallback.",
                null,
                { userAgent: global.navigator ? global.navigator.userAgent : "" }
            );
            logWasmFallbackErrorSilently(unsupportedErr);
            state.currentProgress = state.totalBytes > 0
                ? Math.min(99, Math.round((state.resourceBytes / Math.max(1, state.resourceBytes + state.jsIrBytes)) * 100))
                : 50;
            updateProgress(state.currentProgress, STATUS_LOADING_FALLBACK);
            return loadJsIrFallback(config, STATUS_LOADING_FALLBACK, unsupportedErr);
        }

        return loadJsIrFallback(config, STATUS_LOADING_APPLICATION, null);
    }

    function errorFromEvent(event) {
        if (event && event.error) {
            var e = event.error;
            if (e && typeof e === "object" && !e.genericUiContext && (event.filename || event.lineno)) {
                try {
                    e.genericUiContext = {
                        source: (event.filename || "?") + ":" + (event.lineno || 0) + ":" + (event.colno || 0)
                    };
                } catch (annotateErr) {
                }
            }
            return e;
        }
        return createLoaderError(
            (event && event.message ? event.message : "Unhandled runtime error (no error object; possibly a cross-origin script error)"),
            null,
            {
                source: event && event.filename ? event.filename + ":" + (event.lineno || 0) + ":" + (event.colno || 0) : "",
                target: event && event.target && event.target.tagName ? event.target.tagName + " " + (event.target.src || event.target.href || "") : ""
            }
        );
    }

    function installGlobalErrorListeners() {
        if (typeof global.addEventListener !== "function") {
            return;
        }
        global.addEventListener("error", function (event) {
            var errObj = errorFromEvent(event);
            logDiagnostic("window error event: " + (errObj && errObj.message ? errObj.message : String(errObj)));
            if (state.loadingWasm && state.canFallbackToJs && typeof state.onWasmAsyncFailure === "function") {
                if (event && typeof event.preventDefault === "function") {
                    event.preventDefault();
                }
                state.onWasmAsyncFailure(errObj);
                return;
            }
            showError(errObj, STATUS_ERROR);
        });
        global.addEventListener("unhandledrejection", function (event) {
            var reason = event && event.reason !== undefined && event.reason !== null
                ? event.reason
                : createLoaderError("Unhandled Promise rejection with no reason value", null, null);
            logDiagnostic("unhandled rejection: " + (reason && reason.message ? reason.message : String(reason)));
            if (state.loadingWasm && state.canFallbackToJs && typeof state.onWasmAsyncFailure === "function") {
                if (event && typeof event.preventDefault === "function") {
                    event.preventDefault();
                }
                state.onWasmAsyncFailure(reason);
                return;
            }
            showError(reason, STATUS_ERROR);
        });
    }

    function ensureRootContainer() {
        var doc = global.document;
        if (!doc) {
            return null;
        }
        var root = (typeof doc.getElementsByTagName === "function" && doc.getElementsByTagName("genericui:app")[0]) ||
            (typeof doc.querySelector === "function" ? doc.querySelector("genericui\\:app") : null);
        if (!root && doc.body && typeof doc.createElement === "function") {
            root = doc.createElement("genericui:app");
            doc.body.appendChild(root);
        }
        if (root && typeof root.removeAttribute === "function") {
            root.removeAttribute("id");
            root.removeAttribute("data-bs-theme");
        }
        return root;
    }

    function unregisterLegacyServiceWorkers() {
        if (!global.navigator || !("serviceWorker" in global.navigator)) {
            return Promise.resolve();
        }
        var sw = global.navigator.serviceWorker;
        if (!sw || typeof sw.getRegistrations !== "function") {
            return Promise.resolve();
        }
        return sw.getRegistrations().then(function (regs) {
            if (!Array.isArray(regs)) return;
            var removals = [];
            for (var i = 0; i < regs.length; i++) {
                var reg = regs[i];
                var url = (reg && reg.active && reg.active.scriptURL) ||
                    (reg && reg.waiting && reg.waiting.scriptURL) ||
                    (reg && reg.installing && reg.installing.scriptURL) ||
                    "";
                if (/\/(?:gui\/)?genericui-sw\.js(?:\?.*)?$/i.test(url) && typeof reg.unregister === "function") {
                    removals.push(reg.unregister().catch(function () {}));
                }
            }
            return Promise.all(removals);
        }).catch(function () {});
    }

    function registerServiceWorkerIfEnabled() {
        var doc = global.document;
        if (!doc || !global.navigator || !("serviceWorker" in global.navigator)) {
            return;
        }
        var manifestLink = typeof doc.getElementById === "function" ? doc.getElementById("genericui-web-manifest") : null;
        var swMeta = typeof doc.getElementById === "function" ? doc.getElementById("genericui-sw-enabled") : null;
        var isSwEnabled = Boolean(manifestLink) || Boolean(swMeta && swMeta.getAttribute("content") === "true");
        if (isSwEnabled && global.navigator.serviceWorker && typeof global.navigator.serviceWorker.register === "function") {
            try {
                var p = global.navigator.serviceWorker.register("./serviceworker.js");
                if (p && typeof p.catch === "function") {
                    p.catch(function () {});
                }
            } catch (e) {
            }
        }
    }

    function startLoader() {
        applyInitialBrowserTheme();
        installGlobalErrorListeners();
        ensureRootContainer();
        unregisterLegacyServiceWorkers();
        var config = resolveLoaderConfig();

        updateProgress(0, STATUS_INITIALIZING);
        state.wasmSupported = detectWasmSupport();
        return preloadAllResources(config)
            .then(function () {
                if (!config.wasmJsUrl && !config.jsIrUrl) {
                    return loadAdditionalJsScriptsSequentially(config.additionalJsUrls);
                }
                if (state.totalBytes <= 0) {
                    updateProgress(50, STATUS_LOADING_APPLICATION);
                } else {
                    var afterResPct = Math.min(99, Math.round((state.loadedBytes / state.totalBytes) * 100));
                    updateProgress(afterResPct, STATUS_LOADING_APPLICATION);
                }
                return loadWasmPrimaryWithFallback(config)
                    .then(function () {
                        return loadAdditionalJsScriptsSequentially(config.additionalJsUrls);
                    });
            })
            .then(function () {
                registerServiceWorkerIfEnabled();
                global.__GENERICUI_LOADER_READY__ = true;
            })
            .catch(function (err) {
                global.__GENERICUI_LOADER_ERROR__ = err ? (err.message || String(err)) : "Loader failed";
                global.__GENERICUI_LOADER_READY__ = true;
                showError(err, STATUS_ERROR);
            });
    }

    global.GenericUiSplash = {
        STATUS_INITIALIZING: STATUS_INITIALIZING,
        STATUS_LOADING_RESOURCES: STATUS_LOADING_RESOURCES,
        STATUS_LOADING_APPLICATION: STATUS_LOADING_APPLICATION,
        STATUS_LOADING_FALLBACK: STATUS_LOADING_FALLBACK,
        STATUS_ERROR: STATUS_ERROR,
        STATUS_READY: STATUS_READY,
        ALLOWED_STATUS_MESSAGES: [
            STATUS_INITIALIZING,
            STATUS_LOADING_RESOURCES,
            STATUS_LOADING_APPLICATION,
            STATUS_LOADING_FALLBACK,
            STATUS_ERROR,
            STATUS_READY
        ],
        normalizeStatusMessage: normalizeStatusMessage,
        detectWasmSupport: detectWasmSupport,
        ensureRootContainer: ensureRootContainer,
        preloadAllResources: preloadAllResources,
        buildHashedResourceUrl: buildHashedResourceUrl,
        registerPreloadedResource: registerPreloadedResourceEntry,
        getPreloadedResource: getPreloadedResource,
        updateProgress: updateProgress,
        setStatus: setStatus,
        setProgress: setProgress,
        setError: setError,
        setApplicationStatus: setApplicationStatus,
        finish: fadeOutSplash,
        showError: showError,
        start: startLoader,
        getRuntimeTarget: function () {
            return state.runtimeTarget;
        }
    };

    if (global.document) {
        if (global.document.readyState === "loading") {
            global.document.addEventListener("DOMContentLoaded", function () {
                startLoader();
            });
        } else {
            startLoader();
        }
    }
})(typeof window !== "undefined" ? window : globalThis);

""".trimIndent()

        const val WEB_TEST_HARNESS_JS_SOURCE: String = """(function (global) {
    "use strict";
    if (global.__GENERICUI_WEB_TEST_HARNESS_INSTALLED__) {
        return;
    }
    global.__GENERICUI_WEB_TEST_HARNESS_INSTALLED__ = true;

    var startTime = Date.now();
    var capturedErrors = [];

    if (typeof global.addEventListener === "function") {
        global.addEventListener("error", function (ev) {
            var msg = (ev && ev.message) ? String(ev.message) : "Unhandled window error";
            var stack = (ev && ev.error && ev.error.stack) ? String(ev.error.stack) : msg;
            capturedErrors.push({ name: "window.onerror", message: msg, stack: stack });
        });
        global.addEventListener("unhandledrejection", function (ev) {
            var reason = ev ? ev.reason : null;
            var msg = (reason && reason.message) ? String(reason.message) : String(reason || "Unhandled Promise rejection");
            var stack = (reason && reason.stack) ? String(reason.stack) : msg;
            capturedErrors.push({ name: "unhandledrejection", message: msg, stack: stack });
        });
    }

    function finalizeReportIfPending() {
        if (global.__GENERICUI_TEST_REPORT_JSON__) {
            return;
        }
        var results = Array.isArray(global.__GENERICUI_TEST_RESULTS__) ? global.__GENERICUI_TEST_RESULTS__ : [];
        var passed = 0;
        var failed = 0;
        var failures = [];
        for (var i = 0; i < results.length; i++) {
            var r = results[i];
            if (r && r.status === "FAILED") {
                failed++;
                failures.push({
                    suite: r.suite || "WebTestSuite",
                    name: r.name || ("test_" + i),
                    message: r.message || "Test failed",
                    stack: r.stack || ""
                });
            } else {
                passed++;
            }
        }
        for (var e = 0; e < capturedErrors.length; e++) {
            failed++;
            failures.push({
                suite: "WebTestHarness",
                name: capturedErrors[e].name,
                message: capturedErrors[e].message,
                stack: capturedErrors[e].stack
            });
        }
        var report = {
            status: failed > 0 ? "FAILED" : "PASSED",
            total: passed + failed,
            passed: passed,
            failed: failed,
            durationMs: Date.now() - startTime,
            failures: failures
        };
        global.__GENERICUI_TEST_REPORT_JSON__ = JSON.stringify(report);
    }

    global.__GENERICUI_FINALIZE_WEB_TEST_REPORT__ = finalizeReportIfPending;
    if (typeof global.setTimeout === "function") {
        global.setTimeout(finalizeReportIfPending, 50);
    } else {
        finalizeReportIfPending();
    }
})(typeof window !== "undefined" ? window : globalThis);
"""

        const val DEFAULT_LOADING_SVG_SOURCE: String = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 160 90" width="160" height="90">
  <defs>
    <linearGradient id="guiLoadingBg" x1="0%" y1="0%" x2="100%" y2="100%">
      <stop offset="0%" stop-color="#1E2530"/>
      <stop offset="50%" stop-color="#283242"/>
      <stop offset="100%" stop-color="#1A2029"/>
    </linearGradient>
    <linearGradient id="guiLoadingRing" x1="0%" y1="0%" x2="100%" y2="0%">
      <stop offset="0%" stop-color="#4FA3FF" stop-opacity="0.95"/>
      <stop offset="100%" stop-color="#4FA3FF" stop-opacity="0.15"/>
    </linearGradient>
  </defs>
  <rect width="160" height="90" rx="8" ry="8" fill="url(#guiLoadingBg)"/>
  <circle cx="80" cy="45" r="14" fill="none" stroke="#364357" stroke-width="3"/>
  <path d="M 80 31 A 14 14 0 0 1 94 45" fill="none" stroke="url(#guiLoadingRing)" stroke-width="3" stroke-linecap="round">
    <animateTransform attributeName="transform" type="rotate" from="0 80 45" to="360 80 45" dur="0.9s" repeatCount="indefinite"/>
  </path>
</svg>
"""
    }
}
