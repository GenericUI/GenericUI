package com.nexustools.genericui.jvm

import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.DefaultResourceResolverNativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.system.SystemKNodeBootstrap
import com.nexustools.knode.KNode
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.modules.stream.KNodeStream
import com.nexustools.knode.modules.stream.Readable
import com.nexustools.knode.promise.KNodePromise
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Shared JVM and Android (`minSdk >= 24`) base implementation of
 * [com.nexustools.genericui.resources.ResourceResolverNativeImpl] resolving classpath resources via
 * [ClassLoader.getResource] / [ClassLoader.getResourceAsStream] and local candidate resource files,
 * with fallback to [DefaultResourceResolverNativeImpl].
 */
open class JvmResourceResolverBase(
    private val customClassLoader: ClassLoader? = null,
    protected val isOnMainThread: () -> Boolean = { false }
) : DefaultResourceResolverNativeImpl() {

    protected open fun resolveClassLoader(): ClassLoader? =
        customClassLoader ?: Thread.currentThread().contextClassLoader ?: this::class.java.classLoader

    protected open fun candidateClasspathPaths(resId: ResourceID): List<String> {
        val registered = Resources.activeTable.findResourceId(resId.id)
            ?: Resources.activeTable.findResourceId(resId.type, resId.name)
            ?: resId
        val canonical = registered.canonicalRelativePath.trimStart('/')
        val rel = registered.relativePath.ifEmpty { resId.relativePath }.trimStart('/')
        val stripped = ResourceID.stripScopePrefix(canonical)
        val fileName = canonical.substringAfterLast('/').ifEmpty { resId.name }
        return buildList {
            if (canonical.isNotEmpty()) {
                add(canonical)
            }
            if (stripped.isNotEmpty() && stripped != canonical) {
                add(stripped)
            }
            if (rel.isNotEmpty()) {
                add(rel)
                add("assets/$rel")
            }
            add("assets/${resId.type.directoryName}/$fileName")
            add("${resId.type.directoryName}/$fileName")
        }.distinct()
    }

    protected open fun findLocalResourceFile(resId: ResourceID): File? {
        val registered = Resources.activeTable.findResourceId(resId.id)
            ?: Resources.activeTable.findResourceId(resId.type, resId.name)
            ?: resId
        for (raw in listOf(registered.relativePath, resId.relativePath)) {
            if (raw.isNotEmpty()) {
                val direct = File(raw)
                if (direct.isAbsolute && direct.isFile && direct.exists()) {
                    return direct
                }
            }
        }
        val paths = candidateClasspathPaths(resId)
        val roots = listOf(
            File("."),
            File("src/commonMain/resources"),
            File("resources"),
            File("../src/commonMain/resources")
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
            for (path in candidateClasspathPaths(resId)) {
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
            for (path in candidateClasspathPaths(resId)) {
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

    protected fun readableFromInputStream(inputStream: InputStream): KNodeReadable =
        JvmInputStreamReadable(inputStream, isOnMainThread)

    override suspend fun openResourceStream(resId: ResourceID): KNodeReadable? {
        val loader = resolveClassLoader()
        if (loader != null) {
            for (path in candidateClasspathPaths(resId)) {
                val stream = loader.getResourceAsStream(path)
                if (stream != null) {
                    return JvmInputStreamReadable(stream, isOnMainThread)
                }
            }
        }
        findLocalResourceFile(resId)?.let { file ->
            SystemKNodeBootstrap.ensureDefaultModulesRegistered()
            return KNode.fs.createReadStream(file.absolutePath)
        }
        val rawBytes = super.resolveBytes(resId)
        if (rawBytes != null) {
            return KNodeStream.readableFromBytes(rawBytes)
        }
        val rawText = Resources.activeTable.getStringOrNull(resId)
        if (rawText != null) {
            return KNodeStream.readableFromBuffer(KNodeBuffer.from(rawText))
        }
        return null
    }
}

private class JvmInputStreamReadable(
    private val inputStream: InputStream,
    private val isOnMainThread: () -> Boolean
) : Readable() {
    override fun constructRead(size: Int) {
        val toRead = size.coerceIn(1024, 65536)
        if (isOnMainThread()) {
            CoroutineScope(Dispatchers.IO).launch {
                readChunk(toRead)
            }
        } else {
            readChunk(toRead)
        }
    }

    private fun readChunk(toRead: Int) {
        val buffer = ByteArray(toRead)
        val count = try {
            inputStream.read(buffer)
        } catch (t: Throwable) {
            destroy(t)
            return
        }
        if (count < 0) {
            try {
                inputStream.close()
            } catch (ex: IOException) {
                System.err.println("[GenericUI] Failed to close exhausted resource stream: ${ex.message}")
            }
            push(null)
        } else if (count > 0) {
            push(KNodeBuffer.wrap(buffer, 0, count))
        }
    }

    override fun close(): KNodePromise<Unit> {
        try {
            inputStream.close()
        } catch (ex: IOException) {
            System.err.println("[GenericUI] Failed to close resource stream: ${ex.message}")
        }
        return super.close()
    }
}
