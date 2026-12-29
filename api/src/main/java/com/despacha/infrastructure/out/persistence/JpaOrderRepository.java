package com.despacha.infrastructure.out.persistence;

import com.despacha.application.port.out.OrderRepository;
import com.despacha.domain.Order;
import com.despacha.domain.OrderItem;
import com.despacha.domain.OrderPage;
import com.despacha.domain.OrderStatus;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class JpaOrderRepository implements OrderRepository {

    private final EntityManager entityManager;

    JpaOrderRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public void lockIdempotencyKey(String key) {
        entityManager
                .createNativeQuery(
                        "SELECT count(*) FROM (SELECT pg_advisory_xact_lock(hashtextextended(?1, 0))) AS l")
                .setParameter(1, key)
                .getSingleResult();
    }

    @Override
    public Optional<Order> findByOrderId(UUID id) {
        return Optional.ofNullable(entityManager.find(OrderEntity.class, id))
                .map(JpaOrderRepository::toDomain);
    }

    @Override
    public OrderPage findPage(OrderStatus status, int page, int size) {
        var where = status == null ? "" : " WHERE o.status = :status";
        var select = entityManager.createQuery(
                "SELECT o FROM OrderEntity o" + where + " ORDER BY o.createdAt DESC, o.id", OrderEntity.class);
        var count = entityManager.createQuery("SELECT count(o) FROM OrderEntity o" + where, Long.class);
        if (status != null) {
            select.setParameter("status", status);
            count.setParameter("status", status);
        }
        var items = select.setFirstResult(page * size)
                .setMaxResults(size)
                .getResultStream()
                .map(JpaOrderRepository::toDomain)
                .toList();
        return new OrderPage(items, page, size, count.getSingleResult());
    }

    @Override
    public Optional<Stored> findByIdempotencyKey(String key) {
        return entityManager
                .createQuery("SELECT o FROM OrderEntity o WHERE o.idempotencyKey = :key", OrderEntity.class)
                .setParameter("key", key)
                .getResultStream()
                .findFirst()
                .map(e -> new Stored(toDomain(e), e.requestHash));
    }

    @Override
    public void save(Order order, String idempotencyKey, String requestHash) {
        var entity = new OrderEntity();
        entity.id = order.id();
        entity.idempotencyKey = idempotencyKey;
        entity.requestHash = requestHash;
        entity.customerEmail = order.customerEmail();
        entity.status = order.status();
        entity.total = order.total();
        entity.createdAt = order.createdAt();
        entity.updatedAt = order.createdAt();
        order.items().forEach(i ->
                entity.items.add(new OrderEntity.Item(i.productId(), i.quantity(), i.unitPrice())));
        entityManager.persist(entity);
    }

    @Override
    public boolean confirmIfPending(UUID id, Instant at) {
        // Comprobar y cambiar en una sola sentencia evita carreras entre dos entregas.
        return entityManager
                .createQuery("""
                        UPDATE OrderEntity o SET o.status = :confirmed, o.updatedAt = :at
                        WHERE o.id = :id AND o.status = :pending""")
                .setParameter("confirmed", OrderStatus.CONFIRMED)
                .setParameter("pending", OrderStatus.PENDING)
                .setParameter("at", at)
                .setParameter("id", id)
                .executeUpdate() == 1;
    }

    private static Order toDomain(OrderEntity e) {
        var items = e.items.stream()
                .map(i -> new OrderItem(i.productId, i.quantity, i.unitPrice))
                .toList();
        return new Order(e.id, e.customerEmail, e.status, items, e.total, e.createdAt);
    }
}
