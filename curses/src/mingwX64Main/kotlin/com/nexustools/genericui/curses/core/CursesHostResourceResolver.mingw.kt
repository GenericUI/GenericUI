@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.curses.core

import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.DefaultResourceResolverNativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolverNativeImpl
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.modules.stream.KNodeStream
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.UShortVar
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toCPointer
import kotlinx.cinterop.wcstr
import platform.windows.FindResourceW
import platform.windows.GetModuleHandleW
import platform.windows.HMODULE
import platform.windows.HRSRC
import platform.windows.LoadResource
import platform.windows.LockResource
import platform.windows.SizeofResource
import kotlin.coroutines.cancellation.CancellationException

internal actual fun createCursesHostResourceResolver(): ResourceResolverNativeImpl =
    WindowsCursesResourceResolverImpl()

private class WindowsCursesResourceResolverImpl : DefaultResourceResolverNativeImpl() {

    override fun resolveBytes(resId: ResourceID): ByteArray? {
        loadEmbeddedResourceBytes(resId)?.let { return it }
        return super.resolveBytes(resId)
    }

    override fun resolveUrl(resId: ResourceID): String {
        val resolvedModuleName = resId.nativeLibraryGroupId.trim().ifEmpty { "app" }
        val key = resId.nativeResourceKey.trim()
        if (key.isNotEmpty() && findStringResourceHandle(resId, key) != null) {
            return "$resolvedModuleName:$key"
        }
        if (findNumericResourceHandle(resId) != null) {
            return "rc://${resId.win32ResourceId}/${resId.name}"
        }
        return super.resolveUrl(resId)
    }

    override suspend fun openResourceStream(resId: ResourceID): KNodeReadable? {
        val rawBytes = resolveBytes(resId)
        if (rawBytes != null) {
            return KNodeStream.readableFromBytes(rawBytes)
        }
        val rawText = Resources.activeTable.getStringOrNull(resId)
        if (rawText != null) {
            return KNodeStream.readableFromBuffer(KNodeBuffer.from(rawText))
        }
        return null
    }

    private fun candidateModules(resId: ResourceID): List<HMODULE?> {
        val groupId = resId.nativeLibraryGroupId.trim()
        if (groupId.isEmpty()) {
            return listOf(GetModuleHandleW(null))
        }
        val dllHandle = memScoped {
            GetModuleHandleW("$groupId.dll")
        }
        val exeHandle = GetModuleHandleW(null)
        return if (dllHandle != null && dllHandle != exeHandle) {
            listOf(dllHandle, exeHandle)
        } else {
            listOf(exeHandle)
        }
    }

    private inline fun <T> runWin32Lookup(block: () -> T?): T? = try {
        block()
    } catch (err: Error) {
        throw err
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: RuntimeException) {
        null
    }

    private fun findStringResourceHandle(resId: ResourceID, key: String): Pair<HMODULE?, HRSRC>? = runWin32Lookup {
        val typePtr = WIN32_RT_RCDATA.toCPointer<UShortVar>()
        val candidateKeys = if (key != key.uppercase()) listOf(key, key.uppercase()) else listOf(key)
        for (hModule in candidateModules(resId)) {
            for (k in candidateKeys) {
                val found = memScoped {
                    FindResourceW(hModule, k.wcstr.ptr, typePtr)
                }
                if (found != null) return@runWin32Lookup hModule to found
            }
        }
        null
    }

    private fun findNumericResourceHandle(resId: ResourceID): Pair<HMODULE?, HRSRC>? = runWin32Lookup {
        val namePtr = (resId.win32ResourceId.toLong() and 0xFFFFL).toCPointer<UShortVar>()
        val typePtr = WIN32_RT_RCDATA.toCPointer<UShortVar>()
        for (hModule in candidateModules(resId)) {
            val found = FindResourceW(hModule, namePtr, typePtr)
            if (found != null) return@runWin32Lookup hModule to found
        }
        null
    }

    private fun loadEmbeddedResourceBytes(resId: ResourceID): ByteArray? = runWin32Lookup {
        val key = resId.nativeResourceKey.trim()
        val match = (if (key.isNotEmpty()) findStringResourceHandle(resId, key) else null)
            ?: findNumericResourceHandle(resId)
            ?: return@runWin32Lookup null
        val (hModule, hResInfo) = match
        val size = SizeofResource(hModule, hResInfo).toInt()
        if (size <= 0) return@runWin32Lookup null
        val hResData = LoadResource(hModule, hResInfo) ?: return@runWin32Lookup null
        val lockedPtr = LockResource(hResData)?.reinterpret<ByteVar>() ?: return@runWin32Lookup null
        lockedPtr.readBytes(size)
    }

    companion object {
        private const val WIN32_RT_RCDATA: Long = 10L
    }
}
