package org.example.repository;

import org.example.model.entity.Product;

import java.util.List;
import java.util.Optional;

public interface ProductRepository {

    void save(Product product);

    Optional<Product> findById(String id);

    List<Product> findAll();

    void update(Product product);

    void updateAll(List<Product> products);
}
