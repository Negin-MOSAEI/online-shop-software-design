package org.example.service;

import org.example.model.entity.User;
import org.example.model.enums.UserRole;
import org.example.model.exception.DomainException;
import org.example.model.vo.Address;
import org.example.model.vo.ContactInfo;
import org.example.repository.AddressRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AddressServiceTest {

    private User user;
    private FakeAddressRepository addressRepository;
    private AddressService addressService;

    @BeforeEach
    void setUp() {
        user = new User(
                "user-1",
                "Test User",
                new ContactInfo("test@example.com", "09123456789"),
                "password-hash",
                UserRole.CUSTOMER
        );

        user.addAddress(createAddress("address-1", true));
        user.addAddress(createAddress("address-2", false));

        AuthorizationPolicy policy = new AuthorizationPolicy();
        SessionContext sessionContext = new SessionContext(policy);
        sessionContext.startSession(user);

        addressRepository = new FakeAddressRepository();
        addressService = new AddressService(
                addressRepository,
                sessionContext
        );
    }

    @Test
    void removeAddressShouldNormalizeIdAndSelectCorrectReplacement() {
        addressService.removeAddress(" address-1 ");

        assertEquals("address-1", addressRepository.deletedAddressId);
        assertEquals("address-2", addressRepository.replacementAddressId);

        assertEquals(1, user.getAddresses().size());
        assertEquals("address-2", user.getDefaultAddress().getId());
    }

    @Test
    void removeAddressShouldNotCallRepositoryForUnknownAddress() {
        assertThrows(
                DomainException.class,
                () -> addressService.removeAddress("missing-address")
        );

        assertFalse(addressRepository.deleteCalled);
        assertEquals(2, user.getAddresses().size());
    }

    @Test
    void removeAddressShouldPreserveUserWhenPersistenceFails() {
        addressRepository.failOnDelete = true;

        assertThrows(
                IllegalStateException.class,
                () -> addressService.removeAddress("address-1")
        );

        assertTrue(addressRepository.deleteCalled);
        assertEquals(2, user.getAddresses().size());
        assertEquals("address-1", user.getDefaultAddress().getId());
    }

    private Address createAddress(String id, boolean isDefault) {
        return new Address(
                id,
                "Home",
                "Test User",
                "Tehran",
                "Tehran",
                "Main Street",
                "1234567890",
                "09123456789",
                isDefault
        );
    }

    private static class FakeAddressRepository implements AddressRepository {

        private boolean deleteCalled;
        private boolean failOnDelete;
        private String deletedAddressId;
        private String replacementAddressId;

        @Override
        public List<Address> findByUserId(String userId) {
            return List.of();
        }

        @Override
        public void save(String userId, Address address) {
        }

        @Override
        public void update(String userId, Address address) {
        }

        @Override
        public void delete(
                String userId,
                String addressId,
                String newDefaultAddressId
        ) {
            deleteCalled = true;
            deletedAddressId = addressId;
            replacementAddressId = newDefaultAddressId;

            if (failOnDelete) {
                throw new IllegalStateException("Simulated database failure.");
            }
        }

        @Override
        public void setDefault(String userId, String addressId) {
        }
    }
}