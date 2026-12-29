#!/bin/sh
# Crea las tablas en DynamoDB Local. Se puede ejecutar varias veces.
set -eu

db() { aws dynamodb --endpoint-url "$DYNAMODB_ENDPOINT" "$@"; }

create_table() { # nombre, clave de partición, clave de ordenación
  if db describe-table --table-name "$1" >/dev/null 2>&1; then
    echo "La tabla $1 ya existe"
    return
  fi
  db create-table --table-name "$1" --billing-mode PAY_PER_REQUEST \
    --attribute-definitions "AttributeName=$2,AttributeType=S" "AttributeName=$3,AttributeType=S" \
    --key-schema "AttributeName=$2,KeyType=HASH" "AttributeName=$3,KeyType=RANGE" >/dev/null
  echo "Tabla $1 creada"
}

create_table processed_events consumer eventId
create_table order_history correlationId 'occurredAt#eventId'

# processed_events borra solo los registros antiguos
ttl=$(db describe-time-to-live --table-name processed_events \
  --query TimeToLiveDescription.TimeToLiveStatus --output text)
if [ "$ttl" != "ENABLED" ]; then
  db update-time-to-live --table-name processed_events \
    --time-to-live-specification "Enabled=true,AttributeName=expiresAt" >/dev/null
  echo "TTL activado en processed_events"
fi
