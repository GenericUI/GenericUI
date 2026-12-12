package com.nexustools.genericui.component.layout

import com.nexustools.genericui.core.AbstractComponent

/**
 * Container contract allowing external coordinators to detach and reinsert a child component
 * at a specific index while preserving its layout-specific constraint object.
 */
interface ConstraintPreservingContainer {
    fun captureChildConstraint(child: AbstractComponent): Any?
    fun insertChildWithConstraint(child: AbstractComponent, index: Int, constraint: Any?)
}
