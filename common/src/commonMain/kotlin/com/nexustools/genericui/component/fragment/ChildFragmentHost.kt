package com.nexustools.genericui.component.fragment

/**
 * Contract implemented by fragment hosts that expose a currently active child [Fragment].
 */
interface ChildFragmentHost {
    val activeChildFragment: Fragment?
}
