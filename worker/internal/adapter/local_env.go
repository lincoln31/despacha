package adapter

import (
	"context"
	"fmt"
	"os"
	"time"

	"github.com/aws/aws-sdk-go-v2/service/sqs"
)

// Env lee una variable de entorno, con un valor por defecto para ejecutar en local.
func Env(name, fallback string) string {
	if value := os.Getenv(name); value != "" {
		return value
	}
	return fallback
}

// WaitQueueURL busca una cola y reintenta: ElasticMQ puede tardar unos segundos en arrancar.
func WaitQueueURL(ctx context.Context, client *sqs.Client, name string) (string, error) {
	var err error
	for range 15 {
		var url string
		if url, err = QueueURL(ctx, client, name); err == nil {
			return url, nil
		}
		select {
		case <-ctx.Done():
			return "", ctx.Err()
		case <-time.After(2 * time.Second):
		}
	}
	return "", fmt.Errorf("la cola no está disponible: %w", err)
}
