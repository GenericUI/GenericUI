package com.nexustools.genericui.plugin

import com.nexustools.knode.gradle.KNodeKlibManifestInfo
import com.nexustools.knode.gradle.KNodeNativeSharedLibraryCatalog
import com.nexustools.knode.gradle.KNodeSharedLibraryGroupPlan
import java.io.File
import java.io.StringReader
import java.util.Locale
import java.util.Properties
import java.util.zip.ZipFile

/**
 * Maps resolved Kotlin/Native klibs on native desktop targets (`macos_arm64`, `linux_x64`,
 * `linux_arm64`, `mingw_x64`) into shared library groups, genuinely extending
 * [KNodeNativeSharedLibraryCatalog] so `stdlib`, `atomicfu`, `kotlinx-coroutines-core`,
 * `knode:common`, `knode:system`, `knode:apple`, `knode:desktop`, `knode:modules:*`,
 * `knode:extensions:*`, and `knode:jest:*` belong to KNode (`knode`, `knode-windows`/`macos`/`linux`,
 * `knode-mod-*`, `knode-ext-*`, `knode-jest`), while `genericui:common`, `genericui:system`, and
 * `genericui:apple` form `genericui` linking dynamically upstream against `knode` with zero
 * duplicate `stdlib`/`coroutines` ownership.
 */
open class GenericUiNativeSharedLibraryCatalog(
    var defaultBackendVariant: String = "gtk"
) : KNodeNativeSharedLibraryCatalog() {

    data class KlibManifestInfo(
        val file: File,
        val uniqueName: String,
        val depends: List<String>,
        val linkerOpts: List<String>,
        val nativeTargets: List<String>,
        val isInterop: Boolean
    )

    data class SharedLibraryGroupPlan(
        val groupId: String,
        val sharedLibraryFileName: String,
        val klibs: List<KlibManifestInfo>,
        val upstreamGroupIds: List<String>
    )

    data class SharedLibraryPlan(
        val konanTargetName: String,
        val backendVariant: String,
        val allResolvedKlibs: List<KlibManifestInfo>,
        val cachedKlibsOrdered: List<KlibManifestInfo>,
        val uncachedKlibs: List<KlibManifestInfo>,
        val groupsOrdered: List<SharedLibraryGroupPlan>,
        val klibToGroupId: Map<String, String>
    )

    override fun classifyKlibGroup(
        manifest: KNodeKlibManifestInfo,
        konanTarget: String
    ): KNodeSharedLibraryGroupPlan? {
        if (!isNativeDesktopKonanTarget(konanTarget)) return null
        val uniqueName = manifest.uniqueName.trim()
        if (KNodeNativeSharedLibraryCatalog.isPlatformKlibUniqueName(uniqueName)) return null

        // Classify GenericUI and NJS artifacts first so their short artifact names (e.g. "desktop")
        // are never claimed by upstream KNode heuristics.
        if (uniqueName in GENERICUI_CORE_UNIQUE_NAMES ||
            uniqueName.startsWith("com.nexustools.genericui:common-cinterop-") ||
            uniqueName.startsWith("com.nexustools.genericui:system-cinterop-")
        ) {
            return KNodeSharedLibraryGroupPlan(
                stem = CORE_GROUP_ID,
                tierOrder = TIER_GENERICUI_CORE,
                isCoreRuntime = false
            )
        }
        if (uniqueName == "com.nexustools.genericui:apple" ||
            uniqueName.startsWith("com.nexustools.genericui:apple-cinterop-")
        ) {
            return if (konanTarget.startsWith("macos")) {
                KNodeSharedLibraryGroupPlan(
                    stem = CORE_GROUP_ID,
                    tierOrder = TIER_GENERICUI_CORE,
                    isCoreRuntime = false
                )
            } else {
                null
            }
        }
        if (uniqueName == "com.nexustools.genericui:desktop" ||
            uniqueName.startsWith("com.nexustools.genericui:desktop-cinterop-")
        ) {
            return KNodeSharedLibraryGroupPlan(
                stem = backendGroupId(konanTarget, defaultBackendVariant),
                tierOrder = TIER_GENERICUI_DESKTOP,
                isCoreRuntime = false
            )
        }
        if (uniqueName == "com.nexustools.genericui:curses" ||
            uniqueName.startsWith("com.nexustools.genericui:curses-cinterop-")
        ) {
            return KNodeSharedLibraryGroupPlan(
                stem = "genericui-curses",
                tierOrder = TIER_GENERICUI_DESKTOP,
                isCoreRuntime = false
            )
        }
        if (uniqueName.startsWith("com.nexustools.jitdynamo:")) {
            return KNodeSharedLibraryGroupPlan(
                stem = JITDYNAMO_GROUP_ID,
                tierOrder = TIER_JITDYNAMO
            )
        }
        if (uniqueName.startsWith("com.nexustools.njs:")) {
            return KNodeSharedLibraryGroupPlan(
                stem = NJS_GROUP_ID,
                tierOrder = TIER_NJS
            )
        }
        if (uniqueName == "com.nexustools.genericui.nodejs:bridge-core" ||
            uniqueName.startsWith("com.nexustools.genericui.nodejs:bridge-core-cinterop-")
        ) {
            return KNodeSharedLibraryGroupPlan(
                stem = NODEBRIDGE_CORE_GROUP_ID,
                tierOrder = TIER_GENERICUI_NODEBRIDGE_CORE,
                isCoreRuntime = false
            )
        }
        if (uniqueName == "com.nexustools.genericui:tests" ||
            uniqueName.startsWith("com.nexustools.genericui:tests-cinterop-")
        ) {
            return KNodeSharedLibraryGroupPlan(
                stem = TESTS_GROUP_ID,
                tierOrder = TIER_GENERICUI_TESTS,
                isTestingFramework = true
            )
        }
        if (uniqueName == "com.nexustools.genericui.extensions.ui:dsl" ||
            uniqueName.startsWith("com.nexustools.genericui.extensions.ui:dsl-cinterop-")
        ) {
            return KNodeSharedLibraryGroupPlan(
                stem = "genericui-ext-dsl",
                tierOrder = TIER_GENERICUI_EXT_DSL,
                isExtension = true
            )
        }
        if (uniqueName.startsWith("com.nexustools.genericui.extensions.")) {
            val colonIdx = uniqueName.indexOf(':')
            if (colonIdx > 0 && colonIdx < uniqueName.length - 1) {
                val groupPart = uniqueName.substring(0, colonIdx)
                val artifactPart = uniqueName.substring(colonIdx + 1).substringBefore("-cinterop-")
                val sub = groupPart.removePrefix("com.nexustools.genericui.extensions.")
                val stem = when {
                    artifactPart == "dsl" && sub.contains('.') -> {
                        val extLeaf = sub.substringAfterLast('.').lowercase(Locale.ROOT)
                        "genericui-ext-$extLeaf-dsl"
                    }
                    artifactPart == "alien" && sub.contains('.') -> {
                        val extLeaf = sub.substringAfterLast('.').lowercase(Locale.ROOT)
                        "genericui-ext-$extLeaf-alien"
                    }
                    artifactPart == "remote" && sub.contains('.') -> {
                        val extLeaf = sub.substringAfterLast('.').lowercase(Locale.ROOT)
                        "genericui-ext-$extLeaf-remote"
                    }
                    artifactPart == "webview" && sub.contains('.') -> {
                        val extLeaf = sub.substringAfterLast('.').lowercase(Locale.ROOT)
                        "genericui-ext-$extLeaf-webview"
                    }
                    artifactPart == "websockets" && sub.contains('.') -> {
                        val extLeaf = sub.substringAfterLast('.').lowercase(Locale.ROOT)
                        "genericui-ext-$extLeaf-websockets"
                    }
                    artifactPart == "overlay" && sub.contains('.') -> {
                        val extLeaf = sub.substringAfterLast('.').lowercase(Locale.ROOT)
                        "genericui-ext-$extLeaf-overlay"
                    }
                    sub == "ui.webview" -> {
                        "genericui-ext-webview-${artifactPart.lowercase(Locale.ROOT)}"
                    }
                    else -> "genericui-ext-${artifactPart.lowercase(Locale.ROOT)}"
                }
                val tier = if (isSubExtensionGroupId(stem)) {
                    TIER_GENERICUI_EXT_SUB
                } else {
                    TIER_GENERICUI_EXT
                }
                return KNodeSharedLibraryGroupPlan(
                    stem = stem,
                    tierOrder = tier,
                    isExtension = true
                )
            }
        }
        // Let KNode own stdlib, atomicfu, kotlinx-coroutines-core, knode:*, modules, extensions, and jest.
        return super.classifyKlibGroup(manifest, konanTarget)
    }

    fun backendGroupId(konanTargetName: String, backendVariant: String): String {
        if (backendVariant.equals("curses", ignoreCase = true)) {
            return "genericui-curses"
        }
        return when {
            konanTargetName.startsWith("macos") -> "genericui-macos"
            konanTargetName.startsWith("mingw") -> "genericui-windows"
            konanTargetName.startsWith("linux") -> {
                when {
                    backendVariant.equals("kde", ignoreCase = true) -> "genericui-kde"
                    backendVariant.equals("linux", ignoreCase = true) -> "genericui-linux"
                    else -> "genericui-gtk"
                }
            }
            else -> throw IllegalArgumentException("Unsupported native desktop target '$konanTargetName'")
        }
    }

    /**
     * Returns the emitted shared library file name for [groupId] on [konanTargetName].
     */
    fun sharedLibraryFileName(groupId: String, konanTargetName: String): String =
        formatSharedLibraryFileName(groupId, konanTargetName)

    /**
     * Classifies a single non-platform klib into its logical shared library group ID, or `null`
     * if it belongs to consumer/third-party code that stays compiled directly into the consumer binary.
     */
    fun classifyKlibGroup(
        uniqueName: String,
        konanTargetName: String,
        backendVariant: String
    ): String? {
        if (!isNativeDesktopKonanTarget(konanTargetName)) return null
        if (KNodeNativeSharedLibraryCatalog.isPlatformKlibUniqueName(uniqueName)) return null
        val savedVariant = defaultBackendVariant
        return try {
            defaultBackendVariant = backendVariant
            val syntheticManifest = KNodeKlibManifestInfo(
                klibFile = File(uniqueName),
                uniqueName = uniqueName,
                libraryShortName = uniqueName.substringAfterLast(':')
            )
            classifyKlibGroup(syntheticManifest, konanTargetName)?.stem
        } finally {
            defaultBackendVariant = savedVariant
        }
    }

    /**
     * Reads `default/manifest` from either an unpacked klib directory or a `.klib` archive.
     */
    fun readManifest(klibFile: File, konanTargetName: String): KlibManifestInfo? {
        if (!klibFile.exists()) return null
        val manifestText = if (klibFile.isDirectory) {
            val manifestFile = File(klibFile, "default/manifest")
            if (!manifestFile.isFile) return null
            manifestFile.readText(Charsets.UTF_8)
        } else if (klibFile.isFile && klibFile.extension.equals("klib", ignoreCase = true)) {
            try {
                ZipFile(klibFile).use { zip ->
                    val entry = zip.getEntry("default/manifest") ?: return@use null
                    zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).readText()
                }
            } catch (_: Throwable) {
                null
            } ?: return null
        } else {
            return null
        }

        val props = Properties()
        props.load(StringReader(manifestText))
        val uniqueName = props.getProperty("unique_name")?.trim().orEmpty()
        if (uniqueName.isEmpty()) return null

        val depends = splitWhitespaceTokens(props.getProperty("depends"))
        val linkerOpts = buildList {
            addAll(splitShellTokens(props.getProperty("linkerOpts")))
            addAll(splitShellTokens(props.getProperty("linkerOpts.$konanTargetName")))
        }
        val nativeTargets = splitWhitespaceTokens(props.getProperty("native_targets"))
        val isInterop = props.getProperty("interop")?.trim()?.equals("true", ignoreCase = true) == true
        return KlibManifestInfo(
            file = klibFile,
            uniqueName = uniqueName,
            depends = depends,
            linkerOpts = linkerOpts,
            nativeTargets = nativeTargets,
            isInterop = isInterop
        )
    }

    /**
     * Computes a topologically ordered plan of KNode + GenericUI shared library groups and their
     * constituent klibs, ensuring KNode owns `stdlib`/`atomicfu`/`kotlinx-coroutines-core` and
     * shared Kotlin/Native `platform.*` klibs while `genericui` links dynamically upstream against `knode`.
     */
    fun planSharedLibraries(
        libraryFiles: Collection<File>,
        konanTargetName: String,
        backendVariant: String,
        platformKlibsRootDir: File? = null
    ): SharedLibraryPlan {
        val byUniqueName = linkedMapOf<String, KlibManifestInfo>()
        for (file in libraryFiles) {
            val info = readManifest(file, konanTargetName) ?: continue
            if (isPlatformKlibUniqueName(info.uniqueName)) continue
            if (!byUniqueName.containsKey(info.uniqueName)) {
                byUniqueName[info.uniqueName] = info.copy(file = info.file.absoluteFile.normalize())
            }
        }

        val groupByUniqueName = mutableMapOf<String, String?>()
        for ((uniqueName, _) in byUniqueName) {
            groupByUniqueName[uniqueName] = classifyKlibGroup(
                uniqueName = uniqueName,
                konanTargetName = konanTargetName,
                backendVariant = backendVariant
            )
        }

        // Enforce topological closedness: no cached klib may depend on an uncached non-platform klib.
        var changed = true
        while (changed) {
            changed = false
            for ((uniqueName, info) in byUniqueName) {
                if (groupByUniqueName[uniqueName] == null) continue
                val hasUncachedDep = info.depends.any { dep ->
                    !isPlatformKlibUniqueName(dep) &&
                        byUniqueName.containsKey(dep) &&
                        groupByUniqueName[dep] == null
                }
                if (hasUncachedDep) {
                    groupByUniqueName[uniqueName] = null
                    changed = true
                }
            }
        }

        // Discover transitively reachable platform klibs from cached non-platform klibs and assign
        // each to its dominating group without introducing cross-group cycles.
        if (platformKlibsRootDir != null && platformKlibsRootDir.isDirectory) {
            val cachedNonPlatformGroups = groupByUniqueName.values.filterNotNull().toSet()
            val nonPlatDirectUpstream = mutableMapOf<String, MutableSet<String>>()
            for (gid in cachedNonPlatformGroups) {
                nonPlatDirectUpstream[gid] = linkedSetOf()
            }
            for ((uniqueName, info) in byUniqueName) {
                val gid = groupByUniqueName[uniqueName] ?: continue
                for (dep in info.depends) {
                    val depGid = groupByUniqueName[dep]
                    if (depGid != null && depGid != gid) {
                        nonPlatDirectUpstream.getValue(gid).add(depGid)
                    }
                }
            }
            val nonPlatformUpstreamByGroup = mutableMapOf<String, Set<String>>()
            for (gid in cachedNonPlatformGroups) {
                val reachableUp = linkedSetOf<String>()
                val queue = ArrayDeque<String>()
                for (direct in nonPlatDirectUpstream[gid].orEmpty()) {
                    if (reachableUp.add(direct)) queue.addLast(direct)
                }
                while (queue.isNotEmpty()) {
                    val cur = queue.removeFirst()
                    for (up in nonPlatDirectUpstream[cur].orEmpty()) {
                        if (reachableUp.add(up)) queue.addLast(up)
                    }
                }
                nonPlatformUpstreamByGroup[gid] = reachableUp
            }

            val platformConsumers = linkedMapOf<String, MutableSet<String>>()
            val cachedNonPlatformEntries = byUniqueName.entries
                .filter { groupByUniqueName[it.key] != null }
                .toList()
            for ((uniqueName, info) in cachedNonPlatformEntries) {
                val gid = groupByUniqueName.getValue(uniqueName)!!
                val visitedPlat = hashSetOf<String>()
                val queue = ArrayDeque<String>()
                for (dep in info.depends) {
                    if (isPlatformKlibUniqueName(dep) && visitedPlat.add(dep)) {
                        queue.addLast(dep)
                    }
                }
                while (queue.isNotEmpty()) {
                    val platName = queue.removeFirst()
                    val platInfo = byUniqueName[platName] ?: run {
                        val platDir = File(platformKlibsRootDir, platName)
                        readManifest(platDir, konanTargetName)?.let { loaded ->
                            loaded.copy(file = loaded.file.absoluteFile.normalize()).also {
                                byUniqueName[platName] = it
                            }
                        }
                    } ?: continue
                    platformConsumers.getOrPut(platName) { linkedSetOf() }.add(gid)
                    for (subDep in platInfo.depends) {
                        if (isPlatformKlibUniqueName(subDep) && visitedPlat.add(subDep)) {
                            queue.addLast(subDep)
                        }
                    }
                }
            }

            val backendGrp = if (isNativeDesktopKonanTarget(konanTargetName)) {
                backendGroupId(konanTargetName, backendVariant)
            } else {
                ""
            }
            val knodeBackendGrp = if (isNativeDesktopKonanTarget(konanTargetName)) {
                KNodeNativeSharedLibraryCatalog.desktopStemForKonanTarget(konanTargetName)
            } else {
                ""
            }
            val defaultSharedPlatformOwner = when {
                KNodeNativeSharedLibraryCatalog.KLIB_STEM in cachedNonPlatformGroups ->
                    KNodeNativeSharedLibraryCatalog.KLIB_STEM
                KNodeNativeSharedLibraryCatalog.CORE_STEM in cachedNonPlatformGroups ->
                    KNodeNativeSharedLibraryCatalog.CORE_STEM
                else -> CORE_GROUP_ID
            }
            for ((platName, consumers) in platformConsumers) {
                groupByUniqueName[platName] = when {
                    consumers.size == 1 -> consumers.first()
                    knodeBackendGrp.isNotEmpty() &&
                        knodeBackendGrp in cachedNonPlatformGroups &&
                        consumers.all { it == knodeBackendGrp || knodeBackendGrp in nonPlatformUpstreamByGroup[it].orEmpty() } ->
                        knodeBackendGrp
                    backendGrp.isNotEmpty() &&
                        backendGrp in cachedNonPlatformGroups &&
                        consumers.all { it == backendGrp || backendGrp in nonPlatformUpstreamByGroup[it].orEmpty() } ->
                        backendGrp
                    else -> defaultSharedPlatformOwner
                }
            }
        }

        // Kahn's topological sort on cached klibs with deterministic tie-breaking.
        val cachedMap = byUniqueName.filterKeys { groupByUniqueName[it] != null }
        val inDegree = mutableMapOf<String, Int>()
        val dependents = mutableMapOf<String, MutableList<String>>()
        for (name in cachedMap.keys) {
            inDegree[name] = 0
            dependents[name] = mutableListOf()
        }
        for ((name, info) in cachedMap) {
            for (dep in info.depends) {
                if (dep != name && cachedMap.containsKey(dep)) {
                    dependents[dep]!!.add(name)
                    inDegree[name] = (inDegree[name] ?: 0) + 1
                }
            }
        }

        val ready = cachedMap.keys
            .filter { (inDegree[it] ?: 0) == 0 }
            .sortedWith(klibOrderComparator(groupByUniqueName))
            .toMutableList()

        val cachedOrdered = mutableListOf<KlibManifestInfo>()
        while (ready.isNotEmpty()) {
            val next = ready.removeAt(0)
            cachedOrdered.add(cachedMap.getValue(next))
            for (child in dependents[next].orEmpty()) {
                val updated = (inDegree[child] ?: 1) - 1
                inDegree[child] = updated
                if (updated == 0) {
                    ready.add(child)
                    ready.sortWith(klibOrderComparator(groupByUniqueName))
                }
            }
        }
        check(cachedOrdered.size == cachedMap.size) {
            "Cyclic klib dependency detected among cached GenericUI/KNode libraries: ${cachedMap.keys - cachedOrdered.map { it.uniqueName }.toSet()}"
        }

        val uncached = byUniqueName.values.filter { groupByUniqueName[it.uniqueName] == null }

        // Group topological ordering based on klib edges across groups.
        val groupKlibs = linkedMapOf<String, MutableList<KlibManifestInfo>>()
        for (info in cachedOrdered) {
            val gid = groupByUniqueName.getValue(info.uniqueName)!!
            groupKlibs.getOrPut(gid) { mutableListOf() }.add(info)
        }

        val groupDirectUpstream = linkedMapOf<String, MutableSet<String>>()
        val groupDependents = linkedMapOf<String, MutableSet<String>>()
        val groupInDegree = linkedMapOf<String, Int>()
        for (gid in groupKlibs.keys) {
            groupDirectUpstream[gid] = linkedSetOf()
            groupDependents[gid] = linkedSetOf()
            groupInDegree[gid] = 0
        }
        for ((gid, members) in groupKlibs) {
            for (member in members) {
                for (dep in member.depends) {
                    val depGroup = groupByUniqueName[dep]
                    if (depGroup != null && depGroup != gid && groupKlibs.containsKey(depGroup)) {
                        if (groupDirectUpstream[gid]!!.add(depGroup)) {
                            groupDependents[depGroup]!!.add(gid)
                            groupInDegree[gid] = (groupInDegree[gid] ?: 0) + 1
                        }
                    }
                }
            }
        }
        val klibStem = KNodeNativeSharedLibraryCatalog.KLIB_STEM
        if (klibStem in groupKlibs) {
            for (gid in groupKlibs.keys) {
                if (gid != klibStem && groupDirectUpstream[gid]!!.add(klibStem)) {
                    groupDependents[klibStem]!!.add(gid)
                    groupInDegree[gid] = (groupInDegree[gid] ?: 0) + 1
                }
            }
        }
        val knodeCore = KNodeNativeSharedLibraryCatalog.CORE_STEM
        if (knodeCore in groupKlibs) {
            for (gid in groupKlibs.keys) {
                if (gid != klibStem && gid != knodeCore && groupDirectUpstream[gid]!!.add(knodeCore)) {
                    groupDependents[knodeCore]!!.add(gid)
                    groupInDegree[gid] = (groupInDegree[gid] ?: 0) + 1
                }
            }
        }

        val readyGroups = groupKlibs.keys
            .filter { (groupInDegree[it] ?: 0) == 0 }
            .sortedWith(groupIdComparator())
            .toMutableList()

        val groupIdsOrdered = mutableListOf<String>()
        while (readyGroups.isNotEmpty()) {
            val g = readyGroups.removeAt(0)
            groupIdsOrdered.add(g)
            for (child in groupDependents[g].orEmpty()) {
                val updated = (groupInDegree[child] ?: 1) - 1
                groupInDegree[child] = updated
                if (updated == 0) {
                    readyGroups.add(child)
                    readyGroups.sortWith(groupIdComparator())
                }
            }
        }
        check(groupIdsOrdered.size == groupKlibs.size) {
            "Cyclic dependency detected among shared library groups: ${groupKlibs.keys - groupIdsOrdered.toSet()}"
        }

        val groupTransitiveUpstream = mutableMapOf<String, Set<String>>()
        for (gid in groupIdsOrdered) {
            val transitive = linkedSetOf<String>()
            for (direct in groupDirectUpstream[gid].orEmpty()) {
                transitive.addAll(groupTransitiveUpstream[direct].orEmpty())
                transitive.add(direct)
            }
            groupTransitiveUpstream[gid] = transitive
        }

        val groupIndex = groupIdsOrdered.withIndex().associate { it.value to it.index }
        val groupsOrdered = groupIdsOrdered.map { gid ->
            val orderedUpstream = groupTransitiveUpstream[gid].orEmpty()
                .sortedBy { groupIndex[it] ?: Int.MAX_VALUE }
            SharedLibraryGroupPlan(
                groupId = gid,
                sharedLibraryFileName = sharedLibraryFileName(gid, konanTargetName),
                klibs = groupKlibs.getValue(gid),
                upstreamGroupIds = orderedUpstream
            )
        }

        val resolvedGroupMap = buildMap {
            for ((k, v) in groupByUniqueName) {
                if (v != null) put(k, v)
            }
        }
        return SharedLibraryPlan(
            konanTargetName = konanTargetName,
            backendVariant = backendVariant,
            allResolvedKlibs = byUniqueName.values.toList(),
            cachedKlibsOrdered = cachedOrdered,
            uncachedKlibs = uncached,
            groupsOrdered = groupsOrdered,
            klibToGroupId = resolvedGroupMap
        )
    }

    private fun groupRank(groupId: String): Int {
        return when {
            groupId == KNodeNativeSharedLibraryCatalog.KLIB_STEM -> 0
            groupId == KNodeNativeSharedLibraryCatalog.CORE_STEM -> 1
            groupId == "knode-macos" ||
                groupId == "knode-windows" ||
                groupId == "knode-linux" -> 2
            groupId == CORE_GROUP_ID -> 3
            groupId.startsWith("genericui-macos") ||
                groupId.startsWith("genericui-windows") ||
                groupId.startsWith("genericui-gtk") ||
                groupId.startsWith("genericui-kde") ||
                groupId.startsWith("genericui-linux") ||
                groupId.startsWith("genericui-curses") -> 4
            groupId.startsWith("knode-mod-") -> 5
            groupId.startsWith("knode-ext-") -> 6
            groupId == JITDYNAMO_GROUP_ID -> 7
            groupId == NJS_GROUP_ID -> 8
            groupId == "genericui-ext-dsl" -> 9
            groupId.startsWith("genericui-ext-") && !isSubExtensionGroupId(groupId) -> 10
            groupId.startsWith("genericui-ext-") && isSubExtensionGroupId(groupId) -> 11
            groupId == NODEBRIDGE_CORE_GROUP_ID -> 12
            groupId == KNodeNativeSharedLibraryCatalog.JEST_STEM -> 13
            groupId == TESTS_GROUP_ID -> 14
            else -> 15
        }
    }

    private fun groupIdComparator(): Comparator<String> = Comparator { a, b ->
        val ra = groupRank(a)
        val rb = groupRank(b)
        if (ra != rb) ra.compareTo(rb) else a.compareTo(b)
    }

    private fun klibRank(uniqueName: String, groupId: String?): Int {
        return when {
            uniqueName == "stdlib" -> 0
            isPlatformKlibUniqueName(uniqueName) -> 1
            uniqueName.startsWith("org.jetbrains.kotlinx:atomicfu-cinterop-") -> 2
            uniqueName.startsWith("org.jetbrains.kotlinx:atomicfu") -> 3
            uniqueName.startsWith("org.jetbrains.kotlinx:kotlinx-coroutines-core") -> 4
            uniqueName == "com.nexustools.knode:common" || uniqueName == "knode:common" -> 5
            uniqueName == "com.nexustools.knode:system" || uniqueName == "knode:system" -> 6
            uniqueName == "com.nexustools.knode:apple" || uniqueName == "knode:apple" -> 7
            uniqueName == "com.nexustools.genericui:common" -> 8
            uniqueName == "com.nexustools.genericui:system" -> 9
            uniqueName == "com.nexustools.genericui:apple" -> 10
            groupId != null -> 15 + groupRank(groupId)
            else -> 100
        }
    }

    private fun klibOrderComparator(groupByUniqueName: Map<String, String?>): Comparator<String> =
        Comparator { a, b ->
            val ra = klibRank(a, groupByUniqueName[a])
            val rb = klibRank(b, groupByUniqueName[b])
            if (ra != rb) ra.compareTo(rb) else a.compareTo(b)
        }

    companion object : GenericUiNativeSharedLibraryCatalog() {
        const val CORE_GROUP_ID: String = "genericui"
        const val JITDYNAMO_GROUP_ID: String = "jitdynamo"
        const val NJS_GROUP_ID: String = "njs"
        const val NODEBRIDGE_CORE_GROUP_ID: String = "genericui-nodebridge-core"
        const val TESTS_GROUP_ID: String = "genericui-tests"

        private const val TIER_GENERICUI_CORE = 15
        private const val TIER_GENERICUI_DESKTOP = 25
        private const val TIER_JITDYNAMO = 30
        private const val TIER_NJS = 35
        private const val TIER_GENERICUI_EXT_DSL = 43
        private const val TIER_GENERICUI_EXT = 45
        private const val TIER_GENERICUI_EXT_SUB = 47
        private const val TIER_GENERICUI_NODEBRIDGE_CORE = 48
        private const val TIER_GENERICUI_TESTS = 55

        private fun isSubExtensionGroupId(groupId: String): Boolean =
            groupId.endsWith("-dsl") ||
                groupId.endsWith("-alien") ||
                groupId.endsWith("-remote") ||
                groupId.endsWith("-webview") ||
                groupId.endsWith("-websockets") ||
                groupId.endsWith("-overlay") ||
                groupId.startsWith("genericui-ext-webview-")

        private val GENERICUI_CORE_UNIQUE_NAMES: Set<String> = setOf(
            "com.nexustools.genericui:common",
            "com.nexustools.genericui:system"
        )

        fun isNativeDesktopKonanTarget(konanTargetName: String): Boolean =
            KNodeNativeSharedLibraryCatalog.isNativeDesktopKonanTarget(konanTargetName)

        fun isWindowsKonanTarget(konanTargetName: String): Boolean =
            KNodeNativeSharedLibraryCatalog.isWindowsKonanTarget(konanTargetName)

        fun isMacOsKonanTarget(konanTargetName: String): Boolean =
            KNodeNativeSharedLibraryCatalog.isMacOsKonanTarget(konanTargetName)

        fun isLinuxKonanTarget(konanTargetName: String): Boolean =
            KNodeNativeSharedLibraryCatalog.isLinuxKonanTarget(konanTargetName)

        fun isPlatformKlibUniqueName(uniqueName: String): Boolean =
            KNodeNativeSharedLibraryCatalog.isPlatformKlibUniqueName(uniqueName)

        fun cacheStem(uniqueName: String): String =
            KNodeNativeSharedLibraryCatalog.cacheStem(uniqueName)

        fun cacheArtifactFileName(uniqueName: String, konanTargetName: String): String =
            KNodeNativeSharedLibraryCatalog.cacheArtifactFileName(uniqueName, konanTargetName)

        internal fun splitWhitespaceTokens(raw: String?): List<String> =
            raw?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.split(Regex("\\s+"))
                ?.filter { it.isNotEmpty() }
                ?: emptyList()

        internal fun splitShellTokens(raw: String?): List<String> {
            val text = raw?.trim().orEmpty()
            if (text.isEmpty()) return emptyList()
            val tokens = ArrayList<String>()
            val current = StringBuilder()
            var quote: Char? = null
            var escaped = false
            var hasToken = false
            for (ch in text) {
                if (escaped) {
                    current.append(ch)
                    escaped = false
                    hasToken = true
                    continue
                }
                if (ch == '\\' && quote != '\'') {
                    escaped = true
                    hasToken = true
                    continue
                }
                if (quote != null) {
                    if (ch == quote) {
                        quote = null
                    } else {
                        current.append(ch)
                    }
                    hasToken = true
                    continue
                }
                when {
                    ch == '\'' || ch == '"' -> {
                        quote = ch
                        hasToken = true
                    }
                    ch.isWhitespace() -> {
                        if (hasToken) {
                            tokens.add(current.toString())
                            current.setLength(0)
                            hasToken = false
                        }
                    }
                    else -> {
                        current.append(ch)
                        hasToken = true
                    }
                }
            }
            if (escaped) {
                current.append('\\')
            }
            if (hasToken) {
                tokens.add(current.toString())
            }
            return tokens
        }
    }
}
