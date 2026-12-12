package com.nexustools.genericui.plugin

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Cacheable Gradle task (`compileGenericUiSass`) that compiles `.scss`, `.sass`, and `.css`
 * stylesheets into normalized `.css` bundles AND precompiled `.kt` (`PrecompiledStyleSheet`)
 * source files so applications have zero runtime SASS/CSS parsing overhead.
 *
 * When building a consumer application, also extracts raw `theme.scss` templates from prebuilt
 * upstream `.jar` / `.klib` dependencies and module manifests (`:common` -> enabled extensions ->
 * optional consumer `theme.scss`), evaluates them with the consumer's `genericui { theme { ... } }`
 * light/dark palette variables and Sass color/math functions, and emits `GenericUiGeneratedThemeStyleSheet`
 * (`:system`) and `genericui-theme.css` (`:web`) exclusively into the consumer application.
 */
@CacheableTask
abstract class GenericUiSassCompileTask : DefaultTask() {

    private data class ParsedRule(
        val selector: String,
        val declarations: Map<String, String>,
        val specificity: Int,
        val mediaMinWidthPx: Int? = null,
        val mediaMaxWidthPx: Int? = null,
        val backendMask: Int = GenericUiBackendStyleMask.ALL
    )

    private data class SassColor(
        val r: Int,
        val g: Int,
        val b: Int,
        val a: Double = 1.0
    )

    private data class SassMixin(
        val params: List<Pair<String, String?>>,
        val body: String
    )

    @get:InputDirectory
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceDirectory: DirectoryProperty

    @get:Input
    abstract val compileSass: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val generateWebCss: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val webCssBundleFileName: Property<String>

    @get:Input
    @get:Optional
    abstract val precompileToKotlin: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val kotlinPackageName: Property<String>

    @get:Input
    abstract val minify: Property<Boolean>

    @get:Input
    abstract val includeBootstrapVariables: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val consumerApplicationMode: Property<Boolean>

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
    abstract val upstreamResourceManifestPaths: ListProperty<String>

    @get:InputFiles
    @get:Optional
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val upstreamResourceClasspath: ConfigurableFileCollection

    @get:Input
    @get:Optional
    abstract val spiThemeScssChunks: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val themeCssFileName: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @get:OutputDirectory
    @get:Optional
    abstract val webCssOutputDirectory: DirectoryProperty

    @get:OutputDirectory
    @get:Optional
    abstract val kotlinOutputDirectory: DirectoryProperty

    init {
        consumerApplicationMode.convention(true)
        lightThemeColors.convention(emptyMap())
        darkThemeColors.convention(emptyMap())
        upstreamResourceManifestPaths.convention(emptyList())
        spiThemeScssChunks.convention(emptyList())
        themeCssFileName.convention("genericui-theme.css")
    }

    @TaskAction
    fun compileStyles() {
        val outDir = outputDirectory.get().asFile
        if (!outDir.exists()) {
            outDir.mkdirs()
        }

        val shouldEmitWebCss = generateWebCss.getOrElse(true)
        val webCssOutDir = webCssOutputDirectory.orNull?.asFile ?: File(outDir.parentFile, "web-css")
        if (shouldEmitWebCss && !webCssOutDir.exists()) {
            webCssOutDir.mkdirs()
        }

        val ktOutDir = kotlinOutputDirectory.orNull?.asFile ?: File(outDir.parentFile, "kotlin")
        val shouldEmitKt = precompileToKotlin.getOrElse(true)
        val pkgName = kotlinPackageName.getOrElse("com.nexustools.genericui.generated.styles").trim()
        val pkgDir = if (pkgName.isNotEmpty()) {
            File(ktOutDir, pkgName.replace('.', '/'))
        } else {
            ktOutDir
        }
        if (shouldEmitKt && !pkgDir.exists()) {
            pkgDir.mkdirs()
        }

        val resolvedPrimary = themeColor.orNull?.trim()?.takeIf { it.isNotEmpty() }
            ?: GenericUiThemeConfig.DEFAULT_PRIMARY_COLOR
        val resolvedLightColors = GenericUiThemeConfig.defaultLightColors(resolvedPrimary).toMutableMap().apply {
            putAll(lightThemeColors.getOrElse(emptyMap()).filterValues { it.isNotBlank() })
        }
        val resolvedDarkColors = GenericUiThemeConfig.defaultDarkColors(resolvedPrimary).toMutableMap().apply {
            putAll(darkThemeColors.getOrElse(emptyMap()).filterValues { it.isNotBlank() })
        }
        val resolvedMode = themeMode.orNull?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotEmpty() } ?: "auto"
        val defaultActivePalette = if (resolvedMode == "dark") resolvedDarkColors else resolvedLightColors
        val defaultSassVars = buildThemeScssVariables(
            activePalette = defaultActivePalette,
            lightPalette = resolvedLightColors,
            darkPalette = resolvedDarkColors,
            modeName = resolvedMode
        )

        val compiledFiles = mutableListOf<String>()
        val webCssFiles = mutableListOf<String>()
        val combinedWebCssChunks = mutableListOf<String>()
        val generatedKotlinFiles = mutableListOf<String>()
        val consumerThemeChunks = mutableListOf<String>()
        val bootstrapHeader = if (includeBootstrapVariables.getOrElse(true)) {
            buildBootstrapVariablesBlock()
        } else {
            ""
        }

        val srcDir = sourceDirectory.orNull?.asFile
        val consumerAppMode = consumerApplicationMode.getOrElse(true)
        var combinedResourceIndex = LocalResourceIndex()

        if (compileSass.getOrElse(true) && srcDir != null && srcDir.exists()) {
            val resourceIndex = discoverLocalResources(srcDir)
            combinedResourceIndex = resourceIndex
            srcDir.walkTopDown()
                .filter { it.isFile && !it.name.startsWith("_") }
                .filter { it.extension.lowercase() in setOf("scss", "sass", "css") }
                .sortedBy { it.relativeTo(srcDir).invariantSeparatorsPath }
                .forEach { file ->
                    val rawContent = resolveSassImports(file, mutableSetOf(file.canonicalPath))
                    if (file.nameWithoutExtension.equals("theme", ignoreCase = true)) {
                        if (consumerAppMode && rawContent.isNotBlank()) {
                            val relDisplay = file.relativeTo(srcDir).invariantSeparatorsPath
                            consumerThemeChunks.add("/* Consumer Theme: $relDisplay */\n$rawContent")
                        }
                        return@forEach
                    }

                    val relativePath = file.relativeTo(srcDir).path
                    val targetRelativePath = relativePath.replace(Regex("\\.(scss|sass)$", RegexOption.IGNORE_CASE), ".css")
                    val normalizedRelPath = targetRelativePath.replace('\\', '/')
                    val targetFile = File(outDir, targetRelativePath)
                    targetFile.parentFile?.mkdirs()

                    val nativeResolvedContent = resolveResourceTokens(
                        source = rawContent,
                        forWeb = false,
                        resources = resourceIndex
                    )
                    val processedCss = transformSassToCss(
                        source = nativeResolvedContent,
                        minifyOutput = minify.getOrElse(false),
                        initialVariables = defaultSassVars,
                        targetBackendMask = GenericUiBackendStyleMask.SYSTEM
                    )
                    targetFile.writeText(processedCss)
                    compiledFiles.add(normalizedRelPath)

                    if (shouldEmitWebCss) {
                        val webResolvedContent = resolveResourceTokens(
                            source = rawContent,
                            forWeb = true,
                            resources = resourceIndex
                        )
                        val webProcessedCss = transformSassToCss(
                            source = webResolvedContent,
                            minifyOutput = minify.getOrElse(false),
                            initialVariables = defaultSassVars,
                            targetBackendMask = GenericUiBackendStyleMask.WEB
                        )
                        val webTargetFile = File(webCssOutDir, targetRelativePath)
                        webTargetFile.parentFile?.mkdirs()
                        webTargetFile.writeText(webProcessedCss)
                        if (normalizedRelPath !in webCssFiles) {
                            webCssFiles.add(normalizedRelPath)
                        }

                        // Also emit at the root of webCssOutDir (e.g., "styles/app.scss" -> "app.css" as well as "styles/app.css")
                        // so both `<link href="app.css">` and `<link href="styles/app.css">` work seamlessly on the Web target.
                        val rootFileName = "${file.nameWithoutExtension}.css"
                        if (normalizedRelPath != rootFileName) {
                            val rootWebCssFile = File(webCssOutDir, rootFileName)
                            if (!rootWebCssFile.exists()) {
                                rootWebCssFile.writeText(webProcessedCss)
                                if (rootFileName !in webCssFiles) {
                                    webCssFiles.add(rootFileName)
                                }
                            }
                        }
                        combinedWebCssChunks.add("/* Source: $normalizedRelPath */\n$webProcessedCss")
                    }

                    if (shouldEmitKt) {
                        val baseName = file.nameWithoutExtension
                        val objectName = toPascalIdentifier(baseName) + "PrecompiledStyleSheet"
                        val ktFile = File(pkgDir, "$objectName.kt")
                        val ktSource = generatePrecompiledKotlinSource(
                            cssText = processedCss,
                            packageName = pkgName,
                            objectName = objectName,
                            stylesheetName = baseName,
                            cssResourcePath = normalizedRelPath
                        )
                        ktFile.writeText(ktSource)
                        generatedKotlinFiles.add(ktFile.relativeTo(ktOutDir).path.replace('\\', '/'))
                    }
                }
        }

        val themeKtFile = File(pkgDir, GENERATED_THEME_STYLESHEET_OBJECT_NAME + ".kt")
        val themeWebFileName = themeCssFileName.getOrElse("genericui-theme.css").trim().ifEmpty { "genericui-theme.css" }
        val upstreamSources = upstreamResourceManifestPaths.getOrElse(emptyList())
            .map(::File) + upstreamResourceClasspath.files
        val upstreamTemplates = if (consumerAppMode) {
            GenericUiModuleResourceManifestParser.readThemeTemplatesFromSources(upstreamSources)
        } else {
            emptyList()
        }
        val spiTemplates = if (consumerAppMode) {
            spiThemeScssChunks.getOrElse(emptyList()).map { it.trim() }.filter { it.isNotEmpty() }
        } else {
            emptyList()
        }
        val allThemeChunks = buildList {
            for (tpl in upstreamTemplates) {
                add("/* Upstream Theme Template: ${tpl.scopeId} */\n${tpl.rawScss}")
            }
            for ((idx, chunk) in spiTemplates.withIndex()) {
                add("/* Extension SPI Theme #$idx */\n$chunk")
            }
            addAll(consumerThemeChunks)
        }

        if (consumerAppMode && compileSass.getOrElse(true) && allThemeChunks.isNotEmpty()) {
            val combinedRawThemeScss = allThemeChunks.joinToString("\n\n")
            val nativeThemeSource = resolveResourceTokens(
                source = combinedRawThemeScss,
                forWeb = false,
                resources = combinedResourceIndex
            )
            val compiledNativeThemeCss = compileThemedScssForLightAndDarkStatic(
                source = nativeThemeSource,
                lightPalette = resolvedLightColors,
                darkPalette = resolvedDarkColors,
                themeMode = resolvedMode,
                minifyOutput = minify.getOrElse(false),
                targetBackendMask = GenericUiBackendStyleMask.SYSTEM
            )
            val themeOutFile = File(outDir, themeWebFileName)
            themeOutFile.parentFile?.mkdirs()
            themeOutFile.writeText(compiledNativeThemeCss)
            if (themeWebFileName !in compiledFiles) {
                compiledFiles.add(themeWebFileName)
            }

            if (shouldEmitWebCss) {
                val webThemeSource = resolveResourceTokens(
                    source = combinedRawThemeScss,
                    forWeb = true,
                    resources = combinedResourceIndex
                )
                val compiledWebThemeCss = compileThemedScssForLightAndDarkStatic(
                    source = webThemeSource,
                    lightPalette = resolvedLightColors,
                    darkPalette = resolvedDarkColors,
                    themeMode = resolvedMode,
                    minifyOutput = minify.getOrElse(false),
                    targetBackendMask = GenericUiBackendStyleMask.WEB
                )
                val webThemeFile = File(webCssOutDir, themeWebFileName)
                webThemeFile.parentFile?.mkdirs()
                webThemeFile.writeText(compiledWebThemeCss)
                if (themeWebFileName !in webCssFiles) {
                    webCssFiles.add(themeWebFileName)
                }
            }

            if (shouldEmitKt) {
                val ktSource = generatePrecompiledKotlinSource(
                    cssText = compiledNativeThemeCss,
                    packageName = pkgName,
                    objectName = GENERATED_THEME_STYLESHEET_OBJECT_NAME,
                    stylesheetName = "genericui-theme",
                    cssResourcePath = "gui/$themeWebFileName",
                    isThemeStyleSheet = true
                )
                themeKtFile.writeText(ktSource)
                generatedKotlinFiles.add(themeKtFile.relativeTo(ktOutDir).path.replace('\\', '/'))
            }
        } else if (themeKtFile.exists()) {
            themeKtFile.delete()
        }

        if (compiledFiles.isEmpty() && bootstrapHeader.isNotEmpty()) {
            val defaultThemeFile = File(outDir, "genericui-bootstrap-defaults.css")
            val css = transformSassToCss(
                bootstrapHeader,
                minify.getOrElse(false),
                defaultSassVars,
                targetBackendMask = GenericUiBackendStyleMask.SYSTEM
            )
            defaultThemeFile.writeText(css)
            compiledFiles.add("genericui-bootstrap-defaults.css")

            if (shouldEmitWebCss) {
                val webCss = transformSassToCss(
                    bootstrapHeader,
                    minify.getOrElse(false),
                    defaultSassVars,
                    targetBackendMask = GenericUiBackendStyleMask.WEB
                )
                val webDefaultThemeFile = File(webCssOutDir, "genericui-bootstrap-defaults.css")
                webDefaultThemeFile.parentFile?.mkdirs()
                webDefaultThemeFile.writeText(webCss)
                webCssFiles.add("genericui-bootstrap-defaults.css")
                combinedWebCssChunks.add(webCss)
            }

            if (shouldEmitKt) {
                val objectName = "GenericUiBootstrapDefaultsPrecompiledStyleSheet"
                val ktFile = File(pkgDir, "$objectName.kt")
                val ktSource = generatePrecompiledKotlinSource(
                    cssText = css,
                    packageName = pkgName,
                    objectName = objectName,
                    stylesheetName = "genericui-bootstrap-defaults",
                    cssResourcePath = "genericui-bootstrap-defaults.css"
                )
                ktFile.writeText(ktSource)
                generatedKotlinFiles.add(ktFile.relativeTo(ktOutDir).path.replace('\\', '/'))
            }
        }

        val bundleFileName = webCssBundleFileName.getOrElse("").trim()
        if (shouldEmitWebCss && bundleFileName.isNotEmpty() && combinedWebCssChunks.isNotEmpty()) {
            val bundleFile = File(webCssOutDir, bundleFileName)
            bundleFile.parentFile?.mkdirs()
            bundleFile.writeText(combinedWebCssChunks.joinToString("\n"))
            if (bundleFileName !in webCssFiles) {
                webCssFiles.add(bundleFileName)
            }
        }

        val filesJson = compiledFiles.joinToString(", ") { "\"$it\"" }
        val webFilesJson = webCssFiles.joinToString(", ") { "\"$it\"" }
        val ktFilesJson = generatedKotlinFiles.joinToString(", ") { "\"$it\"" }
        File(outDir, "styles-manifest.json").writeText(
            """
            |{
            |  "compileSass": ${compileSass.getOrElse(true)},
            |  "generateWebCss": $shouldEmitWebCss,
            |  "precompileToKotlin": $shouldEmitKt,
            |  "kotlinPackageName": "$pkgName",
            |  "minified": ${minify.getOrElse(false)},
            |  "includeBootstrapVariables": ${includeBootstrapVariables.getOrElse(true)},
            |  "bundles": [$filesJson],
            |  "webCssFiles": [$webFilesJson],
            |  "kotlinSources": [$ktFilesJson]
            |}
            """.trimMargin() + "\n"
        )
    }

    private fun resolveSassImports(file: File, visited: MutableSet<String>): String =
        Companion.resolveSassImportsStatic(file, visited)

    internal fun transformSassToCss(
        source: String,
        minifyOutput: Boolean,
        initialVariables: Map<String, String> = emptyMap(),
        targetBackendMask: Int? = null
    ): String = Companion.transformSassSourceToCssStatic(source, minifyOutput, initialVariables, targetBackendMask)

    internal fun compileRulesToCss(cssOrSelectors: String): String =
        Companion.compileRulesToCssStatic(cssOrSelectors)

    internal data class LocalResourceIndex(
        val colors: Map<String, String> = emptyMap(),
        val dimens: Map<String, String> = emptyMap(),
        val strings: Map<String, String> = emptyMap(),
        val drawables: Map<String, String> = emptyMap(),
        val fonts: Map<String, String> = emptyMap()
    )

    internal fun discoverLocalResources(stylesDir: File): LocalResourceIndex {
        val candidateRoots = buildList {
            add(stylesDir)
            stylesDir.parentFile?.let { add(it) }
            stylesDir.parentFile?.parentFile?.let { parent2 ->
                File(parent2, "resources").takeIf { it.isDirectory }?.let { add(it) }
            }
        }.distinctBy { it.canonicalPath }

        val colors = linkedMapOf<String, String>()
        val dimens = linkedMapOf<String, String>()
        val strings = linkedMapOf<String, String>()
        val drawables = linkedMapOf<String, String>()
        val fonts = linkedMapOf<String, String>()

        val xmlTagRegex = Regex("<(string|color|dimen)\\s+name\\s*=\\s*\"([^\"]+)\"[^>]*>([\\s\\S]*?)</\\1>")

        for (root in candidateRoots) {
            if (!root.exists() || !root.isDirectory) continue
            root.walkTopDown().filter { it.isFile }.forEach { file ->
                val parentName = file.parentFile?.name?.lowercase() ?: ""
                val ext = file.extension.lowercase()
                val ident = sanitizeResId(file.nameWithoutExtension)
                when {
                    parentName.startsWith("values") && ext == "xml" -> {
                        for (match in xmlTagRegex.findAll(file.readText())) {
                            val tag = match.groupValues[1]
                            val name = sanitizeResId(match.groupValues[2])
                            val rawVal = match.groupValues[3].trim()
                            if (name.isNotEmpty() && rawVal.isNotEmpty()) {
                                when (tag) {
                                    "color" -> colors.putIfAbsent(name, rawVal)
                                    "dimen" -> dimens.putIfAbsent(name, rawVal)
                                    "string" -> strings.putIfAbsent(name, rawVal)
                                }
                            }
                        }
                    }
                    (parentName.startsWith("drawable") || parentName in setOf("icons", "images", "cursors", "cursor")) &&
                        ext in setOf("svg", "png", "cur", "ico", "webp", "jpg", "jpeg") -> {
                        if (ident.isNotEmpty()) {
                            val relInRoot = file.relativeTo(root).invariantSeparatorsPath.trimStart('/')
                            val canonicalPath = if (relInRoot.startsWith("gui/") || relInRoot.startsWith("app/")) {
                                relInRoot
                            } else {
                                "app/$relInRoot"
                            }
                            drawables.putIfAbsent(ident, canonicalPath)
                        }
                    }
                    (parentName == "font" || parentName == "fonts") && ext in setOf("ttf", "otf", "woff", "woff2") -> {
                        if (ident.isNotEmpty()) {
                            fonts.putIfAbsent(ident, file.nameWithoutExtension)
                        }
                    }
                }
            }
        }
        return LocalResourceIndex(colors, dimens, strings, drawables, fonts)
    }

    internal fun resolveResourceTokens(
        source: String,
        forWeb: Boolean = false,
        resources: LocalResourceIndex = LocalResourceIndex()
    ): String {
        var resolved = source

        // 1. Resolve url("@drawable/<name>") / url("res://drawable/<name>") / url(@drawable/<name>)
        val urlDrawableRegex = Regex("""url\(\s*(['"]?)(?:@drawable/|res://drawable/)([a-zA-Z0-9_.-]+)\1\s*\)""")
        resolved = urlDrawableRegex.replace(resolved) { m ->
            val rawName = m.groupValues[2]
            val id = sanitizeResId(rawName.substringBeforeLast('.', rawName))
            if (forWeb) {
                val resolvedPath = resources.drawables[id] ?: ("app/drawable/" + if ('.' in rawName) rawName else "$id.svg")
                "url(\"$resolvedPath\")"
            } else {
                "url(\"res://drawable/$id\")"
            }
        }

        // 2. Resolve bare @drawable/<name>
        val bareDrawableRegex = Regex("""@drawable/([a-zA-Z0-9_-]+)""")
        resolved = bareDrawableRegex.replace(resolved) { m ->
            val id = sanitizeResId(m.groupValues[1])
            if (forWeb) {
                val resolvedPath = resources.drawables[id] ?: "app/drawable/$id.svg"
                "url(\"$resolvedPath\")"
            } else {
                "res://drawable/$id"
            }
        }

        // 3. Resolve @color/<name> and res://color/<name>
        val colorTokenRegex = Regex("""(?:@color/|res://color/)([a-zA-Z0-9_-]+)""")
        resolved = colorTokenRegex.replace(resolved) { m ->
            val id = sanitizeResId(m.groupValues[1])
            val resolvedColor = resources.colors[id]
            when {
                resolvedColor != null -> resolvedColor
                forWeb -> "var(--rc-color-${id.replace('_', '-')})"
                else -> "res://color/$id"
            }
        }

        // 4. Resolve @dimen/<name> and res://dimen/<name>
        val dimenTokenRegex = Regex("""(?:@dimen/|res://dimen/)([a-zA-Z0-9_-]+)""")
        resolved = dimenTokenRegex.replace(resolved) { m ->
            val id = sanitizeResId(m.groupValues[1])
            val resolvedDimen = resources.dimens[id]?.let { normalizeCssDimen(it, forWeb = forWeb) }
            when {
                resolvedDimen != null -> resolvedDimen
                forWeb -> "var(--rc-dimen-${id.replace('_', '-')})"
                else -> "res://dimen/$id"
            }
        }

        // 5. Resolve @font/<name> and res://font/<name>
        val fontTokenRegex = Regex("""(?:@font/|res://font/)([a-zA-Z0-9_-]+)""")
        resolved = fontTokenRegex.replace(resolved) { m ->
            val id = sanitizeResId(m.groupValues[1])
            resources.fonts[id] ?: id
        }

        // 6. Resolve @string/<name> and res://string/<name>
        val stringTokenRegex = Regex("""(?:@string/|res://string/)([a-zA-Z0-9_-]+)""")
        resolved = stringTokenRegex.replace(resolved) { m ->
            val id = sanitizeResId(m.groupValues[1])
            val strVal = resources.strings[id] ?: id
            "\"${strVal.replace("\"", "\\\"")}\""
        }

        return resolved
    }

    private fun normalizeCssDimen(raw: String, forWeb: Boolean = true): String {
        val trimmed = raw.trim()
        return if (!forWeb) {
            when {
                trimmed.endsWith("dip", ignoreCase = true) -> trimmed.dropLast(3).trim() + "dp"
                else -> trimmed
            }
        } else {
            when {
                trimmed.endsWith("dp", ignoreCase = true) -> trimmed.dropLast(2).trim() + "px"
                trimmed.endsWith("dip", ignoreCase = true) -> trimmed.dropLast(3).trim() + "px"
                trimmed.endsWith("sp", ignoreCase = true) -> {
                    val numStr = trimmed.dropLast(2).trim()
                    val num = numStr.toDoubleOrNull()
                    if (num != null) Companion.formatWebSpAsCalcRem(num) else "${numStr}px"
                }
                else -> trimmed
            }
        }
    }

    private fun sanitizeResId(raw: String): String =
        raw.trim().replace('-', '_').replace('.', '_').lowercase()

    internal fun generatePrecompiledKotlinSource(
        cssText: String,
        packageName: String,
        objectName: String,
        stylesheetName: String,
        cssResourcePath: String = "$stylesheetName.css",
        isThemeStyleSheet: Boolean = false
    ): String {
        val normalizedCss = resolveResourceTokens(cssText, forWeb = false)
        val (rawRules, keyframes) = parseCssRulesAndKeyframes(normalizedCss)
        val sortedRules = rawRules
            .filter { (it.backendMask and GenericUiBackendStyleMask.SYSTEM) != 0 }
            .sortedBy { it.specificity }

        return buildString {
            if (packageName.isNotBlank()) {
                appendLine("package $packageName")
                appendLine()
            }
            appendLine("import com.nexustools.genericui.component.shell.IApplication")
            appendLine("import com.nexustools.genericui.enums.bootstrap.*")
            appendLine("import com.nexustools.genericui.enums.css.*")
            appendLine("import com.nexustools.genericui.enums.ui.ObjectFit")
            appendLine("import com.nexustools.genericui.style.color.RgbaColor")
            appendLine("import com.nexustools.genericui.style.css.*")
            appendLine("import com.nexustools.genericui.style.gradient.Gradient.GradientStop")
            appendLine("import com.nexustools.genericui.style.gradient.Gradient.LinearGradient")
            appendLine("import com.nexustools.genericui.style.gradient.Gradient.RadialGradient")
            appendLine("import com.nexustools.genericui.style.gradient.Gradient.RadialGradientShape")
            if (isThemeStyleSheet) {
                appendLine("import com.nexustools.genericui.style.theme.ThemeStyleSheetRegistry")
            }
            appendLine("import com.nexustools.genericui.style.transition.CssTimingFunction")
            appendLine("import com.nexustools.genericui.style.transition.CssTransitionSpec")
            appendLine("import com.nexustools.genericui.system.style.*")
            appendLine()
            appendLine("/**")
            appendLine(" * Auto-generated precompiled GenericUI Blink stylesheet for `$stylesheetName`.")
            appendLine(" * Pre-parsed at build time by `compileGenericUiSass` with zero runtime CSS parsing.")
            appendLine(" */")
            appendLine("object $objectName : BlinkStyleSheet() {")
            appendLine("    override val name: String = ${escapeKotlinString(stylesheetName)}")
            appendLine()
            appendLine("    override val cssResourcePath: String = ${escapeKotlinString(cssResourcePath)}")
            appendLine()
            appendLine("    override val rawCss: String = \"\"")
            appendLine()
            if (sortedRules.isEmpty()) {
                appendLine("    override val compiledRules: List<CompiledStyleRule> = emptyList()")
            } else {
                val ruleChunks = sortedRules.withIndex().toList().chunked(20)
                appendLine("    override val compiledRules: List<CompiledStyleRule> = buildCompiledRules()")
                appendLine()
                appendLine("    private fun buildCompiledRules(): List<CompiledStyleRule> {")
                appendLine("        val result = ArrayList<CompiledStyleRule>(${sortedRules.size})")
                for (chunkIdx in ruleChunks.indices) {
                    appendLine("        result.addAll(buildCompiledRulesChunk$chunkIdx())")
                }
                appendLine("        return result")
                appendLine("    }")
                for ((chunkIdx, chunk) in ruleChunks.withIndex()) {
                    appendLine()
                    appendLine("    private fun buildCompiledRulesChunk$chunkIdx(): List<CompiledStyleRule> = listOf(")
                    for ((localIdx, indexedRule) in chunk.withIndex()) {
                        val ruleIdx = indexedRule.index
                        val rule = indexedRule.value
                        val comma = if (localIdx < chunk.lastIndex) "," else ""
                        val parsedSegments = parseSelectorSegmentsAtBuildTime(rule.selector)
                        val subjectPseudo = parsedSegments.lastOrNull()?.pseudoClasses
                            ?.firstOrNull { !it.startsWith("not(", ignoreCase = true) }
                        appendLine("        CompiledStyleRule(")
                        appendLine("            selector = ${escapeKotlinString(rule.selector)},")
                        if (parsedSegments.isEmpty()) {
                            appendLine("            segments = emptyList(),")
                        } else {
                            appendLine("            segments = listOf(")
                            for ((segIdx, seg) in parsedSegments.withIndex()) {
                                val segComma = if (segIdx < parsedSegments.lastIndex) "," else ""
                                val tagExpr = seg.tagName?.let { escapeKotlinString(it) } ?: "null"
                                val idExpr = seg.id?.let { escapeKotlinString(it) } ?: "null"
                                val classesExpr = if (seg.classes.isEmpty()) {
                                    "emptySet()"
                                } else {
                                    "setOf(${seg.classes.joinToString(", ") { escapeKotlinString(it) }})"
                                }
                                val pseudosExpr = if (seg.pseudoClasses.isEmpty()) {
                                    "emptySet()"
                                } else {
                                    "setOf(${seg.pseudoClasses.joinToString(", ") { escapeKotlinString(it) }})"
                                }
                                val combExpr = seg.combinatorToLeft?.let { "CssCombinator.$it" } ?: "null"
                                val nextCombExpr = parsedSegments.getOrNull(segIdx + 1)?.combinatorToLeft
                                    ?.let { "CssCombinator.$it" } ?: "null"
                                val exclClassesArg = if (seg.excludedClasses.isEmpty()) {
                                    ""
                                } else {
                                    ", excludedClasses = setOf(${seg.excludedClasses.joinToString(", ") { escapeKotlinString(it) }})"
                                }
                                val exclPseudosArg = if (seg.excludedPseudoClasses.isEmpty()) {
                                    ""
                                } else {
                                    ", excludedPseudoClasses = setOf(${seg.excludedPseudoClasses.joinToString(", ") { escapeKotlinString(it) }})"
                                }
                                val exclTagsArg = if (seg.excludedTags.isEmpty()) {
                                    ""
                                } else {
                                    ", excludedTags = setOf(${seg.excludedTags.joinToString(", ") { escapeKotlinString(it) }})"
                                }
                                val exclIdsArg = if (seg.excludedIds.isEmpty()) {
                                    ""
                                } else {
                                    ", excludedIds = setOf(${seg.excludedIds.joinToString(", ") { escapeKotlinString(it) }})"
                                }
                                appendLine(
                                    "                CompiledSelectorSegment(tagName = $tagExpr, id = $idExpr, classes = $classesExpr, " +
                                        "pseudoClasses = $pseudosExpr, combinatorToLeft = $combExpr, combinatorToNext = $nextCombExpr" +
                                        "$exclClassesArg$exclPseudosArg$exclTagsArg$exclIdsArg)$segComma"
                                )
                            }
                            appendLine("            ),")
                        }
                        appendLine("            style = ComponentStyle().apply {")
                        for ((prop, rawVal) in rule.declarations) {
                            val isImp = rawVal.contains("!important", ignoreCase = true)
                            val cleanVal = rawVal.replace(Regex("!\\s*important", RegexOption.IGNORE_CASE), "").trim()
                            for (stmt in emitTypedComponentStyleStatements(prop, cleanVal, isImp)) {
                                appendLine("                $stmt")
                            }
                        }
                        appendLine("            },")
                        val declPairs = rule.declarations.entries.joinToString(", ") { (k, v) ->
                            val cleanedDeclVal = v.replace(Regex("!\\s*important", RegexOption.IGNORE_CASE), "").trim()
                            "${escapeKotlinString(k)} to ${escapeKotlinString(cleanedDeclVal)}"
                        }
                        val declsExpr = if (declPairs.isEmpty()) "emptyMap()" else "mapOf($declPairs)"
                        appendLine("            declarations = $declsExpr,")
                        appendLine("            specificity = ${rule.specificity},")
                        appendLine("            sourceOrder = $ruleIdx,")
                        appendLine("            mediaMinWidthPx = ${rule.mediaMinWidthPx ?: "null"},")
                        appendLine("            mediaMaxWidthPx = ${rule.mediaMaxWidthPx ?: "null"},")
                        if (rule.backendMask != GenericUiBackendStyleMask.ALL) {
                            appendLine("            backendMask = ${GenericUiBackendStyleMask.formatKotlinExpr(rule.backendMask)},")
                        }
                        appendLine("            pseudoClass = ${subjectPseudo?.let { escapeKotlinString(it) } ?: "null"}")
                        appendLine("        )$comma")
                    }
                    appendLine("    )")
                }
            }
            appendLine()
            if (keyframes.isEmpty()) {
                appendLine("    override val keyframes: Map<String, Map<String, Map<String, String>>> = emptyMap()")
            } else {
                val kfChunks = keyframes.entries.toList().chunked(16)
                appendLine("    override val keyframes: Map<String, Map<String, Map<String, String>>> = buildKeyframes()")
                appendLine()
                appendLine("    private fun buildKeyframes(): Map<String, Map<String, Map<String, String>>> {")
                appendLine("        val result = linkedMapOf<String, Map<String, Map<String, String>>>()")
                for (chunkIdx in kfChunks.indices) {
                    appendLine("        result.putAll(buildKeyframesChunk$chunkIdx())")
                }
                appendLine("        return result")
                appendLine("    }")
                for ((chunkIdx, kfEntries) in kfChunks.withIndex()) {
                    appendLine()
                    appendLine("    private fun buildKeyframesChunk$chunkIdx(): Map<String, Map<String, Map<String, String>>> = mapOf(")
                    for ((kfIdx, kfEntry) in kfEntries.withIndex()) {
                        val kfComma = if (kfIdx < kfEntries.lastIndex) "," else ""
                        appendLine("        ${escapeKotlinString(kfEntry.key)} to mapOf(")
                        val stepEntries = kfEntry.value.entries.toList()
                        for ((stepIdx, stepEntry) in stepEntries.withIndex()) {
                            val stepComma = if (stepIdx < stepEntries.lastIndex) "," else ""
                            val declPairs = stepEntry.value.entries.joinToString(", ") {
                                "${escapeKotlinString(it.key)} to ${escapeKotlinString(it.value)}"
                            }
                            val declMapExpr = if (declPairs.isEmpty()) "emptyMap()" else "mapOf($declPairs)"
                            appendLine("            ${escapeKotlinString(stepEntry.key)} to $declMapExpr$stepComma")
                        }
                        appendLine("        )$kfComma")
                    }
                    appendLine("    )")
                }
            }
            appendLine()
            appendLine("    override val ruleSet: BlinkRuleBucketMap = BlinkRuleBucketMap.fromCompiledStyleRules(compiledRules)")
            appendLine()
            appendLine("    private val cachedCssStyleSheet: CssStyleSheet by lazy {")
            appendLine("        CssStyleSheet(")
            appendLine("            rules = compiledRules.map { it.toCssRule() },")
            appendLine("            keyframes = keyframes,")
            appendLine("            isPrecompiled = true")
            appendLine("        )")
            appendLine("    }")
            appendLine()
            appendLine("    fun toCssStyleSheet(): CssStyleSheet = cachedCssStyleSheet")
            appendLine()
            appendLine("    fun install(app: IApplication) {")
            appendLine("        BlinkStyleEngine.registerStyleSheet(this)")
            appendLine("        StyleSheetRegistry.register(name, cssResourcePath, this)")
            if (isThemeStyleSheet) {
                appendLine("        ThemeStyleSheetRegistry.registerCompiledThemeStyleSheet(name, toCssStyleSheet())")
            }
            appendLine("        attachTo(app)")
            appendLine("    }")
            appendLine()
            appendLine("    init {")
            appendLine("        BlinkStyleEngine.registerStyleSheet(this)")
            appendLine("        StyleSheetRegistry.register(name, cssResourcePath, this)")
            if (isThemeStyleSheet) {
                appendLine("        ThemeStyleSheetRegistry.registerCompiledThemeStyleSheet(name, toCssStyleSheet())")
            }
            appendLine("    }")
            appendLine("}")
        }
    }

    private data class BuildTimeSelectorSegment(
        val tagName: String?,
        val id: String?,
        val classes: List<String>,
        val pseudoClasses: List<String>,
        val combinatorToLeft: String?,
        val excludedClasses: List<String> = emptyList(),
        val excludedPseudoClasses: List<String> = emptyList(),
        val excludedTags: List<String> = emptyList(),
        val excludedIds: List<String> = emptyList()
    )

    private fun sanitizeSelectorOrNull(rawSelector: String): String? =
        Companion.sanitizeSelectorOrNull(rawSelector)

    private fun parseSelectorSegmentsAtBuildTime(selector: String): List<BuildTimeSelectorSegment> {
        val sanitized = sanitizeSelectorOrNull(selector) ?: return emptyList()
        val rawTokens = tokenizeSelectorChain(sanitized)
        if (rawTokens.isEmpty()) return emptyList()

        val result = mutableListOf<BuildTimeSelectorSegment>()
        var pendingCombinator: String? = null
        for (tok in rawTokens) {
            when (tok) {
                ">" -> pendingCombinator = "CHILD"
                "+" -> pendingCombinator = "ADJACENT_SIBLING"
                "~" -> pendingCombinator = "GENERAL_SIBLING"
                else -> {
                    val comb = if (result.isEmpty()) null else (pendingCombinator ?: "DESCENDANT")
                    pendingCombinator = null
                    result.add(parseSingleSelectorAtom(tok, comb))
                }
            }
        }
        return result
    }

    private fun tokenizeSelectorChain(selector: String): List<String> {
        val tokens = mutableListOf<String>()
        val cur = StringBuilder()
        var parenDepth = 0
        var bracketDepth = 0
        var inSingle = false
        var inDouble = false
        var i = 0
        while (i < selector.length) {
            val ch = selector[i]
            if (inSingle) {
                cur.append(ch)
                if (ch == '\\' && i + 1 < selector.length) {
                    cur.append(selector[++i])
                } else if (ch == '\'') {
                    inSingle = false
                }
                i++
                continue
            }
            if (inDouble) {
                cur.append(ch)
                if (ch == '\\' && i + 1 < selector.length) {
                    cur.append(selector[++i])
                } else if (ch == '"') {
                    inDouble = false
                }
                i++
                continue
            }
            when (ch) {
                '\'' -> {
                    inSingle = true
                    cur.append(ch)
                }
                '"' -> {
                    inDouble = true
                    cur.append(ch)
                }
                '(' -> {
                    parenDepth++
                    cur.append(ch)
                }
                ')' -> {
                    parenDepth = (parenDepth - 1).coerceAtLeast(0)
                    cur.append(ch)
                }
                '[' -> {
                    bracketDepth++
                    cur.append(ch)
                }
                ']' -> {
                    bracketDepth = (bracketDepth - 1).coerceAtLeast(0)
                    cur.append(ch)
                }
                '>', '+', '~' -> {
                    if (parenDepth == 0 && bracketDepth == 0) {
                        if (cur.isNotEmpty()) {
                            tokens.add(cur.toString())
                            cur.clear()
                        }
                        tokens.add(ch.toString())
                    } else {
                        cur.append(ch)
                    }
                }
                else -> {
                    if (ch.isWhitespace() && parenDepth == 0 && bracketDepth == 0) {
                        if (cur.isNotEmpty()) {
                            tokens.add(cur.toString())
                            cur.clear()
                        }
                    } else {
                        cur.append(ch)
                    }
                }
            }
            i++
        }
        if (cur.isNotEmpty()) {
            tokens.add(cur.toString())
        }
        return tokens
    }

    private fun parseSingleSelectorAtom(rawToken: String, combinatorToLeft: String?): BuildTimeSelectorSegment {
        val pseudos = mutableListOf<String>()
        val excludedClasses = mutableListOf<String>()
        val excludedPseudos = mutableListOf<String>()
        val excludedTags = mutableListOf<String>()
        val excludedIds = mutableListOf<String>()
        val nsSentinel = "\u0001GUINS\u0001"
        val protectedToken = rawToken.trim()
            .replace("\\:", nsSentinel)
            .replace(Regex("\\bgenericui:", RegexOption.IGNORE_CASE), "genericui$nsSentinel")

        val strippedBuilder = StringBuilder()
        var idx = 0
        while (idx < protectedToken.length) {
            if (idx + 5 <= protectedToken.length &&
                protectedToken.substring(idx, idx + 5).equals(":not(", ignoreCase = true)
            ) {
                var depth = 1
                var end = idx + 5
                while (end < protectedToken.length && depth > 0) {
                    when (protectedToken[end]) {
                        '(' -> depth++
                        ')' -> depth--
                    }
                    end++
                }
                val innerEnd = if (depth == 0) end - 1 else protectedToken.length
                val inner = protectedToken.substring(idx + 5, innerEnd)
                for (arg in splitTopLevelCommas(inner)) {
                    var argWork = arg.trim()
                    if (argWork.isEmpty()) continue
                    if (Regex("\\[\\s*(?:disabled(?:\\s*=[^\\]]*)?|aria-disabled\\s*=\\s*[\"']?true[\"']?)\\s*\\]", RegexOption.IGNORE_CASE)
                            .containsMatchIn(argWork) && "disabled" !in excludedPseudos
                    ) {
                        excludedPseudos.add("disabled")
                    }
                    argWork = argWork.replace(Regex("\\[[^\\]]*]"), "")
                    val exclPseudoRegex = Regex(":(hover|focus-visible|focus-within|focus|active|disabled|checked|enabled)", RegexOption.IGNORE_CASE)
                    for (m in exclPseudoRegex.findAll(argWork)) {
                        val name = m.groupValues[1].lowercase()
                        if (name !in excludedPseudos) excludedPseudos.add(name)
                    }
                    argWork = argWork.replace(exclPseudoRegex, "")
                    for (m in Regex("#([a-zA-Z0-9_-]+)").findAll(argWork)) {
                        val exclId = m.groupValues[1]
                        if (exclId !in excludedIds) excludedIds.add(exclId)
                    }
                    argWork = argWork.replace(Regex("#[a-zA-Z0-9_-]+"), "")
                    for (m in Regex("\\.([a-zA-Z0-9_-]+)").findAll(argWork)) {
                        val exclCls = m.groupValues[1]
                        if (exclCls !in excludedClasses) excludedClasses.add(exclCls)
                    }
                    val exclTag = argWork
                        .replace(Regex("\\.[a-zA-Z0-9_-]+"), "")
                        .replace(nsSentinel, ":")
                        .trim()
                        .takeIf { it.isNotEmpty() && it != "*" }
                        ?.let { normalizeSelectorTagName(it) }
                    if (exclTag != null && exclTag !in excludedTags) {
                        excludedTags.add(exclTag)
                    }
                }
                idx = end
                continue
            }
            strippedBuilder.append(protectedToken[idx])
            idx++
        }

        var working = strippedBuilder.toString().replace(nsSentinel, "\\:")

        val pseudoRegex = Regex(":(hover|focus-visible|focus-within|focus|active|disabled|checked|enabled)", RegexOption.IGNORE_CASE)
        for (m in pseudoRegex.findAll(working)) {
            val name = m.groupValues[1].lowercase()
            if (name !in pseudos) pseudos.add(name)
        }
        if (Regex("\\[\\s*disabled(?:\\s*=[^]]*)?\\s*\\]", RegexOption.IGNORE_CASE).containsMatchIn(working) &&
            "disabled" !in pseudos
        ) {
            pseudos.add("disabled")
        }
        working = working.replace(pseudoRegex, "")

        // Map attribute selectors like [data-bs-theme="dark"] / [data-bs-theme="light"] into class tokens used by BlinkStyleEngine
        if (working.contains("data-bs-theme", ignoreCase = true)) {
            working = working
                .replace("[data-bs-theme=\"dark\"]", ".bs-theme-dark", ignoreCase = true)
                .replace("[data-bs-theme='dark']", ".bs-theme-dark", ignoreCase = true)
                .replace("[data-bs-theme=\"light\"]", ".bs-theme-light", ignoreCase = true)
                .replace("[data-bs-theme='light']", ".bs-theme-light", ignoreCase = true)
        }
        working = working.replace(Regex("\\[[^]]*]"), "")

        val idMatch = Regex("#([a-zA-Z0-9_-]+)").find(working)
        val id = idMatch?.groupValues?.get(1)
        working = working.replace(Regex("#[a-zA-Z0-9_-]+"), "")

        val classes = Regex("\\.([a-zA-Z0-9_-]+)").findAll(working).map { it.groupValues[1] }.toList()
        val rawTag = working
            .replace(Regex("\\.[a-zA-Z0-9_-]+"), "")
            .replace("\\:", ":")
            .trim()
            .takeIf { it.isNotEmpty() && it != "*" }
        val leadingTag = rawTag?.let { normalizeSelectorTagName(it) }

        return BuildTimeSelectorSegment(
            tagName = leadingTag,
            id = id,
            classes = classes,
            pseudoClasses = pseudos,
            combinatorToLeft = combinatorToLeft,
            excludedClasses = excludedClasses,
            excludedPseudoClasses = excludedPseudos,
            excludedTags = excludedTags,
            excludedIds = excludedIds
        )
    }

    private fun assignPropStmt(
        out: MutableList<String>,
        field: String,
        expr: String,
        cssPropName: String,
        isImp: Boolean
    ) {
        out.add("$field = $expr")
        if (isImp) {
            out.add("markImportant(CssProperty.$cssPropName, true)")
        }
    }

    private fun emitTypedComponentStyleStatements(prop: String, cleanVal: String, isImp: Boolean): List<String> {
        val out = mutableListOf<String>()
        val lowerProp = prop.trim().lowercase()
        if (lowerProp.startsWith("--")) {
            emitCustomPropertyExpr(cleanVal)?.let {
                out.add("setCustomProperty(${escapeKotlinString(prop.trim())}, $it)")
            }
            return out
        }
        when (lowerProp) {
            "background-color" -> {
                emitColorExpr(cleanVal)?.let { assignPropStmt(out, "backgroundColor", it, "BACKGROUND_COLOR", isImp) }
            }
            "background" -> {
                val gradExpr = emitGradientExpr(cleanVal)
                if (gradExpr != null) {
                    assignPropStmt(out, "backgroundImage", "CssBackgroundImage(gradient = $gradExpr)", "BACKGROUND_IMAGE", isImp)
                } else {
                    emitColorExpr(cleanVal)?.let { assignPropStmt(out, "backgroundColor", it, "BACKGROUND_COLOR", isImp) }
                }
            }
            "background-image" -> {
                val gradExpr = emitGradientExpr(cleanVal)
                if (gradExpr != null) {
                    assignPropStmt(out, "backgroundImage", "CssBackgroundImage(gradient = $gradExpr)", "BACKGROUND_IMAGE", isImp)
                } else if (cleanVal.equals("none", ignoreCase = true)) {
                    assignPropStmt(out, "backgroundImage", "CssBackgroundImage(isNone = true)", "BACKGROUND_IMAGE", isImp)
                } else if (cleanVal.startsWith("url(", ignoreCase = true)) {
                    val url = cleanVal.removePrefix("url(").removeSuffix(")").trim().trim('\'', '"')
                    assignPropStmt(out, "backgroundImage", "CssBackgroundImage(urlOrPath = ${escapeKotlinString(url)})", "BACKGROUND_IMAGE", isImp)
                }
            }
            "background-size" -> emitBackgroundSizeExpr(cleanVal)?.let {
                assignPropStmt(out, "backgroundSize", it, "BACKGROUND_SIZE", isImp)
            }
            "background-position" -> emitBackgroundPositionExpr(cleanVal)?.let {
                assignPropStmt(out, "backgroundPosition", it, "BACKGROUND_POSITION", isImp)
            }
            "background-repeat" -> emitEnumValue(
                cleanVal,
                mapOf(
                    "repeat" to "CssBackgroundRepeat.REPEAT",
                    "no-repeat" to "CssBackgroundRepeat.NO_REPEAT",
                    "repeat-x" to "CssBackgroundRepeat.REPEAT_X",
                    "repeat-y" to "CssBackgroundRepeat.REPEAT_Y",
                    "space" to "CssBackgroundRepeat.SPACE",
                    "round" to "CssBackgroundRepeat.ROUND"
                )
            )?.let { assignPropStmt(out, "backgroundRepeat", it, "BACKGROUND_REPEAT", isImp) }
            "background-attachment" -> emitEnumValue(
                cleanVal,
                mapOf(
                    "scroll" to "CssBackgroundAttachment.SCROLL",
                    "fixed" to "CssBackgroundAttachment.FIXED",
                    "local" to "CssBackgroundAttachment.LOCAL"
                )
            )?.let { assignPropStmt(out, "backgroundAttachment", it, "BACKGROUND_ATTACHMENT", isImp) }
            "background-clip" -> emitEnumValue(
                cleanVal,
                mapOf(
                    "border-box" to "CssBackgroundClip.BORDER_BOX",
                    "padding-box" to "CssBackgroundClip.PADDING_BOX",
                    "content-box" to "CssBackgroundClip.CONTENT_BOX",
                    "text" to "CssBackgroundClip.TEXT"
                )
            )?.let { assignPropStmt(out, "backgroundClip", it, "BACKGROUND_CLIP", isImp) }
            "background-origin" -> emitEnumValue(
                cleanVal,
                mapOf(
                    "padding-box" to "CssBackgroundOrigin.PADDING_BOX",
                    "border-box" to "CssBackgroundOrigin.BORDER_BOX",
                    "content-box" to "CssBackgroundOrigin.CONTENT_BOX"
                )
            )?.let { assignPropStmt(out, "backgroundOrigin", it, "BACKGROUND_ORIGIN", isImp) }
            "color" -> emitColorExpr(cleanVal)?.let { assignPropStmt(out, "color", it, "COLOR", isImp) }
            "accent-color" -> emitColorExpr(cleanVal)?.let { assignPropStmt(out, "accentColor", it, "ACCENT_COLOR", isImp) }
            "border-color" -> emitColorExpr(cleanVal)?.let { assignPropStmt(out, "borderColor", it, "BORDER_COLOR", isImp) }
            "border-top-color" -> emitColorExpr(cleanVal)?.let { assignPropStmt(out, "borderTopColor", it, "BORDER_TOP_COLOR", isImp) }
            "border-right-color" -> emitColorExpr(cleanVal)?.let { assignPropStmt(out, "borderRightColor", it, "BORDER_RIGHT_COLOR", isImp) }
            "border-bottom-color" -> emitColorExpr(cleanVal)?.let { assignPropStmt(out, "borderBottomColor", it, "BORDER_BOTTOM_COLOR", isImp) }
            "border-left-color" -> emitColorExpr(cleanVal)?.let { assignPropStmt(out, "borderLeftColor", it, "BORDER_LEFT_COLOR", isImp) }
            "outline-color" -> emitColorExpr(cleanVal)?.let { assignPropStmt(out, "outlineColor", it, "OUTLINE_COLOR", isImp) }
            "outline-width" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "outlineWidth", it, "OUTLINE_WIDTH", isImp) }
            "outline-style" -> emitBorderStyleEnum(cleanVal)?.let { assignPropStmt(out, "outlineStyle", it, "OUTLINE_STYLE", isImp) }
            "outline-offset" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "outlineOffset", it, "OUTLINE_OFFSET", isImp) }
            "outline" -> emitOutlineSideStatements(out, cleanVal, isImp)
            "opacity" -> cleanVal.toFloatOrNull()?.let { assignPropStmt(out, "opacity", "${it}f", "OPACITY", isImp) }
            "display" -> emitDisplayEnum(cleanVal)?.let { assignPropStmt(out, "display", it, "DISPLAY", isImp) }
            "visibility" -> emitVisibilityEnum(cleanVal)?.let { assignPropStmt(out, "visibility", it, "VISIBILITY", isImp) }
            "position" -> emitPositionEnum(cleanVal)?.let { assignPropStmt(out, "position", it, "POSITION", isImp) }
            "top" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "top", it, "TOP", isImp) }
            "right" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "right", it, "RIGHT", isImp) }
            "bottom" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "bottom", it, "BOTTOM", isImp) }
            "left" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "left", it, "LEFT", isImp) }
            "width" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "width", it, "WIDTH", isImp) }
            "height" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "height", it, "HEIGHT", isImp) }
            "min-width" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "minWidth", it, "MIN_WIDTH", isImp) }
            "min-height" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "minHeight", it, "MIN_HEIGHT", isImp) }
            "max-width" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "maxWidth", it, "MAX_WIDTH", isImp) }
            "max-height" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "maxHeight", it, "MAX_HEIGHT", isImp) }
            "margin" -> emitEdgeLengthsExpr(cleanVal)?.let { assignPropStmt(out, "margin", it, "MARGIN", isImp) }
            "margin-top" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "marginTop", it, "MARGIN_TOP", isImp) }
            "margin-right" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "marginRight", it, "MARGIN_RIGHT", isImp) }
            "margin-bottom" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "marginBottom", it, "MARGIN_BOTTOM", isImp) }
            "margin-left" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "marginLeft", it, "MARGIN_LEFT", isImp) }
            "padding" -> emitEdgeLengthsExpr(cleanVal)?.let { assignPropStmt(out, "padding", it, "PADDING", isImp) }
            "padding-top" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "paddingTop", it, "PADDING_TOP", isImp) }
            "padding-right" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "paddingRight", it, "PADDING_RIGHT", isImp) }
            "padding-bottom" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "paddingBottom", it, "PADDING_BOTTOM", isImp) }
            "padding-left" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "paddingLeft", it, "PADDING_LEFT", isImp) }
            "box-sizing" -> emitBoxSizingEnum(cleanVal)?.let { assignPropStmt(out, "boxSizing", it, "BOX_SIZING", isImp) }
            "float" -> emitEnumValue(
                cleanVal,
                mapOf(
                    "none" to "CssFloat.NONE",
                    "left" to "CssFloat.LEFT",
                    "right" to "CssFloat.RIGHT",
                    "inline-start" to "CssFloat.INLINE_START",
                    "inline-end" to "CssFloat.INLINE_END"
                )
            )?.let { assignPropStmt(out, "floatSide", it, "FLOAT", isImp) }
            "clear" -> emitEnumValue(
                cleanVal,
                mapOf(
                    "none" to "CssClear.NONE",
                    "left" to "CssClear.LEFT",
                    "right" to "CssClear.RIGHT",
                    "both" to "CssClear.BOTH",
                    "inline-start" to "CssClear.INLINE_START",
                    "inline-end" to "CssClear.INLINE_END"
                )
            )?.let { assignPropStmt(out, "clearSide", it, "CLEAR", isImp) }
            "border-width" -> emitEdgeLengthsExpr(cleanVal)?.let { assignPropStmt(out, "borderWidth", it, "BORDER_WIDTH", isImp) }
            "border-top-width" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "borderTopWidth", it, "BORDER_TOP_WIDTH", isImp) }
            "border-right-width" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "borderRightWidth", it, "BORDER_RIGHT_WIDTH", isImp) }
            "border-bottom-width" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "borderBottomWidth", it, "BORDER_BOTTOM_WIDTH", isImp) }
            "border-left-width" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "borderLeftWidth", it, "BORDER_LEFT_WIDTH", isImp) }
            "border-style" -> emitBorderStyleEnum(cleanVal)?.let { assignPropStmt(out, "borderStyle", it, "BORDER_STYLE", isImp) }
            "border-top-style" -> emitBorderStyleEnum(cleanVal)?.let { assignPropStmt(out, "borderTopStyle", it, "BORDER_TOP_STYLE", isImp) }
            "border-right-style" -> emitBorderStyleEnum(cleanVal)?.let { assignPropStmt(out, "borderRightStyle", it, "BORDER_RIGHT_STYLE", isImp) }
            "border-bottom-style" -> emitBorderStyleEnum(cleanVal)?.let { assignPropStmt(out, "borderBottomStyle", it, "BORDER_BOTTOM_STYLE", isImp) }
            "border-left-style" -> emitBorderStyleEnum(cleanVal)?.let { assignPropStmt(out, "borderLeftStyle", it, "BORDER_LEFT_STYLE", isImp) }
            "border" -> emitBorderAllStatements(out, cleanVal, isImp)
            "border-top" -> emitBorderSideStatements(out, cleanVal, "Top", "TOP", isImp)
            "border-right" -> emitBorderSideStatements(out, cleanVal, "Right", "RIGHT", isImp)
            "border-bottom" -> emitBorderSideStatements(out, cleanVal, "Bottom", "BOTTOM", isImp)
            "border-left" -> emitBorderSideStatements(out, cleanVal, "Left", "LEFT", isImp)
            "border-radius" -> emitCornerRadiiExpr(cleanVal)?.let { assignPropStmt(out, "borderRadius", it, "BORDER_RADIUS", isImp) }
            "font-size" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "fontSize", it, "FONT_SIZE", isImp) }
            "font-weight" -> emitFontWeightStmt(out, cleanVal, isImp)
            "font-style" -> emitFontStyleEnum(cleanVal)?.let { assignPropStmt(out, "fontStyle", it, "FONT_STYLE", isImp) }
            "font-family" -> emitFontFamilyExpr(cleanVal)?.let { assignPropStmt(out, "fontFamily", it, "FONT_FAMILY", isImp) }
            "line-height" -> emitLengthExpr(cleanVal, unitlessAsNumber = true)?.let {
                assignPropStmt(out, "lineHeight", it, "LINE_HEIGHT", isImp)
            }
            "letter-spacing" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "letterSpacing", it, "LETTER_SPACING", isImp) }
            "text-align" -> emitTextAlignEnum(cleanVal)?.let { assignPropStmt(out, "textAlign", it, "TEXT_ALIGN", isImp) }
            "text-transform" -> emitTextTransformEnum(cleanVal)?.let { assignPropStmt(out, "textTransform", it, "TEXT_TRANSFORM", isImp) }
            "text-overflow" -> emitTextOverflowEnum(cleanVal)?.let { assignPropStmt(out, "textOverflow", it, "TEXT_OVERFLOW", isImp) }
            "text-decoration" -> emitTextDecorationEnum(cleanVal)?.let { assignPropStmt(out, "textDecoration", it, "TEXT_DECORATION", isImp) }
            "white-space" -> emitWhiteSpaceEnum(cleanVal)?.let { assignPropStmt(out, "whiteSpace", it, "WHITE_SPACE", isImp) }
            "word-break" -> emitEnumValue(
                cleanVal,
                mapOf(
                    "normal" to "CssWordBreak.NORMAL",
                    "break-all" to "CssWordBreak.BREAK_ALL",
                    "keep-all" to "CssWordBreak.KEEP_ALL",
                    "break-word" to "CssWordBreak.BREAK_WORD"
                )
            )?.let { assignPropStmt(out, "wordBreak", it, "WORD_BREAK", isImp) }
            "vertical-align" -> emitEnumValue(
                cleanVal,
                mapOf(
                    "baseline" to "CssVerticalAlign.BASELINE",
                    "top" to "CssVerticalAlign.TOP",
                    "middle" to "CssVerticalAlign.MIDDLE",
                    "bottom" to "CssVerticalAlign.BOTTOM",
                    "text-top" to "CssVerticalAlign.TEXT_TOP",
                    "text-bottom" to "CssVerticalAlign.TEXT_BOTTOM",
                    "sub" to "CssVerticalAlign.SUB",
                    "super" to "CssVerticalAlign.SUPER"
                )
            )?.let { assignPropStmt(out, "verticalAlign", it, "VERTICAL_ALIGN", isImp) }
            "text-indent" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "textIndent", it, "TEXT_INDENT", isImp) }
            "flex-direction" -> emitFlexDirectionEnum(cleanVal)?.let { assignPropStmt(out, "flexDirection", it, "FLEX_DIRECTION", isImp) }
            "flex-wrap" -> emitFlexWrapEnum(cleanVal)?.let { assignPropStmt(out, "flexWrap", it, "FLEX_WRAP", isImp) }
            "justify-content" -> emitJustifyContentEnum(cleanVal)?.let { assignPropStmt(out, "justifyContent", it, "JUSTIFY_CONTENT", isImp) }
            "align-items" -> emitAlignItemsEnum(cleanVal)?.let { assignPropStmt(out, "alignItems", it, "ALIGN_ITEMS", isImp) }
            "align-self" -> emitAlignSelfEnum(cleanVal)?.let { assignPropStmt(out, "alignSelf", it, "ALIGN_SELF", isImp) }
            "align-content" -> emitEnumValue(
                cleanVal,
                mapOf(
                    "stretch" to "CssAlignContent.STRETCH",
                    "flex-start" to "CssAlignContent.FLEX_START",
                    "start" to "CssAlignContent.FLEX_START",
                    "flex-end" to "CssAlignContent.FLEX_END",
                    "end" to "CssAlignContent.FLEX_END",
                    "center" to "CssAlignContent.CENTER",
                    "space-between" to "CssAlignContent.SPACE_BETWEEN",
                    "space-around" to "CssAlignContent.SPACE_AROUND",
                    "space-evenly" to "CssAlignContent.SPACE_EVENLY"
                )
            )?.let { assignPropStmt(out, "alignContent", it, "ALIGN_CONTENT", isImp) }
            "flex" -> emitFlexShorthandStatements(out, cleanVal, isImp)
            "flex-grow" -> cleanVal.toFloatOrNull()?.let { assignPropStmt(out, "flexGrow", "${it}f", "FLEX_GROW", isImp) }
            "flex-shrink" -> cleanVal.toFloatOrNull()?.let { assignPropStmt(out, "flexShrink", "${it}f", "FLEX_SHRINK", isImp) }
            "flex-basis" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "flexBasis", it, "FLEX_BASIS", isImp) }
            "order" -> cleanVal.toIntOrNull()?.let { assignPropStmt(out, "order", it.toString(), "ORDER", isImp) }
            "gap" -> emitGapStatements(out, cleanVal, isImp)
            "row-gap" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "rowGap", it, "ROW_GAP", isImp) }
            "column-gap" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "columnGap", it, "COLUMN_GAP", isImp) }
            "grid-template-columns" -> emitGridTrackListExpr(cleanVal)?.let {
                assignPropStmt(out, "gridTemplateColumns", it, "GRID_TEMPLATE_COLUMNS", isImp)
            }
            "grid-template-rows" -> emitGridTrackListExpr(cleanVal)?.let {
                assignPropStmt(out, "gridTemplateRows", it, "GRID_TEMPLATE_ROWS", isImp)
            }
            "grid-template-areas" -> emitGridTemplateAreasExpr(cleanVal)?.let {
                assignPropStmt(out, "gridTemplateAreas", it, "GRID_TEMPLATE_AREAS", isImp)
            }
            "grid-area" -> emitGridAreaExpr(cleanVal)?.let {
                assignPropStmt(out, "gridArea", it, "GRID_AREA", isImp)
            }
            "grid-column" -> emitGridPlacementExpr(cleanVal)?.let {
                assignPropStmt(out, "gridColumn", it, "GRID_COLUMN", isImp)
            }
            "grid-column-start" -> emitGridLineExpr(cleanVal)?.let {
                assignPropStmt(out, "gridColumnStart", it, "GRID_COLUMN_START", isImp)
            }
            "grid-column-end" -> emitGridLineExpr(cleanVal)?.let {
                assignPropStmt(out, "gridColumnEnd", it, "GRID_COLUMN_END", isImp)
            }
            "grid-row" -> emitGridPlacementExpr(cleanVal)?.let {
                assignPropStmt(out, "gridRow", it, "GRID_ROW", isImp)
            }
            "grid-row-start" -> emitGridLineExpr(cleanVal)?.let {
                assignPropStmt(out, "gridRowStart", it, "GRID_ROW_START", isImp)
            }
            "grid-row-end" -> emitGridLineExpr(cleanVal)?.let {
                assignPropStmt(out, "gridRowEnd", it, "GRID_ROW_END", isImp)
            }
            "grid-auto-flow" -> emitEnumValue(
                cleanVal.replace(Regex("\\s+"), " "),
                mapOf(
                    "row" to "CssGridAutoFlow.ROW",
                    "column" to "CssGridAutoFlow.COLUMN",
                    "dense" to "CssGridAutoFlow.DENSE",
                    "row dense" to "CssGridAutoFlow.ROW_DENSE",
                    "column dense" to "CssGridAutoFlow.COLUMN_DENSE"
                )
            )?.let { assignPropStmt(out, "gridAutoFlow", it, "GRID_AUTO_FLOW", isImp) }
            "grid-auto-rows" -> emitGridTrackListExpr(cleanVal)?.let {
                assignPropStmt(out, "gridAutoRows", it, "GRID_AUTO_ROWS", isImp)
            }
            "grid-auto-columns" -> emitGridTrackListExpr(cleanVal)?.let {
                assignPropStmt(out, "gridAutoColumns", it, "GRID_AUTO_COLUMNS", isImp)
            }
            "justify-items" -> emitJustifyItemsEnum(cleanVal)?.let {
                assignPropStmt(out, "justifyItems", it, "JUSTIFY_ITEMS", isImp)
            }
            "justify-self" -> emitJustifySelfEnum(cleanVal)?.let {
                assignPropStmt(out, "justifySelf", it, "JUSTIFY_SELF", isImp)
            }
            "place-items" -> {
                val toks = splitTokensPreservingParens(cleanVal)
                toks.getOrNull(0)?.let { emitAlignItemsEnum(it) }?.let { assignPropStmt(out, "alignItems", it, "ALIGN_ITEMS", isImp) }
                (toks.getOrNull(1) ?: toks.getOrNull(0))?.let { emitJustifyItemsEnum(it) }?.let {
                    assignPropStmt(out, "justifyItems", it, "JUSTIFY_ITEMS", isImp)
                }
            }
            "place-self" -> {
                val toks = splitTokensPreservingParens(cleanVal)
                toks.getOrNull(0)?.let { emitAlignSelfEnum(it) }?.let { assignPropStmt(out, "alignSelf", it, "ALIGN_SELF", isImp) }
                (toks.getOrNull(1) ?: toks.getOrNull(0))?.let { emitJustifySelfEnum(it) }?.let {
                    assignPropStmt(out, "justifySelf", it, "JUSTIFY_SELF", isImp)
                }
            }
            "overflow" -> emitOverflowEnum(cleanVal)?.let { assignPropStmt(out, "overflow", it, "OVERFLOW", isImp) }
            "overflow-x" -> emitOverflowEnum(cleanVal)?.let { assignPropStmt(out, "overflowX", it, "OVERFLOW_X", isImp) }
            "overflow-y" -> emitOverflowEnum(cleanVal)?.let { assignPropStmt(out, "overflowY", it, "OVERFLOW_Y", isImp) }
            "pointer-events" -> emitPointerEventsEnum(cleanVal)?.let { assignPropStmt(out, "pointerEvents", it, "POINTER_EVENTS", isImp) }
            "user-select", "-webkit-user-select" -> emitUserSelectEnum(cleanVal)?.let {
                assignPropStmt(out, "userSelect", it, "USER_SELECT", isImp)
            }
            "object-fit" -> emitObjectFitEnum(cleanVal)?.let { assignPropStmt(out, "objectFit", it, "OBJECT_FIT", isImp) }
            "aspect-ratio" -> emitAspectRatioExpr(cleanVal)?.let { assignPropStmt(out, "aspectRatio", it, "ASPECT_RATIO", isImp) }
            "cursor" -> {
                val cursorEnum = emitCursorEnum(cleanVal)
                if (cursorEnum != null) {
                    assignPropStmt(out, "cursor", cursorEnum, "CURSOR", isImp)
                } else {
                    emitCustomCursorExpr(cleanVal)?.let { assignPropStmt(out, "cursor", it, "CURSOR", isImp) }
                }
            }
            "z-index" -> cleanVal.toIntOrNull()?.let { assignPropStmt(out, "zIndex", it.toString(), "Z_INDEX", isImp) }
            "transform", "-webkit-transform" -> emitTransformExpr(cleanVal)?.let {
                assignPropStmt(out, "transform", it, "TRANSFORM", isImp)
            }
            "transform-origin", "-webkit-transform-origin" -> emitBackgroundPositionExpr(cleanVal)?.let {
                assignPropStmt(out, "transformOrigin", it, "TRANSFORM_ORIGIN", isImp)
            }
            "transition", "-webkit-transition" -> emitTransitionsExpr(cleanVal)?.let {
                assignPropStmt(out, "transitions", it, "TRANSITION", isImp)
            }
            "transition-property", "-webkit-transition-property" -> emitTransitionPropertiesExpr(cleanVal)?.let {
                assignPropStmt(out, "transitionProperties", it, "TRANSITION_PROPERTY", isImp)
            }
            "transition-duration", "-webkit-transition-duration" -> emitTimeListExpr(cleanVal)?.let {
                assignPropStmt(out, "transitionDurations", it, "TRANSITION_DURATION", isImp)
            }
            "transition-timing-function", "-webkit-transition-timing-function" -> emitTimingListExpr(cleanVal)?.let {
                assignPropStmt(out, "transitionTimingFunctions", it, "TRANSITION_TIMING_FUNCTION", isImp)
            }
            "transition-delay", "-webkit-transition-delay" -> emitTimeListExpr(cleanVal)?.let {
                assignPropStmt(out, "transitionDelays", it, "TRANSITION_DELAY", isImp)
            }
            "animation", "-webkit-animation" -> emitAnimationsExpr(cleanVal)?.let {
                assignPropStmt(out, "animations", it, "ANIMATION", isImp)
            }
            "animation-name", "-webkit-animation-name" -> emitAnimationNamesExpr(cleanVal)?.let {
                assignPropStmt(out, "animationNames", it, "ANIMATION_NAME", isImp)
            }
            "animation-duration", "-webkit-animation-duration" -> emitTimeListExpr(cleanVal)?.let {
                assignPropStmt(out, "animationDurations", it, "ANIMATION_DURATION", isImp)
            }
            "animation-timing-function", "-webkit-animation-timing-function" -> emitTimingListExpr(cleanVal)?.let {
                assignPropStmt(out, "animationTimingFunctions", it, "ANIMATION_TIMING_FUNCTION", isImp)
            }
            "animation-delay", "-webkit-animation-delay" -> emitTimeListExpr(cleanVal)?.let {
                assignPropStmt(out, "animationDelays", it, "ANIMATION_DELAY", isImp)
            }
            "animation-iteration-count", "-webkit-animation-iteration-count" -> emitIterationCountsExpr(cleanVal)?.let {
                assignPropStmt(out, "animationIterationCounts", it, "ANIMATION_ITERATION_COUNT", isImp)
            }
            "animation-direction", "-webkit-animation-direction" -> emitAnimationEnumListExpr(
                cleanVal,
                mapOf(
                    "normal" to "CssAnimationDirection.NORMAL",
                    "reverse" to "CssAnimationDirection.REVERSE",
                    "alternate" to "CssAnimationDirection.ALTERNATE",
                    "alternate-reverse" to "CssAnimationDirection.ALTERNATE_REVERSE"
                )
            )?.let { assignPropStmt(out, "animationDirections", it, "ANIMATION_DIRECTION", isImp) }
            "animation-fill-mode", "-webkit-animation-fill-mode" -> emitAnimationEnumListExpr(
                cleanVal,
                mapOf(
                    "none" to "CssAnimationFillMode.NONE",
                    "forwards" to "CssAnimationFillMode.FORWARDS",
                    "backwards" to "CssAnimationFillMode.BACKWARDS",
                    "both" to "CssAnimationFillMode.BOTH"
                )
            )?.let { assignPropStmt(out, "animationFillModes", it, "ANIMATION_FILL_MODE", isImp) }
            "animation-play-state", "-webkit-animation-play-state" -> emitAnimationEnumListExpr(
                cleanVal,
                mapOf(
                    "running" to "CssAnimationPlayState.RUNNING",
                    "paused" to "CssAnimationPlayState.PAUSED"
                )
            )?.let { assignPropStmt(out, "animationPlayStates", it, "ANIMATION_PLAY_STATE", isImp) }
            "box-shadow", "-webkit-box-shadow" -> emitShadowListExpr(cleanVal)?.let {
                assignPropStmt(out, "boxShadow", it, "BOX_SHADOW", isImp)
            }
            "text-shadow" -> emitShadowListExpr(cleanVal)?.let { assignPropStmt(out, "textShadow", it, "TEXT_SHADOW", isImp) }
            "filter" -> emitFilterExpr(cleanVal)?.let { assignPropStmt(out, "filter", it, "FILTER", isImp) }
            "backdrop-filter", "-webkit-backdrop-filter" -> emitFilterExpr(cleanVal)?.let {
                assignPropStmt(out, "backdropFilter", it, "BACKDROP_FILTER", isImp)
            }
            "list-style-type" -> emitListStyleTypeEnum(cleanVal)?.let {
                assignPropStmt(out, "listStyleType", it, "LIST_STYLE_TYPE", isImp)
            }
            "content" -> emitContentValueExpr(cleanVal)?.let { assignPropStmt(out, "content", it, "CONTENT", isImp) }
            "border-collapse" -> emitEnumValue(
                cleanVal,
                mapOf("separate" to "CssBorderCollapse.SEPARATE", "collapse" to "CssBorderCollapse.COLLAPSE")
            )?.let { assignPropStmt(out, "borderCollapse", it, "BORDER_COLLAPSE", isImp) }
            "border-spacing" -> emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "borderSpacing", it, "BORDER_SPACING", isImp) }
        }
        return out
    }

    private fun emitEnumValue(v: String, mapping: Map<String, String>): String? =
        mapping[v.trim().lowercase()]

    private fun emitCustomPropertyExpr(raw: String): String? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return null
        emitGradientExpr(cleaned)?.let { return "CssCustomPropertyValue.GradientVal($it)" }
        emitColorExpr(cleaned)?.let { return "CssCustomPropertyValue.Color($it)" }
        emitLengthExpr(cleaned)?.let { return "CssCustomPropertyValue.Number($it)" }
        return "CssCustomPropertyValue.RawTokens(${escapeKotlinString(cleaned)})"
    }

    private fun emitBorderAllStatements(out: MutableList<String>, cleanVal: String, isImp: Boolean) {
        if (cleanVal.equals("none", ignoreCase = true) || cleanVal == "0") {
            assignPropStmt(out, "borderStyle", "CssBorderStyle.NONE", "BORDER_STYLE", isImp)
            assignPropStmt(out, "borderWidth", "CssEdgeLengths.all(CssLength.ZERO)", "BORDER_WIDTH", isImp)
            return
        }
        for (tok in splitTokensPreservingParens(cleanVal)) {
            emitBorderStyleEnum(tok)?.let {
                assignPropStmt(out, "borderStyle", it, "BORDER_STYLE", isImp)
                continue
            }
            emitColorExpr(tok)?.let {
                assignPropStmt(out, "borderColor", it, "BORDER_COLOR", isImp)
                continue
            }
            emitLengthExpr(tok)?.let {
                assignPropStmt(out, "borderWidth", "CssEdgeLengths.all($it)", "BORDER_WIDTH", isImp)
            }
        }
    }

    private fun emitBorderSideStatements(
        out: MutableList<String>,
        cleanVal: String,
        sideTitle: String,
        sideUpper: String,
        isImp: Boolean
    ) {
        if (cleanVal.equals("none", ignoreCase = true) || cleanVal == "0") {
            assignPropStmt(out, "border${sideTitle}Style", "CssBorderStyle.NONE", "BORDER_${sideUpper}_STYLE", isImp)
            assignPropStmt(out, "border${sideTitle}Width", "CssLength.ZERO", "BORDER_${sideUpper}_WIDTH", isImp)
            return
        }
        for (tok in splitTokensPreservingParens(cleanVal)) {
            emitBorderStyleEnum(tok)?.let {
                assignPropStmt(out, "border${sideTitle}Style", it, "BORDER_${sideUpper}_STYLE", isImp)
                continue
            }
            emitColorExpr(tok)?.let {
                assignPropStmt(out, "border${sideTitle}Color", it, "BORDER_${sideUpper}_COLOR", isImp)
                continue
            }
            emitLengthExpr(tok)?.let {
                assignPropStmt(out, "border${sideTitle}Width", it, "BORDER_${sideUpper}_WIDTH", isImp)
            }
        }
    }

    private fun emitOutlineSideStatements(out: MutableList<String>, cleanVal: String, isImp: Boolean) {
        if (cleanVal.equals("none", ignoreCase = true) || cleanVal == "0") {
            assignPropStmt(out, "outlineStyle", "CssBorderStyle.NONE", "OUTLINE_STYLE", isImp)
            assignPropStmt(out, "outlineWidth", "CssLength.ZERO", "OUTLINE_WIDTH", isImp)
            return
        }
        for (tok in splitTokensPreservingParens(cleanVal)) {
            emitBorderStyleEnum(tok)?.let {
                assignPropStmt(out, "outlineStyle", it, "OUTLINE_STYLE", isImp)
                continue
            }
            emitColorExpr(tok)?.let {
                assignPropStmt(out, "outlineColor", it, "OUTLINE_COLOR", isImp)
                continue
            }
            emitLengthExpr(tok)?.let {
                assignPropStmt(out, "outlineWidth", it, "OUTLINE_WIDTH", isImp)
            }
        }
    }

    private fun emitFlexShorthandStatements(out: MutableList<String>, cleanVal: String, isImp: Boolean) {
        val cleaned = cleanVal.trim()
        when (cleaned.lowercase()) {
            "none" -> {
                assignPropStmt(out, "flexGrow", "0.0f", "FLEX_GROW", isImp)
                assignPropStmt(out, "flexShrink", "0.0f", "FLEX_SHRINK", isImp)
                assignPropStmt(out, "flexBasis", "CssLength.AUTO", "FLEX_BASIS", isImp)
                return
            }
            "auto" -> {
                assignPropStmt(out, "flexGrow", "1.0f", "FLEX_GROW", isImp)
                assignPropStmt(out, "flexShrink", "1.0f", "FLEX_SHRINK", isImp)
                assignPropStmt(out, "flexBasis", "CssLength.AUTO", "FLEX_BASIS", isImp)
                return
            }
            "initial" -> {
                assignPropStmt(out, "flexGrow", "0.0f", "FLEX_GROW", isImp)
                assignPropStmt(out, "flexShrink", "1.0f", "FLEX_SHRINK", isImp)
                assignPropStmt(out, "flexBasis", "CssLength.AUTO", "FLEX_BASIS", isImp)
                return
            }
        }
        val toks = splitTokensPreservingParens(cleaned)
        when (toks.size) {
            1 -> {
                val g = toks[0].toFloatOrNull()
                if (g != null) {
                    assignPropStmt(out, "flexGrow", "${g}f", "FLEX_GROW", isImp)
                    assignPropStmt(out, "flexShrink", "1.0f", "FLEX_SHRINK", isImp)
                    assignPropStmt(out, "flexBasis", "CssLength(0.0f, CssUnit.PERCENT)", "FLEX_BASIS", isImp)
                } else {
                    emitLengthExpr(toks[0])?.let { basis ->
                        assignPropStmt(out, "flexGrow", "1.0f", "FLEX_GROW", isImp)
                        assignPropStmt(out, "flexShrink", "1.0f", "FLEX_SHRINK", isImp)
                        assignPropStmt(out, "flexBasis", basis, "FLEX_BASIS", isImp)
                    }
                }
            }
            2 -> {
                toks[0].toFloatOrNull()?.let { g ->
                    assignPropStmt(out, "flexGrow", "${g}f", "FLEX_GROW", isImp)
                }
                val secondNum = toks[1].toFloatOrNull()
                if (secondNum != null) {
                    assignPropStmt(out, "flexShrink", "${secondNum}f", "FLEX_SHRINK", isImp)
                    assignPropStmt(out, "flexBasis", "CssLength(0.0f, CssUnit.PERCENT)", "FLEX_BASIS", isImp)
                } else {
                    assignPropStmt(out, "flexShrink", "1.0f", "FLEX_SHRINK", isImp)
                    emitLengthExpr(toks[1])?.let { basis ->
                        assignPropStmt(out, "flexBasis", basis, "FLEX_BASIS", isImp)
                    }
                }
            }
            3 -> {
                toks[0].toFloatOrNull()?.let { g ->
                    assignPropStmt(out, "flexGrow", "${g}f", "FLEX_GROW", isImp)
                }
                toks[1].toFloatOrNull()?.let { s ->
                    assignPropStmt(out, "flexShrink", "${s}f", "FLEX_SHRINK", isImp)
                }
                emitLengthExpr(toks[2])?.let { basis ->
                    assignPropStmt(out, "flexBasis", basis, "FLEX_BASIS", isImp)
                }
            }
        }
    }

    private fun emitGapStatements(out: MutableList<String>, cleanVal: String, isImp: Boolean) {
        val toks = splitTokensPreservingParens(cleanVal)
        if (toks.size <= 1) {
            emitLengthExpr(cleanVal)?.let { assignPropStmt(out, "gap", it, "GAP", isImp) }
        } else {
            emitLengthExpr(toks[0])?.let { assignPropStmt(out, "rowGap", it, "ROW_GAP", isImp) }
            emitLengthExpr(toks[1])?.let { assignPropStmt(out, "columnGap", it, "COLUMN_GAP", isImp) }
        }
    }

    private fun emitColorExpr(raw: String): String? {
        val clean = raw.trim().lowercase()
        when (clean) {
            "transparent" -> return "RgbaColor(0, 0, 0, 0)"
            "white" -> return "RgbaColor(255, 255, 255, 255)"
            "black" -> return "RgbaColor(0, 0, 0, 255)"
            "red" -> return "RgbaColor(255, 0, 0, 255)"
            "green" -> return "RgbaColor(0, 128, 0, 255)"
            "blue" -> return "RgbaColor(0, 0, 255, 255)"
            "yellow" -> return "RgbaColor(255, 255, 0, 255)"
            "cyan", "aqua" -> return "RgbaColor(0, 255, 255, 255)"
            "magenta", "fuchsia" -> return "RgbaColor(255, 0, 255, 255)"
            "gray", "grey" -> return "RgbaColor(128, 128, 128, 255)"
            "silver" -> return "RgbaColor(192, 192, 192, 255)"
            "orange" -> return "RgbaColor(255, 165, 0, 255)"
            "purple" -> return "RgbaColor(128, 0, 128, 255)"
        }
        if (clean.startsWith("#")) {
            val hex = clean.removePrefix("#")
            return when (hex.length) {
                3 -> {
                    val r = hex.substring(0, 1).repeat(2).toIntOrNull(16) ?: return null
                    val g = hex.substring(1, 2).repeat(2).toIntOrNull(16) ?: return null
                    val b = hex.substring(2, 3).repeat(2).toIntOrNull(16) ?: return null
                    "RgbaColor($r, $g, $b, 255)"
                }
                4 -> {
                    val r = hex.substring(0, 1).repeat(2).toIntOrNull(16) ?: return null
                    val g = hex.substring(1, 2).repeat(2).toIntOrNull(16) ?: return null
                    val b = hex.substring(2, 3).repeat(2).toIntOrNull(16) ?: return null
                    val a = hex.substring(3, 4).repeat(2).toIntOrNull(16) ?: return null
                    "RgbaColor($r, $g, $b, $a)"
                }
                6 -> {
                    val r = hex.substring(0, 2).toIntOrNull(16) ?: return null
                    val g = hex.substring(2, 4).toIntOrNull(16) ?: return null
                    val b = hex.substring(4, 6).toIntOrNull(16) ?: return null
                    "RgbaColor($r, $g, $b, 255)"
                }
                8 -> {
                    val r = hex.substring(0, 2).toIntOrNull(16) ?: return null
                    val g = hex.substring(2, 4).toIntOrNull(16) ?: return null
                    val b = hex.substring(4, 6).toIntOrNull(16) ?: return null
                    val a = hex.substring(6, 8).toIntOrNull(16) ?: return null
                    "RgbaColor($r, $g, $b, $a)"
                }
                else -> null
            }
        }
        if ((clean.startsWith("rgb(") || clean.startsWith("rgba(")) && clean.endsWith(")")) {
            val inner = clean.substringAfter('(').dropLast(1).trim()
            val slashParts = inner.split('/')
            val rgbTokens = if (slashParts[0].contains(',')) {
                slashParts[0].split(',').map { it.trim() }
            } else {
                slashParts[0].trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            }
            if (rgbTokens.size >= 3) {
                val r = parseRgbChannelExpr(rgbTokens[0]) ?: return null
                val g = parseRgbChannelExpr(rgbTokens[1]) ?: return null
                val b = parseRgbChannelExpr(rgbTokens[2]) ?: return null
                val aRaw = slashParts.getOrNull(1)?.trim() ?: rgbTokens.getOrNull(3)
                val a = parseAlphaByte(aRaw)
                return "RgbaColor($r, $g, $b, $a)"
            }
        }
        if ((clean.startsWith("hsl(") || clean.startsWith("hsla(")) && clean.endsWith(")")) {
            val inner = clean.substringAfter('(').dropLast(1).trim()
            val slashParts = inner.split('/')
            val hslTokens = if (slashParts[0].contains(',')) {
                slashParts[0].split(',').map { it.trim() }
            } else {
                slashParts[0].trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            }
            if (hslTokens.size >= 3) {
                val h = parseHueDegExpr(hslTokens[0]) ?: return null
                val s = hslTokens[1].removeSuffix("%").trim().toDoubleOrNull()?.div(100.0)?.coerceIn(0.0, 1.0) ?: return null
                val l = hslTokens[2].removeSuffix("%").trim().toDoubleOrNull()?.div(100.0)?.coerceIn(0.0, 1.0) ?: return null
                val (r, g, b) = Companion.hslToRgbStatic(h, s, l)
                val aRaw = slashParts.getOrNull(1)?.trim() ?: hslTokens.getOrNull(3)
                val a = parseAlphaByte(aRaw)
                return "RgbaColor($r, $g, $b, $a)"
            }
        }
        return null
    }

    private fun parseRgbChannelExpr(raw: String): Int? {
        val t = raw.trim()
        return if (t.endsWith("%")) {
            val pct = t.removeSuffix("%").trim().toFloatOrNull() ?: return null
            ((pct / 100f) * 255f + 0.5f).toInt().coerceIn(0, 255)
        } else {
            t.toFloatOrNull()?.roundToInt()?.coerceIn(0, 255)
        }
    }

    private fun parseAlphaByte(raw: String?): Int {
        val t = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return 255
        return if (t.endsWith("%")) {
            val pct = t.removeSuffix("%").trim().toFloatOrNull() ?: return 255
            ((pct / 100f) * 255f + 0.5f).toInt().coerceIn(0, 255)
        } else {
            val f = t.toFloatOrNull() ?: return 255
            if (f <= 1f) (f * 255f + 0.5f).toInt().coerceIn(0, 255) else f.roundToInt().coerceIn(0, 255)
        }
    }

    private fun parseHueDegExpr(raw: String): Double? {
        val t = raw.trim().lowercase()
        val deg = when {
            t.endsWith("deg") -> t.removeSuffix("deg").trim().toDoubleOrNull()
            t.endsWith("rad") -> t.removeSuffix("rad").trim().toDoubleOrNull()?.let { it * 180.0 / kotlin.math.PI }
            t.endsWith("turn") -> t.removeSuffix("turn").trim().toDoubleOrNull()?.let { it * 360.0 }
            t.endsWith("grad") -> t.removeSuffix("grad").trim().toDoubleOrNull()?.let { it * 0.9 }
            else -> t.toDoubleOrNull()
        } ?: return null
        return ((deg % 360.0) + 360.0) % 360.0
    }

    private val LENGTH_UNIT_MAP: List<Pair<String, String>> = listOf(
        "min-content" to "CssLength.MIN_CONTENT",
        "max-content" to "CssLength.MAX_CONTENT",
        "fit-content" to "CssLength.FIT_CONTENT"
    )

    private val NUMERIC_UNIT_SUFFIXES: List<Pair<String, String>> = listOf(
        "vmin" to "CssUnit.VMIN",
        "vmax" to "CssUnit.VMAX",
        "rem" to "CssUnit.REM",
        "svw" to "CssUnit.SVW",
        "svh" to "CssUnit.SVH",
        "dvw" to "CssUnit.DVW",
        "dvh" to "CssUnit.DVH",
        "lvw" to "CssUnit.LVW",
        "lvh" to "CssUnit.LVH",
        "grad" to "CssUnit.GRAD",
        "turn" to "CssUnit.TURN",
        "px" to "CssUnit.PX",
        "dp" to "CssUnit.DP",
        "sp" to "CssUnit.SP",
        "pt" to "CssUnit.PT",
        "em" to "CssUnit.EM",
        "vw" to "CssUnit.VW",
        "vh" to "CssUnit.VH",
        "ch" to "CssUnit.CH",
        "ex" to "CssUnit.EX",
        "cm" to "CssUnit.CM",
        "mm" to "CssUnit.MM",
        "in" to "CssUnit.IN",
        "pc" to "CssUnit.PC",
        "q" to "CssUnit.Q",
        "fr" to "CssUnit.FR",
        "deg" to "CssUnit.DEG",
        "rad" to "CssUnit.RAD",
        "ms" to "CssUnit.MS",
        "s" to "CssUnit.S",
        "%" to "CssUnit.PERCENT"
    )

    private fun emitLengthExpr(
        raw: String,
        unitlessAsNumber: Boolean = false
    ): String? {
        val clean = raw.trim().lowercase()
        if (clean.isEmpty()) return null
        if (unitlessAsNumber) {
            val bare = clean.toFloatOrNull()
            if (bare != null && bare.isFinite()) {
                return "CssLength(${bare}f, CssUnit.NUMBER)"
            }
        }
        if (clean == "auto") return "CssLength.AUTO"
        if (clean == "none") return "CssLength.NONE"
        if (clean == "normal") return "CssLength.NORMAL"
        for ((kw, constExpr) in LENGTH_UNIT_MAP) {
            if (clean == kw) return constExpr
        }
        if (clean == "0" || clean == "0px") return "CssLength.ZERO"
        if (clean == "100%") return "CssLength.PERCENT_100"
        if (clean == "50%") return "CssLength.PERCENT_50"
        if (clean.startsWith("calc(") || clean.startsWith("min(") ||
            clean.startsWith("max(") || clean.startsWith("clamp(")
        ) {
            val calcAstExpr = emitCalcAstExpr(clean, bareNumberIsPx = !unitlessAsNumber) ?: return null
            return "CssLength(0f, CssUnit.PX, $calcAstExpr)"
        }
        for ((suffix, unitEnum) in NUMERIC_UNIT_SUFFIXES) {
            if (clean.endsWith(suffix)) {
                val numStr = clean.removeSuffix(suffix).trim()
                val num = numStr.toFloatOrNull() ?: continue
                return "CssLength(${num}f, $unitEnum)"
            }
        }
        val bare = clean.toFloatOrNull() ?: return null
        return "CssLength(${bare}f, CssUnit.PX)"
    }

    private fun emitAngleExpr(raw: String): String? {
        val clean = raw.trim().lowercase()
        if (clean == "0") return "CssLength(0f, CssUnit.DEG)"
        for ((suffix, unitEnum) in listOf(
            "grad" to "CssUnit.GRAD",
            "turn" to "CssUnit.TURN",
            "deg" to "CssUnit.DEG",
            "rad" to "CssUnit.RAD"
        )) {
            if (clean.endsWith(suffix)) {
                val num = clean.removeSuffix(suffix).trim().toFloatOrNull() ?: return null
                return "CssLength(${num}f, $unitEnum)"
            }
        }
        val bare = clean.toFloatOrNull() ?: return null
        return "CssLength(${bare}f, CssUnit.DEG)"
    }

    private fun emitTimeExpr(raw: String): String? {
        val clean = raw.trim().lowercase()
        return when {
            clean.endsWith("ms") -> {
                val v = clean.removeSuffix("ms").trim().toFloatOrNull() ?: return null
                "CssLength(${v}f, CssUnit.MS)"
            }
            clean.endsWith("s") -> {
                val v = clean.removeSuffix("s").trim().toFloatOrNull() ?: return null
                "CssLength(${v}f, CssUnit.S)"
            }
            clean == "0" -> "CssLength(0f, CssUnit.MS)"
            else -> null
        }
    }

    private fun emitCalcAstExpr(expression: String, bareNumberIsPx: Boolean): String? {
        var pos = 0
        val input = expression.trim()
        fun skipWs() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }
        lateinit var parseExpr: () -> String?
        fun parseNumberToken(): String? {
            val start = pos
            var sawDigit = false
            var sawDot = false
            while (pos < input.length) {
                val c = input[pos]
                when {
                    c.isDigit() -> { sawDigit = true; pos++ }
                    c == '.' && !sawDot -> { sawDot = true; pos++ }
                    else -> break
                }
            }
            if (!sawDigit) return null
            val num = input.substring(start, pos).toFloatOrNull() ?: return null
            if (pos < input.length && input[pos] == '%') {
                pos++
                return "CalcExpression.Literal(CssLength(${num}f, CssUnit.PERCENT))"
            }
            val uStart = pos
            while (pos < input.length && input[pos].isLetter()) pos++
            val rawUnit = input.substring(uStart, pos).lowercase()
            if (rawUnit.isEmpty()) {
                val unit = if (bareNumberIsPx && num == 0f) "CssUnit.PX" else "CssUnit.NUMBER"
                return "CalcExpression.Literal(CssLength(${num}f, $unit))"
            }
            val unitEnum = NUMERIC_UNIT_SUFFIXES.firstOrNull { it.first == rawUnit }?.second ?: return null
            return "CalcExpression.Literal(CssLength(${num}f, $unitEnum))"
        }
        fun parsePrimary(): String? {
            skipWs()
            if (pos >= input.length) return null
            val ch = input[pos]
            if (ch == '(') {
                pos++
                val inner = parseExpr() ?: return null
                skipWs()
                if (pos >= input.length || input[pos] != ')') return null
                pos++
                return inner
            }
            if (ch.isLetter()) {
                val fnStart = pos
                while (pos < input.length && (input[pos].isLetterOrDigit() || input[pos] == '-' || input[pos] == '_')) pos++
                val ident = input.substring(fnStart, pos).lowercase()
                skipWs()
                if (pos >= input.length || input[pos] != '(') {
                    return when (ident) {
                        "pi" -> "CalcExpression.Literal(CssLength(3.1415927f, CssUnit.NUMBER))"
                        "e" -> "CalcExpression.Literal(CssLength(2.7182817f, CssUnit.NUMBER))"
                        else -> null
                    }
                }
                pos++
                val args = mutableListOf<String>()
                while (true) {
                    val arg = parseExpr() ?: return null
                    args.add(arg)
                    skipWs()
                    if (pos >= input.length) return null
                    val sep = input[pos]
                    if (sep == ',') { pos++; continue }
                    if (sep == ')') { pos++; break }
                    return null
                }
                return when (ident) {
                    "calc" -> if (args.size == 1) args[0] else null
                    "min" -> if (args.isNotEmpty()) "CalcExpression.Func(CalcFunctionKind.MIN, listOf(${args.joinToString(", ")}))" else null
                    "max" -> if (args.isNotEmpty()) "CalcExpression.Func(CalcFunctionKind.MAX, listOf(${args.joinToString(", ")}))" else null
                    "clamp" -> if (args.size == 3) "CalcExpression.Func(CalcFunctionKind.CLAMP, listOf(${args.joinToString(", ")}))" else null
                    else -> null
                }
            }
            return parseNumberToken()
        }
        fun parseUnary(): String? {
            skipWs()
            if (pos >= input.length) return null
            return when (input[pos]) {
                '+' -> { pos++; parseUnary() }
                '-' -> {
                    pos++
                    val inner = parseUnary() ?: return null
                    if (inner.startsWith("CalcExpression.Literal(CssLength(")) {
                        val rest = inner.removePrefix("CalcExpression.Literal(CssLength(")
                        val flipped = if (rest.startsWith("-")) rest.drop(1) else "-$rest"
                        "CalcExpression.Literal(CssLength($flipped"
                    } else {
                        "CalcExpression.BinaryOp(CalcOperator.MULTIPLY, CalcExpression.Literal(CssLength(-1.0f, CssUnit.NUMBER)), $inner)"
                    }
                }
                else -> parsePrimary()
            }
        }
        fun parseTerm(): String? {
            var left = parseUnary() ?: return null
            while (true) {
                skipWs()
                if (pos >= input.length) break
                val op = when (input[pos]) {
                    '*' -> "CalcOperator.MULTIPLY"
                    '/' -> "CalcOperator.DIVIDE"
                    else -> break
                }
                pos++
                val right = parseUnary() ?: return null
                left = "CalcExpression.BinaryOp($op, $left, $right)"
            }
            return left
        }
        parseExpr = {
            var left = parseTerm()
            if (left != null) {
                while (true) {
                    skipWs()
                    if (pos >= input.length) break
                    val op = when (input[pos]) {
                        '+' -> "CalcOperator.ADD"
                        '-' -> "CalcOperator.SUBTRACT"
                        else -> break
                    }
                    pos++
                    val right = parseTerm() ?: run { left = null; break }
                    left = "CalcExpression.BinaryOp($op, $left, $right)"
                }
            }
            left
        }
        val ast = parseExpr() ?: return null
        skipWs()
        return if (pos == input.length) ast else null
    }

    private fun emitEdgeLengthsExpr(raw: String): String? {
        val tokens = splitTokensPreservingParens(raw.trim()).map { emitLengthExpr(it) ?: return null }
        return when (tokens.size) {
            1 -> "CssEdgeLengths.all(${tokens[0]})"
            2 -> "CssEdgeLengths(top = ${tokens[0]}, right = ${tokens[1]}, bottom = ${tokens[0]}, left = ${tokens[1]})"
            3 -> "CssEdgeLengths(top = ${tokens[0]}, right = ${tokens[1]}, bottom = ${tokens[2]}, left = ${tokens[1]})"
            4 -> "CssEdgeLengths(top = ${tokens[0]}, right = ${tokens[1]}, bottom = ${tokens[2]}, left = ${tokens[3]})"
            else -> null
        }
    }

    private fun emitCornerRadiiExpr(raw: String): String? {
        val tokens = splitTokensPreservingParens(raw.trim()).map { emitLengthExpr(it) ?: return null }
        return when (tokens.size) {
            1 -> "CssCornerRadii.all(${tokens[0]})"
            2 -> "CssCornerRadii(topLeft = ${tokens[0]}, topRight = ${tokens[1]}, bottomRight = ${tokens[0]}, bottomLeft = ${tokens[1]})"
            3 -> "CssCornerRadii(topLeft = ${tokens[0]}, topRight = ${tokens[1]}, bottomRight = ${tokens[2]}, bottomLeft = ${tokens[1]})"
            4 -> "CssCornerRadii(topLeft = ${tokens[0]}, topRight = ${tokens[1]}, bottomRight = ${tokens[2]}, bottomLeft = ${tokens[3]})"
            else -> null
        }
    }

    private fun emitGradientExpr(raw: String): String? {
        emitLinearGradientExpr(raw)?.let { return it }
        return emitRadialGradientExpr(raw)
    }

    private fun emitLinearGradientExpr(raw: String): String? {
        val clean = raw.trim()
        val lower = clean.lowercase()
        val repeating = lower.startsWith("repeating-linear-gradient(")
        val prefix = if (repeating) "repeating-linear-gradient(" else "linear-gradient("
        if (!lower.startsWith(prefix) || !clean.endsWith(")")) return null
        val inner = clean.substring(prefix.length, clean.length - 1).trim()
        val parts = splitTopLevelCommas(inner)
        if (parts.size < 2) return null
        var angleDeg = 180f
        var startIdx = 0
        val first = parts[0].trim().lowercase()
        if (first.endsWith("deg")) {
            angleDeg = first.removeSuffix("deg").trim().toFloatOrNull() ?: 180f
            startIdx = 1
        } else if (first.endsWith("turn")) {
            angleDeg = (first.removeSuffix("turn").trim().toFloatOrNull() ?: 0.5f) * 360f
            startIdx = 1
        } else if (first.startsWith("to ")) {
            angleDeg = when (first.removePrefix("to ").trim().replace(Regex("\\s+"), " ")) {
                "top" -> 0f
                "top right", "right top" -> 45f
                "right" -> 90f
                "bottom right", "right bottom" -> 135f
                "bottom" -> 180f
                "bottom left", "left bottom" -> 225f
                "left" -> 270f
                "top left", "left top" -> 315f
                else -> 135f
            }
            startIdx = 1
        }
        val stopExprs = emitGradientStopsExprs(parts.subList(startIdx, parts.size))
        if (stopExprs.size < 2) return null
        return "LinearGradient(angleDegrees = ${angleDeg}f, stops = listOf(${stopExprs.joinToString(", ")}), repeating = $repeating)"
    }

    private fun emitRadialGradientExpr(raw: String): String? {
        val clean = raw.trim()
        val lower = clean.lowercase()
        val repeating = lower.startsWith("repeating-radial-gradient(")
        val prefix = if (repeating) "repeating-radial-gradient(" else "radial-gradient("
        if (!lower.startsWith(prefix) || !clean.endsWith(")")) return null
        val inner = clean.substring(prefix.length, clean.length - 1).trim()
        val parts = splitTopLevelCommas(inner)
        if (parts.size < 2) return null
        val firstLower = parts[0].trim().lowercase()
        val hasShapeOrAt = firstLower.contains("circle") || firstLower.contains("ellipse") || firstLower.contains(" at ")
        val shape = if (hasShapeOrAt && firstLower.contains("circle")) "RadialGradientShape.CIRCLE" else "RadialGradientShape.ELLIPSE"
        val stopParts = if (hasShapeOrAt) parts.drop(1) else parts
        val stopExprs = emitGradientStopsExprs(stopParts)
        if (stopExprs.size < 2) return null
        return "RadialGradient(shape = $shape, stops = listOf(${stopExprs.joinToString(", ")}), repeating = $repeating)"
    }

    private fun emitGradientStopsExprs(parts: List<String>): List<String> {
        val stopExprs = mutableListOf<String>()
        val stopCount = parts.size
        for ((i, stopRaw) in parts.withIndex()) {
            val tokens = splitTokensPreservingParens(stopRaw.trim())
            if (tokens.isEmpty()) continue
            val colorExpr = emitColorExpr(tokens[0]) ?: continue
            val pos = if (tokens.size > 1 && tokens[1].endsWith("%")) {
                (tokens[1].removeSuffix("%").toFloatOrNull() ?: 0f) / 100f
            } else {
                if (stopCount <= 1) 0f else i.toFloat() / (stopCount - 1).toFloat()
            }
            stopExprs.add("GradientStop($colorExpr, ${pos}f)")
        }
        return stopExprs
    }

    private fun emitShadowListExpr(raw: String): String? {
        val clean = raw.trim()
        if (clean.equals("none", ignoreCase = true)) return "CssShadowList.NONE"
        val shadowParts = splitTopLevelCommas(clean)
        val shadowExprs = mutableListOf<String>()
        for (part in shadowParts) {
            emitSingleShadowExpr(part.trim())?.let { shadowExprs.add(it) }
        }
        if (shadowExprs.isEmpty()) return null
        return "CssShadowList(listOf(${shadowExprs.joinToString(", ")}), false)"
    }

    private fun emitSingleShadowExpr(part: String): String? {
        val tokens = splitTokensPreservingParens(part)
        var inset = false
        var colorExpr = "RgbaColor(0, 0, 0, 128)"
        val lengths = mutableListOf<String>()
        for (tok in tokens) {
            if (tok.equals("inset", ignoreCase = true)) {
                inset = true
                continue
            }
            val col = emitColorExpr(tok)
            if (col != null) {
                colorExpr = col
                continue
            }
            val len = emitLengthExpr(tok)
            if (len != null) {
                lengths.add(len)
            }
        }
        if (lengths.size < 2) return null
        val ox = lengths[0]
        val oy = lengths[1]
        val blur = lengths.getOrNull(2) ?: "CssLength.ZERO"
        val spread = lengths.getOrNull(3) ?: "CssLength.ZERO"
        return "CssShadow(offsetX = $ox, offsetY = $oy, blurRadius = $blur, spreadRadius = $spread, color = $colorExpr, inset = $inset)"
    }

    private fun emitFilterExpr(raw: String): String? {
        val clean = raw.trim()
        if (clean.equals("none", ignoreCase = true)) return "CssFilter.NONE"
        val tokens = splitTokensPreservingParens(clean)
        var blur: String? = null
        var brightness: String? = null
        var contrast: String? = null
        var grayscale: String? = null
        var hueRotate: String? = null
        var invert: String? = null
        var opacity: String? = null
        var saturate: String? = null
        var sepia: String? = null
        var dropShadow: String? = null
        var matchedAny = false

        fun parseFactor(arg: String): String? {
            val t = arg.trim()
            return if (t.endsWith("%")) {
                t.removeSuffix("%").trim().toFloatOrNull()?.div(100f)?.let { "${it}f" }
            } else {
                t.toFloatOrNull()?.let { "${it}f" }
            }
        }

        for (tok in tokens) {
            val openIdx = tok.indexOf('(')
            if (openIdx <= 0 || !tok.endsWith(")")) continue
            val fn = tok.substring(0, openIdx).trim().lowercase()
            val arg = tok.substring(openIdx + 1, tok.length - 1).trim()
            when (fn) {
                "blur" -> emitLengthExpr(arg)?.let { blur = it; matchedAny = true }
                "brightness" -> parseFactor(arg)?.let { brightness = it; matchedAny = true }
                "contrast" -> parseFactor(arg)?.let { contrast = it; matchedAny = true }
                "grayscale" -> parseFactor(arg)?.let { grayscale = it; matchedAny = true }
                "hue-rotate" -> emitAngleExpr(arg)?.let { hueRotate = it; matchedAny = true }
                "invert" -> parseFactor(arg)?.let { invert = it; matchedAny = true }
                "opacity" -> parseFactor(arg)?.let { opacity = it; matchedAny = true }
                "saturate" -> parseFactor(arg)?.let { saturate = it; matchedAny = true }
                "sepia" -> parseFactor(arg)?.let { sepia = it; matchedAny = true }
                "drop-shadow" -> emitSingleShadowExpr(arg)?.let { dropShadow = it; matchedAny = true }
            }
        }
        if (!matchedAny) return null
        return "CssFilter(blur = ${blur ?: "null"}, brightness = ${brightness ?: "null"}, contrast = ${contrast ?: "null"}, grayscale = ${grayscale ?: "null"}, hueRotate = ${hueRotate ?: "null"}, invert = ${invert ?: "null"}, opacity = ${opacity ?: "null"}, saturate = ${saturate ?: "null"}, sepia = ${sepia ?: "null"}, dropShadow = ${dropShadow ?: "null"}, isNone = false)"
    }

    private fun emitFontFamilyExpr(raw: String): String? {
        val tokens = splitTopLevelCommas(raw.trim()).map {
            it.trim().removeSurrounding("\"").removeSurrounding("'").trim()
        }.filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null
        fun toGenericEnum(s: String): String? = when (s.lowercase()) {
            "sans-serif" -> "CssGenericFontFamily.SANS_SERIF"
            "serif" -> "CssGenericFontFamily.SERIF"
            "monospace" -> "CssGenericFontFamily.MONOSPACE"
            "system-ui", "-apple-system", "blinkmacsystemfont" -> "CssGenericFontFamily.SYSTEM_UI"
            "cursive" -> "CssGenericFontFamily.CURSIVE"
            "fantasy" -> "CssGenericFontFamily.FANTASY"
            else -> null
        }
        val first = tokens.first()
        val firstGen = toGenericEnum(first)
        val fallbacks = tokens.drop(1).mapNotNull(::toGenericEnum)
        val fbExpr = if (fallbacks.isEmpty()) "emptyList()" else "listOf(${fallbacks.joinToString(", ")})"
        return if (firstGen != null) {
            "CssFontFamily(resourceId = null, genericFamily = $firstGen, familyName = null, fallbacks = $fbExpr)"
        } else {
            "CssFontFamily(resourceId = null, genericFamily = null, familyName = ${escapeKotlinString(first)}, fallbacks = $fbExpr)"
        }
    }

    private fun emitCustomCursorExpr(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        val fallbackCursor = emitCursorEnum(clean.substringAfterLast(',', "")) ?: "CssCursor.AUTO"
        val primary = if (clean.contains(',')) clean.substringBeforeLast(',').trim() else clean
        val urlMatch = Regex("""url\(\s*(['"]?)([^'")]+)\1\s*\)(.*)""", RegexOption.IGNORE_CASE).find(primary)
        if (urlMatch != null) {
            val extractedUrl = urlMatch.groupValues[2].trim()
            val coords = urlMatch.groupValues[3].trim().split(Regex("\\s+")).mapNotNull { it.toIntOrNull() }
            val hotX = coords.getOrElse(0) { 0 }
            val hotY = coords.getOrElse(1) { 0 }
            return "CssCustomCursor(resourceId = null, imageBuffer = null, svgMarkup = null, urlOrPath = ${escapeKotlinString(extractedUrl)}, widthPx = 32, heightPx = 32, hotspotX = $hotX, hotspotY = $hotY, fallback = $fallbackCursor)"
        }
        if (primary.startsWith("@drawable/") || primary.startsWith("res://drawable/")) {
            val toks = primary.split(Regex("\\s+"))
            val ref = toks[0]
            val hotX = toks.getOrNull(1)?.toIntOrNull() ?: 0
            val hotY = toks.getOrNull(2)?.toIntOrNull() ?: 0
            return "CssCustomCursor(resourceId = null, imageBuffer = null, svgMarkup = null, urlOrPath = ${escapeKotlinString(ref)}, widthPx = 32, heightPx = 32, hotspotX = $hotX, hotspotY = $hotY, fallback = $fallbackCursor)"
        }
        return null
    }

    private fun emitBackgroundSizeExpr(raw: String): String? {
        val clean = raw.trim().lowercase()
        return when (clean) {
            "auto" -> "CssBackgroundSize(keyword = CssBackgroundSizeKeyword.AUTO)"
            "cover" -> "CssBackgroundSize(keyword = CssBackgroundSizeKeyword.COVER)"
            "contain" -> "CssBackgroundSize(keyword = CssBackgroundSizeKeyword.CONTAIN)"
            else -> {
                val toks = splitTokensPreservingParens(raw.trim())
                if (toks.isEmpty()) return null
                val w = emitLengthExpr(toks[0]) ?: return null
                val h = toks.getOrNull(1)?.let { emitLengthExpr(it) }
                "CssBackgroundSize(keyword = null, width = $w, height = ${h ?: "null"})"
            }
        }
    }

    private fun emitBackgroundPositionExpr(raw: String): String? {
        val tokens = splitTokensPreservingParens(raw.trim())
        if (tokens.isEmpty()) return null
        fun edgeEnum(tok: String): String? = when (tok.trim().lowercase()) {
            "left" -> "CssPositionEdge.LEFT"
            "center" -> "CssPositionEdge.CENTER"
            "right" -> "CssPositionEdge.RIGHT"
            "top" -> "CssPositionEdge.TOP"
            "bottom" -> "CssPositionEdge.BOTTOM"
            else -> null
        }
        if (tokens.size == 1) {
            val edge = edgeEnum(tokens[0])
            if (edge != null) {
                return if (edge == "CssPositionEdge.TOP" || edge == "CssPositionEdge.BOTTOM") {
                    "CssBackgroundPosition(CssPositionEdge.CENTER, $edge)"
                } else {
                    "CssBackgroundPosition($edge, CssPositionEdge.CENTER)"
                }
            }
            val len = emitLengthExpr(tokens[0]) ?: return null
            return "CssBackgroundPosition(CssPositionEdge.LEFT, CssPositionEdge.TOP, $len, CssLength.PERCENT_50)"
        }
        if (tokens.size == 2) {
            val e0 = edgeEnum(tokens[0])
            val e1 = edgeEnum(tokens[1])
            if (e0 != null && e1 != null) {
                return if (e0 == "CssPositionEdge.TOP" || e0 == "CssPositionEdge.BOTTOM") {
                    "CssBackgroundPosition($e1, $e0)"
                } else {
                    "CssBackgroundPosition($e0, $e1)"
                }
            }
            val l0 = emitLengthExpr(tokens[0])
            val l1 = emitLengthExpr(tokens[1])
            if (l0 != null && l1 != null) {
                return "CssBackgroundPosition(CssPositionEdge.LEFT, CssPositionEdge.TOP, $l0, $l1)"
            }
            if (e0 != null && l1 != null) {
                return "CssBackgroundPosition($e0, CssPositionEdge.TOP, null, $l1)"
            }
            if (l0 != null && e1 != null) {
                return "CssBackgroundPosition(CssPositionEdge.LEFT, $e1, $l0, null)"
            }
        }
        if (tokens.size >= 4) {
            val hEdge = edgeEnum(tokens[0]) ?: "CssPositionEdge.LEFT"
            val hOff = emitLengthExpr(tokens[1]) ?: "null"
            val vEdge = edgeEnum(tokens[2]) ?: "CssPositionEdge.TOP"
            val vOff = emitLengthExpr(tokens[3]) ?: "null"
            return "CssBackgroundPosition($hEdge, $vEdge, $hOff, $vOff)"
        }
        return "CssBackgroundPosition.CENTER"
    }

    private fun emitTransformExpr(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        if (clean.equals("none", ignoreCase = true)) return "CssTransform.IDENTITY"
        val ops = mutableListOf<String>()
        var idx = 0
        while (idx < clean.length) {
            while (idx < clean.length && clean[idx].isWhitespace()) idx++
            if (idx >= clean.length) break
            val nameStart = idx
            while (idx < clean.length && (clean[idx].isLetterOrDigit() || clean[idx] == '-' || clean[idx] == '_')) idx++
            if (idx == nameStart) return null
            val fn = clean.substring(nameStart, idx).lowercase()
            while (idx < clean.length && clean[idx].isWhitespace()) idx++
            if (idx >= clean.length || clean[idx] != '(') return null
            idx++
            val argStart = idx
            var depth = 1
            while (idx < clean.length && depth > 0) {
                when (clean[idx]) {
                    '(' -> depth++
                    ')' -> depth--
                }
                idx++
            }
            if (depth != 0) return null
            val args = splitTopLevelCommas(clean.substring(argStart, idx - 1))
            when (fn) {
                "translate", "translate3d" -> {
                    val x = args.getOrNull(0)?.let { emitLengthExpr(it) } ?: return null
                    val y = if (args.size >= 2) (emitLengthExpr(args[1]) ?: return null) else "CssLength.ZERO"
                    ops.add("CssTransformOp.Translate($x, $y)")
                }
                "translatex" -> {
                    val x = args.getOrNull(0)?.let { emitLengthExpr(it) } ?: return null
                    ops.add("CssTransformOp.Translate($x, CssLength.ZERO)")
                }
                "translatey" -> {
                    val y = args.getOrNull(0)?.let { emitLengthExpr(it) } ?: return null
                    ops.add("CssTransformOp.Translate(CssLength.ZERO, $y)")
                }
                "scale", "scale3d" -> {
                    val sx = args.getOrNull(0)?.toFloatOrNull() ?: return null
                    val sy = if (args.size >= 2) (args[1].toFloatOrNull() ?: return null) else sx
                    ops.add("CssTransformOp.Scale(${sx}f, ${sy}f)")
                }
                "scalex" -> {
                    val sx = args.getOrNull(0)?.toFloatOrNull() ?: return null
                    ops.add("CssTransformOp.Scale(${sx}f, 1.0f)")
                }
                "scaley" -> {
                    val sy = args.getOrNull(0)?.toFloatOrNull() ?: return null
                    ops.add("CssTransformOp.Scale(1.0f, ${sy}f)")
                }
                "rotate", "rotatez" -> {
                    val angle = args.getOrNull(0)?.let { emitAngleExpr(it) } ?: return null
                    ops.add("CssTransformOp.Rotate($angle)")
                }
                "skew" -> {
                    val x = args.getOrNull(0)?.let { emitAngleExpr(it) } ?: return null
                    val y = if (args.size >= 2) (emitAngleExpr(args[1]) ?: return null) else "CssLength(0.0f, CssUnit.DEG)"
                    ops.add("CssTransformOp.Skew($x, $y)")
                }
                "skewx" -> {
                    val x = args.getOrNull(0)?.let { emitAngleExpr(it) } ?: return null
                    ops.add("CssTransformOp.Skew($x, CssLength(0.0f, CssUnit.DEG))")
                }
                "skewy" -> {
                    val y = args.getOrNull(0)?.let { emitAngleExpr(it) } ?: return null
                    ops.add("CssTransformOp.Skew(CssLength(0.0f, CssUnit.DEG), $y)")
                }
                "matrix" -> {
                    if (args.size < 6) return null
                    val nums = (0 until 6).map { args[it].toFloatOrNull() ?: return null }
                    ops.add("CssTransformOp.Matrix(${nums.joinToString(", ") { "${it}f" }})")
                }
                else -> return null
            }
        }
        return if (ops.isEmpty()) null else "CssTransform(listOf(${ops.joinToString(", ")}))"
    }

    private fun emitTimingFunctionExpr(raw: String): String? {
        val lower = raw.trim().lowercase()
        return when {
            lower == "linear" -> "CssTimingFunction.LINEAR"
            lower == "ease" -> "CssTimingFunction.EASE"
            lower == "ease-in" -> "CssTimingFunction.EASE_IN"
            lower == "ease-out" -> "CssTimingFunction.EASE_OUT"
            lower == "ease-in-out" -> "CssTimingFunction.EASE_IN_OUT"
            lower.startsWith("cubic-bezier(") && lower.endsWith(")") -> {
                val args = lower.substring("cubic-bezier(".length, lower.length - 1)
                    .split(',').mapNotNull { it.trim().toFloatOrNull() }
                if (args.size == 4) {
                    "CssTimingFunction(${args[0]}f, ${args[1]}f, ${args[2]}f, ${args[3]}f, false)"
                } else {
                    "CssTimingFunction.EASE"
                }
            }
            else -> null
        }
    }

    private fun cssPropEnumName(cssName: String): String? = when (cssName.trim().lowercase()) {
        "background-color" -> "BACKGROUND_COLOR"
        "background-image" -> "BACKGROUND_IMAGE"
        "background-size" -> "BACKGROUND_SIZE"
        "background-position" -> "BACKGROUND_POSITION"
        "background-repeat" -> "BACKGROUND_REPEAT"
        "background-attachment" -> "BACKGROUND_ATTACHMENT"
        "background-clip" -> "BACKGROUND_CLIP"
        "background-origin" -> "BACKGROUND_ORIGIN"
        "color" -> "COLOR"
        "accent-color" -> "ACCENT_COLOR"
        "opacity" -> "OPACITY"
        "display" -> "DISPLAY"
        "visibility" -> "VISIBILITY"
        "position" -> "POSITION"
        "top" -> "TOP"
        "right" -> "RIGHT"
        "bottom" -> "BOTTOM"
        "left" -> "LEFT"
        "width" -> "WIDTH"
        "height" -> "HEIGHT"
        "min-width" -> "MIN_WIDTH"
        "min-height" -> "MIN_HEIGHT"
        "max-width" -> "MAX_WIDTH"
        "max-height" -> "MAX_HEIGHT"
        "margin" -> "MARGIN"
        "margin-top" -> "MARGIN_TOP"
        "margin-right" -> "MARGIN_RIGHT"
        "margin-bottom" -> "MARGIN_BOTTOM"
        "margin-left" -> "MARGIN_LEFT"
        "padding" -> "PADDING"
        "padding-top" -> "PADDING_TOP"
        "padding-right" -> "PADDING_RIGHT"
        "padding-bottom" -> "PADDING_BOTTOM"
        "padding-left" -> "PADDING_LEFT"
        "border-width" -> "BORDER_WIDTH"
        "border-top-width" -> "BORDER_TOP_WIDTH"
        "border-right-width" -> "BORDER_RIGHT_WIDTH"
        "border-bottom-width" -> "BORDER_BOTTOM_WIDTH"
        "border-left-width" -> "BORDER_LEFT_WIDTH"
        "border-style" -> "BORDER_STYLE"
        "border-color" -> "BORDER_COLOR"
        "border-radius" -> "BORDER_RADIUS"
        "outline-color" -> "OUTLINE_COLOR"
        "outline-width" -> "OUTLINE_WIDTH"
        "outline-offset" -> "OUTLINE_OFFSET"
        "box-shadow" -> "BOX_SHADOW"
        "text-shadow" -> "TEXT_SHADOW"
        "font-size" -> "FONT_SIZE"
        "line-height" -> "LINE_HEIGHT"
        "letter-spacing" -> "LETTER_SPACING"
        "flex-grow" -> "FLEX_GROW"
        "flex-shrink" -> "FLEX_SHRINK"
        "flex-basis" -> "FLEX_BASIS"
        "gap" -> "GAP"
        "row-gap" -> "ROW_GAP"
        "column-gap" -> "COLUMN_GAP"
        "z-index" -> "Z_INDEX"
        "transform" -> "TRANSFORM"
        "transform-origin" -> "TRANSFORM_ORIGIN"
        "filter" -> "FILTER"
        "backdrop-filter" -> "BACKDROP_FILTER"
        "background" -> "BACKGROUND"
        "border" -> "BORDER"
        else -> null
    }

    private fun emitTransitionPropertyExpr(raw: String): String? {
        val lower = raw.trim().lowercase()
        return when (lower) {
            "all" -> "CssTransitionProperty.All"
            "none" -> "CssTransitionProperty.None"
            else -> cssPropEnumName(lower)?.let { "CssTransitionProperty.Property(CssProperty.$it)" }
        }
    }

    private fun emitTransitionsExpr(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty() || clean.equals("none", ignoreCase = true)) return null
        val specs = mutableListOf<String>()
        for (seg in splitTopLevelCommas(clean)) {
            val tokens = splitTokensPreservingParens(seg.trim())
            var propExpr = "CssTransitionProperty.All"
            var durationExpr: String? = null
            var delayExpr = "CssLength(0.0f, CssUnit.MS)"
            var timingExpr = "CssTimingFunction.EASE"
            for (tok in tokens) {
                val timeExpr = emitTimeExpr(tok)
                if (timeExpr != null) {
                    if (durationExpr == null) durationExpr = timeExpr else delayExpr = timeExpr
                    continue
                }
                val tf = emitTimingFunctionExpr(tok)
                if (tf != null) {
                    timingExpr = tf
                    continue
                }
                emitTransitionPropertyExpr(tok)?.let { propExpr = it }
            }
            val dur = durationExpr ?: continue
            specs.add("CssTransitionSpec($propExpr, $dur, $timingExpr, $delayExpr)")
        }
        return if (specs.isEmpty()) null else "listOf(${specs.joinToString(", ")})"
    }

    private fun emitTransitionPropertiesExpr(raw: String): String? {
        val list = splitTopLevelCommas(raw.trim()).mapNotNull { emitTransitionPropertyExpr(it) }
        return if (list.isEmpty()) null else "listOf(${list.joinToString(", ")})"
    }

    private fun emitTimeListExpr(raw: String): String? {
        val list = splitTopLevelCommas(raw.trim()).mapNotNull { emitTimeExpr(it) }
        return if (list.isEmpty()) null else "listOf(${list.joinToString(", ")})"
    }

    private fun emitTimingListExpr(raw: String): String? {
        val list = splitTopLevelCommas(raw.trim()).mapNotNull { emitTimingFunctionExpr(it) }
        return if (list.isEmpty()) null else "listOf(${list.joinToString(", ")})"
    }

    private fun emitAnimationsExpr(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty() || clean.equals("none", ignoreCase = true)) return null
        val specs = mutableListOf<String>()
        for (seg in splitTopLevelCommas(clean)) {
            val tokens = splitTokensPreservingParens(seg.trim())
            var name: String? = null
            var durExpr: String? = null
            var delayExpr = "CssLength(0.0f, CssUnit.MS)"
            var timingExpr = "CssTimingFunction.EASE"
            var iterExpr = "CssIterationCount.ONCE"
            var dirExpr = "CssAnimationDirection.NORMAL"
            var fillExpr = "CssAnimationFillMode.NONE"
            var playExpr = "CssAnimationPlayState.RUNNING"
            var durMatched = false
            var delayMatched = false
            var timingMatched = false
            var countMatched = false
            var dirMatched = false
            var fillMatched = false
            var playMatched = false

            for (tok in tokens) {
                val lower = tok.lowercase()
                val timeExpr = emitTimeExpr(tok)
                when {
                    !durMatched && timeExpr != null -> { durExpr = timeExpr; durMatched = true }
                    !delayMatched && timeExpr != null -> { delayExpr = timeExpr; delayMatched = true }
                    !timingMatched && emitTimingFunctionExpr(tok) != null -> {
                        timingExpr = emitTimingFunctionExpr(tok)!!; timingMatched = true
                    }
                    !countMatched && lower == "infinite" -> { iterExpr = "CssIterationCount.Infinite"; countMatched = true }
                    !countMatched && lower.toFloatOrNull()?.let { it >= 0f } == true -> {
                        iterExpr = "CssIterationCount.Finite(${lower.toFloat()}f)"; countMatched = true
                    }
                    !dirMatched && lower in setOf("normal", "reverse", "alternate", "alternate-reverse") -> {
                        dirExpr = when (lower) {
                            "reverse" -> "CssAnimationDirection.REVERSE"
                            "alternate" -> "CssAnimationDirection.ALTERNATE"
                            "alternate-reverse" -> "CssAnimationDirection.ALTERNATE_REVERSE"
                            else -> "CssAnimationDirection.NORMAL"
                        }
                        dirMatched = true
                    }
                    !fillMatched && lower in setOf("forwards", "backwards", "both") -> {
                        fillExpr = when (lower) {
                            "forwards" -> "CssAnimationFillMode.FORWARDS"
                            "backwards" -> "CssAnimationFillMode.BACKWARDS"
                            else -> "CssAnimationFillMode.BOTH"
                        }
                        fillMatched = true
                    }
                    !playMatched && (lower == "running" || lower == "paused") -> {
                        playExpr = if (lower == "paused") "CssAnimationPlayState.PAUSED" else "CssAnimationPlayState.RUNNING"
                        playMatched = true
                    }
                    lower == "none" -> {
                        if (!fillMatched) { fillExpr = "CssAnimationFillMode.NONE"; fillMatched = true }
                        else if (name == null) name = ""
                    }
                    name == null -> name = tok
                }
            }
            val resolvedName = name?.takeIf { it.isNotEmpty() && !it.equals("none", ignoreCase = true) } ?: continue
            specs.add(
                "CssAnimationSpec(name = ${escapeKotlinString(resolvedName)}, duration = ${durExpr ?: "CssLength(0.0f, CssUnit.MS)"}, timingFunction = $timingExpr, delay = $delayExpr, iterationCount = $iterExpr, direction = $dirExpr, fillMode = $fillExpr, playState = $playExpr)"
            )
        }
        return if (specs.isEmpty()) null else "listOf(${specs.joinToString(", ")})"
    }

    private fun emitAnimationNamesExpr(raw: String): String? {
        val list = splitTopLevelCommas(raw.trim()).map { it.trim() }.filter { it.isNotEmpty() }
        return if (list.isEmpty()) null else "listOf(${list.joinToString(", ") { escapeKotlinString(it) }})"
    }

    private fun emitIterationCountsExpr(raw: String): String? {
        val list = splitTopLevelCommas(raw.trim()).mapNotNull { tok ->
            val lower = tok.trim().lowercase()
            when {
                lower == "infinite" -> "CssIterationCount.Infinite"
                else -> lower.toFloatOrNull()?.takeIf { it >= 0f }?.let { "CssIterationCount.Finite(${it}f)" }
            }
        }
        return if (list.isEmpty()) null else "listOf(${list.joinToString(", ")})"
    }

    private fun emitAnimationEnumListExpr(raw: String, mapping: Map<String, String>): String? {
        val list = splitTopLevelCommas(raw.trim()).mapNotNull { mapping[it.trim().lowercase()] }
        return if (list.isEmpty()) null else "listOf(${list.joinToString(", ")})"
    }

    private fun emitAspectRatioExpr(raw: String): String? {
        val clean = raw.trim().lowercase()
        if (clean.isEmpty()) return null
        if (clean == "auto") return "CssAspectRatio(1.0f, 1.0f, true)"
        if ('/' in clean) {
            val parts = clean.split('/')
            val w = parts.getOrNull(0)?.trim()?.toFloatOrNull() ?: return null
            val h = parts.getOrNull(1)?.trim()?.toFloatOrNull() ?: return null
            if (w > 0f && h > 0f) return "CssAspectRatio(${w}f, ${h}f, false)"
            return null
        }
        val num = clean.toFloatOrNull()?.takeIf { it > 0f } ?: return null
        return "CssAspectRatio(${num}f, 1.0f, false)"
    }

    private fun emitGridTrackSizeExpr(raw: String): String? {
        val clean = raw.trim()
        val lower = clean.lowercase()
        if (lower.startsWith("minmax(") && clean.endsWith(")")) {
            val inner = clean.substring("minmax(".length, clean.length - 1)
            val parts = splitTopLevelCommas(inner)
            if (parts.size == 2) {
                val minE = emitLengthExpr(parts[0]) ?: return null
                val maxE = emitLengthExpr(parts[1]) ?: return null
                return "CssGridTrackSize.MinMax($minE, $maxE)"
            }
            return null
        }
        if (lower.startsWith("fit-content(") && clean.endsWith(")")) {
            val inner = clean.substring("fit-content(".length, clean.length - 1).trim()
            val lim = emitLengthExpr(inner) ?: return null
            return "CssGridTrackSize.FitContent($lim)"
        }
        if (lower.startsWith("repeat(") && clean.endsWith(")")) {
            val inner = clean.substring("repeat(".length, clean.length - 1)
            val parts = splitTopLevelCommas(inner)
            if (parts.size == 2) {
                val rcExpr = when (val c = parts[0].trim().lowercase()) {
                    "auto-fill" -> "CssGridRepeatCount.AutoFill"
                    "auto-fit" -> "CssGridRepeatCount.AutoFit"
                    else -> c.toIntOrNull()?.takeIf { it > 0 }?.let { "CssGridRepeatCount.Fixed($it)" } ?: return null
                }
                val trackExprs = splitTokensPreservingParens(parts[1].trim()).map { emitGridTrackSizeExpr(it) ?: return null }
                return "CssGridTrackSize.Repeat($rcExpr, listOf(${trackExprs.joinToString(", ")}))"
            }
            return null
        }
        val len = emitLengthExpr(clean) ?: return null
        return "CssGridTrackSize.Fixed($len)"
    }

    private fun emitGridTrackListExpr(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        if (clean.equals("none", ignoreCase = true)) return "CssGridTrackList.NONE"
        val tracks = splitTokensPreservingParens(clean).map { emitGridTrackSizeExpr(it) ?: return null }
        return if (tracks.isEmpty()) null else "CssGridTrackList(listOf(${tracks.joinToString(", ")}), false)"
    }

    private fun emitGridLineExpr(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        if (clean.equals("auto", ignoreCase = true)) return "CssGridLine.Auto"
        clean.toIntOrNull()?.let { return "CssGridLine.Index($it)" }
        val toks = splitTokensPreservingParens(clean)
        if (toks.isNotEmpty() && toks[0].equals("span", ignoreCase = true)) {
            val count = toks.getOrNull(1)?.toIntOrNull() ?: 1
            val nameExpr = toks.getOrNull(2)?.let { escapeKotlinString(it) } ?: "null"
            return "CssGridLine.Span($count, $nameExpr)"
        }
        if (toks.size == 2 && toks[1].toIntOrNull() != null) {
            return "CssGridLine.Named(${escapeKotlinString(toks[0])}, ${toks[1].toInt()})"
        }
        return "CssGridLine.Named(${escapeKotlinString(toks.first())}, null)"
    }

    private fun emitGridPlacementExpr(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        val slash = clean.indexOf('/')
        return if (slash < 0) {
            val start = emitGridLineExpr(clean) ?: return null
            "CssGridPlacement($start, null)"
        } else {
            val start = emitGridLineExpr(clean.substring(0, slash)) ?: return null
            val end = emitGridLineExpr(clean.substring(slash + 1)) ?: return null
            "CssGridPlacement($start, $end)"
        }
    }

    private fun emitGridAreaExpr(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        val parts = clean.split('/').map { it.trim() }
        return if (parts.size == 1 && parts[0].toIntOrNull() == null && !parts[0].equals("auto", ignoreCase = true)) {
            "CssGridArea.Named(${escapeKotlinString(parts[0])})"
        } else {
            val rs = emitGridLineExpr(parts[0]) ?: return null
            val cs = parts.getOrNull(1)?.let { emitGridLineExpr(it) } ?: "null"
            val re = parts.getOrNull(2)?.let { emitGridLineExpr(it) } ?: "null"
            val ce = parts.getOrNull(3)?.let { emitGridLineExpr(it) } ?: "null"
            "CssGridArea.Lines($rs, $cs, $re, $ce)"
        }
    }

    private fun emitGridTemplateAreasExpr(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        if (clean.equals("none", ignoreCase = true)) return "CssGridTemplateAreas.NONE"
        val rowMatches = Regex("""["']([^"']+)["']""").findAll(clean).toList()
        if (rowMatches.isEmpty()) return null
        val rows = rowMatches.map { m ->
            val cells = m.groupValues[1].trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.map { cell ->
                if (cell.all { it == '.' }) "null" else escapeKotlinString(cell)
            }
            "listOf(${cells.joinToString(", ")})"
        }
        return "CssGridTemplateAreas(listOf(${rows.joinToString(", ")}), false)"
    }

    private fun emitContentValueExpr(raw: String): String? {
        val clean = raw.trim()
        return when {
            clean.equals("normal", ignoreCase = true) -> "CssContentValue.Normal"
            clean.equals("none", ignoreCase = true) -> "CssContentValue.None"
            (clean.startsWith("\"") && clean.endsWith("\"")) || (clean.startsWith("'") && clean.endsWith("'")) -> {
                "CssContentValue.Text(${escapeKotlinString(clean.substring(1, clean.length - 1))})"
            }
            clean.lowercase().startsWith("attr(") && clean.endsWith(")") -> {
                val attrName = clean.substring(5, clean.length - 1).trim()
                "CssContentValue.Attr(${escapeKotlinString(attrName)})"
            }
            clean.lowercase().startsWith("counter(") && clean.endsWith(")") -> {
                val parts = clean.substring(8, clean.length - 1).split(',')
                val cName = parts[0].trim()
                val styleExpr = parts.getOrNull(1)?.let { emitListStyleTypeEnum(it) } ?: "null"
                "CssContentValue.Counter(${escapeKotlinString(cName)}, $styleExpr)"
            }
            else -> null
        }
    }

    private fun emitDisplayEnum(v: String): String? = when (v.trim().lowercase()) {
        "none" -> "CssDisplay.NONE"
        "block" -> "CssDisplay.BLOCK"
        "inline" -> "CssDisplay.INLINE"
        "inline-block" -> "CssDisplay.INLINE_BLOCK"
        "flex" -> "CssDisplay.FLEX"
        "inline-flex" -> "CssDisplay.INLINE_FLEX"
        "grid" -> "CssDisplay.GRID"
        "inline-grid" -> "CssDisplay.INLINE_GRID"
        "contents" -> "CssDisplay.CONTENTS"
        "table" -> "CssDisplay.TABLE"
        "table-row" -> "CssDisplay.TABLE_ROW"
        "table-cell" -> "CssDisplay.TABLE_CELL"
        else -> null
    }

    private fun emitVisibilityEnum(v: String): String? = when (v.trim().lowercase()) {
        "visible" -> "CssVisibility.VISIBLE"
        "hidden" -> "CssVisibility.HIDDEN"
        "collapse" -> "CssVisibility.COLLAPSE"
        else -> null
    }

    private fun emitPositionEnum(v: String): String? = when (v.trim().lowercase()) {
        "static" -> "CssPosition.STATIC"
        "relative" -> "CssPosition.RELATIVE"
        "absolute" -> "CssPosition.ABSOLUTE"
        "fixed" -> "CssPosition.FIXED"
        "sticky" -> "CssPosition.STICKY"
        else -> null
    }

    private fun emitBoxSizingEnum(v: String): String? = when (v.trim().lowercase()) {
        "border-box" -> "CssBoxSizing.BORDER_BOX"
        "content-box" -> "CssBoxSizing.CONTENT_BOX"
        else -> null
    }

    private fun emitBorderStyleEnum(v: String): String? = when (v.trim().lowercase()) {
        "none" -> "CssBorderStyle.NONE"
        "solid" -> "CssBorderStyle.SOLID"
        "dashed" -> "CssBorderStyle.DASHED"
        "dotted" -> "CssBorderStyle.DOTTED"
        "double" -> "CssBorderStyle.DOUBLE"
        "groove" -> "CssBorderStyle.GROOVE"
        "ridge" -> "CssBorderStyle.RIDGE"
        "inset" -> "CssBorderStyle.INSET"
        "outset" -> "CssBorderStyle.OUTSET"
        "hidden" -> "CssBorderStyle.HIDDEN"
        else -> null
    }

    private fun emitFontWeightStmt(out: MutableList<String>, v: String, isImp: Boolean) {
        val num = when (v.trim().lowercase()) {
            "normal" -> 400
            "bold" -> 700
            "lighter" -> 300
            "bolder" -> 800
            else -> v.trim().toIntOrNull()
        } ?: return
        val enumName = when (num) {
            300 -> "FontWeight.LIGHT"
            400 -> "FontWeight.NORMAL"
            500 -> "FontWeight.MEDIUM"
            600 -> "FontWeight.SEMIBOLD"
            700 -> "FontWeight.BOLD"
            else -> null
        }
        if (enumName != null) {
            assignPropStmt(out, "fontWeight", enumName, "FONT_WEIGHT", isImp)
        } else {
            assignPropStmt(out, "fontWeightNumeric", num.toString(), "FONT_WEIGHT", isImp)
        }
    }

    private fun emitFontStyleEnum(v: String): String? = when (v.trim().lowercase()) {
        "normal" -> "CssFontStyle.NORMAL"
        "italic" -> "CssFontStyle.ITALIC"
        "oblique" -> "CssFontStyle.OBLIQUE"
        else -> null
    }

    private fun emitTextAlignEnum(v: String): String? = when (v.trim().lowercase()) {
        "left", "start" -> "TextAlignment.START"
        "center" -> "TextAlignment.CENTER"
        "right", "end" -> "TextAlignment.END"
        "justify" -> "TextAlignment.JUSTIFY"
        else -> null
    }

    private fun emitTextTransformEnum(v: String): String? = when (v.trim().lowercase()) {
        "none" -> "TextTransform.NONE"
        "lowercase" -> "TextTransform.LOWERCASE"
        "uppercase" -> "TextTransform.UPPERCASE"
        "capitalize" -> "TextTransform.CAPITALIZE"
        else -> null
    }

    private fun emitTextOverflowEnum(v: String): String? = when (v.trim().lowercase()) {
        "ellipsis", "truncate" -> "TextOverflow.ELLIPSIS"
        "nowrap" -> "TextOverflow.NOWRAP"
        "clip", "wrap" -> "TextOverflow.WRAP"
        else -> null
    }

    private fun emitTextDecorationEnum(v: String): String? = when (v.trim().lowercase()) {
        "none" -> "CssTextDecoration.NONE"
        "underline" -> "CssTextDecoration.UNDERLINE"
        "line-through" -> "CssTextDecoration.LINE_THROUGH"
        "overline" -> "CssTextDecoration.OVERLINE"
        else -> null
    }

    private fun emitWhiteSpaceEnum(v: String): String? = when (v.trim().lowercase()) {
        "normal" -> "CssWhiteSpace.NORMAL"
        "nowrap" -> "CssWhiteSpace.NOWRAP"
        "pre" -> "CssWhiteSpace.PRE"
        "pre-wrap" -> "CssWhiteSpace.PRE_WRAP"
        "pre-line" -> "CssWhiteSpace.PRE_LINE"
        "break-spaces" -> "CssWhiteSpace.BREAK_SPACES"
        else -> null
    }

    private fun emitFlexDirectionEnum(v: String): String? = when (v.trim().lowercase()) {
        "row" -> "FlexDirection.ROW"
        "row-reverse" -> "FlexDirection.ROW_REVERSE"
        "column" -> "FlexDirection.COLUMN"
        "column-reverse" -> "FlexDirection.COLUMN_REVERSE"
        else -> null
    }

    private fun emitFlexWrapEnum(v: String): String? = when (v.trim().lowercase()) {
        "nowrap" -> "FlexWrap.NOWRAP"
        "wrap" -> "FlexWrap.WRAP"
        "wrap-reverse" -> "FlexWrap.WRAP_REVERSE"
        else -> null
    }

    private fun emitJustifyContentEnum(v: String): String? = when (v.trim().lowercase()) {
        "flex-start", "start", "left" -> "JustifyContent.START"
        "flex-end", "end", "right" -> "JustifyContent.END"
        "center" -> "JustifyContent.CENTER"
        "space-between", "between" -> "JustifyContent.BETWEEN"
        "space-around", "around" -> "JustifyContent.AROUND"
        "space-evenly", "evenly" -> "JustifyContent.EVENLY"
        else -> null
    }

    private fun emitAlignItemsEnum(v: String): String? = when (v.trim().lowercase()) {
        "flex-start", "start" -> "AlignItems.START"
        "flex-end", "end" -> "AlignItems.END"
        "center" -> "AlignItems.CENTER"
        "baseline" -> "AlignItems.BASELINE"
        "stretch" -> "AlignItems.STRETCH"
        else -> null
    }

    private fun emitAlignSelfEnum(v: String): String? = when (v.trim().lowercase()) {
        "auto" -> "AlignSelf.AUTO"
        "flex-start", "start" -> "AlignSelf.START"
        "flex-end", "end" -> "AlignSelf.END"
        "center" -> "AlignSelf.CENTER"
        "baseline" -> "AlignSelf.BASELINE"
        "stretch" -> "AlignSelf.STRETCH"
        else -> null
    }

    private fun emitJustifyItemsEnum(v: String): String? = when (v.trim().lowercase()) {
        "normal" -> "CssJustifyItems.NORMAL"
        "stretch" -> "CssJustifyItems.STRETCH"
        "start" -> "CssJustifyItems.START"
        "end" -> "CssJustifyItems.END"
        "center" -> "CssJustifyItems.CENTER"
        "flex-start" -> "CssJustifyItems.FLEX_START"
        "flex-end" -> "CssJustifyItems.FLEX_END"
        "self-start" -> "CssJustifyItems.SELF_START"
        "self-end" -> "CssJustifyItems.SELF_END"
        "left" -> "CssJustifyItems.LEFT"
        "right" -> "CssJustifyItems.RIGHT"
        "baseline" -> "CssJustifyItems.BASELINE"
        else -> null
    }

    private fun emitJustifySelfEnum(v: String): String? = when (v.trim().lowercase()) {
        "auto" -> "CssJustifySelf.AUTO"
        "normal" -> "CssJustifySelf.NORMAL"
        "stretch" -> "CssJustifySelf.STRETCH"
        "start" -> "CssJustifySelf.START"
        "end" -> "CssJustifySelf.END"
        "center" -> "CssJustifySelf.CENTER"
        "flex-start" -> "CssJustifySelf.FLEX_START"
        "flex-end" -> "CssJustifySelf.FLEX_END"
        "self-start" -> "CssJustifySelf.SELF_START"
        "self-end" -> "CssJustifySelf.SELF_END"
        "left" -> "CssJustifySelf.LEFT"
        "right" -> "CssJustifySelf.RIGHT"
        "baseline" -> "CssJustifySelf.BASELINE"
        else -> null
    }

    private fun emitOverflowEnum(v: String): String? = when (v.trim().lowercase()) {
        "auto" -> "OverflowBehavior.AUTO"
        "hidden" -> "OverflowBehavior.HIDDEN"
        "clip" -> "OverflowBehavior.CLIP"
        "visible" -> "OverflowBehavior.VISIBLE"
        "scroll" -> "OverflowBehavior.SCROLL"
        else -> null
    }

    private fun emitPointerEventsEnum(v: String): String? = when (v.trim().lowercase()) {
        "auto" -> "CssPointerEvents.AUTO"
        "none" -> "CssPointerEvents.NONE"
        else -> null
    }

    private fun emitUserSelectEnum(v: String): String? = when (v.trim().lowercase()) {
        "auto" -> "CssUserSelect.AUTO"
        "none" -> "CssUserSelect.NONE"
        "text" -> "CssUserSelect.TEXT"
        "all" -> "CssUserSelect.ALL"
        else -> null
    }

    private fun emitObjectFitEnum(v: String): String? = when (v.trim().lowercase()) {
        "contain" -> "ObjectFit.CONTAIN"
        "cover" -> "ObjectFit.COVER"
        "fill" -> "ObjectFit.FILL"
        "scale-down", "scale" -> "ObjectFit.SCALE_DOWN"
        "none" -> "ObjectFit.NONE"
        else -> null
    }

    private fun emitListStyleTypeEnum(v: String): String? = when (v.trim().lowercase()) {
        "disc" -> "CssListStyleType.DISC"
        "circle" -> "CssListStyleType.CIRCLE"
        "square" -> "CssListStyleType.SQUARE"
        "decimal" -> "CssListStyleType.DECIMAL"
        "decimal-leading-zero" -> "CssListStyleType.DECIMAL_LEADING_ZERO"
        "lower-roman" -> "CssListStyleType.LOWER_ROMAN"
        "upper-roman" -> "CssListStyleType.UPPER_ROMAN"
        "lower-alpha" -> "CssListStyleType.LOWER_ALPHA"
        "upper-alpha" -> "CssListStyleType.UPPER_ALPHA"
        "none" -> "CssListStyleType.NONE"
        else -> null
    }

    private fun emitCursorEnum(v: String): String? = when (v.trim().lowercase()) {
        "auto" -> "CssCursor.AUTO"
        "default" -> "CssCursor.DEFAULT"
        "none" -> "CssCursor.NONE"
        "pointer" -> "CssCursor.POINTER"
        "text" -> "CssCursor.TEXT"
        "wait" -> "CssCursor.WAIT"
        "progress" -> "CssCursor.PROGRESS"
        "help" -> "CssCursor.HELP"
        "crosshair" -> "CssCursor.CROSSHAIR"
        "move" -> "CssCursor.MOVE"
        "grab" -> "CssCursor.GRAB"
        "grabbing" -> "CssCursor.GRABBING"
        "not-allowed" -> "CssCursor.NOT_ALLOWED"
        "no-drop" -> "CssCursor.NO_DROP"
        "col-resize" -> "CssCursor.COL_RESIZE"
        "row-resize" -> "CssCursor.ROW_RESIZE"
        "n-resize" -> "CssCursor.N_RESIZE"
        "e-resize" -> "CssCursor.E_RESIZE"
        "s-resize" -> "CssCursor.S_RESIZE"
        "w-resize" -> "CssCursor.W_RESIZE"
        "ne-resize" -> "CssCursor.NE_RESIZE"
        "nw-resize" -> "CssCursor.NW_RESIZE"
        "se-resize" -> "CssCursor.SE_RESIZE"
        "sw-resize" -> "CssCursor.SW_RESIZE"
        "ew-resize" -> "CssCursor.EW_RESIZE"
        "ns-resize" -> "CssCursor.NS_RESIZE"
        "nesw-resize" -> "CssCursor.NESW_RESIZE"
        "nwse-resize" -> "CssCursor.NWSE_RESIZE"
        "zoom-in" -> "CssCursor.ZOOM_IN"
        "zoom-out" -> "CssCursor.ZOOM_OUT"
        else -> null
    }

    private fun splitTokensPreservingParens(raw: String): List<String> {
        val out = mutableListOf<String>()
        val current = StringBuilder()
        var depth = 0
        for (ch in raw) {
            when {
                ch == '(' -> {
                    depth++
                    current.append(ch)
                }
                ch == ')' -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    current.append(ch)
                }
                ch.isWhitespace() && depth == 0 -> {
                    if (current.isNotEmpty()) {
                        out.add(current.toString())
                        current.clear()
                    }
                }
                else -> current.append(ch)
            }
        }
        if (current.isNotEmpty()) out.add(current.toString())
        return out
    }

    private fun splitTopLevelCommas(raw: String): List<String> =
        Companion.splitTopLevelCommasStatic(raw)

    private fun parseCssRulesAndKeyframes(
        cssText: String
    ): Pair<List<ParsedRule>, Map<String, Map<String, Map<String, String>>>> =
        Companion.parseCssRulesAndKeyframesStatic(cssText)

    private fun parseDeclarations(body: String): Map<String, String> =
        Companion.parseDeclarationsStatic(body)

    private fun computeSpecificity(selector: String): Int =
        Companion.computeSpecificityStatic(selector)

    private fun toPascalIdentifier(raw: String): String = Companion.toPascalIdentifier(raw)

    companion object {
        const val GENERATED_THEME_STYLESHEET_OBJECT_NAME: String = "GenericUiGeneratedThemeStyleSheet"

        private val GENERICUI_CUSTOM_TAGS: Set<String> = setOf(
            "app",
            "component",
            "composite",
            "fragment",
            "fragment-container",
            "styled-container",
            "spacer",
            "layered-container",
            "styled-component",
            "styled-slider",
            "window",
            "menubar",
            "menu",
            "menuitem",
            "checkmenuitem",
            "radiomenuitem",
            "menuseparator",
            "contextmenu",
            "splitpane",
            "titlebar",
            "statusbar",
            "mdicontainer",
            "mdidesktop",
            "mdiwindow",
            "dockworkspace",
            "dockarea",
            "dockgroup",
            "dockpanel",
            "panelwindow",
            "toolpalette",
            "toolpaletteitem",
            "categorizedtreeview",
            "colorswatchbox",
            "container",
            "box",
            "row",
            "col",
            "flexbox",
            "hstack",
            "vstack",
            "scrollview",
            "stepscrollview",
            "aspectratiocontainer",
            "lazylist",
            "lazycolumn",
            "lazyrow",
            "lazygrid",
            "lazygridtree",
            "treeview",
            "card",
            "collapsiblepanel",
            "accordion",
            "accordionitem",
            "jumbotron",
            "well",
            "listgroup",
            "listgroupitem",
            "tabcontainer",
            "tab",
            "closeabletab",
            "pinnedtab",
            "badgetab",
            "editabletab",
            "navbar",
            "nav",
            "sidenav",
            "bottomnavigationbar",
            "breadcrumb",
            "breadcrumbitem",
            "pagination",
            "stepper",
            "dropdown",
            "buttongroup",
            "toolbar",
            "formgroup",
            "inputgroup",
            "radiogroup",
            "compoundunitinput",
            "filedropzone",
            "markdownview",
            "avatar",
            "masterdetailstepselect",
            "horizontalcarouselselector",
            "alert",
            "banner",
            "toast",
            "toastcontainer",
            "progressbar",
            "spinner",
            "skeletonplaceholder",
            "modal",
            "drawer",
            "bottomsheet",
            "popover",
            "tooltip",
            "backdrop",
            "dialogwindow"
        )

        internal fun normalizeSelectorTagName(rawTag: String): String {
            val cleaned = rawTag.trim().replace("\\:", ":").lowercase(Locale.US)
            if (cleaned.startsWith("genericui:")) return cleaned
            return if (cleaned in GENERICUI_CUSTOM_TAGS) "genericui:$cleaned" else cleaned
        }

        internal fun sanitizeSelectorOrNull(rawSelector: String): String? =
            rawSelector.trim().takeIf { it.isNotEmpty() }

        internal fun toPascalIdentifier(raw: String): String {
            val parts = raw.split(Regex("[^a-zA-Z0-9]+")).filter { it.isNotEmpty() }
            if (parts.isEmpty()) return "Generated"
            val joined = parts.joinToString("") { part ->
                part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
            return if (joined.first().isDigit()) "Style$joined" else joined
        }

        internal fun buildThemeScssVariables(
            activePalette: Map<String, String>,
            lightPalette: Map<String, String>,
            darkPalette: Map<String, String>,
            modeName: String
        ): Map<String, String> {
            val vars = linkedMapOf<String, String>()
            fun populatePalette(prefix: String, palette: Map<String, String>) {
                val primary = palette[GenericUiThemeConfig.KEY_PRIMARY] ?: "#0d6efd"
                val secondary = palette[GenericUiThemeConfig.KEY_SECONDARY] ?: "#6c757d"
                val accent = palette[GenericUiThemeConfig.KEY_ACCENT] ?: primary
                val success = palette[GenericUiThemeConfig.KEY_SUCCESS] ?: "#198754"
                val danger = palette[GenericUiThemeConfig.KEY_DANGER] ?: "#dc3545"
                val warning = palette[GenericUiThemeConfig.KEY_WARNING] ?: "#ffc107"
                val info = palette[GenericUiThemeConfig.KEY_INFO] ?: "#0dcaf0"
                val light = palette[GenericUiThemeConfig.KEY_LIGHT] ?: "#f8f9fa"
                val dark = palette[GenericUiThemeConfig.KEY_DARK] ?: "#212529"
                val background = palette[GenericUiThemeConfig.KEY_BACKGROUND] ?: "#ffffff"
                val surface = palette[GenericUiThemeConfig.KEY_SURFACE] ?: "#f8f9fa"
                val surfaceElevated = palette[GenericUiThemeConfig.KEY_SURFACE_ELEVATED] ?: surface
                val textPrimary = palette[GenericUiThemeConfig.KEY_TEXT_PRIMARY] ?: "#212529"
                val textSecondary = palette[GenericUiThemeConfig.KEY_TEXT_SECONDARY] ?: "#6c757d"
                val border = palette[GenericUiThemeConfig.KEY_BORDER] ?: "#dee2e6"

                vars["${prefix}primary"] = primary
                vars["${prefix}secondary"] = secondary
                vars["${prefix}accent"] = accent
                vars["${prefix}success"] = success
                vars["${prefix}danger"] = danger
                vars["${prefix}error"] = danger
                vars["${prefix}warning"] = warning
                vars["${prefix}info"] = info
                vars["${prefix}light"] = light
                vars["${prefix}dark"] = dark
                vars["${prefix}background"] = background
                vars["${prefix}surface"] = surface
                vars["${prefix}surface-elevated"] = surfaceElevated
                vars["${prefix}text-primary"] = textPrimary
                vars["${prefix}text"] = textPrimary
                vars["${prefix}text-secondary"] = textSecondary
                vars["${prefix}text-muted"] = textSecondary
                vars["${prefix}border"] = border
                vars["${prefix}on-primary"] = contrastOnColorStatic(primary)
                vars["${prefix}on-secondary"] = contrastOnColorStatic(secondary)
                vars["${prefix}on-accent"] = contrastOnColorStatic(accent)
                vars["${prefix}on-success"] = contrastOnColorStatic(success)
                vars["${prefix}on-danger"] = contrastOnColorStatic(danger)
                vars["${prefix}on-error"] = contrastOnColorStatic(danger)
                vars["${prefix}on-warning"] = contrastOnColorStatic(warning)
                vars["${prefix}on-info"] = contrastOnColorStatic(info)
                vars["${prefix}on-light"] = contrastOnColorStatic(light)
                vars["${prefix}on-dark"] = contrastOnColorStatic(dark)
            }

            populatePalette("", activePalette)
            populatePalette("light-", lightPalette)
            populatePalette("dark-", darkPalette)
            vars["theme-mode"] = modeName
            return vars
        }

        private val STATE_RULE_SUFFIX_REGEX = Regex(
            """^(?:\.active|:hover|:focus-visible|:focus-within|:focus|:active|:checked|:disabled|\[disabled\])(?:\.active|:hover|:focus-visible|:focus-within|:focus|:active|:checked|:disabled|:enabled|:not\([^)]+\)|\[disabled\])*$"""
        )

        internal fun srgbRelativeLuminanceStatic(hexOrColor: String): Double {
            val c = parseSassColorStatic(hexOrColor) ?: return 0.0
            fun linear(channel: Int): Double {
                val v = channel.coerceIn(0, 255) / 255.0
                return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
            }
            return 0.2126 * linear(c.r) + 0.7152 * linear(c.g) + 0.0722 * linear(c.b)
        }

        internal fun contrastOnColorStatic(hexOrColor: String): String =
            if (srgbRelativeLuminanceStatic(hexOrColor) > 0.30) "#121212" else "#ffffff"

        private fun scopeSelectorWithThemeAttrStatic(
            rawSelector: String,
            themeAttr: String,
            targetBackendMask: Int?
        ): String {
            val delimChars = charArrayOf('.', '#', ':', '[', ' ', '>', '+', '~')
            if (rawSelector == ":root" || (rawSelector.startsWith(":root") && rawSelector[5] in delimChars)) {
                return ":root$themeAttr" + rawSelector.substring(5)
            }
            if (rawSelector == "html" || (rawSelector.startsWith("html") && rawSelector[4] in delimChars)) {
                return "html$themeAttr" + rawSelector.substring(4)
            }
            val isSystemOnlyTarget = targetBackendMask != null &&
                (targetBackendMask and GenericUiBackendStyleMask.WEB) == 0
            if (isSystemOnlyTarget) {
                val appPrefix = when {
                    rawSelector == "genericui\\:app" ||
                        (rawSelector.startsWith("genericui\\:app") && rawSelector[14] in delimChars) -> "genericui\\:app"
                    rawSelector == "genericui:app" ||
                        (rawSelector.startsWith("genericui:app") && rawSelector[13] in delimChars) -> "genericui:app"
                    else -> null
                }
                if (appPrefix != null) {
                    return appPrefix + themeAttr + rawSelector.substring(appPrefix.length)
                }
            }
            return "$themeAttr $rawSelector"
        }

        internal fun compileThemeTemplatesToCss(
            sources: List<String>,
            lightPalette: Map<String, String>,
            darkPalette: Map<String, String>,
            themeMode: String = "auto",
            minifyOutput: Boolean = false,
            targetBackendMask: Int? = null
        ): String {
            val combined = sources.map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")
            if (combined.isEmpty()) return ""
            return compileThemedScssForLightAndDarkStatic(
                source = combined,
                lightPalette = lightPalette,
                darkPalette = darkPalette,
                themeMode = themeMode,
                minifyOutput = minifyOutput,
                targetBackendMask = targetBackendMask
            )
        }

        internal fun compileThemedScssForLightAndDarkStatic(
            source: String,
            lightPalette: Map<String, String>,
            darkPalette: Map<String, String>,
            themeMode: String,
            minifyOutput: Boolean,
            targetBackendMask: Int? = null
        ): String {
            val cleanMode = themeMode.trim().lowercase(Locale.US).ifEmpty { "auto" }
            val lightVars = buildThemeScssVariables(lightPalette, lightPalette, darkPalette, "light")
            val darkVars = buildThemeScssVariables(darkPalette, lightPalette, darkPalette, "dark")

            val lightCss = transformSassSourceToCssStatic(
                source = source,
                minifyOutput = false,
                initialVariables = lightVars,
                targetBackendMask = targetBackendMask
            ).trim()
            val darkCss = transformSassSourceToCssStatic(
                source = source,
                minifyOutput = false,
                initialVariables = darkVars,
                targetBackendMask = targetBackendMask
            ).trim()

            if (lightCss == darkCss) {
                val base = if (lightCss.isEmpty()) "" else lightCss + "\n"
                return if (minifyOutput) minifyCssStatic(base) else base
            }

            val (lightRules, _) = parseCssRulesAndKeyframesStatic(lightCss)
            val (darkRules, _) = parseCssRulesAndKeyframesStatic(darkCss)

            val isDarkDefault = cleanMode == "dark"
            val baseCss = if (isDarkDefault) darkCss else lightCss
            val baseRules = if (isDarkDefault) darkRules else lightRules
            val altRules = if (isDarkDefault) lightRules else darkRules
            val altAttr = if (isDarkDefault) "[data-bs-theme=\"light\"]" else "[data-bs-theme=\"dark\"]"

            val baseByKey = LinkedHashMap<String, LinkedHashMap<String, String>>()
            for (r in baseRules) {
                val key = "${r.backendMask}|${r.mediaMinWidthPx ?: ""}|${r.mediaMaxWidthPx ?: ""}|${r.selector}"
                baseByKey.getOrPut(key) { LinkedHashMap() }.putAll(r.declarations)
            }

            data class MergedAltRule(
                val backendMask: Int,
                val mediaMinWidthPx: Int?,
                val mediaMaxWidthPx: Int?,
                val selector: String,
                val declarations: LinkedHashMap<String, String>
            )

            val altMerged = LinkedHashMap<String, MergedAltRule>()
            for (r in altRules) {
                if (r.selector.contains("[data-bs-theme=", ignoreCase = true)) {
                    continue
                }
                val key = "${r.backendMask}|${r.mediaMinWidthPx ?: ""}|${r.mediaMaxWidthPx ?: ""}|${r.selector}"
                val prev = altMerged.remove(key)
                val mergedDecls = LinkedHashMap<String, String>()
                if (prev != null) mergedDecls.putAll(prev.declarations)
                mergedDecls.putAll(r.declarations)
                altMerged[key] = MergedAltRule(
                    backendMask = r.backendMask,
                    mediaMinWidthPx = r.mediaMinWidthPx,
                    mediaMaxWidthPx = r.mediaMaxWidthPx,
                    selector = r.selector,
                    declarations = mergedDecls
                )
            }

            val changedDeclsByKey = LinkedHashMap<String, Map<String, String>>()
            val emittedBaseSelectorsByMask = LinkedHashMap<Int, MutableSet<String>>()
            for ((key, r) in altMerged) {
                val baseDecls = baseByKey[key]
                if (baseDecls == r.declarations) continue
                val changedDecls = if (baseDecls != null) {
                    r.declarations.filter { (k, v) -> baseDecls[k] != v }
                } else {
                    r.declarations
                }
                if (changedDecls.isEmpty()) continue
                changedDeclsByKey[key] = changedDecls
                emittedBaseSelectorsByMask.getOrPut(r.backendMask) { LinkedHashSet() }.add(r.selector)
            }

            val baseDeltaBlocks = StringBuilder()
            val stateDeltaBlocks = StringBuilder()
            val keepMultiSystemWrapper = targetBackendMask == null ||
                Integer.bitCount(targetBackendMask and GenericUiBackendStyleMask.ALL) > 1

            fun isAssociatedStateSelector(backendMask: Int, selector: String): Boolean {
                val baseSet = emittedBaseSelectorsByMask[backendMask] ?: return false
                return baseSet.any { baseSel ->
                    selector.length > baseSel.length &&
                        selector.startsWith(baseSel) &&
                        STATE_RULE_SUFFIX_REGEX.matches(selector.substring(baseSel.length))
                }
            }

            for ((key, r) in altMerged) {
                val isAssocState = isAssociatedStateSelector(r.backendMask, r.selector)
                val declsToEmit: Map<String, String> = when {
                    isAssocState -> r.declarations
                    else -> changedDeclsByKey[key] ?: continue
                }
                if (declsToEmit.isEmpty()) continue

                val scopedSelector = scopeSelectorWithThemeAttrStatic(r.selector, altAttr, targetBackendMask)
                val mediaConds = listOfNotNull(
                    r.mediaMinWidthPx?.let { "(min-width: ${it}px)" },
                    r.mediaMaxWidthPx?.let { "(max-width: ${it}px)" }
                )
                val declBody = declsToEmit.entries.joinToString("; ") { (k, v) -> "$k: $v" } + ";"
                val wrapBackend = keepMultiSystemWrapper &&
                    targetBackendMask != GenericUiBackendStyleMask.WEB &&
                    r.backendMask != GenericUiBackendStyleMask.ALL
                val indent = if (wrapBackend) "  " else ""
                val targetBuf = if (isAssocState) stateDeltaBlocks else baseDeltaBlocks
                if (wrapBackend) {
                    targetBuf.append(GenericUiBackendStyleMask.formatCanonicalDirective(r.backendMask)).append(" {\n")
                }
                if (mediaConds.isNotEmpty()) {
                    targetBuf.append("${indent}@media ${mediaConds.joinToString(" and ")} {\n")
                    targetBuf.append("${indent}  $scopedSelector { $declBody }\n")
                    targetBuf.append("${indent}}\n")
                } else {
                    targetBuf.append("${indent}$scopedSelector {\n")
                    for ((k, v) in declsToEmit) {
                        targetBuf.append("${indent}  $k: $v;\n")
                    }
                    targetBuf.append("${indent}}\n")
                }
                if (wrapBackend) {
                    targetBuf.append("}\n")
                }
            }

            val overrideBlocks = StringBuilder().apply {
                append(baseDeltaBlocks)
                append(stateDeltaBlocks)
            }

            val merged = buildString {
                if (baseCss.isNotEmpty()) {
                    append(baseCss)
                    if (!baseCss.endsWith("\n")) append("\n")
                }
                if (overrideBlocks.isNotEmpty()) {
                    append(overrideBlocks)
                }
            }
            return if (minifyOutput) minifyCssStatic(merged) else merged
        }

        internal fun transformSassSourceToCssStatic(
            source: String,
            minifyOutput: Boolean,
            initialVariables: Map<String, String> = emptyMap(),
            targetBackendMask: Int? = null
        ): String {
            val withoutComments = stripSassCommentsPreservingStringsStatic(source)
            val mixins = linkedMapOf<String, SassMixin>()
            val withoutMixins = extractSassMixinsStatic(withoutComments, mixins)
            val withMixinsExpanded = expandSassMixinsStatic(withoutMixins, mixins)

            val variables = LinkedHashMap<String, String>(initialVariables)
            val withoutVars = extractAndEvaluateVariablesStatic(withMixinsExpanded, variables, topLevelOnly = false)
            val substituted = evaluateSassExpressionsInTextStatic(withoutVars, variables)

            val outCss = StringBuilder()
            flattenBlockStatic(
                source = substituted,
                parentSelectors = emptyList(),
                activeMediaQuery = null,
                activeBackendMask = GenericUiBackendStyleMask.ALL,
                targetBackendMask = targetBackendMask,
                output = outCss
            )
            val flattened = compileRulesToCssStatic(outCss.toString().trim())
            val webNormalized = if (targetBackendMask == GenericUiBackendStyleMask.WEB) {
                normalizeWebCssUnitsInDeclarationsStatic(flattened)
            } else {
                flattened
            }
            return if (minifyOutput) {
                minifyCssStatic(webNormalized)
            } else {
                if (webNormalized.isEmpty()) "" else webNormalized + "\n"
            }
        }

        private fun minifyCssStatic(css: String): String =
            css.replace(Regex("""\s+"""), " ")
                .replace(Regex("""\s*([{}:;,])\s*"""), "$1")
                .trim()

        private fun formatCleanDoubleStatic(value: Double): String {
            val rounded = (value * 10000.0).roundToInt() / 10000.0
            val asLong = rounded.toLong()
            return if (rounded == asLong.toDouble()) asLong.toString() else rounded.toString()
        }

        internal fun formatWebSpAsCalcRem(spValue: Double): String {
            val rem = formatCleanDoubleStatic(spValue / 16.0)
            return "calc(${rem}rem * var(--genericui-font-scale, 1))"
        }

        private val WEB_DP_SP_TOKEN_REGEX = Regex(
            """(?<![a-zA-Z0-9_.-])([+-]?(?:\d+\.\d+|\d+|\.\d+))(dip|dp|sp)(?![a-zA-Z0-9_-])""",
            RegexOption.IGNORE_CASE
        )

        private fun normalizeWebCssUnitsInDeclarationsStatic(css: String): String {
            if (!css.contains("dp", ignoreCase = true) && !css.contains("sp", ignoreCase = true)) {
                return css
            }
            val sb = StringBuilder(css.length + 32)
            var braceDepth = 0
            var inSingle = false
            var inDouble = false
            var i = 0
            val n = css.length
            while (i < n) {
                val ch = css[i]
                when {
                    inSingle -> {
                        sb.append(ch)
                        if (ch == '\'' && (i == 0 || css[i - 1] != '\\')) inSingle = false
                        i++
                    }
                    inDouble -> {
                        sb.append(ch)
                        if (ch == '"' && (i == 0 || css[i - 1] != '\\')) inDouble = false
                        i++
                    }
                    ch == '\'' -> {
                        inSingle = true
                        sb.append(ch)
                        i++
                    }
                    ch == '"' -> {
                        inDouble = true
                        sb.append(ch)
                        i++
                    }
                    ch == '{' -> {
                        braceDepth++
                        sb.append(ch)
                        i++
                    }
                    ch == '}' -> {
                        if (braceDepth > 0) braceDepth--
                        sb.append(ch)
                        i++
                    }
                    braceDepth > 0 && ch == ':' -> {
                        sb.append(ch)
                        i++
                        val valStart = i
                        var valInSingle = false
                        var valInDouble = false
                        var valParen = 0
                        while (i < n) {
                            val vc = css[i]
                            when {
                                valInSingle -> if (vc == '\'' && css[i - 1] != '\\') valInSingle = false
                                valInDouble -> if (vc == '"' && css[i - 1] != '\\') valInDouble = false
                                vc == '\'' -> valInSingle = true
                                vc == '"' -> valInDouble = true
                                vc == '(' -> valParen++
                                vc == ')' -> if (valParen > 0) valParen--
                                (vc == ';' || vc == '}') && valParen == 0 -> break
                            }
                            i++
                        }
                        val rawVal = css.substring(valStart, i)
                        val rewritten = WEB_DP_SP_TOKEN_REGEX.replace(rawVal) { m ->
                            val numStr = m.groupValues[1]
                            val unit = m.groupValues[2].lowercase()
                            when (unit) {
                                "dp", "dip" -> "${numStr}px"
                                "sp" -> {
                                    val num = numStr.toDoubleOrNull()
                                    if (num != null) formatWebSpAsCalcRem(num) else "${numStr}px"
                                }
                                else -> m.value
                            }
                        }
                        sb.append(rewritten)
                    }
                    else -> {
                        sb.append(ch)
                        i++
                    }
                }
            }
            return sb.toString()
        }

        private fun compileRulesToCssStatic(cssOrSelectors: String): String {
            var result = Regex("(?<!\\\\)genericui:([a-zA-Z0-9_-]+)").replace(cssOrSelectors, "genericui\\\\:$1")
            val bareCustomTagRegex = Regex("(?<![.#:\\\\a-zA-Z0-9_-])(composite|styled-container|styled-component|styled-slider|layered-container|fragment-container)(?![a-zA-Z0-9_-])(?=[^;{}]*\\{)")
            result = bareCustomTagRegex.replace(result) { "genericui\\:${it.groupValues[1]}" }
            return result
        }

        private fun flattenBlockStatic(
            source: String,
            parentSelectors: List<String>,
            activeMediaQuery: String?,
            activeBackendMask: Int = GenericUiBackendStyleMask.ALL,
            targetBackendMask: Int? = null,
            output: StringBuilder
        ) {
            if (activeBackendMask == 0 || (targetBackendMask != null && (activeBackendMask and targetBackendMask) == 0)) {
                return
            }
            val declarations = mutableListOf<String>()
            val nestedBlocks = mutableListOf<Pair<String, String>>()
            var i = 0
            val n = source.length
            var tokenStart = 0
            var inSingle = false
            var inDouble = false
            var parenDepth = 0
            while (i < n) {
                val ch = source[i]
                if (inSingle) {
                    if (ch == '\\' && i + 1 < n) { i += 2; continue }
                    if (ch == '\'') inSingle = false
                    i++; continue
                }
                if (inDouble) {
                    if (ch == '\\' && i + 1 < n) { i += 2; continue }
                    if (ch == '"') inDouble = false
                    i++; continue
                }
                when (ch) {
                    '\'' -> { inSingle = true; i++ }
                    '"' -> { inDouble = true; i++ }
                    '(' -> { parenDepth++; i++ }
                    ')' -> { parenDepth = (parenDepth - 1).coerceAtLeast(0); i++ }
                    ';' -> {
                        if (parenDepth == 0) {
                            val decl = source.substring(tokenStart, i).trim()
                            if (decl.isNotEmpty()) declarations.add(decl)
                            tokenStart = i + 1
                        }
                        i++
                    }
                    '{' -> {
                        if (parenDepth == 0) {
                            val header = source.substring(tokenStart, i).trim()
                            val bodyStart = i + 1
                            var depth = 1
                            var sSingle = false
                            var sDouble = false
                            i++
                            while (i < n && depth > 0) {
                                val bch = source[i]
                                if (sSingle) {
                                    if (bch == '\\' && i + 1 < n) { i += 2; continue }
                                    if (bch == '\'') sSingle = false
                                } else if (sDouble) {
                                    if (bch == '\\' && i + 1 < n) { i += 2; continue }
                                    if (bch == '"') sDouble = false
                                } else {
                                    when (bch) {
                                        '\'' -> sSingle = true
                                        '"' -> sDouble = true
                                        '{' -> depth++
                                        '}' -> depth--
                                    }
                                }
                                i++
                            }
                            val body = source.substring(bodyStart, (i - 1).coerceAtLeast(bodyStart))
                            if (header.isNotEmpty()) nestedBlocks.add(header to body)
                            tokenStart = i
                        } else {
                            i++
                        }
                    }
                    else -> i++
                }
            }
            val trailing = source.substring(tokenStart, n).trim()
            if (trailing.isNotEmpty() && trailing.contains(":") && !trailing.contains("{")) {
                declarations.add(trailing.removeSuffix(";").trim())
            }
            val shouldWrapBackend = activeBackendMask != GenericUiBackendStyleMask.ALL &&
                (targetBackendMask == null || Integer.bitCount(targetBackendMask and GenericUiBackendStyleMask.ALL) > 1)
            if (declarations.isNotEmpty() && parentSelectors.isNotEmpty()) {
                val selectorLine = compileRulesToCssStatic(parentSelectors.joinToString(", "))
                val declBody = declarations.joinToString("; ") { it.trim() } + ";"
                val indent = if (shouldWrapBackend) "  " else ""
                if (shouldWrapBackend) {
                    output.append(GenericUiBackendStyleMask.formatCanonicalDirective(activeBackendMask)).append(" {\n")
                }
                if (activeMediaQuery != null) {
                    output.append(indent).append(activeMediaQuery).append(" {\n")
                    output.append(indent).append("  ").append(selectorLine).append(" { ").append(declBody).append(" }\n")
                    output.append(indent).append("}\n")
                } else {
                    output.append(indent).append(selectorLine).append(" {\n")
                    for (d in declarations) output.append(indent).append("  ").append(d).append(";\n")
                    output.append(indent).append("}\n")
                }
                if (shouldWrapBackend) {
                    output.append("}\n")
                }
            }
            for ((header, body) in nestedBlocks) {
                if (header.startsWith("@keyframes", ignoreCase = true) ||
                    header.startsWith("@-webkit-keyframes", ignoreCase = true)
                ) {
                    if (targetBackendMask != null && (activeBackendMask and targetBackendMask) == 0) {
                        continue
                    }
                    val formattedBody = formatKeyframesBodyStatic(body)
                    if (shouldWrapBackend) {
                        output.append(GenericUiBackendStyleMask.formatCanonicalDirective(activeBackendMask)).append(" {\n")
                        output.append(header).append(" {\n").append(formattedBody).append("}\n")
                        output.append("}\n")
                    } else {
                        output.append(header).append(" {\n").append(formattedBody).append("}\n")
                    }
                } else if (header.startsWith("@media", ignoreCase = true)) {
                    flattenBlockStatic(body, parentSelectors, header, activeBackendMask, targetBackendMask, output)
                } else {
                    val dirMask = GenericUiBackendStyleMask.parseDirectiveHeader(header)
                    if (dirMask != null) {
                        val nextMask = activeBackendMask and dirMask
                        if (nextMask != 0 && (targetBackendMask == null || (nextMask and targetBackendMask) != 0)) {
                            flattenBlockStatic(
                                source = body,
                                parentSelectors = parentSelectors,
                                activeMediaQuery = activeMediaQuery,
                                activeBackendMask = nextMask,
                                targetBackendMask = targetBackendMask,
                                output = output
                            )
                        }
                    } else {
                        val children = splitTopLevelCommasStatic(header)
                        val combined = if (parentSelectors.isEmpty()) children else buildList {
                            for (p in parentSelectors) {
                                for (c in children) {
                                    add(if (c.contains("&")) c.replace("&", p) else "$p $c")
                                }
                            }
                        }
                        flattenBlockStatic(body, combined, activeMediaQuery, activeBackendMask, targetBackendMask, output)
                    }
                }
            }
        }

        private fun formatKeyframesBodyStatic(body: String): String {
            val sb = StringBuilder()
            var i = 0
            val n = body.length
            while (i < n) {
                while (i < n && body[i].isWhitespace()) i++
                if (i >= n) break
                val headerStart = i
                while (i < n && body[i] != '{') i++
                if (i >= n) break
                val stopHeader = body.substring(headerStart, i).trim()
                val frameStart = i + 1
                var depth = 1
                i++
                while (i < n && depth > 0) {
                    if (body[i] == '{') depth++
                    else if (body[i] == '}') depth--
                    i++
                }
                val frameBody = body.substring(frameStart, (i - 1).coerceAtLeast(frameStart)).trim()
                if (stopHeader.isNotEmpty()) {
                    val decls = splitTopLevelSemicolonsStatic(frameBody)
                    if (decls.isNotEmpty()) {
                        sb.append("  ").append(stopHeader).append(" {\n")
                        for (d in decls) sb.append("    ").append(d).append(";\n")
                        sb.append("  }\n")
                    }
                }
            }
            return sb.toString()
        }

        private fun parseCssRulesAndKeyframesStatic(
            cssText: String
        ): Pair<List<ParsedRule>, Map<String, Map<String, Map<String, String>>>> {
            val rules = mutableListOf<ParsedRule>()
            val keyframes = linkedMapOf<String, Map<String, Map<String, String>>>()
            val cleaned = stripSassCommentsPreservingStringsStatic(cssText)

            fun parseCssBlock(
                blockText: String,
                activeMinW: Int?,
                activeMaxW: Int?,
                activeBackendMask: Int
            ) {
                var i = 0
                val n = blockText.length
                while (i < n) {
                    while (i < n && blockText[i].isWhitespace()) i++
                    if (i >= n) break

                    val headerStart = i
                    var inSingle = false
                    var inDouble = false
                    while (i < n) {
                        val ch = blockText[i]
                        if (inSingle) {
                            if (ch == '\\' && i + 1 < n) { i += 2; continue }
                            if (ch == '\'') inSingle = false
                        } else if (inDouble) {
                            if (ch == '\\' && i + 1 < n) { i += 2; continue }
                            if (ch == '"') inDouble = false
                        } else {
                            if (ch == '\'') inSingle = true
                            else if (ch == '"') inDouble = true
                            else if (ch == '{') break
                        }
                        i++
                    }
                    if (i >= n) break
                    val header = blockText.substring(headerStart, i).trim()
                    val bodyStart = i + 1
                    var depth = 1
                    i++
                    var bSingle = false
                    var bDouble = false
                    while (i < n && depth > 0) {
                        val ch = blockText[i]
                        if (bSingle) {
                            if (ch == '\\' && i + 1 < n) { i += 2; continue }
                            if (ch == '\'') bSingle = false
                        } else if (bDouble) {
                            if (ch == '\\' && i + 1 < n) { i += 2; continue }
                            if (ch == '"') bDouble = false
                        } else {
                            when (ch) {
                                '\'' -> bSingle = true
                                '"' -> bDouble = true
                                '{' -> depth++
                                '}' -> depth--
                            }
                        }
                        i++
                    }
                    val body = blockText.substring(bodyStart, (i - 1).coerceAtLeast(bodyStart)).trim()

                    when {
                        header.startsWith("@keyframes", ignoreCase = true) ||
                            header.startsWith("@-webkit-keyframes", ignoreCase = true) -> {
                            val animName = header.replace(
                                Regex("^@(?:-[a-z]+-)?keyframes\\s+", RegexOption.IGNORE_CASE),
                                ""
                            ).trim().trim('"', '\'')
                            val frames = parseKeyframeStepsStatic(body)
                            if (animName.isNotEmpty() && frames.isNotEmpty()) {
                                keyframes[animName] = frames
                            }
                        }
                        header.startsWith("@media", ignoreCase = true) -> {
                            val minW = Regex("min-width\\s*:\\s*(\\d+)px", RegexOption.IGNORE_CASE)
                                .find(header)?.groupValues?.get(1)?.toIntOrNull()
                            val maxW = Regex("max-width\\s*:\\s*(\\d+)px", RegexOption.IGNORE_CASE)
                                .find(header)?.groupValues?.get(1)?.toIntOrNull()
                            parseCssBlock(
                                blockText = body,
                                activeMinW = minW ?: activeMinW,
                                activeMaxW = maxW ?: activeMaxW,
                                activeBackendMask = activeBackendMask
                            )
                        }
                        else -> {
                            val dirMask = GenericUiBackendStyleMask.parseDirectiveHeader(header)
                            if (dirMask != null) {
                                val nextMask = activeBackendMask and dirMask
                                if (nextMask != 0) {
                                    parseCssBlock(
                                        blockText = body,
                                        activeMinW = activeMinW,
                                        activeMaxW = activeMaxW,
                                        activeBackendMask = nextMask
                                    )
                                }
                            } else if (header.isNotEmpty()) {
                                val decls = parseDeclarationsStatic(body)
                                val selectors = splitTopLevelCommasStatic(header)
                                for (rawSel in selectors) {
                                    val sel = sanitizeSelectorOrNull(rawSel) ?: continue
                                    rules.add(
                                        ParsedRule(
                                            selector = sel,
                                            declarations = decls,
                                            specificity = computeSpecificityStatic(sel),
                                            mediaMinWidthPx = activeMinW,
                                            mediaMaxWidthPx = activeMaxW,
                                            backendMask = activeBackendMask
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            parseCssBlock(
                blockText = cleaned,
                activeMinW = null,
                activeMaxW = null,
                activeBackendMask = GenericUiBackendStyleMask.ALL
            )
            return rules to keyframes
        }

        private fun parseKeyframeStepsStatic(body: String): Map<String, Map<String, String>> {
            val frames = linkedMapOf<String, LinkedHashMap<String, String>>()
            var i = 0
            val n = body.length
            while (i < n) {
                while (i < n && body[i].isWhitespace()) i++
                if (i >= n) break
                val stepStart = i
                while (i < n && body[i] != '{') i++
                if (i >= n) break
                val stepHeader = body.substring(stepStart, i).trim()
                val frameBodyStart = i + 1
                var depth = 1
                i++
                while (i < n && depth > 0) {
                    if (body[i] == '{') depth++
                    else if (body[i] == '}') depth--
                    i++
                }
                val frameBody = body.substring(frameBodyStart, (i - 1).coerceAtLeast(frameBodyStart)).trim()
                val decls = parseDeclarationsStatic(frameBody)
                if (decls.isNotEmpty() && stepHeader.isNotEmpty()) {
                    for (stop in splitTopLevelCommasStatic(stepHeader)) {
                        val cleanStop = stop.trim()
                        if (cleanStop.isNotEmpty()) {
                            frames.getOrPut(cleanStop) { LinkedHashMap() }.putAll(decls)
                        }
                    }
                }
            }
            return frames
        }

        internal fun parseDeclarationsStatic(body: String): Map<String, String> {
            val decls = linkedMapOf<String, String>()
            for (stmt in splitTopLevelSemicolonsStatic(body)) {
                val idx = stmt.indexOf(':')
                if (idx > 0) {
                    val prop = stmt.substring(0, idx).trim().lowercase(Locale.US)
                    val value = stmt.substring(idx + 1).trim()
                    if (prop.isNotEmpty() && value.isNotEmpty()) {
                        decls[prop] = value
                    }
                }
            }
            return decls
        }

        private fun computeSpecificityStatic(selector: String): Int {
            val cleaned = selector.trim()
            if (cleaned == "*") return 0
            val withoutNotWrapper = cleaned
                .replace(Regex(":not\\(", RegexOption.IGNORE_CASE), "(")
                .replace("genericui\\:", "genericui_")
                .replace("genericui:", "genericui_")
            val ids = withoutNotWrapper.count { it == '#' }
            val classes = withoutNotWrapper.count { it == '.' || it == '[' || it == ':' }
            val elements = withoutNotWrapper.split(Regex("[\\s>+~]+"))
                .map { it.replace(Regex(":.*"), "").replace("(", "").replace(")", "") }
                .count { token ->
                    token.isNotEmpty() &&
                        token != "*" &&
                        !token.startsWith(".") &&
                        !token.startsWith("#")
                }
            return ids * 10000 + classes * 100 + elements
        }

        internal fun splitTopLevelSemicolonsStatic(raw: String): List<String> {
            val out = mutableListOf<String>()
            val current = StringBuilder()
            var depth = 0
            var inSingle = false
            var inDouble = false
            var i = 0
            while (i < raw.length) {
                val ch = raw[i]
                if (inSingle) {
                    current.append(ch)
                    if (ch == '\\' && i + 1 < raw.length) { current.append(raw[++i]) }
                    else if (ch == '\'') inSingle = false
                } else if (inDouble) {
                    current.append(ch)
                    if (ch == '\\' && i + 1 < raw.length) { current.append(raw[++i]) }
                    else if (ch == '"') inDouble = false
                } else {
                    when (ch) {
                        '\'' -> { inSingle = true; current.append(ch) }
                        '"' -> { inDouble = true; current.append(ch) }
                        '(' -> { depth++; current.append(ch) }
                        ')' -> { depth = (depth - 1).coerceAtLeast(0); current.append(ch) }
                        ';' -> if (depth == 0) {
                            val item = current.toString().trim()
                            if (item.isNotEmpty()) out.add(item)
                            current.clear()
                        } else {
                            current.append(ch)
                        }
                        else -> current.append(ch)
                    }
                }
                i++
            }
            val rem = current.toString().trim()
            if (rem.isNotEmpty()) out.add(rem)
            return out
        }

        internal fun splitTopLevelCommasStatic(raw: String): List<String> {
            val out = mutableListOf<String>()
            val current = StringBuilder()
            var depth = 0
            var inSingle = false
            var inDouble = false
            var i = 0
            while (i < raw.length) {
                val ch = raw[i]
                if (inSingle) {
                    current.append(ch)
                    if (ch == '\\' && i + 1 < raw.length) { current.append(raw[++i]) }
                    else if (ch == '\'') inSingle = false
                } else if (inDouble) {
                    current.append(ch)
                    if (ch == '\\' && i + 1 < raw.length) { current.append(raw[++i]) }
                    else if (ch == '"') inDouble = false
                } else {
                    when (ch) {
                        '\'' -> { inSingle = true; current.append(ch) }
                        '"' -> { inDouble = true; current.append(ch) }
                        '(' -> { depth++; current.append(ch) }
                        ')' -> { depth = (depth - 1).coerceAtLeast(0); current.append(ch) }
                        ',' -> if (depth == 0) {
                            val item = current.toString().trim()
                            if (item.isNotEmpty()) out.add(item)
                            current.clear()
                        } else {
                            current.append(ch)
                        }
                        else -> current.append(ch)
                    }
                }
                i++
            }
            val rem = current.toString().trim()
            if (rem.isNotEmpty()) out.add(rem)
            return out
        }

        private fun stripSassCommentsPreservingStringsStatic(source: String): String {
            val sb = StringBuilder(source.length)
            var i = 0
            val n = source.length
            var inSingle = false
            var inDouble = false
            while (i < n) {
                val ch = source[i]
                if (inSingle) {
                    sb.append(ch)
                    if (ch == '\\' && i + 1 < n) { sb.append(source[++i]) }
                    else if (ch == '\'') inSingle = false
                    i++; continue
                }
                if (inDouble) {
                    sb.append(ch)
                    if (ch == '\\' && i + 1 < n) { sb.append(source[++i]) }
                    else if (ch == '"') inDouble = false
                    i++; continue
                }
                if (ch == '\'') {
                    inSingle = true
                    sb.append(ch)
                    i++
                } else if (ch == '"') {
                    inDouble = true
                    sb.append(ch)
                    i++
                } else if (ch == '/' && i + 1 < n && source[i + 1] == '*') {
                    i += 2
                    while (i + 1 < n && !(source[i] == '*' && source[i + 1] == '/')) i++
                    i += 2
                } else if (ch == '/' && i + 1 < n && source[i + 1] == '/') {
                    i += 2
                    while (i < n && source[i] != '\n') i++
                } else {
                    sb.append(ch)
                    i++
                }
            }
            return sb.toString()
        }

        private fun extractSassMixinsStatic(source: String, mixins: MutableMap<String, SassMixin>): String {
            val sb = StringBuilder(source.length)
            val mixinRegex = Regex("""@mixin\s+([a-zA-Z0-9_-]+)\s*(?:\(([^)]*)\))?\s*\{""")
            var pos = 0
            while (pos < source.length) {
                val m = mixinRegex.find(source, pos)
                if (m == null) {
                    sb.append(source, pos, source.length)
                    break
                }
                sb.append(source, pos, m.range.first)
                val name = m.groupValues[1].trim()
                val paramsRaw = m.groupValues[2].trim()
                val params = if (paramsRaw.isEmpty()) {
                    emptyList()
                } else {
                    splitTopLevelCommasStatic(paramsRaw).mapNotNull { paramSpec ->
                        val cleanSpec = paramSpec.trim()
                        if (!cleanSpec.startsWith("$")) null
                        else {
                            val colonIdx = cleanSpec.indexOf(':')
                            if (colonIdx > 1) {
                                cleanSpec.substring(1, colonIdx).trim() to cleanSpec.substring(colonIdx + 1).trim()
                            } else {
                                cleanSpec.substring(1).trim() to null
                            }
                        }
                    }
                }
                val bodyStart = m.range.last + 1
                var i = bodyStart
                var depth = 1
                var inSingle = false
                var inDouble = false
                while (i < source.length && depth > 0) {
                    val ch = source[i]
                    if (inSingle) {
                        if (ch == '\\' && i + 1 < source.length) { i += 2; continue }
                        if (ch == '\'') inSingle = false
                    } else if (inDouble) {
                        if (ch == '\\' && i + 1 < source.length) { i += 2; continue }
                        if (ch == '"') inDouble = false
                    } else {
                        when (ch) {
                            '\'' -> inSingle = true
                            '"' -> inDouble = true
                            '{' -> depth++
                            '}' -> depth--
                        }
                    }
                    i++
                }
                val body = source.substring(bodyStart, (i - 1).coerceAtLeast(bodyStart))
                mixins[name] = SassMixin(params, body)
                pos = i
            }
            return sb.toString()
        }

        private fun expandSassMixinsStatic(source: String, mixins: Map<String, SassMixin>): String {
            if (mixins.isEmpty()) return source
            val includeRegex = Regex("""@include\s+([a-zA-Z0-9_-]+)\s*(?:\(([^)]*)\))?\s*;""")
            var current = source
            repeat(12) {
                var changed = false
                current = includeRegex.replace(current) { match ->
                    val name = match.groupValues[1].trim()
                    val mixin = mixins[name] ?: return@replace match.value
                    changed = true
                    val argStr = match.groupValues[2].trim()
                    val providedArgs = if (argStr.isEmpty()) emptyList() else splitTopLevelCommasStatic(argStr)
                    var expandedBody = mixin.body
                    val paramBindings = linkedMapOf<String, String>()
                    mixin.params.forEachIndexed { index, (paramName, defaultVal) ->
                        val bound = providedArgs.getOrNull(index)?.trim()?.takeIf { it.isNotEmpty() } ?: defaultVal
                        if (bound != null) {
                            paramBindings[paramName] = bound
                        }
                    }
                    for ((paramName, paramVal) in paramBindings.entries.sortedByDescending { it.key.length }) {
                        expandedBody = substituteSassVariablesInExprStatic(expandedBody, mapOf(paramName to paramVal))
                    }
                    expandedBody
                }
                if (!changed) return current
            }
            return current
        }

        private fun extractAndEvaluateVariablesStatic(
            source: String,
            variables: MutableMap<String, String>,
            topLevelOnly: Boolean
        ): String {
            val varDeclRegex = Regex("""(?<![a-zA-Z0-9_-])\$([a-zA-Z0-9_-]+)\s*:\s*([^;{}]+);""")
            return varDeclRegex.replace(source) { match ->
                val varName = match.groupValues[1].trim()
                var rhs = match.groupValues[2].trim()
                val isDefault = Regex("""\s+!default\s*$""", RegexOption.IGNORE_CASE).containsMatchIn(rhs)
                rhs = rhs.replace(Regex("""\s+!(?:default|global)\s*$""", RegexOption.IGNORE_CASE), "").trim()
                if (!isDefault || varName !in variables) {
                    val evaluated = evaluateSassValueExprStatic(rhs, variables, forceArithmetic = true)
                    variables[varName] = evaluated
                }
                ""
            }
        }

        private fun evaluateSassExpressionsInTextStatic(
            source: String,
            variables: Map<String, String>
        ): String {
            // Preserve division intent for `$var / rhs` or `lhs / $var` without disturbing CSS shorthands like `aspect-ratio: 16 / 9`
            val sassDivisionRegex = Regex(
                """(\$[a-zA-Z0-9_-]+\s*/\s*(?:\$[a-zA-Z0-9_-]+|-?\d+(?:\.\d+)?[a-z%]*)|-?\d+(?:\.\d+)?[a-z%]*\s*/\s*\$[a-zA-Z0-9_-]+)"""
            )
            val preWrapped = sassDivisionRegex.replace(source) { m -> "(${m.groupValues[1].trim()})" }

            // Substitute #{...} interpolations and $var tokens line/value-wise safely
            val out = StringBuilder(preWrapped.length)
            var i = 0
            val n = preWrapped.length
            var inSingle = false
            var inDouble = false
            while (i < n) {
                val ch = preWrapped[i]
                if (ch == '#' && i + 1 < n && preWrapped[i + 1] == '{') {
                    val end = preWrapped.indexOf('}', i + 2)
                    if (end > i + 1) {
                        val innerExpr = preWrapped.substring(i + 2, end).trim()
                        out.append(evaluateSassValueExprStatic(innerExpr, variables, forceArithmetic = true))
                        i = end + 1
                        continue
                    }
                }
                if (inSingle) {
                    out.append(ch)
                    if (ch == '\\' && i + 1 < n) out.append(preWrapped[++i])
                    else if (ch == '\'') inSingle = false
                    i++; continue
                }
                if (inDouble) {
                    out.append(ch)
                    if (ch == '\\' && i + 1 < n) out.append(preWrapped[++i])
                    else if (ch == '"') inDouble = false
                    i++; continue
                }
                if (ch == '\'') {
                    inSingle = true
                    out.append(ch)
                    i++
                } else if (ch == '"') {
                    inDouble = true
                    out.append(ch)
                    i++
                } else if (ch == '$') {
                    val start = i + 1
                    var j = start
                    while (j < n && (preWrapped[j].isLetterOrDigit() || preWrapped[j] == '_' || preWrapped[j] == '-')) j++
                    val varName = preWrapped.substring(start, j)
                    val replacement = variables[varName]
                    if (replacement != null) {
                        out.append(replacement)
                        i = j
                    } else {
                        out.append(ch)
                        i++
                    }
                } else {
                    out.append(ch)
                    i++
                }
            }

            val varSubstituted = out.toString()
            return evaluateSassFunctionsAndMathInTextStatic(varSubstituted, variables)
        }

        private fun evaluateSassValueExprStatic(
            expr: String,
            variables: Map<String, String>,
            forceArithmetic: Boolean
        ): String {
            var current = substituteSassVariablesInExprStatic(expr, variables)
            current = evaluateInnermostSassFunctionsStatic(current)
            if (forceArithmetic) {
                current = evaluateSassArithmeticOutsideCalcStatic(current, allowDashAndSlash = true)
            }
            return current.trim()
        }

        private fun evaluateSassFunctionsAndMathInTextStatic(
            source: String,
            variables: Map<String, String>
        ): String {
            var resolved = evaluateInnermostSassFunctionsStatic(source)
            // Evaluate safe parenthesized / explicit arithmetic expressions outside calc(...)
            resolved = evaluateSassArithmeticOutsideCalcStatic(resolved, allowDashAndSlash = false)
            return resolved
        }

        private fun substituteSassVariablesInExprStatic(expr: String, variables: Map<String, String>): String {
            var current = expr
            val interpRegex = Regex("""#\{\s*([^}]+)\s*\}""")
            repeat(8) {
                var changed = false
                current = interpRegex.replace(current) { m ->
                    changed = true
                    evaluateSassValueExprStatic(m.groupValues[1], variables, forceArithmetic = true)
                }
                val varRegex = Regex("""\$([a-zA-Z0-9_-]+)(?![a-zA-Z0-9_-])""")
                current = varRegex.replace(current) { m ->
                    val replacement = variables[m.groupValues[1]]
                    if (replacement != null) {
                        changed = true
                        replacement
                    } else {
                        m.value
                    }
                }
                if (!changed) return current
            }
            return current
        }

        private val INNERMOST_SASS_FN_REGEX = Regex(
            """\b(rgba|rgb|mix|lighten|darken|fade-in|opacify|fade-out|transparentize)\(\s*([^()]*)\s*\)""",
            RegexOption.IGNORE_CASE
        )

        private fun evaluateInnermostSassFunctionsStatic(input: String): String {
            var current = input
            repeat(12) {
                var changed = false
                current = INNERMOST_SASS_FN_REGEX.replace(current) { match ->
                    val fnName = match.groupValues[1].lowercase(Locale.US)
                    val argsRaw = match.groupValues[2].trim()
                    val evaluated = evaluateSingleSassFunctionCallStatic(fnName, argsRaw)
                    if (evaluated != null) {
                        changed = true
                        evaluated
                    } else {
                        match.value
                    }
                }
                if (!changed) return current
            }
            return current
        }

        private fun evaluateSingleSassFunctionCallStatic(fnName: String, rawArgs: String): String? {
            val args = splitTopLevelCommasStatic(rawArgs).map {
                evaluateSassArithmeticOutsideCalcStatic(it.trim(), allowDashAndSlash = true)
            }
            return when (fnName) {
                "rgb" -> {
                    if (args.size == 1 && args[0].contains(' ')) {
                        // Space syntax: rgb(r g b / a?)
                        val slashParts = args[0].split('/').map { it.trim() }
                        val rgbToks = slashParts[0].split(Regex("\\s+")).filter { it.isNotEmpty() }
                        if (rgbToks.size != 3) return null
                        val r = parseChannel255(rgbToks[0]) ?: return null
                        val g = parseChannel255(rgbToks[1]) ?: return null
                        val b = parseChannel255(rgbToks[2]) ?: return null
                        val alpha = slashParts.getOrNull(1)?.let { parseAlphaFactor(it) } ?: 1.0
                        formatSassColorStatic(SassColor(r, g, b, alpha), preferRgbaOnAlpha = alpha < 0.9999)
                    } else if (args.size == 3) {
                        val r = parseChannel255(args[0]) ?: return null
                        val g = parseChannel255(args[1]) ?: return null
                        val b = parseChannel255(args[2]) ?: return null
                        formatSassColorStatic(SassColor(r, g, b, 1.0), preferRgbaOnAlpha = false)
                    } else null
                }
                "rgba" -> when (args.size) {
                    2 -> {
                        val base = parseSassColorStatic(args[0]) ?: return null
                        val alpha = parseAlphaFactor(args[1]) ?: return null
                        formatSassColorStatic(base.copy(a = alpha), preferRgbaOnAlpha = true)
                    }
                    4 -> {
                        val r = parseChannel255(args[0]) ?: return null
                        val g = parseChannel255(args[1]) ?: return null
                        val b = parseChannel255(args[2]) ?: return null
                        val alpha = parseAlphaFactor(args[3]) ?: return null
                        formatSassColorStatic(SassColor(r, g, b, alpha), preferRgbaOnAlpha = true)
                    }
                    else -> null
                }
                "mix" -> {
                    if (args.size < 2 || args.size > 3) return null
                    val c1 = parseSassColorStatic(args[0]) ?: return null
                    val c2 = parseSassColorStatic(args[1]) ?: return null
                    val weight = if (args.size == 3) (parsePercentOrUnitRatio(args[2]) ?: 0.5) else 0.5
                    val p = weight * 2.0 - 1.0
                    val aDiff = c1.a - c2.a
                    val combinedAlphaWeight = if (p * aDiff == -1.0) p else (p + aDiff) / (1.0 + p * aDiff)
                    val w1 = ((combinedAlphaWeight + 1.0) / 2.0).coerceIn(0.0, 1.0)
                    val w2 = 1.0 - w1
                    val r = (c1.r * w1 + c2.r * w2).roundToInt().coerceIn(0, 255)
                    val g = (c1.g * w1 + c2.g * w2).roundToInt().coerceIn(0, 255)
                    val b = (c1.b * w1 + c2.b * w2).roundToInt().coerceIn(0, 255)
                    val a = (c1.a * weight + c2.a * (1.0 - weight)).coerceIn(0.0, 1.0)
                    formatSassColorStatic(SassColor(r, g, b, a), preferRgbaOnAlpha = a < 0.9999)
                }
                "lighten" -> adjustColorLightnessStatic(args, lighten = true)
                "darken" -> adjustColorLightnessStatic(args, lighten = false)
                "fade-in", "opacify" -> {
                    if (args.size != 2) return null
                    val c = parseSassColorStatic(args[0]) ?: return null
                    val delta = parseAlphaFactor(args[1]) ?: return null
                    val a = (c.a + delta).coerceIn(0.0, 1.0)
                    formatSassColorStatic(c.copy(a = a), preferRgbaOnAlpha = a < 0.9999)
                }
                "fade-out", "transparentize" -> {
                    if (args.size != 2) return null
                    val c = parseSassColorStatic(args[0]) ?: return null
                    val delta = parseAlphaFactor(args[1]) ?: return null
                    val a = (c.a - delta).coerceIn(0.0, 1.0)
                    formatSassColorStatic(c.copy(a = a), preferRgbaOnAlpha = true)
                }
                else -> null
            }
        }

        private fun adjustColorLightnessStatic(args: List<String>, lighten: Boolean): String? {
            if (args.size != 2) return null
            val c = parseSassColorStatic(args[0]) ?: return null
            val delta = parsePercentOrUnitRatio(args[1]) ?: return null
            val (h, s, l) = rgbToHslStatic(c.r, c.g, c.b)
            val newL = (if (lighten) l + delta else l - delta).coerceIn(0.0, 1.0)
            val (nr, ng, nb) = hslToRgbStatic(h, s, newL)
            return formatSassColorStatic(SassColor(nr, ng, nb, c.a), preferRgbaOnAlpha = c.a < 0.9999)
        }

        private fun parseChannel255(raw: String): Int? {
            val trimmed = raw.trim()
            if (trimmed.endsWith("%")) {
                val pct = trimmed.removeSuffix("%").trim().toDoubleOrNull() ?: return null
                return ((pct / 100.0) * 255.0).roundToInt().coerceIn(0, 255)
            }
            return trimmed.toDoubleOrNull()?.roundToInt()?.coerceIn(0, 255)
        }

        private fun parseAlphaFactor(raw: String): Double? {
            val trimmed = raw.trim()
            if (trimmed.endsWith("%")) {
                val pct = trimmed.removeSuffix("%").trim().toDoubleOrNull() ?: return null
                return (pct / 100.0).coerceIn(0.0, 1.0)
            }
            return trimmed.toDoubleOrNull()?.coerceIn(0.0, 1.0)
        }

        private fun parsePercentOrUnitRatio(raw: String): Double? {
            val trimmed = raw.trim()
            if (trimmed.endsWith("%")) {
                return ((trimmed.removeSuffix("%").trim().toDoubleOrNull() ?: return null) / 100.0).coerceIn(0.0, 1.0)
            }
            val num = trimmed.toDoubleOrNull() ?: return null
            return if (num <= 1.0 && '.' in trimmed) num.coerceIn(0.0, 1.0) else (num / 100.0).coerceIn(0.0, 1.0)
        }

        private fun parseSassColorStatic(raw: String): SassColor? {
            val clean = raw.trim().lowercase(Locale.US)
            when (clean) {
                "transparent" -> return SassColor(0, 0, 0, 0.0)
                "white" -> return SassColor(255, 255, 255, 1.0)
                "black" -> return SassColor(0, 0, 0, 1.0)
                "red" -> return SassColor(255, 0, 0, 1.0)
                "green" -> return SassColor(0, 128, 0, 1.0)
                "blue" -> return SassColor(0, 0, 255, 1.0)
                "gray", "grey" -> return SassColor(128, 128, 128, 1.0)
                "yellow" -> return SassColor(255, 255, 0, 1.0)
                "cyan", "aqua" -> return SassColor(0, 255, 255, 1.0)
                "magenta", "fuchsia" -> return SassColor(255, 0, 255, 1.0)
                "orange" -> return SassColor(255, 165, 0, 1.0)
            }
            if (clean.startsWith("#")) {
                val hex = clean.removePrefix("#")
                return when (hex.length) {
                    3 -> {
                        val r = hex.substring(0, 1).repeat(2).toIntOrNull(16) ?: return null
                        val g = hex.substring(1, 2).repeat(2).toIntOrNull(16) ?: return null
                        val b = hex.substring(2, 3).repeat(2).toIntOrNull(16) ?: return null
                        SassColor(r, g, b, 1.0)
                    }
                    4 -> {
                        val r = hex.substring(0, 1).repeat(2).toIntOrNull(16) ?: return null
                        val g = hex.substring(1, 2).repeat(2).toIntOrNull(16) ?: return null
                        val b = hex.substring(2, 3).repeat(2).toIntOrNull(16) ?: return null
                        val a = (hex.substring(3, 4).repeat(2).toIntOrNull(16) ?: return null) / 255.0
                        SassColor(r, g, b, a)
                    }
                    6 -> {
                        val r = hex.substring(0, 2).toIntOrNull(16) ?: return null
                        val g = hex.substring(2, 4).toIntOrNull(16) ?: return null
                        val b = hex.substring(4, 6).toIntOrNull(16) ?: return null
                        SassColor(r, g, b, 1.0)
                    }
                    8 -> {
                        val r = hex.substring(0, 2).toIntOrNull(16) ?: return null
                        val g = hex.substring(2, 4).toIntOrNull(16) ?: return null
                        val b = hex.substring(4, 6).toIntOrNull(16) ?: return null
                        val a = (hex.substring(6, 8).toIntOrNull(16) ?: return null) / 255.0
                        SassColor(r, g, b, a)
                    }
                    else -> null
                }
            }
            val rgbMatch = Regex("""^rgba?\(\s*([0-9.%]+)\s*,\s*([0-9.%]+)\s*,\s*([0-9.%]+)(?:\s*,\s*([0-9.%]+))?\s*\)$""")
                .matchEntire(clean)
            if (rgbMatch != null) {
                val r = parseChannel255(rgbMatch.groupValues[1]) ?: return null
                val g = parseChannel255(rgbMatch.groupValues[2]) ?: return null
                val b = parseChannel255(rgbMatch.groupValues[3]) ?: return null
                val a = rgbMatch.groupValues[4].takeIf { it.isNotEmpty() }?.let { parseAlphaFactor(it) } ?: 1.0
                return SassColor(r, g, b, a)
            }
            return null
        }

        private fun formatSassColorStatic(color: SassColor, preferRgbaOnAlpha: Boolean): String {
            val r = color.r.coerceIn(0, 255)
            val g = color.g.coerceIn(0, 255)
            val b = color.b.coerceIn(0, 255)
            val a = color.a.coerceIn(0.0, 1.0)
            if (preferRgbaOnAlpha || a < 0.9999) {
                val roundedA = ((a * 1000.0).roundToInt() / 1000.0)
                val alphaStr = if (abs(roundedA - roundedA.toInt()) < 1e-6) {
                    roundedA.toInt().toString()
                } else {
                    roundedA.toString()
                }
                return "rgba($r, $g, $b, $alphaStr)"
            }
            return "#%02x%02x%02x".format(Locale.US, r, g, b)
        }

        private fun rgbToHslStatic(r255: Int, g255: Int, b255: Int): Triple<Double, Double, Double> {
            val r = r255 / 255.0
            val g = g255 / 255.0
            val b = b255 / 255.0
            val max = maxOf(r, g, b)
            val min = minOf(r, g, b)
            val l = (max + min) / 2.0
            if (abs(max - min) < 1e-9) {
                return Triple(0.0, 0.0, l)
            }
            val d = max - min
            val s = if (l > 0.5) d / (2.0 - max - min) else d / (max + min)
            val h = when (max) {
                r -> (g - b) / d + (if (g < b) 6.0 else 0.0)
                g -> (b - r) / d + 2.0
                else -> (r - g) / d + 4.0
            } / 6.0
            return Triple(h, s, l)
        }

        private fun hslToRgbStatic(h: Double, s: Double, l: Double): Triple<Int, Int, Int> {
            if (s <= 1e-9) {
                val v = (l * 255.0).roundToInt().coerceIn(0, 255)
                return Triple(v, v, v)
            }
            fun hue2rgb(p: Double, q: Double, tIn: Double): Double {
                var t = tIn
                if (t < 0.0) t += 1.0
                if (t > 1.0) t -= 1.0
                return when {
                    t < 1.0 / 6.0 -> p + (q - p) * 6.0 * t
                    t < 0.5 -> q
                    t < 2.0 / 3.0 -> p + (q - p) * (2.0 / 3.0 - t) * 6.0
                    else -> p
                }
            }
            val q = if (l < 0.5) l * (1.0 + s) else l + s - l * s
            val p = 2.0 * l - q
            val r = (hue2rgb(p, q, h + 1.0 / 3.0) * 255.0).roundToInt().coerceIn(0, 255)
            val g = (hue2rgb(p, q, h) * 255.0).roundToInt().coerceIn(0, 255)
            val b = (hue2rgb(p, q, h - 1.0 / 3.0) * 255.0).roundToInt().coerceIn(0, 255)
            return Triple(r, g, b)
        }

        private fun evaluateSassArithmeticOutsideCalcStatic(input: String, allowDashAndSlash: Boolean): String {
            // Protect calc(...) and url(...) spans so CSS calc() and URLs stay untouched
            val protectedSpans = mutableListOf<String>()
            val protectedRegex = Regex("""\b(?:calc|url|var)\([^()]*\)""", RegexOption.IGNORE_CASE)
            var working = input
            repeat(4) {
                working = protectedRegex.replace(working) { m ->
                    val token = "__GUI_PROTECTED_${protectedSpans.size}__"
                    protectedSpans.add(m.value)
                    token
                }
            }

            // Evaluate parenthesized math not preceded by function name characters: (10px + 4px) or ($w / 2)
            val parenMathRegex = Regex("""(?<![a-zA-Z0-9_-])\(\s*([^()]+?)\s*\)""")
            repeat(6) {
                var changed = false
                working = parenMathRegex.replace(working) { m ->
                    val inner = evaluateBinaryMathSequenceStatic(m.groupValues[1], allowDashAndSlash = true)
                    if (inner != null) {
                        changed = true
                        inner
                    } else {
                        m.value
                    }
                }
                if (!changed) return@repeat
            }

            val finalMath = if (allowDashAndSlash) {
                evaluateBinaryMathSequenceStatic(working, allowDashAndSlash = true) ?: working
            } else {
                // Only evaluate explicit + / * or spaced binary subtraction `-` in CSS property values (leaving aspect-ratio 16 / 9 and shorthands intact)
                val mulAddRegex = Regex("""(?<=^|[\s:(,])(-?\d+(?:\.\d+)?[a-z%]*)(?:\s*([+*])\s*|\s+(-)\s+)(-?\d+(?:\.\d+)?[a-z%]*)""")
                var cur = working
                repeat(4) {
                    var changed = false
                    cur = mulAddRegex.replace(cur) { m ->
                        val opChar = (m.groupValues[2].ifEmpty { m.groupValues[3] }).firstOrNull() ?: return@replace m.value
                        val eval = evaluateBinaryOpStatic(m.groupValues[1], opChar, m.groupValues[4])
                        if (eval != null) {
                            changed = true
                            eval
                        } else {
                            m.value
                        }
                    }
                    if (!changed) return@repeat
                }
                cur
            }

            var restored = finalMath
            for (idx in protectedSpans.indices.reversed()) {
                restored = restored.replace("__GUI_PROTECTED_${idx}__", protectedSpans[idx])
            }
            return restored
        }

        private fun evaluateBinaryMathSequenceStatic(expr: String, allowDashAndSlash: Boolean): String? {
            val trimmed = expr.trim()
            if (trimmed.isEmpty()) return null
            val ops = if (allowDashAndSlash) "[*/+-]" else "[+*]"
            val binRegex = Regex("""^\s*(-?\d+(?:\.\d+)?[a-z%]*)\s*($ops)\s*(-?\d+(?:\.\d+)?[a-z%]*)\s*$""")
            val m = binRegex.matchEntire(trimmed) ?: return null
            return evaluateBinaryOpStatic(m.groupValues[1], m.groupValues[2][0], m.groupValues[3])
        }

        private fun evaluateBinaryOpStatic(leftTok: String, op: Char, rightTok: String): String? {
            val numUnitRegex = Regex("""^(-?\d+(?:\.\d+)?)([a-z%]*)$""", RegexOption.IGNORE_CASE)
            val lMatch = numUnitRegex.matchEntire(leftTok.trim()) ?: return null
            val rMatch = numUnitRegex.matchEntire(rightTok.trim()) ?: return null
            val lv = lMatch.groupValues[1].toDoubleOrNull() ?: return null
            val rv = rMatch.groupValues[1].toDoubleOrNull() ?: return null
            val lu = lMatch.groupValues[2]
            val ru = rMatch.groupValues[2]
            val resultUnit: String
            val resVal: Double
            when (op) {
                '+' -> {
                    if (lu.isNotEmpty() && ru.isNotEmpty() && !lu.equals(ru, ignoreCase = true)) return null
                    resultUnit = lu.ifEmpty { ru }
                    resVal = lv + rv
                }
                '-' -> {
                    if (lu.isNotEmpty() && ru.isNotEmpty() && !lu.equals(ru, ignoreCase = true)) return null
                    resultUnit = lu.ifEmpty { ru }
                    resVal = lv - rv
                }
                '*' -> {
                    if (lu.isNotEmpty() && ru.isNotEmpty()) return null
                    resultUnit = lu.ifEmpty { ru }
                    resVal = lv * rv
                }
                '/' -> {
                    if (abs(rv) < 1e-12) return null
                    resultUnit = when {
                        lu.isNotEmpty() && ru.isEmpty() -> lu
                        lu.equals(ru, ignoreCase = true) -> ""
                        else -> return null
                    }
                    resVal = lv / rv
                }
                else -> return null
            }
            val rounded = ((resVal * 10000.0).roundToInt() / 10000.0)
            val numStr = if (abs(rounded - rounded.toLong()) < 1e-6) {
                rounded.toLong().toString()
            } else {
                rounded.toString()
            }
            return "$numStr$resultUnit"
        }

        internal fun resolveSassImportsStatic(file: File, visited: MutableSet<String>): String {
            val raw = file.readText(Charsets.UTF_8)
            val importRegex = Regex("""@(?:import|use)\s+["']([^"']+)["'](?:\s+as\s+[^;]+)?\s*;""")
            return importRegex.replace(raw) { match ->
                val importTarget = match.groupValues[1].trim()
                if (importTarget.startsWith("http://") || importTarget.startsWith("https://") || importTarget.endsWith(".css")) {
                    match.value
                } else {
                    val parentDir = file.parentFile ?: return@replace ""
                    val candidates = listOf(
                        File(parentDir, importTarget),
                        File(parentDir, "$importTarget.scss"),
                        File(parentDir, "$importTarget.sass"),
                        File(parentDir, "_$importTarget.scss"),
                        File(parentDir, "_$importTarget.sass"),
                        File(parentDir, "_$importTarget")
                    )
                    val resolved = candidates.firstOrNull { it.exists() && it.isFile }
                    if (resolved != null && visited.add(resolved.canonicalPath)) {
                        resolveSassImportsStatic(resolved, visited)
                    } else {
                        ""
                    }
                }
            }
        }
    }

    private fun escapeKotlinString(value: String): String = buildString {
        append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '$' -> append("\\$")
                else -> append(ch)
            }
        }
        append('"')
    }

    private fun buildBootstrapVariablesBlock(): String =
        """
        |:root {
        |  --bs-primary: #0d6efd;
        |  --bs-secondary: #6c757d;
        |  --bs-success: #198754;
        |  --bs-info: #0dcaf0;
        |  --bs-warning: #ffc107;
        |  --bs-danger: #dc3545;
        |  --bs-light: #f8f9fa;
        |  --bs-dark: #212529;
        |  --bs-border-radius-sm: 4px;
        |  --bs-border-radius: 6px;
        |  --bs-border-radius-lg: 8px;
        |  --bs-border-radius-xl: 12px;
        |  --bs-border-radius-2xl: 16px;
        |  --bs-border-radius-pill: 9999px;
        |}
        """.trimMargin()
}
