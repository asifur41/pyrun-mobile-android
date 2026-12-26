package com.pyrun.mobile.files

/** Sample programs bundled in assets/samples. A sample with several files opens as its own project. */
data class Sample(val title: String, val project: String, val files: List<String>, val description: String)

object SampleCatalog {
    val ALL = listOf(
        Sample("Hello, world", "hello", listOf("hello.py"),
            "Print a line of text. The smallest Python program."),
        Sample("Ask for input()", "greeting", listOf("greeting.py"),
            "Read your name and age with input() and reply."),
        Sample("Number guessing game", "guessing_game", listOf("guessing_game.py"),
            "Guess a secret number with hints, using a loop."),
        Sample("Lists and comprehensions", "lists_demo", listOf("lists_demo.py"),
            "Sort, filter and total a list with comprehensions."),
        Sample("Classes and dataclasses", "classes_demo", listOf("classes_demo.py"),
            "Define classes, and shorter ones with @dataclass."),
        Sample("Reading and writing files", "files_demo", listOf("files_demo.py"),
            "Save text to a file in the project and read it back."),
        Sample("Exceptions", "errors_demo", listOf("errors_demo.py"),
            "Catch a divide-by-zero with try and except."),
        Sample("Two files with import", "shapes_project", listOf("main.py", "shapes.py"),
            "Two files: main.py imports functions from shapes.py. Opens as a new project.")
    )

    fun assetPath(sample: Sample, file: String): String =
        if (sample.files.size > 1) "samples/${sample.project}/$file" else "samples/$file"

    /**
     * Copies a sample into the workspace and returns the file to show.
     * A single file goes into [currentProject]; several files get a new project so their imports work.
     */
    fun install(sample: Sample, files: FileManager, currentProject: String, read: (String) -> String): DocRef {
        val contents = sample.files.map { it to read(assetPath(sample, it)) }
        if (sample.files.size == 1) {
            val (file, text) = contents.single()
            val name = files.uniqueName(currentProject, file)
            files.write(currentProject, name, text)
            return DocRef(currentProject, name)
        }
        var project = sample.project
        var i = 2
        while (project in files.listProjects()) project = "${sample.project}_${i++}"
        files.createProject(project)
        contents.forEach { (file, text) -> files.write(project, file, text) }
        return DocRef(project, sample.files.first())
    }
}
