package com.despacha.application.service;

import com.despacha.application.port.in.CreateOrder;
import com.despacha.application.port.out.OrderRepository;
import com.despacha.application.port.out.OutboxRepository;
import com.despacha.application.port.out.ProductRepository;
import com.despacha.domain.DomainEvent;
import com.despacha.domain.IdempotencyConflictException;
import com.despacha.domain.InsufficientStockException;
import com.despacha.domain.Order;
import com.despacha.domain.OrderItem;
import com.despacha.domain.UnknownProductException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

public class CreateOrderService implements CreateOrder {

    private final OrderRepository orders;
    private final ProductRepository products;
    private final OutboxRepository outbox;
    private final Clock clock;

    public CreateOrderService(
            OrderRepository orders, ProductRepository products, OutboxRepository outbox, Clock clock) {
        this.orders = orders;
        this.products = products;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Result create(Command command) {
        // Une líneas repetidas y las ordena: siempre se bloquea el stock en el mismo orden.
        Map<UUID, Integer> quantities = new TreeMap<>();
        command.lines().forEach(l -> quantities.merge(l.productId(), l.quantity(), Math::addExact));
        String hash = hash(command.customerEmail(), quantities);

        orders.lockIdempotencyKey(command.idempotencyKey());
        var existing = orders.findByIdempotencyKey(command.idempotencyKey());
        if (existing.isPresent()) {
            if (!existing.get().requestHash().equals(hash)) {
                throw new IdempotencyConflictException();
            }
            return new Result(existing.get().order(), false);
        }

        var items = new ArrayList<OrderItem>();
        quantities.forEach((productId, quantity) -> {
            var product = products.findById(productId)
                    .orElseThrow(() -> new UnknownProductException(productId));
            if (!products.tryReserve(productId, quantity)) {
                throw new InsufficientStockException(productId);
            }
            items.add(new OrderItem(productId, quantity, product.price()));
        });

        var now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        var order = Order.pending(UUID.randomUUID(), command.customerEmail(), items, now);
        orders.save(order, command.idempotencyKey(), hash);
        outbox.add(DomainEvent.orderCreated(order));
        return new Result(order, true);
    }

    private static String hash(String email, Map<UUID, Integer> quantities) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            var canonical = email + "|" + quantities;
            return HexFormat.of().formatHex(digest.digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
