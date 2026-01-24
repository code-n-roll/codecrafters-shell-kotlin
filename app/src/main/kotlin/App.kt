import java.io.File
import java.nio.file.Paths
import java.util.Scanner
import kotlin.io.path.exists
import kotlin.io.path.pathString

fun main() {
    val scanner = Scanner(System.`in`)

    while (true) {
        print("$ ")
        val input = scanner.nextLine()
        if (input == "exit") {
            return
        }

        val tokens = tokenize(input)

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

fun tokenize(input: String): List<String> {
    val tokens = mutableListOf<String>()
    var isInsideSingleQuotes = false
    var isInsideDoubleQuotes = false
    var isEscaped = false
    var token = ""
    input.forEachIndexed { index, character ->
        if (character !in listOf('\\', ' ', '\'', '\"') || isEscaped) {
            token += character
            isEscaped = false
        } else {
            when (character) {
                ' ' -> {
                    if (isInsideSingleQuotes || isInsideDoubleQuotes) {
                        token += ' '
                    } else if (token.isNotEmpty()) {
                        tokens += token
                        token = ""
                    }
                }
                '\\' -> {
                    when {
                        isInsideSingleQuotes -> {
                            token += character
                        }
                        isInsideDoubleQuotes -> {
                            if (index + 1 < input.length && input[index + 1] in listOf('$', '`', '\\', '\"', '\n')) {
                                isEscaped = true
                            } else {
                                token += character
                            }
                        }
                        else -> {
                            isEscaped = true
                        }
                    }
                }
                '\'' -> {
                    if (isInsideDoubleQuotes) {
                        token += character
                    } else {
                        isInsideSingleQuotes = !isInsideSingleQuotes
                    }
                }
                '\"' -> {
                    if (isInsideSingleQuotes) {
                        token += character
                    } else {
                        isInsideDoubleQuotes = !isInsideDoubleQuotes
                    }
                }
                else -> {
                    token += character
                }
            }
        }
    }
    tokens += token
    return tokens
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
