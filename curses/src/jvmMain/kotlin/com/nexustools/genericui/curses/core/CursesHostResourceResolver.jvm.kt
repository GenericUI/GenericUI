package com.nexustools.genericui.curses.core

import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.DefaultResourceResolverNativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolverNativeImpl
import com.nexustools.genericui.system.SystemKNodeBootstrap
import com.nexustools.knode.KNode
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.modules.stream.KNodeStream
import java.io.File
import java.io.IOException

internal actual fun createCursesHostResourceResolver(): ResourceResolverNativeImpl =
    JvmCursesResourceResolverImpl()

private class JvmCursesResourceResolverImpl : DefaultResourceResolverNativeImpl() {

    private fun resolveClassLoader(): ClassLoader? =
        Thread.currentThread().contextClassLoader ?: this::class.java.classLoader

    private fun findLocalResourceFile(resId: ResourceID): File? {
        val paths = cursesCandidateResourcePaths(resId)
        val roots = listOf(
            File("."),
            File("src/commonMain/resources"),
            File("resources")
        )
        for (rel in paths) {
            for (root in roots) {
                val candidate = if (root.path == ".") File(rel) else File(root, rel)
                if (candidate.isFile && candidate.exists()) {
                    return candidate
                }
            }
        }
        return null
    }

    override fun resolveUrl(resId: ResourceID): String {
        val loader = resolveClassLoader()
        if (loader != null) {
            for (path in cursesCandidateResourcePaths(resId)) {
                val url = loader.getResource(path)
                if (url != null) return url.toExternalForm()
            }
        }
        findLocalResourceFile(resId)?.let { file ->
            return file.toURI().toString()
        }
        return super.resolveUrl(resId)
    }

    override fun resolveBytes(resId: ResourceID): ByteArray? {
        val loader = resolveClassLoader()
        if (loader != null) {
            for (path in cursesCandidateResourcePaths(resId)) {
                val stream = loader.getResourceAsStream(path)
                if (stream != null) {
                    val bytes = try {
                        stream.use { it.readBytes() }
                    } catch (ex: IOException) {
                        System.err.println("[GenericUI] Failed to read classpath resource '$path': ${ex.message}")
                        null
                    }
                    if (bytes != null) return bytes
                }
            }
        }
        findLocalResourceFile(resId)?.let { file ->
            val bytes = try {
                file.readBytes()
            } catch (ex: IOException) {
                System.err.println("[GenericUI] Failed to read local resource '${file.path}': ${ex.message}")
                null
            } catch (ex: SecurityException) {
                System.err.println("[GenericUI] Denied reading local resource '${file.path}': ${ex.message}")
                null
            }
            if (bytes != null) return bytes
        }
        return super.resolveBytes(resId)
    }

    override suspend fun openResourceStream(resId: ResourceID): KNodeReadable? {
        require(resId.type.isReadable) {
            "Resource type ${resId.type} is not Readable-compatible: $resId"
        }
        findLocalResourceFile(resId)?.let { file ->
            SystemKNodeBootstrap.ensureDefaultModulesRegistered()
            return KNode.fs.createReadStream(file.absolutePath)
        }
        val bytes = resolveBytes(resId)
        if (bytes != null) {
            return KNodeStream.readableFromBytes(bytes)
        }
        val rawText = Resources.activeTable.getStringOrNull(resId)
        if (rawText != null) {
            return KNodeStream.readableFromBuffer(KNodeBuffer.from(rawText))
        }
        return null
    }
}
