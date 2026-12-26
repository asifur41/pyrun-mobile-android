package com.pyrun.mobile.settings

import android.content.SharedPreferences
import com.pyrun.mobile.R
import kotlin.reflect.KProperty

/** User preferences, stored next to the current project/file in the "pyrun" preferences. */
class EditorSettings(private val prefs: SharedPreferences) {

    var theme by int("theme", 0)
    var fontSp by int("font_sp", 14)
    var lineNumbers by bool("line_numbers", true)
    var wordWrap by bool("word_wrap", false)
    var autoIndent by bool("auto_indent", true)
    var autoPair by bool("auto_pair", true)
    var symbolBar by bool("symbol_bar", true)
    var suggestions by bool("suggestions", true)
    var autoSave by bool("auto_save", true)
    var introSeen by bool("intro_seen", false)
    /** Share of the work area taken by the console, in percent. */
    var consolePercent by int("console_percent", 38)
    var openTabs by string("open_tabs", "")
    /** [LAYOUT_SPLIT] (the default, and how PyRun has always looked) or [LAYOUT_FLIP]. */
    var layoutMode by int("layout_mode", LAYOUT_SPLIT)
    var argsEnabled by bool("args_enabled", false)
    /** The sections of the settings dialog that are expanded, comma separated. */
    var openSections by string("settings_open", "look,editor")

    /** The text of the arguments box, kept per project. */
    fun args(project: String): String = prefs.getString(argsKey(project), "") ?: ""

    fun setArgs(project: String, value: String) {
        val edit = prefs.edit()
        if (value.isEmpty()) edit.remove(argsKey(project)) else edit.putString(argsKey(project), value)
        edit.apply()
    }

    fun renameArgs(old: String, new: String) {
        val value = args(old)
        setArgs(old, "")
        setArgs(new, value)
    }

    /** Forgets every setting, including the open project and tabs. Returns once it is on disk. */
    fun reset() {
        prefs.edit().clear().commit()
    }

    private fun argsKey(project: String) = "args/$project"

    /** Dark is the original PyRun look and stays the default. */
    val themeStyle: Int
        get() = when (theme) {
            1 -> R.style.Theme_PyRun_Light
            2 -> R.style.Theme_PyRun_Monokai
            else -> R.style.Theme_PyRun
        }

    private class Pref<T>(private val read: () -> T, private val write: (T) -> Unit) {
        operator fun getValue(owner: Any?, property: KProperty<*>): T = read()
        operator fun setValue(owner: Any?, property: KProperty<*>, value: T) = write(value)
    }

    private fun int(key: String, default: Int) =
        Pref({ prefs.getInt(key, default) }, { prefs.edit().putInt(key, it).apply() })

    private fun bool(key: String, default: Boolean) =
        Pref({ prefs.getBoolean(key, default) }, { prefs.edit().putBoolean(key, it).apply() })

    private fun string(key: String, default: String) =
        Pref({ prefs.getString(key, default) ?: default }, { prefs.edit().putString(key, it).apply() })

    companion object {
        val THEMES = listOf("Dark", "Light", "Monokai")
        const val LAYOUT_SPLIT = 0
        const val LAYOUT_FLIP = 1
        val LAYOUTS = listOf("Split view", "Flip view")
    }
}
