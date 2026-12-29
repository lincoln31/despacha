// Consumidor de notificaciones para ejecutar en local contra ElasticMQ y DynamoDB Local.
//
//	docker compose up -d --build
package main

import (
	"context"
	"log"
	"log/slog"
	"os"
	"os/signal"
	"syscall"
	"time"

	"github.com/lincoln31/despacha/worker/internal/adapter"
	"github.com/lincoln31/despacha/worker/internal/consumer"
	"github.com/lincoln31/despacha/worker/internal/notification"
)

func main() {
	// Ctrl+C o "docker stop" terminan el bucle con orden.
	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()

	queues := adapter.NewLocalSQSClient(adapter.Env("SQS_ENDPOINT", "http://localhost:9324"))
	queue := func(name string) string {
		url, err := adapter.WaitQueueURL(ctx, queues, name)
		if err != nil {
			log.Fatal(err)
		}
		return url
	}
	source, results, history := queue("notifications"), queue("api-results"), queue("audit")

	store := adapter.NewDynamoStore(
		adapter.NewLocalDynamoClient(adapter.Env("DYNAMODB_ENDPOINT", "http://localhost:58000")),
		"processed_events", "notifications", 30*24*time.Hour)

	service := notification.NewService(store, adapter.LogNotifier{},
		adapter.NewSQSPublisher(queues, results, history))

	slog.Info("esperando eventos", "cola", "notifications")
	consumer.New(queues, source, consumer.JSON(service.Handle)).Run(ctx)
}
