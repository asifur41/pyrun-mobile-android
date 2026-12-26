package com.pyrun.mobile.support

/** The email a bug report starts from. Pure text, no Android code. */
object BugReport {
    class Device(
        val appVersion: String, val androidVersion: String, val apiLevel: Int, val model: String,
        val look: String, val layout: String
    )

    fun subject(appVersion: String) = "PyRun bug report (version $appVersion)"

    fun body(device: Device): String = listOf(
        "Hi Asifur,",
        "",
        "I found a problem in PyRun.",
        "",
        "What happened:",
        "",
        "",
        "Steps to make it happen again:",
        "1. ",
        "2. ",
        "3. ",
        "",
        "What I expected instead:",
        "",
        "",
        "Code or error message, if it helps:",
        "",
        "",
        "--- Device details (edit or delete as you like) ---",
        "PyRun: ${device.appVersion}",
        "Android: ${device.androidVersion} (API ${device.apiLevel})",
        "Phone: ${device.model}",
        "Theme: ${device.look}",
        "Layout: ${device.layout}"
    ).joinToString("\n")
}
