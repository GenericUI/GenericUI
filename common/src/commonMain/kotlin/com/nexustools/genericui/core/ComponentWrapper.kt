package com.nexustools.genericui.core

/**
 * Contract for facade or host objects that wrap an underlying [AbstractComponent].
 */
interface ComponentWrapper {
    val wrappedComponent: AbstractComponent
}
