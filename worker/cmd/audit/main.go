// Consumidor de auditoría para ejecutar en local contra ElasticMQ y DynamoDB Local.
package main

import (
	"context"
	"log"
	"log/slog"
	"os"
	"os/signal"
	"syscall"

	"github.com/lincoln31/despacha/worker/internal/adapter"
	"github.com/lincoln31/despacha/worker/internal/audit"
	"github.com/lincoln31/despacha/worker/internal/consumer"
)

func main() {
	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()

	queues := adapter.NewLocalSQSClient(adapter.Env("SQS_ENDPOINT", "http://localhost:9324"))
	source, err := adapter.WaitQueueURL(ctx, queues, "audit")
	if err != nil {
		log.Fatal(err)
	}
	service := audit.NewService(adapter.NewDynamoHistory(
		adapter.NewLocalDynamoClient(adapter.Env("DYNAMODB_ENDPOINT", "http://localhost:58000")),
		"order_history"))

	slog.Info("esperando eventos", "cola", "audit")
	consumer.New(queues, source, consumer.JSON(service.Handle)).Run(ctx)
}
