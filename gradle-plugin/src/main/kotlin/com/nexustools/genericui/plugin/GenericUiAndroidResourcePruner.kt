package com.nexustools.genericui.plugin

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.jar.JarFile
import java.util.zip.ZipException

/**
 * Android `R.` reachability analyzer and unreferenced asset pruner for production APKs.
 *
 * Combines:
 * 1. R8 `-printusage` dead-symbol output (`parseR8UsageFile`)
 * 2. Binary JVM `.class` constant-pool & `.dex` string-pool scanning (`scanClasspathResourceReferences`)
 * 3. `AndroidManifest.xml` & transitive XML resource reference graph traversal
 * 4. `keepResources` glob matching
 *
 * Prunes unreferenced resource/asset files before APK finalization and writes `android-resource-usage.txt`.
 */
object GenericUiAndroidResourcePruner {

    data class PruneSummary(
        val keptKeys: Set<String>,
        val strippedKeys: Set<String>,
        val removedFiles: List<File>,
        val bytesSaved: Long,
        val reportFile: File
    )

    private val PRUNABLE_RES_DIR_TYPES: Set<String> = setOf(
        "drawable",
        "mipmap",
        "raw",
        "font",
        "xml",
        "anim",
        "animator",
        "interpolator",
        "layout",
        "menu",
        "navigation",
        "transition",
        "color"
    )

    private val RES_TYPE_PATTERN = Regex(
        """@(drawable|mipmap|raw|font|xml|color|anim|animator|interpolator|layout|menu|navigation|transition|style|string)/([A-Za-z0-9_.]+)"""
    )
    private val RES_URI_PATTERN = Regex("""res://([A-Za-z0-9_./\-]+)""")

    /**
     * Parses R8 `-printusage` output (`r8-usage.txt`) and returns dead class names,
     * `class#member` signatures, and normalized `<type>/<name>` keys for stripped
     * `R$*`, `RC$*`, and `Resource$*` members.
     */
    fun parseR8UsageFile(usageFile: File): Set<String> {
        if (!usageFile.isFile) return emptySet()
        val dead = linkedSetOf<String>()
        var currentClass: String? = null

        for (rawLine in usageFile.readLines(StandardCharsets.UTF_8)) {
            if (rawLine.isBlank()) continue
            val isIndented = rawLine[0] == ' ' || rawLine[0] == '\t'
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("#")) continue

            if (!isIndented) {
                val className = trimmed.removeSuffix(":").trim()
                if (className.isNotEmpty()) {
                    currentClass = className
                    if (!trimmed.endsWith(":")) {
                        dead.add(className)
                    }
                }
            } else {
                val owner = currentClass ?: continue
                val memberName = extractMemberNameFromR8UsageLine(trimmed) ?: continue
                dead.add("$owner#$memberName")
                extractResourceTypeFromHolderClass(owner)?.let { resType ->
                    if (!memberName.startsWith("<") &&
                        memberName != "INSTANCE" &&
                        memberName != "\$VALUES" &&
                        memberName != "serialVersionUID"
                    ) {
                        val normalizedName = normalizeGetterOrFieldName(memberName)
                        if (normalizedName.isNotEmpty()) {
                            dead.add("$resType/$normalizedName")
                        }
                    }
                }
            }
        }
        return dead
    }

    /**
     * Scans surviving compiled `.class` / `.jar` / `.dex` inputs, `AndroidManifest.xml`,
     * transitive XML resources in [stagedAppResDir], and [keepPatterns] to collect all
     * reachable resource keys (`"<type>/<stem>"`) and asset relative paths.
     */
    fun scanClasspathResourceReferences(
        classpathInputs: Collection<File>,
        manifestFile: File? = null,
        stagedAppResDir: File? = null,
        deadUsageEntries: Set<String> = emptySet(),
        keepPatterns: List<String> = emptyList()
    ): Set<String> {
        val refs = linkedSetOf<String>()
        val deadClasses = hashSetOf<String>()
        val deadMembers = hashSetOf<String>()
        for (entry in deadUsageEntries) {
            if ('#' in entry) {
                deadMembers.add(entry)
            } else if ('/' !in entry) {
                deadClasses.add(entry)
            }
        }

        for (input in classpathInputs) {
            when {
                input.isFile && input.extension.equals("class", ignoreCase = true) -> {
                    scanClassBytes(input.readBytes(), deadClasses, deadMembers, refs)
                }
                input.isFile && input.extension.equals("dex", ignoreCase = true) -> {
                    scanDexBytes(input.readBytes(), refs)
                }
                input.isFile && (input.extension.equals("jar", ignoreCase = true) || input.extension.equals("zip", ignoreCase = true)) -> {
                    scanJarFile(input, deadClasses, deadMembers, refs)
                }
                input.isDirectory -> {
                    input.walkTopDown().filter { it.isFile }.forEach { child ->
                        when (child.extension.lowercase(Locale.US)) {
                            "class" -> scanClassBytes(child.readBytes(), deadClasses, deadMembers, refs)
                            "dex" -> scanDexBytes(child.readBytes(), refs)
                        }
                    }
                }
            }
        }

        if (manifestFile != null && manifestFile.isFile) {
            collectXmlDomReferences(manifestFile, refs)
        }

        if (stagedAppResDir != null && stagedAppResDir.isDirectory) {
            collectTransitiveXmlReferences(stagedAppResDir, refs, keepPatterns)
        }

        return refs
    }

    /**
     * Removes unreferenced resource files from [stagedAppResDir] and [assetRoots], preserving
     * manifest/XML/code-reachable entries and [keepPatterns] matches, and writes a detailed
     * usage report to [reportFile].
     */
    fun pruneUnreferencedAssets(
        stagedAppResDir: File,
        assetRoots: List<File>,
        referencedKeys: Set<String>,
        deadUsageEntries: Set<String>,
        keepPatterns: List<String>,
        reportFile: File
    ): PruneSummary {
        val keptKeys = linkedSetOf<String>()
        val strippedKeys = linkedSetOf<String>()
        val removedFiles = mutableListOf<File>()
        val removedFileSizes = linkedMapOf<String, Long>()
        var bytesSaved = 0L

        val normalizedRefs = referencedKeys.map { it.lowercase(Locale.US) }.toSet()
        val deadKeysFromUsage = extractDeadResourceKeys(deadUsageEntries)

        if (stagedAppResDir.isDirectory) {
            val subDirs = stagedAppResDir.listFiles()?.filter { it.isDirectory }?.sortedBy { it.name }.orEmpty()
            for (subDir in subDirs) {
                val baseType = subDir.name.substringBefore('-').lowercase(Locale.US)
                if (baseType !in PRUNABLE_RES_DIR_TYPES) continue

                val files = subDir.listFiles()?.filter { it.isFile }?.sortedBy { it.name }.orEmpty()
                for (file in files) {
                    val stem = resourceFileStem(file.name)
                    val key = "$baseType/$stem"
                    val keyLower = key.lowercase(Locale.US)
                    val relPath = "${subDir.name}/${file.name}"
                    val baseRelPath = "$baseType/${file.name}"

                    val explicitlyMatchedKeep = matchesAnyKeepPattern(
                        candidates = listOf(key, relPath, baseRelPath, file.name),
                        keepPatterns = keepPatterns
                    )
                    val isReferenced = keyLower in normalizedRefs ||
                        relPath.lowercase(Locale.US) in normalizedRefs ||
                        baseRelPath.lowercase(Locale.US) in normalizedRefs ||
                        explicitlyMatchedKeep

                    if (isReferenced) {
                        keptKeys.add(key)
                    } else {
                        val size = file.length()
                        if (file.delete()) {
                            bytesSaved += size
                            removedFiles.add(file)
                            removedFileSizes[relPath] = size
                            strippedKeys.add(key)
                        }
                    }
                }
                if (subDir.listFiles().isNullOrEmpty()) {
                    subDir.delete()
                }
            }
        }

        for (assetRoot in assetRoots) {
            if (!assetRoot.isDirectory) continue
            val allFiles = assetRoot.walkTopDown().filter { it.isFile }.sortedBy { it.invariantSeparatorsPath }.toList()
            for (assetFile in allFiles) {
                val rel = assetFile.relativeTo(assetRoot).invariantSeparatorsPath.trimStart('/')
                val prefixedRel = if (rel.startsWith("assets/")) rel else "assets/$rel"
                val relWithoutPrefix = rel.removePrefix("assets/")
                val stem = assetFile.nameWithoutExtension
                val candidates = buildList {
                    add(rel)
                    add(prefixedRel)
                    add(relWithoutPrefix)
                    add(assetFile.name)
                    add("raw/$stem")
                    val parentName = assetFile.parentFile?.name?.lowercase(Locale.US).orEmpty()
                    if (parentName.isNotEmpty() && parentName != assetRoot.name.lowercase(Locale.US)) {
                        add("$parentName/$stem")
                    }
                }.distinct()

                val isKept = candidates.any { it.lowercase(Locale.US) in normalizedRefs } ||
                    matchesAnyKeepPattern(candidates, keepPatterns)

                if (isKept) {
                    keptKeys.add(prefixedRel)
                } else {
                    val size = assetFile.length()
                    if (assetFile.delete()) {
                        bytesSaved += size
                        removedFiles.add(assetFile)
                        removedFileSizes[prefixedRel] = size
                        strippedKeys.add(prefixedRel)
                    }
                }
            }
            pruneEmptyDirectories(assetRoot, keepRoot = true)
        }

        for (deadKey in deadKeysFromUsage) {
            if (deadKey !in keptKeys) {
                strippedKeys.add(deadKey)
            }
        }

        writeReport(
            reportFile = reportFile,
            keptKeys = keptKeys,
            strippedKeys = strippedKeys,
            removedFileSizes = removedFileSizes,
            bytesSaved = bytesSaved
        )

        return PruneSummary(
            keptKeys = keptKeys,
            strippedKeys = strippedKeys,
            removedFiles = removedFiles,
            bytesSaved = bytesSaved,
            reportFile = reportFile
        )
    }

    internal fun matchesKeepPattern(candidate: String, pattern: String): Boolean {
        val normCandidate = candidate.trim().replace('\\', '/').trimStart('/')
        val normPattern = pattern.trim().replace('\\', '/').trimStart('/')
        if (normPattern.isEmpty()) return false
        if (normPattern == "*") return true

        val regex = buildString {
            append('^')
            var i = 0
            while (i < normPattern.length) {
                val ch = normPattern[i]
                when (ch) {
                    '*' -> {
                        if (i + 1 < normPattern.length && normPattern[i + 1] == '*') {
                            append(".*")
                            i += 2
                            continue
                        } else {
                            append("[^/]*")
                        }
                    }
                    '?' -> append("[^/]")
                    '.', '(', ')', '+', '|', '^', '$', '@', '%', '{', '}', '[', ']', '\\' -> {
                        append('\\').append(ch)
                    }
                    else -> append(ch)
                }
                i++
            }
            append('$')
        }
        return Regex(regex, RegexOption.IGNORE_CASE).matches(normCandidate)
    }

    private fun matchesAnyKeepPattern(candidates: List<String>, keepPatterns: List<String>): Boolean {
        if (keepPatterns.isEmpty()) return false
        for (pattern in keepPatterns) {
            for (cand in candidates) {
                if (matchesKeepPattern(cand, pattern)) return true
            }
        }
        return false
    }

    private fun scanJarFile(
        jarFile: File,
        deadClasses: Set<String>,
        deadMembers: Set<String>,
        refs: MutableSet<String>
    ) {
        try {
            JarFile(jarFile).use { jf ->
                val entries = jf.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.isDirectory) continue
                    val name = entry.name.trimStart('/')
                    if (name.endsWith(".class", ignoreCase = true)) {
                        val bytes = jf.getInputStream(entry).use { it.readBytes() }
                        scanClassBytes(bytes, deadClasses, deadMembers, refs)
                    } else if (name.endsWith(".dex", ignoreCase = true)) {
                        val bytes = jf.getInputStream(entry).use { it.readBytes() }
                        scanDexBytes(bytes, refs)
                    }
                }
            }
        } catch (_: ZipException) {
            return
        } catch (_: IOException) {
            return
        }
    }

    private fun scanClassBytes(
        bytes: ByteArray,
        deadClasses: Set<String>,
        deadMembers: Set<String>,
        refs: MutableSet<String>
    ) {
        if (bytes.size < 10) return
        val dis = DataInputStream(ByteArrayInputStream(bytes))
        try {
            val magic = dis.readInt()
            if (magic != 0xCAFEBABE.toInt()) return
            dis.readUnsignedShort() // minor
            dis.readUnsignedShort() // major
            val cpCount = dis.readUnsignedShort()
            if (cpCount <= 1) return

            val utf8s = arrayOfNulls<String>(cpCount)
            val classNameIdx = IntArray(cpCount)
            val stringUtf8Idx = IntArray(cpCount)
            val natNameIdx = IntArray(cpCount)
            val refClassIdx = IntArray(cpCount)
            val refNatIdx = IntArray(cpCount)
            val tags = IntArray(cpCount)

            var i = 1
            while (i < cpCount) {
                val tag = dis.readUnsignedByte()
                tags[i] = tag
                when (tag) {
                    1 -> utf8s[i] = dis.readUTF()
                    3, 4 -> dis.skipBytes(4)
                    5, 6 -> {
                        dis.skipBytes(8)
                        i++ // 8-byte constants occupy two constant pool slots
                    }
                    7 -> classNameIdx[i] = dis.readUnsignedShort()
                    8 -> stringUtf8Idx[i] = dis.readUnsignedShort()
                    9, 10, 11 -> {
                        refClassIdx[i] = dis.readUnsignedShort()
                        refNatIdx[i] = dis.readUnsignedShort()
                    }
                    12 -> {
                        natNameIdx[i] = dis.readUnsignedShort()
                        dis.readUnsignedShort() // descriptor index
                    }
                    15 -> dis.skipBytes(3)
                    16, 19, 20 -> dis.skipBytes(2)
                    17, 18 -> dis.skipBytes(4)
                    else -> return
                }
                i++
            }

            dis.readUnsignedShort() // access_flags
            val thisClassCpIdx = dis.readUnsignedShort()
            val thisInternalName = resolveClassName(thisClassCpIdx, classNameIdx, utf8s).orEmpty()
            val thisBinaryName = thisInternalName.replace('/', '.')
            if (thisBinaryName in deadClasses) return

            val isResourceHolderClass = isResourceHolderClassName(thisBinaryName)

            for (idx in 1 until cpCount) {
                when (tags[idx]) {
                    8 -> { // CONSTANT_String
                        val literal = utf8s.getOrNull(stringUtf8Idx[idx]) ?: continue
                        if (!isResourceHolderClass) {
                            extractLiteralReferences(literal, refs)
                        }
                    }
                    9, 10, 11 -> { // Fieldref / Methodref / InterfaceMethodref
                        val ownerInternal = resolveClassName(refClassIdx[idx], classNameIdx, utf8s) ?: continue
                        val ownerBinary = ownerInternal.replace('/', '.')
                        val memberName = resolveNatName(refNatIdx[idx], natNameIdx, utf8s) ?: continue
                        if (ownerBinary in deadClasses) continue
                        if ("$ownerBinary#$memberName" in deadMembers) continue

                        val resType = extractResourceTypeFromHolderClass(ownerBinary) ?: continue
                        if (memberName.startsWith("<") ||
                            memberName == "INSTANCE" ||
                            memberName == "\$VALUES"
                        ) {
                            continue
                        }
                        val normalized = normalizeGetterOrFieldName(memberName)
                        if (normalized.isNotEmpty()) {
                            refs.add("$resType/$normalized")
                        }
                    }
                }
            }

            if (!isResourceHolderClass) {
                for (idx in 1 until cpCount) {
                    if (tags[idx] == 1) {
                        val text = utf8s[idx] ?: continue
                        if (text.contains("res://") ||
                            text.contains("@drawable/") ||
                            text.contains("@raw/") ||
                            text.contains("@font/") ||
                            text.contains("@xml/") ||
                            text.contains("@mipmap/")
                        ) {
                            extractLiteralReferences(text, refs)
                        }
                    }
                }
            }
        } catch (_: EOFException) {
            return
        } catch (_: IOException) {
            return
        }
    }

    private fun scanDexBytes(bytes: ByteArray, refs: MutableSet<String>) {
        if (bytes.size < 0x40) return
        if (bytes[0] != 'd'.code.toByte() ||
            bytes[1] != 'e'.code.toByte() ||
            bytes[2] != 'x'.code.toByte() ||
            bytes[3] != '\n'.code.toByte()
        ) {
            return
        }
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val stringIdsSize = buf.getInt(0x38)
        val stringIdsOff = buf.getInt(0x3C)
        if (stringIdsSize <= 0 || stringIdsOff <= 0) return
        if (stringIdsOff.toLong() + stringIdsSize.toLong() * 4L > bytes.size.toLong()) return

        for (i in 0 until stringIdsSize) {
            val strDataOff = buf.getInt(stringIdsOff + i * 4)
            if (strDataOff <= 0 || strDataOff >= bytes.size) continue
            val text = readDexMutf8String(bytes, strDataOff) ?: continue
            if (text.contains("res://") || text.indexOf('@') >= 0) {
                extractLiteralReferences(text, refs)
            }
        }
    }

    private fun readDexMutf8String(bytes: ByteArray, offset: Int): String? {
        var pos = offset
        // Skip ULEB128 utf16_size
        var shift = 0
        while (pos < bytes.size && shift < 35) {
            val b = bytes[pos++].toInt() and 0xFF
            if ((b and 0x80) == 0) break
            shift += 7
        }
        val start = pos
        while (pos < bytes.size && bytes[pos].toInt() != 0) {
            pos++
        }
        if (pos <= start) return null
        return String(bytes, start, pos - start, StandardCharsets.UTF_8)
    }

    private fun resolveClassName(cpIdx: Int, classNameIdx: IntArray, utf8s: Array<String?>): String? {
        if (cpIdx <= 0 || cpIdx >= classNameIdx.size) return null
        val nameIdx = classNameIdx[cpIdx]
        if (nameIdx <= 0 || nameIdx >= utf8s.size) return null
        return utf8s[nameIdx]
    }

    private fun resolveNatName(cpIdx: Int, natNameIdx: IntArray, utf8s: Array<String?>): String? {
        if (cpIdx <= 0 || cpIdx >= natNameIdx.size) return null
        val nameIdx = natNameIdx[cpIdx]
        if (nameIdx <= 0 || nameIdx >= utf8s.size) return null
        return utf8s[nameIdx]
    }

    private fun extractLiteralReferences(text: String, refs: MutableSet<String>) {
        for (m in RES_TYPE_PATTERN.findAll(text)) {
            val type = m.groupValues[1].lowercase(Locale.US)
            val name = m.groupValues[2]
            refs.add("$type/$name")
        }
        for (m in RES_URI_PATTERN.findAll(text)) {
            val rawPath = m.groupValues[1].trimStart('/').replace('\\', '/')
            val stripped = rawPath.removePrefix("app/").removePrefix("gui/")
            refs.add(rawPath)
            refs.add(stripped)
            val firstSeg = stripped.substringBefore('/').lowercase(Locale.US)
            val fileName = stripped.substringAfterLast('/')
            val stem = resourceFileStem(fileName)
            if (firstSeg in PRUNABLE_RES_DIR_TYPES && stem.isNotEmpty()) {
                refs.add("$firstSeg/$stem")
            }
        }
    }

    private fun collectTransitiveXmlReferences(
        stagedAppResDir: File,
        refs: MutableSet<String>,
        keepPatterns: List<String>
    ) {
        val xmlFilesByKey = linkedMapOf<String, MutableList<File>>()
        val valuesXmlFiles = mutableListOf<File>()

        stagedAppResDir.listFiles()?.filter { it.isDirectory }?.forEach { subDir ->
            val baseType = subDir.name.substringBefore('-').lowercase(Locale.US)
            val files = subDir.listFiles()?.filter { it.isFile && it.extension.equals("xml", ignoreCase = true) }.orEmpty()
            if (baseType == "values") {
                valuesXmlFiles.addAll(files)
            } else if (baseType in PRUNABLE_RES_DIR_TYPES) {
                for (file in files) {
                    val key = "$baseType/${resourceFileStem(file.name)}".lowercase(Locale.US)
                    xmlFilesByKey.getOrPut(key) { mutableListOf() }.add(file)
                }
            }
        }

        // Seed queue with all manifest/classpath/keepResources-referenced XMLs and values XMLs
        val queue = ArrayDeque<File>()
        val visited = hashSetOf<String>()
        valuesXmlFiles.forEach { queue.add(it) }

        fun enqueueMatchingKey(rawKey: String) {
            xmlFilesByKey[rawKey.lowercase(Locale.US)]?.forEach { queue.add(it) }
        }

        refs.toList().forEach { enqueueMatchingKey(it) }
        if (keepPatterns.isNotEmpty()) {
            for ((key, files) in xmlFilesByKey) {
                if (keepPatterns.any { matchesKeepPattern(key, it) }) {
                    files.forEach { queue.add(it) }
                }
            }
        }

        while (queue.isNotEmpty()) {
            val xmlFile = queue.removeFirst()
            val canonical = xmlFile.absolutePath
            if (!visited.add(canonical)) continue
            val newlyFound = linkedSetOf<String>()
            collectXmlDomReferences(xmlFile, newlyFound)
            for (found in newlyFound) {
                if (refs.add(found)) {
                    enqueueMatchingKey(found)
                }
            }
        }
    }

    private fun collectXmlDomReferences(xmlFile: File, refs: MutableSet<String>) {
        val doc = try {
            val dbf = GenericUiBuiltinSvgToVectorConverter.createSecureDocumentBuilderFactory(namespaceAware = false)
            dbf.newDocumentBuilder().parse(xmlFile)
        } catch (_: Exception) {
            return
        }
        val root = doc.documentElement ?: return
        visitElementReferences(root, refs)
    }

    private fun visitElementReferences(el: Element, refs: MutableSet<String>) {
        val attrs = el.attributes
        for (i in 0 until attrs.length) {
            val attr = attrs.item(i)
            val value = attr.nodeValue ?: continue
            extractLiteralReferences(value, refs)
        }
        val children = el.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            when (child.nodeType) {
                Node.ELEMENT_NODE -> visitElementReferences(child as Element, refs)
                Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> {
                    val text = child.nodeValue
                    if (!text.isNullOrBlank()) {
                        extractLiteralReferences(text, refs)
                    }
                }
            }
        }
    }

    private fun extractDeadResourceKeys(deadUsageEntries: Set<String>): Set<String> {
        val result = linkedSetOf<String>()
        for (entry in deadUsageEntries) {
            if ('/' in entry && '#' !in entry) {
                result.add(entry)
                continue
            }
            val hashIdx = entry.indexOf('#')
            if (hashIdx <= 0) continue
            val owner = entry.substring(0, hashIdx)
            val member = entry.substring(hashIdx + 1)
            val resType = extractResourceTypeFromHolderClass(owner) ?: continue
            if (member.startsWith("<") || member == "INSTANCE" || member == "\$VALUES") continue
            val norm = normalizeGetterOrFieldName(member)
            if (norm.isNotEmpty()) {
                result.add("$resType/$norm")
            }
        }
        return result
    }

    private fun extractMemberNameFromR8UsageLine(trimmedLine: String): String? {
        val withoutLinePrefix = if (trimmedLine.contains(':') && trimmedLine.substringBefore(':').all { it.isDigit() }) {
            trimmedLine.substringAfter(':').substringAfter(':').trim()
        } else {
            trimmedLine
        }
        val parenIdx = withoutLinePrefix.indexOf('(')
        val header = if (parenIdx >= 0) withoutLinePrefix.substring(0, parenIdx) else withoutLinePrefix
        val withoutAssign = header.substringBefore('=').trim()
        val lastToken = withoutAssign.split(' ', '\t').lastOrNull()?.trim().orEmpty()
        return lastToken.takeIf { it.isNotEmpty() }
    }

    private fun isResourceHolderClassName(binaryClassName: String): Boolean {
        val simple = binaryClassName.substringAfterLast('.')
        return simple == "R" ||
            simple.startsWith("R$") ||
            simple == "RC" ||
            simple.startsWith("RC$") ||
            simple == "Resource" ||
            simple.startsWith("Resource$") ||
            simple.startsWith("GeneratedResourceRegistry")
    }

    private fun extractResourceTypeFromHolderClass(binaryClassName: String): String? {
        val simple = binaryClassName.substringAfterLast('.')
        val rawCategory = when {
            simple.startsWith("R$") -> simple.removePrefix("R$").substringBefore('$')
            simple.startsWith("Resource$") -> simple.removePrefix("Resource$").substringBefore('$')
            simple.startsWith("RC$") -> simple.removePrefix("RC$").substringBefore('$')
            else -> return null
        }.lowercase(Locale.US)
        return when (rawCategory) {
            "drawable", "mipmap", "raw", "font", "xml", "color", "anim",
            "animator", "interpolator", "layout", "menu", "navigation", "transition" -> rawCategory
            "image" -> "drawable"
            else -> null
        }
    }

    private fun normalizeGetterOrFieldName(memberName: String): String {
        if (memberName.startsWith("get") && memberName.length > 3 && memberName[3].isUpperCase()) {
            val rest = memberName.removePrefix("get")
            return rest.replaceFirstChar { it.lowercaseChar() }
        }
        return memberName
    }

    private fun resourceFileStem(fileName: String): String =
        if (fileName.endsWith(".9.png", ignoreCase = true)) {
            fileName.dropLast(6)
        } else {
            fileName.substringBeforeLast('.')
        }

    private fun pruneEmptyDirectories(dir: File, keepRoot: Boolean) {
        if (!dir.isDirectory) return
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                pruneEmptyDirectories(child, keepRoot = false)
            }
        }
        if (!keepRoot && dir.listFiles().isNullOrEmpty()) {
            dir.delete()
        }
    }

    private fun writeReport(
        reportFile: File,
        keptKeys: Set<String>,
        strippedKeys: Set<String>,
        removedFileSizes: Map<String, Long>,
        bytesSaved: Long
    ) {
        reportFile.parentFile?.mkdirs()
        val text = buildString {
            appendLine("=== GenericUI Android Resource Usage Report ===")
            appendLine("BYTES SAVED: $bytesSaved bytes")
            appendLine("KEPT R. ENTRIES (${keptKeys.size}):")
            for (k in keptKeys.sorted()) {
                appendLine("  KEEP $k")
            }
            appendLine("STRIPPED R. ENTRIES (${strippedKeys.size}):")
            for (k in strippedKeys.sorted()) {
                appendLine("  STRIP $k")
            }
            appendLine("REMOVED FILES (${removedFileSizes.size}):")
            for ((path, size) in removedFileSizes.toSortedMap()) {
                appendLine("  REMOVE $path ($size bytes)")
            }
        }
        reportFile.writeText(text, StandardCharsets.UTF_8)
    }
}
