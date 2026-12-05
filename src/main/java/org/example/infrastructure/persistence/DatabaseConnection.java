
package org.example.infrastructure.persistence;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class DatabaseConnection {

    private static final String DB_URL =
            System.getenv("DB_URL");

    private static final String DB_USER =
            System.getenv("DB_USER");

    private static final String DB_PASSWORD =
            System.getenv("DB_PASSWORD");

    private DatabaseConnection() {
        // Utility class: no instances.
    }

    public static Connection getConnection() throws SQLException {

        if (DB_URL == null || DB_URL.isBlank()) {
            throw new IllegalStateException(
                    "DB_URL environment variable is not configured."
            );
        }

        if (DB_USER == null || DB_USER.isBlank()) {
            throw new IllegalStateException(
                    "DB_USER environment variable is not configured."
            );
        }

        if (DB_PASSWORD == null) {
            throw new IllegalStateException(
                    "DB_PASSWORD environment variable is not configured."
            );
        }

        return DriverManager.getConnection(
                DB_URL,
                DB_USER,
                DB_PASSWORD
        );
    }
}
