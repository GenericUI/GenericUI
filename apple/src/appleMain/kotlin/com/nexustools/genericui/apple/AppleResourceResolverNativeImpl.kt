package com.nexustools.genericui.apple

import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolverNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.knode.KNode
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.modules.stream.KNodeStream
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.dataWithContentsOfFile

class AppleResourceResolverNativeImpl(
    private val bundle: NSBundle = NSBundle.mainBundle
) : ResourceResolverNativeImpl {
    private val lock = AppleReentrantLock()
    private var disposedState = false

    override val isDisposed: Boolean
        get() = lock.withLock { disposedState }

    override fun resolveUrl(resId: ResourceID): String {
        if (isDisposed) return ""
        findBundlePath(resId)?.let { path ->
            return "file://$path"
        }
        return Resources.activeTable.getUrl(resId)
    }

    override fun resolveBytes(resId: ResourceID): ByteArray? {
        if (isDisposed) return null
        findBundlePath(resId)?.let { path ->
            val data = NSData.dataWithContentsOfFile(path)
            if (data != null) {
                return AppleDataBridge.nsDataToByteArray(data)
            }
        }
        return Resources.activeTable.getBytes(resId)
            ?: Resources.activeTable.getRawText(resId)?.encodeToByteArray()
    }

    override fun resolveString(resId: ResourceID): String? {
        if (isDisposed) return null
        Resources.activeTable.getStringOrNull(resId)?.let { return it }
        Resources.activeTable.getRawText(resId)?.let { return it }
        findBundlePath(resId)?.let { path ->
            val data = NSData.dataWithContentsOfFile(path)
            if (data != null) {
                return AppleDataBridge.nsDataToByteArray(data).decodeToString()
            }
        }
        return null
    }

    override fun resolveColor(resId: ResourceID): RgbaColor? {
        if (isDisposed) return null
        return Resources.activeTable.getColorOrNull(resId)
    }

    override fun resolveDimenPx(resId: ResourceID): Float? {
        if (isDisposed) return null
        return Resources.activeTable.getDimenOrNull(resId)
    }

    override suspend fun openResourceStream(resId: ResourceID): KNodeReadable? {
        return openReadable(resId)
    }

    override suspend fun openReadable(resId: ResourceID): KNodeReadable? {
        if (isDisposed) return null
        findBundlePath(resId)?.let { path ->
            return KNode.fs.createReadStream(path)
        }
        val fontPath = Resources.activeTable.getFontPath(resId)
        if (!fontPath.isNullOrBlank() && NSFileManager.defaultManager.fileExistsAtPath(fontPath)) {
            return KNode.fs.createReadStream(fontPath)
        }
        val bytes = resolveBytes(resId) ?: return null
        return KNodeStream.readableFromBytes(bytes)
    }

    override fun dispose() {
        lock.withLock {
            disposedState = true
        }
    }

    private fun findBundlePath(resId: ResourceID): String? {
        val candidates = linkedSetOf<String>()
        val canonical = resId.canonicalRelativePath.replace('\\', '/').trimStart('/')
        if (canonical.isNotBlank()) {
            candidates.add(canonical)
            candidates.add("Resources/$canonical")
        }
        val rel = resId.relativePath.replace('\\', '/').trimStart('/')
        if (rel.isNotBlank()) {
            candidates.add(rel)
            candidates.add("Resources/$rel")
            candidates.add("resources/$rel")
        }
        if (resId.flatName.isNotBlank()) {
            candidates.add(resId.flatName)
            candidates.add("drawable/${resId.flatName}")
        }
        val typeDir = resId.type.directoryName
        if (typeDir.isNotBlank() && resId.name.isNotBlank()) {
            candidates.add("$typeDir/${resId.name}")
            candidates.add("resources/$typeDir/${resId.name}")
        }

        val bundleRoot = bundle.resourcePath?.trimEnd('/')
        if (!bundleRoot.isNullOrBlank()) {
            val fm = NSFileManager.defaultManager
            for (candidate in candidates) {
                val directPath = "$bundleRoot/$candidate"
                if (fm.fileExistsAtPath(directPath)) {
                    return directPath
                }
            }
        }

        for (candidate in candidates) {
            val slashIdx = candidate.lastIndexOf('/')
            val dir = if (slashIdx > 0) candidate.substring(0, slashIdx) else null
            val fileName = if (slashIdx >= 0) candidate.substring(slashIdx + 1) else candidate
            val dotIdx = fileName.lastIndexOf('.')
            val baseName = if (dotIdx > 0) fileName.substring(0, dotIdx) else fileName
            val ext = if (dotIdx > 0 && dotIdx < fileName.lastIndex) fileName.substring(dotIdx + 1) else null

            bundle.pathForResource(baseName, ofType = ext, inDirectory = dir)?.let { return it }
            bundle.URLForResource(baseName, withExtension = ext, subdirectory = dir)?.path?.let { return it }
        }

        val fallbackDir = resId.type.directoryName.takeIf { it.isNotBlank() }
        if (resId.name.isNotBlank()) {
            bundle.pathForResource(resId.name, ofType = null, inDirectory = fallbackDir)?.let { return it }
            bundle.pathForResource(resId.name, ofType = null)?.let { return it }
        }
        return null
    }
}
