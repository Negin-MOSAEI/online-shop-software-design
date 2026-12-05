package org.example.infrastructure.persistence;

import java.sql.Connection;
import java.sql.SQLException;

public class EnvConnectionProvider implements ConnectionProvider {

    @Override
    public Connection getConnection() throws SQLException {
        return DatabaseConnection.getConnection();
    }
}