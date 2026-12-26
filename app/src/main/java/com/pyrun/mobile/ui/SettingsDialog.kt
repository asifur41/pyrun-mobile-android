package com.pyrun.mobile.ui

import android.app.Activity
import android.view.View
import android.widget.CompoundButton
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.pyrun.mobile.R
import com.pyrun.mobile.databinding.DialogSettingsBinding
import com.pyrun.mobile.editor.CodeEditorView
import com.pyrun.mobile.settings.EditorSettings
import com.pyrun.mobile.utils.themeColor

/** All preferences in one dialog, grouped into sections that fold. Changes apply at once. */
object SettingsDialog {

    /** Things the dialog asks the screen to do. */
    class Actions(
        val onChanged: () -> Unit,
        val onTheme: (Int) -> Unit,
        val onBackup: () -> Unit,
        val onImport: () -> Unit,
        val onClearTemporary: () -> Unit,
        val onDeleteAll: () -> Unit,
        val onTour: () -> Unit
    )

    fun show(activity: Activity, settings: EditorSettings, actions: Actions) {
        val b = DialogSettingsBinding.inflate(activity.layoutInflater)
        var dialog: androidx.appcompat.app.AlertDialog? = null

        fun section(key: String, header: TextView, body: View) {
            val title = header.text.toString()
            fun show(open: Boolean) {
                body.visibility = if (open) View.VISIBLE else View.GONE
                header.text = "${if (open) "▾" else "▸"}  $title"
                header.contentDescription = "$title, ${if (open) "expanded" else "collapsed"}"
            }
            fun openSections() = settings.openSections.split(',').filter { it.isNotEmpty() }.toSet()
            show(key in openSections())
            header.setOnClickListener {
                val open = body.visibility != View.VISIBLE
                settings.openSections = (if (open) openSections() + key else openSections() - key).joinToString(",")
                show(open)
            }
        }
        section("look", b.lookHeader, b.lookBody)
        section("editor", b.editorHeader, b.editorBody)
        section("typing", b.typingHeader, b.typingBody)
        section("saving", b.savingHeader, b.savingBody)
        section("data", b.dataHeader, b.dataBody)
        section("about", b.aboutHeader, b.aboutBody)

        fun choices(group: RadioGroup, names: List<String>, selected: Int, pick: (Int) -> Unit) {
            names.forEachIndexed { index, name ->
                group.addView(RadioButton(activity).apply {
                    id = View.generateViewId()
                    text = name
                    isChecked = index == selected
                    setOnClickListener { pick(index) }
                })
            }
        }
        choices(b.themeGroup, EditorSettings.THEMES, settings.theme) { index ->
            if (settings.theme != index) {
                dialog?.dismiss()
                actions.onTheme(index)
            }
        }
        choices(b.layoutGroup, EditorSettings.LAYOUTS, settings.layoutMode) { index ->
            settings.layoutMode = index
            actions.onChanged()
        }

        val min = CodeEditorView.MIN_SP.toInt()
        fun label(sp: Int) { b.fontLabel.text = "Text size: $sp" }
        b.fontSize.max = CodeEditorView.MAX_SP.toInt() - min
        b.fontSize.progress = settings.fontSp - min
        label(settings.fontSp)
        b.fontSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                settings.fontSp = progress + min
                label(progress + min)
                actions.onChanged()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar) {}
            override fun onStopTrackingTouch(seekBar: SeekBar) {}
        })

        fun bind(view: CompoundButton, value: Boolean, store: (Boolean) -> Unit) {
            view.isChecked = value
            view.setOnCheckedChangeListener { _, checked -> store(checked); actions.onChanged() }
        }
        bind(b.lineNumbers, settings.lineNumbers) { settings.lineNumbers = it }
        bind(b.wordWrap, settings.wordWrap) { settings.wordWrap = it }
        bind(b.programArgs, settings.argsEnabled) { settings.argsEnabled = it }
        bind(b.autoIndent, settings.autoIndent) { settings.autoIndent = it }
        bind(b.autoPair, settings.autoPair) { settings.autoPair = it }
        bind(b.suggestions, settings.suggestions) { settings.suggestions = it }
        bind(b.symbolBar, settings.symbolBar) { settings.symbolBar = it }
        bind(b.autoSave, settings.autoSave) { settings.autoSave = it }

        fun leaveAndDo(button: View, action: () -> Unit) = button.setOnClickListener { dialog?.dismiss(); action() }
        leaveAndDo(b.backupAll, actions.onBackup)
        leaveAndDo(b.importZip, actions.onImport)
        leaveAndDo(b.clearTemporary, actions.onClearTemporary)
        leaveAndDo(b.deleteAllData, actions.onDeleteAll)
        leaveAndDo(b.quickTour, actions.onTour)
        b.deleteAllData.setTextColor(activity.themeColor(R.attr.pyError))

        val version = activity.packageManager.getPackageInfo(activity.packageName, 0).versionName
        b.version.text = activity.getString(R.string.about_text, activity.getString(R.string.app_name), version)

        dialog = MaterialAlertDialogBuilder(activity).setTitle(R.string.settings).setView(b.root)
            .setPositiveButton(R.string.close, null).show()
    }
}
