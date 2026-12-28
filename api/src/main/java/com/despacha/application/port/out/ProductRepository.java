package com.despacha.application.port.out;

import com.despacha.domain.Product;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository {

    /** Todos los productos, ordenados por SKU. */
    List<Product> findAll();

    Optional<Product> findById(UUID id);

    /** Descuenta stock solo si alcanza. Devuelve false si no hay existencias. */
    boolean tryReserve(UUID id, int quantity);
}
