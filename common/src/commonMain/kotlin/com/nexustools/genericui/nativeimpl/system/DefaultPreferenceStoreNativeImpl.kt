package com.nexustools.genericui.nativeimpl.system

import com.nexustools.genericui.component.system.PreferenceChangeListener
import com.nexustools.knode.codecs.BinaryJson
import com.nexustools.knode.codecs.BinaryValue

/**
 * Cross-platform in-memory fallback implementation of [PreferenceStoreNativeImpl] that stores each
 * preference key as a [BinaryJson]-encoded [ByteArray] and dispatches [PreferenceChangeListener] events.
 */
class DefaultPreferenceStoreNativeImpl(
    override val appName: String = "GenericUI"
) : PreferenceStoreNativeImpl {

    override val storageLocationDescription: String = "memory://$appName"
    override val usesNativeChangeListener: Boolean = true

    override var isDisposed: Boolean = false
        private set

    private val entries: LinkedHashMap<String, ByteArray> = sharedEntriesForApp(appName)
    private val listeners = mutableListOf<PreferenceChangeListener>()

    override fun writeValue(key: String, value: BinaryValue) {
        if (value.isNull) {
            remove(key)
            return
        }
        entries[key] = BinaryJson.encodeValue(value)
        notifyListeners(key, value.toPlainValue())
    }

    override fun readValue(key: String): BinaryValue? {
        val bytes = entries[key] ?: return null
        return BinaryJson.decodeValueOrNull(bytes)
    }

    override fun contains(key: String): Boolean = entries.containsKey(key)

    override fun keys(): Set<String> = LinkedHashSet(entries.keys)

    override fun remove(key: String) {
        if (entries.remove(key) != null) {
            notifyListeners(key, null)
        }
    }

    override fun clear() {
        if (entries.isNotEmpty()) {
            entries.clear()
            notifyListeners(null, null)
        }
    }

    override fun flush(): Boolean = !isDisposed

    override fun addChangeListener(listener: PreferenceChangeListener) {
        if (listener !in listeners) {
            listeners.add(listener)
        }
    }

    override fun removeChangeListener(listener: PreferenceChangeListener) {
        listeners.remove(listener)
    }

    override fun dispose() {
        isDisposed = true
        listeners.clear()
    }

    private fun notifyListeners(key: String?, newValue: Any?) {
        val snapshot = listeners.toList()
        for (listener in snapshot) {
            listener.onPreferenceChanged(appName, key, newValue)
        }
    }

    companion object {
        private val storesByApp = LinkedHashMap<String, LinkedHashMap<String, ByteArray>>()

        fun sharedEntriesForApp(appName: String): LinkedHashMap<String, ByteArray> =
            storesByApp.getOrPut(appName) { LinkedHashMap() }
    }
}
