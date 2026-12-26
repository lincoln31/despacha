package com.despacha.infrastructure.in.rest;

import com.despacha.application.port.in.CreateOrder;
import com.despacha.domain.OrderStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrderController {

    record Item(@NotNull UUID productId, @Min(1) @Max(1000) int quantity) {
    }

    record Request(
            @NotBlank @Email String customerEmail,
            @NotEmpty @Size(max = 50) List<@NotNull @Valid Item> items) {
    }

    record Response(UUID id, OrderStatus status, long total, Instant createdAt) {
    }

    private final CreateOrder createOrder;

    OrderController(CreateOrder createOrder) {
        this.createOrder = createOrder;
    }

    @PostMapping("/orders")
    ResponseEntity<Response> create(
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 200) String key,
            @Valid @RequestBody Request request) {
        var lines = request.items().stream()
                .map(i -> new CreateOrder.Line(i.productId(), i.quantity()))
                .toList();
        var result = createOrder.create(new CreateOrder.Command(key, request.customerEmail(), lines));
        var order = result.order();
        return ResponseEntity
                .status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(new Response(order.id(), order.status(), order.total(), order.createdAt()));
    }
}
