package com.nexustools.genericui.plugin

import java.io.File

/**
 * Gradle-time stylesheet compiler that turns `:common` + extension SCSS stylesheets into
 * `:system`-only `BlinkStyleSheet` Kotlin objects + `SystemPrecompiledStyleRegistry`, eliminating
 * raw CSS/SCSS string parsing at runtime on every backend.
 */
object GenericUiModuleStylePrecompiler {

    private data class ParsedModuleRule(
        val selector: String,
        val declarations: Map<String, String>,
        val specificity: Int,
        val mediaMinWidthPx: Int?,
        val mediaMaxWidthPx: Int?,
        val backendMask: Int
    )

    private fun buildNeutralSassVariables(): Map<String, String> {
        val light = GenericUiThemeConfig.defaultLightColors(GenericUiThemeConfig.DEFAULT_PRIMARY_COLOR)
        val dark = GenericUiThemeConfig.defaultDarkColors(GenericUiThemeConfig.DEFAULT_PRIMARY_COLOR)
        return GenericUiSassCompileTask.buildThemeScssVariables(
            activePalette = light,
            lightPalette = light,
            darkPalette = dark,
            modeName = "auto"
        )
    }

    @JvmStatic
    fun compileScssToWebCss(scssFile: File, minify: Boolean = false): String {
        val raw = GenericUiSassCompileTask.resolveSassImportsStatic(scssFile, mutableSetOf(scssFile.canonicalPath))
        return GenericUiSassCompileTask.transformSassSourceToCssStatic(
            source = raw,
            minifyOutput = minify,
            initialVariables = buildNeutralSassVariables(),
            targetBackendMask = GenericUiBackendStyleMask.WEB
        ).trim()
    }

    @JvmStatic
    @JvmOverloads
    fun precompileModuleStyleSheets(
        specs: List<Map<String, Any?>>,
        outputRootDir: File,
        allowedBackendMask: Int = GenericUiBackendStyleMask.SYSTEM
    ) {
        outputRootDir.deleteRecursively()
        val pkgName = "com.nexustools.genericui.system.style"
        val pkgDir = File(outputRootDir, pkgName.replace('.', '/')).apply { mkdirs() }
        val sassVars = buildNeutralSassVariables()
        val registeredObjects = mutableListOf<String>()

        for (spec in specs) {
            val scssFile = spec["scssFile"] as? File ?: continue
            if (!scssFile.isFile) continue
            val objectName = (spec["objectName"] as? String)?.trim().orEmpty()
            if (objectName.isEmpty()) continue
            val stylesheetName = (spec["stylesheetName"] as? String)?.trim().orEmpty().ifEmpty { "style" }
            val cssResourcePath = (spec["cssResourcePath"] as? String)?.trim().orEmpty()
            val canonicalRelPath = (spec["canonicalRelPath"] as? String)?.trim().orEmpty()
            val resourceId = (spec["resourceId"] as? Number)?.toInt() ?: continue
            val moduleGroupId = (spec["moduleGroupId"] as? String)?.trim().orEmpty()
            val genericUiResourceId = (spec["genericUiResourceId"] as? Number)?.toInt()
            val effectiveMask = (spec["allowedBackendMask"] as? Number)?.toInt() ?: allowedBackendMask

            val rawScss = GenericUiSassCompileTask.resolveSassImportsStatic(
                scssFile,
                mutableSetOf(scssFile.canonicalPath)
            )
            val compiledCss = GenericUiSassCompileTask.transformSassSourceToCssStatic(
                source = rawScss,
                minifyOutput = false,
                initialVariables = sassVars,
                targetBackendMask = effectiveMask
            )
            val (rules, keyframes) = parseFlatCss(compiledCss)
            val sortedRules = rules
                .filter { (it.backendMask and effectiveMask) != 0 }
                .sortedBy { it.specificity }

            val ktSource = emitBlinkStyleSheetKotlin(
                pkgName = pkgName,
                objectName = objectName,
                stylesheetName = stylesheetName,
                cssResourcePath = cssResourcePath,
                canonicalRelPath = canonicalRelPath,
                resourceId = resourceId,
                moduleGroupId = moduleGroupId,
                genericUiResourceId = genericUiResourceId,
                rules = sortedRules,
                keyframes = keyframes
            )
            File(pkgDir, "$objectName.kt").writeText(ktSource, Charsets.UTF_8)
            registeredObjects.add(objectName)
        }

        val registrySource = buildString {
            appendLine("package $pkgName")
            appendLine()
            appendLine("import com.nexustools.genericui.res.Resources")
            appendLine("import com.nexustools.genericui.resources.ResourceResolver")
            appendLine("import com.nexustools.genericui.resources.ResourceTable")
            appendLine()
            appendLine("/**")
            appendLine(" * Auto-generated `:system`-only registry of precompiled module stylesheets (`:common` + extensions).")
            appendLine(" */")
            appendLine("object SystemPrecompiledStyleRegistry {")
            appendLine("    private var initialized: Boolean = false")
            appendLine()
            appendLine("    init {")
            appendLine("        ResourceResolver.registerModuleInitializer { ensureInitialized() }")
            appendLine("    }")
            appendLine()
            appendLine("    fun ensureInitialized(table: ResourceTable = Resources.activeTable) {")
            appendLine("        if (initialized && table === Resources.activeTable) return")
            appendLine("        initialized = true")
            appendLine("        BlinkStyleEngine.ensureInstalled()")
            for (obj in registeredObjects) {
                appendLine("        $obj.register(table)")
            }
            appendLine("    }")
            appendLine("}")
        }
        File(pkgDir, "SystemPrecompiledStyleRegistry.kt").writeText(registrySource, Charsets.UTF_8)
    }

    @JvmStatic
    fun precompileAlienBootstrapStyleSheet(
        scssFile: File,
        outputRootDir: File
    ) {
        outputRootDir.deleteRecursively()
        val pkgName = "com.nexustools.genericui.ext.alien"
        val pkgDir = File(outputRootDir, pkgName.replace('.', '/')).apply { mkdirs() }
        val sassVars = buildNeutralSassVariables()
        val rawScss = GenericUiSassCompileTask.resolveSassImportsStatic(
            scssFile,
            mutableSetOf(scssFile.canonicalPath)
        )
        val compiledCss = GenericUiSassCompileTask.transformSassSourceToCssStatic(
            source = rawScss,
            minifyOutput = false,
            initialVariables = sassVars,
            targetBackendMask = GenericUiBackendStyleMask.ALL
        )
        val (rules, keyframes) = parseFlatCss(compiledCss)
        val sortedRules = rules.sortedBy { it.specificity }.map {
            GenericUiStyleKotlinCodegen.ParsedStyleRuleSpec(
                selector = it.selector,
                declarations = it.declarations,
                specificity = it.specificity,
                mediaMinWidthPx = it.mediaMinWidthPx,
                mediaMaxWidthPx = it.mediaMaxWidthPx,
                backendMask = it.backendMask
            )
        }
        val ktSource = buildString {
            appendLine("package $pkgName")
            appendLine()
            appendLine("import com.nexustools.genericui.enums.bootstrap.*")
            appendLine("import com.nexustools.genericui.enums.css.*")
            appendLine("import com.nexustools.genericui.enums.ui.ObjectFit")
            appendLine("import com.nexustools.genericui.style.color.RgbaColor")
            appendLine("import com.nexustools.genericui.style.css.*")
            appendLine("import com.nexustools.genericui.style.gradient.Gradient.GradientStop")
            appendLine("import com.nexustools.genericui.style.gradient.Gradient.LinearGradient")
            appendLine("import com.nexustools.genericui.style.gradient.Gradient.RadialGradient")
            appendLine("import com.nexustools.genericui.style.gradient.Gradient.RadialGradientShape")
            appendLine("import com.nexustools.genericui.style.transition.CssTimingFunction")
            appendLine("import com.nexustools.genericui.style.transition.CssTransitionSpec")
            appendLine()
            appendLine("/**")
            appendLine(" * Auto-generated build-time precompiled Bootstrap rule table for `:extensions:ui:alien`.")
            appendLine(" */")
            appendLine("internal object AlienGeneratedBootstrapRules {")
            GenericUiStyleKotlinCodegen.emitBlinkStyleSheetRulesAndKeyframes(
                sb = this,
                sortedRules = sortedRules,
                keyframes = keyframes,
                chunkSize = 25,
                useOverrideModifier = false
            )
            appendLine("}")
        }
        File(pkgDir, "AlienGeneratedBootstrapRules.kt").writeText(ktSource, Charsets.UTF_8)
    }

    private fun emitBlinkStyleSheetKotlin(
        pkgName: String,
        objectName: String,
        stylesheetName: String,
        cssResourcePath: String,
        canonicalRelPath: String,
        resourceId: Int,
        moduleGroupId: String,
        genericUiResourceId: Int?,
        rules: List<ParsedModuleRule>,
        keyframes: Map<String, Map<String, Map<String, String>>>
    ): String = buildString {
        appendLine("package $pkgName")
        appendLine()
        appendLine("import com.nexustools.genericui.enums.bootstrap.*")
        appendLine("import com.nexustools.genericui.enums.css.*")
        appendLine("import com.nexustools.genericui.enums.ui.ObjectFit")
        appendLine("import com.nexustools.genericui.res.Resources")
        appendLine("import com.nexustools.genericui.resources.ResourceTable")
        appendLine("import com.nexustools.genericui.resources.StyleResourceID")
        appendLine("import com.nexustools.genericui.style.color.RgbaColor")
        appendLine("import com.nexustools.genericui.style.css.*")
        appendLine("import com.nexustools.genericui.style.gradient.Gradient.GradientStop")
        appendLine("import com.nexustools.genericui.style.gradient.Gradient.LinearGradient")
        appendLine("import com.nexustools.genericui.style.gradient.Gradient.RadialGradient")
        appendLine("import com.nexustools.genericui.style.gradient.Gradient.RadialGradientShape")
        appendLine("import com.nexustools.genericui.style.transition.CssTimingFunction")
        appendLine("import com.nexustools.genericui.style.transition.CssTransitionSpec")
        appendLine()
        appendLine("/**")
        appendLine(" * Auto-generated `:system`-only precompiled [BlinkStyleSheet] for `${escapeKt(canonicalRelPath).trim('\"')}`.")
        appendLine(" */")
        appendLine("object $objectName : BlinkStyleSheet() {")
        appendLine("    override val name: String = ${escapeKt(stylesheetName)}")
        appendLine()
        appendLine("    override val cssResourcePath: String = ${escapeKt(cssResourcePath)}")
        appendLine()
        appendLine("    override val rawCss: String = \"\"")
        appendLine()
        appendLine(
            "    val resourceId: StyleResourceID = StyleResourceID(0x${resourceId.toString(16)}, " +
                "${escapeKt(stylesheetName)}, ${escapeKt(canonicalRelPath)}, ${escapeKt(moduleGroupId)})"
        )
        appendLine()
        val codegenRules = rules.map {
            GenericUiStyleKotlinCodegen.ParsedStyleRuleSpec(
                selector = it.selector,
                declarations = it.declarations,
                specificity = it.specificity,
                mediaMinWidthPx = it.mediaMinWidthPx,
                mediaMaxWidthPx = it.mediaMaxWidthPx,
                backendMask = it.backendMask
            )
        }
        GenericUiStyleKotlinCodegen.emitBlinkStyleSheetRulesAndKeyframes(
            sb = this,
            sortedRules = codegenRules,
            keyframes = keyframes,
            chunkSize = 25
        )
        appendLine()
        appendLine("    override val ruleSet: BlinkRuleBucketMap by lazy { BlinkRuleBucketMap.fromCompiledStyleRules(compiledRules) }")
        appendLine()
        appendLine("    override val styleSheet: CssStyleSheet by lazy {")
        appendLine("        CssStyleSheet(")
        appendLine("            rules = compiledRules.map { it.toCssRule() },")
        appendLine("            keyframes = keyframes,")
        appendLine("            isPrecompiled = true,")
        appendLine("            sourceCssText = \"\"")
        appendLine("        ).also { sheet ->")
        appendLine("            BlinkStyleEngine.registerRuleSet(sheet, ruleSet)")
        appendLine("        }")
        appendLine("    }")
        appendLine()
        appendLine("    fun register(table: ResourceTable = Resources.activeTable) {")
        appendLine("        BlinkStyleEngine.ensureInstalled()")
        appendLine("        table.registerStyleSheet(resourceId, this)")
        appendLine("        StyleSheetRegistry.register(name, cssResourcePath, resourceId, this)")
        if (genericUiResourceId != null) {
            appendLine(
                "        val genericUiId = StyleResourceID(0x${genericUiResourceId.toString(16)}, " +
                    "\"genericui\", \"gui/styles/genericui.css\", \"genericui\")"
            )
            appendLine("        table.registerStyleSheet(genericUiId, this)")
            appendLine("        StyleSheetRegistry.register(\"genericui.css\", \"gui/genericui.css\", genericUiId, this)")
            appendLine("        StyleSheetRegistry.register(\"gui/styles/style.css\", cssResourcePath, resourceId, this)")
        } else if (moduleGroupId == "genericui") {
            appendLine("        StyleSheetRegistry.register(\"genericui.css\", \"gui/genericui.css\", resourceId, this)")
            appendLine("        StyleSheetRegistry.register(\"gui/styles/style.css\", cssResourcePath, resourceId, this)")
        }
        appendLine("        BlinkStyleEngine.registerStyleSheet(this)")
        appendLine("    }")
        appendLine("}")
    }

    private fun parseFlatCss(cssText: String): Pair<List<ParsedModuleRule>, Map<String, Map<String, Map<String, String>>>> {
        val rules = mutableListOf<ParsedModuleRule>()
        val keyframes = linkedMapOf<String, Map<String, Map<String, String>>>()

        fun stripComments(src: String): String {
            val sb = StringBuilder(src.length)
            var i = 0
            val n = src.length
            var inSingle = false
            var inDouble = false
            while (i < n) {
                val ch = src[i]
                if (inSingle) {
                    sb.append(ch)
                    if (ch == '\\' && i + 1 < n) sb.append(src[++i]) else if (ch == '\'') inSingle = false
                    i++; continue
                }
                if (inDouble) {
                    sb.append(ch)
                    if (ch == '\\' && i + 1 < n) sb.append(src[++i]) else if (ch == '"') inDouble = false
                    i++; continue
                }
                if (ch == '\'') { inSingle = true; sb.append(ch); i++ }
                else if (ch == '"') { inDouble = true; sb.append(ch); i++ }
                else if (ch == '/' && i + 1 < n && src[i + 1] == '*') {
                    i += 2
                    while (i + 1 < n && !(src[i] == '*' && src[i + 1] == '/')) i++
                    i += 2
                } else if (ch == '/' && i + 1 < n && src[i + 1] == '/') {
                    i += 2
                    while (i < n && src[i] != '\n') i++
                } else { sb.append(ch); i++ }
            }
            return sb.toString()
        }

        fun computeSpec(selector: String): Int {
            val cleaned = selector.trim()
            if (cleaned == "*") return 0
            val norm = cleaned
                .replace(Regex(":not\\(", RegexOption.IGNORE_CASE), "(")
                .replace("genericui\\:", "genericui_")
                .replace("genericui:", "genericui_")
            val ids = norm.count { it == '#' }
            val classes = norm.count { it == '.' || it == '[' || it == ':' }
            val elements = norm.split(Regex("[\\s>+~]+"))
                .map { it.replace(Regex(":.*"), "").replace("(", "").replace(")", "") }
                .count { tok -> tok.isNotEmpty() && tok != "*" && !tok.startsWith(".") && !tok.startsWith("#") }
            return ids * 10000 + classes * 100 + elements
        }

        fun parseKfBody(body: String): Map<String, Map<String, String>> {
            val frames = linkedMapOf<String, LinkedHashMap<String, String>>()
            var i = 0
            val n = body.length
            while (i < n) {
                while (i < n && body[i].isWhitespace()) i++
                if (i >= n) break
                val start = i
                while (i < n && body[i] != '{') i++
                if (i >= n) break
                val hdr = body.substring(start, i).trim()
                val fStart = i + 1
                var depth = 1
                i++
                while (i < n && depth > 0) {
                    if (body[i] == '{') depth++ else if (body[i] == '}') depth--
                    i++
                }
                val fBody = body.substring(fStart, (i - 1).coerceAtLeast(fStart)).trim()
                val decls = GenericUiSassCompileTask.parseDeclarationsStatic(fBody)
                if (decls.isNotEmpty() && hdr.isNotEmpty()) {
                    for (stop in GenericUiSassCompileTask.splitTopLevelCommasStatic(hdr)) {
                        val cleanStop = stop.trim()
                        if (cleanStop.isNotEmpty()) frames.getOrPut(cleanStop) { LinkedHashMap() }.putAll(decls)
                    }
                }
            }
            return frames
        }

        fun parseBlock(blockText: String, minW: Int?, maxW: Int?, mask: Int) {
            var i = 0
            val n = blockText.length
            while (i < n) {
                while (i < n && blockText[i].isWhitespace()) i++
                if (i >= n) break
                val hStart = i
                var inS = false
                var inD = false
                while (i < n) {
                    val ch = blockText[i]
                    if (inS) { if (ch == '\\' && i + 1 < n) { i += 2; continue }; if (ch == '\'') inS = false }
                    else if (inD) { if (ch == '\\' && i + 1 < n) { i += 2; continue }; if (ch == '"') inD = false }
                    else { if (ch == '\'') inS = true else if (ch == '"') inD = true else if (ch == '{') break }
                    i++
                }
                if (i >= n) break
                val header = blockText.substring(hStart, i).trim()
                val bStart = i + 1
                var depth = 1
                i++
                var bS = false
                var bD = false
                while (i < n && depth > 0) {
                    val ch = blockText[i]
                    if (bS) { if (ch == '\\' && i + 1 < n) { i += 2; continue }; if (ch == '\'') bS = false }
                    else if (bD) { if (ch == '\\' && i + 1 < n) { i += 2; continue }; if (ch == '"') bD = false }
                    else {
                        when (ch) {
                            '\'' -> bS = true
                            '"' -> bD = true
                            '{' -> depth++
                            '}' -> depth--
                        }
                    }
                    i++
                }
                val body = blockText.substring(bStart, (i - 1).coerceAtLeast(bStart)).trim()
                when {
                    header.startsWith("@keyframes", ignoreCase = true) ||
                        header.startsWith("@-webkit-keyframes", ignoreCase = true) -> {
                        val anim = header.replace(Regex("^@(?:-[a-z]+-)?keyframes\\s+", RegexOption.IGNORE_CASE), "")
                            .trim().trim('"', '\'')
                        val frames = parseKfBody(body)
                        if (anim.isNotEmpty() && frames.isNotEmpty()) keyframes[anim] = frames
                    }
                    header.startsWith("@media", ignoreCase = true) -> {
                        val rMin = Regex("min-width\\s*:\\s*(\\d+)px", RegexOption.IGNORE_CASE).find(header)?.groupValues?.get(1)?.toIntOrNull()
                        val rMax = Regex("max-width\\s*:\\s*(\\d+)px", RegexOption.IGNORE_CASE).find(header)?.groupValues?.get(1)?.toIntOrNull()
                        parseBlock(body, rMin ?: minW, rMax ?: maxW, mask)
                    }
                    else -> {
                        val dirMask = GenericUiBackendStyleMask.parseDirectiveHeader(header)
                        if (dirMask != null) {
                            val nextMask = mask and dirMask
                            if (nextMask != 0) parseBlock(body, minW, maxW, nextMask)
                        } else if (header.isNotEmpty()) {
                            val decls = GenericUiSassCompileTask.parseDeclarationsStatic(body)
                            for (rawSel in GenericUiSassCompileTask.splitTopLevelCommasStatic(header)) {
                                val sel = GenericUiSassCompileTask.sanitizeSelectorOrNull(rawSel) ?: continue
                                rules.add(ParsedModuleRule(sel, decls, computeSpec(sel), minW, maxW, mask))
                            }
                        }
                    }
                }
            }
        }

        parseBlock(stripComments(cssText), null, null, GenericUiBackendStyleMask.ALL)
        return rules to keyframes
    }

    private fun escapeKt(value: String): String = buildString {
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
}
