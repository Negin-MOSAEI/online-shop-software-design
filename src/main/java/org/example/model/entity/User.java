package org.example.model.entity;

import org.example.model.enums.UserRole;
import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.example.model.vo.Address;
import org.example.model.vo.ContactInfo;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class User {

    private final String id;
    private final LocalDateTime createdAt;
    private final Map<String, Address> addresses = new LinkedHashMap<>();
    private String fullName;
    private ContactInfo contactInfo;
    private String passwordHash;
    private final UserRole role;
    private boolean active = true;

public User(String id, String fullName, ContactInfo contactInfo,
            String passwordHash, UserRole role) {
    this(id, fullName, contactInfo, passwordHash, role,
            LocalDateTime.now());
}

public User(String id, String fullName, ContactInfo contactInfo,
            String passwordHash, UserRole role, LocalDateTime createdAt) {

    if (id == null || id.isBlank()) {
        throw new ValidationException("User ID cannot be empty.");
    }
    if (fullName == null || fullName.isBlank()) {
        throw new ValidationException("Full name cannot be empty.");
    }
    if (contactInfo == null) {
        throw new ValidationException("Contact info cannot be null.");
    }
    if (passwordHash == null || passwordHash.isBlank()) {
        throw new ValidationException("Password hash cannot be empty.");
    }
    if (role == null) {
        throw new ValidationException("Role cannot be null.");
    }
    if (createdAt == null) {
        throw new ValidationException("Creation date cannot be null.");
    }

    this.id = id.trim();
    this.fullName = fullName.trim();
    this.contactInfo = contactInfo;
    this.passwordHash = passwordHash;
    this.role = role;
    this.createdAt = createdAt;
}

    public void editProfile(String name, ContactInfo contact) {
        if (name == null || name.isBlank()) {
            throw new ValidationException("Name cannot be empty.");
        }
        if (contact == null) {
            throw new ValidationException("Contact cannot be null.");
        }
        this.fullName = name.trim();
        this.contactInfo = contact;
    }

    public void addAddress(Address address) {
        if (address == null) {
            throw new ValidationException("Address cannot be null.");
        }
        if (addresses.containsKey(address.getId())) {
            throw new DomainException("Address already exists.");
        }
        boolean makeDefault = addresses.isEmpty() || address.isDefaultAddress();
        if (makeDefault) {
            for (Map.Entry<String, Address> entry : addresses.entrySet()) {
                entry.setValue(entry.getValue().withDefaultStatus(false));
            }
        }
        addresses.put(address.getId(), address.withDefaultStatus(makeDefault));
    }

    public void updateAddress(Address updated) {
        if (updated == null) {
            throw new ValidationException("Address cannot be null.");
        }
        Address existing = addresses.get(updated.getId());
        if (existing == null) {
            throw new DomainException("Address does not exist.");
        }
        addresses.put(updated.getId(), updated.withDefaultStatus(existing.isDefaultAddress()));
    }

    public void removeAddress(String addressId) {
        if (addressId == null || addressId.isBlank()) {
            throw new ValidationException("Address ID cannot be empty.");
        }
        Address removed = addresses.remove(addressId.trim());
        if (removed == null) {
            throw new DomainException("Address does not exist.");
        }
        if (removed.isDefaultAddress() && !addresses.isEmpty()) {
            setDefaultAddress(addresses.keySet().iterator().next());
        }
    }

    public void setDefaultAddress(String addressId) {
        if (addressId == null || addressId.isBlank()) {
            throw new ValidationException("Address ID cannot be empty.");
        }
        String id = addressId.trim();
        if (!addresses.containsKey(id)) {
            throw new DomainException("Address does not exist.");
        }
        for (Map.Entry<String, Address> entry : addresses.entrySet()) {
            entry.setValue(entry.getValue().withDefaultStatus(entry.getKey().equals(id)));
        }
    }

    public Address getAddress(String addressId) {
        if (addressId == null || addressId.isBlank()) {
            throw new ValidationException("Address ID cannot be empty.");
        }
        Address address = addresses.get(addressId.trim());
        if (address == null) {
            throw new DomainException("Address does not exist.");
        }
        return address;
    }

    public List<Address> getAddresses() {
        return List.copyOf(addresses.values());
    }

    public Address getDefaultAddress() {
        for (Address a : addresses.values()) {
            if (a.isDefaultAddress()) return a;
        }
        return null;
    }

    public void changePasswordHash(String hash) {
        if (hash == null || hash.isBlank()) {
            throw new ValidationException("Password hash cannot be empty.");
        }
        this.passwordHash = hash.trim();
    }

    public void deactivate() { active = false; }
    public void activate() { active = true; }

    public String getId() { return id; }
    public String getFullName() { return fullName; }
    public ContactInfo getContactInfo() { return contactInfo; }
    public String getPasswordHash() { return passwordHash; }
    public UserRole getRole() { return role; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public boolean isActive() { return active; }
}
