@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.curses.core

import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolverNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.system.SystemKNodeBootstrap
import com.nexustools.knode.KNode
import com.nexustools.knode.exception.KNodeException
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.modules.stream.KNodeStream
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CFunction
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.cstr
import kotlinx.cinterop.invoke
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlinx.cinterop.toKString
import kotlinx.cinterop.value
import platform.posix.F_OK
import platform.posix.RTLD_LAZY
import platform.posix.R_OK
import platform.posix.S_IFDIR
import platform.posix.S_IFMT
import platform.posix.access
import platform.posix.dlclose
import platform.posix.dlopen
import platform.posix.dlsym
import platform.posix.getenv
import platform.posix.readlink
import platform.posix.stat

private typealias CursesLinuxResLookupFn = CFunction<(CPointer<ByteVar>?, CPointer<IntVar>?) -> CPointer<ByteVar>?>

internal actual fun createCursesHostResourceResolver(): ResourceResolverNativeImpl =
    LinuxCursesResourceResolverImpl()

private class LinuxCursesResourceResolverImpl : ResourceResolverNativeImpl {
    private val lookupCache = HashMap<String, CPointer<CursesLinuxResLookupFn>?>()
    private val openedHandles = mutableListOf<COpaquePointer>()
    private var disposedState = false

    override val isDisposed: Boolean
        get() = disposedState

    override fun resolveUrl(resId: ResourceID): String {
        if (isDisposed) return ""
        val key = resId.nativeResourceKey.trim()
        val groupLabel = resId.nativeLibraryGroupId.trim().ifEmpty { "app" }
        if (key.isNotEmpty() && hasEmbeddedSymbolEntry(resId, key)) {
            return "$groupLabel:$key"
        }
        findDiskPath(resId)?.let { return "file://$it" }
        return Resources.activeTable.getUrl(resId)
    }

    override fun resolveBytes(resId: ResourceID): ByteArray? {
        if (isDisposed) return null
        val key = resId.nativeResourceKey.trim()
        if (key.isNotEmpty()) {
            loadEmbeddedBytes(resId, key)?.let { return it }
        }
        findDiskPath(resId)?.let { path ->
            readDiskResourceBytes(path)?.let { return it }
        }
        return Resources.activeTable.getStringOrNull(resId)?.encodeToByteArray()
    }

    override fun resolveString(resId: ResourceID): String? {
        if (isDisposed) return null
        Resources.activeTable.getStringOrNull(resId)?.let { return it }
        val key = resId.nativeResourceKey.trim()
        if (key.isNotEmpty()) {
            loadEmbeddedBytes(resId, key)?.let { return it.decodeToString() }
        }
        findDiskPath(resId)?.let { path ->
            readDiskResourceBytes(path)?.let { return it.decodeToString() }
        }
        return null
    }

    private fun readDiskResourceBytes(path: String): ByteArray? {
        SystemKNodeBootstrap.ensureDefaultModulesRegistered()
        return try {
            if (KNode.fs.existsSync(path)) {
                KNode.fs.readFileSync(path).toByteArray()
            } else {
                null
            }
        } catch (_: KNodeException) {
            // Fall through to registered resource table fallback if disk resource cannot be read.
            null
        }
    }

    override fun resolveColor(resId: ResourceID): RgbaColor? =
        if (isDisposed) null else Resources.activeTable.getColorOrNull(resId)

    override fun resolveDimenPx(resId: ResourceID): Float? =
        if (isDisposed) null else Resources.activeTable.getDimenOrNull(resId)

    override suspend fun openResourceStream(resId: ResourceID): KNodeReadable? = openReadable(resId)

    override suspend fun openReadable(resId: ResourceID): KNodeReadable? {
        if (isDisposed) return null
        val key = resId.nativeResourceKey.trim()
        if (key.isNotEmpty()) {
            loadEmbeddedBytes(resId, key)?.let { return KNodeStream.readableFromBytes(it) }
        }
        findDiskPath(resId)?.let { path ->
            SystemKNodeBootstrap.ensureDefaultModulesRegistered()
            return KNode.fs.createReadStream(path)
        }
        val fontPath = Resources.activeTable.getFontPath(resId)
        if (!fontPath.isNullOrBlank() && access(fontPath, F_OK) == 0 && !isDirectory(fontPath)) {
            SystemKNodeBootstrap.ensureDefaultModulesRegistered()
            return KNode.fs.createReadStream(fontPath)
        }
        val bytes = resolveBytes(resId) ?: return null
        return KNodeStream.readableFromBytes(bytes)
    }

    override fun dispose() {
        disposedState = true
        lookupCache.clear()
        for (handle in openedHandles) {
            dlclose(handle)
        }
        openedHandles.clear()
    }

    private fun resolveLookupSymbol(resId: ResourceID): CPointer<CursesLinuxResLookupFn>? {
        val symName = resId.nativeGroupLookupSymbol
        if (lookupCache.containsKey(symName)) {
            return lookupCache[symName]
        }
        val resolved = findLookupSymbolUncached(resId.nativeLibraryGroupId.trim(), symName)
        lookupCache[symName] = resolved
        return resolved
    }

    private fun findLookupSymbolUncached(
        groupId: String,
        symName: String
    ): CPointer<CursesLinuxResLookupFn>? {
        val mainHandle = dlopen(null, RTLD_LAZY)
        if (mainHandle != null) {
            val fnPtr = dlsym(mainHandle, symName)
            dlclose(mainHandle)
            if (fnPtr != null) {
                return fnPtr.reinterpret()
            }
        }
        if (groupId.isNotEmpty()) {
            val soName = "lib$groupId.so"
            val exeDir = executableDirectory()
            val candidates = buildList {
                if (!exeDir.isNullOrBlank()) {
                    add("$exeDir/$soName")
                    add("$exeDir/lib/$soName")
                }
                add(soName)
            }
            for (path in candidates) {
                val handle = dlopen(path, RTLD_LAZY)
                if (handle != null) {
                    val fnPtr = dlsym(handle, symName)
                    if (fnPtr != null) {
                        openedHandles.add(handle)
                        return fnPtr.reinterpret()
                    }
                    dlclose(handle)
                }
            }
        }
        return null
    }

    private fun hasEmbeddedSymbolEntry(resId: ResourceID, key: String): Boolean {
        val lookupFn = resolveLookupSymbol(resId) ?: return false
        return memScoped {
            val outSize = alloc<IntVar>()
            outSize.value = 0
            lookupFn.invoke(key.cstr.ptr, outSize.ptr) != null && outSize.value >= 0
        }
    }

    private fun loadEmbeddedBytes(resId: ResourceID, key: String): ByteArray? {
        val lookupFn = resolveLookupSymbol(resId) ?: return null
        return memScoped {
            val outSize = alloc<IntVar>()
            outSize.value = 0
            val dataPtr = lookupFn.invoke(key.cstr.ptr, outSize.ptr) ?: return@memScoped null
            val size = outSize.value
            if (size <= 0) ByteArray(0) else dataPtr.readBytes(size)
        }
    }

    private fun findDiskPath(resId: ResourceID): String? {
        val relCandidates = cursesCandidateResourcePaths(resId)
        for (root in buildSearchRoots()) {
            for (rel in relCandidates) {
                val full = "$root/$rel"
                if (access(full, R_OK) == 0 && !isDirectory(full)) {
                    return full
                }
            }
        }
        for (rel in relCandidates) {
            if (access(rel, R_OK) == 0 && !isDirectory(rel)) {
                return rel
            }
        }
        return null
    }

    private fun buildSearchRoots(): List<String> {
        val roots = LinkedHashSet<String>()
        executableDirectory()?.let { exeDir ->
            roots.add(exeDir)
            roots.add("$exeDir/resources")
            roots.add("$exeDir/../share/genericui")
        }
        roots.add("src/commonMain/resources")
        roots.add("resources")
        getenv("XDG_DATA_HOME")?.toKString()?.trim()?.takeIf { it.isNotEmpty() }?.let { dataHome ->
            roots.add("${dataHome.trimEnd('/')}/genericui")
        }
        getenv("XDG_DATA_DIRS")?.toKString()?.split(':')?.forEach { entry ->
            val trimmed = entry.trim().trimEnd('/')
            if (trimmed.isNotEmpty()) {
                roots.add("$trimmed/genericui")
            }
        }
        return roots.toList()
    }

    private fun executableDirectory(): String? = memScoped {
        val buf = allocArray<ByteVar>(4096)
        val n = readlink("/proc/self/exe", buf, 4095.convert()).toInt()
        if (n <= 0) return@memScoped null
        buf[n] = 0
        val exePath = buf.toKString()
        val slash = exePath.lastIndexOf('/')
        if (slash > 0) exePath.substring(0, slash) else null
    }

    private fun isDirectory(path: String): Boolean = memScoped {
        val st = alloc<stat>()
        if (stat(path, st.ptr) != 0) false
        else (st.st_mode.toInt() and S_IFMT) == S_IFDIR
    }
}
