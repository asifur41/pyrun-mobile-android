package com.pyrun.mobile

import com.pyrun.mobile.files.AppData
import com.pyrun.mobile.files.FileManager
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File
import java.nio.file.Files

class AppDataTest {
    private lateinit var temp: File
    private lateinit var files: File
    private lateinit var cache: File

    @BeforeEach fun setUp() {
        temp = Files.createTempDirectory("pyrun").toFile()
        files = File(temp, "files").apply { mkdirs() }
        cache = File(temp, "cache").apply { mkdirs() }
    }
    @AfterEach fun tearDown() { temp.deleteRecursively() }

    private fun make(path: String, text: String = "12345") =
        File(temp, path).apply { parentFile!!.mkdirs(); writeText(text) }

    @Test fun `clearing temporary files leaves projects and the runtime`() {
        val project = make("files/projects/p/main.py")
        val runtime = make("cache/chaquopy/keep.bin")
        make("cache/chaquopy/tmp/t1")
        make("cache/shared/1/main.png")
        make("cache/import/x")
        assertEquals(15L, AppData.clearTemporary(cache))
        assertTrue(project.exists())
        assertTrue(runtime.exists())
        assertTrue(File(cache, "chaquopy/tmp").isDirectory)
        assertEquals(listOf("chaquopy"), cache.list()!!.toList())
    }

    @Test fun `deleting all data leaves only the runtime`() {
        make("files/projects/p/main.py")
        make("files/written_by_a_script.txt")
        make("files/chaquopy/stdlib.imy")
        make("cache/shared/1/main.png")
        assertTrue(AppData.deleteAll(files, cache))
        assertEquals(listOf("chaquopy"), files.list()!!.toList())
        assertTrue(cache.list()!!.isEmpty())
        // The app can start again from nothing.
        val manager = FileManager(File(files, "projects")).also { it.ensureStarter() }
        assertEquals(listOf("main.py"), manager.listFiles(FileManager.DEFAULT_PROJECT))
    }

    @Test fun `symbolic links are removed, not followed`() {
        val precious = make("outside/precious")
        File(files, "projects").mkdirs()
        Files.createSymbolicLink(File(files, "projects/link").toPath(), precious.parentFile!!.toPath())
        Files.createSymbolicLink(File(cache, "link").toPath(), precious.parentFile!!.toPath())
        assertTrue(AppData.deleteAll(files, cache))
        assertTrue(precious.exists())
    }
}
