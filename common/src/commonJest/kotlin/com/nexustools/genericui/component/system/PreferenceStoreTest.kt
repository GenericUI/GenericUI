package com.nexustools.genericui.component.system

import com.nexustools.genericui.core.GenericUI
import com.nexustools.knode.codecs.BinaryValue
import com.nexustools.knode.codecs.BinarySerializableObject
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private data class EditorUserSettings(
    val theme: String,
    val fontSize: Int,
    val autoSaveIntervalMs: Long,
    val uiScale: Float,
    val hardwareAcceleration: Boolean,
    val pinnedPanels: List<String>
) : BinarySerializableObject {
    override fun toBinaryMap(): Map<String, Any?> = linkedMapOf(
        "theme" to theme,
        "fontSize" to fontSize,
        "autoSaveIntervalMs" to autoSaveIntervalMs,
        "uiScale" to uiScale,
        "hardwareAcceleration" to hardwareAcceleration,
        "pinnedPanels" to pinnedPanels
    )

    override fun fromBinaryFields(fields: Map<String, BinaryValue>): Any = EditorUserSettings(
        theme = fields["theme"]?.asString() ?: theme,
        fontSize = fields["fontSize"]?.asInt(fontSize) ?: fontSize,
        autoSaveIntervalMs = fields["autoSaveIntervalMs"]?.asLong(autoSaveIntervalMs) ?: autoSaveIntervalMs,
        uiScale = fields["uiScale"]?.asFloat(uiScale) ?: uiScale,
        hardwareAcceleration = fields["hardwareAcceleration"]?.asBoolean(hardwareAcceleration) ?: hardwareAcceleration,
        pinnedPanels = fields["pinnedPanels"]?.arrayElements?.mapNotNull { it.asString() } ?: pinnedPanels
    )
}

@JestSuite
val preferenceStoreSuite: JestSuiteNode = jestSuite("PreferenceStoreTest") {

    it("PreferenceStore saves and loads objects primitives and notifies listeners") {

        val previousAppName = GenericUI.applicationName
        try {
            GenericUI.applicationName = "TestStudioApp"
        val store = PreferenceStore.open()
        expect(store.appName).toEqual("TestStudioApp")
        expect(store.usesNativeChangeListener).toBe(true)

        val events = mutableListOf<Triple<String, String?, Any?>>()
        val listener = PreferenceChangeListener { storeName, key, newValue ->
            events.add(Triple(storeName, key, newValue))
        }
        store.addChangeListener(listener)

        val settings = EditorUserSettings(
            theme = "dark-tokyo",
            fontSize = 15,
            autoSaveIntervalMs = 30_000L,
            uiScale = 1.25f,
            hardwareAcceleration = true,
            pinnedPanels = listOf("layers", "timeline", "inspector")
        )
        store.put("editor_settings", settings)
        expect(store.contains("editor_settings")).toBe(true)

        val loaded = store.getOrDefault(
            "editor_settings",
            EditorUserSettings("light", 12, 5000L, 1.0f, false, emptyList())
        )
        expect(loaded).toEqual(settings)

        store.edit {
            putString("username", "taylor")
            putInt("launch_count", 17)
            putLong("last_opened", 1700000000000L)
            putFloat("master_volume", 0.85f)
            putDouble("zoom_ratio", 1.75)
            putBoolean("first_run_completed", true)
            putStringSet("recent_workspaces", linkedSetOf("/work/a", "/work/b"))
        }

        expect(store.getString("username")).toEqual("taylor")
        expect(store.getInt("launch_count")).toEqual(17)
        expect(store.getLong("last_opened")).toEqual(1700000000000L)
        expect(kotlin.math.abs(store.getFloat("master_volume") - 0.85f) < 1e-6f).toBe(true)
        expect(store.getDouble("zoom_ratio")).toEqual(1.75)
        expect(store.getBoolean("first_run_completed")).toBe(true)
        expect(store.getStringSet("recent_workspaces")).toEqual(setOf("/work/a", "/work/b"))

        store.remove("username")
        expect(store.contains("username")).toBe(false)
        expect(store.getString("username")).toBeNull()

        store.clear()
        expect(store.keys().isEmpty()).toBe(true)
        expect(events.isNotEmpty()).toBe(true)
        expect(events.last().second).toEqual(null)

        store.removeChangeListener(listener)
        store.dispose()
        expect(store.isDisposed).toBe(true)
        } finally {
            GenericUI.applicationName = previousAppName
        }

    }
}
