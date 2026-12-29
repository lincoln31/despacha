package com.despacha.application.port.in;

public interface PublishPendingEvents {

    /** failure es null si se publicó todo el lote. */
    record Result(int published, RuntimeException failure) {
    }

    Result publish(int limit);
}
