@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.curses.core

import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolverNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.system.SystemKNodeBootstrap
import com.nexustools.knode.KNode
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.modules.stream.KNodeStream
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CFunction
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.cstr
import kotlinx.cinterop.invoke
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.value
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.dataWithContentsOfFile
import platform.posix.RTLD_DEFAULT
import platform.posix.RTLD_LAZY
import platform.posix.RTLD_NOLOAD
import platform.posix.dlclose
import platform.posix.dlopen
import platform.posix.dlsym

private typealias CursesAppleResLookupFn = CFunction<(CPointer<ByteVar>?, CPointer<IntVar>?) -> CPointer<ByteVar>?>

internal actual fun createCursesHostResourceResolver(): ResourceResolverNativeImpl =
    MacosCursesResourceResolverImpl()

private class MacosCursesResourceResolverImpl(
    private val bundle: NSBundle = NSBundle.mainBundle
) : ResourceResolverNativeImpl {
    private val lookupCache = HashMap<String, CPointer<CursesAppleResLookupFn>?>()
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
        findBundlePath(resId)?.let { path ->
            return "file://$path"
        }
        return Resources.activeTable.getUrl(resId)
    }

    override fun resolveBytes(resId: ResourceID): ByteArray? {
        if (isDisposed) return null
        val key = resId.nativeResourceKey.trim()
        if (key.isNotEmpty()) {
            loadEmbeddedBytes(resId, key)?.let { return it }
        }
        findBundlePath(resId)?.let { path ->
            val data = NSData.dataWithContentsOfFile(path)
            if (data != null) {
                return nsDataToByteArray(data)
            }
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
        findBundlePath(resId)?.let { path ->
            val data = NSData.dataWithContentsOfFile(path)
            if (data != null) {
                return nsDataToByteArray(data).decodeToString()
            }
        }
        return null
    }

    override fun resolveColor(resId: ResourceID): RgbaColor? =
        if (isDisposed) null else Resources.activeTable.getColorOrNull(resId)

    override fun resolveDimenPx(resId: ResourceID): Float? =
        if (isDisposed) null else Resources.activeTable.getDimenOrNull(resId)

    override suspend fun openResourceStream(resId: ResourceID): KNodeReadable? = openReadable(resId)

    override suspend fun openReadable(resId: ResourceID): KNodeReadable? {
        if (isDisposed) return null
        findBundlePath(resId)?.let { path ->
            SystemKNodeBootstrap.ensureDefaultModulesRegistered()
            return KNode.fs.createReadStream(path)
        }
        val fontPath = Resources.activeTable.getFontPath(resId)
        if (!fontPath.isNullOrBlank() && NSFileManager.defaultManager.fileExistsAtPath(fontPath)) {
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

    private fun nsDataToByteArray(data: NSData): ByteArray {
        val len = data.length.toInt()
        if (len <= 0) return ByteArray(0)
        val ptr = data.bytes ?: return ByteArray(0)
        return ptr.reinterpret<ByteVar>().readBytes(len)
    }

    private fun resolveLookupSymbol(resId: ResourceID): CPointer<CursesAppleResLookupFn>? {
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
    ): CPointer<CursesAppleResLookupFn>? {
        val defaultPtr = dlsym(RTLD_DEFAULT, symName)
        if (defaultPtr != null) {
            return defaultPtr.reinterpret()
        }
        if (groupId.isNotEmpty()) {
            val dylibName = "lib$groupId.dylib"
            val candidates = buildList {
                bundle.privateFrameworksPath?.let { add("$it/$dylibName") }
                bundle.bundlePath.let { add("$it/Contents/Frameworks/$dylibName") }
                add("@rpath/$dylibName")
                add(dylibName)
            }
            for (path in candidates) {
                val loadedHandle = dlopen(path, RTLD_LAZY or RTLD_NOLOAD)
                if (loadedHandle != null) {
                    dlsym(loadedHandle, symName)?.let { return it.reinterpret() }
                    continue
                }
                val freshHandle = dlopen(path, RTLD_LAZY)
                if (freshHandle != null) {
                    val fnPtr = dlsym(freshHandle, symName)
                    if (fnPtr != null) {
                        openedHandles.add(freshHandle)
                        return fnPtr.reinterpret()
                    }
                    dlclose(freshHandle)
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

    private fun findBundlePath(resId: ResourceID): String? {
        val candidates = cursesCandidateResourcePaths(resId)
        val bundleRoot = bundle.resourcePath?.trimEnd('/')
        val fm = NSFileManager.defaultManager
        if (!bundleRoot.isNullOrBlank()) {
            for (candidate in candidates) {
                val full = "$bundleRoot/$candidate"
                if (fm.fileExistsAtPath(full)) return full
            }
        }
        for (candidate in candidates) {
            if (fm.fileExistsAtPath(candidate)) return candidate
        }
        return null
    }
}
