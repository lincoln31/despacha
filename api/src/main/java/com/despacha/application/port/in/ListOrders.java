package com.despacha.application.port.in;

import com.despacha.domain.OrderPage;
import com.despacha.domain.OrderStatus;

public interface ListOrders {

    /** status null significa todos los estados. La primera página es la 0. */
    OrderPage list(OrderStatus status, int page, int size);
}
