package com.pyrun.mobile.editor

/** Replace [start, end) with [text], then select [selStart, selEnd]. */
data class TextEdit(val start: Int, val end: Int, val text: String, val selStart: Int, val selEnd: Int = selStart) {
    fun applyTo(source: String): String = source.substring(0, start) + text + source.substring(end)

    companion object {
        /** The smallest single replacement that turns [old] into [new], or null if they are equal. */
        fun diff(old: String, new: String): TextEdit? {
            if (old == new) return null
            val max = minOf(old.length, new.length)
            var p = 0
            while (p < max && old[p] == new[p]) p++
            var s = 0
            while (s < max - p && old[old.length - 1 - s] == new[new.length - 1 - s]) s++
            return TextEdit(p, old.length - s, new.substring(p, new.length - s), new.length - s)
        }
    }
}
