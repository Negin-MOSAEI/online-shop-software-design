package org.example.repository;

import org.example.model.entity.Product;
import org.example.model.vo.StockChange;

import java.util.List;

public interface StockChangeRepository {

    void changeStock(Product product, StockChange change);

    void record(StockChange change);

    List<StockChange> findByProductId(String productId);
}
