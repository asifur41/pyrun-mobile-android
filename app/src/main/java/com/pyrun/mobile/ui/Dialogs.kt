package com.pyrun.mobile.ui

import android.content.Context
import android.text.InputType
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder

fun Context.toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

fun Context.askText(
    title: String,
    hint: String,
    initial: String = "",
    number: Boolean = false,
    ok: String = "OK",
    onText: (String) -> Unit
) {
    val input = EditText(this).apply {
        this.hint = hint
        setSingleLine()
        if (number) inputType = InputType.TYPE_CLASS_NUMBER
        setText(initial)
        setSelectAllOnFocus(true)
    }
    val margin = (20 * resources.displayMetrics.density).toInt()
    val box = FrameLayout(this).apply {
        setPadding(margin, 0, margin, 0)
        addView(input)
    }
    MaterialAlertDialogBuilder(this).setTitle(title).setView(box)
        .setPositiveButton(ok) { _, _ -> onText(input.text.toString()) }
        .setNegativeButton("Cancel", null).show()
    input.requestFocus()
}

fun Context.confirm(title: String, message: String?, ok: String, onOk: () -> Unit) {
    MaterialAlertDialogBuilder(this).setTitle(title).setMessage(message)
        .setPositiveButton(ok) { _, _ -> onOk() }
        .setNegativeButton("Cancel", null).show()
}

fun Context.pick(title: String, items: List<String>, onPick: (Int) -> Unit) {
    MaterialAlertDialogBuilder(this).setTitle(title)
        .setItems(items.toTypedArray()) { _, i -> onPick(i) }
        .setNegativeButton("Cancel", null).show()
}
