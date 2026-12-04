package org.example.service;

import org.example.infrastructure.persistence.memory.InMemoryCategoryRepository;
import org.example.model.entity.Category;
import org.example.model.exception.ConflictException;
import org.example.model.exception.DomainException;
import org.example.model.exception.NotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CategoryServiceTest {

    private CategoryService categoryService;
    private InMemoryCategoryRepository categoryRepository;

    @BeforeEach
    void setUp() {
        categoryRepository = new InMemoryCategoryRepository();
        categoryService = new CategoryService(categoryRepository);
    }

    @Test
    void shouldAddCategory() {
        Category category =
                new Category("category-1", "Electronics", "Devices");

        categoryService.addCategory(category);

        assertTrue(categoryService.findCategoryById("category-1").isPresent());
        assertEquals(
                "Electronics",
                categoryService.getCategoryById("category-1").getName()
        );
    }

    @Test
    void shouldRejectNullCategory() {
        assertThrows(
                DomainException.class,
                () -> categoryService.addCategory(null)
        );
    }

    @Test
    void shouldRejectDuplicateCategoryId() {
        categoryService.addCategory(
                new Category("category-1", "Electronics", "Devices")
        );

        assertThrows(
                ConflictException.class,
                () -> categoryService.addCategory(
                        new Category("category-1", "Other", "Duplicate")
                )
        );
    }

    @Test
    void shouldReturnOnlyActiveCategories() {
        categoryService.addCategory(
                new Category("category-1", "Electronics", "Devices")
        );
        categoryService.addCategory(
                new Category("category-2", "Books", "Printed books")
        );

        categoryService.setCategoryActive("category-2", false);

        assertEquals(1, categoryService.getAllCategories().size());
        assertEquals(
                "category-1",
                categoryService.getAllCategories().get(0).getId()
        );
    }

    @Test
    void shouldRejectLookupOfInactiveCategory() {
        categoryService.addCategory(
                new Category("category-1", "Electronics", "Devices")
        );

        categoryService.setCategoryActive("category-1", false);

        assertThrows(
                NotFoundException.class,
                () -> categoryService.getCategoryById("category-1")
        );

        assertTrue(categoryService.findCategoryById("category-1").isPresent());
        assertFalse(categoryService.findCategoryById("category-1").get().isActive());
    }

    @Test
    void shouldAllowReactivatingCategory() {
        categoryService.addCategory(
                new Category("category-1", "Electronics", "Devices")
        );

        categoryService.setCategoryActive("category-1", false);
        categoryService.setCategoryActive("category-1", true);

        assertTrue(categoryService.getCategoryById("category-1").isActive());
    }

    @Test
    void shouldRejectActivationChangeForUnknownCategory() {
        assertThrows(
                NotFoundException.class,
                () -> categoryService.setCategoryActive("missing", true)
        );
    }
}



