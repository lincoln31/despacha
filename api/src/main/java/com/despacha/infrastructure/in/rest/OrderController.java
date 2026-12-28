package com.despacha.infrastructure.in.rest;

import com.despacha.application.port.in.CreateOrder;
import com.despacha.application.port.in.GetOrder;
import com.despacha.application.port.in.ListOrders;
import com.despacha.domain.Order;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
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

    record Line(UUID productId, int quantity, long unitPrice) {
    }

    record Detail(
            UUID id,
            String customerEmail,
            OrderStatus status,
            List<Line> items,
            long total,
            Instant createdAt) {
    }

    record Page(List<Detail> items, int page, int size, long total) {
    }

    private final ListOrders listOrders;
    private final CreateOrder createOrder;
    private final GetOrder getOrder;

    OrderController(CreateOrder createOrder, GetOrder getOrder, ListOrders listOrders) {
        this.listOrders = listOrders;
        this.createOrder = createOrder;
        this.getOrder = getOrder;
    }

    @GetMapping("/orders")
    Page list(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var result = listOrders.list(status, page, size);
        var items = result.items().stream().map(OrderController::toDetail).toList();
        return new Page(items, result.page(), result.size(), result.total());
    }

    @GetMapping("/orders/{id}")
    Detail get(@PathVariable UUID id) {
        return toDetail(getOrder.get(id));
    }

    private static Detail toDetail(Order order) {
        var lines = order.items().stream()
                .map(i -> new Line(i.productId(), i.quantity(), i.unitPrice()))
                .toList();
        return new Detail(
                order.id(), order.customerEmail(), order.status(), lines, order.total(), order.createdAt());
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
