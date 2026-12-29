# Despacha

Proyecto de demostración: pedidos y avisos con arquitectura orientada a eventos y hexagonal.
Java (API) y Go (consumidores). Datos ficticios. El nombre es provisional.

[Documento de arquitectura](https://claude.ai/artifact/NY1ZkbBNumvC1VRVwucz1G) (privado)

## Ejecutar en local

```bash
docker compose up -d --build

curl -X POST http://localhost:8080/orders \
  -H "Content-Type: application/json" \
  -H "X-API-Key: local-dev-key" \
  -H "Idempotency-Key: demo-1" \
  -d '{"customerEmail":"cliente@example.com","items":[{"productId":"0b6f7c2a-1d34-4f7e-8b2a-9c5d3e1f6a70","quantity":2}]}'
```

El consumidor en Go arranca con Compose, avisa del pedido (en el log) y publica `notification.sent`:

```bash
docker compose logs worker
```

Historia de un pedido (con el `id` que devolvió la API):

```bash
cd worker && go run ./cmd/history <id>
```

## Colas y tablas locales

`docker compose up -d` levanta también ElasticMQ (sustituye a SQS, puerto 9324) y DynamoDB Local
(puerto 58000), con las colas, sus dead-letter queues y las tablas ya creadas. La API publica los eventos del `outbox` en `notifications` y `audit`; el consumidor lee `notifications` y
escribe en `api-results` y `audit`. La API lee `api-results` y confirma el pedido; el servicio `audit` guarda cada evento en `order_history`.
Para publicar al ejecutar la API fuera de Docker, define `DESPACHA_EVENTS_ENDPOINT=http://localhost:9324`.

## Contratos

`contracts/schemas/` define cada evento con JSON Schema. Java y Go validan contra los mismos archivos lo que
producen, así que un cambio incompatible rompe el CI. Añadir campos es compatible; quitar o cambiar uno exige
una versión nueva.

## Pruebas

```bash
cd api && ./mvnw verify     # necesita Java 21 y Docker
cd worker && go test ./...
```

Las pruebas contra DynamoDB Local y ElasticMQ solo se ejecutan si defines
`DYNAMODB_ENDPOINT=http://localhost:58000` y `SQS_ENDPOINT=http://localhost:9324`.

## Estado

- [x] Crear pedido: stock, idempotencia y evento en `outbox`
- [x] Lógica del consumidor de notificaciones (adaptadores locales)
- [x] CI
- [x] Consultar un pedido por id
- [x] Consultar productos y stock
- [x] Listar pedidos con filtro y paginación
- [x] Publicar el outbox en las colas
- [x] Consumir `notifications` sin repetir avisos (DynamoDB)
- [x] Confirmar el pedido cuando se envía el aviso
- [x] Historial de cada pedido
- [ ] Terraform y despliegue en AWS
