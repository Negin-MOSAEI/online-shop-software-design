
package org.example.infrastructure.persistence.jdbc;

import org.example.infrastructure.persistence.DatabaseConnection;
import org.example.model.entity.User;
import org.example.model.enums.UserRole;
import org.example.model.vo.Address;
import org.example.model.vo.ContactInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JdbcAddressRepositoryTest {

    private final JdbcAddressRepository addressRepository =
            new JdbcAddressRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private final JdbcUserRepository userRepository =
            new JdbcUserRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private String userId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID().toString();

        User user = new User(
                userId,
                "Address Test User",
                new ContactInfo(
                        "address-" + userId + "@example.com",
                        null
                ),
                "test-password-hash",
                UserRole.CUSTOMER
        );

        userRepository.save(user);
    }

    @AfterEach
    void tearDown() {
        userRepository.deleteById(userId);
    }

    @Test
    void shouldSaveAndFindAddresses() {
        Address home = createAddress("Home", true);
        Address work = createAddress("Work", false);

        addressRepository.save(userId, home);
        addressRepository.save(userId, work);

        List<Address> addresses =
                addressRepository.findByUserId(userId);

        assertEquals(2, addresses.size());

        assertEquals(home.getId(), addresses.get(0).getId());
        assertTrue(addresses.get(0).isDefaultAddress());

        assertEquals(work.getId(), addresses.get(1).getId());
        assertFalse(addresses.get(1).isDefaultAddress());
    }

    @Test
    void shouldMakeFirstAddressDefaultAutomatically() {
        Address address = createAddress("Home", false);

        addressRepository.save(userId, address);

        List<Address> addresses =
                addressRepository.findByUserId(userId);

        assertEquals(1, addresses.size());
        assertTrue(addresses.get(0).isDefaultAddress());
    }

    @Test
    void shouldChangeDefaultAddress() {
        Address home = createAddress("Home", true);
        Address work = createAddress("Work", false);

        addressRepository.save(userId, home);
        addressRepository.save(userId, work);

        addressRepository.setDefault(userId, work.getId());

        List<Address> addresses =
                addressRepository.findByUserId(userId);

        Address savedHome = findAddress(addresses, home.getId());
        Address savedWork = findAddress(addresses, work.getId());

        assertFalse(savedHome.isDefaultAddress());
        assertTrue(savedWork.isDefaultAddress());

        assertEquals(
                1,
                addresses.stream()
                        .filter(Address::isDefaultAddress)
                        .count()
        );
    }

    @Test
    void shouldDeleteDefaultAddressAndAssignReplacement() {
        Address home = createAddress("Home", true);
        Address work = createAddress("Work", false);

        addressRepository.save(userId, home);
        addressRepository.save(userId, work);

        addressRepository.delete(
                userId,
                home.getId(),
                work.getId()
        );

        List<Address> addresses =
                addressRepository.findByUserId(userId);

        assertEquals(1, addresses.size());
        assertEquals(work.getId(), addresses.get(0).getId());
        assertTrue(addresses.get(0).isDefaultAddress());
    }

    @Test
    void shouldUpdateAddressDetails() {
        Address original = createAddress("Home", true);
        addressRepository.save(userId, original);

        Address updated = new Address(
                original.getId(),
                "New Home",
                "Updated Recipient",
                "Alborz",
                "Karaj",
                "New Street",
                "1234567890",
                "09121111111",
                true
        );

        addressRepository.update(userId, updated);

        List<Address> addresses =
                addressRepository.findByUserId(userId);

        assertEquals(1, addresses.size());

        Address saved = addresses.get(0);

        assertEquals("New Home", saved.getTitle());
        assertEquals("Updated Recipient", saved.getRecipientName());
        assertEquals("Alborz", saved.getProvince());
        assertEquals("Karaj", saved.getCity());
        assertEquals("New Street", saved.getStreet());
        assertTrue(saved.isDefaultAddress());
    }

    @Test
    void shouldNotModifyAnotherUsersAddress() {
        Address address = createAddress("Home", true);
        addressRepository.save(userId, address);

        String anotherUserId = UUID.randomUUID().toString();

        assertThrows(
                IllegalStateException.class,
                () -> addressRepository.setDefault(
                        anotherUserId,
                        address.getId()
                )
        );

        List<Address> addresses =
                addressRepository.findByUserId(userId);

        assertEquals(1, addresses.size());
        assertTrue(addresses.get(0).isDefaultAddress());
    }

    private Address createAddress(String title, boolean isDefault) {
        return new Address(
                UUID.randomUUID().toString(),
                title,
                "Test Recipient",
                "Tehran",
                "Tehran",
                "Test Street",
                "1234567890",
                "09121111111",
                isDefault
        );
    }

    private Address findAddress(List<Address> addresses, String id) {
        return addresses.stream()
                .filter(address -> address.getId().equals(id))
                .findFirst()
                .orElseThrow();
    }
}
