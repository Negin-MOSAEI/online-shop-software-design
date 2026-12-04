package org.example;

import org.example.cli.ConsolePrinter;
import org.example.cli.InputReader;
import org.example.cli.MainMenuCli;
import org.example.config.AppConfig;

import java.util.Scanner;

public class Main {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        InputReader input = new InputReader(scanner);
        ConsolePrinter printer = new ConsolePrinter();

        try {
            MainMenuCli menu = AppConfig.createMainMenu(input, printer);
            menu.run();
        } finally {
            input.close();
        }
    }
}