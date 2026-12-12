package com.nexustools.genericui.net

import com.nexustools.genericui.exception.GenericUiException

/**
 * Typed HTTP error thrown by [GenericUiHttpClient.fetchBytes] when a remote request
 * returns a non-2xx HTTP status code.
 */
class GenericUiHttpException(
    val status: Int,
    val url: String,
    val statusText: String = "",
    cause: Throwable? = null
) : GenericUiException(
    message = buildString {
        append("HTTP ").append(status)
        if (statusText.isNotBlank()) {
            append(' ').append(statusText)
        }
        append(" for '").append(url).append('\'')
    },
    cause = cause
)
