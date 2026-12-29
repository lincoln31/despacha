package adapter

import (
	"context"
	"errors"
	"fmt"
	"strconv"
	"time"

	"github.com/aws/aws-sdk-go-v2/aws"
	"github.com/aws/aws-sdk-go-v2/service/dynamodb"
	"github.com/aws/aws-sdk-go-v2/service/dynamodb/types"
)

// DynamoStore recuerda en DynamoDB los eventos que un consumidor ya procesó.
type DynamoStore struct {
	client   *dynamodb.Client
	table    string
	consumer string
	ttl      time.Duration
	now      func() time.Time
}

// NewDynamoStore crea el almacén de un consumidor. Pasado ttl, DynamoDB borra el registro.
func NewDynamoStore(client *dynamodb.Client, table, consumer string, ttl time.Duration) *DynamoStore {
	return &DynamoStore{client: client, table: table, consumer: consumer, ttl: ttl, now: time.Now}
}

// La clave incluye el consumidor: cada uno procesa el mismo evento por su cuenta.
func (s *DynamoStore) key(eventID string) map[string]types.AttributeValue {
	return map[string]types.AttributeValue{
		"consumer": &types.AttributeValueMemberS{Value: s.consumer},
		"eventId":  &types.AttributeValueMemberS{Value: eventID},
	}
}

func (s *DynamoStore) Exists(ctx context.Context, eventID string) (bool, error) {
	out, err := s.client.GetItem(ctx, &dynamodb.GetItemInput{
		TableName: aws.String(s.table),
		Key:       s.key(eventID),
		// Sin esto, una lectura justo después de escribir podría no ver el registro.
		ConsistentRead: aws.Bool(true),
	})
	if err != nil {
		return false, fmt.Errorf("leer %s: %w", s.table, err)
	}
	return len(out.Item) > 0, nil
}

// Mark registra el evento con una escritura condicional: el primer registro no se sobrescribe.
func (s *DynamoStore) Mark(ctx context.Context, eventID string) error {
	now := s.now().UTC()
	item := s.key(eventID)
	item["processedAt"] = &types.AttributeValueMemberS{Value: now.Format(time.RFC3339Nano)}
	// El TTL de DynamoDB espera segundos desde 1970.
	item["expiresAt"] = &types.AttributeValueMemberN{Value: strconv.FormatInt(now.Add(s.ttl).Unix(), 10)}

	_, err := s.client.PutItem(ctx, &dynamodb.PutItemInput{
		TableName:           aws.String(s.table),
		Item:                item,
		ConditionExpression: aws.String("attribute_not_exists(eventId)"),
	})
	var alreadyMarked *types.ConditionalCheckFailedException
	if errors.As(err, &alreadyMarked) {
		return nil
	}
	if err != nil {
		return fmt.Errorf("escribir en %s: %w", s.table, err)
	}
	return nil
}
