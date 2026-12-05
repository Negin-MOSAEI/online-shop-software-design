package org.example.cli;

public record MenuItem(
        int number,
        String label,
        Runnable action
) {
    public MenuItem {
        if (number < 0) {
            throw new IllegalArgumentException("Menu number cannot be negative.");
        }
        if (label == null || label.isBlank()) {
            throw new IllegalArgumentException("Menu label cannot be blank.");
        }
        if (action == null) {
            throw new IllegalArgumentException("Menu action cannot be null.");
        }
    }
}