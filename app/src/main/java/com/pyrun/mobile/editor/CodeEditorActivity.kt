package com.pyrun.mobile.editor

import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.text.format.Formatter
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.pyrun.mobile.PyRunApp
import com.pyrun.mobile.R
import com.pyrun.mobile.databinding.ActivityCodeEditorBinding
import com.pyrun.mobile.files.AppData
import com.pyrun.mobile.files.DocRef
import com.pyrun.mobile.files.FileManager
import com.pyrun.mobile.files.OpenDocs
import com.pyrun.mobile.files.ProjectArchive
import com.pyrun.mobile.files.Sample
import com.pyrun.mobile.files.SampleCatalog
import com.pyrun.mobile.runtime.ArgsParser
import com.pyrun.mobile.runtime.ExecutionResult
import com.pyrun.mobile.runtime.ExecutionStatus
import com.pyrun.mobile.runtime.PythonEngine
import com.pyrun.mobile.runtime.RuntimeExecutor
import com.pyrun.mobile.runtime.Tracebacks
import com.pyrun.mobile.ui.ArchiveActions
import com.pyrun.mobile.ui.ConsoleController
import com.pyrun.mobile.ui.FindBar
import com.pyrun.mobile.ui.PaneController
import com.pyrun.mobile.ui.ShareActions
import com.pyrun.mobile.ui.SettingsDialog
import com.pyrun.mobile.ui.TabStrip
import com.pyrun.mobile.ui.askText
import com.pyrun.mobile.ui.confirm
import com.pyrun.mobile.ui.pick
import com.pyrun.mobile.ui.toast
import com.pyrun.mobile.utils.StorageUtils
import com.pyrun.mobile.utils.themeColor
import java.io.IOException

class CodeEditorActivity : AppCompatActivity() {

    private lateinit var b: ActivityCodeEditorBinding
    private lateinit var app: PyRunApp
    private lateinit var executor: RuntimeExecutor
    private lateinit var palette: SyntaxPalette
    private lateinit var console: ConsoleController
    private lateinit var panes: PaneController
    private val share = ShareActions(this)
    private lateinit var findBar: FindBar
    private lateinit var tabs: TabStrip
    private val docs = OpenDocs()
    private val highlighter = SyntaxHighlighter()
    private val autocomplete = AutocompleteManager()
    private val ui = Handler(Looper.getMainLooper())
    private var dirty = false
    private var loading = false
    private var syncingArgs = false
    private var running = false
    private var runItem: MenuItem? = null
    private var undoItem: MenuItem? = null
    private var redoItem: MenuItem? = null

    /** Where the current run started, and the end of its error output, for the "go to line" shortcut. */
    private var runProject = ""
    private val errorTail = StringBuilder()

    private val symbols = listOf(
        "⇥", "⇤", ":", "(", ")", "[", "]", "{", "}", "\"", "'", "=", "#", "_", ".", ",",
        "+", "-", "*", "/", "<", ">"
    )

    private val highlightTask = Runnable { b.editor.text?.let { SyntaxSpans.apply(it, highlighter, palette) } }
    private val autoSaveTask = Runnable { saveIfDirty() }

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { importFrom(it) } }
    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("text/x-python")) { uri -> uri?.let { exportTo(it) } }
    private val archives = ArchiveActions(
        this,
        currentProject = { project },
        saveFirst = { saveIfDirty() },
        listProjects = { app.files.listProjects() },
        onImported = { afterImport(it) }
    )

    private val closeFindOnBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = findBar.hide()
    }
    /** In Flip view, Back returns from the output to the code. */
    private val closeOutputOnBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = showCode()
    }

    private val project get() = app.projects.currentProject
    private val file get() = app.projects.currentFile
    private val current get() = DocRef(project, file)

    override fun onCreate(savedInstanceState: Bundle?) {
        app = application as PyRunApp
        setTheme(app.settings.themeStyle)
        super.onCreate(savedInstanceState)
        b = ActivityCodeEditorBinding.inflate(layoutInflater)
        setContentView(b.root)
        setSupportActionBar(b.toolbar)
        executor = RuntimeExecutor(app.engine, app.files)
        // A run left over from a destroyed screen has nowhere to show its output or ask for input.
        if (app.engine.isRunning) app.engine.stop()

        palette = SyntaxPalette(
            mapOf(
                TokenType.KEYWORD to themeColor(R.attr.pyTokKeyword), TokenType.BUILTIN to themeColor(R.attr.pyTokBuiltin),
                TokenType.STRING to themeColor(R.attr.pyTokString), TokenType.NUMBER to themeColor(R.attr.pyTokNumber),
                TokenType.COMMENT to themeColor(R.attr.pyTokComment), TokenType.DECORATOR to themeColor(R.attr.pyTokDecorator),
                TokenType.SELF to themeColor(R.attr.pyTokSelf)
            )
        )
        panes = PaneController(b, app.settings) {
            console.onShown()
            updateBackToCode()
            updateQuickBarVisibility()
        }
        console = ConsoleController(b, panes, { app.engine.sendInput(it) }) { updateQuickBarVisibility() }
        findBar = FindBar(b.findBar, b.editor) { shown ->
            closeFindOnBack.isEnabled = shown
            updateQuickBarVisibility()
        }
        tabs = TabStrip(b.tabScroll, b.tabs, onSelect = { switchTo(it) }, onClose = { closeTab(it) })
        onBackPressedDispatcher.addCallback(this, closeFindOnBack)
        onBackPressedDispatcher.addCallback(this, closeOutputOnBack) // added last, so it goes first
        b.argsText.doAfterTextChanged { text ->
            b.argsText.error = null
            if (!syncingArgs) app.settings.setArgs(project, text.toString())
        }
        b.argsHelp.setOnClickListener {
            MaterialAlertDialogBuilder(this).setTitle(R.string.args_help_title).setMessage(R.string.args_help)
                .setPositiveButton(R.string.close, null).show()
        }

        applySettings()
        b.editor.onCursorChanged = { if (!loading) refreshQuickBar() }
        b.editor.onHistoryChanged = { updateHistoryItems() }
        b.editor.onZoom = { app.settings.fontSp = it.toInt() }
        b.editor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, bf: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                ui.removeCallbacks(highlightTask)
                ui.postDelayed(highlightTask, 120)
                if (loading) return
                if (!dirty) { dirty = true; updateSubtitle() }
                ui.removeCallbacks(autoSaveTask)
                if (app.settings.autoSave) ui.postDelayed(autoSaveTask, AUTO_SAVE_DELAY_MS)
                refreshQuickBar()
            }
        })

        val recovered = app.files.recoverInterrupted()
        if (recovered.isNotEmpty()) toast("Recovered ${recovered.joinToString()} from an interrupted save")
        docs.restore(app.settings.openTabs)
        docs.retain { exists(it) }
        loadFile(project, file)
        if (!app.settings.introSeen) showIntro()
    }

    // ---------- menu ----------
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.editor_menu, menu)
        runItem = menu.findItem(R.id.action_run)
        undoItem = menu.findItem(R.id.action_undo)
        redoItem = menu.findItem(R.id.action_redo)
        applyRunIcon()
        updateHistoryItems()
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        val codeWasHidden = !panes.isCodeVisible
        // In Flip view, anything that works on the code brings the code to the front first.
        if (item.itemId in CODE_ACTIONS) showCode()
        when (item.itemId) {
            R.id.action_run -> toggleRun()
            R.id.action_undo -> b.editor.undo()
            R.id.action_redo -> b.editor.redo()
            R.id.action_find -> if (findBar.isShown && !codeWasHidden) findBar.hide() else findBar.show()
            R.id.action_save -> if (saveNow()) toast("Saved")
            R.id.action_goto -> promptGoToLine()
            R.id.action_snippet -> promptSnippet()
            R.id.action_comment -> editLines(EditOps::toggleComment)
            R.id.action_indent -> editLines(EditOps::indent)
            R.id.action_dedent -> editLines(EditOps::dedent)
            R.id.action_format -> formatCode()
            R.id.action_select_all -> { b.editor.requestFocus(); b.editor.selectAll() }
            R.id.action_new -> promptNewFile()
            R.id.action_open -> promptOpenFile()
            R.id.action_rename -> promptRenameFile()
            R.id.action_delete -> confirmDelete()
            R.id.action_import -> importLauncher.launch(arrayOf("text/*", "application/octet-stream"))
            R.id.action_export -> exportLauncher.launch(file)
            R.id.action_projects -> promptProjects()
            R.id.action_samples -> promptSamples()
            R.id.action_rename_project -> promptRenameProject()
            R.id.action_delete_project -> confirmDeleteProject()
            R.id.action_export_project -> archives.exportProject()
            R.id.action_backup -> archives.backupAll()
            R.id.action_restore -> if (notRunning()) archives.importZip()
            R.id.action_share -> share.show(file, b.editor.text.toString(), console.content)
            R.id.action_console -> console.show(!console.isShown)
            R.id.action_settings -> showSettings()
            R.id.action_help -> showIntro()
            else -> return super.onOptionsItemSelected(item)
        }
        return true
    }

    /** Shortcuts for hardware keyboards. Undo and redo are handled by the editor itself. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.isCtrlPressed && event.repeatCount == 0) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_ENTER -> { toggleRun(); return true }
                KeyEvent.KEYCODE_S -> { if (saveNow()) toast("Saved"); return true }
                KeyEvent.KEYCODE_F -> { showCode(); findBar.show(); return true }
                KeyEvent.KEYCODE_SLASH -> { showCode(); editLines(EditOps::toggleComment); return true }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /** Flip view's swipe only watches: every touch still reaches the views as before. */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val handled = super.dispatchTouchEvent(event)
        panes.observeTouch(event)
        return handled
    }

    // ---------- panes and arguments ----------
    private fun showCode() {
        if (!panes.isCodeVisible) panes.showConsole(false)
    }

    private fun updateBackToCode() {
        closeOutputOnBack.isEnabled = panes.isFlip && panes.isConsoleOpen
    }

    private fun syncArgs() {
        b.argsRow.visibility = if (app.settings.argsEnabled) View.VISIBLE else View.GONE
        val saved = app.settings.args(project)
        if (b.argsText.text.toString() == saved) return
        syncingArgs = true
        b.argsText.setText(saved)
        syncingArgs = false
    }

    // ---------- documents ----------
    private fun exists(doc: DocRef) =
        doc.project in app.files.listProjects() && doc.file in app.files.listFiles(doc.project)

    private fun loadFile(proj: String, name: String) {
        try {
            val text = app.files.read(proj, name)
            app.projects.currentProject = proj
            app.projects.currentFile = name
            val doc = DocRef(proj, name)
            val state = app.documentStates[doc]?.takeIf { it.text == text }
            loading = true
            b.editor.load(text, state?.history ?: UndoRedo(), state?.selection ?: 0)
            loading = false
            dirty = false
            docs.open(doc)
            syncArgs()
            renderTabs()
            updateSubtitle()
            refreshQuickBar()
            ui.removeCallbacks(highlightTask)
            ui.post(highlightTask)
        } catch (e: Exception) {
            loading = false
            val fallback = try { app.files.firstFile(proj) } catch (_: Exception) { null }
            if (fallback != null && fallback != name) loadFile(proj, fallback) else toast(e.message ?: "Cannot open file")
        }
    }

    private fun rememberCurrent() {
        app.documentStates[current] =
            DocState(b.editor.text.toString(), b.editor.history, b.editor.selectionStart.coerceAtLeast(0))
    }

    /** Saves and leaves the current file, then shows [doc]. Stays put if the save fails. */
    private fun switchTo(doc: DocRef) {
        showCode()
        if (doc == current) return
        if (!saveIfDirty()) return
        rememberCurrent()
        loadFile(doc.project, doc.file)
    }

    private fun renderTabs() {
        app.settings.openTabs = docs.serialize()
        tabs.render(docs.all, current)
    }

    private fun closeTab(doc: DocRef) {
        if (doc != current) {
            docs.close(doc)
            app.documentStates.remove(doc)
            renderTabs()
            return
        }
        if (!saveIfDirty()) return
        showCode()
        val next = docs.close(doc)
        app.documentStates.remove(doc)
        if (next != null) loadFile(next.project, next.file) else renderTabs()
    }

    private fun saveNow(): Boolean = try {
        ui.removeCallbacks(autoSaveTask)
        app.files.write(project, file, b.editor.text.toString())
        dirty = false
        updateSubtitle()
        true
    } catch (e: Exception) { toast("Save failed: ${e.message}"); false }

    private fun saveIfDirty(): Boolean = !dirty || saveNow()

    private fun promptNewFile() = askText("New file", "file_name", ok = "Create") { input ->
        try {
            if (!saveIfDirty()) return@askText
            val name = app.files.createFile(project, input, FileManager.STARTER)
            switchTo(DocRef(project, name))
        } catch (e: Exception) { toast(e.message ?: "Cannot create file") }
    }

    private fun promptOpenFile() {
        val names = app.files.listFiles(project)
        pick("Open file in $project", names) { switchTo(DocRef(project, names[it])) }
    }

    private fun promptRenameFile() = askText("Rename file", "file_name", file.removeSuffix(FileManager.EXT), ok = "Rename") {
        try {
            if (!saveIfDirty()) return@askText
            rememberCurrent()
            val old = current
            val renamed = DocRef(project, app.files.rename(project, old.file, it))
            docs.rename(old, renamed)
            app.documentStates.remove(old)?.let { state -> app.documentStates[renamed] = state }
            loadFile(renamed.project, renamed.file)
        } catch (e: Exception) { toast(e.message ?: "Cannot rename") }
    }

    private fun confirmDelete() = confirm("Delete $file?", "This cannot be undone.", "Delete") {
        ui.removeCallbacks(autoSaveTask)
        val doc = current
        app.files.delete(doc.project, doc.file)
        dirty = false
        app.documentStates.remove(doc)
        val next = docs.close(doc)?.takeIf { it.project == doc.project }
        showCode()
        loadFile(doc.project, next?.file ?: app.files.firstFile(doc.project))
    }

    // ---------- projects ----------
    private fun promptProjects() {
        val names = app.files.listProjects()
        pick("Projects", names + "+ New project…") { i ->
            if (i < names.size) {
                switchTo(DocRef(names[i], app.files.firstFile(names[i])))
            } else {
                askText("New project", "project_name", ok = "Create") {
                    try {
                        val p = app.files.createProject(it)
                        switchTo(DocRef(p, app.files.firstFile(p)))
                    } catch (e: Exception) { toast(e.message ?: "Cannot create project") }
                }
            }
        }
    }

    private fun notRunning(): Boolean {
        if (running) toast("Stop the script first")
        return !running
    }

    private fun promptRenameProject() {
        if (!notRunning()) return
        val old = project
        askText("Rename project", "project_name", old, ok = "Rename") {
            try {
                if (!saveIfDirty()) return@askText
                rememberCurrent()
                val renamed = app.files.renameProject(old, it)
                docs.renameProject(old, renamed)
                app.settings.renameArgs(old, renamed)
                app.documentStates.keys.filter { key -> key.project == old }.forEach { key ->
                    app.documentStates.remove(key)?.let { state -> app.documentStates[key.copy(project = renamed)] = state }
                }
                loadFile(renamed, file)
            } catch (e: Exception) { toast(e.message ?: "Cannot rename") }
        }
    }

    private fun confirmDeleteProject() {
        if (!notRunning()) return
        val doomed = project
        confirm(
            "Delete project $doomed?",
            "All its files are erased. This cannot be undone. Export it as a ZIP first if you may want it back.",
            "Delete"
        ) {
            try {
                ui.removeCallbacks(autoSaveTask)
                app.files.deleteProject(doomed)
                app.settings.setArgs(doomed, "")
                showCode()
                dirty = false
                docs.retain { it.project != doomed }
                app.documentStates.keys.removeAll { it.project == doomed }
                app.files.ensureStarter()
                val next = app.files.listProjects().first()
                loadFile(next, app.files.firstFile(next))
            } catch (e: Exception) { toast(e.message ?: "Cannot delete") }
        }
    }

    private fun promptSamples() {
        val builder = MaterialAlertDialogBuilder(this).setTitle(R.string.samples)
        // Two lines per sample: its title and what it shows.
        val adapter = object : ArrayAdapter<Sample>(
            builder.context, android.R.layout.simple_list_item_2, android.R.id.text1, SampleCatalog.ALL
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = super.getView(position, convertView, parent)
                row.findViewById<TextView>(android.R.id.text1).text = SampleCatalog.ALL[position].title
                row.findViewById<TextView>(android.R.id.text2).text = SampleCatalog.ALL[position].description
                return row
            }
        }
        builder.setAdapter(adapter) { _, i -> openSample(SampleCatalog.ALL[i]) }
            .setNegativeButton("Cancel", null).show()
    }

    private fun openSample(sample: Sample) {
        try {
            if (!saveIfDirty()) return
            val doc = SampleCatalog.install(sample, app.files, project) { path ->
                assets.open(path).bufferedReader().use { it.readText() }
            }
            switchTo(doc)
        } catch (e: IOException) { toast(e.message ?: "Cannot open sample") }
    }

    // ---------- temporary files and all data ----------
    private fun clearTemporary() {
        if (!notRunning()) return
        val freed = AppData.clearTemporary(cacheDir)
        toast("Cleared ${Formatter.formatShortFileSize(this, freed)} of temporary files")
    }

    /** Two separate steps, the second one typed, so a stray tap can never erase anything. */
    private fun confirmDeleteAll() {
        if (!notRunning()) return
        confirm("Delete all data?", getString(R.string.delete_all_message), "Continue") {
            askText("Type DELETE to erase everything", "DELETE", ok = "Erase") { typed ->
                if (typed.trim() == "DELETE") deleteAllData() else toast("Nothing was deleted")
            }
        }
    }

    private fun deleteAllData() {
        if (!notRunning()) return
        ui.removeCallbacksAndMessages(null)
        dirty = false
        // Otherwise Android would put the old editor text back after recreate(), and it would be saved again.
        b.root.isSaveFromParentEnabled = false
        app.documentStates.clear()
        val complete = AppData.deleteAll(filesDir, cacheDir)
        app.settings.reset()
        app.files.ensureStarter()
        toast(if (complete) "All data deleted" else "Some files could not be deleted")
        recreate()
    }

    private fun afterImport(result: ProjectArchive.ImportResult) {
        // The files on disk were just written: the editor's copy must not be saved over them.
        dirty = false
        val target = if (project in result.projects) project else result.projects.first()
        val name = if (target == project && exists(current)) file else app.files.firstFile(target)
        loadFile(target, name)
    }

    private fun importFrom(uri: Uri) {
        try {
            val text = StorageUtils.readTextFromUri(this, uri)
            val name = app.files.uniqueName(project, StorageUtils.displayName(this, uri))
            if (!saveIfDirty()) return
            app.files.write(project, name, text)
            switchTo(DocRef(project, name))
        } catch (e: IOException) { toast(e.message ?: "Import failed") }
    }

    private fun exportTo(uri: Uri) {
        try {
            StorageUtils.writeTextToUri(this, uri, b.editor.text.toString())
            toast("Exported")
        } catch (e: IOException) { toast(e.message ?: "Export failed") }
    }

    // ---------- editing ----------
    private fun editLines(operation: (String, Int, Int) -> TextEdit) {
        val start = b.editor.selectionStart
        if (start >= 0) b.editor.apply(operation(b.editor.text.toString(), start, b.editor.selectionEnd))
    }

    private fun formatCode() {
        val before = b.editor.text.toString()
        val after = PythonFormatter.format(before)
        if (after == before) toast("Nothing to format")
        else b.editor.replaceDocument(after)
    }

    private fun promptGoToLine() = askText("Go to line", "Line number", number = true, ok = "Go") {
        it.toIntOrNull()?.let { line -> b.editor.goToLine(line) }
    }

    private fun promptSnippet() {
        pick(getString(R.string.insert_snippet), Snippets.ALL.map { it.title }) {
            insertSnippet(Snippets.ALL[it], replacing = 0)
        }
    }

    private fun insertSnippet(snippet: Snippet, replacing: Int) {
        val source = b.editor.text.toString()
        val cursor = b.editor.selectionStart.coerceAtLeast(0)
        val from = (cursor - replacing).coerceAtLeast(0)
        val lineStart = source.lastIndexOf('\n', from - 1).let { if (from == 0) 0 else it + 1 }
        val indent = source.substring(lineStart, from).takeWhile { it == ' ' }
        val (body, caret) = snippet.expand(indent)
        b.editor.apply(TextEdit(from, cursor, body, from + caret))
        b.editor.requestFocus()
    }

    // ---------- run ----------
    private fun toggleRun() {
        if (running) { app.engine.stop(); return }
        var args = emptyList<String>()
        if (app.settings.argsEnabled) {
            when (val parsed = ArgsParser.parse(b.argsText.text.toString())) {
                is ArgsParser.Result.Ok -> args = parsed.args
                is ArgsParser.Result.Error -> {
                    b.argsText.requestFocus()
                    b.argsText.error = parsed.message
                    toast(parsed.message)
                    return
                }
            }
        }
        saveNow()
        findBar.hide()
        console.clear()
        console.show(true)
        errorTail.setLength(0)
        runProject = project
        setRunning(true)
        val started = executor.run(project, file, b.editor.text.toString(), listener, args)
        if (!started) setRunning(false)
    }

    private val listener = object : PythonEngine.Listener {
        override fun onOutput(stream: PythonEngine.Stream, text: String) {
            if (stream == PythonEngine.Stream.STDERR) {
                errorTail.append(text)
                if (errorTail.length > ERROR_TAIL_CHARS) errorTail.delete(0, errorTail.length - ERROR_TAIL_CHARS)
            }
            console.output(stream, text)
        }

        override fun onInputRequested() {
            findBar.hide()
            console.requestInput()
        }

        override fun onFinished(result: ExecutionResult) {
            val secs = "%.2f".format(result.durationMs / 1000.0)
            val msg = when (result.status) {
                ExecutionStatus.SUCCESS -> "\n✔ Finished in ${secs}s\n"
                ExecutionStatus.ERROR -> "\n✖ Exited with code ${result.exitCode} (${secs}s)\n"
                ExecutionStatus.TIMEOUT -> "\n⏱ Stopped: exceeded 30 s limit\n"
                ExecutionStatus.MEMORY -> "\n⛔ Stopped: exceeded 150 MB memory limit\n"
                ExecutionStatus.CANCELLED -> "\n■ Stopped by user\n"
                ExecutionStatus.CRASHED -> "\n⚠ Python runtime crashed\n"
                ExecutionStatus.INPUT_TIMEOUT -> "\n⏱ Stopped: no input for 5 minutes\n"
            }
            console.endInput()
            console.system(msg)
            setRunning(false)
            if (result.status == ExecutionStatus.ERROR) explainError()
            reloadIfChangedByScript()
        }
    }

    private fun explainError() {
        val stderr = errorTail.toString()
        Tracebacks.hint(stderr)?.let { console.system("Hint: $it\n") }
        if (runProject !in app.files.listProjects()) return
        val where = Tracebacks.locate(stderr, runProject, app.files.listFiles(runProject)) ?: return
        console.showErrorJump("Go to ${where.file}, line ${where.line} →") {
            val doc = DocRef(runProject, where.file)
            if (!exists(doc)) return@showErrorJump
            switchTo(doc) // also brings the code to the front in Flip view
            if (current == doc) b.editor.goToLine(where.line, mark = true)
        }
    }

    /** A script may rewrite the file on screen. Show the new contents unless there are unsaved edits. */
    private fun reloadIfChangedByScript() {
        if (dirty || !exists(current)) return
        val onDisk = try { app.files.read(project, file) } catch (_: IOException) { return }
        if (onDisk != b.editor.text.toString()) {
            rememberCurrent()
            loadFile(project, file)
        }
    }

    private fun setRunning(r: Boolean) { running = r; applyRunIcon() }
    private fun applyRunIcon() {
        runItem?.setIcon(if (running) R.drawable.ic_stop else R.drawable.ic_play)
        runItem?.setTitle(if (running) R.string.stop else R.string.run)
    }

    private fun updateHistoryItems() {
        fun enable(item: MenuItem?, on: Boolean) {
            item?.isEnabled = on
            item?.icon?.mutate()?.alpha = if (on) 255 else 90
        }
        enable(undoItem, b.editor.history.canUndo)
        enable(redoItem, b.editor.history.canRedo)
    }

    // ---------- settings and help ----------
    private fun applySettings() {
        val s = app.settings
        b.editor.fontSp = s.fontSp.toFloat()
        b.editor.showLineNumbers = s.lineNumbers
        b.editor.wordWrap = s.wordWrap
        b.editor.autoIndent = s.autoIndent
        b.editor.autoPair = s.autoPair
        panes.apply()
        syncArgs()
        updateBackToCode()
    }

    private fun showSettings() = SettingsDialog.show(
        this, app.settings,
        SettingsDialog.Actions(
            onChanged = {
                applySettings()
                refreshQuickBar()
            },
            onTheme = { theme ->
                if (notRunning() && saveIfDirty()) {
                    rememberCurrent()
                    app.settings.theme = theme
                    recreate()
                }
            },
            onBackup = { archives.backupAll() },
            onImport = { if (notRunning()) archives.importZip() },
            onClearTemporary = { clearTemporary() },
            onDeleteAll = { confirmDeleteAll() },
            onTour = { showIntro() }
        )
    )

    private fun showIntro() {
        app.settings.introSeen = true
        MaterialAlertDialogBuilder(this).setTitle(R.string.intro_title).setMessage(R.string.intro)
            .setPositiveButton(R.string.start, null)
            .setNeutralButton(R.string.open_samples) { _, _ -> promptSamples() }
            .show()
    }

    // ---------- quick bar (autocomplete, snippets or symbols) ----------
    private fun refreshQuickBar() {
        val text = b.editor.text ?: return
        val cursor = b.editor.selectionStart
        if (cursor < 0) return
        b.quickBar.removeAllViews()
        if (app.settings.suggestions) {
            val source = text.toString()
            val prefix = autocomplete.currentPrefix(source, cursor)
            Snippets.matching(prefix).forEach { snippet ->
                b.quickBar.addView(chip("⟨${snippet.trigger}⟩") { insertSnippet(snippet, prefix.length) })
            }
            autocomplete.suggest(source, cursor).forEach { s -> b.quickBar.addView(chip(s) { applySuggestion(s) }) }
        }
        if (b.quickBar.childCount == 0 && app.settings.symbolBar) {
            symbols.forEach { label -> b.quickBar.addView(chip(label) { tapSymbol(label) }) }
        }
        updateQuickBarVisibility()
    }

    /** Hidden while the input row or find bar need the space, or when it has nothing to show. */
    private fun updateQuickBarVisibility() {
        // In Flip view the code pane is separate from the input row, so the two do not compete.
        val inputInTheWay = console.isTakingInput && !(panes.isFlip && panes.isCodeVisible)
        val needed = b.quickBar.childCount > 0 && !inputInTheWay &&
            b.findBar.root.visibility != View.VISIBLE
        b.quickScroll.visibility = if (needed) View.VISIBLE else View.GONE
        panes.refresh()
    }

    private fun tapSymbol(label: String) {
        when (label) {
            "⇥" -> if (b.editor.hasSelection()) editLines(EditOps::indent) else b.editor.insertAtCursor(EditOps.INDENT)
            "⇤" -> editLines(EditOps::dedent)
            else -> b.editor.insertAtCursor(label)
        }
    }

    private fun applySuggestion(s: String) {
        val e = b.editor.text ?: return
        val cur = b.editor.selectionStart
        val prefix = autocomplete.currentPrefix(e, cur)
        e.replace(cur - prefix.length, cur, s)
    }

    private fun chip(label: String, onClick: () -> Unit): TextView {
        val d = resources.displayMetrics.density
        return TextView(this).apply {
            text = label
            typeface = android.graphics.Typeface.MONOSPACE
            textSize = 15f
            setTextColor(themeColor(R.attr.pyEditorFg))
            setBackgroundResource(R.drawable.bg_chip)
            setPadding((14 * d).toInt(), (8 * d).toInt(), (14 * d).toInt(), (8 * d).toInt())
            layoutParams = ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { setMargins((4 * d).toInt(), (4 * d).toInt(), (4 * d).toInt(), (4 * d).toInt()) }
            setOnClickListener { onClick() }
        }
    }

    private fun updateSubtitle() { b.toolbar.subtitle = "$project/$file${if (dirty) " •" else ""}" }

    // ---------- lifecycle ----------
    override fun onPause() { super.onPause(); saveIfDirty() }

    override fun onDestroy() {
        ui.removeCallbacksAndMessages(null)
        if (isFinishing && running) app.engine.stop()
        super.onDestroy()
    }

    private companion object {
        const val AUTO_SAVE_DELAY_MS = 1500L
        const val ERROR_TAIL_CHARS = 8000
        val CODE_ACTIONS = setOf(
            R.id.action_undo, R.id.action_redo, R.id.action_find, R.id.action_goto, R.id.action_snippet,
            R.id.action_comment, R.id.action_indent, R.id.action_dedent, R.id.action_format, R.id.action_select_all
        )
    }
}
