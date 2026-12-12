package com.nexustools.genericui.ide.model

/**
 * Self-contained recursive-descent JSON parser for `META-INF/genericui/extensions/<id>.json`
 * extension descriptors and optional index manifests (`index.json`).
 */
class GenericUiDescriptorJsonParser {

    /**
     * Parses a JSON descriptor payload into zero or more [GenericUiExtensionDescriptor] instances.
     * Supports single-object descriptors, `{ "extensions": [...] }` bundles, top-level arrays of
     * descriptor objects, and string-only index arrays (returning an empty list).
     */
    fun parseDescriptors(
        jsonText: String,
        sourceHint: String = ""
    ): List<GenericUiExtensionDescriptor> {
        val trimmed = jsonText.trim()
        if (trimmed.isEmpty()) {
            throw GenericUiDescriptorException("Empty extension descriptor JSON${formatHint(sourceHint)}")
        }
        val root = parseJsonValue(trimmed, sourceHint)
        return when (root) {
            is JsonObjectNode -> {
                val bundleArray = root.arrayField("extensions")
                if (bundleArray != null) {
                    bundleArray.elements.mapNotNull { elem ->
                        val obj = elem as? JsonObjectNode
                            ?: throw GenericUiDescriptorException(
                                "Expected extension descriptor object in 'extensions' array${formatHint(sourceHint)}"
                            )
                        parseDescriptorObject(obj, sourceHint)
                    }
                } else if (root.hasDescriptorIdentity()) {
                    listOf(parseDescriptorObject(root, sourceHint))
                } else if (root.arrayField("files") != null || root.arrayField("descriptors") != null) {
                    emptyList()
                } else {
                    throw GenericUiDescriptorException(
                        "Extension descriptor missing 'modulePath' or 'id'${formatHint(sourceHint)}"
                    )
                }
            }
            is JsonArrayNode -> {
                if (root.elements.all { it is JsonStringNode }) {
                    emptyList()
                } else {
                    root.elements.map { elem ->
                        val obj = elem as? JsonObjectNode
                            ?: throw GenericUiDescriptorException(
                                "Expected extension descriptor object in array${formatHint(sourceHint)}"
                            )
                        parseDescriptorObject(obj, sourceHint)
                    }
                }
            }
            else -> throw GenericUiDescriptorException(
                "Extension descriptor root must be a JSON object or array${formatHint(sourceHint)}"
            )
        }
    }

    /**
     * Parses an index JSON document (`["gpu.json", ...]` or `{ "files": [...] }` / `{ "descriptors": [...] }`)
     * into relative descriptor resource names.
     */
    fun parseIndexEntries(
        jsonText: String,
        sourceHint: String = ""
    ): List<String> {
        val root = parseJsonValue(jsonText.trim(), sourceHint)
        val arrayNode = when (root) {
            is JsonArrayNode -> root
            is JsonObjectNode -> root.arrayField("files") ?: root.arrayField("descriptors") ?: return emptyList()
            else -> return emptyList()
        }
        return arrayNode.elements
            .mapNotNull { (it as? JsonStringNode)?.value?.trim()?.takeIf { s -> s.isNotEmpty() } }
    }

    private fun parseDescriptorObject(
        obj: JsonObjectNode,
        sourceHint: String
    ): GenericUiExtensionDescriptor {
        val rawModulePath = obj.firstString("modulePath", "extensionModulePath", "gradleModulePath")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val rawId = obj.firstString("id", "extensionId")?.trim()?.takeIf { it.isNotEmpty() }
        val modulePath = rawModulePath ?: rawId?.let { ":extensions:$it" }
            ?: throw GenericUiDescriptorException(
                "Extension descriptor missing 'modulePath'${formatHint(sourceHint)}"
            )
        val derivedId = deriveIdFromModulePath(modulePath)
        val id = rawId ?: derivedId
        val dslMethodName = obj.firstString("dslMethodName", "dslMethod", "dslName")
            ?.trim()
            ?.removeSuffix("()")
            ?.takeIf { it.isNotEmpty() }
            ?: id
        val dslAliases = obj.stringList("dslAliases", "aliases")
        val category = obj.firstString("category")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: deriveCategoryFromModulePath(modulePath)
        val displayName = obj.firstString("displayName", "name", "title")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "$dslMethodName ($modulePath)"
        val description = obj.firstString("description", "summary").orEmpty().trim()

        val companionMap = linkedMapOf<String, String>()
        obj.objectField("companionModules")?.entries?.forEach { (key, value) ->
            val pathVal = (value as? JsonStringNode)?.value?.trim()
            if (!pathVal.isNullOrEmpty()) {
                companionMap[key.trim().lowercase()] = pathVal
            }
        }
        val dslModulePath = obj.firstString("dslModulePath")?.trim()?.takeIf { it.isNotEmpty() }
            ?: companionMap["dsl"]
        val alienModulePath = obj.firstString("alienModulePath")?.trim()?.takeIf { it.isNotEmpty() }
            ?: companionMap["alien"]
        val remoteModulePath = obj.firstString("remoteModulePath")?.trim()?.takeIf { it.isNotEmpty() }
            ?: companionMap["remote"]
        val webviewModulePath = obj.firstString("webviewModulePath")?.trim()?.takeIf { it.isNotEmpty() }
            ?: companionMap["webview"]
        if (dslModulePath != null) companionMap.putIfAbsent("dsl", dslModulePath)
        if (alienModulePath != null) companionMap.putIfAbsent("alien", alienModulePath)
        if (remoteModulePath != null) companionMap.putIfAbsent("remote", remoteModulePath)
        if (webviewModulePath != null) companionMap.putIfAbsent("webview", webviewModulePath)

        val activatesCompanionRole = obj.firstString("activatesCompanionRole", "activatesCompanion")
            ?.trim()
            ?.lowercase()
            ?.takeIf { it.isNotEmpty() }
            ?: when {
                modulePath.equals(":extensions:ui:dsl", ignoreCase = true) || id.equals("dsl", ignoreCase = true) -> "dsl"
                modulePath.equals(":extensions:ui:alien", ignoreCase = true) || id.equals("alien", ignoreCase = true) -> "alien"
                modulePath.equals(":extensions:ui:remote", ignoreCase = true) || id.equals("remote", ignoreCase = true) -> "remote"
                else -> null
            }

        val requiredExtensions = obj.stringList(
            "requiredExtensions",
            "dependencies",
            "requires",
            "requiredModulePaths"
        )
        val requiredKNodeExtensions = obj.stringList(
            "requiredKNodeExtensions",
            "knodeExtensions",
            "autoRequiredKNodeExtensions"
        )
        val supportedBackends = obj.stringList("supportedBackends", "backends")
            .mapNotNull { GenericUiTargetBackend.fromId(it) }
            .toCollection(LinkedHashSet())

        val enablesGraphicsConfig = obj.firstBoolean(
            "enablesGraphicsConfig",
            "requiresGraphicsConfig",
            "graphicsPipeline"
        ) ?: (modulePath.equals(":extensions:graphics:gpu", ignoreCase = true) ||
            modulePath.equals(":extensions:graphics:canvas3d", ignoreCase = true))

        val enablesCanvas3dOptions = obj.firstBoolean(
            "enablesCanvas3dOptions",
            "supportsCanvas3dOptions",
            "canvas3dOptions"
        ) ?: (modulePath.equals(":extensions:graphics:gpu", ignoreCase = true) ||
            modulePath.equals(":extensions:graphics:canvas3d", ignoreCase = true))

        val sortOrder = obj.firstInt("sortOrder", "order") ?: 1000

        val starterTemplates = (obj.arrayField("starterTemplates") ?: obj.arrayField("templates"))
            ?.elements
            ?.mapNotNull { (it as? JsonObjectNode)?.let { tmpl -> parseTemplateObject(tmpl, id, modulePath) } }
            .orEmpty()

        val starterSnippets = (obj.arrayField("starterSnippets")
            ?: obj.arrayField("snippets")
            ?: obj.arrayField("mainFragmentSnippets"))
            ?.elements
            ?.mapNotNull { (it as? JsonObjectNode)?.let(::parseSnippetObject) }
            .orEmpty()

        val companionFiles = (obj.arrayField("companionFiles") ?: obj.arrayField("starterFiles"))
            ?.elements
            ?.mapNotNull { (it as? JsonObjectNode)?.let(::parseCompanionFileObject) }
            .orEmpty()

        return GenericUiExtensionDescriptor(
            id = id,
            dslMethodName = dslMethodName,
            dslAliases = dslAliases,
            category = category,
            displayName = displayName,
            description = description,
            modulePath = modulePath,
            dslModulePath = dslModulePath,
            alienModulePath = alienModulePath,
            remoteModulePath = remoteModulePath,
            webviewModulePath = webviewModulePath,
            companionModules = companionMap,
            activatesCompanionRole = activatesCompanionRole,
            requiredExtensions = requiredExtensions,
            requiredKNodeExtensions = requiredKNodeExtensions,
            supportedBackends = supportedBackends,
            enablesGraphicsConfig = enablesGraphicsConfig,
            enablesCanvas3dOptions = enablesCanvas3dOptions,
            sortOrder = sortOrder,
            starterTemplates = starterTemplates,
            starterSnippets = starterSnippets,
            companionFiles = companionFiles
        )
    }

    private fun parseTemplateObject(
        obj: JsonObjectNode,
        contributorId: String,
        contributorModulePath: String
    ): GenericUiStarterTemplate? {
        val id = obj.firstString("id", "templateId")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val displayName = obj.firstString("displayName", "name", "title")?.trim()?.takeIf { it.isNotEmpty() } ?: id
        val description = obj.firstString("description", "summary").orEmpty().trim()
        val defaultExtArr = obj.arrayField("defaultExtensions")
        val defaultExtensions = if (defaultExtArr != null) {
            defaultExtArr.elements.mapNotNull { elem ->
                when (elem) {
                    is JsonStringNode -> elem.value.trim().takeIf { it.isNotEmpty() }?.let { token ->
                        if (token.startsWith(':')) {
                            ExtensionSelection(
                                extensionId = deriveIdFromModulePath(token),
                                modulePath = token,
                                dslCallName = deriveIdFromModulePath(token),
                                isCustom = false
                            )
                        } else {
                            ExtensionSelection.byId(token)
                        }
                    }
                    is JsonObjectNode -> {
                        val modPath = elem.firstString("modulePath").orEmpty().trim()
                        val extId = elem.firstString("extensionId", "id")?.trim()
                            ?.takeIf { it.isNotEmpty() }
                            ?: if (modPath.isNotEmpty()) deriveIdFromModulePath(modPath) else ""
                        val dslCall = elem.firstString("dslCallName", "dslMethodName")?.trim()
                            ?.takeIf { it.isNotEmpty() }
                            ?: extId
                        val isCustom = elem.firstBoolean("isCustom") ?: false
                        val enableDsl = elem.firstBoolean("enableDslCompanion") ?: false
                        if (extId.isEmpty() && modPath.isEmpty()) null else ExtensionSelection(
                            extensionId = extId,
                            modulePath = modPath,
                            dslCallName = dslCall,
                            enableDslCompanion = enableDsl,
                            isCustom = isCustom
                        )
                    }
                    else -> null
                }
            }.toCollection(LinkedHashSet())
        } else {
            linkedSetOf(
                ExtensionSelection(
                    extensionId = contributorId,
                    modulePath = contributorModulePath,
                    dslCallName = contributorId
                )
            )
        }
        return GenericUiStarterTemplate(
            id = id,
            displayName = displayName,
            description = description,
            defaultExtensions = defaultExtensions,
            fragmentTitleSuffix = obj.firstString("fragmentTitleSuffix", "titleSuffix").orEmpty(),
            docLines = obj.stringList("docLines"),
            imports = obj.stringList("imports"),
            dslImports = obj.stringList("dslImports"),
            classProperties = obj.stringList("classProperties"),
            onCreateLines = obj.stringList("onCreateLines", "bodyLines"),
            dslOnCreateLines = obj.stringList("dslOnCreateLines", "dslBodyLines"),
            contributorExtensionId = contributorId
        )
    }

    private fun parseSnippetObject(obj: JsonObjectNode): GenericUiStarterSnippet =
        GenericUiStarterSnippet(
            id = obj.firstString("id").orEmpty().trim(),
            templateIds = obj.stringList("templateIds").ifEmpty { listOf("*") }.toCollection(LinkedHashSet()),
            imports = obj.stringList("imports"),
            dslImports = obj.stringList("dslImports"),
            onCreateLines = obj.stringList("onCreateLines", "bodyLines"),
            dslOnCreateLines = obj.stringList("dslOnCreateLines", "dslBodyLines"),
            replacesCoreStyling = obj.firstBoolean("replacesCoreStyling") ?: false
        )

    private fun parseCompanionFileObject(obj: JsonObjectNode): GenericUiCompanionFileTemplate? {
        val relPath = obj.firstString("relativePathTemplate", "relativePath", "path")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        val content = obj.firstString("contentTemplate", "content") ?: return null
        return GenericUiCompanionFileTemplate(
            relativePathTemplate = relPath,
            description = obj.firstString("description").orEmpty().trim(),
            contentTemplate = content,
            dslContentTemplate = obj.firstString("dslContentTemplate", "dslContent")
        )
    }

    private fun deriveIdFromModulePath(modulePath: String): String =
        modulePath.trim().trimStart(':').substringAfterLast(':').ifEmpty { modulePath.trim() }

    private fun deriveCategoryFromModulePath(modulePath: String): String {
        val segments = modulePath.trim().trimStart(':').split(':').filter { it.isNotEmpty() }
        val rawCat = if (segments.size >= 2 && segments[0].equals("extensions", ignoreCase = true)) {
            segments[1]
        } else if (segments.isNotEmpty()) {
            segments[0]
        } else {
            return "Other"
        }
        return when (rawCat.lowercase()) {
            "graphics" -> "Graphics"
            "physics" -> "Physics"
            "game" -> "Game & Input"
            "media" -> "Media"
            "device" -> "Device"
            "network" -> "Network"
            "data" -> "Data"
            "system" -> "System"
            "ui" -> "UI"
            else -> rawCat.replaceFirstChar { it.uppercaseChar() }
        }
    }

    private fun formatHint(sourceHint: String): String =
        if (sourceHint.isBlank()) "" else " ($sourceHint)"

    private fun parseJsonValue(text: String, sourceHint: String): JsonNode {
        val cursor = Cursor(0)
        skipWhitespace(text, cursor)
        if (cursor.pos >= text.length) {
            throw GenericUiDescriptorException("Unexpected end of JSON${formatHint(sourceHint)}")
        }
        val value = readValue(text, cursor, sourceHint)
        skipWhitespace(text, cursor)
        if (cursor.pos < text.length) {
            throw GenericUiDescriptorException(
                "Unexpected trailing token at offset ${cursor.pos}${formatHint(sourceHint)}"
            )
        }
        return value
    }

    private fun readValue(text: String, cursor: Cursor, sourceHint: String): JsonNode {
        skipWhitespace(text, cursor)
        if (cursor.pos >= text.length) {
            throw GenericUiDescriptorException("Unexpected end of JSON${formatHint(sourceHint)}")
        }
        return when (val ch = text[cursor.pos]) {
            '{' -> readObject(text, cursor, sourceHint)
            '[' -> readArray(text, cursor, sourceHint)
            '"' -> JsonStringNode(readString(text, cursor, sourceHint))
            't', 'f' -> readBoolean(text, cursor, sourceHint)
            'n' -> readNull(text, cursor, sourceHint)
            '-', in '0'..'9' -> readNumber(text, cursor, sourceHint)
            else -> throw GenericUiDescriptorException(
                "Unexpected character '$ch' at offset ${cursor.pos}${formatHint(sourceHint)}"
            )
        }
    }

    private fun readObject(text: String, cursor: Cursor, sourceHint: String): JsonObjectNode {
        cursor.pos++ // '{'
        val entries = linkedMapOf<String, JsonNode>()
        skipWhitespace(text, cursor)
        if (cursor.pos < text.length && text[cursor.pos] == '}') {
            cursor.pos++
            return JsonObjectNode(entries)
        }
        while (cursor.pos < text.length) {
            skipWhitespace(text, cursor)
            if (cursor.pos >= text.length || text[cursor.pos] != '"') {
                throw GenericUiDescriptorException(
                    "Expected JSON object key string at offset ${cursor.pos}${formatHint(sourceHint)}"
                )
            }
            val key = readString(text, cursor, sourceHint)
            skipWhitespace(text, cursor)
            if (cursor.pos >= text.length || text[cursor.pos] != ':') {
                throw GenericUiDescriptorException(
                    "Expected ':' after key '$key' at offset ${cursor.pos}${formatHint(sourceHint)}"
                )
            }
            cursor.pos++ // ':'
            entries[key] = readValue(text, cursor, sourceHint)
            skipWhitespace(text, cursor)
            if (cursor.pos >= text.length) {
                throw GenericUiDescriptorException("Unterminated JSON object${formatHint(sourceHint)}")
            }
            when (text[cursor.pos]) {
                ',' -> cursor.pos++
                '}' -> {
                    cursor.pos++
                    return JsonObjectNode(entries)
                }
                else -> throw GenericUiDescriptorException(
                    "Expected ',' or '}' at offset ${cursor.pos}${formatHint(sourceHint)}"
                )
            }
        }
        throw GenericUiDescriptorException("Unterminated JSON object${formatHint(sourceHint)}")
    }

    private fun readArray(text: String, cursor: Cursor, sourceHint: String): JsonArrayNode {
        cursor.pos++ // '['
        val elements = mutableListOf<JsonNode>()
        skipWhitespace(text, cursor)
        if (cursor.pos < text.length && text[cursor.pos] == ']') {
            cursor.pos++
            return JsonArrayNode(elements)
        }
        while (cursor.pos < text.length) {
            elements.add(readValue(text, cursor, sourceHint))
            skipWhitespace(text, cursor)
            if (cursor.pos >= text.length) {
                throw GenericUiDescriptorException("Unterminated JSON array${formatHint(sourceHint)}")
            }
            when (text[cursor.pos]) {
                ',' -> cursor.pos++
                ']' -> {
                    cursor.pos++
                    return JsonArrayNode(elements)
                }
                else -> throw GenericUiDescriptorException(
                    "Expected ',' or ']' at offset ${cursor.pos}${formatHint(sourceHint)}"
                )
            }
        }
        throw GenericUiDescriptorException("Unterminated JSON array${formatHint(sourceHint)}")
    }

    private fun readString(text: String, cursor: Cursor, sourceHint: String): String {
        cursor.pos++ // opening '"'
        val n = text.length
        val start = cursor.pos
        var sb: StringBuilder? = null
        var chunkStart = start
        while (cursor.pos < n) {
            val ch = text[cursor.pos]
            if (ch == '"') {
                val out = if (sb == null) {
                    text.substring(chunkStart, cursor.pos)
                } else {
                    sb.append(text, chunkStart, cursor.pos).toString()
                }
                cursor.pos++
                return out
            }
            if (ch == '\\') {
                val builder = sb ?: StringBuilder().also { sb = it }
                if (cursor.pos > chunkStart) {
                    builder.append(text, chunkStart, cursor.pos)
                }
                cursor.pos++
                if (cursor.pos >= n) {
                    throw GenericUiDescriptorException("Unterminated escape in JSON string${formatHint(sourceHint)}")
                }
                when (val esc = text[cursor.pos]) {
                    '"' -> builder.append('"')
                    '\\' -> builder.append('\\')
                    '/' -> builder.append('/')
                    'b' -> builder.append('\b')
                    'f' -> builder.append('\u000C')
                    'n' -> builder.append('\n')
                    'r' -> builder.append('\r')
                    't' -> builder.append('\t')
                    'u' -> {
                        if (cursor.pos + 4 >= n) {
                            throw GenericUiDescriptorException(
                                "Invalid unicode escape in JSON string${formatHint(sourceHint)}"
                            )
                        }
                        val hex = text.substring(cursor.pos + 1, cursor.pos + 5)
                        val code = hex.toIntOrNull(16)
                            ?: throw GenericUiDescriptorException(
                                "Invalid unicode escape '\\u$hex'${formatHint(sourceHint)}"
                            )
                        builder.append(code.toChar())
                        cursor.pos += 4
                    }
                    else -> throw GenericUiDescriptorException(
                        "Invalid escape '\\$esc' in JSON string${formatHint(sourceHint)}"
                    )
                }
                cursor.pos++
                chunkStart = cursor.pos
                continue
            }
            cursor.pos++
        }
        throw GenericUiDescriptorException("Unterminated JSON string${formatHint(sourceHint)}")
    }

    private fun readBoolean(text: String, cursor: Cursor, sourceHint: String): JsonBooleanNode =
        when {
            text.startsWith("true", cursor.pos) -> {
                cursor.pos += 4
                JsonBooleanNode(true)
            }
            text.startsWith("false", cursor.pos) -> {
                cursor.pos += 5
                JsonBooleanNode(false)
            }
            else -> throw GenericUiDescriptorException(
                "Invalid boolean literal at offset ${cursor.pos}${formatHint(sourceHint)}"
            )
        }

    private fun readNull(text: String, cursor: Cursor, sourceHint: String): JsonNullNode {
        if (!text.startsWith("null", cursor.pos)) {
            throw GenericUiDescriptorException(
                "Invalid null literal at offset ${cursor.pos}${formatHint(sourceHint)}"
            )
        }
        cursor.pos += 4
        return JsonNullNode
    }

    private fun readNumber(text: String, cursor: Cursor, sourceHint: String): JsonNumberNode {
        val start = cursor.pos
        val n = text.length
        if (text[cursor.pos] == '-') cursor.pos++
        while (cursor.pos < n && text[cursor.pos].isDigit()) cursor.pos++
        if (cursor.pos < n && text[cursor.pos] == '.') {
            cursor.pos++
            while (cursor.pos < n && text[cursor.pos].isDigit()) cursor.pos++
        }
        if (cursor.pos < n && (text[cursor.pos] == 'e' || text[cursor.pos] == 'E')) {
            cursor.pos++
            if (cursor.pos < n && (text[cursor.pos] == '+' || text[cursor.pos] == '-')) cursor.pos++
            while (cursor.pos < n && text[cursor.pos].isDigit()) cursor.pos++
        }
        val raw = text.substring(start, cursor.pos)
        if (raw == "-" || raw.isEmpty()) {
            throw GenericUiDescriptorException(
                "Invalid number literal at offset $start${formatHint(sourceHint)}"
            )
        }
        return JsonNumberNode(raw)
    }

    private fun skipWhitespace(text: String, cursor: Cursor) {
        val n = text.length
        while (cursor.pos < n && text[cursor.pos].isWhitespace()) {
            cursor.pos++
        }
    }

    private class Cursor(var pos: Int)

    private sealed interface JsonNode

    private object JsonNullNode : JsonNode

    private class JsonBooleanNode(val value: Boolean) : JsonNode

    private class JsonNumberNode(val raw: String) : JsonNode

    private class JsonStringNode(val value: String) : JsonNode

    private class JsonArrayNode(val elements: List<JsonNode>) : JsonNode

    private class JsonObjectNode(val entries: Map<String, JsonNode>) : JsonNode {
        fun hasDescriptorIdentity(): Boolean =
            listOf("modulePath", "extensionModulePath", "gradleModulePath", "id", "extensionId")
                .any { entries[it] is JsonStringNode }

        fun firstString(vararg keys: String): String? {
            for (k in keys) {
                val node = entries[k]
                if (node is JsonStringNode) return node.value
            }
            return null
        }

        fun firstBoolean(vararg keys: String): Boolean? {
            for (k in keys) {
                when (val node = entries[k]) {
                    is JsonBooleanNode -> return node.value
                    is JsonStringNode -> node.value.trim().lowercase().toBooleanStrictOrNull()?.let { return it }
                    else -> Unit
                }
            }
            return null
        }

        fun firstInt(vararg keys: String): Int? {
            for (k in keys) {
                when (val node = entries[k]) {
                    is JsonNumberNode -> node.raw.toIntOrNull()?.let { return it }
                    is JsonStringNode -> node.value.trim().toIntOrNull()?.let { return it }
                    else -> Unit
                }
            }
            return null
        }

        fun stringList(vararg keys: String): List<String> {
            for (k in keys) {
                val arr = entries[k] as? JsonArrayNode ?: continue
                return arr.elements
                    .mapNotNull { (it as? JsonStringNode)?.value?.trim()?.takeIf { s -> s.isNotEmpty() } }
            }
            return emptyList()
        }

        fun arrayField(key: String): JsonArrayNode? = entries[key] as? JsonArrayNode

        fun objectField(key: String): JsonObjectNode? = entries[key] as? JsonObjectNode
    }
}
