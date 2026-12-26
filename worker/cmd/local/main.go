// Procesa un evento desde un archivo. Sustituirá a la cola hasta conectar ElasticMQ.
//
//	go run ./cmd/local ../contracts/examples/order.created.json
package main

import (
	"context"
	"encoding/json"
	"log"
	"os"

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
	service := notification.NewService(&adapter.MemoryStore{}, adapter.LogNotifier{}, adapter.LogPublisher{})
	if err := service.Handle(context.Background(), event); err != nil {
		log.Fatal(err)
	}
}
