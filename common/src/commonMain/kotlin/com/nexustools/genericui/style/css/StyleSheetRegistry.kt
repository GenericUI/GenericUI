package com.nexustools.genericui.style.css

import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.threading.PlatformReentrantLock
import com.nexustools.genericui.threading.withLock
import kotlin.concurrent.Volatile

/**
 * Global registry of precompiled stylesheets ([PrecompiledStyleSheet]) indexed by scoped canonical
 * URI/path (`res://gui/...`, `res://gui/ext/<cat>/<ext>/...`, `res://app/...`, `gui/...`, `app/...`),
 * optional [ResourceID] (`R.style.*`), and non-conflicting fallback short name.
 */
object StyleSheetRegistry {
    private val registryLock: PlatformReentrantLock = PlatformReentrantLock()
    private val byName = linkedMapOf<String, PrecompiledStyleSheet>()
    private val byPath = linkedMapOf<String, PrecompiledStyleSheet>()
    private val byCanonicalUri = linkedMapOf<String, PrecompiledStyleSheet>()
    private val byResourceId = linkedMapOf<Int, PrecompiledStyleSheet>()

    @Volatile
    var onStyleSheetRegistered: ((PrecompiledStyleSheet) -> Unit)? = null

    fun register(
        name: String,
        path: String,
        sheet: PrecompiledStyleSheet
    ) {
        register(name, path, null, sheet)
    }

    fun register(
        name: String,
        path: String,
        resourceId: ResourceID?,
        sheet: PrecompiledStyleSheet
    ) {
        registryLock.withLock {
            val normalizedName = name.trim()
            val isAppOrUnscoped = resourceId == null || resourceId.moduleByte == ResourceType.DEFAULT_APP_MODULE_BYTE
            if (normalizedName.isNotEmpty()) {
                if (isAppOrUnscoped || normalizedName !in byName) {
                    byName[normalizedName] = sheet
                }
                val lower = normalizedName.lowercase()
                if (isAppOrUnscoped || lower !in byName) {
                    byName[lower] = sheet
                }
            }
            for (candidate in normalizePathVariants(path, sheet.cssResourcePath, normalizedName)) {
                if (isAppOrUnscoped || candidate.startsWith("gui/") || candidate.startsWith("/gui/") || candidate.startsWith("app/") || candidate.startsWith("/app/") || candidate !in byPath) {
                    byPath[candidate] = sheet
                }
            }
            if (resourceId != null) {
                byResourceId[resourceId.id] = sheet
                byCanonicalUri[resourceId.canonicalStem.lowercase()] = sheet
                byCanonicalUri[resourceId.canonicalRelativePath.lowercase()] = sheet
                byCanonicalUri[resourceId.flatName.lowercase()] = sheet
            }
        }
        onStyleSheetRegistered?.invoke(sheet)
    }

    fun register(sheet: PrecompiledStyleSheet) {
        register(sheet.name, sheet.sourcePath, null, sheet)
    }

    fun register(sheet: PrecompiledStyleSheet, resourceId: ResourceID?) {
        register(sheet.name, sheet.sourcePath, resourceId, sheet)
    }

    fun get(nameOrPath: String): PrecompiledStyleSheet? = registryLock.withLock {
        resolveByPathLocked(nameOrPath) ?: byName[nameOrPath.trim()] ?: byName[nameOrPath.trim().lowercase()]
    }

    fun resolveByPath(path: String): PrecompiledStyleSheet? = registryLock.withLock {
        resolveByPathLocked(path)
    }

    private fun resolveByPathLocked(path: String): PrecompiledStyleSheet? {
        val clean = normalizePath(path)
        byCanonicalUri[clean]?.let { return it }
        if (clean.startsWith("res://")) {
            val trimmed = clean.removePrefix("res://").removePrefix("/")
            byCanonicalUri[trimmed]?.let { return it }
            byPath[trimmed]?.let { return it }
        }
        byPath[clean]?.let { return it }
        byName[clean]?.let { return it }
        val baseName = clean.substringAfterLast('/').substringBeforeLast('.')
        if (baseName.isNotEmpty() && !clean.startsWith("gui/ext/") && !clean.startsWith("res://gui/ext/")) {
            byName[baseName]?.let { return it }
            byName[baseName.lowercase()]?.let { return it }
        }
        return null
    }

    fun resolveByResourceId(resourceId: ResourceID): PrecompiledStyleSheet? {
        registryLock.withLock {
            if (resourceId.relativePath.isNotBlank()) {
                byCanonicalUri[resourceId.canonicalRelativePath.lowercase()]?.let { return it }
                byCanonicalUri[resourceId.canonicalStem.lowercase()]?.let { return it }
            }
            byResourceId[resourceId.id]?.let { return it }
            byCanonicalUri[resourceId.canonicalRelativePath.lowercase()]?.let { return it }
            byCanonicalUri[resourceId.canonicalStem.lowercase()]?.let { return it }
        }
        val registered = Resources.activeTable.findResourceId(resourceId.id)
            ?: Resources.activeTable.findResourceId(resourceId.canonicalRelativePath)
            ?: Resources.activeTable.findResourceId(resourceId.canonicalStem)
            ?: resourceId
        return registryLock.withLock {
            if (registered !== resourceId) {
                byResourceId[registered.id]?.let { return@withLock it }
            }
            if (registered.relativePath.isNotBlank()) {
                resolveByPathLocked(registered.relativePath)?.let { return@withLock it }
            }
            if (registered.name.isNotBlank() && registered.moduleByte == ResourceType.DEFAULT_APP_MODULE_BYTE) {
                resolveByPathLocked(registered.name)?.let { return@withLock it }
            }
            null
        }
    }

    fun all(): List<PrecompiledStyleSheet> = registryLock.withLock {
        (byResourceId.values + byPath.values + byName.values).distinct()
    }

    fun clear() {
        registryLock.withLock {
            byName.clear()
            byPath.clear()
            byCanonicalUri.clear()
            byResourceId.clear()
        }
        Resources.ensureBuiltInResourcesRegistered()
    }

    fun normalizePath(raw: String): String =
        raw.trim().replace('\\', '/').removePrefix("/").lowercase()

    private fun normalizePathVariants(vararg paths: String): Set<String> {
        val result = linkedSetOf<String>()
        for (raw in paths) {
            val clean = normalizePath(raw)
            if (clean.isEmpty()) continue
            result.add(clean)
            result.add("/$clean")
            val withoutExt = clean.substringBeforeLast('.')
            if (withoutExt.isNotEmpty()) {
                result.add(withoutExt)
                result.add("$withoutExt.css")
                result.add("$withoutExt.scss")
                result.add("$withoutExt.sass")
                result.add("styles/${withoutExt.substringAfterLast('/')}.css")
                result.add("styles/${withoutExt.substringAfterLast('/')}.scss")
                result.add("styles/${withoutExt.substringAfterLast('/')}.sass")
            }
        }
        return result
    }
}
