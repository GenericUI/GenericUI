package com.nexustools.genericui.ide.generator

import com.nexustools.genericui.ide.model.ExtensionSelection
import com.nexustools.genericui.ide.model.GenericUiExtensionCatalog
import com.nexustools.genericui.ide.model.GenericUiExtensionDescriptor
import com.nexustools.genericui.ide.model.GenericUiProjectConfig
import com.nexustools.genericui.ide.model.GenericUiTargetBackend
import com.nexustools.knode.idea.generator.KNodeBuildFileInspector
import com.nexustools.knode.idea.generator.KNodeBuildInspectionResult
import com.nexustools.knode.idea.model.KNodeExtensionModule
import java.nio.file.Paths

/**
 * Parses an existing `build.gradle.kts` file to inspect which [GenericUiTargetBackend]s,
 * metadata-driven [ExtensionSelection]s, `custom(":...")` module paths, preserved unknown/third-party
 * `extensions { ... }` statements/blocks, and embedded `knode` modules/extensions are enabled,
 * and updates `build.gradle.kts` in-place non-destructively when the user saves changes.
 */
open class GenericUiBuildFileInspector(
    private val genericUiScriptGenerator: GenericUiGradleScriptGenerator = GenericUiGradleScriptGenerator(),
    private val defaultCatalog: GenericUiExtensionCatalog = GenericUiExtensionCatalog.discover()
) : KNodeBuildFileInspector(genericUiScriptGenerator) {

    /**
     * Parses the `backends { ... }` section inside `genericui { ... }` of [buildGradleKtsContent]
     * and returns the set of enabled [GenericUiTargetBackend]s.
     */
    fun parseSelectedBackends(buildGradleKtsContent: String): Set<GenericUiTargetBackend> {
        val genericUiBody = extractGenericUiBody(buildGradleKtsContent)
        val backendsBlock = extractDirectChildBlockContent(genericUiBody, "backends") ?: return emptySet()
        val result = linkedSetOf<GenericUiTargetBackend>()

        if (Regex("""\ballExceptSwing\s*\(""").containsMatchIn(backendsBlock)) {
            result.addAll(GenericUiTargetBackend.allExceptSwingSet())
        }
        if (
            Regex("""\ballDesktopExceptSwing\s*\(""").containsMatchIn(backendsBlock) ||
            Regex("""\ballNativeDesktop\s*\(""").containsMatchIn(backendsBlock)
        ) {
            result.addAll(GenericUiTargetBackend.desktopExceptSwingSet())
        }
        if (Regex("""\ballDesktop\s*\(""").containsMatchIn(backendsBlock)) {
            result.addAll(GenericUiTargetBackend.desktopAllSet())
        }
        if (Regex("""\ballMobile\s*\(""").containsMatchIn(backendsBlock)) {
            result.addAll(GenericUiTargetBackend.mobileSet())
        }
        if (Regex("""\ball\s*\(\s*\)""").containsMatchIn(backendsBlock)) {
            result.addAll(GenericUiTargetBackend.allSet())
        }

        for (backend in GenericUiTargetBackend.entries) {
            val callPattern = Regex("""\b${backend.dslMethodName}\s*(\(\s*(true|false)?\s*\)|\{)""")
            for (match in callPattern.findAll(backendsBlock)) {
                val arg = match.groupValues.getOrNull(2)?.trim()
                if (arg == "false") {
                    result.remove(backend)
                } else {
                    result.add(backend)
                }
            }
        }

        val macAliasPattern = Regex("""\bmac\s*(\(\s*(true|false)?\s*\)|\{)""")
        for (match in macAliasPattern.findAll(backendsBlock)) {
            val arg = match.groupValues.getOrNull(2)?.trim()
            if (arg == "false") {
                result.remove(GenericUiTargetBackend.MACOS)
            } else {
                result.add(GenericUiTargetBackend.MACOS)
            }
        }

        val ipadAliasPattern = Regex("""\bipad\s*(\(\s*(true|false)?\s*\)|\{)""")
        for (match in ipadAliasPattern.findAll(backendsBlock)) {
            val arg = match.groupValues.getOrNull(2)?.trim()
            if (arg == "false") {
                result.remove(GenericUiTargetBackend.IPADOS)
            } else {
                result.add(GenericUiTargetBackend.IPADOS)
            }
        }

        return GenericUiTargetBackend.entries.filter { it in result }.toCollection(LinkedHashSet())
    }

    /**
     * Parses all `extensions { ... }` sections inside `genericui { ... }` of [buildGradleKtsContent]
     * using [catalog], returning catalog-resolved selections, `customPaths`, configured extension
     * blocks, and verbatim preserved unknown statements/blocks.
     */
    fun parseExtensionsBlock(
        buildGradleKtsContent: String,
        catalog: GenericUiExtensionCatalog = defaultCatalog
    ): ParsedExtensionsBlock {
        val backends = parseSelectedBackends(buildGradleKtsContent)
        val genericUiBody = extractGenericUiBody(buildGradleKtsContent)
        val extensionBlocks = extractAllDirectChildBlockContents(genericUiBody, "extensions")
        if (extensionBlocks.isEmpty()) return ParsedExtensionsBlock()

        val directCatalogSelections = linkedSetOf<ExtensionSelection>()
        val customSelections = linkedMapOf<String, ExtensionSelection>()
        val customPaths = linkedSetOf<String>()
        val configuredBlocks = linkedMapOf<String, String>()
        val preservedStatements = mutableListOf<String>()
        var enableAllRequested = false

        for (extensionsBlock in extensionBlocks) {
            var i = 0
            val n = extensionsBlock.length
            var inLineComment = false
            var inBlockComment = false
            var inString = false

            while (i < n) {
                val c = extensionsBlock[i]
                val next = if (i + 1 < n) extensionsBlock[i + 1] else '\u0000'
                when {
                    inLineComment -> {
                        if (c == '\n') inLineComment = false
                        i++
                    }
                    inBlockComment -> {
                        if (c == '*' && next == '/') {
                            inBlockComment = false
                            i += 2
                        } else {
                            i++
                        }
                    }
                    inString -> {
                        if (c == '\\') {
                            i += 2
                        } else {
                            if (c == '"') inString = false
                            i++
                        }
                    }
                    c == '/' && next == '/' -> {
                        inLineComment = true
                        i += 2
                    }
                    c == '/' && next == '*' -> {
                        inBlockComment = true
                        i += 2
                    }
                    c == '"' -> {
                        inString = true
                        i++
                    }
                    c == ';' || c.isWhitespace() -> {
                        i++
                    }
                    c.isLetter() || c == '_' -> {
                        val identStart = i
                        while (i < n && (extensionsBlock[i].isLetterOrDigit() || extensionsBlock[i] == '_')) i++
                        val ident = extensionsBlock.substring(identStart, i)
                        val afterIdent = skipWhitespaceAndComments(extensionsBlock, i)
                        if (afterIdent >= n) {
                            val rawToken = normalizeExtractedStatement(extensionsBlock, identStart, i)
                            if (rawToken.isNotEmpty()) {
                                preservedStatements.add(rawToken)
                            }
                            i = afterIdent
                            continue
                        }

                        when (extensionsBlock[afterIdent]) {
                            '(' -> {
                                val closeParen = findMatchingCloseDelimiter(extensionsBlock, afterIdent, '(', ')')
                                if (closeParen == null) {
                                    i = afterIdent + 1
                                    continue
                                }
                                val args = extensionsBlock.substring(afterIdent + 1, closeParen)
                                val afterParen = skipWhitespaceAndComments(extensionsBlock, closeParen + 1)
                                var blockBody: String? = null
                                val statementEnd = if (afterParen < n && extensionsBlock[afterParen] == '{') {
                                    val closeBrace = findMatchingCloseBrace(extensionsBlock, afterParen)
                                    if (closeBrace != null) {
                                        blockBody = extensionsBlock.substring(afterParen + 1, closeBrace)
                                        closeBrace + 1
                                    } else {
                                        closeParen + 1
                                    }
                                } else {
                                    closeParen + 1
                                }

                                val blockDisabled = blockBody != null && hasTopLevelEnabledFalse(blockBody)
                                val callDisabled = isFalseCallArg(args) || blockDisabled

                                if (ident.equals("enableAll", ignoreCase = true)) {
                                    if (!callDisabled) {
                                        enableAllRequested = true
                                        for (desc in catalog.all()) {
                                            directCatalogSelections.add(desc.toSelection())
                                        }
                                    }
                                } else if (ident.equals("custom", ignoreCase = true)) {
                                    handleCustomExtensionCall(
                                        args = args,
                                        catalog = catalog,
                                        directCatalogSelections = directCatalogSelections,
                                        customSelections = customSelections,
                                        customPaths = customPaths
                                    )
                                } else {
                                    val matchedDesc = catalog.findByCallName(ident)
                                    if (matchedDesc != null) {
                                        if (callDisabled) {
                                            directCatalogSelections.removeAll { matchedDesc.matchesIdentifier(it.modulePath.ifBlank { it.extensionId }) }
                                            configuredBlocks.remove(matchedDesc.id)
                                        } else {
                                            directCatalogSelections.add(matchedDesc.toSelection())
                                            val hasConfigBody = blockBody != null || hasNonBooleanCallArgs(args)
                                            if (hasConfigBody) {
                                                configuredBlocks[matchedDesc.id] =
                                                    normalizeExtractedStatement(extensionsBlock, identStart, statementEnd)
                                            }
                                        }
                                    } else {
                                        val preserved = normalizeExtractedStatement(extensionsBlock, identStart, statementEnd)
                                        if (preserved.isNotEmpty()) {
                                            preservedStatements.add(preserved)
                                        }
                                    }
                                }
                                i = statementEnd
                            }
                            '{' -> {
                                val closeBrace = findMatchingCloseBrace(extensionsBlock, afterIdent)
                                if (closeBrace == null) {
                                    i = afterIdent + 1
                                    continue
                                }
                                val statementEnd = closeBrace + 1
                                val body = extensionsBlock.substring(afterIdent + 1, closeBrace)
                                val matchedDesc = catalog.findByCallName(ident)
                                if (matchedDesc != null) {
                                    if (hasTopLevelEnabledFalse(body)) {
                                        directCatalogSelections.removeAll { matchedDesc.matchesIdentifier(it.modulePath.ifBlank { it.extensionId }) }
                                        configuredBlocks.remove(matchedDesc.id)
                                    } else {
                                        directCatalogSelections.add(matchedDesc.toSelection())
                                        configuredBlocks[matchedDesc.id] =
                                            normalizeExtractedStatement(extensionsBlock, identStart, statementEnd)
                                    }
                                } else {
                                    val preserved = normalizeExtractedStatement(extensionsBlock, identStart, statementEnd)
                                    if (preserved.isNotEmpty()) {
                                        preservedStatements.add(preserved)
                                    }
                                }
                                i = statementEnd
                            }
                            '=' -> {
                                val (rawRhs, statementEnd) = readStatementAssignmentEnd(extensionsBlock, afterIdent + 1)
                                val cleanedRhs = stripCommentsAndStrings(rawRhs, stripNestedBraces = false).trim()
                                val matchedDesc = catalog.findByPropertyName(ident)
                                if (matchedDesc != null && (cleanedRhs.equals("true", ignoreCase = true) || cleanedRhs.equals("false", ignoreCase = true))) {
                                    if (cleanedRhs.equals("false", ignoreCase = true)) {
                                        directCatalogSelections.removeAll { matchedDesc.matchesIdentifier(it.modulePath.ifBlank { it.extensionId }) }
                                        configuredBlocks.remove(matchedDesc.id)
                                    } else {
                                        directCatalogSelections.add(matchedDesc.toSelection())
                                    }
                                } else {
                                    val preserved = normalizeExtractedStatement(extensionsBlock, identStart, statementEnd)
                                    if (preserved.isNotEmpty()) {
                                        preservedStatements.add(preserved)
                                    }
                                }
                                i = statementEnd
                            }
                            else -> {
                                val statementEnd = findTopLevelStatementEnd(extensionsBlock, identStart)
                                val preserved = normalizeExtractedStatement(extensionsBlock, identStart, statementEnd)
                                if (preserved.isNotEmpty()) {
                                    preservedStatements.add(preserved)
                                }
                                i = statementEnd
                            }
                        }
                    }
                    c == '{' -> {
                        val closeBrace = findMatchingCloseBrace(extensionsBlock, i)
                        i = (closeBrace ?: i) + 1
                    }
                    c == '(' -> {
                        val closeParen = findMatchingCloseDelimiter(extensionsBlock, i, '(', ')')
                        i = (closeParen ?: i) + 1
                    }
                    else -> i++
                }
            }
        }

        val resolvedCatalogSelections = if (enableAllRequested && backends.isEmpty()) {
            catalog.all().mapTo(LinkedHashSet()) { it.toSelection() }
        } else {
            catalog.resolveTransitive(directCatalogSelections, backends)
        }

        val combinedSelections = linkedSetOf<ExtensionSelection>()
        combinedSelections.addAll(resolvedCatalogSelections)
        val existingKeys = combinedSelections.mapTo(HashSet()) { it.canonicalKey }
        for ((key, customSel) in customSelections) {
            if (key !in existingKeys) {
                combinedSelections.add(customSel)
            }
        }

        return ParsedExtensionsBlock(
            selectedExtensions = combinedSelections,
            customPaths = customPaths,
            configuredBlocks = configuredBlocks,
            preservedStatements = preservedStatements
        )
    }

    /**
     * Parses `extensions { ... }` inside `genericui { ... }` and returns the resolved set of
     * enabled [ExtensionSelection] entries.
     */
    fun parseSelectedExtensions(
        buildGradleKtsContent: String,
        catalog: GenericUiExtensionCatalog = defaultCatalog
    ): Set<ExtensionSelection> = parseExtensionsBlock(buildGradleKtsContent, catalog).selectedExtensions

    /**
     * Inspects a complete `build.gradle.kts` file and reconstructs a [GenericUiProjectConfig],
     * discovering workspace/project descriptors when [catalog] is not explicitly supplied.
     */
    fun inspectBuildGradleKts(
        buildGradleKtsContent: String,
        projectName: String = "GenericUiApp",
        projectRootPath: String = ".",
        catalog: GenericUiExtensionCatalog? = null
    ): GenericUiProjectConfig {
        val effectiveCatalog = resolveCatalogForProject(projectRootPath, catalog)
        val genericUiBody = extractGenericUiBody(buildGradleKtsContent)
        val appMetadataBlock = extractDirectChildBlockContent(genericUiBody, "app")
        val appId = appMetadataBlock?.let {
            Regex("""\bid\s*=\s*"([^"]+)"""").find(it)?.groupValues?.get(1)
        }
        val appName = appMetadataBlock?.let {
            Regex("""\bname\s*=\s*"([^"]+)"""").find(it)?.groupValues?.get(1)
        }

        val groupMatch = Regex("""group\s*=\s*"([^"]+)"""").find(buildGradleKtsContent)
        val packageName = appId ?: groupMatch?.groupValues?.get(1) ?: "com.example.app"

        val appBlock = extractDirectChildBlockContent(genericUiBody, "application")
        val resolvedProjectName = appName ?: appBlock?.let {
            Regex("""baseName\s*=\s*"([^"]+)"""").find(it)?.groupValues?.get(1)
        } ?: projectName

        val backends = parseSelectedBackends(buildGradleKtsContent)
        val parsedExtensions = parseExtensionsBlock(buildGradleKtsContent, effectiveCatalog)

        val backendsBlock = extractDirectChildBlockContent(genericUiBody, "backends")
        val swingBlock = backendsBlock?.let { extractDirectChildBlockContent(it, "swing") }
        val swingUseLwjglGL = if (swingBlock != null) {
            !Regex("""\buseLwjglGL\s*=\s*false\b""").containsMatchIn(swingBlock)
        } else {
            false
        }
        val swingUseVulkan = if (swingBlock != null) {
            !Regex("""\buseVulkan\s*=\s*false\b""").containsMatchIn(swingBlock)
        } else {
            false
        }

        val graphicsBlock = extractDirectChildBlockContent(genericUiBody, "graphics")
        val bundleAngleOnWindows = if (graphicsBlock != null) {
            !Regex("""\bbundleAngleOnWindows\s*=\s*false\b""").containsMatchIn(graphicsBlock)
        } else {
            false
        }
        val bundleMoltenVkOnApple = if (graphicsBlock != null) {
            !Regex("""\bbundleMoltenVkOnApple\s*=\s*false\b""").containsMatchIn(graphicsBlock)
        } else {
            false
        }
        val bundleShaderc = if (graphicsBlock != null) {
            !Regex("""\bbundleShaderc\s*=\s*false\b""").containsMatchIn(graphicsBlock)
        } else {
            false
        }

        val themeBlock = extractDirectChildBlockContent(genericUiBody, "theme")
        val themeMode = themeBlock?.let {
            Regex("""\bmode\s*=\s*"([^"]+)"""").find(it)?.groupValues?.get(1)
        } ?: "auto"
        val themeStyleSheet = themeBlock?.let {
            Regex("""\bstyleSheet\s*=\s*"([^"]+)"""").find(it)?.groupValues?.get(1)
        }

        val stylesBlock = extractDirectChildBlockContent(genericUiBody, "styles")
        val compileSass = stylesBlock?.let {
            !Regex("""compileSass\s*=\s*false""").containsMatchIn(it)
        } ?: true
        val stylesGlobalStyleSheet = stylesBlock?.let {
            Regex("""\bglobalStyleSheet\s*=\s*"([^"]+)"""").find(it)?.groupValues?.get(1)
        }
        val globalStyleSheet = stylesGlobalStyleSheet ?: themeStyleSheet ?: "styles/main.scss"

        val testingBlock = extractDirectChildBlockContent(genericUiBody, "testing")
        val enableTesting = testingBlock?.let {
            !Regex("""\benabled\s*=\s*false""").containsMatchIn(it)
        } ?: true

        val windowBlock = extractDirectChildBlockContent(genericUiBody, "window")
        val windowAlwaysOnTop = parseWindowAlwaysOnTop(windowBlock)
        val (aspectWidth, aspectHeight) = parseWindowAspectRatio(windowBlock)

        val desktopBlock = extractDirectChildBlockContent(genericUiBody, "desktop")
        val appleIcon = findStringProperty(appBlock, "appleIcon")
            ?: findStringProperty(desktopBlock, "appleIcon")
            ?: findStringProperty(genericUiBody, "appleIcon")
            ?: ""

        val macosBlock = extractDirectChildBlockContent(genericUiBody, "macos")
            ?: extractDirectChildBlockContent(genericUiBody, "mac")
        val macIcon = findStringProperty(macosBlock, "icon")
            ?: findStringProperty(appBlock, "macIcon")
            ?: findStringProperty(appBlock, "macosIcon")
            ?: findStringProperty(desktopBlock, "macIcon")
            ?: findStringProperty(desktopBlock, "macosIcon")
            ?: ""

        val iosBlock = extractDirectChildBlockContent(genericUiBody, "ios")
        val iosIcon = findStringProperty(iosBlock, "icon")
            ?: findStringProperty(appBlock, "iosIcon")
            ?: findStringProperty(desktopBlock, "iosIcon")
            ?: ""

        val ipadosBlock = extractDirectChildBlockContent(genericUiBody, "ipados")
            ?: extractDirectChildBlockContent(genericUiBody, "ipad")
        val ipadosIcon = findStringProperty(ipadosBlock, "icon")
            ?: findStringProperty(appBlock, "ipadosIcon")
            ?: findStringProperty(appBlock, "ipadIcon")
            ?: findStringProperty(desktopBlock, "ipadosIcon")
            ?: findStringProperty(desktopBlock, "ipadIcon")
            ?: ""

        val knodeBlockBody = extractDirectChildBlockContent(genericUiBody, "knode")
            ?: extractDirectChildBlockContent(buildGradleKtsContent, "knode")
        val knodeInspection: KNodeBuildInspectionResult? = knodeBlockBody?.let {
            super.inspect("knode {\n$it\n}")
        }
        val autoRequiredKNode = effectiveCatalog.resolveDescriptors(parsedExtensions.selectedExtensions, backends)
            .flatMapTo(linkedSetOf()) { it.autoRequiredKNodeExtensions() } +
            KNodeExtensionModule.BINARY_CODECS
        val extraKNodeExtensions = knodeInspection?.extensions
            ?.filterTo(LinkedHashSet()) { it !in autoRequiredKNode }
            ?: linkedSetOf()
        val extraKNodeModules = knodeInspection?.modules
            ?.filterTo(LinkedHashSet()) { it !in GenericUiProjectConfig.CORE_KNODE_MODULES }
            ?: linkedSetOf()

        return GenericUiProjectConfig(
            projectName = resolvedProjectName,
            packageName = packageName,
            projectRootPath = projectRootPath,
            selectedBackends = backends,
            selectedExtensions = parsedExtensions.selectedExtensions,
            customExtensionPaths = parsedExtensions.customPaths,
            configuredExtensionBlocks = parsedExtensions.configuredBlocks,
            preservedExtensionStatements = parsedExtensions.preservedStatements,
            selectedExtraKNodeExtensions = extraKNodeExtensions,
            selectedExtraKNodeModules = extraKNodeModules,
            compileSass = compileSass,
            swingUseLwjglGL = swingUseLwjglGL,
            swingUseVulkan = swingUseVulkan,
            bundleAngleOnWindows = bundleAngleOnWindows,
            bundleMoltenVkOnApple = bundleMoltenVkOnApple,
            bundleShaderc = bundleShaderc,
            themeMode = themeMode,
            globalStyleSheet = globalStyleSheet,
            enableTesting = enableTesting,
            windowAlwaysOnTop = windowAlwaysOnTop,
            windowAspectRatioWidth = aspectWidth,
            windowAspectRatioHeight = aspectHeight,
            appleIcon = appleIcon,
            macIcon = macIcon,
            iosIcon = iosIcon,
            ipadosIcon = ipadosIcon
        )
    }

    /**
     * Updates an existing `build.gradle.kts` content in-place by replacing the `genericui { ... }`
     * DSL block to match [updatedConfig].
     */
    fun updateBuildGradleKts(
        existingBuildGradleKts: String,
        updatedConfig: GenericUiProjectConfig,
        catalog: GenericUiExtensionCatalog? = null
    ): String {
        val resolvedCatalog = catalog ?: resolveCatalogForConfig(updatedConfig)
        val newGenericUiBlock = genericUiScriptGenerator.generateGenericUiDslBlock(updatedConfig, resolvedCatalog)
        return replaceTopLevelBlock(existingBuildGradleKts, "genericui", newGenericUiBlock)
    }

    private fun resolveCatalogForConfig(config: GenericUiProjectConfig): GenericUiExtensionCatalog {
        if (config.genericUiLibPath.isNotBlank() || config.projectRootPath.isNotBlank()) {
            val discovered = config.discoverCatalog()
            if (!discovered.isEmpty()) return discovered
        }
        return defaultCatalog
    }

    private fun resolveCatalogForProject(
        projectRootPath: String,
        explicitCatalog: GenericUiExtensionCatalog?
    ): GenericUiExtensionCatalog {
        if (explicitCatalog != null) return explicitCatalog
        val trimmed = projectRootPath.trim()
        if (trimmed.isNotEmpty() && trimmed != ".") {
            val discovered = GenericUiExtensionCatalog.discover(
                projectRootDir = Paths.get(trimmed)
            )
            if (!discovered.isEmpty()) return discovered
        }
        return defaultCatalog
    }

    private fun parseWindowAlwaysOnTop(windowBlock: String?): Boolean {
        if (windowBlock == null) return false
        val assignMatch = Regex("""\balwaysOnTop\s*=\s*(true|false)""").find(windowBlock)
        if (assignMatch != null) {
            return assignMatch.groupValues[1] == "true"
        }
        val callMatch = Regex("""\balwaysOnTop\s*\(\s*(true|false)?\s*\)""").find(windowBlock)
        if (callMatch != null) {
            return callMatch.groupValues[1].trim() != "false"
        }
        return Regex("""(?m)^\s*alwaysOnTop\s*(?:;|$)""").containsMatchIn(windowBlock)
    }

    private fun parseWindowAspectRatio(windowBlock: String?): Pair<Int?, Int?> {
        if (windowBlock == null) return null to null
        val callMatch = Regex("""\baspectRatio\s*\(\s*(\d+)\s*,\s*(\d+)\s*\)""").find(windowBlock)
        if (callMatch != null) {
            return callMatch.groupValues[1].toIntOrNull() to callMatch.groupValues[2].toIntOrNull()
        }
        val ratioExprMatch = Regex("""\baspectRatio\s*=\s*(\d+)(?:\.0+)?\s*/\s*(\d+)(?:\.0+)?""").find(windowBlock)
        if (ratioExprMatch != null) {
            return ratioExprMatch.groupValues[1].toIntOrNull() to ratioExprMatch.groupValues[2].toIntOrNull()
        }
        return null to null
    }

    private fun findStringProperty(block: String?, propertyName: String): String? {
        if (block == null) return null
        val assignMatch = Regex("""\b$propertyName\s*=\s*"([^"]*)"""").find(block)
        if (assignMatch != null) return assignMatch.groupValues[1]
        val callMatch = Regex("""\b$propertyName\s*\(\s*"([^"]*)"\s*\)""").find(block)
        return callMatch?.groupValues?.get(1)
    }

    private fun extractGenericUiBody(source: String): String =
        extractDirectChildBlockContent(source, "genericui") ?: source

    private fun extractDirectChildBlockContent(source: String, blockName: String): String? =
        extractAllDirectChildBlockContents(source, blockName).firstOrNull()

    private fun extractAllDirectChildBlockContents(source: String, blockName: String): List<String> {
        val results = mutableListOf<String>()
        var i = 0
        var depth = 0
        var inString = false
        var inLineComment = false
        var inBlockComment = false
        val n = source.length

        while (i < n) {
            val c = source[i]
            val next = if (i + 1 < n) source[i + 1] else '\u0000'

            when {
                inLineComment -> {
                    if (c == '\n') inLineComment = false
                }
                inBlockComment -> {
                    if (c == '*' && next == '/') {
                        inBlockComment = false
                        i++
                    }
                }
                inString -> {
                    if (c == '\\') {
                        i++
                    } else if (c == '"') {
                        inString = false
                    }
                }
                c == '/' && next == '/' -> {
                    inLineComment = true
                    i++
                }
                c == '/' && next == '*' -> {
                    inBlockComment = true
                    i++
                }
                c == '"' -> {
                    inString = true
                }
                c == '{' -> {
                    depth++
                }
                c == '}' -> {
                    if (depth > 0) depth--
                }
                depth == 0 && source.startsWith(blockName, i) -> {
                    val prevChar = if (i > 0) source[i - 1] else ' '
                    if (!prevChar.isLetterOrDigit() && prevChar != '_') {
                        var j = i + blockName.length
                        while (j < n && source[j].isWhitespace()) j++
                        if (j < n && source[j] == '{') {
                            val closeIndex = findMatchingCloseBrace(source, j) ?: return results
                            results.add(source.substring(j + 1, closeIndex))
                            i = closeIndex
                        }
                    }
                }
            }
            i++
        }
        return results
    }

    private fun findMatchingCloseBrace(source: String, openBraceIndex: Int): Int? =
        findMatchingCloseDelimiter(source, openBraceIndex, '{', '}')

    private fun findMatchingCloseDelimiter(
        source: String,
        openIndex: Int,
        openChar: Char,
        closeChar: Char
    ): Int? {
        var depth = 0
        var inString = false
        var inLineComment = false
        var inBlockComment = false
        var i = openIndex
        val n = source.length
        while (i < n) {
            val c = source[i]
            val next = if (i + 1 < n) source[i + 1] else '\u0000'
            when {
                inLineComment -> if (c == '\n') inLineComment = false
                inBlockComment -> if (c == '*' && next == '/') {
                    inBlockComment = false
                    i++
                }
                inString -> if (c == '\\') {
                    i++
                } else if (c == '"') {
                    inString = false
                }
                c == '/' && next == '/' -> {
                    inLineComment = true
                    i++
                }
                c == '/' && next == '*' -> {
                    inBlockComment = true
                    i++
                }
                c == '"' -> inString = true
                c == openChar -> depth++
                c == closeChar -> {
                    depth--
                    if (depth == 0) return i
                }
            }
            i++
        }
        return null
    }

    private fun skipWhitespaceAndComments(source: String, startIndex: Int): Int {
        var i = startIndex
        val n = source.length
        while (i < n) {
            val c = source[i]
            val next = if (i + 1 < n) source[i + 1] else '\u0000'
            when {
                c.isWhitespace() -> i++
                c == '/' && next == '/' -> {
                    i += 2
                    while (i < n && source[i] != '\n') i++
                }
                c == '/' && next == '*' -> {
                    i += 2
                    while (i + 1 < n && !(source[i] == '*' && source[i + 1] == '/')) i++
                    i = if (i + 1 < n) i + 2 else n
                }
                else -> return i
            }
        }
        return i
    }

    private fun stripCommentsAndStrings(source: String, stripNestedBraces: Boolean): String = buildString {
        var i = 0
        val n = source.length
        var depth = 0
        var inString = false
        var inLineComment = false
        var inBlockComment = false
        while (i < n) {
            val c = source[i]
            val next = if (i + 1 < n) source[i + 1] else '\u0000'
            when {
                inLineComment -> {
                    if (c == '\n') {
                        inLineComment = false
                        append('\n')
                    }
                    i++
                }
                inBlockComment -> {
                    if (c == '*' && next == '/') {
                        inBlockComment = false
                        i += 2
                    } else {
                        i++
                    }
                }
                inString -> {
                    if (c == '\\') {
                        i += 2
                    } else {
                        if (c == '"') inString = false
                        i++
                    }
                }
                c == '/' && next == '/' -> {
                    inLineComment = true
                    i += 2
                }
                c == '/' && next == '*' -> {
                    inBlockComment = true
                    i += 2
                }
                c == '"' -> {
                    inString = true
                    i++
                }
                stripNestedBraces && c == '{' -> {
                    depth++
                    append(' ')
                    i++
                }
                stripNestedBraces && c == '}' -> {
                    if (depth > 0) depth--
                    append(' ')
                    i++
                }
                !stripNestedBraces || depth == 0 -> {
                    append(c)
                    i++
                }
                else -> i++
            }
        }
    }

    private fun isFalseCallArg(args: String): Boolean {
        val cleaned = stripCommentsAndStrings(args, stripNestedBraces = false).trim()
        return cleaned.equals("false", ignoreCase = true) ||
            Regex("""^enabled\s*=\s*false$""", RegexOption.IGNORE_CASE).matches(cleaned)
    }

    private fun hasNonBooleanCallArgs(args: String): Boolean {
        val trimmed = args.trim()
        if (trimmed.isEmpty()) return false
        return !trimmed.equals("true", ignoreCase = true) &&
            !trimmed.equals("false", ignoreCase = true)
    }

    private fun hasTopLevelEnabledFalse(blockBody: String): Boolean {
        val topLevel = stripCommentsAndStrings(blockBody, stripNestedBraces = true)
        return Regex("""\benabled\s*=\s*false\b""", RegexOption.IGNORE_CASE).containsMatchIn(topLevel)
    }

    private fun readStatementAssignmentEnd(source: String, rhsStart: Int): Pair<String, Int> {
        val start = skipWhitespaceAndComments(source, rhsStart)
        val end = findTopLevelStatementEnd(source, start)
        return source.substring(start, end) to end
    }

    private fun findTopLevelStatementEnd(source: String, startIndex: Int): Int {
        var i = startIndex
        val n = source.length
        var parenDepth = 0
        var braceDepth = 0
        var inString = false
        var inLineComment = false
        var inBlockComment = false
        while (i < n) {
            val c = source[i]
            val next = if (i + 1 < n) source[i + 1] else '\u0000'
            when {
                inLineComment -> {
                    if (c == '\n') {
                        inLineComment = false
                        if (parenDepth == 0 && braceDepth == 0) return i
                    }
                    i++
                }
                inBlockComment -> {
                    if (c == '*' && next == '/') {
                        inBlockComment = false
                        i += 2
                    } else {
                        i++
                    }
                }
                inString -> {
                    if (c == '\\') {
                        i += 2
                    } else {
                        if (c == '"') inString = false
                        i++
                    }
                }
                c == '/' && next == '/' -> {
                    inLineComment = true
                    i += 2
                }
                c == '/' && next == '*' -> {
                    inBlockComment = true
                    i += 2
                }
                c == '"' -> {
                    inString = true
                    i++
                }
                c == '(' -> {
                    parenDepth++
                    i++
                }
                c == ')' -> {
                    if (parenDepth > 0) parenDepth--
                    i++
                }
                c == '{' -> {
                    braceDepth++
                    i++
                }
                c == '}' -> {
                    if (braceDepth > 0) braceDepth--
                    i++
                }
                (c == '\n' || c == ';') && parenDepth == 0 && braceDepth == 0 -> {
                    return i
                }
                else -> i++
            }
        }
        return n
    }

    private fun normalizeExtractedStatement(source: String, startIndex: Int, endIndex: Int): String {
        val raw = source.substring(startIndex, endIndex.coerceAtLeast(startIndex)).trimEnd()
        if (raw.isEmpty()) return ""
        val lines = raw.lines()
        if (lines.size == 1) return lines[0].trim()

        var lineStart = startIndex
        while (lineStart > 0 && source[lineStart - 1] != '\n') {
            lineStart--
        }
        val basePrefix = source.substring(lineStart, startIndex).takeWhile { it == ' ' || it == '\t' }
        val nonFirstIndents = lines.drop(1).filter { it.isNotBlank() }.map { line ->
            line.takeWhile { it == ' ' || it == '\t' }.length
        }
        val stripCount = if (basePrefix.isNotEmpty() && nonFirstIndents.all { it >= basePrefix.length }) {
            basePrefix.length
        } else {
            nonFirstIndents.minOrNull() ?: 0
        }

        return buildString {
            append(lines[0].trim())
            for (idx in 1 until lines.size) {
                append('\n')
                val line = lines[idx]
                if (line.isBlank()) {
                    append("")
                } else {
                    append(line.drop(stripCount.coerceAtMost(line.length)))
                }
            }
        }
    }

    private fun handleCustomExtensionCall(
        args: String,
        catalog: GenericUiExtensionCatalog,
        directCatalogSelections: MutableSet<ExtensionSelection>,
        customSelections: MutableMap<String, ExtensionSelection>,
        customPaths: MutableSet<String>
    ) {
        val rawPath = Regex(""""([^"]+)"""").find(args)?.groupValues?.get(1) ?: return
        val path = ExtensionSelection.normalizeCustomModulePath(rawPath)
        if (path.isEmpty()) return
        val afterPath = stripCommentsAndStrings(args, stripNestedBraces = false)
        val enableDsl = Regex("""\btrue\b""", RegexOption.IGNORE_CASE).containsMatchIn(afterPath)

        val matched = catalog.find(path)
        if (matched != null) {
            directCatalogSelections.add(matched.toSelection())
            if (enableDsl) {
                val dslDesc = catalog.all().firstOrNull {
                    it.activatesCompanionRole.equals("dsl", ignoreCase = true) ||
                        it.id.equals("dsl", ignoreCase = true)
                }
                if (dslDesc != null) {
                    directCatalogSelections.add(dslDesc.toSelection())
                } else {
                    customPaths.add(path)
                    val customSel = ExtensionSelection.custom(path, enableDslCompanion = true)
                    customSelections[customSel.canonicalKey] = customSel
                }
            }
        } else {
            customPaths.add(path)
            val customSel = ExtensionSelection.custom(path, enableDslCompanion = enableDsl)
            customSelections[customSel.canonicalKey] = customSel
        }
    }

    private fun replaceTopLevelBlock(source: String, blockName: String, replacementBlock: String): String {
        val headerRegex = Regex("""(?m)^[ \t]*$blockName\s*\{""")
        val match = headerRegex.find(source) ?: return "${source.trimEnd()}\n\n$replacementBlock\n"
        val blockStart = match.range.first
        val openBraceIndex = source.indexOf('{', blockStart)
        if (openBraceIndex < 0) return source
        val closeIndex = findMatchingCloseBrace(source, openBraceIndex) ?: return source
        return source.substring(0, blockStart) +
            replacementBlock +
            source.substring(closeIndex + 1)
    }
}
