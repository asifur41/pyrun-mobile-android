package com.pyrun.mobile.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import com.pyrun.mobile.editor.SyntaxHighlighter
import com.pyrun.mobile.editor.TokenType
import com.pyrun.mobile.files.ShareText

/**
 * Draws source (and optionally output) into a bitmap of bounded size. Safe to call off the main thread: it
 * creates its own paints and touches no views.
 */
object ShareImage {
    class Colors(
        val background: Int, val text: Int, val dim: Int, val divider: Int, val accent: Int,
        val tokens: Map<TokenType, Int>
    )

    class Rendered(val bitmap: Bitmap, val shortened: Boolean)

    private const val WIDTH = 1080
    private const val PAD = 40
    private const val MAX_HEIGHT = 8192 // 35 MB as ARGB_8888
    private const val TITLE_HEIGHT = 64
    private const val OUTPUT_HEADER_HEIGHT = 80
    private const val TAB = "    "

    // Far more than fits, but small enough that laying it out stays quick.
    private const val CODE_LINES = 600
    private const val CODE_CHARS = 30_000
    private const val OUTPUT_LINES = 300
    private const val OUTPUT_CHARS = 15_000

    fun render(
        fileName: String, source: String, output: String?, colors: Colors, face: Typeface = Typeface.MONOSPACE
    ): Rendered {
        val width = WIDTH - 2 * PAD
        fun paint(size: Float, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).also {
            it.typeface = face
            it.textSize = size
            it.color = color
        }

        val code = ShareText.clip(source.replace("\t", TAB), CODE_LINES, CODE_CHARS)
        val highlighted = SpannableStringBuilder(code.text)
        for (token in SyntaxHighlighter().tokenize(code.text)) {
            val color = colors.tokens[token.type] ?: continue
            highlighted.setSpan(ForegroundColorSpan(color), token.start, token.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val out = output?.takeIf { it.isNotBlank() }?.let {
            ShareText.clip(it.trimEnd().replace("\t", TAB), OUTPUT_LINES, OUTPUT_CHARS, keepEnd = true)
        }

        val codePaint = paint(28f, colors.text)
        val outPaint = paint(26f, colors.text)
        val body = MAX_HEIGHT - 2 * PAD - TITLE_HEIGHT - if (out != null) OUTPUT_HEADER_HEIGHT else 0
        val fullCode = layout(highlighted, codePaint, width)
        // Output gets at least a third of the room, or all that the code leaves free.
        val outputRoom = maxOf(body / 3, body - fullCode.height)
        val outLayout = out?.let {
            fit(SpannableStringBuilder(it.text), it.omittedLines, outPaint, width, outputRoom, keepEnd = true)
        }
        val codeRoom = body - (outLayout?.first?.height ?: 0)
        val codeLayout = fit(highlighted, code.omittedLines, codePaint, width, codeRoom, keepEnd = false, ready = fullCode)

        val outputHeight = outLayout?.let { OUTPUT_HEADER_HEIGHT + it.first.height } ?: 0
        val height = 2 * PAD + TITLE_HEIGHT + codeLayout.first.height + outputHeight
        val bitmap = Bitmap.createBitmap(WIDTH, height.coerceAtMost(MAX_HEIGHT), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(colors.background)

        val title = paint(34f, colors.accent).also { it.typeface = Typeface.create(face, Typeface.BOLD) }
        canvas.drawText(fileName, PAD.toFloat(), (PAD + 34).toFloat(), title)
        var y = PAD + TITLE_HEIGHT
        draw(canvas, codeLayout.first, y)
        y += codeLayout.first.height

        if (outLayout != null) {
            val line = Paint().also { it.color = colors.divider; it.strokeWidth = 3f }
            canvas.drawLine(PAD.toFloat(), y + 24f, (WIDTH - PAD).toFloat(), y + 24f, line)
            canvas.drawText("Output", PAD.toFloat(), y + 62f, paint(26f, colors.dim))
            draw(canvas, outLayout.first, y + OUTPUT_HEADER_HEIGHT)
        }
        return Rendered(bitmap, codeLayout.second || outLayout?.second == true)
    }

    private fun layout(text: CharSequence, paint: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()

    /**
     * Lays [text] out in at most [room] pixels, dropping whole screen lines from the far end and saying so.
     * @return the layout and whether anything was left out (here or before, per [alreadyOmitted]).
     */
    private fun fit(
        text: SpannableStringBuilder, alreadyOmitted: Int, paint: TextPaint, width: Int, room: Int,
        keepEnd: Boolean, ready: StaticLayout? = null
    ): Pair<StaticLayout, Boolean> {
        val full = ready ?: layout(text, paint, width)
        if (alreadyOmitted == 0 && full.height <= room) return full to false

        val lineHeight = full.height / full.lineCount.coerceAtLeast(1)
        val visible = ((room / lineHeight.coerceAtLeast(1)) - 2).coerceIn(1, full.lineCount)
        var from = 0
        var to = text.length
        if (keepEnd) {
            if (visible < full.lineCount) from = full.getLineStart(full.lineCount - visible)
        } else {
            if (visible < full.lineCount) to = full.getLineStart(visible)
        }
        val dropped = if (keepEnd) text.subSequence(0, from) else text.subSequence(to, text.length)
        var omitted = alreadyOmitted + dropped.count { it == '\n' }
        if (dropped.isNotEmpty() && dropped.last() != '\n') omitted++

        val kept = SpannableStringBuilder(text.subSequence(from, to))
        val note = "… $omitted more line(s) not shown. Share as text to send everything."
        if (keepEnd) {
            kept.insert(0, "$note\n")
        } else {
            if (kept.isNotEmpty() && kept.last() != '\n') kept.append('\n')
            kept.append(note)
        }
        return layout(kept, paint, width) to true
    }

    private fun draw(canvas: Canvas, layout: StaticLayout, top: Int) {
        canvas.save()
        canvas.translate(PAD.toFloat(), top.toFloat())
        layout.draw(canvas)
        canvas.restore()
    }
}
