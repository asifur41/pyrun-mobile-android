package com.pyrun.mobile.editor

/**
 * Change-based undo history for one document. It stores only what changed, not whole-file snapshots.
 * Typing that continues where the last change ended, within [mergeMs], is undone as one step.
 */
class UndoRedo(
    private val maxSteps: Int = 200,
    private val maxChars: Int = 2_000_000,
    private val mergeMs: Long = 800,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 }
) {
    private class Change(val start: Int, val removed: String, val inserted: String)
    private class Step(val changes: MutableList<Change>, var time: Long)

    private val undoSteps = ArrayDeque<Step>()
    private val redoSteps = ArrayDeque<Step>()
    private var sealed = true
    private var joinNext = false

    val canUndo: Boolean get() = undoSteps.isNotEmpty()
    val canRedo: Boolean get() = redoSteps.isNotEmpty()

    fun record(start: Int, removed: String, inserted: String) {
        if (removed == inserted) return
        val now = clock()
        val change = Change(start, removed, inserted)
        redoSteps.clear()
        val last = undoSteps.lastOrNull()
        if (last != null && (joinNext || (!sealed && now - last.time <= mergeMs && continues(last.changes.last(), change)))) {
            last.changes += change
            last.time = now
        } else {
            undoSteps.addLast(Step(mutableListOf(change), now))
        }
        joinNext = false
        sealed = false
        trim()
    }

    /** The next recorded change belongs to the previous step (auto-closed bracket). */
    fun joinNext() { joinNext = true }

    /** The next recorded change starts a new step (used around Replace All, Format, paste of a snippet). */
    fun seal() { sealed = true; joinNext = false }

    private fun continues(a: Change, b: Change): Boolean {
        if (b.inserted.length > 1 || b.removed.length > 1) return false
        if (b.removed.isEmpty()) return a.removed.isEmpty() && b.start == a.start + a.inserted.length && b.inserted != "\n"
        return b.inserted.isEmpty() && a.inserted.isEmpty() && (b.start == a.start - 1 || b.start == a.start)
    }

    private fun trim() {
        while (undoSteps.size > maxSteps) undoSteps.removeFirst()
        var total = undoSteps.sumOf { s -> s.changes.sumOf { it.removed.length + it.inserted.length } }
        while (total > maxChars && undoSteps.size > 1) {
            total -= undoSteps.removeFirst().changes.sumOf { it.removed.length + it.inserted.length }
        }
    }

    /** @return the edits to apply, in order, or an empty list if there is nothing to undo. */
    fun undo(): List<TextEdit> {
        val step = undoSteps.removeLastOrNull() ?: return emptyList()
        redoSteps.addLast(step)
        sealed = true
        return step.changes.asReversed().map {
            TextEdit(it.start, it.start + it.inserted.length, it.removed, it.start + it.removed.length)
        }
    }

    fun redo(): List<TextEdit> {
        val step = redoSteps.removeLastOrNull() ?: return emptyList()
        undoSteps.addLast(step)
        sealed = true
        return step.changes.map {
            TextEdit(it.start, it.start + it.removed.length, it.inserted, it.start + it.inserted.length)
        }
    }
}
