package com.despacha.infrastructure.in.rest;

import com.despacha.application.port.in.ListProducts;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ProductController {

    record Response(UUID id, String sku, String name, long price, int stock) {
    }

    private final ListProducts listProducts;

    ProductController(ListProducts listProducts) {
        this.listProducts = listProducts;
    }

    @GetMapping("/products")
    List<Response> list() {
        return listProducts.list().stream()
                .map(p -> new Response(p.id(), p.sku(), p.name(), p.price(), p.stock()))
                .toList();
    }
}
