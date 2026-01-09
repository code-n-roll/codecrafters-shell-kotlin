import java.io.File
import java.util.Scanner

fun main() {
    val regexArgs = Regex("""("([^"\\]|\\.)*"|'([^'\\]|\\.)*'|\S+)""")

    while (true) {
        print("$ ")
        val scanner = Scanner(System.`in`)
        val input = scanner.nextLine()
        if (input == "exit") {
            return
        }

        val tokens = regexArgs.findAll(input).map {
            it.value.trim('"', '\'')
        }.toList()
        when {
            tokens[0] == "echo" -> println(input.split("echo ")[1])
            tokens[0] == "type" -> {
                if (tokens.size == 1) {
                    continue
                }
                when (val command = tokens[1]) {
                    "type", "echo", "exit" -> println("$command is a shell builtin")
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
                val programName = tokens[0]
                val args = tokens.drop(1)
                val executableFile = findExecutableFile(programName)
                if (executableFile == null) {
                    println("$input: command not found")
                } else {
                    val process = ProcessBuilder(
                        programName,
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
