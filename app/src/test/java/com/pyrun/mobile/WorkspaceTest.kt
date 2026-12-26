package com.pyrun.mobile

import com.pyrun.mobile.files.DocRef
import com.pyrun.mobile.files.FileManager
import com.pyrun.mobile.files.OpenDocs
import com.pyrun.mobile.files.ProjectArchive
import com.pyrun.mobile.files.SampleCatalog
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class WorkspaceTest {
    private lateinit var temp: File
    private lateinit var root: File
    private lateinit var staging: File
    private lateinit var fm: FileManager
    private lateinit var archive: ProjectArchive

    @BeforeEach fun setUp() {
        temp = Files.createTempDirectory("pyrun").toFile()
        root = File(temp, "projects")
        staging = File(temp, "staging")
        fm = FileManager(root)
        archive = ProjectArchive(root, maxEntries = 20, maxTotalBytes = 1000, maxFileBytes = 600)
    }
    @AfterEach fun tearDown() { temp.deleteRecursively() }

    private fun zip(vararg entries: Pair<String, String>): ByteArrayInputStream {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            entries.forEach { (name, text) -> z.putNextEntry(ZipEntry(name)); z.write(text.toByteArray()); z.closeEntry() }
        }
        return ByteArrayInputStream(out.toByteArray())
    }
    private fun import(source: ByteArrayInputStream, conflict: ProjectArchive.Conflict = ProjectArchive.Conflict.KEEP_BOTH) =
        archive.import(source, conflict, "default", staging)

    @Test fun `export then import keeps projects and data files`() {
        fm.createProject("p"); fm.createFile("p", "main", "import helper\n"); fm.createFile("p", "helper", "x = 1\n")
        File(root, "p/notes.txt").writeText("data")
        File(root, "p/main.py.tmp").writeText("half")
        val out = ByteArrayOutputStream()
        assertEquals(3, archive.export(listOf("p"), out))
        val result = import(ByteArrayInputStream(out.toByteArray()))
        assertEquals(listOf("p_2"), result.projects)
        assertEquals("x = 1\n", fm.read("p_2", "helper"))
        assertEquals("data", File(root, "p_2/notes.txt").readText())
        assertFalse(File(root, "p_2/main.py.tmp").exists())
    }

    @Test fun `replace overwrites same names and keeps other files`() {
        fm.createProject("p"); fm.createFile("p", "a", "old"); fm.createFile("p", "keep", "k")
        import(zip("p/a.py" to "new"), ProjectArchive.Conflict.REPLACE)
        assertEquals("new", fm.read("p", "a"))
        assertEquals("k", fm.read("p", "keep"))
    }

    @Test fun `traversal and unusable names are skipped`() {
        val result = import(zip(
            "../evil.py" to "x", "p/../../evil.py" to "x", "/abs/a.py" to "x", "p\\a.py" to "x",
            "p/1bad.py" to "x", "bad name/a.py" to "x", "p/.hidden" to "x", "p/ok.py" to "ok"
        ))
        assertEquals(1, result.files)
        assertEquals(7, result.skipped)
        assertFalse(File(temp, "evil.py").exists())
        assertEquals(listOf("p"), fm.listProjects())
    }

    @Test fun `loose files go to the default project`() {
        assertEquals(listOf("default"), import(zip("solo.py" to "1")).projects)
    }

    @Test fun `oversized or corrupt archives change nothing`() {
        assertThrows(IOException::class.java) { import(zip("p/a.py" to "ok", "p/b.py" to "x".repeat(700))) }
        assertThrows(IOException::class.java) { import(zip("p/a.py" to "x".repeat(550), "p/b.py" to "x".repeat(550))) }
        assertThrows(IOException::class.java) { import(ByteArrayInputStream("not a zip".toByteArray())) }
        assertTrue(fm.listProjects().isEmpty())
        assertFalse(staging.exists())
    }

    @Test fun `interrupted save is recovered only when the file is missing`() {
        fm.createProject("p"); fm.createFile("p", "kept", "good")
        File(root, "p/kept.py.tmp").writeText("partial")
        File(root, "p/lost.py.tmp").writeText("only copy")
        assertEquals(listOf("p/lost.py"), fm.recoverInterrupted())
        assertEquals("good", fm.read("p", "kept"))
        assertEquals("only copy", fm.read("p", "lost"))
        assertFalse(File(root, "p/kept.py.tmp").exists())
    }

    @Test fun `rename and delete project`() {
        fm.createProject("a"); fm.createFile("a", "main"); fm.createProject("b")
        assertThrows(IOException::class.java) { fm.renameProject("a", "b") }
        fm.renameProject("a", "c")
        fm.deleteProject("c")
        assertEquals(listOf("b"), fm.listProjects())
    }

    @Test fun `deleting a project does not follow symbolic links`() {
        val outside = File(temp, "outside").apply { mkdirs() }
        File(outside, "precious").writeText("1")
        fm.createProject("p")
        Files.createSymbolicLink(File(root, "p/link").toPath(), outside.toPath())
        fm.deleteProject("p")
        assertTrue(File(outside, "precious").exists())
    }

    @Test fun `open tabs persist, close to a neighbour and stay bounded`() {
        val docs = OpenDocs(max = 3)
        listOf("a", "b", "c", "d").forEach { docs.open(DocRef("p", "$it.py")) }
        assertEquals(3, docs.all.size)
        assertEquals(DocRef("p", "d.py"), docs.close(DocRef("p", "c.py")))
        val restored = OpenDocs().apply { restore(docs.serialize() + "\ngarbage") }
        assertEquals(docs.all, restored.all)
    }

    @Test fun `every sample has a title and a description`() {
        assertTrue(SampleCatalog.ALL.all { it.title.isNotBlank() && it.description.isNotBlank() })
    }

    @Test fun `every bundled sample installs`() {
        val assets = File("src/main/assets").let { if (it.isDirectory) it else File("app/src/main/assets") }
        fm.ensureStarter()
        for (sample in SampleCatalog.ALL) {
            val doc = SampleCatalog.install(sample, fm, "default") { File(assets, it).readText() }
            assertTrue(fm.read(doc.project, doc.file).isNotBlank())
        }
        assertEquals("shapes_project_2",
            SampleCatalog.install(SampleCatalog.ALL.last(), fm, "default") { File(assets, it).readText() }.project)
    }
}
