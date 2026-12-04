package org.example.infrastructure.persistence.jdbc;

/**
 * Represents a database or persistence infrastructure failure.
 */
public class PersistenceException extends IllegalStateException {

    public PersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}