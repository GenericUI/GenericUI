package com.nexustools.genericui.ide.model

/**
 * Typed failure raised when parsing or loading a `META-INF/genericui/extensions/<id>.json`
 * extension descriptor fails.
 */
class GenericUiDescriptorException(
    message: String,
    cause: Throwable? = null
) : IllegalArgumentException(message, cause)
