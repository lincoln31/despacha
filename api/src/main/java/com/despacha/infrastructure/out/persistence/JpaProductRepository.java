package com.despacha.infrastructure.out.persistence;

import com.despacha.application.port.out.ProductRepository;
import com.despacha.domain.Product;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class JpaProductRepository implements ProductRepository {

    private final SpringDataProducts products;

    JpaProductRepository(SpringDataProducts products) {
        this.products = products;
    }

    @Override
    public Optional<Product> findById(UUID id) {
        return products.findById(id).map(e -> new Product(e.id, e.sku, e.name, e.price));
    }

    @Override
    public boolean tryReserve(UUID id, int quantity) {
        return products.reserve(id, quantity) == 1;
    }
}
