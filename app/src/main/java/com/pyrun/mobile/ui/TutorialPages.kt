package com.pyrun.mobile.ui

/** What the tutorial says. Plain data, so a test can check it. */
object TutorialPages {
    class Page(val icon: String, val title: String, val points: List<String>)

    val ALL = listOf(
        Page(
            "👋", "Welcome to PyRun", listOf(
                "Write Python on your phone and run it. No internet is needed.",
                "Tap ▶ at the top to run the file on screen.",
                "While a script runs it becomes a red Stop button, with Restart beside it.",
                "Each run may take up to 30 seconds, not counting time spent waiting for your input."
            )
        ),
        Page(
            "💬", "Output and input", listOf(
                "Output appears in the Console.",
                "When a script calls input(), type in the box under the output and tap Send.",
                "If there is an error, you get a hint and a button that jumps to the line.",
                "Split view shows code and output together. Flip view shows one at a time: Run opens the output, and Back returns to the code."
            )
        ),
        Page(
            "⌨️", "Type faster", listOf(
                "Two rows of symbol buttons sit above the keyboard.",
                "The symbols you use most move to the front.",
                "⇥ and ⇤ indent and unindent lines.",
                "Type two letters to get word suggestions and ready-made snippets."
            )
        ),
        Page(
            "🗂️", "Files, tabs and projects", listOf(
                "Turn on Settings → Editor → Open several files to get browser-like tabs.",
                "Tap + to start a new file in a new tab, or to open one you have.",
                "Files in the same project can import each other.",
                "☰ at the top left opens files, projects and ready sample programs."
            )
        ),
        Page(
            "🧰", "Editing tools", listOf(
                "Undo, redo, find and replace.",
                "⋮ at the top right: go to line, comment, indent, format code and insert snippet.",
                "Pinch the code to change the text size.",
                "Lines indent by themselves, and brackets and quotes close themselves."
            )
        ),
        Page(
            "🎨", "Make it yours", listOf(
                "Five themes: Day, Night, Bluish, Greenish and Reddish.",
                "Or switch on Monokai and pick one of four colour sets.",
                "Four code fonts: JetBrains Mono, Space Mono, Share Tech Mono and Courier Prime.",
                "All of this is under ☰ → Settings."
            )
        ),
        Page(
            "💾", "Keep your work safe", listOf(
                "Auto-save writes your file while you type.",
                "Settings → Storage & Backup saves all projects into one ZIP and restores it.",
                "Uninstalling PyRun deletes its files, so back up first.",
                "☰ → Import file and Export file move single .py files."
            )
        ),
        Page(
            "🚀", "Share and get help", listOf(
                "☰ → Share code sends it as text or a picture, with the output if you like.",
                "Program arguments (Settings → Editor) are passed to sys.argv.",
                "Found a problem? Settings → Support → Report a bug.",
                "See this again any time: Settings → Support → Replay tutorial."
            )
        )
    )
}
