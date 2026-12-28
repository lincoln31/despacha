package com.despacha.domain;

import java.util.List;

/** Una página de pedidos. total cuenta todos los que cumplen el filtro. */
public record OrderPage(List<Order> items, int page, int size, long total) {
}
