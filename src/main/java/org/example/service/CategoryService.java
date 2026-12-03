package org.example.service;

import org.example.model.entity.Category;
import org.example.model.exception.DomainException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class CategoryService {

    private final Map<String, Category> categoriesById = new LinkedHashMap<>();

    public void addCategory(Category category) {
        if (category == null) {
            throw new DomainException("Category cannot be null.");
        }
        if (categoriesById.putIfAbsent(category.getId(), category) != null) {
            throw new DomainException("Category already exists.");
        }
    }

    public Category getCategoryById(String id) {
        Category category = categoriesById.get(id);
        if (category == null || !category.isActive()) {
            throw new DomainException("Category not found.");
        }
        return category;
    }

    public Optional<Category> findCategoryById(String id) {
        return Optional.ofNullable(categoriesById.get(id));
    }

    public List<Category> getAllCategories() {
        return categoriesById.values().stream().filter(Category::isActive).toList();
    }

    public void setCategoryActive(String id, boolean active) {
        Category category = categoriesById.get(id);
        if (category == null) {
            throw new DomainException("Category not found.");
        }
        if (active) category.activate();
        else category.deactivate();
    }
}
