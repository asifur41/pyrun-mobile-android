package com.pyrun.mobile.ui

import android.app.Activity
import android.view.View
import android.widget.CompoundButton
import android.widget.RadioButton
import android.widget.SeekBar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.pyrun.mobile.R
import com.pyrun.mobile.databinding.DialogSettingsBinding
import com.pyrun.mobile.editor.CodeEditorView
import com.pyrun.mobile.settings.EditorSettings

/** All preferences in one scrollable dialog. Changes apply at once. */
object SettingsDialog {

    fun show(activity: Activity, settings: EditorSettings, onChanged: () -> Unit, onTheme: (Int) -> Unit) {
        val b = DialogSettingsBinding.inflate(activity.layoutInflater)

        var dialog: androidx.appcompat.app.AlertDialog? = null

        EditorSettings.THEMES.forEachIndexed { index, name ->
            b.themeGroup.addView(RadioButton(activity).apply {
                id = View.generateViewId()
                text = name
                isChecked = index == settings.theme
                setOnClickListener {
                    if (settings.theme != index) {
                        dialog?.dismiss()
                        onTheme(index)
                    }
                }
            })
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
                onChanged()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar) {}
            override fun onStopTrackingTouch(seekBar: SeekBar) {}
        })

        fun bind(view: CompoundButton, value: Boolean, store: (Boolean) -> Unit) {
            view.isChecked = value
            view.setOnCheckedChangeListener { _, checked -> store(checked); onChanged() }
        }
        bind(b.lineNumbers, settings.lineNumbers) { settings.lineNumbers = it }
        bind(b.wordWrap, settings.wordWrap) { settings.wordWrap = it }
        bind(b.autoIndent, settings.autoIndent) { settings.autoIndent = it }
        bind(b.autoPair, settings.autoPair) { settings.autoPair = it }
        bind(b.suggestions, settings.suggestions) { settings.suggestions = it }
        bind(b.symbolBar, settings.symbolBar) { settings.symbolBar = it }
        bind(b.autoSave, settings.autoSave) { settings.autoSave = it }

        val version = activity.packageManager.getPackageInfo(activity.packageName, 0).versionName
        b.version.text = "${activity.getString(R.string.app_name)} $version · offline, no permissions"

        dialog = MaterialAlertDialogBuilder(activity).setTitle(R.string.settings).setView(b.root)
            .setPositiveButton(R.string.close, null).show()
    }
}
