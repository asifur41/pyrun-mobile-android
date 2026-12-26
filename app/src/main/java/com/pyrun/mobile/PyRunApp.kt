package com.pyrun.mobile

import android.app.Application
import com.pyrun.mobile.editor.DocState
import com.pyrun.mobile.files.DocRef
import com.pyrun.mobile.files.FileManager
import com.pyrun.mobile.files.ProjectManager
import com.pyrun.mobile.runtime.PythonEngine
import com.pyrun.mobile.settings.EditorSettings
import com.pyrun.mobile.utils.StorageUtils

/**
 * Application.onCreate runs in EVERY process (including :python). Keep it empty.
 * Singletons are lazy so the worker process never creates them.
 */
class PyRunApp : Application() {
    val files by lazy { FileManager(StorageUtils.projectsRoot(this)).also { it.ensureStarter() } }
    val projects by lazy { ProjectManager(getSharedPreferences("pyrun", MODE_PRIVATE)) }
    val engine by lazy { PythonEngine(this) }
    /** In memory only: lives as long as the UI process, so it survives a theme change. */
    val documentStates by lazy { HashMap<DocRef, DocState>() }
    /** Set while the screen is rebuilt for a new look, so that Settings reopens where it was. */
    var reopenSettingsAt: Int? = null
    val settings by lazy { EditorSettings(getSharedPreferences("pyrun", MODE_PRIVATE)) }
}
