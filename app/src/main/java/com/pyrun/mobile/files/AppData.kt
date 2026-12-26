package com.pyrun.mobile.files

import java.io.File
import java.nio.file.Files

/** Clearing temporary files and erasing the user's data. Symbolic links are removed, never followed. */
object AppData {
    /** Chaquopy (the Python runtime) keeps its own unpacked files in folders of this name. */
    private const val RUNTIME = "chaquopy"

    /**
     * Empties the cache: shared images, half-finished imports and Python's temporary files. The runtime's own
     * folders stay, apart from the contents of its tmp folder.
     * @return the number of bytes freed.
     */
    fun clearTemporary(cacheDir: File): Long {
        var freed = 0L
        cacheDir.listFiles()?.forEach { child ->
            freed += if (child.name == RUNTIME) emptyFolder(File(child, "tmp")) else delete(child)
        }
        return freed
    }

    /**
     * Removes everything in [filesDir] (projects, and anything scripts wrote) except the Python runtime, then
     * clears the cache. Settings are cleared separately by the caller.
     * @return false if something could not be removed.
     */
    fun deleteAll(filesDir: File, cacheDir: File): Boolean {
        clearTemporary(cacheDir)
        var complete = true
        filesDir.listFiles()?.forEach { child ->
            if (child.name != RUNTIME) {
                delete(child)
                if (child.exists()) complete = false
            }
        }
        return complete
    }

    private fun emptyFolder(dir: File): Long {
        if (isLink(dir)) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { freed += delete(it) }
        return freed
    }

    private fun delete(file: File): Long {
        var freed = 0L
        if (file.isDirectory && !isLink(file)) file.listFiles()?.forEach { freed += delete(it) }
        val size = if (file.isFile && !isLink(file)) file.length() else 0L
        return if (file.delete()) freed + size else freed
    }

    private fun isLink(file: File) = Files.isSymbolicLink(file.toPath())
}
