package org.example.service;

import org.example.model.entity.User;
import org.example.model.vo.Address;
import org.example.repository.AddressRepository;

public class AddressService {

    private final AddressRepository addressRepository;
    private final SessionContext sessionContext;

    public AddressService(
            AddressRepository addressRepository,
            SessionContext sessionContext
    ) {
        if (addressRepository == null || sessionContext == null) {
            throw new IllegalArgumentException(
                    "AddressService dependencies cannot be null.");
        }

        this.addressRepository = addressRepository;
        this.sessionContext = sessionContext;
    }

    public void addAddress(Address address) {
        User user = sessionContext.getCurrentUser();

        user.addAddress(address);
        Address storedAddress = user.getAddress(address.getId());

        addressRepository.save(user.getId(), storedAddress);
    }

    public void updateAddress(Address address) {
        User user = sessionContext.getCurrentUser();

        user.updateAddress(address);
        Address updatedAddress = user.getAddress(address.getId());

        addressRepository.update(user.getId(), updatedAddress);
    }

    public void removeAddress(String addressId) {
        User user = sessionContext.getCurrentUser();

        // getAddress validates the ID and returns the matching address.
        Address removed = user.getAddress(addressId);
        String normalizedAddressId = removed.getId();

        String replacementId = null;

        if (removed.isDefaultAddress()) {
            replacementId = user.getAddresses().stream()
                    .filter(address ->
                            !address.getId().equals(normalizedAddressId))
                    .map(Address::getId)
                    .findFirst()
                    .orElse(null);
        }

        // Persist first so a database failure does not mutate the user.
        addressRepository.delete(
                user.getId(), normalizedAddressId, replacementId);

        user.removeAddress(normalizedAddressId);
    }

    public void setDefaultAddress(String addressId) {
        User user = sessionContext.getCurrentUser();

        addressRepository.setDefault(user.getId(), addressId);
        user.setDefaultAddress(addressId);
    }
}