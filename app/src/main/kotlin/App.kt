import java.io.File
import java.nio.file.Paths
import java.util.Scanner
import kotlin.io.path.exists
import kotlin.io.path.pathString

sealed interface Token {
    val input: String

    data class Word(override val input: String) : Token
    sealed interface Operator : Token {
        data class RedirectOut(override val input: String) : Operator
    }
}

fun main() {
    val scanner = Scanner(System.`in`)

    while (true) {
        print("$ ")
        val input = scanner.nextLine()
        if (input == "exit") {
            return
        }

        val tokens = tokenize(input)
        if (tokens.isEmpty() || tokens[0].input.isBlank()) {
            continue
        }

        when (val command = tokens[0].input) {
            "cd" -> {
                val path = tokens[1].input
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
                redirect(workingDir, tokens)
            }
            "echo" -> {
                val args = tokens.drop(1).joinToString(" ") { it.input }
                redirect(args, tokens)
            }
            "type" -> {
                if (tokens.size == 1) {
                    continue
                }
                when (val command = tokens[1].input) {
                    "type", "echo", "exit", "pwd" -> redirect("$command is a shell builtin", tokens)
                    else -> {
                        val executableFile = findExecutableFile(command)

                        if (executableFile == null) {
                            redirect("$command: not found", tokens)
                        } else {
                            redirect("$command is ${executableFile.path}", tokens)
                        }
                    }
                }
            }
            else -> {
                val redirectIndex = tokens.indexOfFirst { it is Token.Operator.RedirectOut }
                val endOfArgs = if (redirectIndex == -1) tokens.size else redirectIndex
                val args = tokens.subList(1,endOfArgs).map { it.input }
                val executableFile = findExecutableFile(command)
                if (executableFile == null) {
                    println("$input: command not found")
                } else {
                    val process = ProcessBuilder(command, *args.toTypedArray())
                        .redirectErrorStream(true)
                        .start()

                    val output = process.inputStream.bufferedReader().readText()

                    if (process.waitFor() != 0) {
                        println(output.split("\n").take(1).joinToString())
                        continue
                    }

                    redirect(output, tokens)
                }
            }
        }
    }
}

fun redirect(
    output: String,
    tokens: List<Token>,
) {
    val isRedirectOut = tokens.any { it is Token.Operator.RedirectOut }
    if (!isRedirectOut) {
        println(output)
        return
    }

    val command = tokens[0]

    for (i in 0..tokens.size-2) {
        when (tokens[i]) {
            is Token.Operator.RedirectOut -> {
                var from = tokens[i-1].input.trim()
                val to = tokens[i+1].input.trim()

                if (from == command.input && from in listOf("pwd", "type")) {
                    from = output
                }

                if (File(from).isFile) {
                    File(from).bufferedReader().use { read ->
                        File(to).bufferedWriter().use { write ->
                            read.useLines { lines -> write.write(lines.joinToString()) }
                        }
                    }
                } else {
                    File(to).bufferedWriter().use {
                        it.write(from)
                    }
                }
            }
            is Token.Word -> Unit
        }
    }
}

fun tokenize(input: String): List<Token> {
    val tokens = mutableListOf<Token>()
    var isInsideSingleQuotes = false
    var isInsideDoubleQuotes = false
    var isEscaped = false
    var token = ""
    input.forEachIndexed { index, character ->
        if (character !in listOf('\\', ' ', '\'', '\"', '>') || isEscaped) {
            token += character
            isEscaped = false
        } else {
            when (character) {
                '>' -> {
                    if (isInsideSingleQuotes || isInsideDoubleQuotes) {
                        token += character
                    } else {
                        token += character
                        tokens += Token.Operator.RedirectOut(token)
                        token = ""
                    }
                }
                ' ' -> {
                    if (isInsideSingleQuotes || isInsideDoubleQuotes) {
                        token += character
                    } else if (token.isNotEmpty()) {
                        tokens += Token.Word(token)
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
    tokens += Token.Word(token)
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
