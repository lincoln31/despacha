package com.despacha.application.port.out;

import com.despacha.application.port.out.OutboxRepository.PendingEvent;

public interface EventPublisher {

    /** Entrega el evento al bus. Lanza una excepción si no puede garantizar la entrega. */
    void publish(PendingEvent event);
}
