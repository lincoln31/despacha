package com.despacha.application;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.despacha.application.port.out.OrderRepository;
import com.despacha.application.service.ConfirmOrderService;
import com.despacha.domain.Order;
import com.despacha.domain.OrderNotFoundException;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ConfirmOrderServiceTest {

    private final OrderRepository orders = mock(OrderRepository.class);
    private final ConfirmOrderService service = new ConfirmOrderService(orders, Clock.systemUTC());
    private final UUID id = UUID.randomUUID();

    @Test
    void repeatingTheConfirmationIsNotAnError() {
        when(orders.confirmIfPending(eq(id), any())).thenReturn(false);
        when(orders.findByOrderId(id)).thenReturn(Optional.of(mock(Order.class)));

        assertDoesNotThrow(() -> service.confirm(id));
    }

    @Test
    void anUnknownOrderIsAnError() {
        when(orders.confirmIfPending(eq(id), any())).thenReturn(false);
        when(orders.findByOrderId(id)).thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class, () -> service.confirm(id));
    }
}
