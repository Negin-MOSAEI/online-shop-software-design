package org.example.model.exception;

public class ValidationException extends DomainException {
    public ValidationException(String message) {
        super(message);
    }
}
