package com.pyrun.mobile.settings

import android.content.SharedPreferences
import com.pyrun.mobile.R
import kotlin.reflect.KProperty

/** User preferences, stored next to the current project/file in the "pyrun" preferences. */
class EditorSettings(private val prefs: SharedPreferences) {

    /**
     * Index into [THEMES]. Versions up to 1.2.0 stored "theme" as 0 Dark, 1 Light, 2 Monokai; until a choice is
     * made here, that old value decides: Light becomes Day, everything else Night.
     */
    var theme: Int
        get() = prefs.getInt("look_theme", if (prefs.getInt("theme", 0) == 1) THEME_DAY else THEME_NIGHT)
            .coerceIn(THEMES.indices)
        set(value) = prefs.edit().putInt("look_theme", value).apply()
    /** While on, a [MONOKAI_VARIANTS] colour set replaces the theme. The chosen theme is kept. */
    var monokai: Boolean
        get() = prefs.getBoolean("monokai", prefs.getInt("theme", 0) == 2)
        set(value) = prefs.edit().putBoolean("monokai", value).apply()
    var monokaiVariant by int("monokai_variant", 0)
    /** Index into [FONTS]. */
    var font by int("font_family", 0)
    var highlight by bool("highlight", true)
    var autoFormat by bool("auto_format", false)
    /** Several files open at once, with a tab strip under the toolbar. */
    var tabsEnabled by bool("tabs_enabled", false)
    var smartSymbols by bool("smart_symbols", true)
    /** How often each symbol was used, see [com.pyrun.mobile.editor.SymbolOrder]. */
    var symbolCounts by string("symbol_counts", "")
    /** Index into [AUTO_SAVE_SECONDS]. */
    var autoSaveChoice by int("auto_save_choice", 1)
    var saveIndicator by bool("save_indicator", true)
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
    /** The sections of the settings screen that are expanded, comma separated. */
    var openSections by string("settings_open", "look,editor,typing")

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

    val autoSaveSeconds: Int get() = AUTO_SAVE_SECONDS[autoSaveChoice.coerceIn(AUTO_SAVE_SECONDS.indices)]

    /** The name of the colours in use, for the bug report. */
    val lookName: String
        get() = if (monokai) "Monokai ${MONOKAI_VARIANTS[variantIndex]}" else THEMES[theme]

    private val variantIndex get() = monokaiVariant.coerceIn(MONOKAI_VARIANTS.indices)

    /** Night is the original PyRun look and stays the default. */
    val themeStyle: Int
        get() = if (monokai) MONOKAI_STYLES[variantIndex] else THEME_STYLES[theme]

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
        val THEMES = listOf("Day", "Night", "Bluish", "Greenish", "Reddish")
        const val THEME_DAY = 0
        const val THEME_NIGHT = 1
        val MONOKAI_VARIANTS = listOf("Classic", "Monokai One", "Soda", "Dark Soda")
        val FONTS = listOf("JetBrains Mono", "Space Mono", "Share Tech Mono", "Courier Prime")
        val AUTO_SAVE_SECONDS = listOf(3, 5, 10)
        // Same order as THEMES and MONOKAI_VARIANTS.
        private val THEME_STYLES by lazy {
            intArrayOf(
                R.style.Theme_PyRun_Light, R.style.Theme_PyRun, R.style.Theme_PyRun_Bluish,
                R.style.Theme_PyRun_Greenish, R.style.Theme_PyRun_Reddish
            )
        }
        private val MONOKAI_STYLES by lazy {
            intArrayOf(
                R.style.Theme_PyRun_Monokai, R.style.Theme_PyRun_MonokaiOne,
                R.style.Theme_PyRun_Soda, R.style.Theme_PyRun_DarkSoda
            )
        }
        const val LAYOUT_SPLIT = 0
        const val LAYOUT_FLIP = 1
        val LAYOUTS = listOf("Split view", "Flip view")
    }
}
