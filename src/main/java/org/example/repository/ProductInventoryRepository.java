package org.example.repository;

import org.example.model.entity.Product;
import org.example.model.vo.StockChange;

public interface ProductInventoryRepository {

    void saveWithInitialStock(Product product, StockChange initialStockChange);
}
