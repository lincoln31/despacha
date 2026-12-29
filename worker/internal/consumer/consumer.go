// Package consumer lee eventos de una cola SQS y los entrega al servicio.
package consumer

import (
	"context"
	"encoding/json"
	"fmt"
	"log/slog"
	"time"

	"github.com/aws/aws-sdk-go-v2/aws"
	"github.com/aws/aws-sdk-go-v2/service/sqs"
	"github.com/aws/aws-sdk-go-v2/service/sqs/types"
)

// Queue es la parte de SQS que usa el consumidor.
type Queue interface {
	ReceiveMessage(context.Context, *sqs.ReceiveMessageInput, ...func(*sqs.Options)) (*sqs.ReceiveMessageOutput, error)
	DeleteMessage(context.Context, *sqs.DeleteMessageInput, ...func(*sqs.Options)) (*sqs.DeleteMessageOutput, error)
}

// Handler procesa el cuerpo de un mensaje. Si devuelve error, se reintenta.
type Handler func(context.Context, []byte) error

// JSON convierte un manejador de eventos en un Handler de mensajes.
func JSON[T any](handle func(context.Context, T) error) Handler {
	return func(ctx context.Context, body []byte) error {
		var event T
		if err := json.Unmarshal(body, &event); err != nil {
			return fmt.Errorf("leer evento: %w", err)
		}
		return handle(ctx, event)
	}
}

type Consumer struct {
	queue    Queue
	queueURL string
	handle   Handler
	pause    time.Duration
}

func New(queue Queue, queueURL string, handle Handler) *Consumer {
	return &Consumer{queue: queue, queueURL: queueURL, handle: handle, pause: 2 * time.Second}
}

// Run consume hasta que se cancele el contexto.
func (c *Consumer) Run(ctx context.Context) {
	for ctx.Err() == nil {
		if err := c.poll(ctx); err != nil && ctx.Err() == nil {
			slog.Warn("no se pudo leer la cola, se reintentará", "error", err)
			select {
			case <-ctx.Done():
			case <-time.After(c.pause):
			}
		}
	}
}

func (c *Consumer) poll(ctx context.Context) error {
	out, err := c.queue.ReceiveMessage(ctx, &sqs.ReceiveMessageInput{
		QueueUrl: aws.String(c.queueURL),
		// Espera hasta que llegue algo, en vez de preguntar sin parar.
		WaitTimeSeconds:     10,
		MaxNumberOfMessages: 10,
	})
	if err != nil {
		return err
	}
	for _, message := range out.Messages {
		c.process(ctx, message)
	}
	return nil
}

// Un mensaje solo se borra si se procesó. Si no, SQS lo vuelve a entregar y,
// tras varios intentos, lo pasa a la dead-letter queue.
func (c *Consumer) process(ctx context.Context, message types.Message) {
	id := aws.ToString(message.MessageId)
	if err := c.handle(ctx, []byte(aws.ToString(message.Body))); err != nil {
		slog.Error("mensaje no procesado", "messageId", id, "error", err)
		return
	}
	if _, err := c.queue.DeleteMessage(ctx, &sqs.DeleteMessageInput{
		QueueUrl:      aws.String(c.queueURL),
		ReceiptHandle: message.ReceiptHandle,
	}); err != nil {
		slog.Error("no se pudo borrar el mensaje", "messageId", id, "error", err)
	}
}
