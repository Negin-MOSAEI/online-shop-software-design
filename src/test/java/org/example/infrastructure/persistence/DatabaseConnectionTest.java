
package org.example.infrastructure.persistence;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DatabaseMetaData;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseConnectionTest {

    @Test
    void shouldConnectToPostgreSQL() throws Exception {

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertNotNull(connection);
            assertTrue(connection.isValid(3));

            DatabaseMetaData metadata =
                    connection.getMetaData();

            assertEquals(
                    "PostgreSQL",
                    metadata.getDatabaseProductName()
            );
        }
    }
}
