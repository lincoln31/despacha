// Procesa un evento desde un archivo. Sustituirá a la cola hasta conectar ElasticMQ.
//
//	go run ./cmd/local ../contracts/examples/order.created.json
//
// Con DYNAMODB_ENDPOINT recuerda entre ejecuciones qué eventos ya procesó.
package main

import (
	"context"
	"encoding/json"
	"log"
	"os"
	"time"

	"github.com/lincoln31/despacha/worker/internal/adapter"
	"github.com/lincoln31/despacha/worker/internal/notification"
)

func main() {
	if len(os.Args) != 2 {
		log.Fatal("uso: go run ./cmd/local <evento.json>")
	}
	raw, err := os.ReadFile(os.Args[1])
	if err != nil {
		log.Fatal(err)
	}
	var event notification.Event[notification.OrderCreated]
	if err := json.Unmarshal(raw, &event); err != nil {
		log.Fatal(err)
	}
	var store notification.ProcessedStore = &adapter.MemoryStore{}
	if endpoint := os.Getenv("DYNAMODB_ENDPOINT"); endpoint != "" {
		client := adapter.NewLocalDynamoClient(endpoint)
		store = adapter.NewDynamoStore(client, "processed_events", "notifications", 30*24*time.Hour)
	}
	service := notification.NewService(store, adapter.LogNotifier{}, adapter.LogPublisher{})
	if err := service.Handle(context.Background(), event); err != nil {
		log.Fatal(err)
	}
}
