package org.example.service;

import org.example.infrastructure.persistence.memory.InMemoryCategoryRepository;
import org.example.model.entity.Category;
import org.example.model.exception.DomainException;
import org.example.repository.CategoryRepository;

import java.util.List;
import java.util.Optional;

public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService() {
        this(new InMemoryCategoryRepository());
    }

    public CategoryService(CategoryRepository categoryRepository) {
        if (categoryRepository == null) {
            throw new DomainException("CategoryRepository cannot be null.");
        }

        this.categoryRepository = categoryRepository;
    }

    public void addCategory(Category category) {
        if (category == null) {
            throw new DomainException("Category cannot be null.");
        }

        if (categoryRepository.findById(category.getId()).isPresent()) {
            throw new DomainException("Category already exists.");
        }

        categoryRepository.save(category);
    }

    public Category getCategoryById(String id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new DomainException("Category not found."));

        if (!category.isActive()) {
            throw new DomainException("Category not found.");
        }

        return category;
    }

    public Optional<Category> findCategoryById(String id) {
        return categoryRepository.findById(id);
    }

    public List<Category> getAllCategories() {
        return categoryRepository.findAll().stream()
                .filter(Category::isActive)
                .toList();
    }

    public void setCategoryActive(String id, boolean active) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new DomainException("Category not found."));

        if (active) {
            category.activate();
        } else {
            category.deactivate();
        }

        categoryRepository.update(category);
    }
}
