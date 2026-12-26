package com.nexustools.genericui.component.content

import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.nativeimpl.content.TableNativeImpl
import com.nexustools.genericui.threading.PlatformReentrantLock
import com.nexustools.genericui.threading.withLock

/**
 * Structured data table component (`<table class="table">`).
 */
class Table : AbstractContainer() {
    override val supportsFocus: Boolean
        get() = true

    init {
        htmlTag = "table"
    }

    private val tableStateLock = PlatformReentrantLock()
    private val _columns = mutableListOf<TableColumn>()
    val columns: List<TableColumn> get() = tableStateLock.withLock { _columns.toList() }

    private val _rows = mutableListOf<TableRow>()
    val rows: List<TableRow> get() = tableStateLock.withLock { _rows.toList() }

    private var columnWeightsState: FloatArray = FloatArray(0)
    val columnWeights: FloatArray
        @kotlin.jvm.JvmName("obtainColumnWeights")
        get() = columnWeightsState.copyOf()

    var isStriped: Boolean = true
        set(value) {
            field = value
            writeToNativeUi<TableNativeImpl<*>> { it.setStriped(value) }
        }

    var isHoverable: Boolean = true
        set(value) {
            field = value
            writeToNativeUi<TableNativeImpl<*>> { it.setHoverable(value) }
        }

    fun setColumnWeights(vararg weights: Float): Table = apply {
        val next = weights.map { it.coerceAtLeast(0.1f) }.toFloatArray()
        columnWeightsState = next
        writeToNativeUi<TableNativeImpl<*>> { it.setColumnWeights(next) }
    }

    fun getColumnWeights(): FloatArray = columnWeightsState.copyOf()

    fun setColumns(cols: List<TableColumn>): Table = apply {
        val headers = tableStateLock.withLock {
            _columns.clear()
            _columns.addAll(cols)
            _columns.map { it.headerText }
        }
        writeToNativeUi<TableNativeImpl<*>> { it.setHeaders(headers) }
    }

    fun setRows(tableRows: List<TableRow>): Table = apply {
        val rowsCopy = tableStateLock.withLock {
            _rows.clear()
            _rows.addAll(tableRows)
            _rows.map { r -> r.cells.map { it.text } }
        }
        writeToNativeUi<TableNativeImpl<*>> { it.setRows(rowsCopy) }
    }

    protected override fun createNativeImpl(factory: NativeFactory): TableNativeImpl<*> =
        factory.createTable()

    override fun syncStateToNative() {
        super.syncStateToNative()
        val impl = typedNative<TableNativeImpl<*>>() ?: return
        val (headers, rowsCopy, weights) = tableStateLock.withLock {
            Triple(
                _columns.map { it.headerText },
                _rows.map { r -> r.cells.map { it.text } },
                columnWeightsState
            )
        }
        impl.setHeaders(headers)
        impl.setRows(rowsCopy)
        impl.setStriped(isStriped)
        impl.setHoverable(isHoverable)
        if (weights.isNotEmpty()) {
            impl.setColumnWeights(weights)
        }
    }
}
