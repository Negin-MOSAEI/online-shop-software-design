
package org.example.model.vo;

import org.example.model.exception.ValidationException;

import java.util.Locale;
import java.util.Objects;

public final class ContactInfo {

    private static final String EMAIL_REGEX =
            "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";

    private static final String PHONE_REGEX =
            "^09[0-9]{9}$";

    private final String email;
    private final String phoneNumber;

    public ContactInfo(String email, String phoneNumber) {
        this.email = validateEmail(email);
        this.phoneNumber = validatePhoneNumber(phoneNumber);

        if (this.email == null && this.phoneNumber == null) {
            throw new ValidationException(
                    "At least one contact method (email or phone) is required."
            );
        }
    }

    private static String validateEmail(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        String normalized = value.trim().toLowerCase(Locale.ROOT);

        if (!normalized.matches(EMAIL_REGEX)) {
            throw new ValidationException("Email format is invalid.");
        }

        return normalized;
    }

    private static String validatePhoneNumber(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        String normalized = value.trim();

        if (!normalized.matches(PHONE_REGEX)) {
            throw new ValidationException(
                    "Phone number must be a valid Iranian mobile number (e.g. 09123456789)."
            );
        }

        return normalized;
    }

    public String getEmail() {
        return email;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }

        if (!(object instanceof ContactInfo)) {
            return false;
        }

        ContactInfo info = (ContactInfo) object;

        return Objects.equals(email, info.email)
                && Objects.equals(phoneNumber, info.phoneNumber);
    }

    @Override
    public int hashCode() {
        return Objects.hash(email, phoneNumber);
    }
}
