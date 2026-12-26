package com.pyrun.mobile.support

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.pyrun.mobile.settings.EditorSettings
import com.pyrun.mobile.ui.toast

/** Hands web links to the browser and bug reports to the email app. PyRun itself never goes online. */
object Support {
    fun versionName(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"

    fun open(context: Context, url: String) {
        if (url.isBlank()) {
            context.toast("This link has not been added yet")
            return
        }
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            context.toast("No browser found")
        }
    }

    fun reportBug(context: Context, settings: EditorSettings) {
        val version = versionName(context)
        val subject = BugReport.subject(version)
        val body = BugReport.body(
            BugReport.Device(
                appVersion = version,
                androidVersion = Build.VERSION.RELEASE,
                apiLevel = Build.VERSION.SDK_INT,
                model = "${Build.MANUFACTURER} ${Build.MODEL}",
                look = settings.lookName,
                layout = EditorSettings.LAYOUTS.getOrElse(settings.layoutMode) { "?" }
            )
        )
        // Subject and text go both in the address and as extras: email apps differ in which one they read.
        val address = "mailto:${Links.DEVELOPER_EMAIL}?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse(address))
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(Links.DEVELOPER_EMAIL))
            .putExtra(Intent.EXTRA_SUBJECT, subject)
            .putExtra(Intent.EXTRA_TEXT, body)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(subject, body))
            context.toast("No email app found. Report copied: send it to ${Links.DEVELOPER_EMAIL}")
        }
    }
}
