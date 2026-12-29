package com.despacha;

import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Valida mensajes contra los esquemas de contracts/, que Go también usa. */
final class Contracts {

    private Contracts() {
    }

    static List<String> errors(String eventType, String message) {
        var schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(read("schemas/" + eventType + ".schema.json"), InputFormat.JSON);
        // Por defecto "format" solo es informativo: se activa para que valide de verdad.
        return schema.validate(message, InputFormat.JSON,
                        context -> context.executionConfig(c -> c.formatAssertionsEnabled(true)))
                .stream()
                .map(Object::toString)
                .toList();
    }

    static String example(String eventType) {
        return read("examples/" + eventType + ".json");
    }

    private static String read(String file) {
        try {
            return Files.readString(Path.of("../contracts", file));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
