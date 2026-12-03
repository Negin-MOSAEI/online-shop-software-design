package org.example.infrastructure.persistence.memory;

import org.example.model.entity.Product;
import org.example.model.exception.DomainException;
import org.example.model.vo.StockChange;
import org.example.repository.ProductRepository;
import org.example.repository.StockChangeRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class InMemoryStockChangeRepository implements StockChangeRepository {

    private final ProductRepository productRepository;
    private final Map<String, List<StockChange>> changesByProductId =
            new LinkedHashMap<>();

    public InMemoryStockChangeRepository(ProductRepository productRepository) {
        if (productRepository == null) {
            throw new DomainException("Product repository cannot be null.");
        }
        this.productRepository = productRepository;
    }

    @Override
    public void changeStock(Product product, StockChange change) {
        validateProductAndChange(product, change);

        product.changeStock(change.getQuantityChange());
        productRepository.update(product);
        record(change);
    }

    @Override
    public void record(StockChange change) {
        if (change == null) {
            throw new DomainException("Stock change cannot be null.");
        }

        changesByProductId
                .computeIfAbsent(change.getProductId(), key -> new ArrayList<>())
                .add(change);
    }

    @Override
    public List<StockChange> findByProductId(String productId) {
        List<StockChange> changes = changesByProductId.get(productId);

        return changes == null ? List.of() : List.copyOf(changes);
    }

    private void validateProductAndChange(Product product, StockChange change) {
        if (product == null || change == null) {
            throw new DomainException("Product and stock change cannot be null.");
        }

        if (!product.getId().equals(change.getProductId())) {
            throw new DomainException(
                    "Stock change belongs to a different product."
            );
        }
    }
}
