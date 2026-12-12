package com.nexustools.genericui.net

import com.nexustools.genericui.exception.GenericUiException

/**
 * Thrown when a synchronous image load or metadata probe is invoked for a remote `http://` or
 * `https://` URL that is neither decoded in memory nor present as a strictly fresh HTTP cache hit.
 *
 * Callers must use [com.nexustools.genericui.image.ImageLoader.loadAsync] or
 * [com.nexustools.genericui.image.ImageLoader.launchLoad] to load uncached or stale remote URLs.
 */
class RemoteImageRequiresAsyncLoadException(
    val url: String,
    cause: Throwable? = null
) : GenericUiException(
    message = "Synchronous load of remote image '$url' requires a decoded memory entry or a fresh disk cache hit; " +
        "use ImageLoader.loadAsync or ImageLoader.launchLoad instead.",
    cause = cause
)
