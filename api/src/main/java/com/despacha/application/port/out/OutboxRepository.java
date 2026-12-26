package com.despacha.application.port.out;

import com.despacha.domain.DomainEvent;

public interface OutboxRepository {

    void add(DomainEvent event);
}
