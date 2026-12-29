// Muestra la historia de un pedido. Su correlationId es el id del pedido.
//
//	go run ./cmd/history <id>
package main

import (
	"context"
	"fmt"
	"log"
	"os"
	"time"

	"github.com/lincoln31/despacha/worker/internal/adapter"
)

func main() {
	if len(os.Args) != 2 {
		log.Fatal("uso: go run ./cmd/history <id del pedido>")
	}
	history := adapter.NewDynamoHistory(
		adapter.NewLocalDynamoClient(adapter.Env("DYNAMODB_ENDPOINT", "http://localhost:58000")),
		"order_history")

	events, err := history.ByCorrelationID(context.Background(), os.Args[1])
	if err != nil {
		log.Fatal(err)
	}
	if len(events) == 0 {
		fmt.Println("Sin eventos para", os.Args[1])
		return
	}
	for _, e := range events {
		fmt.Printf("%s  %-18s %s\n", e.OccurredAt.Format(time.RFC3339Nano), e.Type, e.Data)
	}
}
