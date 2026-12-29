package adapter

import (
	"context"
	"encoding/json"
	"fmt"

	"github.com/aws/aws-sdk-go-v2/aws"
	"github.com/aws/aws-sdk-go-v2/credentials"
	"github.com/aws/aws-sdk-go-v2/service/sqs"
	"github.com/lincoln31/despacha/worker/internal/notification"
)

// NewLocalSQSClient apunta a ElasticMQ, que no valida las credenciales.
func NewLocalSQSClient(endpoint string) *sqs.Client {
	return sqs.New(sqs.Options{
		BaseEndpoint: aws.String(endpoint),
		Region:       "us-east-1",
		Credentials:  credentials.NewStaticCredentialsProvider("local", "local", ""),
	})
}

// QueueURL obtiene la dirección de una cola a partir de su nombre.
func QueueURL(ctx context.Context, client *sqs.Client, name string) (string, error) {
	out, err := client.GetQueueUrl(ctx, &sqs.GetQueueUrlInput{QueueName: aws.String(name)})
	if err != nil {
		return "", fmt.Errorf("buscar la cola %s: %w", name, err)
	}
	return aws.ToString(out.QueueUrl), nil
}

// SQSPublisher hace de bus en local: copia el evento a cada cola que lo consume.
type SQSPublisher struct {
	client    *sqs.Client
	queueURLs []string
}

func NewSQSPublisher(client *sqs.Client, queueURLs ...string) *SQSPublisher {
	return &SQSPublisher{client: client, queueURLs: queueURLs}
}

func (p *SQSPublisher) Publish(ctx context.Context, event notification.Event[notification.NotificationSent]) error {
	body, err := json.Marshal(event)
	if err != nil {
		return fmt.Errorf("serializar el evento: %w", err)
	}
	for _, url := range p.queueURLs {
		if _, err := p.client.SendMessage(ctx, &sqs.SendMessageInput{
			QueueUrl:    aws.String(url),
			MessageBody: aws.String(string(body)),
		}); err != nil {
			return fmt.Errorf("enviar a %s: %w", url, err)
		}
	}
	return nil
}
