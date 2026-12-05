
package org.example.model.vo;

import org.example.model.exception.ValidationException;

import java.util.Objects;

public final class Address {

    private static final String POSTAL_CODE_REGEX = "^[0-9]{10}$";
    private static final String PHONE_REGEX = "^09[0-9]{9}$";

    private final String id;
    private final String title;
    private final String recipientName;
    private final String province;
    private final String city;
    private final String street;
    private final String postalCode;
    private final String phoneNumber;
    private final boolean defaultAddress;

    public Address(String id, String title, String recipientName,
                   String province, String city, String street,
                   String postalCode, String phoneNumber,
                   boolean defaultAddress) {

        this.id = requireText(id, "Address ID");
        this.title = requireText(title, "Address title");
        this.recipientName = requireText(recipientName, "Recipient name");
        this.province = requireText(province, "Province");
        this.city = requireText(city, "City");
        this.street = requireText(street, "Street");

        this.postalCode = requireText(postalCode, "Postal code");

        if (!this.postalCode.matches(POSTAL_CODE_REGEX)) {
            throw new ValidationException(
                    "Postal code must contain exactly 10 digits."
            );
        }

        this.phoneNumber = requireText(phoneNumber, "Phone number");

        if (!this.phoneNumber.matches(PHONE_REGEX)) {
            throw new ValidationException(
                    "Phone number must be a valid Iranian mobile number (e.g. 09123456789)."
            );
        }

        this.defaultAddress = defaultAddress;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(field + " cannot be empty.");
        }

        return value.trim();
    }

    public Address withDefaultStatus(boolean status) {
        return new Address(
                id, title, recipientName, province, city,
                street, postalCode, phoneNumber, status
        );
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getRecipientName() {
        return recipientName;
    }

    public String getProvince() {
        return province;
    }

    public String getCity() {
        return city;
    }

    public String getStreet() {
        return street;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public boolean isDefaultAddress() {
        return defaultAddress;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }

        if (!(object instanceof Address)) {
            return false;
        }

        Address address = (Address) object;
        return id.equals(address.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
