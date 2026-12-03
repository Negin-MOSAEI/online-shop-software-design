package org.example.model.vo;

import org.example.model.exception.ValidationException;

public final class ShippingAddress {

    private final String recipientName;
    private final String phoneNumber;
    private final String province;
    private final String city;
    private final String street;
    private final String postalCode;

    public ShippingAddress(Address address) {
        if (address == null) {
            throw new ValidationException("Address cannot be null.");
        }
        this.recipientName = address.getRecipientName();
        this.phoneNumber = address.getPhoneNumber();
        this.province = address.getProvince();
        this.city = address.getCity();
        this.street = address.getStreet();
        this.postalCode = address.getPostalCode();
    }

    public String getRecipientName() { return recipientName; }
    public String getPhoneNumber() { return phoneNumber; }
    public String getProvince() { return province; }
    public String getCity() { return city; }
    public String getStreet() { return street; }
    public String getPostalCode() { return postalCode; }

    @Override
    public String toString() {
        return recipientName + " (" + phoneNumber + ") - "
                + province + ", " + city + ", " + street
                + " | PostalCode: " + postalCode;
    }
}
