package org.example.infrastructure.persistence.memory;

import org.example.model.entity.User;
import org.example.model.enums.UserRole;
import org.example.model.vo.Address;
import org.example.model.vo.ContactInfo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryUserRepositoryTest {

    private User createUser() {
        User user = new User(
                "user-1",
                "Test User",
                new ContactInfo("test@example.com", "09123456789"),
                "password-hash",
                UserRole.CUSTOMER
        );

        user.addAddress(new Address(
                "address-1",
                "Home",
                "Test User",
                "Tehran",
                "Tehran",
                "Main Street",
                "1234567890",
                "09123456789",
                true
        ));

        return user;
    }

    @Test
    void saveAndFindShouldUseIndependentCopies() {
        InMemoryUserRepository repository =
                new InMemoryUserRepository();

        User original = createUser();
        repository.save(original);

        original.editProfile(
                "Changed Name",
                new ContactInfo("changed@example.com", null)
        );
        original.deactivate();
        original.removeAddress("address-1");

        User found = repository.findById("user-1").orElseThrow();

        assertEquals("Test User", found.getFullName());
        assertTrue(found.isActive());
        assertEquals(1, found.getAddresses().size());

        found.editProfile(
                "Another Name",
                new ContactInfo("another@example.com", null)
        );
        found.deactivate();
        found.removeAddress("address-1");

        User stored = repository.findById("user-1").orElseThrow();

        assertEquals("Test User", stored.getFullName());
        assertTrue(stored.isActive());
        assertEquals(1, stored.getAddresses().size());
    }

    @Test
    void findByEmailAndFindAllShouldReturnIndependentCopies() {
        InMemoryUserRepository repository =
                new InMemoryUserRepository();

        repository.save(createUser());

        User byEmail = repository.findByEmail("TEST@example.com")
                .orElseThrow();

        byEmail.deactivate();
        byEmail.editProfile(
                "Changed",
                new ContactInfo("changed@example.com", null)
        );

        User fromList = repository.findAll().get(0);
        fromList.deactivate();

        User stored = repository.findById("user-1").orElseThrow();

        assertTrue(stored.isActive());
        assertEquals("Test User", stored.getFullName());
        assertTrue(repository.existsByEmail("test@example.com"));
    }

    @Test
    void updateShouldStoreAnIndependentCopy() {
        InMemoryUserRepository repository =
                new InMemoryUserRepository();

        repository.save(createUser());

        User updated = repository.findById("user-1").orElseThrow();
        updated.editProfile(
                "Updated User",
                new ContactInfo("updated@example.com", null)
        );
        updated.deactivate();

        repository.update(updated);

        updated.activate();
        updated.editProfile(
                "Changed Again",
                new ContactInfo("again@example.com", null)
        );

        User stored = repository.findById("user-1").orElseThrow();

        assertEquals("Updated User", stored.getFullName());
        assertFalse(stored.isActive());
        assertTrue(repository.existsByEmail("updated@example.com"));
    }

    @Test
    void saveShouldRejectDuplicateId() {
        InMemoryUserRepository repository =
                new InMemoryUserRepository();

        repository.save(createUser());

        assertThrows(
                IllegalStateException.class,
                () -> repository.save(createUser())
        );
    }

    @Test
    void findByIdsShouldReturnIndependentCopiesAndIgnoreUnknownIds() {
        InMemoryUserRepository repository =
                new InMemoryUserRepository();

        repository.save(createUser());

        var found = repository.findByIds(
                java.util.List.of("missing-user", "user-1", "user-1")
        );

        assertEquals(1, found.size());
        assertEquals("user-1", found.get(0).getId());

        found.get(0).deactivate();

        assertTrue(repository.findById("user-1").orElseThrow().isActive());
        assertTrue(repository.findByIds(java.util.List.of()).isEmpty());
    }
}
