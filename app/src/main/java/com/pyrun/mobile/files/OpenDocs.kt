package com.pyrun.mobile.files

data class DocRef(val project: String, val file: String) {
    override fun toString() = "$project/$file"
}

/** The list of files open in tabs, in tab order. Persisted as one string; holds no file contents. */
class OpenDocs(private val max: Int = 50) {
    private val list = ArrayList<DocRef>()
    val all: List<DocRef> get() = list

    /** Adds [doc] if needed. When full, the oldest tab other than [doc] is closed. */
    fun open(doc: DocRef) {
        if (doc in list) return
        list += doc
        while (list.size > max) list.removeAt(0)
    }

    /** @return the tab to show next, or null if nothing is left. */
    fun close(doc: DocRef): DocRef? {
        val i = list.indexOf(doc)
        if (i < 0) return list.lastOrNull()
        list.removeAt(i)
        return list.getOrNull(i) ?: list.lastOrNull()
    }

    fun rename(old: DocRef, new: DocRef) {
        val i = list.indexOf(old)
        if (i >= 0) list[i] = new
    }

    fun renameProject(old: String, new: String) {
        for (i in list.indices) if (list[i].project == old) list[i] = list[i].copy(project = new)
    }

    fun retain(exists: (DocRef) -> Boolean) { list.retainAll(exists) }

    fun serialize(): String = list.joinToString("\n")

    fun restore(value: String) {
        list.clear()
        value.split('\n').forEach { line ->
            val parts = line.split('/')
            if (parts.size == 2 && parts.all { it.isNotEmpty() }) open(DocRef(parts[0], parts[1]))
        }
    }
}
