package com.pyrun.mobile

import android.content.SharedPreferences
import com.pyrun.mobile.settings.EditorSettings
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** Enough of SharedPreferences for the JVM. */
private class MemoryPreferences : SharedPreferences {
    val values = HashMap<String, Any?>()

    override fun getAll(): MutableMap<String, *> = values
    override fun getString(key: String, defValue: String?) = values[key] as String? ?: defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: MutableSet<String>?) =
        values[key] as MutableSet<String>? ?: defValues
    override fun getInt(key: String, defValue: Int) = values[key] as Int? ?: defValue
    override fun getLong(key: String, defValue: Long) = values[key] as Long? ?: defValue
    override fun getFloat(key: String, defValue: Float) = values[key] as Float? ?: defValue
    override fun getBoolean(key: String, defValue: Boolean) = values[key] as Boolean? ?: defValue
    override fun contains(key: String) = key in values
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val changes = ArrayList<() -> Unit>()
        private fun change(block: () -> Unit): SharedPreferences.Editor { changes += block; return this }
        override fun putString(key: String, value: String?) = change { values[key] = value }
        override fun putStringSet(key: String, v: MutableSet<String>?) = change { values[key] = v }
        override fun putInt(key: String, value: Int) = change { values[key] = value }
        override fun putLong(key: String, value: Long) = change { values[key] = value }
        override fun putFloat(key: String, value: Float) = change { values[key] = value }
        override fun putBoolean(key: String, value: Boolean) = change { values[key] = value }
        override fun remove(key: String) = change { values.remove(key) }
        override fun clear() = change { values.clear() }
        override fun commit(): Boolean { changes.forEach { it() }; changes.clear(); return true }
        override fun apply() { commit() }
    }
}

class EditorSettingsTest {
    private val prefs = MemoryPreferences()
    private val settings = EditorSettings(prefs)

    @Test fun `an upgraded install keeps its choices and gets the old behaviour`() {
        // What 1.1.0 stored.
        prefs.values.putAll(mapOf("theme" to 2, "font_sp" to 18, "word_wrap" to true, "intro_seen" to true))
        // The old third theme was Monokai: it is now the toggle, on its first colour set.
        assertTrue(settings.monokai)
        assertEquals("Monokai Classic", settings.lookName)
        assertEquals(18, settings.fontSp)
        assertTrue(settings.wordWrap)
        assertTrue(settings.introSeen)
        assertEquals(EditorSettings.LAYOUT_SPLIT, settings.layoutMode)
        assertFalse(settings.argsEnabled)
        assertEquals("", settings.args("default"))
        // Everything added since starts switched to the familiar behaviour.
        assertFalse(settings.tabsEnabled)
        assertTrue(settings.smartSymbols)
        assertEquals(0, settings.font)
        assertEquals(5, settings.autoSaveSeconds)
    }

    @Test fun `old light and dark choices become day and night`() {
        prefs.values["theme"] = 1
        assertEquals(EditorSettings.THEME_DAY, settings.theme)
        assertFalse(settings.monokai)
        prefs.values["theme"] = 0
        assertEquals(EditorSettings.THEME_NIGHT, settings.theme)
        assertFalse(settings.monokai)
    }

    @Test fun `a new choice of theme wins over the old stored one`() {
        prefs.values["theme"] = 2
        settings.monokai = false
        settings.theme = 3
        assertEquals("Greenish", settings.lookName)
    }

    @Test fun `monokai keeps the chosen theme for later`() {
        settings.theme = 4
        settings.monokai = true
        settings.monokaiVariant = 3
        assertEquals("Monokai Dark Soda", settings.lookName)
        settings.monokai = false
        assertEquals("Reddish", settings.lookName)
    }

    @Test fun `stored numbers that are out of range are tolerated`() {
        prefs.values.putAll(mapOf("look_theme" to 99, "monokai_variant" to -4, "auto_save_choice" to 7))
        assertEquals("Reddish", settings.lookName)
        assertEquals(10, settings.autoSaveSeconds)
        settings.monokai = true
        assertEquals("Monokai Classic", settings.lookName)
    }

    @Test fun `new choices persist`() {
        settings.layoutMode = EditorSettings.LAYOUT_FLIP
        settings.argsEnabled = true
        val again = EditorSettings(prefs)
        assertEquals(EditorSettings.LAYOUT_FLIP, again.layoutMode)
        assertTrue(again.argsEnabled)
    }

    @Test fun `arguments belong to their project and follow a rename`() {
        settings.setArgs("a", "1 2")
        settings.setArgs("b", "x")
        settings.renameArgs("a", "c")
        assertEquals("", settings.args("a"))
        assertEquals("1 2", settings.args("c"))
        assertEquals("x", settings.args("b"))
        settings.setArgs("c", "")
        assertFalse(prefs.contains("args/c"))
    }

    @Test fun `reset forgets everything`() {
        settings.theme = 1
        settings.setArgs("a", "1")
        settings.reset()
        assertTrue(prefs.values.isEmpty())
        assertEquals(EditorSettings.THEME_NIGHT, settings.theme)
        assertFalse(settings.monokai)
    }
}
