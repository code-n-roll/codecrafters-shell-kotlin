import java.util.Scanner

fun main() {
     while (true) {
          print("$ ")
          val scanner = Scanner(System.`in`)
          val input = scanner.nextLine()
          if (input == "exit") {
               return
          }
          println("$input: command not found")
     }
}
