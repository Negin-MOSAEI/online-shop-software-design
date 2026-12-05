package org.example.model.exception;

public class ConflictException extends DomainException {
    public ConflictException(String message) {
        super(message);
    }
}