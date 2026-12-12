package com.nexustools.genericui.ide.model

import java.net.URI
import java.net.URISyntaxException
import java.net.URL
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.jar.JarFile
import java.util.stream.Collectors
import java.util.zip.ZipFile

/**
 * Dynamic, metadata-driven catalog of GenericUI extension descriptors discovered from
 * `META-INF/genericui/extensions/<id>.json` across:
 * 1. Bundled resources / classpath (including optional `index.json` / `index.txt`)
 * 2. The configured GenericUI workspace (`genericUiLibPath` or `GENERICUI_HOME`)
 * 3. Project-local `META-INF/genericui/extensions/` directories (and `<project>/lib/GenericUI`)
 *
 * Unknown / third-party `custom(":...")` module paths are preserved without failing catalog lookups.
 */
class GenericUiExtensionCatalog(
    descriptors: List<GenericUiExtensionDescriptor>
) {
    private val orderedDescriptors: List<GenericUiExtensionDescriptor> = sortDescriptors(descriptors)

    /** Distinct extension categories ordered cleanly for UI grouping. */
    val categories: List<String> = orderedDescriptors
        .map { it.category }
        .distinct()

    /** Returns all discovered extension descriptors in canonical display order. */
    fun all(): List<GenericUiExtensionDescriptor> = orderedDescriptors

    /** Returns true when no extension descriptors were discovered. */
    fun isEmpty(): Boolean = orderedDescriptors.isEmpty()

    /** Returns all discovered extensions belonging to [category] in canonical display order. */
    fun byCategory(category: String): List<GenericUiExtensionDescriptor> =
        orderedDescriptors.filter { it.category.equals(category.trim(), ignoreCase = true) }

    /** Looks up a descriptor by exact [id] (case-insensitive). */
    fun findById(id: String): GenericUiExtensionDescriptor? {
        val trimmed = id.trim()
        if (trimmed.isEmpty()) return null
        return orderedDescriptors.firstOrNull { it.id.equals(trimmed, ignoreCase = true) }
    }

    /** Looks up a descriptor by primary Gradle [modulePath] (case-insensitive). */
    fun findByModulePath(modulePath: String): GenericUiExtensionDescriptor? {
        val trimmed = modulePath.trim()
        if (trimmed.isEmpty()) return null
        return orderedDescriptors.firstOrNull { it.modulePath.equals(trimmed, ignoreCase = true) }
    }

    /** Looks up a descriptor by DSL call identifier, ID, or alias. */
    fun findByCallName(name: String): GenericUiExtensionDescriptor? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        return orderedDescriptors.firstOrNull { it.matchesCallName(trimmed) }
    }

    /**
     * Looks up a descriptor by Gradle boolean property name using generic conventions:
     * direct call-name match, `<name>Enabled` suffix, or `use<Name>` prefix.
     */
    fun findByPropertyName(name: String): GenericUiExtensionDescriptor? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        findByCallName(trimmed)?.let { return it }
        if (trimmed.length > "Enabled".length && trimmed.endsWith("Enabled", ignoreCase = true)) {
            findByCallName(trimmed.dropLast("Enabled".length))?.let { return it }
        }
        if (trimmed.length > 3 && trimmed.startsWith("use", ignoreCase = true) && trimmed[3].isUpperCase()) {
            findByCallName(trimmed.drop(3))?.let { return it }
        }
        return null
    }

    /** Looks up a descriptor by any matching ID, DSL name, alias, primary module path, or companion path. */
    fun find(idOrPathOrDsl: String): GenericUiExtensionDescriptor? {
        val trimmed = idOrPathOrDsl.trim()
        if (trimmed.isEmpty()) return null
        return orderedDescriptors.firstOrNull { it.matchesIdentifier(trimmed) }
    }

    /**
     * Looks up the descriptor matching [selection] by module path, ID, or DSL call name.
     */
    fun descriptorFor(selection: ExtensionSelection): GenericUiExtensionDescriptor? {
        if (selection.modulePath.isNotBlank()) {
            findByModulePath(selection.modulePath)?.let { return it }
        }
        if (selection.extensionId.isNotBlank()) {
            find(selection.extensionId)?.let { return it }
        }
        if (selection.dslCallName.isNotBlank()) {
            findByCallName(selection.dslCallName)?.let { return it }
        }
        return null
    }

    /**
     * Expands [selected] transitively across catalog-declared [GenericUiExtensionDescriptor.requiredExtensions],
     * filtering catalog entries incompatible with non-empty [backends] while preserving unknown/custom
     * [ExtensionSelection]s verbatim.
     */
    fun resolveTransitive(
        selected: Set<ExtensionSelection>,
        backends: Set<GenericUiTargetBackend> = emptySet()
    ): Set<ExtensionSelection> {
        val expandedCatalog = linkedSetOf<GenericUiExtensionDescriptor>()
        val preservedCustom = linkedMapOf<String, ExtensionSelection>()
        val queue = ArrayDeque<GenericUiExtensionDescriptor>()

        for (item in selected) {
            val desc = descriptorFor(item)
            if (desc != null) {
                if (desc.supportsAnyBackend(backends)) {
                    queue.addLast(desc)
                }
            } else {
                val normalized = if (item.modulePath.isNotBlank() && !item.isCustom && item.dslCallName.isBlank()) {
                    item.copy(isCustom = true)
                } else {
                    item
                }
                preservedCustom.putIfAbsent(normalized.canonicalKey, normalized)
            }
        }

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (!current.supportsAnyBackend(backends)) continue
            if (expandedCatalog.add(current)) {
                for (reqToken in current.requiredExtensions) {
                    val reqDesc = find(reqToken) ?: continue
                    if (reqDesc !in expandedCatalog && reqDesc.supportsAnyBackend(backends)) {
                        queue.addLast(reqDesc)
                    }
                }
            }
        }

        val result = linkedSetOf<ExtensionSelection>()
        for (desc in orderedDescriptors) {
            if (desc in expandedCatalog) {
                result.add(desc.toSelection())
            }
        }
        val knownKeys = result.mapTo(HashSet()) { it.canonicalKey }
        for ((key, customSel) in preservedCustom) {
            if (key !in knownKeys) {
                result.add(customSel)
            }
        }
        return result
    }

    /** Returns the resolved [GenericUiExtensionDescriptor]s for [selected] on [backends] in canonical order. */
    fun resolveDescriptors(
        selected: Set<ExtensionSelection>,
        backends: Set<GenericUiTargetBackend> = emptySet()
    ): List<GenericUiExtensionDescriptor> {
        val resolved = resolveTransitive(selected, backends)
        return resolved.mapNotNull { descriptorFor(it) }
    }

    /**
     * Returns the ordered list of Gradle module paths for [selected] (including transitive base modules,
     * custom paths, and active companion role submodules such as `:alien`, `:remote`, and `:dsl`
     * whenever an extension declaring that `activatesCompanionRole` is enabled).
     */
    fun resolveModulePaths(
        selected: Set<ExtensionSelection>,
        backends: Set<GenericUiTargetBackend> = emptySet()
    ): List<String> {
        val resolvedSelections = resolveTransitive(selected, backends)
        val resolvedDescriptors = resolvedSelections.mapNotNull { descriptorFor(it) }
        val activeRoles = resolvedDescriptors
            .mapNotNull { it.activatesCompanionRole?.trim()?.lowercase()?.takeIf { r -> r.isNotEmpty() } }
            .toCollection(LinkedHashSet())

        val paths = linkedSetOf<String>()
        for (desc in resolvedDescriptors) {
            paths.add(desc.modulePath)
        }
        for (sel in resolvedSelections) {
            if (descriptorFor(sel) == null && sel.modulePath.isNotBlank()) {
                paths.add(sel.modulePath.trim())
            }
        }

        // Emit companion submodules in canonical role order (non-dsl companions first, dsl last).
        val orderedRoles = activeRoles.sortedWith(compareBy<String> { if (it == "dsl") 1 else 0 }.thenBy { it })
        for (role in orderedRoles) {
            for (desc in resolvedDescriptors) {
                desc.companionModuleForRole(role)?.let { paths.add(it) }
            }
        }

        val dslRoleActive = "dsl" in activeRoles
        for (sel in resolvedSelections) {
            if (descriptorFor(sel) == null && sel.modulePath.isNotBlank()) {
                if (sel.enableDslCompanion || (dslRoleActive && sel.enableDslCompanion)) {
                    val base = sel.modulePath.trim()
                    paths.add(if (base.endsWith(":dsl")) base else "$base:dsl")
                }
            }
        }
        return paths.toList()
    }

    /** Returns true when a companion role (such as `"dsl"`, `"alien"`, or `"remote"`) is active in [resolved]. */
    fun isCompanionRoleEnabled(
        role: String,
        resolved: Set<ExtensionSelection>
    ): Boolean {
        val normalizedRole = role.trim().lowercase()
        if (normalizedRole.isEmpty()) return false
        for (sel in resolved) {
            val desc = descriptorFor(sel)
            if (desc?.activatesCompanionRole?.equals(normalizedRole, ignoreCase = true) == true) {
                return true
            }
            if (sel.extensionId.equals(normalizedRole, ignoreCase = true) ||
                sel.modulePath.trim().lowercase().endsWith(":$normalizedRole")
            ) {
                return true
            }
        }
        return false
    }

    /**
     * Returns true when `:extensions:graphics:gpu`, `:extensions:graphics:canvas3d`, or any
     * descriptor declaring `enablesGraphicsConfig = true` is active in [selected] or [customPaths].
     */
    fun isGraphicsConfigActive(
        selected: Set<ExtensionSelection>,
        customPaths: Set<String> = emptySet(),
        backends: Set<GenericUiTargetBackend> = emptySet()
    ): Boolean {
        val resolved = resolveTransitive(selected, backends)
        for (sel in resolved) {
            val desc = descriptorFor(sel)
            if (desc != null && (desc.enablesGraphicsConfig || isCoreGraphicsModulePath(desc.modulePath))) {
                return true
            }
            if (isCoreGraphicsModulePath(sel.modulePath)) {
                return true
            }
        }
        return customPaths.any { isCoreGraphicsModulePath(it) }
    }

    /**
     * Returns true when `:extensions:graphics:gpu`, `:extensions:graphics:canvas3d`, or any
     * descriptor declaring `enablesCanvas3dOptions = true` is active in [selected] or [customPaths].
     */
    fun isCanvas3dOptionsActive(
        selected: Set<ExtensionSelection>,
        customPaths: Set<String> = emptySet(),
        backends: Set<GenericUiTargetBackend> = emptySet()
    ): Boolean {
        val resolved = resolveTransitive(selected, backends)
        for (sel in resolved) {
            val desc = descriptorFor(sel)
            if (desc != null && (desc.enablesCanvas3dOptions || isCoreGraphicsModulePath(desc.modulePath))) {
                return true
            }
            if (isCoreGraphicsModulePath(sel.modulePath)) {
                return true
            }
        }
        return customPaths.any { isCoreGraphicsModulePath(it) }
    }

    /** Returns all extension-contributed starter templates declared in descriptors. */
    fun extensionTemplates(): List<GenericUiStarterTemplate> {
        val seen = linkedMapOf<String, GenericUiStarterTemplate>()
        for (desc in orderedDescriptors) {
            for (tmpl in desc.starterTemplates) {
                val resolvedDefaults = tmpl.defaultExtensions.mapTo(LinkedHashSet()) { sel ->
                    descriptorFor(sel)?.toSelection() ?: sel
                }
                seen.putIfAbsent(tmpl.id.lowercase(), tmpl.copy(defaultExtensions = resolvedDefaults))
            }
        }
        return seen.values.toList()
    }

    /** Returns core IDE templates followed by all descriptor-contributed starter templates. */
    fun templates(): List<GenericUiStarterTemplate> {
        val seen = linkedMapOf<String, GenericUiStarterTemplate>()
        for (core in GenericUiProjectTemplateType.entries) {
            seen[core.id.lowercase()] = core.toStarterTemplate()
        }
        for (extTemplate in extensionTemplates()) {
            seen[extTemplate.id.lowercase()] = extTemplate
        }
        return seen.values.toList()
    }

    /** Finds a core or extension-contributed starter template by [id] (case-insensitive). */
    fun findTemplateById(id: String): GenericUiStarterTemplate? {
        val trimmed = id.trim()
        if (trimmed.isEmpty()) return null
        return templates().firstOrNull { it.id.equals(trimmed, ignoreCase = true) }
    }

    /** Collects starter snippets contributed by resolved descriptors for [templateId]. */
    fun starterSnippetsFor(
        selected: Set<ExtensionSelection>,
        templateId: String,
        backends: Set<GenericUiTargetBackend> = emptySet()
    ): List<GenericUiStarterSnippet> =
        resolveDescriptors(selected, backends)
            .flatMap { it.starterSnippets }
            .filter { it.appliesToTemplate(templateId) }

    /** Collects companion starter file templates contributed by resolved descriptors. */
    fun companionFilesFor(
        selected: Set<ExtensionSelection>,
        backends: Set<GenericUiTargetBackend> = emptySet()
    ): List<GenericUiCompanionFileTemplate> =
        resolveDescriptors(selected, backends)
            .flatMap { it.companionFiles }

    companion object {
        const val DESCRIPTOR_RESOURCE_DIR: String = "META-INF/genericui/extensions"
        const val GRAPHICS_GPU_MODULE_PATH: String = ":extensions:graphics:gpu"
        const val GRAPHICS_CANVAS3D_MODULE_PATH: String = ":extensions:graphics:canvas3d"

        private val CATEGORY_ORDER: List<String> = listOf(
            "Graphics",
            "Physics",
            "Game & Input",
            "Media",
            "Device",
            "Network",
            "Data",
            "System",
            "UI"
        )

        private val parser = GenericUiDescriptorJsonParser()

        /** Returns an empty [GenericUiExtensionCatalog]. */
        fun empty(): GenericUiExtensionCatalog = GenericUiExtensionCatalog(emptyList())

        /** Builds a [GenericUiExtensionCatalog] from explicit [descriptors], deduplicating by canonical module key. */
        fun fromDescriptors(descriptors: Collection<GenericUiExtensionDescriptor>): GenericUiExtensionCatalog {
            val byKey = linkedMapOf<String, GenericUiExtensionDescriptor>()
            for (desc in descriptors) {
                val key = descriptorKey(desc)
                byKey[key] = desc
            }
            return GenericUiExtensionCatalog(byKey.values.toList())
        }

        /** Returns true if [modulePath] identifies `:extensions:graphics:gpu` or `:extensions:graphics:canvas3d`. */
        fun isCoreGraphicsModulePath(modulePath: String): Boolean {
            val norm = modulePath.trim()
            return norm.equals(GRAPHICS_GPU_MODULE_PATH, ignoreCase = true) ||
                norm.equals(GRAPHICS_CANVAS3D_MODULE_PATH, ignoreCase = true)
        }

        /** Resolves default GenericUI workspace path from `GENERICUI_HOME` environment variable, or `""`. */
        fun defaultGenericUiLibPath(envProvider: (String) -> String? = System::getenv): String =
            envProvider("GENERICUI_HOME")?.trim().orEmpty()

        /** Resolves default KNode workspace path from `KNODE_HOME` environment variable, or `""`. */
        fun defaultKNodeLibPath(envProvider: (String) -> String? = System::getenv): String =
            envProvider("KNODE_HOME")?.trim().orEmpty()

        /**
         * Discovers extension descriptors from:
         * 1. Bundled resources / classpath (`META-INF/genericui/extensions/`)
         * 2. Configured GenericUI workspace ([genericUiLibPath], or `<projectRootDir>/lib/GenericUI` if blank)
         * 3. Consumer project local `META-INF/genericui/extensions/` directories ([projectRootDir])
         *
         * Higher-precedence sources override lower-precedence entries for identical module paths.
         */
        fun discover(
            genericUiLibPath: String = defaultGenericUiLibPath(),
            projectRootDir: Path? = null,
            classLoader: ClassLoader? = GenericUiExtensionCatalog::class.java.classLoader
        ): GenericUiExtensionCatalog {
            val merged = linkedMapOf<String, GenericUiExtensionDescriptor>()

            fun addAll(items: List<GenericUiExtensionDescriptor>) {
                for (desc in items) {
                    merged[descriptorKey(desc)] = desc
                }
            }

            if (classLoader != null) {
                addAll(loadFromClasspath(classLoader))
            }

            val workspacePaths = linkedSetOf<Path>()
            val trimmedLib = genericUiLibPath.trim()
            if (trimmedLib.isNotEmpty()) {
                workspacePaths.add(Paths.get(trimmedLib))
            } else if (projectRootDir != null) {
                val linkedLib = projectRootDir.resolve("lib/GenericUI")
                if (Files.exists(linkedLib)) {
                    workspacePaths.add(linkedLib)
                }
            }
            for (wsPath in workspacePaths) {
                addAll(loadFromWorkspacePath(wsPath))
            }

            if (projectRootDir != null) {
                addAll(loadFromProjectRoot(projectRootDir))
            }

            return GenericUiExtensionCatalog(merged.values.toList())
        }

        private fun descriptorKey(desc: GenericUiExtensionDescriptor): String {
            val mp = desc.modulePath.trim()
            return if (mp.isNotEmpty()) mp.lowercase() else desc.id.trim().lowercase()
        }

        private fun sortDescriptors(
            descriptors: List<GenericUiExtensionDescriptor>
        ): List<GenericUiExtensionDescriptor> =
            descriptors.sortedWith(
                compareBy<GenericUiExtensionDescriptor> { categoryRank(it.category) }
                    .thenBy { it.category.lowercase() }
                    .thenBy { it.sortOrder }
                    .thenBy { it.displayName.lowercase() }
                    .thenBy { it.modulePath.lowercase() }
            )

        private fun categoryRank(category: String): Int {
            val idx = CATEGORY_ORDER.indexOfFirst { it.equals(category.trim(), ignoreCase = true) }
            return if (idx >= 0) idx else CATEGORY_ORDER.size
        }

        private fun loadFromClasspath(classLoader: ClassLoader): List<GenericUiExtensionDescriptor> {
            val result = mutableListOf<GenericUiExtensionDescriptor>()
            val urls = classLoader.getResources(DESCRIPTOR_RESOURCE_DIR)
            while (urls.hasMoreElements()) {
                val url = urls.nextElement()
                when (url.protocol) {
                    "file" -> {
                        val dir = resolveFileUrlToPath(url)
                        if (dir != null && Files.isDirectory(dir)) {
                            result.addAll(loadFromDescriptorDirectory(dir))
                        }
                    }
                    "jar" -> {
                        val rawUrl = url.path.substringBefore("!")
                        val jarPath = resolveJarUrlToPath(rawUrl)
                        if (jarPath != null && Files.isRegularFile(jarPath)) {
                            result.addAll(loadFromArchive(jarPath))
                        }
                    }
                }
            }

            // Also support explicit index manifests for custom classloaders that do not enumerate directory URLs.
            val indexTxtUrls = classLoader.getResources("$DESCRIPTOR_RESOURCE_DIR/index.txt")
            while (indexTxtUrls.hasMoreElements()) {
                val url = indexTxtUrls.nextElement()
                val entries = url.openStream().use { stream ->
                    stream.bufferedReader(StandardCharsets.UTF_8).readLines()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() && !it.startsWith("#") }
                }
                for (entry in entries) {
                    val cleaned = entry.removePrefix("./").trimStart('/')
                    val resPath = if (cleaned.startsWith("$DESCRIPTOR_RESOURCE_DIR/")) cleaned else "$DESCRIPTOR_RESOURCE_DIR/$cleaned"
                    classLoader.getResourceAsStream(resPath)?.use { stream ->
                        val text = stream.bufferedReader(StandardCharsets.UTF_8).readText()
                        result.addAll(parser.parseDescriptors(text, resPath))
                    }
                }
            }

            val indexJsonUrls = classLoader.getResources("$DESCRIPTOR_RESOURCE_DIR/index.json")
            while (indexJsonUrls.hasMoreElements()) {
                val url = indexJsonUrls.nextElement()
                val json = url.openStream().use { it.bufferedReader(StandardCharsets.UTF_8).readText() }
                for (entry in parser.parseIndexEntries(json, url.toString())) {
                    val cleaned = entry.removePrefix("./").trimStart('/')
                    val resPath = if (cleaned.startsWith("$DESCRIPTOR_RESOURCE_DIR/")) cleaned else "$DESCRIPTOR_RESOURCE_DIR/$cleaned"
                    classLoader.getResourceAsStream(resPath)?.use { stream ->
                        val text = stream.bufferedReader(StandardCharsets.UTF_8).readText()
                        result.addAll(parser.parseDescriptors(text, resPath))
                    }
                }
            }
            return result
        }

        private fun resolveFileUrlToPath(url: URL): Path? =
            try {
                Paths.get(url.toURI())
            } catch (_: URISyntaxException) {
                val decoded = URLDecoder.decode(url.path, StandardCharsets.UTF_8.name())
                val adjusted = if (decoded.length >= 3 && decoded[0] == '/' && decoded[2] == ':') decoded.substring(1) else decoded
                Paths.get(adjusted)
            }

        private fun resolveJarUrlToPath(rawFilePart: String): Path? =
            try {
                if (rawFilePart.startsWith("file:", ignoreCase = true)) {
                    Paths.get(URI(rawFilePart))
                } else {
                    val decoded = URLDecoder.decode(rawFilePart, StandardCharsets.UTF_8.name())
                    val adjusted = if (decoded.length >= 3 && decoded[0] == '/' && decoded[2] == ':') decoded.substring(1) else decoded
                    Paths.get(adjusted)
                }
            } catch (_: URISyntaxException) {
                val withoutScheme = rawFilePart.substringAfter("file:")
                val decoded = URLDecoder.decode(withoutScheme, StandardCharsets.UTF_8.name())
                val adjusted = if (decoded.length >= 3 && decoded[0] == '/' && decoded[2] == ':') decoded.substring(1) else decoded
                Paths.get(adjusted)
            }

        private fun loadFromWorkspacePath(workspacePath: Path): List<GenericUiExtensionDescriptor> {
            val normalized = workspacePath.toAbsolutePath().normalize()
            if (!Files.exists(normalized)) return emptyList()
            if (Files.isRegularFile(normalized)) {
                val name = normalized.fileName.toString().lowercase()
                return when {
                    name.endsWith(".jar") || name.endsWith(".zip") || name.endsWith(".klib") ->
                        loadFromArchive(normalized)
                    name.endsWith(".json") ->
                        parser.parseDescriptors(Files.readString(normalized, StandardCharsets.UTF_8), normalized.toString())
                    else -> emptyList()
                }
            }
            if (!Files.isDirectory(normalized)) return emptyList()

            val result = mutableListOf<GenericUiExtensionDescriptor>()
            val normalizedInv = normalized.toString().replace('\\', '/')
            val directDirs = buildList {
                if (normalizedInv.endsWith("/$DESCRIPTOR_RESOURCE_DIR") ||
                    (normalized.fileName?.toString() == "extensions" &&
                        normalized.parent?.fileName?.toString() == "genericui")
                ) {
                    add(normalized)
                }
                add(normalized.resolve(DESCRIPTOR_RESOURCE_DIR))
                add(normalized.resolve("gradle-plugin/src/main/resources/$DESCRIPTOR_RESOURCE_DIR"))
                add(normalized.resolve("gradle-plugin/build/resources/main/$DESCRIPTOR_RESOURCE_DIR"))
            }
            val seenDirs = HashSet<Path>()
            for (dir in directDirs) {
                if (Files.isDirectory(dir)) {
                    val canonical = dir.toRealPath()
                    if (seenDirs.add(canonical)) {
                        result.addAll(loadFromDescriptorDirectory(canonical))
                    }
                }
            }

            val extensionsRoot = normalized.resolve("extensions")
            if (Files.isDirectory(extensionsRoot)) {
                val matchingDirs = Files.walk(extensionsRoot, 10).use { stream ->
                    stream
                        .filter { Files.isDirectory(it) }
                        .filter { dir ->
                            val inv = dir.toString().replace('\\', '/')
                            inv.endsWith("/$DESCRIPTOR_RESOURCE_DIR") &&
                                !inv.contains("/.gradle/") &&
                                !inv.contains("/node_modules/") &&
                                (!inv.contains("/build/") ||
                                    inv.contains("/build/resources/") ||
                                    inv.contains("/build/generated/genericui/"))
                        }
                        .sorted()
                        .collect(Collectors.toList())
                }
                for (dir in matchingDirs) {
                    val canonical = dir.toRealPath()
                    if (seenDirs.add(canonical)) {
                        result.addAll(loadFromDescriptorDirectory(canonical))
                    }
                }
            }
            return result
        }

        private fun loadFromProjectRoot(projectRootDir: Path): List<GenericUiExtensionDescriptor> {
            val result = mutableListOf<GenericUiExtensionDescriptor>()
            val candidateDirs = listOf(
                projectRootDir.resolve(DESCRIPTOR_RESOURCE_DIR),
                projectRootDir.resolve("src/commonMain/resources/$DESCRIPTOR_RESOURCE_DIR"),
                projectRootDir.resolve("src/main/resources/$DESCRIPTOR_RESOURCE_DIR")
            )
            for (dir in candidateDirs) {
                if (Files.isDirectory(dir)) {
                    result.addAll(loadFromDescriptorDirectory(dir))
                }
            }
            return result
        }

        private fun loadFromDescriptorDirectory(dir: Path): List<GenericUiExtensionDescriptor> {
            if (!Files.isDirectory(dir)) return emptyList()
            val files = Files.list(dir).use { stream ->
                stream
                    .filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".json", ignoreCase = true) }
                    .sorted()
                    .collect(Collectors.toList())
            }
            val result = mutableListOf<GenericUiExtensionDescriptor>()
            for (file in files) {
                val text = Files.readString(file, StandardCharsets.UTF_8)
                result.addAll(parser.parseDescriptors(text, file.toString()))
            }
            return result
        }

        private fun loadFromArchive(archivePath: Path): List<GenericUiExtensionDescriptor> {
            val result = mutableListOf<GenericUiExtensionDescriptor>()
            val prefix1 = "$DESCRIPTOR_RESOURCE_DIR/"
            val prefix2 = "default/resources/$DESCRIPTOR_RESOURCE_DIR/"
            val opener = if (archivePath.fileName.toString().endsWith(".jar", ignoreCase = true)) {
                JarFile(archivePath.toFile())
            } else {
                ZipFile(archivePath.toFile())
            }
            opener.use { zip ->
                val entries = zip.entries()
                val matching = mutableListOf<String>()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.isDirectory) continue
                    val norm = entry.name.replace('\\', '/').trimStart('/')
                    if ((norm.startsWith(prefix1) || norm.startsWith(prefix2)) &&
                        norm.endsWith(".json", ignoreCase = true)
                    ) {
                        matching.add(entry.name)
                    }
                }
                for (name in matching.sorted()) {
                    val entry = zip.getEntry(name) ?: continue
                    val text = zip.getInputStream(entry).bufferedReader(StandardCharsets.UTF_8).readText()
                    result.addAll(parser.parseDescriptors(text, "${archivePath.fileName}!$name"))
                }
            }
            return result
        }
    }
}
