package com.despacha.domain;

import java.util.UUID;

public record Product(UUID id, String sku, String name, long price, int stock) {
}
