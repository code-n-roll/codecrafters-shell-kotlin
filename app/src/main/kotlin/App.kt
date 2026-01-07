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
                when (words[1]) {
                    "type", "echo", "exit" -> println("${words[1]} is a shell builtin")
                    else -> println("${words[1]}: not found")
                }
            }
            else -> println("$input: command not found")
        }
    }
}
