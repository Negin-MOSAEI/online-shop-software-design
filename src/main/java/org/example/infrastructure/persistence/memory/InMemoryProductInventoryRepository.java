package org.example.infrastructure.persistence.memory;

import org.example.model.entity.Product;
import org.example.model.exception.DomainException;
import org.example.model.vo.StockChange;
import org.example.repository.ProductInventoryRepository;
import org.example.repository.ProductRepository;
import org.example.repository.StockChangeRepository;

public class InMemoryProductInventoryRepository
        implements ProductInventoryRepository {

    private final ProductRepository productRepository;
    private final StockChangeRepository stockChangeRepository;

    public InMemoryProductInventoryRepository(
            ProductRepository productRepository,
            StockChangeRepository stockChangeRepository) {

        if (productRepository == null || stockChangeRepository == null) {
            throw new DomainException("Repositories cannot be null.");
        }

        this.productRepository = productRepository;
        this.stockChangeRepository = stockChangeRepository;
    }

    @Override
    public void saveWithInitialStock(
            Product product,
            StockChange initialStockChange) {

        if (product == null) {
            throw new DomainException("Product cannot be null.");
        }

        if (initialStockChange != null
                && (!product.getId().equals(initialStockChange.getProductId())
                || initialStockChange.getQuantityChange()
                != product.getStockQuantity())) {
            throw new DomainException(
                    "Initial stock change does not match the product."
            );
        }

        productRepository.save(product);

        if (initialStockChange != null) {
            stockChangeRepository.record(initialStockChange);
        }
    }
}
