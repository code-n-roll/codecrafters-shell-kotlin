import java.io.File
import java.nio.file.Paths
import java.util.Scanner
import kotlin.io.path.exists
import kotlin.io.path.pathString

fun main() {
    val regexArgs = Regex("""("([^"\\]|\\.)*"|'([^'\\]|\\.)*'|\S+)""")
    val scanner = Scanner(System.`in`)

    while (true) {
        print("$ ")
        val input = scanner.nextLine()
        if (input == "exit") {
            return
        }

        val tokens = regexArgs.findAll(
            input
                .replace("''", "")
                .replace("\"\"", "")
        ).map { it.value.trim('"', '\'') }.toList()

        when (val command = tokens[0]) {
            "cd" -> {
                val path = tokens[1]
                if (path == "~") {
                    System.setProperty("user.dir", System.getenv("HOME"))
                    continue
                }

                val isPathAbsolute = Paths.get(path).isAbsolute
                val pathNormalized = if (isPathAbsolute) Paths.get(path) else Paths.get(System.getProperty("user.dir"),path).normalize()
                if (pathNormalized.exists() && pathNormalized.isAbsolute) {
                    System.setProperty("user.dir", pathNormalized.pathString)
//                    println(System.getProperty("user.dir"))
                } else {
                    println("cd: $path: No such file or directory")
                }
            }
            "pwd" -> {
                val workingDir = System.getProperty("user.dir")
                println(workingDir)
            }
            "echo" -> println(tokens.drop(1).joinToString(" "))
            "type" -> {
                if (tokens.size == 1) {
                    continue
                }
                when (val command = tokens[1]) {
                    "type", "echo", "exit", "pwd" -> println("$command is a shell builtin")
                    else -> {
                        val executableFile = findExecutableFile(command)

                        if (executableFile == null) {
                            println("$command: not found")
                        } else {
                            println("$command is ${executableFile.path}")
                        }
                    }
                }
            }
            else -> {
                val args = tokens.drop(1)
                val executableFile = findExecutableFile(command)
                if (executableFile == null) {
                    println("$input: command not found")
                } else {
                    val process = ProcessBuilder(
                        command,
                        *args.toTypedArray()
                    )
                        .redirectErrorStream(true)
                        .start()

                    val output = process.inputStream.bufferedReader().readText()
//                    val exitCode = process.waitFor()
                    print(output)
//                    if (exitCode != 0) {
//                        println("Process terminated with exitCode=$exitCode")
//                    }
                }
            }
        }
    }
}

fun findExecutableFile(command: String): File? {
    val path = System.getenv("PATH")
    val dirs = path.split(":")

    for (dir in dirs) {
        val files = File(dir).listFiles() ?: continue
        files.forEach { file ->
            if (file.name == command && file.canExecute()) {
                return file
            }
        }
    }
    return null
}
