package com.despacha.application.port.in;

import java.util.UUID;

public interface ConfirmOrder {

    /**
     * Confirma un pedido pendiente. Repetir la llamada no tiene efecto.
     *
     * @throws com.despacha.domain.OrderNotFoundException si el pedido no existe
     */
    void confirm(UUID orderId);
}
