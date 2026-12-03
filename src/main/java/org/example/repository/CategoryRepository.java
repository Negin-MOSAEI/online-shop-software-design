package org.example.repository;

import org.example.model.entity.Category;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository {

    void save(Category category);

    Optional<Category> findById(String id);

    List<Category> findAll();

    void update(Category category);
}
