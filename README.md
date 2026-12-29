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

Consumidor en Go: `cd worker && go run ./cmd/local ../contracts/examples/order.created.json`

Para que no repita avisos entre ejecuciones, levanta `docker compose up -d dynamodb-init` y define
`DYNAMODB_ENDPOINT=http://localhost:58000`. Las pruebas de DynamoDB usan la misma variable.

## Colas y tablas locales

`docker compose up -d` levanta también ElasticMQ (sustituye a SQS, puerto 9324) y DynamoDB Local
(puerto 58000), con las colas, sus dead-letter queues y las tablas ya creadas. La API publica los eventos del `outbox` en `notifications` y `audit`; todavía nadie los consume.
Para publicar al ejecutar la API fuera de Docker, define `DESPACHA_EVENTS_ENDPOINT=http://localhost:9324`.

## Pruebas

```bash
cd api && ./mvnw verify     # necesita Java 21 y Docker
cd worker && go test ./...
```

## Estado

- [x] Crear pedido: stock, idempotencia y evento en `outbox`
- [x] Lógica del consumidor de notificaciones (adaptadores locales)
- [x] CI
- [x] Consultar un pedido por id
- [x] Consultar productos y stock
- [x] Listar pedidos con filtro y paginación
- [x] Publicar el outbox en las colas
- [ ] Consumir las colas
- [ ] Auditoría, DynamoDB y confirmación del pedido
- [ ] Terraform y despliegue en AWS
