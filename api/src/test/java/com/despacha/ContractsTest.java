package com.despacha;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ContractsTest {

    @ParameterizedTest
    @ValueSource(strings = {"order.created", "notification.sent"})
    void examplesFollowTheirSchema(String type) {
        assertEquals(List.of(), Contracts.errors(type, Contracts.example(type)));
    }

    // Comprueba que el validador rechaza de verdad: un campo renombrado y formatos inválidos.
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "\"orderId\"                            | \"id\"",
        "c2a9e5f4-8b17-4d2c-a6e3-5f1b9d7c4e82   | no-es-un-uuid",
        "2027-01-15T10:30:05Z                   | ayer",
        "\"version\": 1                         | \"version\": 2"
    })
    void rejectsIncompatibleMessages(String original, String replacement) {
        var broken = Contracts.example("notification.sent").replace(original, replacement);

        assertFalse(Contracts.errors("notification.sent", broken).isEmpty());
    }
}
