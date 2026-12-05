package org.example.infrastructure.persistence.memory;

import org.example.model.vo.Address;
import org.example.repository.AddressRepository;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class InMemoryAddressRepository implements AddressRepository {

    private final Map<String, Map<String, Address>> addressesByUser =
            new LinkedHashMap<>();

    @Override
    public List<Address> findByUserId(String userId) {
        Map<String, Address> addresses =
                addressesByUser.getOrDefault(userId, Map.of());

        return addresses.values().stream()
                .sorted(Comparator.comparing(
                        Address::isDefaultAddress).reversed())
                .toList();
    }

    @Override
    public void save(String userId, Address address) {
        Map<String, Address> addresses = addressesByUser.computeIfAbsent(
                userId, ignored -> new LinkedHashMap<>());

        boolean makeDefault = address.isDefaultAddress()
                || addresses.isEmpty();

        if (makeDefault) {
            addresses.replaceAll(
                    (id, existing) -> existing.withDefaultStatus(false));
        }

        addresses.put(
                address.getId(),
                address.withDefaultStatus(makeDefault));
    }

    @Override
    public void update(String userId, Address address) {
        Map<String, Address> addresses = getUserAddresses(userId);

        if (!addresses.containsKey(address.getId())) {
            throw new IllegalStateException(
                    "Address not found for this user.");
        }

        if (address.isDefaultAddress()) {
            addresses.replaceAll(
                    (id, existing) -> existing.withDefaultStatus(false));
        }

        addresses.put(address.getId(), address);
    }

    @Override
    public void delete(
            String userId,
            String addressId,
            String newDefaultAddressId
    ) {
        Map<String, Address> addresses = getUserAddresses(userId);

        if (!addresses.containsKey(addressId)) {
            throw new IllegalStateException(
                    "Address not found for this user.");
        }

        if (newDefaultAddressId != null
                && !addresses.containsKey(newDefaultAddressId)) {
            throw new IllegalStateException(
                    "Replacement address not found.");
        }

        addresses.remove(addressId);

        if (newDefaultAddressId != null) {
            addresses.replaceAll(
                    (id, address) -> address.withDefaultStatus(
                            id.equals(newDefaultAddressId)));
        }
    }

    @Override
    public void setDefault(String userId, String addressId) {
        Map<String, Address> addresses = getUserAddresses(userId);

        if (!addresses.containsKey(addressId)) {
            throw new IllegalStateException(
                    "Address not found for this user.");
        }

        addresses.replaceAll(
                (id, address) -> address.withDefaultStatus(
                        id.equals(addressId)));
    }

    private Map<String, Address> getUserAddresses(String userId) {
        Map<String, Address> addresses = addressesByUser.get(userId);

        if (addresses == null) {
            throw new IllegalStateException(
                    "No addresses found for this user.");
        }

        return addresses;
    }
}
