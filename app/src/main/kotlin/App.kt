import java.io.File
import java.util.Scanner

fun main() {
    while (true) {
        print("$ ")
        val scanner = Scanner(System.`in`)
        val input = scanner.nextLine()
        if (input == "exit") {
            return
        }

        val words = input.split(" ").filter { it.isNotEmpty() }
        when {
            words[0] == "echo" -> println(input.split("echo ")[1])
            words[0] == "type" -> {
                when (val command = words[1]) {
                    "type", "echo", "exit" -> println("$command is a shell builtin")
                    else -> {
                        val executableFile = findExecutableFile(command)

                        if (executableFile == null) {
                            println("${command}: not found")
                        } else {
                            println("$command is ${executableFile.path}")
                        }
                    }
                }
            }
            else -> println("$input: command not found")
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
