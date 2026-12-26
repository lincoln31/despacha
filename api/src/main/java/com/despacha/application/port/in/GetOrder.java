package com.despacha.application.port.in;

import com.despacha.domain.Order;
import java.util.UUID;

public interface GetOrder {

    Order get(UUID id);
}
