package com.despacha.infrastructure.out.persistence;

import com.despacha.application.port.out.ProductRepository;
import com.despacha.domain.Product;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
class JpaProductRepository implements ProductRepository {

    private final SpringDataProducts products;

    JpaProductRepository(SpringDataProducts products) {
        this.products = products;
    }

    @Override
    public List<Product> findAll() {
        return products.findAll(Sort.by("sku")).stream().map(JpaProductRepository::toDomain).toList();
    }

    @Override
    public Optional<Product> findById(UUID id) {
        return products.findById(id).map(JpaProductRepository::toDomain);
    }

    private static Product toDomain(ProductEntity e) {
        return new Product(e.id, e.sku, e.name, e.price, e.stock);
    }

    @Override
    public boolean tryReserve(UUID id, int quantity) {
        return products.reserve(id, quantity) == 1;
    }
}
