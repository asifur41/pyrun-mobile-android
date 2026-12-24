package com.pyrun.mobile.utils

import android.content.Context
import android.util.TypedValue

/** Resolves a color attribute of the current theme. */
fun Context.themeColor(attr: Int): Int {
    val value = TypedValue()
    theme.resolveAttribute(attr, value, true)
    return value.data
}
