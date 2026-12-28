package com.despacha.application.service;

import com.despacha.application.port.in.ListProducts;
import com.despacha.application.port.out.ProductRepository;
import com.despacha.domain.Product;
import java.util.List;

public class ListProductsService implements ListProducts {

    private final ProductRepository products;

    public ListProductsService(ProductRepository products) {
        this.products = products;
    }

    @Override
    public List<Product> list() {
        return products.findAll();
    }
}
