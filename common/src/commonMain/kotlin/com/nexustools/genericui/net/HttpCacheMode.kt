package com.nexustools.genericui.net

import com.nexustools.knode.model.KNodeFetchRequestInit

/**
 * WHATWG `RequestInit.cache` modes supported by [GenericUiHttpClient].
 */
enum class HttpCacheMode(val whatwgValue: String) {
    DEFAULT(KNodeFetchRequestInit.CACHE_DEFAULT),
    NO_STORE(KNodeFetchRequestInit.CACHE_NO_STORE),
    RELOAD(KNodeFetchRequestInit.CACHE_RELOAD),
    NO_CACHE(KNodeFetchRequestInit.CACHE_NO_CACHE),
    FORCE_CACHE(KNodeFetchRequestInit.CACHE_FORCE_CACHE),
    ONLY_IF_CACHED(KNodeFetchRequestInit.CACHE_ONLY_IF_CACHED)
}
