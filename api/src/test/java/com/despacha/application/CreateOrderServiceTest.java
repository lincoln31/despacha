package com.despacha.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.despacha.application.port.in.CreateOrder;
import com.despacha.application.port.out.OrderRepository;
import com.despacha.application.port.out.OutboxRepository;
import com.despacha.application.port.out.ProductRepository;
import com.despacha.application.service.CreateOrderService;
import com.despacha.domain.DomainEvent;
import com.despacha.domain.IdempotencyConflictException;
import com.despacha.domain.InsufficientStockException;
import com.despacha.domain.Order;
import com.despacha.domain.OrderPage;
import com.despacha.domain.OrderStatus;
import com.despacha.domain.Product;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Casos de uso sin Spring ni base de datos: los puertos son dobles en memoria. */
class CreateOrderServiceTest {

    private final UUID productId = UUID.randomUUID();
    private final Fakes fakes = new Fakes(new Product(productId, "SKU", "Producto", 1000, 3), 3);
    private final CreateOrder createOrder =
            new CreateOrderService(fakes, fakes, fakes, Clock.systemUTC());

    private CreateOrder.Command command(String key, int quantity) {
        return new CreateOrder.Command(
                key, "cliente@example.com", List.of(new CreateOrder.Line(productId, quantity)));
    }

    @Test
    void createsOrderReservesStockAndRecordsEvent() {
        var result = createOrder.create(command("k1", 2));

        assertTrue(result.created());
        assertEquals(2000, result.order().total());
        assertEquals(1, fakes.stock);
        assertEquals(1, fakes.events.size());
    }

    @Test
    void repeatedRequestReturnsTheSameOrder() {
        var first = createOrder.create(command("k1", 2));
        var second = createOrder.create(command("k1", 2));

        assertFalse(second.created());
        assertEquals(first.order().id(), second.order().id());
        assertEquals(1, fakes.stock);
        assertEquals(1, fakes.events.size());
    }

    @Test
    void sameKeyWithAnotherBodyIsRejected() {
        createOrder.create(command("k1", 1));

        assertThrows(IdempotencyConflictException.class, () -> createOrder.create(command("k1", 2)));
    }

    @Test
    void rejectsWhenStockIsNotEnough() {
        assertThrows(InsufficientStockException.class, () -> createOrder.create(command("k1", 4)));
        assertTrue(fakes.events.isEmpty());
    }

    private static class Fakes implements OrderRepository, ProductRepository, OutboxRepository {
        private final Product product;
        private final HashMap<String, Stored> orders = new HashMap<>();
        private final List<DomainEvent> events = new ArrayList<>();
        private int stock;

        Fakes(Product product, int stock) {
            this.product = product;
            this.stock = stock;
        }

        @Override
        public void lockIdempotencyKey(String key) {
        }

        @Override
        public Optional<Order> findByOrderId(UUID id) {
            return orders.values().stream().map(Stored::order).filter(o -> o.id().equals(id)).findFirst();
        }

        @Override
        public OrderPage findPage(OrderStatus status, int page, int size) {
            throw new UnsupportedOperationException("No lo usa crear pedidos");
        }

        @Override
        public Optional<Stored> findByIdempotencyKey(String key) {
            return Optional.ofNullable(orders.get(key));
        }

        @Override
        public void save(Order order, String idempotencyKey, String requestHash) {
            orders.put(idempotencyKey, new Stored(order, requestHash));
        }

        @Override
        public boolean confirmIfPending(UUID id, java.time.Instant at) {
            throw new UnsupportedOperationException("No lo usa crear pedidos");
        }

        @Override
        public List<Product> findAll() {
            return List.of(product);
        }

        @Override
        public Optional<Product> findById(UUID id) {
            return Optional.of(product).filter(p -> p.id().equals(id));
        }

        @Override
        public boolean tryReserve(UUID id, int quantity) {
            if (stock < quantity) {
                return false;
            }
            stock -= quantity;
            return true;
        }

        @Override
        public List<PendingEvent> lockPending(int limit) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void markPublished(UUID eventId, java.time.Instant publishedAt) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void add(DomainEvent event) {
            events.add(event);
        }
    }
}
