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
          if (words[0] == "echo") {
               println(input.split("echo ")[1])
          } else {
               println("$input: command not found")
          }
     }
}
