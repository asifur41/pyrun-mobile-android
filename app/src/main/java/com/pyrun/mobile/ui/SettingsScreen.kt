package com.pyrun.mobile.ui

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.view.OneShotPreDrawListener
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.pyrun.mobile.R
import com.pyrun.mobile.databinding.DialogSettingsBinding
import com.pyrun.mobile.databinding.SettingsLayoutRowBinding
import com.pyrun.mobile.editor.CodeEditorView
import com.pyrun.mobile.settings.EditorSettings
import com.pyrun.mobile.support.Links
import com.pyrun.mobile.support.Support
import com.pyrun.mobile.utils.themeColor

/**
 * Full-screen settings: folding sections, then the developer and support rows. Changes apply at once.
 *
 * The page is a view inside the editor's window, not a dialog. A change of colours rebuilds the activity, and
 * only a view that is part of the activity is there in the very first frame of the new one.
 */
class SettingsScreen(
    private val activity: ComponentActivity,
    private val settings: EditorSettings,
    private val actions: Actions
) {
    /** Things the screen asks the editor to do. */
    class Actions(
        val onChanged: () -> Unit,
        /** Calls the first function once colours may change, or the second if they are not going to. */
        val requestLookChange: (proceed: () -> Unit, refused: () -> Unit) -> Unit,
        /** Rebuild the activity with the new colours and show this page again, scrolled to the given position. */
        val onLookChanged: (Int) -> Unit,
        val onBackup: () -> Unit,
        val onImport: () -> Unit,
        val onClearTemporary: () -> Unit,
        val onDeleteAll: () -> Unit,
        val onTutorial: () -> Unit
    )

    private val context: Context = activity
    private val host: ViewGroup = activity.findViewById(android.R.id.content)
    /** The editor's whole screen, which slides out to the left as this one comes in. */
    private val behind = host.getChildAt(0) as ViewGroup
    private val behindFocus = behind.descendantFocusability
    private val b = DialogSettingsBinding.inflate(activity.layoutInflater, host, false)
    private val density = context.resources.displayMetrics.density
    private val closeOnBack = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() = close()
    }
    private val screenWidth get() = context.resources.displayMetrics.widthPixels.toFloat()
    private var closing = false

    /** [animate] is false when the screen is only coming back after a change of colours. */
    fun show(scrollTo: Int = 0, animate: Boolean = true) {
        b.settingsBack.setColorFilter(context.themeColor(R.attr.pyEditorFg))
        b.settingsBack.setOnClickListener { close() }
        render()
        // The editor stays underneath: it must not get taps, the keyboard or a screen reader while covered.
        b.root.isClickable = true
        b.root.isFocusableInTouchMode = true
        b.root.isSaveFromParentEnabled = false
        (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(host.windowToken, 0)
        behind.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        behind.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        if (animate) b.root.translationX = screenWidth
        host.addView(b.root, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        b.root.requestFocus()
        // Added after the editor's own Back handlers, so this one goes first.
        activity.onBackPressedDispatcher.addCallback(closeOnBack)
        if (animate) OneShotPreDrawListener.add(b.root) { b.root.post { move(page = 0f, under = -screenWidth) } }
        // Before the first frame is drawn, so the page does not jump after a change of colours.
        if (scrollTo > 0) OneShotPreDrawListener.add(b.root) { b.settingsScroll.scrollTo(0, scrollTo) }
    }

    private fun close() {
        if (closing) return
        closing = true
        behind.translationX = -screenWidth
        move(page = screenWidth, under = 0f) { remove() }
    }

    private fun remove() {
        closeOnBack.remove()
        b.root.animate().cancel()
        behind.animate().cancel()
        behind.translationX = 0f
        behind.descendantFocusability = behindFocus
        behind.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        host.removeView(b.root)
    }

    private fun move(page: Float, under: Float, end: () -> Unit = {}) {
        b.root.animate().translationX(page).setDuration(SLIDE_MS).setInterpolator(DecelerateInterpolator())
            .withLayer().withEndAction { end() }
        behind.animate().translationX(under).setDuration(SLIDE_MS).setInterpolator(DecelerateInterpolator())
            .withLayer()
    }

    private fun render() {
        val list = b.settingsList
        list.removeAllViews()

        section(
            list, "look", "Look & Feel",
            listOf(
                {
                    choice(
                        "Theme", if (settings.monokai) "Monokai is on" else EditorSettings.THEMES[settings.theme],
                        lockedMessage = "Turn off Monokai theme to choose a theme".takeIf { settings.monokai }
                    ) {
                        pick("Theme", EditorSettings.THEMES, settings.theme) { index ->
                            changeLook { settings.theme = index }
                        }
                    }
                },
                { fontSizeRow() },
                {
                    toggle(
                        "Monokai theme", settings.monokai,
                        "Replaces your theme with one of 4 Monokai colour sets below."
                    ) { on -> changeLook { settings.monokai = on } }
                },
                {
                    val variants = EditorSettings.MONOKAI_VARIANTS
                    val variant = settings.monokaiVariant.coerceIn(variants.indices)
                    choice(
                        "Monokai variant", if (settings.monokai) variants[variant] else "Off",
                        lockedMessage = "Turn on Monokai theme first".takeIf { !settings.monokai }
                    ) {
                        pick("Monokai variant", variants, variant) { index ->
                            changeLook { settings.monokaiVariant = index }
                        }
                    }
                },
                {
                    val font = settings.font.coerceIn(EditorSettings.FONTS.indices)
                    choice("Font family", EditorSettings.FONTS[font]) {
                        pick("Font family", EditorSettings.FONTS, font) { index ->
                            settings.font = index
                            changed()
                        }
                    }
                },
                { layoutRow() }
            )
        )

        section(
            list, "editor", "Editor",
            listOf(
                { switch("Code highlighting", settings.highlight) { settings.highlight = it } },
                { switch("Line numbers", settings.lineNumbers) { settings.lineNumbers = it } },
                { switch("Word wrap", settings.wordWrap) { settings.wordWrap = it } },
                { switch("Auto-format on Run", settings.autoFormat) { settings.autoFormat = it } },
                {
                    switch(
                        "Open several files (tabs)", settings.tabsEnabled,
                        "Shows browser-like tabs so you can switch between files."
                    ) { settings.tabsEnabled = it }
                },
                {
                    switch(
                        "Program arguments", settings.argsEnabled,
                        "Adds a box under the toolbar for values your script reads from sys.argv."
                    ) { settings.argsEnabled = it }
                }
            )
        )

        section(
            list, "typing", "Typing helpers",
            listOf(
                {
                    switch(
                        "Code snippets", settings.suggestions,
                        "Type for, while, def, main… and tap to insert a ready template. Also suggests words."
                    ) { settings.suggestions = it }
                },
                { switch("Symbol buttons", settings.symbolBar) { settings.symbolBar = it } },
                {
                    switch("Smart symbol order", settings.smartSymbols, "The symbols you use most move to the front.") {
                        settings.smartSymbols = it
                    }
                },
                {
                    action("Reset symbol order", "Go back to the normal order") {
                        settings.symbolCounts = ""
                        actions.onChanged()
                        context.toast("Symbol order reset")
                    }
                },
                { switch("Auto-indent", settings.autoIndent) { settings.autoIndent = it } },
                { switch("Close brackets and quotes", settings.autoPair) { settings.autoPair = it } }
            )
        )

        section(
            list, "saving", "Auto-save",
            listOf(
                {
                    switch(
                        "Enable auto-save", settings.autoSave,
                        "Your file is also saved when you run it, switch files or leave the app."
                    ) { settings.autoSave = it }
                },
                {
                    val names = EditorSettings.AUTO_SAVE_SECONDS.map { "$it seconds" }
                    val selected = settings.autoSaveChoice.coerceIn(names.indices)
                    choice("Auto-save interval", names[selected]) {
                        pick("Auto-save interval", names, selected) { index ->
                            settings.autoSaveChoice = index
                            changed()
                        }
                    }
                },
                { switch("Show save status under the editor", settings.saveIndicator) { settings.saveIndicator = it } }
            )
        )

        section(
            list, "data", "Storage & Backup",
            listOf(
                { action("Back up all projects", "Save every file into one ZIP") { leave(actions.onBackup) } },
                { action("Restore from backup", "Import a ZIP of projects") { leave(actions.onImport) } },
                {
                    action("Clear temporary files", "Frees space. Your code is not touched.") {
                        leave(actions.onClearTemporary)
                    }
                },
                {
                    action("Delete all app data", "Erases every file and setting. You are asked twice first.", warning = true) {
                        leave(actions.onDeleteAll)
                    }
                }
            )
        )

        section(
            list, "about", "About & Legal",
            listOf(
                { action("Open-source licenses", "Python, fonts and libraries") { showText("Open-source licenses", "licenses.txt") } },
                { action("Privacy statement", "What this app does and does not do") { showText("Privacy statement", "privacy.txt") } }
            )
        )

        header(list, "DEVELOPER")
        info(list, "Name", Links.DEVELOPER_NAME)
        info(list, "Email", Links.DEVELOPER_EMAIL)
        info(list, "Country", Links.DEVELOPER_COUNTRY)
        list.addView(action("Visit developer website", null) { Support.open(context, Links.DEVELOPER_WEBSITE) })

        val version = Support.versionName(activity)
        header(list, "SUPPORT")
        list.addView(action("Join community", "Chat with other users") { Support.open(context, Links.COMMUNITY) })
        list.addView(action("Download the latest APK", "Direct download of the newest version") {
            Support.open(context, Links.LATEST_APK)
        })
        list.addView(action("Visit GitHub releases", "Installed: $version. See what is new.") {
            Support.open(context, Links.GITHUB_RELEASES)
        })
        list.addView(action("Leave a review", "Tell others what you think of the app") { Support.open(context, Links.REVIEW) })
        list.addView(action("Report a bug", "Opens an email with a form to fill in") { Support.reportBug(context, settings) })
        list.addView(action("Donate", null) { Support.open(context, Links.DONATE) })
        list.addView(action("Replay tutorial", null) { actions.onTutorial() })
        info(list, "Version", version)
    }

    // ---------- what happens after a tap ----------

    /** Redraws after the current touch is over, keeping the scroll position. */
    private fun redraw() {
        b.settingsList.post { render() }
    }

    private fun changed() {
        actions.onChanged()
        redraw()
    }

    private fun leave(action: () -> Unit) {
        remove()
        action()
    }

    /**
     * Colours are fixed when a screen is created, so the activity is rebuilt and this page shown again. The page
     * is left in place meanwhile: closing it first would show the editor for a moment.
     */
    private fun changeLook(apply: () -> Unit) {
        actions.requestLookChange(
            {
                apply()
                actions.onLookChanged(b.settingsScroll.scrollY)
            },
            { redraw() } // puts the switch back where it was
        )
    }

    private fun pick(title: String, items: List<String>, selected: Int, onPick: (Int) -> Unit) {
        MaterialAlertDialogBuilder(context).setTitle(title)
            .setSingleChoiceItems(items.toTypedArray<CharSequence>(), selected) { open, index ->
                open.dismiss()
                if (index != selected) onPick(index)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showText(title: String, asset: String) {
        val text = activity.assets.open(asset).bufferedReader().use { it.readText() }
        MaterialAlertDialogBuilder(context).setTitle(title).setMessage(text)
            .setPositiveButton(R.string.close, null).show()
    }

    // ---------- building blocks ----------

    private fun dp(value: Int) = (value * density).toInt()

    private fun text(value: String, sp: Float, colorAttr: Int = R.attr.pyEditorFg, bold: Boolean = false) =
        TextView(context).apply {
            text = value
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            setTextColor(context.themeColor(colorAttr))
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun icon(resource: Int, colorAttr: Int = R.attr.pyAccent) = ImageView(context).apply {
        setImageResource(resource)
        setColorFilter(context.themeColor(colorAttr))
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private fun vertical() = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    private fun horizontal() = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(52)
        setPadding(dp(8), dp(6), dp(8), dp(6))
    }

    private fun clickable(view: View, click: () -> Unit) {
        val ripple = TypedValue()
        context.theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
        view.setBackgroundResource(ripple.resourceId)
        view.isFocusable = true
        view.setOnClickListener { click() }
    }

    /** A title with an optional explanation under it, filling the free width of a row. */
    private fun labels(row: LinearLayout, title: String, note: String?, titleColor: Int = R.attr.pyEditorFg) {
        val column = vertical()
        column.addView(text(title, 16f, titleColor))
        if (note != null) column.addView(text(note, 12f, R.attr.pyHint))
        row.addView(column, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    }

    /** A folding section. Closed, it still shows its first two rows. */
    private fun section(list: LinearLayout, key: String, title: String, rows: List<() -> View>) {
        val openSections = settings.openSections.split(',').filter { it.isNotEmpty() }.toSet()
        val open = key in openSections
        val folds = rows.size > PREVIEW

        val card = horizontal().apply {
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(context.themeColor(R.attr.pyCard))
            }
        }
        val summary = if (folds && !open) "Tap to see all ${rows.size} options" else "${rows.size} options"
        val column = vertical()
        column.addView(text(title, 17f, bold = true))
        column.addView(text(summary, 12f, R.attr.pyHint))
        card.addView(column, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        if (folds) {
            card.addView(icon(if (open) R.drawable.ic_expand_less else R.drawable.ic_expand_more), dp(24), dp(24))
            card.contentDescription = "$title, ${if (open) "expanded" else "collapsed"}"
            card.isFocusable = true
            card.setOnClickListener {
                settings.openSections = (if (open) openSections - key else openSections + key).joinToString(",")
                redraw()
            }
        }
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        params.topMargin = dp(12)
        list.addView(card, params)
        val shown = if (open) rows else rows.take(PREVIEW)
        shown.forEach { list.addView(it()) }
    }

    private fun switch(title: String, value: Boolean, note: String? = null, store: (Boolean) -> Unit): View =
        toggle(title, value, note) {
            store(it)
            actions.onChanged()
        }

    private fun toggle(title: String, value: Boolean, note: String?, onToggle: (Boolean) -> Unit): View {
        val row = horizontal()
        labels(row, title, note)
        val control = MaterialSwitch(context).apply {
            isChecked = value
            contentDescription = title
            setOnCheckedChangeListener { _, checked -> onToggle(checked) }
        }
        row.addView(control)
        row.setOnClickListener { control.toggle() }
        return row
    }

    /** A row showing the current value, opening a list to change it. */
    private fun choice(title: String, value: String, lockedMessage: String? = null, onClick: () -> Unit): View {
        val row = horizontal()
        labels(row, title, null)
        val color = if (lockedMessage == null) R.attr.pyAccent else R.attr.pyHint
        row.addView(text(value, 15f, color, bold = true))
        row.addView(icon(R.drawable.ic_expand_more, color), dp(20), dp(20))
        clickable(row) { if (lockedMessage != null) context.toast(lockedMessage) else onClick() }
        return row
    }

    private fun action(title: String, note: String?, warning: Boolean = false, onClick: () -> Unit): View {
        val row = horizontal()
        if (warning) {
            val sign = icon(R.drawable.ic_warning, R.attr.pyError)
            val params = LinearLayout.LayoutParams(dp(22), dp(22))
            params.marginEnd = dp(10)
            row.addView(sign, params)
        }
        labels(row, title, note, if (warning) R.attr.pyError else R.attr.pyEditorFg)
        row.addView(icon(R.drawable.ic_chevron_right), dp(24), dp(24))
        clickable(row, onClick)
        return row
    }

    private fun header(list: LinearLayout, title: String) {
        list.addView(text(title, 13f, R.attr.pyAccent, bold = true).apply { setPadding(dp(8), dp(22), dp(8), dp(4)) })
    }

    private fun info(list: LinearLayout, label: String, value: String) {
        val row = horizontal()
        row.minimumHeight = dp(44)
        row.addView(text(label, 15f, R.attr.pyHint), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(text(value, 15f).apply { setTextIsSelectable(true) })
        list.addView(row)
    }

    private fun fontSizeRow(): View {
        val column = vertical().apply { setPadding(dp(8), dp(10), dp(8), dp(4)) }
        val min = CodeEditorView.MIN_SP.toInt()
        val label = text("Font size: ${settings.fontSp}", 16f)
        column.addView(label)
        val slider = SeekBar(context).apply {
            max = CodeEditorView.MAX_SP.toInt() - min
            progress = settings.fontSp - min
            minimumHeight = dp(40)
            contentDescription = "Font size"
        }
        slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                settings.fontSp = progress + min
                label.text = "Font size: ${progress + min}"
                actions.onChanged()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar) {}
            override fun onStopTrackingTouch(seekBar: SeekBar) {}
        })
        column.addView(slider, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        return column
    }

    /** The Split view / Flip view pair of buttons. */
    private fun layoutRow(): View {
        val row = SettingsLayoutRowBinding.inflate(activity.layoutInflater)
        val flip = settings.layoutMode == EditorSettings.LAYOUT_FLIP
        row.layoutToggle.check(if (flip) R.id.flipView else R.id.splitView)
        row.layoutToggle.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            settings.layoutMode = if (id == R.id.flipView) EditorSettings.LAYOUT_FLIP else EditorSettings.LAYOUT_SPLIT
            actions.onChanged()
        }
        return row.root
    }

    private companion object {
        const val SLIDE_MS = 250L
        const val PREVIEW = 2
    }
}
