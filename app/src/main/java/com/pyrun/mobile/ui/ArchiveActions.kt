package com.pyrun.mobile.ui

import android.net.Uri
import android.widget.ProgressBar
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.pyrun.mobile.files.FileManager
import com.pyrun.mobile.files.ProjectArchive
import com.pyrun.mobile.utils.StorageUtils
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ZIP export, backup and restore through the system file picker (no storage permission).
 * Must be created while the activity is being constructed, so the pickers can register.
 */
class ArchiveActions(
    private val activity: AppCompatActivity,
    private val currentProject: () -> String,
    /** Saves the open file; false means do not continue. */
    private val saveFirst: () -> Boolean,
    private val listProjects: () -> List<String>,
    private val onImported: (ProjectArchive.ImportResult) -> Unit
) {
    private val projectExporter = activity.registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let { write(it, listOf(currentProject())) } }

    private val backupExporter = activity.registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let { write(it, listProjects()) } }

    private val importer = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { askConflict(it) }
    }

    fun exportProject() {
        if (saveFirst()) projectExporter.launch("${currentProject()}.zip")
    }

    fun backupAll() {
        if (!saveFirst()) return
        val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        backupExporter.launch("pyrun-backup-$day.zip")
    }

    fun importZip() {
        importer.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
    }

    private fun archive() = ProjectArchive(StorageUtils.projectsRoot(activity))

    private fun write(uri: Uri, projects: List<String>) = background(
        work = {
            val out = activity.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot open destination")
            out.use { archive().export(projects, it) }
        },
        done = { count -> activity.toast("Saved $count file(s) to the ZIP") }
    )

    private fun askConflict(uri: Uri) {
        MaterialAlertDialogBuilder(activity).setTitle("Import ZIP")
            .setMessage(
                "If a project in the ZIP has the same name as one of yours:\n\n" +
                    "Keep both: it is imported under a new name.\n" +
                    "Replace: files with the same name are overwritten."
            )
            .setPositiveButton("Keep both") { _, _ -> read(uri, ProjectArchive.Conflict.KEEP_BOTH) }
            .setNeutralButton("Replace") { _, _ -> read(uri, ProjectArchive.Conflict.REPLACE) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun read(uri: Uri, conflict: ProjectArchive.Conflict) {
        if (!saveFirst()) return
        // A ZIP made elsewhere may hold loose .py files; they go into a project named after the usual default.
        val fallback = "imported".takeIf { conflict == ProjectArchive.Conflict.KEEP_BOTH } ?: FileManager.DEFAULT_PROJECT
        background(
            work = {
                val input = activity.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open file")
                input.use { archive().import(it, conflict, fallback, File(activity.cacheDir, "import")) }
            },
            done = { result ->
                val skipped = if (result.skipped > 0) ", skipped ${result.skipped} unsupported" else ""
                activity.toast("Imported ${result.files} file(s)$skipped")
                onImported(result)
            }
        )
    }

    private fun <T> background(work: () -> T, done: (T) -> Unit) {
        val busy = MaterialAlertDialogBuilder(activity).setTitle("Working…")
            .setView(ProgressBar(activity)).setCancelable(false).show()
        Thread {
            val result = runCatching(work)
            activity.runOnUiThread {
                if (activity.isDestroyed) return@runOnUiThread
                busy.dismiss()
                result.fold(done) { activity.toast(it.message ?: "The ZIP operation failed") }
            }
        }.start()
    }
}
