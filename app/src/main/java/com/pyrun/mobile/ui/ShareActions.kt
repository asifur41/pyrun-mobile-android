package com.pyrun.mobile.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.pyrun.mobile.PyRunApp
import com.pyrun.mobile.R
import com.pyrun.mobile.editor.TokenType
import com.pyrun.mobile.files.ShareText
import com.pyrun.mobile.utils.Fonts
import com.pyrun.mobile.utils.themeColor
import java.io.File
import java.io.IOException

/** "Share…": the current file, with or without the latest output, as text or as a PNG picture. */
class ShareActions(private val activity: AppCompatActivity) {

    fun show(fileName: String, source: String, output: String) {
        val asText = RadioButton(activity).apply { setText(R.string.share_as_text); id = TEXT }
        val asImage = RadioButton(activity).apply { setText(R.string.share_as_image); id = IMAGE }
        val format = RadioGroup(activity).apply {
            addView(asText)
            addView(asImage)
            check(TEXT)
        }
        val include = CheckBox(activity).apply {
            setText(R.string.share_include_output)
            isEnabled = output.isNotBlank()
            isChecked = false
        }
        val margin = (20 * activity.resources.displayMetrics.density).toInt()
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(margin, 0, margin, 0)
            addView(format)
            addView(include)
        }
        MaterialAlertDialogBuilder(activity).setTitle("${activity.getString(R.string.share)} $fileName").setView(box)
            .setPositiveButton(R.string.share) { _, _ ->
                val shared = if (include.isChecked) ShareText.scrubPaths(output, activity.packageName) else null
                if (format.checkedRadioButtonId == IMAGE) shareImage(fileName, source, shared)
                else shareText(fileName, source, shared)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun shareText(fileName: String, source: String, output: String?) {
        val body = ShareText.compose(fileName, source, output)
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, fileName)
        if (body.length <= MAX_INLINE_CHARS) {
            launch(send.putExtra(Intent.EXTRA_TEXT, body))
        } else {
            // Too big to travel inside an intent: send it whole as a .txt file instead.
            background(
                work = { newShareFile("${fileName.substringBeforeLast('.')}.txt").also { it.writeText(body) } },
                done = { attach(send, it) }
            )
        }
    }

    private fun shareImage(fileName: String, source: String, output: String?) {
        // Theme colors are read here, on the main thread; the drawing happens in the background.
        val colors = ShareImage.Colors(
            background = activity.themeColor(R.attr.pyEditorBg),
            text = activity.themeColor(R.attr.pyEditorFg),
            dim = activity.themeColor(R.attr.pyGutterFg),
            divider = activity.themeColor(R.attr.pyDivider),
            accent = activity.themeColor(R.attr.pyAccent),
            tokens = mapOf(
                TokenType.KEYWORD to activity.themeColor(R.attr.pyTokKeyword),
                TokenType.BUILTIN to activity.themeColor(R.attr.pyTokBuiltin),
                TokenType.STRING to activity.themeColor(R.attr.pyTokString),
                TokenType.NUMBER to activity.themeColor(R.attr.pyTokNumber),
                TokenType.COMMENT to activity.themeColor(R.attr.pyTokComment),
                TokenType.DECORATOR to activity.themeColor(R.attr.pyTokDecorator),
                TokenType.SELF to activity.themeColor(R.attr.pyTokSelf)
            )
        )
        val face = Fonts.typeface(activity, (activity.application as PyRunApp).settings.font)
        background(
            work = {
                val image = ShareImage.render(fileName, source, output, colors, face)
                try {
                    val file = newShareFile("${fileName.substringBeforeLast('.')}.png")
                    file.outputStream().use {
                        if (!image.bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) {
                            throw IOException("Could not write the picture")
                        }
                    }
                    file to image.shortened
                } finally {
                    image.bitmap.recycle()
                }
            },
            done = { (file, shortened) ->
                if (shortened) activity.toast("Too long for one picture. Share as text to send everything.")
                attach(Intent(Intent.ACTION_SEND).setType("image/png"), file)
            }
        )
    }

    /** A file in its own folder under cache/shared, the only place [FileProvider] may read from. */
    private fun newShareFile(name: String): File {
        val root = File(activity.cacheDir, "shared")
        val old = System.currentTimeMillis() - KEEP_MS
        root.listFiles()?.filter { it.lastModified() < old }?.forEach { it.deleteRecursively() }
        val folder = File(root, System.nanoTime().toString())
        if (!folder.mkdirs()) throw IOException("Cannot create a temporary file")
        return File(folder, name)
    }

    private fun attach(send: Intent, file: File) {
        val uri: Uri = try {
            FileProvider.getUriForFile(activity, "${activity.packageName}.share", file)
        } catch (e: IllegalArgumentException) {
            activity.toast("Sharing failed: the temporary file is not shareable")
            return
        }
        send.putExtra(Intent.EXTRA_STREAM, uri)
        send.clipData = ClipData.newRawUri(file.name, uri) // lets the share sheet preview it
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        launch(send)
    }

    private fun launch(send: Intent) {
        val chooser = Intent.createChooser(send, activity.getString(R.string.share))
        chooser.addFlags(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            activity.startActivity(chooser)
        } catch (e: ActivityNotFoundException) {
            activity.toast("No app can receive this")
        } catch (e: RuntimeException) { // for example a TransactionTooLargeException
            activity.toast("Sharing failed: ${e.message}")
        }
    }

    private fun <T> background(work: () -> T, done: (T) -> Unit) {
        val busy = MaterialAlertDialogBuilder(activity).setTitle("Working…")
            .setView(ProgressBar(activity)).setCancelable(false).show()
        Thread {
            val result = runCatching(work) // also catches OutOfMemoryError
            activity.runOnUiThread {
                if (activity.isDestroyed) return@runOnUiThread
                busy.dismiss()
                result.fold(done) { activity.toast("Sharing failed: ${it.message ?: it.javaClass.simpleName}") }
            }
        }.start()
    }

    private companion object {
        const val TEXT = 1
        const val IMAGE = 2
        const val MAX_INLINE_CHARS = 100_000
        const val KEEP_MS = 60 * 60 * 1000L
    }
}
