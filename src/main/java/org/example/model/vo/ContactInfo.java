package org.example.model.vo;

import org.example.model.exception.ValidationException;
import java.util.Objects;

public final class ContactInfo {

    private final String email;
    private final String phoneNumber;

    public ContactInfo(String email, String phoneNumber) {
        this.email = validateEmail(email);
        this.phoneNumber = validatePhoneNumber(phoneNumber);
    }

    private static String validateEmail(String value) {
        if (value == null || value.isBlank()) {
            throw new ValidationException("Email cannot be empty.");
        }
        String normalized = value.trim().toLowerCase();
        if (!normalized.contains("@") || !normalized.contains(".")) {
            throw new ValidationException("Email format is invalid.");
        }
        return normalized;
    }

    private static String validatePhoneNumber(String value) {
        if (value == null || value.isBlank()) {
            throw new ValidationException("Phone number cannot be empty.");
        }
        String normalized = value.trim();
        if (normalized.length() < 7) {
            throw new ValidationException("Phone number is too short.");
        }
        return normalized;
    }

    public String getEmail() { return email; }
    public String getPhoneNumber() { return phoneNumber; }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof ContactInfo)) {
            return false;
        }
        ContactInfo info = (ContactInfo) object;
        return email.equals(info.email) && phoneNumber.equals(info.phoneNumber);
    }

    @Override
    public int hashCode() {
        return Objects.hash(email, phoneNumber);
    }
}
