package consumer_test

import (
	"context"
	"encoding/json"
	"os"
	"testing"
	"time"

	"github.com/aws/aws-sdk-go-v2/aws"
	"github.com/aws/aws-sdk-go-v2/service/sqs"
	"github.com/lincoln31/despacha/worker/internal/adapter"
	"github.com/lincoln31/despacha/worker/internal/consumer"
	"github.com/lincoln31/despacha/worker/internal/notification"
)

// Recorre el camino completo con ElasticMQ: cola de entrada, servicio y cola de salida.
// Usa colas propias para no competir con el consumidor de Docker Compose.
func TestConsumesAndPublishesThroughElasticMQ(t *testing.T) {
	endpoint := os.Getenv("SQS_ENDPOINT")
	if endpoint == "" {
		t.Skip("sin SQS_ENDPOINT")
	}
	ctx, cancel := context.WithTimeout(context.Background(), 20*time.Second)
	defer cancel()
	client := adapter.NewLocalSQSClient(endpoint)

	createQueue := func(name string) string {
		out, err := client.CreateQueue(ctx, &sqs.CreateQueueInput{
			QueueName: aws.String(name + "-" + time.Now().Format("150405-000000000")),
		})
		if err != nil {
			t.Fatal(err)
		}
		t.Cleanup(func() {
			client.DeleteQueue(context.Background(), &sqs.DeleteQueueInput{QueueUrl: out.QueueUrl})
		})
		return aws.ToString(out.QueueUrl)
	}
	in, out := createQueue("test-in"), createQueue("test-out")

	body, err := os.ReadFile("../../../contracts/examples/order.created.json")
	if err != nil {
		t.Fatal(err)
	}
	if _, err := client.SendMessage(ctx, &sqs.SendMessageInput{
		QueueUrl: aws.String(in), MessageBody: aws.String(string(body)),
	}); err != nil {
		t.Fatal(err)
	}

	service := notification.NewService(&adapter.MemoryStore{}, adapter.LogNotifier{},
		adapter.NewSQSPublisher(client, out))
	go consumer.New(client, in, consumer.JSON(service.Handle)).Run(ctx)

	received, err := client.ReceiveMessage(ctx, &sqs.ReceiveMessageInput{
		QueueUrl: aws.String(out), WaitTimeSeconds: 10,
	})
	if err != nil || len(received.Messages) != 1 {
		t.Fatalf("no llegó notification.sent: %v", err)
	}
	var sent notification.Event[notification.NotificationSent]
	if err := json.Unmarshal([]byte(aws.ToString(received.Messages[0].Body)), &sent); err != nil {
		t.Fatal(err)
	}
	if sent.Type != notification.NotificationSentType || sent.Data.OrderID != "c2a9e5f4-8b17-4d2c-a6e3-5f1b9d7c4e82" {
		t.Fatalf("evento inesperado: %+v", sent)
	}
}
