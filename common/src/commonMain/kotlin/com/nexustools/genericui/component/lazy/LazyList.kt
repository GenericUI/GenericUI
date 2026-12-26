package com.nexustools.genericui.component.lazy

import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.enums.ui.Orientation
import com.nexustools.genericui.geometry.EdgeInsets
import com.nexustools.genericui.nativeimpl.lazy.LazyListNativeImpl
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.genericui.threading.PlatformReentrantLock
import com.nexustools.genericui.threading.withLock

/**
 * True virtualized lazy list component ([Orientation.VERTICAL] or [Orientation.HORIZONTAL]).
 *
 * Guarantees genuine lazy loading and unloading across all 8 platforms:
 * - Only items within the active visible viewport window (`[firstActiveIndex .. lastActiveIndex]`)
 *   are materialized, bound (`onBindViewHolder` / `onLoadItem`), and attached.
 * - As soon as an item scrolls out of the visible viewport window, it is unbound (`onUnbindViewHolder` /
 *   `onUnloadItem`), its native widget is detached/recycled into [viewHolderPool], and memory is reclaimed.
 */
open class LazyList(
    orientation: Orientation = Orientation.VERTICAL,
    var estimatedItemExtentPx: Float = 56f,
    overscanItems: Int = 3
) : AbstractContainer() {
    init {
        htmlTag = "genericui:lazylist"
    }

    var orientation: Orientation = orientation
        set(value) {
            field = value
            writeToNativeUi<LazyListNativeImpl<*>> { it.setOrientation(value) }
        }

    var scrollContentInsets: EdgeInsets = EdgeInsets.ZERO
        set(value) {
            if (field == value) return
            field = value
            runOnNativeUi { impl ->
                (impl as? LazyListNativeImpl<*>)?.setScrollContentInsets(value)
            }
        }

    val viewHolderPool: ViewHolderPool = ViewHolderPool()
    val viewportTracker: LazyViewportTracker = LazyViewportTracker(overscanItems)

    private val lazyStateLock: PlatformReentrantLock = PlatformReentrantLock()
    private val measuredExtentsLock: PlatformReentrantLock = PlatformReentrantLock()
    private val activeHolders = linkedMapOf<Int, ViewHolder>()
    private val activeKeyByIndex = linkedMapOf<Int, Any>()
    private val cachedItemHolders = linkedMapOf<Int, ViewHolder>()
    private val measuredItemExtentsPx = HashMap<Int, Float>()
    private var currentItemKeys: List<Any>? = null
    private var isRefreshingViewport: Boolean = false
    private var lastSyncedImpl: LazyListNativeImpl<*>? = null
    private var lastSyncedItemCount: Int = -1

    internal val needsViewportSync: Boolean
        get() = lazyStateLock.withLock {
            val total = adapter?.getItemCount() ?: totalItemCount
            total > 0 && (activeHolders.isEmpty() || nativeImpl == null || nativeImpl !== lastSyncedImpl)
        }

    var adapter: LazyAdapter<ViewHolder>? = null
        set(value) {
            lazyStateLock.withLock {
                field?.unregisterDataSetObserver(adapterObserver)
                unloadAllVisibleItems()
                clearCachedItemHolders()
                measuredExtentsLock.withLock {
                    measuredItemExtentsPx.clear()
                }
                lastSyncedItemCount = -1
                field = value
                value?.registerDataSetObserver(adapterObserver)
                refreshLazyViewport()
            }
        }

    @kotlin.concurrent.Volatile
    var totalItemCount: Int = 0
        private set
    private var itemBuilder: ((index: Int) -> AbstractComponent)? = null
    private var itemUnloader: ((index: Int, component: AbstractComponent) -> Unit)? = null

    var scrollOffsetPx: Float = 0f
        private set

    var viewportExtentPx: Float = 840f
        private set

    internal var pendingScrollIndex: Int? = null
    internal var pendingScrollAnchorOffsetPx: Float? = null

    var activeViewportWindow: LazyViewportWindow = LazyViewportWindow.EMPTY
        private set

    val loadedItemIndices: Set<Int>
        get() = lazyStateLock.withLock { activeHolders.keys.toSet() }

    val loadedItemCount: Int
        get() = lazyStateLock.withLock {
            if (activeHolders.isEmpty() && (adapter?.getItemCount() ?: totalItemCount) > 0 && !isRefreshingViewport) {
                refreshLazyViewport()
            }
            activeHolders.size
        }

    private val adapterObserver: () -> Unit = {
        refreshLazyViewport()
    }

    private fun clearCachedItemHolders() {
        val snapshot = ArrayList(cachedItemHolders.values)
        cachedItemHolders.clear()
        for (holder in snapshot) {
            holder.itemView.dispose()
        }
    }

    /**
     * Configures the lazy list using a declarative item count and builder/unloader callbacks.
     */
    fun setItems(
        count: Int,
        onLoadItem: (index: Int) -> AbstractComponent,
        onUnloadItem: ((index: Int, component: AbstractComponent) -> Unit)? = null,
        initialScrollIndex: Int? = null
    ): LazyList = apply {
        lazyStateLock.withLock {
            if (count <= 0 &&
                totalItemCount == 0 &&
                activeHolders.isEmpty() &&
                cachedItemHolders.isEmpty() &&
                currentItemKeys == null
            ) {
                this.totalItemCount = 0
                this.itemBuilder = onLoadItem
                this.itemUnloader = onUnloadItem
                return@withLock
            }
            isRefreshingViewport = false
            unloadAllVisibleItems()
            clearCachedItemHolders()
            measuredExtentsLock.withLock {
                measuredItemExtentsPx.clear()
            }
            currentItemKeys = null
            activeKeyByIndex.clear()
            lastSyncedItemCount = -1
            this.totalItemCount = count.coerceAtLeast(0)
            this.itemBuilder = onLoadItem
            this.itemUnloader = onUnloadItem
            if (initialScrollIndex != null && initialScrollIndex >= 0) {
                scrollToIndex(initialScrollIndex)
            } else {
                pendingScrollIndex = null
                pendingScrollAnchorOffsetPx = null
                scrollOffsetPx = 0f
                refreshLazyViewport()
            }
        }
    }

    /**
     * Incrementally reconciles the lazy list against [keys], keeping already-mounted components
     * and native views in place for unchanged keys (zero destroy/recreate flicker), inserting only
     * newly added keys, and removing only keys that disappeared.
     */
    fun updateItems(
        keys: List<Any>,
        onLoadItem: (index: Int) -> AbstractComponent,
        onUpdateItem: ((index: Int, existing: AbstractComponent) -> Unit)? = null,
        onUnloadItem: ((index: Int, component: AbstractComponent) -> Unit)? = null
    ): LazyList = apply {
        lazyStateLock.withLock {
            isRefreshingViewport = false
            val previousKeys = currentItemKeys
            if (previousKeys == null && activeHolders.isNotEmpty()) {
                unloadAllVisibleItems()
            }
            clearCachedItemHolders()

            val newIndexByKey = HashMap<Any, Int>(keys.size * 2)
            for (i in keys.indices) {
                newIndexByKey[keys[i]] = i
            }

            val remappedHolders = linkedMapOf<Int, ViewHolder>()
            val remappedKeys = linkedMapOf<Int, Any>()
            var structureChanged = previousKeys == null || previousKeys != keys

            val existingEntries = activeHolders.entries.map { it.key to it.value }
            activeHolders.clear()
            val prevKeyMap = HashMap(activeKeyByIndex)
            activeKeyByIndex.clear()

            for ((oldIdx, holder) in existingEntries) {
                val oldKey = prevKeyMap[oldIdx]
                val newIdx = if (oldKey != null) newIndexByKey[oldKey] else null
                if (newIdx != null && !remappedHolders.containsKey(newIdx)) {
                    holder.boundPosition = newIdx
                    holder.itemView.setAttribute("data-lazy-index", newIdx.toString())
                    remappedHolders[newIdx] = holder
                    remappedKeys[newIdx] = oldKey!!
                } else {
                    structureChanged = true
                    itemUnloader?.invoke(oldIdx, holder.itemView)
                    removeChild(holder.itemView)
                    holder.itemView.dispose()
                }
            }

            val sortedRemapped = remappedHolders.entries.sortedBy { it.key }
            measuredExtentsLock.withLock {
                val remappedMeasuredExtents = HashMap<Int, Float>(measuredItemExtentsPx.size)
                for ((oldIdx, _) in existingEntries) {
                    val oldKey = prevKeyMap[oldIdx] ?: continue
                    val newIdx = newIndexByKey[oldKey] ?: continue
                    val ext = measuredItemExtentsPx[oldIdx]
                    if (ext != null && ext > 0.5f) {
                        remappedMeasuredExtents[newIdx] = ext
                    }
                }
                measuredItemExtentsPx.clear()
                measuredItemExtentsPx.putAll(remappedMeasuredExtents)
            }
            for ((newIdx, holder) in sortedRemapped) {
                activeHolders[newIdx] = holder
                remappedKeys[newIdx]?.let { activeKeyByIndex[newIdx] = it }
            }
            if (sortedRemapped.size > 1) {
                val expectedViews = sortedRemapped.map { it.value.itemView }
                val currentChildren = children
                val needsReorder = currentChildren.size != expectedViews.size ||
                    expectedViews.indices.any { idx -> currentChildren[idx] !== expectedViews[idx] }
                if (needsReorder) {
                    reorderChildrenInMemory(expectedViews)
                    structureChanged = true
                }
            }

            this.totalItemCount = keys.size
            this.itemBuilder = onLoadItem
            this.itemUnloader = onUnloadItem
            this.currentItemKeys = keys.toList()

            for ((newIdx, holder) in sortedRemapped) {
                onUpdateItem?.invoke(newIdx, holder.itemView)
            }

            if (structureChanged) {
                lastSyncedItemCount = -1
            }
            refreshLazyViewport()
        }
    }

    internal fun recordMeasuredItemExtent(index: Int, extentPx: Float) {
        if (!extentPx.isFinite() || extentPx <= 1f || index < 0) return
        val total = adapter?.getItemCount() ?: totalItemCount
        if (index < total) {
            measuredExtentsLock.withLock {
                measuredItemExtentsPx[index] = extentPx
            }
        }
    }

    private fun computeOffsetUpToIndex(indexExclusive: Int): Float {
        if (indexExclusive <= 0) return 0f
        return measuredExtentsLock.withLock {
            if (measuredItemExtentsPx.isEmpty()) {
                return@withLock indexExclusive * estimatedItemExtentPx
            }
            var sum = 0f
            for (i in 0 until indexExclusive) {
                sum += measuredItemExtentsPx[i]?.takeIf { it > 0.5f && it.isFinite() } ?: estimatedItemExtentPx
            }
            sum
        }
    }

    /**
     * Updates the current scroll position and viewport size, immediately unloading items that scrolled
     * out of view and loading items that entered the visible viewport window.
     */
    fun onViewportChanged(scrollOffsetPx: Float, viewportExtentPx: Float): LazyViewportWindow = lazyStateLock.withLock {
        val clampedScroll = scrollOffsetPx.coerceAtLeast(0f)
        val clampedExtent = viewportExtentPx.coerceAtLeast(1f)
        val pending = pendingScrollIndex
        val expectedAnchorOffset = pendingScrollAnchorOffsetPx
        val isPendingScrollSync = pending != null && (
            clampedScroll == 0f ||
                (expectedAnchorOffset != null && kotlin.math.abs(clampedScroll - expectedAnchorOffset) <= 4f)
            )
        if (isPendingScrollSync) {
            pendingScrollIndex = null
            pendingScrollAnchorOffsetPx = null
            val total = adapter?.getItemCount() ?: totalItemCount
            val targetIdx = if (total > 0) pending!!.coerceIn(0, total - 1) else pending!!.coerceAtLeast(0)
            val contextIdx = (targetIdx - 1).coerceAtLeast(0)
            val anchoredOffset = computeOffsetUpToIndex(contextIdx).coerceAtLeast(0f)
            this.scrollOffsetPx = anchoredOffset
            this.viewportExtentPx = clampedExtent
            val window = refreshLazyViewport()
            writeToNativeUi<LazyListNativeImpl<*>> { it.scrollToIndex(targetIdx) }
            return@withLock window
        }
        if (clampedScroll > 0f) {
            pendingScrollIndex = null
            pendingScrollAnchorOffsetPx = null
        }
        this.scrollOffsetPx = clampedScroll
        this.viewportExtentPx = clampedExtent
        val impl = typedNative<LazyListNativeImpl<*>>()
        impl?.beginViewportScrollScope()
        if (impl != null) {
            GenericUiThreading.runOnUi { (nativeImpl as? LazyListNativeImpl<*>)?.beginViewportScrollScope() }
        }
        return@withLock try {
            refreshLazyViewport()
        } finally {
            if (impl != null) {
                GenericUiThreading.runOnUi { (nativeImpl as? LazyListNativeImpl<*>)?.endViewportScrollScope() }
            }
            impl?.endViewportScrollScope()
        }
    }

    fun scrollToIndex(index: Int) {
        lazyStateLock.withLock {
            val total = adapter?.getItemCount() ?: totalItemCount
            val targetIdx = if (total > 0) index.coerceIn(0, total - 1) else index.coerceAtLeast(0)
            val contextIdx = (targetIdx - 1).coerceAtLeast(0)
            val targetOffset = computeOffsetUpToIndex(contextIdx).coerceAtLeast(0f)
            pendingScrollIndex = targetIdx
            pendingScrollAnchorOffsetPx = targetOffset
            this.scrollOffsetPx = targetOffset
            refreshLazyViewport()
            writeToNativeUi<LazyListNativeImpl<*>> { it.scrollToIndex(targetIdx) }
        }
    }

    fun refreshLazyViewport(): LazyViewportWindow = lazyStateLock.withLock {
        if (isRefreshingViewport) return@withLock activeViewportWindow
        isRefreshingViewport = true
        try {
            val total = adapter?.getItemCount() ?: totalItemCount
            val prevWindow = activeViewportWindow
            var mutatedHolders = false
            val measuredSnapshot = measuredExtentsLock.withLock {
                if (measuredItemExtentsPx.isEmpty()) emptyMap() else HashMap(measuredItemExtentsPx)
            }
            val window = viewportTracker.updateViewport(
                scrollOffsetPx = scrollOffsetPx,
                viewportExtentPx = viewportExtentPx,
                estimatedItemExtentPx = estimatedItemExtentPx,
                totalItems = total,
                columns = 1,
                onUnloadIndex = { idx ->
                    unloadItemAtIndex(idx)
                    mutatedHolders = true
                },
                onLoadIndex = { idx ->
                    loadItemAtIndex(idx)
                    mutatedHolders = true
                },
                measuredItemExtentsPx = measuredSnapshot
            )
            activeViewportWindow = window
            if (total > 0 && window.activeCount > 0 && activeHolders.size < window.activeCount) {
                for (idx in window.firstActiveIndex..window.lastActiveIndex) {
                    if (!activeHolders.containsKey(idx)) {
                        loadItemAtIndex(idx)
                        mutatedHolders = true
                    }
                }
            }

            // Ensure activeHolders remain ordered by ascending item index without detaching/re-attaching
            // already-mounted child views (which would cause DOM churn and scroll jumps on :web).
            if (activeHolders.size > 1) {
                val entrySnapshot = activeHolders.entries.map { it.key to it.value }
                val sortedEntries = entrySnapshot.sortedBy { it.first }
                var orderChanged = false
                var idx = 0
                for ((key, _) in entrySnapshot) {
                    if (idx >= sortedEntries.size || key != sortedEntries[idx].first) {
                        orderChanged = true
                        break
                    }
                    idx++
                }
                if (orderChanged) {
                    mutatedHolders = true
                    activeHolders.clear()
                    for ((k, v) in sortedEntries) {
                        activeHolders[k] = v
                    }
                    reorderChildrenInMemory(sortedEntries.map { it.second.itemView })
                }
            }

            val impl = typedNative<LazyListNativeImpl<*>>()
            if (impl != null) {
                impl.setEstimatedItemExtent(estimatedItemExtentPx, viewportTracker.overscanItems)
                impl.updateViewportMetrics(
                    scrollOffsetPx = scrollOffsetPx,
                    viewportExtentPx = viewportExtentPx,
                    firstActiveIndex = window.firstActiveIndex,
                    lastActiveIndex = window.lastActiveIndex,
                    leadingSpacerPx = window.leadingSpacerPx,
                    trailingSpacerPx = window.trailingSpacerPx,
                    totalContentExtentPx = window.totalContentExtentPx
                )
                val needsItemSync = impl !== lastSyncedImpl ||
                    total != lastSyncedItemCount ||
                    prevWindow.firstActiveIndex != window.firstActiveIndex ||
                    prevWindow.lastActiveIndex != window.lastActiveIndex ||
                    mutatedHolders
                if (needsItemSync) {
                    impl.setItemCount(total) { index ->
                        val holder = activeHolders[index] ?: bindHolderForIndex(index)
                        holder.itemView.ensureNativeImpl()
                            ?: (resolveActiveFactory() ?: com.nexustools.genericui.core.GenericUI.activeFactory)!!.createContainer("lazy-item")
                    }
                    lastSyncedImpl = impl
                    lastSyncedItemCount = total
                }
                if (scrollOffsetPx == 0f && adapter == null && itemUnloader == null && cachedItemHolders.isEmpty() && total > window.lastActiveIndex + 1) {
                    val prewarmEnd = minOf(total - 1, window.lastActiveIndex + 28)
                    prewarmOverscanHolders(window.lastActiveIndex + 1, prewarmEnd)
                }
            }
            return@withLock window
        } finally {
            isRefreshingViewport = false
        }
    }

    private fun resolveActiveItemCascadeSheet(): com.nexustools.genericui.style.css.CssStyleSheet? {
        if (!isVisible || (nativeImpl == null && resolveActiveFactory() == null)) {
            return null
        }
        if ((resolveActiveFactory() ?: com.nexustools.genericui.core.GenericUI.activeFactory)?.isStyleSheetEngineEnabled == false) {
            return null
        }
        return resolveEffectiveAncestorStyleSheet() ?: Application.current?.buildCombinedActiveStyleSheet()
    }

    protected override fun propagateInheritedFocusableToExtraChildren(ancestorAllowsFocus: Boolean) {
        val cachedSnapshot = lazyStateLock.withLock {
            ArrayList(cachedItemHolders.values)
        }
        for (holder in cachedSnapshot) {
            holder.itemView.updateInheritedFocusable(ancestorAllowsFocus)
        }
    }

    private fun prewarmOverscanHolders(startIdx: Int, endIdxInclusive: Int) {
        val effectiveSheet = resolveActiveItemCascadeSheet()
        val vw = lastStyleSheetViewportWidthPx
        for (index in startIdx..endIdxInclusive) {
            if (activeHolders.containsKey(index) || cachedItemHolders.containsKey(index)) continue
            val view = itemBuilder?.invoke(index) ?: continue
            val holder = ViewHolder(view, 0).also {
                it.boundPosition = index
                it.isBound = true
            }
            view.setAttribute("data-lazy-index", index.toString())
            view.parent = this
            view.recomputeInheritedFocusableFromParent()
            effectiveSheet?.applyToTree(view, vw)
            view.ensureNativeImpl()
            if (cachedItemHolders.size < 64) {
                cachedItemHolders[index] = holder
            }
        }
    }

    private fun loadItemAtIndex(index: Int) {
        if (activeHolders.containsKey(index)) return
        bindHolderForIndex(index)
    }

    private fun countActiveKeysBefore(index: Int): Int {
        var count = 0
        for (key in activeHolders.keys) {
            if (key < index) count++
        }
        return count
    }

    private fun bindHolderForIndex(index: Int): ViewHolder {
        val currentAdapter = adapter
        val cached = if (currentAdapter == null && itemUnloader == null) cachedItemHolders.remove(index) else null
        if (cached != null) {
            val insertPos = countActiveKeysBefore(index)
            activeHolders[index] = cached
            addChild(cached.itemView, insertPos)
            cached.itemView.recomputeInheritedFocusableFromParent()
            return cached
        }
        val holder = if (currentAdapter != null) {
            val viewType = currentAdapter.getItemViewType(index)
            val pooled = viewHolderPool.acquire(viewType) ?: currentAdapter.onCreateViewHolder(viewType)
            pooled.boundPosition = index
            pooled.isBound = true
            currentAdapter.onBindViewHolder(pooled, index)
            pooled
        } else {
            val view = itemBuilder?.invoke(index) ?: com.nexustools.genericui.component.layout.Box()
            ViewHolder(view, 0).also {
                it.boundPosition = index
                it.isBound = true
            }
        }
        holder.itemView.setAttribute("data-lazy-index", index.toString())
        val insertPos = countActiveKeysBefore(index)
        activeHolders[index] = holder
        currentItemKeys?.getOrNull(index)?.let { activeKeyByIndex[index] = it }
        holder.itemView.parent = this
        resolveActiveItemCascadeSheet()?.applyToTree(holder.itemView, lastStyleSheetViewportWidthPx)
        addChild(holder.itemView, insertPos)
        holder.itemView.recomputeInheritedFocusableFromParent()
        return holder
    }

    private fun unloadItemAtIndex(index: Int) {
        val holder = activeHolders.remove(index) ?: return
        activeKeyByIndex.remove(index)
        adapter?.onUnbindViewHolder(holder, index)
        itemUnloader?.invoke(index, holder.itemView)
        if (adapter != null || itemUnloader == null) {
            removeChildPreservingNativePeer(holder.itemView)
        } else {
            removeChild(holder.itemView)
        }
        if (adapter != null) {
            viewHolderPool.release(holder)
        } else if (itemUnloader == null) {
            if (cachedItemHolders.size >= 64) {
                val eldestKey = cachedItemHolders.keys.firstOrNull()
                if (eldestKey != null) {
                    cachedItemHolders.remove(eldestKey)?.itemView?.dispose()
                }
            }
            cachedItemHolders[index] = holder
        } else {
            holder.itemView.dispose()
        }
    }

    fun unloadAllVisibleItems() {
        lazyStateLock.withLock {
            lastSyncedItemCount = -1
            viewportTracker.unloadAll { idx -> unloadItemAtIndex(idx) }
            val remaining = activeHolders.keys.toList()
            for (idx in remaining) {
                unloadItemAtIndex(idx)
            }
        }
    }

    protected override fun createNativeImpl(factory: NativeFactory): LazyListNativeImpl<*> =
        factory.createLazyList()

    protected override fun onAttachNative(impl: com.nexustools.genericui.core.NativeImpl<*>) {
        super.onAttachNative(impl)
        lazyStateLock.withLock {
            if ((adapter?.getItemCount() ?: totalItemCount) > 0 && impl !== lastSyncedImpl) {
                refreshLazyViewport()
            }
        }
    }

    override fun resolveActiveFactory(): NativeFactory? {
        if (!isVisible) return null
        return super.resolveActiveFactory()
            ?: if (nativeImpl != null) com.nexustools.genericui.core.GenericUI.activeFactory else null
    }

    override fun ensureNativeImpl(): com.nexustools.genericui.core.NativeImpl<*>? {
        val wasAlreadyCreated = (nativeImpl != null)
        val impl = super.ensureNativeImpl() ?: return null
        lazyStateLock.withLock {
            if (wasAlreadyCreated && activeHolders.isEmpty() && (adapter?.getItemCount() ?: totalItemCount) > 0) {
                refreshLazyViewport()
            }
            val pending = pendingScrollIndex
            if (pending != null) {
                val total = adapter?.getItemCount() ?: totalItemCount
                val targetIdx = if (total > 0) pending.coerceIn(0, total - 1) else pending.coerceAtLeast(0)
                (impl as? LazyListNativeImpl<*>)?.scrollToIndex(targetIdx)
            }
        }
        return impl
    }

    override fun syncStateToNative() {
        super.syncStateToNative()
        val impl = typedNative<LazyListNativeImpl<*>>() ?: return
        lazyStateLock.withLock {
            lastSyncedItemCount = -1
            impl.setOrientation(orientation)
            impl.setScrollContentInsets(scrollContentInsets)
            impl.setEstimatedItemExtent(estimatedItemExtentPx, viewportTracker.overscanItems)
            impl.setOnItemExtentMeasured { index, extentPx ->
                recordMeasuredItemExtent(index, extentPx)
            }
            impl.setOnViewportScrollChanged { scrollPx, extentPx ->
                if (GenericUI.activeFactory != null &&
                    GenericUiThreading.isSplitThreadingEnabled &&
                    !GenericUiThreading.isOnLogicThread()
                ) {
                    GenericUiThreading.postToLogic {
                        if (!isDisposed && !isRefreshingViewport) {
                            onViewportChanged(scrollPx, extentPx)
                        }
                    }
                } else if (!isRefreshingViewport) {
                    onViewportChanged(scrollPx, extentPx)
                }
            }
            refreshLazyViewport()
            val pending = pendingScrollIndex
            if (pending != null) {
                val total = adapter?.getItemCount() ?: totalItemCount
                val targetIdx = if (total > 0) pending.coerceIn(0, total - 1) else pending.coerceAtLeast(0)
                impl.scrollToIndex(targetIdx)
            }
        }
    }

    internal override fun detachNativePeer() {
        runNativePeerLifecycleOnUiIfRequired {
            val holdersToDetach = lazyStateLock.withLock {
                val out = ArrayList<ViewHolder>(activeHolders.size + cachedItemHolders.size)
                out.addAll(activeHolders.values)
                out.addAll(cachedItemHolders.values)
                out
            }
            for (holder in holdersToDetach) {
                holder.itemView.detachNativePeer()
            }
            lazyStateLock.withLock {
                viewHolderPool.detachAllNativePeers()
            }
            super.detachNativePeer()
        }
    }

    override fun dispose() {
        lazyStateLock.withLock {
            unloadAllVisibleItems()
            clearCachedItemHolders()
            viewHolderPool.clear()
        }
        super.dispose()
    }
}
