package com.nexustools.genericui.core

import com.nexustools.genericui.component.layout.ContainerStackingMode
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.transition.ContainerRenderCache
import com.nexustools.genericui.threading.PlatformReentrantLock
import com.nexustools.genericui.threading.withLock
import kotlin.concurrent.Volatile

/**
 * Abstract base class for all components that can contain child components (`AbstractContainer`).
 *
 * Includes a Window-Manager-style [renderCache] ([ContainerRenderCache]) that pre-renders the
 * container's contents into an offscreen [ImageBuffer] (or native hardware layer) during CSS
 * transitions and animates the cached buffer across frames so child components only re-render
 * when their contents actually change during animation.
 */
abstract class AbstractContainer(
    componentClassPrefix: String = ""
) : AbstractComponent(componentClassPrefix) {

    private val containerChildrenLock: PlatformReentrantLock = PlatformReentrantLock()

    @Volatile
    private var renderCacheState: ContainerRenderCache? = null
    val renderCache: ContainerRenderCache
        get() = renderCacheState ?: containerChildrenLock.withLock {
            renderCacheState ?: ContainerRenderCache().also { renderCacheState = it }
        }

    private val mutableChildren: ArrayList<AbstractComponent> = ArrayList()
    private var childrenSnapshotCache: List<AbstractComponent>? = null
    val children: List<AbstractComponent>
        get() = containerChildrenLock.withLock {
            childrenSnapshotCache ?: if (mutableChildren.isEmpty()) {
                emptyList()
            } else {
                ArrayList(mutableChildren).also { childrenSnapshotCache = it }
            }
        }

    private var unattachedRealizedChildrenState: HashSet<AbstractComponent>? = null
    @Volatile
    private var hasUnattachedRealizedChildren: Boolean = false
    private var attachedNativeChildrenState: MutableList<NativeImpl<*>>? = null
    private var attachedNativeChildrenSetState: HashSet<NativeImpl<*>>? = null
    private var attachedContainerNativeImpl: AbstractContainerNativeImpl<*>? = null
    @Volatile
    private var childrenReconcileDirty: Boolean = true
    internal var deferChildrenNativeRealization: Boolean = false
    private var containerChildrenFocusableState: Boolean = true
    private var onScrollListener: ((scrollX: Int, scrollY: Int) -> Unit)? = null

    open var stackingMode: ContainerStackingMode = ContainerStackingMode.FLOW
        set(value) {
            if (field == value) return
            field = value
            if (value == ContainerStackingMode.LAYERED) {
                setAttribute("data-stacking-mode", "layered")
            } else {
                removeAttribute("data-stacking-mode")
            }
        }

    protected open val defaultOverflowBehavior: OverflowBehavior
        get() = OverflowBehavior.HIDDEN

    open val scrollX: Int
        get() = readFromNativeUi<AbstractContainerNativeImpl<*>, Int>(0) { it.getScrollX() }

    open val scrollY: Int
        get() = readFromNativeUi<AbstractContainerNativeImpl<*>, Int>(0) { it.getScrollY() }

    val scrollWidth: Int
        get() = readFromNativeUi<AbstractContainerNativeImpl<*>, Int>(0) { it.getScrollWidth() }

    val scrollHeight: Int
        get() = readFromNativeUi<AbstractContainerNativeImpl<*>, Int>(0) { it.getScrollHeight() }

    val canScrollHorizontally: Boolean
        get() {
            val (ox, _) = resolveEffectiveOverflowAxes()
            if (ox != OverflowBehavior.AUTO && ox != OverflowBehavior.SCROLL) return false
            return scrollWidth > bounds.width
        }

    val canScrollVertically: Boolean
        get() {
            val (_, oy) = resolveEffectiveOverflowAxes()
            if (oy != OverflowBehavior.AUTO && oy != OverflowBehavior.SCROLL) return false
            return scrollHeight > bounds.height
        }

    private fun ensureUnattachedRealizedChildrenLocked(): HashSet<AbstractComponent> =
        unattachedRealizedChildrenState ?: HashSet<AbstractComponent>().also {
            unattachedRealizedChildrenState = it
        }

    private fun ensureAttachedNativeChildrenLocked(): MutableList<NativeImpl<*>> =
        attachedNativeChildrenState ?: mutableListOf<NativeImpl<*>>().also {
            attachedNativeChildrenState = it
        }

    private fun ensureAttachedNativeChildrenSetLocked(): HashSet<NativeImpl<*>> =
        attachedNativeChildrenSetState ?: HashSet<NativeImpl<*>>().also {
            attachedNativeChildrenSetState = it
        }

    private fun clearTrackingCollectionsLocked() {
        unattachedRealizedChildrenState?.clear()
        hasUnattachedRealizedChildren = false
        attachedNativeChildrenState?.clear()
        attachedNativeChildrenSetState?.clear()
    }

    fun resolveEffectiveOverflowAxes(
        defaultOverflow: OverflowBehavior = defaultOverflowBehavior
    ): Pair<OverflowBehavior, OverflowBehavior> {
        val effComputed = computedStyle
        val compStyle = peekComponentStyle()
        val compBootstrap = peekComponentBootstrap()
        val rawX = compStyle?.overflowX
            ?: compStyle?.overflow
            ?: compBootstrap?.overflow
            ?: effComputed?.overflowX
            ?: effComputed?.overflow
            ?: defaultOverflow
        val rawY = compStyle?.overflowY
            ?: compStyle?.overflow
            ?: compBootstrap?.overflow
            ?: effComputed?.overflowY
            ?: effComputed?.overflow
            ?: defaultOverflow
        return (effComputed ?: ComputedStyle.EMPTY)
            .copy(overflow = null, overflowX = rawX, overflowY = rawY)
            .resolveEffectiveOverflowAxes(defaultOverflow)
    }

    open fun scrollTo(x: Int, y: Int, smooth: Boolean = false) {
        writeToNativeUi<AbstractContainerNativeImpl<*>> { it.setScrollPosition(x, y, smooth) }
    }

    fun setOnScroll(listener: ((scrollX: Int, scrollY: Int) -> Unit)?) {
        onScrollListener = listener
        runOnNativeUi { impl ->
            (impl as? AbstractContainerNativeImpl<*>)?.setOnScroll(listener)
        }
    }

    private fun hasExplicitOverflowConfig(): Boolean {
        val compStyle = peekComponentStyle()
        if (compStyle != null && (compStyle.overflow != null || compStyle.overflowX != null || compStyle.overflowY != null)) {
            return true
        }
        if (peekComponentBootstrap()?.overflow != null) return true
        if (hasClass("overflow-hidden") ||
            hasClass("overflow-auto") ||
            hasClass("overflow-scroll") ||
            hasClass("overflow-visible")
        ) {
            return true
        }
        val comp = computedStyle ?: return false
        val effX = comp.overflowX ?: comp.overflow
        val effY = comp.overflowY ?: comp.overflow
        if (effX != null && effX != defaultOverflowBehavior) return true
        if (effY != null && effY != defaultOverflowBehavior) return true
        return false
    }

    internal fun syncOverflowPolicyToNative(impl: AbstractContainerNativeImpl<*>? = typedNative()) {
        runNativePeerLifecycleOnUiIfRequired {
            val target = impl ?: return@runNativePeerLifecycleOnUiIfRequired
            val (ox, oy) = resolveEffectiveOverflowAxes()
            target.syncOverflowPolicy(ox, oy, isImplicitDefault = !hasExplicitOverflowConfig())
        }
    }

    internal override fun isFocusableStateInternal(): Boolean {
        if (!inheritedFocusableState) return false
        focusableOverride?.let { return it }
        return containerChildrenFocusableState
    }

    override fun setFocusable(focusable: Boolean) {
        if (containerChildrenFocusableState == focusable) return
        val prevEffective = containerChildrenFocusableState && inheritedFocusableState
        containerChildrenFocusableState = focusable
        val nextEffective = containerChildrenFocusableState && inheritedFocusableState
        if (prevEffective != nextEffective) {
            onEffectiveFocusableChanged(nextEffective)
            propagateInheritedFocusableToChildren(nextEffective)
        }
    }

    internal override fun effectiveDescendantFocusAllowed(): Boolean =
        containerChildrenFocusableState && inheritedFocusableState

    internal override fun updateInheritedFocusable(ancestorAllowsFocus: Boolean) {
        val prevEffective = containerChildrenFocusableState && inheritedFocusableState
        inheritedFocusableState = ancestorAllowsFocus
        val nextEffective = containerChildrenFocusableState && inheritedFocusableState
        if (prevEffective != nextEffective) {
            onEffectiveFocusableChanged(nextEffective)
            propagateInheritedFocusableToChildren(nextEffective)
        }
    }

    private fun propagateInheritedFocusableToChildren(allow: Boolean) {
        val snapshot = children
        for (child in snapshot) {
            child.updateInheritedFocusable(allow)
        }
        propagateInheritedFocusableToExtraChildren(allow)
    }

    protected open fun propagateInheritedFocusableToExtraChildren(ancestorAllowsFocus: Boolean) {}

    internal fun markChildrenReconcileDirty() {
        var cur: AbstractComponent? = this
        while (cur != null) {
            if (cur is AbstractContainer) {
                if (cur.childrenReconcileDirty) break
                cur.childrenReconcileDirty = true
            }
            cur = cur.parent
        }
    }

    internal fun reorderChildrenInMemory(orderedChildren: List<AbstractComponent>) {
        containerChildrenLock.withLock {
            val deduped = ArrayList<AbstractComponent>(orderedChildren.size)
            for (child in orderedChildren) {
                if (deduped.none { it === child }) {
                    deduped.add(child)
                }
            }
            mutableChildren.clear()
            mutableChildren.addAll(deduped)
            childrenSnapshotCache = null
        }
        markChildrenReconcileDirty()
        markRenderCacheDirty()
    }

    fun markRenderCacheDirty() {
        renderCacheState?.markDirty()
        (parent as? AbstractContainer)?.markRenderCacheDirty()
    }

    fun prerenderToBuffer(): ImageBuffer =
        renderCache.ensurePrerenderedBuffer(this)

    open fun addChild(child: AbstractComponent, index: Int = -1) {
        runNativePeerLifecycleOnUiIfRequired {
            if (child.parent != null && child.parent !== this) {
                (child.parent as? AbstractContainer)?.removeChildPreservingNativePeer(child)
            }
            var movedExisting = false
            containerChildrenLock.withLock {
                child.parent = this
                var oldIndex = -1
                var writeIdx = 0
                for (i in mutableChildren.indices) {
                    val item = mutableChildren[i]
                    if (item === child) {
                        oldIndex = i
                    } else {
                        if (writeIdx != i) {
                            mutableChildren[writeIdx] = item
                        }
                        writeIdx++
                    }
                }
                while (mutableChildren.size > writeIdx) {
                    mutableChildren.removeAt(mutableChildren.lastIndex)
                }
                val targetIndex = if (index < 0 || index >= mutableChildren.size) mutableChildren.size else index
                mutableChildren.add(targetIndex, child)
                childrenSnapshotCache = null
                if (oldIndex >= 0 && oldIndex != targetIndex) {
                    movedExisting = true
                }
            }
            markChildrenReconcileDirty()
            markRenderCacheDirty()
            child.dispatchAncestorHierarchyChanged()
            if ((resolveActiveFactory() ?: GenericUI.activeFactory)?.isStyleSheetEngineEnabled != false) {
                val ancestorSheet = resolveEffectiveAncestorStyleSheet()
                if (ancestorSheet != null && (child.lastAppliedStyleSheet !== ancestorSheet || !child.isStyledForCurrentTheme())) {
                    child.applyStyleSheet(ancestorSheet, lastStyleSheetViewportWidthPx.takeIf { it > 0 } ?: 1280)
                }
            }
            val parentImpl = typedNative<AbstractContainerNativeImpl<*>>()
            if (parentImpl != null && !deferChildrenNativeRealization) {
                if (child.isVisible) {
                    val childImpl = child.ensureNativeImpl()
                    if (childImpl != null) {
                        if (movedExisting) {
                            containerChildrenLock.withLock {
                                attachedNativeChildrenState?.removeAll { it === childImpl }
                                attachedNativeChildrenSetState?.remove(childImpl)
                            }
                        }
                        attachRealizedChildToNative(child, childImpl)
                    }
                } else if (child.nativeImpl != null) {
                    containerChildrenLock.withLock {
                        ensureUnattachedRealizedChildrenLocked().add(child)
                        hasUnattachedRealizedChildren = true
                    }
                }
            } else if (child.nativeImpl != null) {
                containerChildrenLock.withLock {
                    ensureUnattachedRealizedChildrenLocked().add(child)
                    hasUnattachedRealizedChildren = true
                }
            }
        }
    }

    open fun removeChild(child: AbstractComponent): Boolean =
        removeChildInternal(child, detachNativePeer = true)

    /**
     * Removes [child] from this container without disposing or detaching its realized native peer.
     *
     * Intended for layout containers (such as [HybridColumnLayout] or [OverlayWindowTitleBar]) that
     * reparent long-lived child components across structural slots while retaining ownership to
     * detach peers on permanent removal or disposal.
     */
    open fun removeChildPreservingNativePeer(child: AbstractComponent): Boolean =
        removeChildInternal(child, detachNativePeer = false)

    private fun removeChildInternal(child: AbstractComponent, detachNativePeer: Boolean): Boolean {
        return runNativePeerLifecycleOnUiIfRequired {
            var removed = false
            var detachedImpl: NativeImpl<*>? = null
            containerChildrenLock.withLock {
                var writeIdx = 0
                for (i in mutableChildren.indices) {
                    val item = mutableChildren[i]
                    if (item === child) {
                        removed = true
                    } else {
                        if (writeIdx != i) {
                            mutableChildren[writeIdx] = item
                        }
                        writeIdx++
                    }
                }
                if (!removed) return@runNativePeerLifecycleOnUiIfRequired false
                while (mutableChildren.size > writeIdx) {
                    mutableChildren.removeAt(mutableChildren.lastIndex)
                }
                childrenSnapshotCache = null
                child.parent = null
                unattachedRealizedChildrenState?.let { set ->
                    set.remove(child)
                    hasUnattachedRealizedChildren = set.isNotEmpty()
                }
                detachedImpl = child.nativeImpl
                val impl = detachedImpl
                if (impl != null) {
                    attachedNativeChildrenState?.removeAll { it === impl }
                    attachedNativeChildrenSetState?.remove(impl)
                }
            }
            if (removed) {
                markChildrenReconcileDirty()
                markRenderCacheDirty()
                child.dispatchAncestorHierarchyChanged()
                val childImpl = detachedImpl
                if (childImpl != null) {
                    typedNative<AbstractContainerNativeImpl<*>>()?.removeChildNative(childImpl)
                }
                if (detachNativePeer) {
                    child.detachNativePeer()
                }
            }
            removed
        }
    }

    open fun clearChildren() {
        clearChildrenInternal(detachNativePeer = true)
    }

    /**
     * Removes all children from this container without disposing or detaching their native peers.
     *
     * Intended for layout containers that reassemble structural children across slots while
     * remaining responsible for detaching any unmounted peers on permanent removal or disposal.
     */
    open fun clearChildrenPreservingNativePeers() {
        clearChildrenInternal(detachNativePeer = false)
    }

    private fun clearChildrenInternal(detachNativePeer: Boolean) {
        runNativePeerLifecycleOnUiIfRequired {
            val removedChildren = containerChildrenLock.withLock {
                val copy = if (mutableChildren.isEmpty()) emptyList() else ArrayList(mutableChildren)
                mutableChildren.clear()
                childrenSnapshotCache = null
                clearTrackingCollectionsLocked()
                for (child in copy) {
                    child.parent = null
                }
                copy
            }
            if (removedChildren.isNotEmpty()) {
                markChildrenReconcileDirty()
                markRenderCacheDirty()
            }
            typedNative<AbstractContainerNativeImpl<*>>()?.clearChildrenNative()
            for (child in removedChildren) {
                child.dispatchAncestorHierarchyChanged()
                if (detachNativePeer) {
                    child.detachNativePeer()
                }
            }
        }
    }

    private fun computeNativeInsertionIndexLocked(child: AbstractComponent): Int {
        val attachedSet = attachedNativeChildrenSetState ?: return 0
        var precedingAttachedCount = 0
        for (sibling in mutableChildren) {
            if (sibling === child) break
            val siblingImpl = sibling.nativeImpl
            if (siblingImpl != null && siblingImpl in attachedSet) {
                precedingAttachedCount++
            }
        }
        return precedingAttachedCount
    }

    internal fun attachRealizedChildToNative(child: AbstractComponent, childImpl: NativeImpl<*>) {
        runNativePeerLifecycleOnUiIfRequired {
            val containerImpl = typedNative<AbstractContainerNativeImpl<*>>() ?: return@runNativePeerLifecycleOnUiIfRequired
            containerChildrenLock.withLock {
                if (child.parent !== this || mutableChildren.none { it === child } || !child.visibleStateOrIsVisible() || child.nativeImpl !== childImpl) return@withLock
                if (attachedContainerNativeImpl !== containerImpl) {
                    attachedNativeChildrenState?.clear()
                    attachedNativeChildrenSetState?.clear()
                    attachedContainerNativeImpl = containerImpl
                }
                unattachedRealizedChildrenState?.let { set ->
                    set.remove(child)
                    hasUnattachedRealizedChildren = set.isNotEmpty()
                }
                val attachedSet = ensureAttachedNativeChildrenSetLocked()
                if (childImpl in attachedSet) return@withLock
                val attachedList = ensureAttachedNativeChildrenLocked()
                val nativeIndex = computeNativeInsertionIndexLocked(child)
                attachedList.add(nativeIndex.coerceIn(0, attachedList.size), childImpl)
                attachedSet.add(childImpl)
                containerImpl.addChildNative(childImpl, nativeIndex)
            }
        }
    }

    private fun AbstractComponent.visibleStateOrIsVisible(): Boolean = isVisible

    internal fun reconcileVisibleChildrenNative(containerImpl: AbstractContainerNativeImpl<*>) {
        runNativePeerLifecycleOnUiIfRequired {
            if (deferChildrenNativeRealization) {
                childrenReconcileDirty = true
                return@runNativePeerLifecycleOnUiIfRequired
            }
            childrenReconcileDirty = false
            val snapshot = children
            val realizedVisible = HashMap<AbstractComponent, NativeImpl<*>>(snapshot.size)
            var anyPendingDescendant = false
            for (child in snapshot) {
                if (child.isVisible) {
                    val childImpl = child.ensureNativeImpl()
                    if (childImpl != null) {
                        realizedVisible[child] = childImpl
                        if ((child as? AbstractContainer)?.childrenReconcileDirty == true) {
                            anyPendingDescendant = true
                        }
                    } else {
                        anyPendingDescendant = true
                    }
                }
            }
            if (anyPendingDescendant) {
                childrenReconcileDirty = true
            }
            containerChildrenLock.withLock {
                if (typedNative<AbstractContainerNativeImpl<*>>() !== containerImpl) {
                    childrenReconcileDirty = true
                    return@withLock
                }
                if (attachedContainerNativeImpl !== containerImpl) {
                    attachedNativeChildrenState?.clear()
                    attachedNativeChildrenSetState?.clear()
                    attachedContainerNativeImpl = containerImpl
                }
                val liveChildren = mutableChildren
                val liveImpls = HashSet<NativeImpl<*>>(liveChildren.size)
                for (c in liveChildren) {
                    c.nativeImpl?.let { liveImpls.add(it) }
                }
                val existingAttachedList = attachedNativeChildrenState
                val existingAttachedSet = attachedNativeChildrenSetState
                if (existingAttachedList != null && existingAttachedSet != null) {
                    val staleIt = existingAttachedList.iterator()
                    while (staleIt.hasNext()) {
                        val existingImpl = staleIt.next()
                        if (existingImpl !in liveImpls) {
                            staleIt.remove()
                            existingAttachedSet.remove(existingImpl)
                            containerImpl.removeChildNative(existingImpl)
                        }
                    }
                }
                var nativeIdx = 0
                for (child in liveChildren) {
                    val currentImpl = child.nativeImpl
                    if (currentImpl != null && existingAttachedSet != null && currentImpl in existingAttachedSet) {
                        nativeIdx++
                        continue
                    }
                    val realizedImpl = realizedVisible[child] ?: continue
                    if (child.parent !== this || !child.isVisible || currentImpl !== realizedImpl) continue
                    unattachedRealizedChildrenState?.let { set ->
                        set.remove(child)
                        hasUnattachedRealizedChildren = set.isNotEmpty()
                    }
                    val attachedList = ensureAttachedNativeChildrenLocked()
                    val attachedSet = ensureAttachedNativeChildrenSetLocked()
                    val insertAt = nativeIdx.coerceIn(0, attachedList.size)
                    attachedList.add(insertAt, realizedImpl)
                    attachedSet.add(realizedImpl)
                    containerImpl.addChildNative(realizedImpl, insertAt)
                    nativeIdx++
                }
            }
        }
    }

    override fun ensureNativeImpl(): NativeImpl<*>? {
        val fastExisting = nativeImpl
        if (fastExisting != null &&
            nativeImplInitialized &&
            !childrenReconcileDirty &&
            !hasUnattachedRealizedChildren &&
            attachedContainerNativeImpl === fastExisting
        ) {
            return fastExisting
        }
        return runNativePeerLifecycleOnUiIfRequired {
            val wasAlreadyInitialized = (nativeImpl != null && nativeImplInitialized)
            val impl = super.ensureNativeImpl() ?: return@runNativePeerLifecycleOnUiIfRequired null
            if (wasAlreadyInitialized) {
                val containerImpl = impl as? AbstractContainerNativeImpl<*>
                if (containerImpl != null && (childrenReconcileDirty || hasUnattachedRealizedChildren || attachedContainerNativeImpl !== containerImpl)) {
                    reconcileVisibleChildrenNative(containerImpl)
                }
            }
            impl
        }
    }

    protected override fun onAttachNative(impl: NativeImpl<*>) {
        super.onAttachNative(impl)
        val containerImpl = impl as? AbstractContainerNativeImpl<*> ?: return
        syncOverflowPolicyToNative(containerImpl)
        onScrollListener?.let { containerImpl.setOnScroll(it) }
        reconcileVisibleChildrenNative(containerImpl)
    }

    override fun syncStateToNative() {
        super.syncStateToNative()
        val containerImpl = typedNative<AbstractContainerNativeImpl<*>>() ?: return
        syncOverflowPolicyToNative(containerImpl)
        containerImpl.setOnScroll(onScrollListener)
        reconcileVisibleChildrenNative(containerImpl)
    }

    internal override fun onComputedStyleChanged(previous: ComputedStyle?, current: ComputedStyle) {
        super.onComputedStyleChanged(previous, current)
        syncOverflowPolicyToNative()
    }

    internal override fun onAfterBootstrapChanged() {
        super.onAfterBootstrapChanged()
        syncOverflowPolicyToNative()
    }

    override var isVisible: Boolean
        get() = super.isVisible
        set(value) {
            super.isVisible = value
            val containerImpl = typedNative<AbstractContainerNativeImpl<*>>()
            if (value && containerImpl != null && (childrenReconcileDirty || hasUnattachedRealizedChildren || attachedContainerNativeImpl !== containerImpl)) {
                reconcileVisibleChildrenNative(containerImpl)
            }
        }

    /**
     * `kotlinx.html`-style unary plus operator to append inline text directly to this container.
     */
    operator fun String.unaryPlus(): Text {
        val textNode = Text(this, paragraph = false)
        addChild(textNode)
        return textNode
    }

    /**
     * `kotlinx.html`-style unary plus operator to append an existing [AbstractComponent] to this container.
     */
    operator fun <T : AbstractComponent> T.unaryPlus(): T {
        addChild(this)
        return this
    }

    internal override fun detachNativePeer() {
        runNativePeerLifecycleOnUiIfRequired {
            val snapshot = containerChildrenLock.withLock {
                clearTrackingCollectionsLocked()
                attachedContainerNativeImpl = null
                childrenReconcileDirty = true
                if (mutableChildren.isEmpty()) {
                    emptyList()
                } else {
                    childrenSnapshotCache ?: ArrayList(mutableChildren).also { childrenSnapshotCache = it }
                }
            }
            for (child in snapshot) {
                child.detachNativePeer()
            }
            super.detachNativePeer()
        }
    }

    override fun dispose() {
        runNativePeerLifecycleOnUiIfRequired {
            val current: List<AbstractComponent> = containerChildrenLock.withLock {
                val snapshot = if (mutableChildren.isEmpty()) emptyList() else ArrayList(mutableChildren)
                mutableChildren.clear()
                childrenSnapshotCache = null
                clearTrackingCollectionsLocked()
                attachedContainerNativeImpl = null
                childrenReconcileDirty = true
                snapshot
            }
            for (child in current) {
                child.dispose()
            }
            super.dispose()
        }
    }
}
