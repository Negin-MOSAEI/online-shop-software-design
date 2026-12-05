package org.example.infrastructure.persistence.memory;

import org.example.model.entity.Category;
import org.example.repository.CategoryRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryCategoryRepository implements CategoryRepository {

    private final Map<String, Category> categories = new LinkedHashMap<>();

    @Override
    public void save(Category category) {
        Category stored = copy(category);

        if (categories.putIfAbsent(stored.getId(), stored) != null) {
            throw new IllegalStateException("Category already exists.");
        }
    }

    @Override
    public Optional<Category> findById(String id) {
        return Optional.ofNullable(categories.get(id))
                .map(InMemoryCategoryRepository::copy);
    }

    @Override
    public List<Category> findAll() {
        return categories.values().stream()
                .map(InMemoryCategoryRepository::copy)
                .toList();
    }

    @Override
    public void update(Category category) {
        if (!categories.containsKey(category.getId())) {
            throw new IllegalStateException("Category not found.");
        }

        categories.put(category.getId(), copy(category));
    }

    private static Category copy(Category source) {
        Category result = new Category(
                source.getId(),
                source.getName(),
                source.getDescription()
        );

        if (!source.isActive()) {
            result.deactivate();
        }

        return result;
    }
}
