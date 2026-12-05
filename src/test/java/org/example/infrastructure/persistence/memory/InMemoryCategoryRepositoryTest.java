package org.example.infrastructure.persistence.memory;

import org.example.model.entity.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryCategoryRepositoryTest {

    @Test
    void saveAndFindShouldUseIndependentCopies() {
        InMemoryCategoryRepository repository =
                new InMemoryCategoryRepository();

        Category original = new Category(
                "cat-1", "Books", "Book products");

        repository.save(original);

        original.deactivate();

        Category found = repository.findById("cat-1").orElseThrow();

        assertTrue(found.isActive());

        found.updateDetails("Changed", "Changed description");
        found.deactivate();

        Category stored = repository.findById("cat-1").orElseThrow();

        assertEquals("Books", stored.getName());
        assertEquals("Book products", stored.getDescription());
        assertTrue(stored.isActive());
    }

    @Test
    void findAllShouldReturnIndependentCategoryObjects() {
        InMemoryCategoryRepository repository =
                new InMemoryCategoryRepository();

        repository.save(new Category(
                "cat-1", "Books", "Book products"));

        Category returned = repository.findAll().get(0);
        returned.updateDetails("Changed", "Changed description");

        assertEquals(
                "Books",
                repository.findById("cat-1").orElseThrow().getName()
        );
    }

    @Test
    void updateShouldStoreAnIndependentCopy() {
        InMemoryCategoryRepository repository =
                new InMemoryCategoryRepository();

        repository.save(new Category(
                "cat-1", "Books", "Book products"));

        Category updated = new Category(
                "cat-1", "Updated Books", "Updated description");

        updated.deactivate();
        repository.update(updated);

        updated.activate();
        updated.updateDetails("Changed Again", "Changed Again");

        Category stored = repository.findById("cat-1").orElseThrow();

        assertEquals("Updated Books", stored.getName());
        assertFalse(stored.isActive());
    }

    @Test
    void saveShouldRejectDuplicateId() {
        InMemoryCategoryRepository repository =
                new InMemoryCategoryRepository();

        repository.save(new Category(
                "cat-1", "Books", "Book products"));

        assertThrows(
                IllegalStateException.class,
                () -> repository.save(new Category(
                        "cat-1", "Other", "Other description"))
        );
    }
}
