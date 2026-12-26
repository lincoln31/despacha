package com.despacha.infrastructure.out.persistence;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "products")
class ProductEntity {

    @Id
    UUID id;
    String sku;
    String name;
    long price;
    int stock;
}
