package com.nexustools.genericui.plugin

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Shared build-time CSS selector parser, typed `ComponentStyle` statement emitter,
 * CSS minifier/sourcemap generator, and `BlinkStyleSheet` Kotlin body generator used by both
 * [GenericUiSassCompileTask] and [GenericUiModuleStylePrecompiler].
 */
internal object GenericUiStyleKotlinCodegen {

    internal data class ParsedStyleRuleSpec(
        val selector: String,
        val declarations: Map<String, String>,
        val specificity: Int,
        val mediaMinWidthPx: Int? = null,
        val mediaMaxWidthPx: Int? = null,
        val backendMask: Int = GenericUiBackendStyleMask.ALL
    )

    internal data class BuildTimeSelectorSegment(
        val tagName: String?,
        val id: String?,
        val classes: List<String>,
        val pseudoClasses: List<String>,
        val combinatorToLeft: String?,
        val excludedClasses: List<String> = emptyList(),
        val excludedPseudoClasses: List<String> = emptyList(),
        val excludedTags: List<String> = emptyList(),
        val excludedIds: List<String> = emptyList(),
        val unmatchable: Boolean = false
    )

    private val IMPORTANT_REGEX = Regex("!\\s*important", RegexOption.IGNORE_CASE)

    internal fun escapeKotlinString(value: String): String = buildString {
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

    internal fun escapeJsonString(value: String): String = buildString {
        append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
        append('"')
    }

    internal fun buildCssSourceMapJson(cssFileName: String, sourceFileName: String, cssText: String): String {
        val lineCount = cssText.count { it == '\n' }.coerceAtLeast(1)
        val mappings = buildString(lineCount * 5) {
            for (i in 0 until lineCount) {
                if (i > 0) append(';')
                append("AAAA")
            }
        }
        return buildString {
            append('{')
            append("\"version\":3,")
            append("\"file\":${escapeJsonString(cssFileName)},")
            append("\"sources\":[${escapeJsonString(sourceFileName)}],")
            append("\"names\":[],")
            append("\"mappings\":${escapeJsonString(mappings)}")
            append('}')
            append('\n')
        }
    }

    /**
     * Strips CSS `/* ... */` comments outside strings and `url(...)`, and collapses redundant
     * whitespace without breaking `calc(...)` operator spacing, `@media ... and (...)`,
     * descendant selectors (`.a :hover`), or CSS string literals.
     */
    internal fun minifyCssSafely(css: String): String {
        if (css.isEmpty()) return ""
        val sb = StringBuilder(css.length)
        val n = css.length
        var i = 0
        var inSingle = false
        var inDouble = false
        var inUnquotedUrl = false
        var pendingSpace = false

        fun lastEmittedChar(): Char? = if (sb.isEmpty()) null else sb[sb.length - 1]

        fun shouldDropSpaceBefore(nextCh: Char): Boolean {
            if (sb.isEmpty()) return true
            if (nextCh == '{' || nextCh == '}' || nextCh == ';' || nextCh == ',' || nextCh == ')') {
                return true
            }
            val prev = lastEmittedChar() ?: return true
            return prev == '{' || prev == '}' || prev == ';' || prev == ',' || prev == ':' || prev == '('
        }

        while (i < n) {
            val ch = css[i]
            if (inSingle) {
                sb.append(ch)
                if (ch == '\\' && i + 1 < n) {
                    sb.append(css[++i])
                } else if (ch == '\'') {
                    inSingle = false
                }
                i++
                continue
            }
            if (inDouble) {
                sb.append(ch)
                if (ch == '\\' && i + 1 < n) {
                    sb.append(css[++i])
                } else if (ch == '"') {
                    inDouble = false
                }
                i++
                continue
            }
            if (inUnquotedUrl) {
                if (ch == ')') {
                    inUnquotedUrl = false
                    sb.append(')')
                } else if (!ch.isWhitespace()) {
                    sb.append(ch)
                }
                i++
                continue
            }

            if (ch == '/' && i + 1 < n && css[i + 1] == '*') {
                i += 2
                while (i + 1 < n && !(css[i] == '*' && css[i + 1] == '/')) {
                    i++
                }
                i += 2
                pendingSpace = pendingSpace || (sb.isNotEmpty() && !shouldDropSpaceBefore(' '))
                continue
            }

            if (ch.isWhitespace()) {
                pendingSpace = true
                i++
                continue
            }

            if (pendingSpace) {
                if (!shouldDropSpaceBefore(ch)) {
                    sb.append(' ')
                }
                pendingSpace = false
            }

            if (ch == '\'') {
                inSingle = true
                sb.append(ch)
                i++
                continue
            }
            if (ch == '"') {
                inDouble = true
                sb.append(ch)
                i++
                continue
            }

            if ((ch == 'u' || ch == 'U') && i + 4 <= n && css.substring(i, i + 4).equals("url(", ignoreCase = true)) {
                sb.append(css, i, i + 4)
                i += 4
                while (i < n && css[i].isWhitespace()) i++
                if (i < n && css[i] != '\'' && css[i] != '"') {
                    inUnquotedUrl = true
                }
                continue
            }

            sb.append(ch)
            i++
        }
        return sb.toString().trim()
    }

    internal fun emitBlinkStyleSheetRulesAndKeyframes(
        sb: StringBuilder,
        sortedRules: List<ParsedStyleRuleSpec>,
        keyframes: Map<String, Map<String, Map<String, String>>>,
        chunkSize: Int = 20,
        useOverrideModifier: Boolean = true
    ) {
        val overridePrefix = if (useOverrideModifier) "override " else ""
        if (sortedRules.isEmpty()) {
            sb.appendLine("    ${overridePrefix}val compiledRules: List<CompiledStyleRule> = emptyList()")
        } else {
            data class PreparedRule(
                val index: Int,
                val rule: ParsedStyleRuleSpec,
                val segments: List<BuildTimeSelectorSegment>,
                val subjectPseudo: String?,
                val statements: List<String>,
                val styleKey: String
            )

            val subjectPseudoPriority = listOf(
                "disabled",
                "active",
                "focus",
                "focus-visible",
                "focus-within",
                "hover",
                "checked"
            )
            val prepared = sortedRules.mapIndexed { idx, rule ->
                val segs = parseSelectorSegmentsAtBuildTime(rule.selector)
                val subjectPseudos = segs.lastOrNull()?.pseudoClasses
                    ?.filter { !it.startsWith("not(", ignoreCase = true) }
                    .orEmpty()
                val subjectPseudo = subjectPseudoPriority.firstOrNull { it in subjectPseudos }
                    ?: subjectPseudos.firstOrNull()
                val stmts = mutableListOf<String>()
                for ((prop, rawVal) in rule.declarations) {
                    val isImp = rawVal.contains("!important", ignoreCase = true)
                    val cleanVal = rawVal.replace(IMPORTANT_REGEX, "").trim()
                    stmts.addAll(emitTypedComponentStyleStatements(prop, cleanVal, isImp))
                }
                PreparedRule(
                    index = idx,
                    rule = rule,
                    segments = segs,
                    subjectPseudo = subjectPseudo,
                    statements = stmts,
                    styleKey = stmts.joinToString("\n")
                )
            }

            val styleCounts = linkedMapOf<String, Int>()
            val styleStatementsByKey = linkedMapOf<String, List<String>>()
            for (p in prepared) {
                if (p.statements.isNotEmpty()) {
                    styleCounts[p.styleKey] = (styleCounts[p.styleKey] ?: 0) + 1
                    styleStatementsByKey.putIfAbsent(p.styleKey, p.statements)
                }
            }

            val sharedStyleNames = linkedMapOf<String, String>()
            var sharedIdx = 0
            for ((key, count) in styleCounts) {
                if (count >= 2) {
                    val helperName = "sharedStyle${sharedIdx++}"
                    sharedStyleNames[key] = helperName
                    val stmts = styleStatementsByKey.getValue(key)
                    sb.appendLine("    private val $helperName: ComponentStyle by lazy {")
                    sb.appendLine("        ComponentStyle().apply {")
                    for (stmt in stmts) {
                        sb.appendLine("            $stmt")
                    }
                    sb.appendLine("        }")
                    sb.appendLine("    }")
                    sb.appendLine()
                }
            }

            val ruleChunks = prepared.chunked(chunkSize)
            sb.appendLine("    ${overridePrefix}val compiledRules: List<CompiledStyleRule> = buildCompiledRules()")
            sb.appendLine()
            sb.appendLine("    private fun buildCompiledRules(): List<CompiledStyleRule> {")
            sb.appendLine("        val result = ArrayList<CompiledStyleRule>(${sortedRules.size})")
            for (chunkIdx in ruleChunks.indices) {
                sb.appendLine("        result.addAll(buildCompiledRulesChunk$chunkIdx())")
            }
            sb.appendLine("        return result")
            sb.appendLine("    }")

            for ((chunkIdx, chunk) in ruleChunks.withIndex()) {
                sb.appendLine()
                sb.appendLine("    private fun buildCompiledRulesChunk$chunkIdx(): List<CompiledStyleRule> = listOf(")
                for ((localIdx, item) in chunk.withIndex()) {
                    val ruleIdx = item.index
                    val rule = item.rule
                    val comma = if (localIdx < chunk.lastIndex) "," else ""
                    val parsedSegments = item.segments
                    sb.appendLine("        CompiledStyleRule(")
                    sb.appendLine("            selector = ${escapeKotlinString(rule.selector)},")
                    if (parsedSegments.isEmpty()) {
                        sb.appendLine("            segments = emptyList(),")
                    } else {
                        sb.appendLine("            segments = listOf(")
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
                            val unmatchableArg = if (seg.unmatchable) ", unmatchable = true" else ""
                            sb.appendLine(
                                "                CompiledSelectorSegment(tagName = $tagExpr, id = $idExpr, classes = $classesExpr, " +
                                    "pseudoClasses = $pseudosExpr, combinatorToLeft = $combExpr, combinatorToNext = $nextCombExpr" +
                                    "$exclClassesArg$exclPseudosArg$exclTagsArg$exclIdsArg$unmatchableArg)$segComma"
                            )
                        }
                        sb.appendLine("            ),")
                    }

                    val sharedName = sharedStyleNames[item.styleKey]
                    when {
                        item.statements.isEmpty() -> {
                            sb.appendLine("            style = ComponentStyle(),")
                        }
                        sharedName != null -> {
                            sb.appendLine("            style = $sharedName,")
                        }
                        else -> {
                            sb.appendLine("            style = ComponentStyle().apply {")
                            for (stmt in item.statements) {
                                sb.appendLine("                $stmt")
                            }
                            sb.appendLine("            },")
                        }
                    }

                    val customPropDecls = rule.declarations.entries.filter { (k, v) ->
                        k.trim().startsWith("--") || v.contains("var(", ignoreCase = true)
                    }
                    val declPairs = customPropDecls.joinToString(", ") { (k, v) ->
                        val declVal = if (k.trim().startsWith("--")) {
                            v.replace(IMPORTANT_REGEX, "").trim()
                        } else {
                            v.trim()
                        }
                        "${escapeKotlinString(k)} to ${escapeKotlinString(declVal)}"
                    }
                    val declsExpr = if (declPairs.isEmpty()) "emptyMap()" else "mapOf($declPairs)"
                    sb.appendLine("            declarations = $declsExpr,")
                    sb.appendLine("            specificity = ${rule.specificity},")
                    sb.appendLine("            sourceOrder = $ruleIdx,")
                    sb.appendLine("            mediaMinWidthPx = ${rule.mediaMinWidthPx ?: "null"},")
                    sb.appendLine("            mediaMaxWidthPx = ${rule.mediaMaxWidthPx ?: "null"},")
                    if (rule.backendMask != GenericUiBackendStyleMask.ALL) {
                        sb.appendLine("            backendMask = ${GenericUiBackendStyleMask.formatKotlinExpr(rule.backendMask)},")
                    }
                    sb.appendLine("            pseudoClass = ${item.subjectPseudo?.let { escapeKotlinString(it) } ?: "null"}")
                    sb.appendLine("        )$comma")
                }
                sb.appendLine("    )")
            }
        }
        sb.appendLine()
        if (keyframes.isEmpty()) {
            sb.appendLine("    ${overridePrefix}val keyframes: Map<String, Map<String, Map<String, String>>> = emptyMap()")
        } else {
            val kfChunks = keyframes.entries.toList().chunked(16)
            sb.appendLine("    ${overridePrefix}val keyframes: Map<String, Map<String, Map<String, String>>> = buildKeyframes()")
            sb.appendLine()
            sb.appendLine("    private fun buildKeyframes(): Map<String, Map<String, Map<String, String>>> {")
            sb.appendLine("        val result = linkedMapOf<String, Map<String, Map<String, String>>>()")
            for (chunkIdx in kfChunks.indices) {
                sb.appendLine("        result.putAll(buildKeyframesChunk$chunkIdx())")
            }
            sb.appendLine("        return result")
            sb.appendLine("    }")
            for ((chunkIdx, kfEntries) in kfChunks.withIndex()) {
                sb.appendLine()
                sb.appendLine("    private fun buildKeyframesChunk$chunkIdx(): Map<String, Map<String, Map<String, String>>> = mapOf(")
                for ((kfIdx, kfEntry) in kfEntries.withIndex()) {
                    val kfComma = if (kfIdx < kfEntries.lastIndex) "," else ""
                    sb.appendLine("        ${escapeKotlinString(kfEntry.key)} to mapOf(")
                    val stepEntries = kfEntry.value.entries.toList()
                    for ((stepIdx, stepEntry) in stepEntries.withIndex()) {
                        val stepComma = if (stepIdx < stepEntries.lastIndex) "," else ""
                        val declPairs = stepEntry.value.entries.joinToString(", ") {
                            "${escapeKotlinString(it.key)} to ${escapeKotlinString(it.value)}"
                        }
                        val declMapExpr = if (declPairs.isEmpty()) "emptyMap()" else "mapOf($declPairs)"
                        sb.appendLine("            ${escapeKotlinString(stepEntry.key)} to $declMapExpr$stepComma")
                    }
                    sb.appendLine("        )$kfComma")
                }
                sb.appendLine("    )")
            }
        }
    }

    internal fun parseSelectorSegmentsAtBuildTime(selector: String): List<BuildTimeSelectorSegment> {
        val sanitized = GenericUiSassCompileTask.sanitizeSelectorOrNull(selector) ?: return emptyList()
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
        val trimmedRaw = rawToken.trim()
        var unmatchable = combinatorToLeft == "ADJACENT_SIBLING" || combinatorToLeft == "GENERAL_SIBLING"
        if (trimmedRaw.equals(":root", ignoreCase = true)) {
            return BuildTimeSelectorSegment(
                tagName = ":root",
                id = null,
                classes = emptyList(),
                pseudoClasses = emptyList(),
                combinatorToLeft = combinatorToLeft,
                unmatchable = unmatchable
            )
        }

        val pseudos = mutableListOf<String>()
        val excludedClasses = mutableListOf<String>()
        val excludedPseudos = mutableListOf<String>()
        val excludedTags = mutableListOf<String>()
        val excludedIds = mutableListOf<String>()
        val nsSentinel = "\u0001GUINS\u0001"
        val protectedToken = trimmedRaw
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
                for (arg in GenericUiSassCompileTask.splitTopLevelCommasStatic(inner)) {
                    var argWork = arg.trim()
                    if (argWork.isEmpty()) continue
                    if (Regex("\\[\\s*(?:disabled(?:\\s*=[^\\]]*)?|aria-disabled\\s*=\\s*[\"']?true[\"']?)\\s*\\]", RegexOption.IGNORE_CASE)
                            .containsMatchIn(argWork) && "disabled" !in excludedPseudos
                    ) {
                        excludedPseudos.add("disabled")
                    }
                    argWork = argWork
                        .replace(Regex("\\[\\s*data-bs-theme\\s*=\\s*[\"']?dark[\"']?\\s*\\]", RegexOption.IGNORE_CASE), ".bs-theme-dark")
                        .replace(Regex("\\[\\s*data-bs-theme\\s*=\\s*[\"']?light[\"']?\\s*\\]", RegexOption.IGNORE_CASE), ".bs-theme-light")
                        .replace(Regex("\\[[^\\]]*]"), "")
                    val exclPseudoRegex = Regex(":(hover|focus-visible|focus-within|focus|active|disabled|checked|enabled)(?![a-zA-Z0-9_-])", RegexOption.IGNORE_CASE)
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
                        ?.let { GenericUiSassCompileTask.normalizeSelectorTagName(it) }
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

        // Keep nsSentinel protected until after pseudo-element / pseudo-class checks so
        // tags like `genericui:button` or escaped colons are not treated as unsupported pseudos.
        var working = strippedBuilder.toString()

        if (working.contains("::")) {
            unmatchable = true
            working = working.replace(Regex("::[a-zA-Z0-9_-]+(?:\\([^)]*\\))?"), "")
        }

        val pseudoRegex = Regex(":(hover|focus-visible|focus-within|focus|active|disabled|checked|enabled)(?![a-zA-Z0-9_-])", RegexOption.IGNORE_CASE)
        for (m in pseudoRegex.findAll(working)) {
            val name = m.groupValues[1].lowercase()
            if (name !in pseudos) pseudos.add(name)
        }
        val disabledAttrRegex = Regex(
            "\\[\\s*(?:disabled(?:\\s*=[^\\]]*)?|aria-disabled\\s*=\\s*[\"']?true[\"']?)\\s*\\]",
            RegexOption.IGNORE_CASE
        )
        if (disabledAttrRegex.containsMatchIn(working)) {
            if ("disabled" !in pseudos) pseudos.add("disabled")
            working = working.replace(disabledAttrRegex, "")
        }
        working = working.replace(pseudoRegex, "")

        working = working
            .replace(Regex("\\[\\s*data-bs-theme\\s*=\\s*[\"']?dark[\"']?\\s*\\]", RegexOption.IGNORE_CASE), ".bs-theme-dark")
            .replace(Regex("\\[\\s*data-bs-theme\\s*=\\s*[\"']?light[\"']?\\s*\\]", RegexOption.IGNORE_CASE), ".bs-theme-light")

        val anyAttrRegex = Regex("\\[[^\\]]*]")
        if (anyAttrRegex.containsMatchIn(working)) {
            unmatchable = true
            working = working.replace(anyAttrRegex, "")
        }

        if (working.contains(':')) {
            unmatchable = true
            working = stripUnsupportedColonPseudos(working)
        }

        working = working.replace(nsSentinel, "\\:")

        val idMatch = Regex("#([a-zA-Z0-9_-]+)").find(working)
        val id = idMatch?.groupValues?.get(1)
        working = working.replace(Regex("#[a-zA-Z0-9_-]+"), "")

        val classes = Regex("\\.([a-zA-Z0-9_-]+)").findAll(working).map { it.groupValues[1] }.toList()
        val leftoverToken = working
            .replace(Regex("\\.[a-zA-Z0-9_-]+"), "")
            .replace("\\:", ":")
            .trim()
        val rawTag = leftoverToken.takeIf { it.isNotEmpty() && it != "*" }
        val leadingTag = rawTag?.let { GenericUiSassCompileTask.normalizeSelectorTagName(it) }

        if (leadingTag == null &&
            id == null &&
            classes.isEmpty() &&
            pseudos.isEmpty() &&
            excludedClasses.isEmpty() &&
            excludedPseudos.isEmpty() &&
            excludedTags.isEmpty() &&
            excludedIds.isEmpty() &&
            leftoverToken != "*"
        ) {
            unmatchable = true
        }

        return BuildTimeSelectorSegment(
            tagName = leadingTag,
            id = id,
            classes = classes,
            pseudoClasses = pseudos,
            combinatorToLeft = combinatorToLeft,
            excludedClasses = excludedClasses,
            excludedPseudoClasses = excludedPseudos,
            excludedTags = excludedTags,
            excludedIds = excludedIds,
            unmatchable = unmatchable
        )
    }

    private fun stripUnsupportedColonPseudos(input: String): String {
        val sb = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            if (input[i] == ':') {
                i++
                while (i < input.length && input[i] == ':') i++
                while (i < input.length && (input[i].isLetterOrDigit() || input[i] == '-' || input[i] == '_')) i++
                if (i < input.length && input[i] == '(') {
                    var depth = 1
                    i++
                    while (i < input.length && depth > 0) {
                        when (input[i]) {
                            '(' -> depth++
                            ')' -> depth--
                        }
                        i++
                    }
                }
            } else {
                sb.append(input[i])
                i++
            }
        }
        return sb.toString()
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

    internal fun emitTypedComponentStyleStatements(prop: String, cleanVal: String, isImp: Boolean): List<String> {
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
                val (r, g, b) = GenericUiSassCompileTask.hslToRgbStatic(h, s, l)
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
        val parts = GenericUiSassCompileTask.splitTopLevelCommasStatic(inner)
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
        val parts = GenericUiSassCompileTask.splitTopLevelCommasStatic(inner)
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
        val shadowParts = GenericUiSassCompileTask.splitTopLevelCommasStatic(clean)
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
        val tokens = GenericUiSassCompileTask.splitTopLevelCommasStatic(raw.trim()).map {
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

    internal fun emitCustomCursorExpr(raw: String): String? {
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

    internal fun emitBackgroundPositionExpr(raw: String): String? {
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
            val args = GenericUiSassCompileTask.splitTopLevelCommasStatic(clean.substring(argStart, idx - 1))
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
        for (seg in GenericUiSassCompileTask.splitTopLevelCommasStatic(clean)) {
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
        val list = GenericUiSassCompileTask.splitTopLevelCommasStatic(raw.trim()).mapNotNull { emitTransitionPropertyExpr(it) }
        return if (list.isEmpty()) null else "listOf(${list.joinToString(", ")})"
    }

    private fun emitTimeListExpr(raw: String): String? {
        val list = GenericUiSassCompileTask.splitTopLevelCommasStatic(raw.trim()).mapNotNull { emitTimeExpr(it) }
        return if (list.isEmpty()) null else "listOf(${list.joinToString(", ")})"
    }

    private fun emitTimingListExpr(raw: String): String? {
        val list = GenericUiSassCompileTask.splitTopLevelCommasStatic(raw.trim()).mapNotNull { emitTimingFunctionExpr(it) }
        return if (list.isEmpty()) null else "listOf(${list.joinToString(", ")})"
    }

    private fun emitAnimationsExpr(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty() || clean.equals("none", ignoreCase = true)) return null
        val specs = mutableListOf<String>()
        for (seg in GenericUiSassCompileTask.splitTopLevelCommasStatic(clean)) {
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
        val list = GenericUiSassCompileTask.splitTopLevelCommasStatic(raw.trim()).map { it.trim() }.filter { it.isNotEmpty() }
        return if (list.isEmpty()) null else "listOf(${list.joinToString(", ") { escapeKotlinString(it) }})"
    }

    private fun emitIterationCountsExpr(raw: String): String? {
        val list = GenericUiSassCompileTask.splitTopLevelCommasStatic(raw.trim()).mapNotNull { tok ->
            val lower = tok.trim().lowercase()
            when {
                lower == "infinite" -> "CssIterationCount.Infinite"
                else -> lower.toFloatOrNull()?.takeIf { it >= 0f }?.let { "CssIterationCount.Finite(${it}f)" }
            }
        }
        return if (list.isEmpty()) null else "listOf(${list.joinToString(", ")})"
    }

    private fun emitAnimationEnumListExpr(raw: String, mapping: Map<String, String>): String? {
        val list = GenericUiSassCompileTask.splitTopLevelCommasStatic(raw.trim()).mapNotNull { mapping[it.trim().lowercase()] }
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
            val parts = GenericUiSassCompileTask.splitTopLevelCommasStatic(inner)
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
            val parts = GenericUiSassCompileTask.splitTopLevelCommasStatic(inner)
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

    internal fun emitFontWeightStmt(out: MutableList<String>, v: String, isImp: Boolean) {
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

    internal fun emitAlignItemsEnum(v: String): String? = when (v.trim().lowercase()) {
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
}
