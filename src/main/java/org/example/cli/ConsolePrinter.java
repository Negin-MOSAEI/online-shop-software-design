package org.example.cli;

public class ConsolePrinter {

    public void printTitle(String title) {
        System.out.println();
        System.out.println("========================================");
        System.out.println(title);
        System.out.println("========================================");
    }

    public void printMessage(String message) {
        System.out.println(message);
    }

    public void printError(String message) {
        System.out.println("Error: " + message);
    }

    public void printSuccess(String message) {
        System.out.println("Success: " + message);
    }

    public void printSeparator() {
        System.out.println("----------------------------------------");
    }

    public void printMenuItem(int number, String description) {
        System.out.println(number + ". " + description);
    }
}
