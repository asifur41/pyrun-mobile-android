package com.pyrun.mobile.files

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * ZIP export, import, backup and restore. Entries are "project/path/file". Nothing in a ZIP is trusted:
 * names are checked, sizes are limited, and everything is unpacked to a staging folder first so a broken
 * or oversized archive changes nothing.
 */
class ProjectArchive(
    private val root: File,
    private val maxEntries: Int = 2000,
    private val maxTotalBytes: Long = 50L * 1024 * 1024,
    private val maxFileBytes: Long = 10L * 1024 * 1024
) {
    /** What happens when an imported project has the same name as an existing one. */
    enum class Conflict { KEEP_BOTH, REPLACE }

    /** @property projects names the imported projects ended up with. */
    data class ImportResult(val projects: List<String>, val files: Int, val skipped: Int)

    private val projectName = Regex("[A-Za-z_][A-Za-z0-9_]{0,63}")
    private val segment = Regex("[A-Za-z0-9_][A-Za-z0-9._ -]{0,127}")

    /** Writes the given projects. @return how many files were added. */
    fun export(projects: List<String>, out: OutputStream): Int {
        var count = 0
        ZipOutputStream(out).use { zip ->
            for (project in projects) {
                require(projectName.matches(project)) { "Invalid project name" }
                val dir = File(root, project)
                val files = dir.walkTopDown()
                    .onEnter { !Files.isSymbolicLink(it.toPath()) }
                    .filter { it.isFile && !Files.isSymbolicLink(it.toPath()) && !it.name.endsWith(".tmp") }
                    .sortedBy { it.path }
                for (file in files) {
                    val name = "$project/" + file.relativeTo(dir).path.replace(File.separatorChar, '/')
                    if (safeParts(name, null) == null) continue
                    zip.putNextEntry(ZipEntry(name))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                    count++
                }
            }
        }
        return count
    }

    /** Path parts of a safe entry, or null. A bare "file.py" is placed in [defaultProject] when one is given. */
    fun safeParts(entry: String, defaultProject: String?): List<String>? {
        if (entry.length > 300 || entry.startsWith("/") || '\\' in entry) return null
        var parts = entry.split('/')
        if (parts.size == 1 && defaultProject != null) parts = listOf(defaultProject, parts[0])
        if (parts.size < 2 || parts.size > 8) return null
        if (!projectName.matches(parts[0])) return null
        if (parts.drop(1).any { !segment.matches(it) }) return null // also rejects "." and ".."
        val last = parts.last()
        if (last.endsWith(".tmp")) return null
        // Top-level .py files must be importable, the same rule the editor applies.
        if (parts.size == 2 && last.endsWith(FileManager.EXT) && !projectName.matches(last.removeSuffix(FileManager.EXT))) return null
        return parts
    }

    fun import(input: InputStream, conflict: Conflict, defaultProject: String, staging: File): ImportResult {
        staging.deleteRecursively()
        if (!staging.mkdirs()) throw IOException("Cannot prepare the import")
        try {
            var entries = 0
            var files = 0
            var skipped = 0
            var total = 0L
            val projects = LinkedHashSet<String>()
            try {
                ZipInputStream(input).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (++entries > maxEntries) throw IOException("Too many files in the ZIP (limit $maxEntries)")
                        if (entry.isDirectory) continue
                        val parts = safeParts(entry.name, defaultProject)
                        if (parts == null) { skipped++; continue }
                        val target = File(staging, parts.joinToString(File.separator))
                        val parent = target.parentFile!!
                        if (target.isDirectory || (!parent.isDirectory && !parent.mkdirs())) { skipped++; continue }
                        var size = 0L
                        target.outputStream().use { out ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                val n = zip.read(buffer)
                                if (n < 0) break
                                size += n
                                total += n
                                if (size > maxFileBytes) throw IOException("A file in the ZIP is too large")
                                if (total > maxTotalBytes) throw IOException("The ZIP is too large when unpacked")
                                out.write(buffer, 0, n)
                            }
                        }
                        projects += parts[0]
                        files++
                    }
                }
            } catch (e: ZipException) {
                throw IOException("Not a valid ZIP file")
            } catch (e: IllegalArgumentException) { // thrown for entry names that are not valid UTF-8
                throw IOException("Not a valid ZIP file")
            }
            if (files == 0) throw IOException("No usable files found in that ZIP")

            val names = projects.map { install(File(staging, it), it, conflict) }
            return ImportResult(names, files, skipped)
        } finally {
            staging.deleteRecursively()
        }
    }

    private fun install(source: File, name: String, conflict: Conflict): String {
        var finalName = name
        if (conflict == Conflict.KEEP_BOTH) {
            var i = 2
            while (File(root, finalName).exists()) finalName = "${name.take(60)}_${i++}"
        }
        val rootPath = root.canonicalPath + File.separator
        val destination = File(root, finalName)
        source.walkTopDown().filter { it.isFile }.forEach { file ->
            val target = File(destination, file.relativeTo(source).path)
            // Guards against a symbolic link already inside the project pointing somewhere else.
            if (Files.isSymbolicLink(target.toPath())) target.delete()
            if (!target.canonicalPath.startsWith(rootPath)) throw IOException("Unsafe path in the ZIP")
            val parent = target.parentFile!!
            if (!parent.isDirectory && !parent.mkdirs()) throw IOException("Cannot write ${file.name}")
            file.copyTo(target, overwrite = true)
        }
        return finalName
    }
}
