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
    }
}
