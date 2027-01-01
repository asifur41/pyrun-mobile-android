package com.pyrun.mobile.utils

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.pyrun.mobile.R
import com.pyrun.mobile.settings.EditorSettings

/** The four bundled code fonts, in the order of [EditorSettings.FONTS]. Nothing is downloaded at run time. */
object Fonts {
    private val RESOURCES by lazy {
        intArrayOf(R.font.jetbrains_mono, R.font.space_mono, R.font.share_tech_mono, R.font.courier_prime)
    }

    /** Falls back to the system monospace font if the file cannot be read. */
    fun typeface(context: Context, index: Int): Typeface =
        try {
            ResourcesCompat.getFont(context, RESOURCES[index.coerceIn(RESOURCES.indices)]) ?: Typeface.MONOSPACE
        } catch (_: Exception) {
            Typeface.MONOSPACE
        }
}
