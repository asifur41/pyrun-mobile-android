package com.pyrun.mobile.editor

/** What is remembered about a file that is not on screen, so undo and the cursor survive switching tabs. */
class DocState(val text: String, val history: UndoRedo, val selection: Int)
