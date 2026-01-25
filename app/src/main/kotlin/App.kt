import java.io.File
import java.nio.file.Paths
import kotlin.io.path.exists
import kotlin.io.path.pathString
import org.jline.reader.Completer
import org.jline.reader.LineReader
import org.jline.reader.ParsedLine
import org.jline.reader.Candidate
import org.jline.reader.LineReaderBuilder
import org.jline.reader.impl.DefaultParser
import org.jline.terminal.TerminalBuilder

class BuiltinCompleter(private val builtins: List<String>) : Completer {
    override fun complete(reader: LineReader, line: ParsedLine, candidates: MutableList<Candidate>) {
        val word = line.word()          // current word under cursor
        val start = line.wordCursor()   // cursor position within that word (often end)

        val prefix = word.substring(0, start)

        builtins
            .filter { it.startsWith(prefix) }
            .forEach { candidates += Candidate(it) }
    }
}

sealed interface Token {
    val input: String

    data class Word(override val input: String) : Token
    sealed interface Operator : Token {
        data class Redirect(override val input: String) : Operator {
            val isStdErr: Boolean get() = input == "2>" || input == "2>>"
            val isStdOut: Boolean get() = input == ">" || input == ">>" || input == "1>" || input == "1>>"
            val isAppend: Boolean get() = input.endsWith(">>")
        }
    }
}

fun main() {
    val terminal = TerminalBuilder.builder()
        .system(true)
        .build()
    val builtins = listOf("echo", "exit")
    val parser = DefaultParser().apply {
        escapeChars = null
    }

    val reader = LineReaderBuilder.builder()
        .terminal(terminal)
        .completer(BuiltinCompleter(builtins))
        .parser(parser)
        .build()

    while (true) {
        val input = reader.readLine("$ ")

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
                val args = findArgsAsTokens(tokens).joinToString(separator = " ", transform = { it.input })
                redirect(args + "\n", tokens)
                redirect("", tokens, isErr = true)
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
                val args = findArgsAsTokens(tokens).map { it.input }
                val executableFile = findExecutableFile(command)
                if (executableFile == null) {
                    println("$command: command not found")
                } else {
                    val process = ProcessBuilder(command, *args.toTypedArray())
                        .start()

                    val stdout = process.inputStream.bufferedReader().readText()
                    val stderr = process.errorStream.bufferedReader().readText()

                    process.waitFor()

                    redirect(stderr, tokens, isErr = true)
                    redirect(stdout, tokens, isErr = false)
                }
            }
        }
    }
}

fun findArgsAsTokens(tokens: List<Token>): List<Token> {
    val redirectIndex = tokens.indexOfFirst { it is Token.Operator.Redirect }
    val endOfArgs = if (redirectIndex == -1) tokens.size else redirectIndex
    return tokens.subList(1, endOfArgs)
}

fun redirect(
    output: String,
    tokens: List<Token>,
    isErr: Boolean = false,
) {
    val redirectIndex = tokens.indexOfFirst { it is Token.Operator.Redirect && if (isErr) it.isStdErr else it.isStdOut }
    if (redirectIndex == -1) {
        if (output.isNotEmpty()) {
            if (output.last() != '\n') {
                println(output)
            } else {
                print(output)
            }
        }
        return
    }

    val to = tokens.getOrNull(redirectIndex + 1)?.input

    if (to.isNullOrEmpty()) return

    File(to).parentFile?.mkdirs()

    if (output.isEmpty()) {
        if (!File(to).exists()) File(to).writeText(output)
        return
    }

    val redirectOperator = tokens[redirectIndex] as Token.Operator.Redirect
    if (redirectOperator.isAppend) {
        File(to).appendText(output)
    } else {
        File(to).writeText(output)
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
                        if (index + 1 >= input.length || input[index + 1] != '>') {
                            tokens += Token.Operator.Redirect(token)
                            token = ""
                        }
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
