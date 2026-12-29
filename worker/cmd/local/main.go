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

	queues := adapter.NewLocalSQSClient(env("SQS_ENDPOINT", "http://localhost:9324"))
	source := queueURL(ctx, func() (string, error) { return adapter.QueueURL(ctx, queues, "notifications") })
	results := queueURL(ctx, func() (string, error) { return adapter.QueueURL(ctx, queues, "api-results") })
	audit := queueURL(ctx, func() (string, error) { return adapter.QueueURL(ctx, queues, "audit") })

	store := adapter.NewDynamoStore(
		adapter.NewLocalDynamoClient(env("DYNAMODB_ENDPOINT", "http://localhost:58000")),
		"processed_events", "notifications", 30*24*time.Hour)

	service := notification.NewService(store, adapter.LogNotifier{},
		adapter.NewSQSPublisher(queues, results, audit))

	slog.Info("esperando eventos", "cola", "notifications")
	consumer.New(queues, source, service.Handle).Run(ctx)
}

func env(name, fallback string) string {
	if value := os.Getenv(name); value != "" {
		return value
	}
	return fallback
}

// ElasticMQ puede tardar unos segundos en arrancar.
func queueURL(ctx context.Context, find func() (string, error)) string {
	for attempt := 1; ; attempt++ {
		url, err := find()
		if err == nil {
			return url
		}
		if attempt == 15 || ctx.Err() != nil {
			log.Fatal(err)
		}
		time.Sleep(2 * time.Second)
	}
}
