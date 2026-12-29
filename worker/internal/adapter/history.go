package adapter

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"strconv"
	"strings"
	"time"

	"github.com/aws/aws-sdk-go-v2/aws"
	"github.com/aws/aws-sdk-go-v2/service/dynamodb"
	"github.com/aws/aws-sdk-go-v2/service/dynamodb/types"
	"github.com/lincoln31/despacha/worker/internal/audit"
)

// Ancho fijo: DynamoDB ordena las claves como texto. RFC3339Nano recorta ceros y desordenaría.
const sortableTime = "2006-01-02T15:04:05.000000000Z"

const sortKey = "occurredAt#eventId"

// DynamoHistory guarda en order_history: un pedido por partición, ordenado por fecha.
type DynamoHistory struct {
	client *dynamodb.Client
	table  string
}

func NewDynamoHistory(client *dynamodb.Client, table string) *DynamoHistory {
	return &DynamoHistory{client: client, table: table}
}

// Append es idempotente: el mismo evento produce la misma clave y no se sobrescribe.
func (h *DynamoHistory) Append(ctx context.Context, event audit.Event) error {
	occurred := event.OccurredAt.UTC().Format(sortableTime)
	_, err := h.client.PutItem(ctx, &dynamodb.PutItemInput{
		TableName: aws.String(h.table),
		Item: map[string]types.AttributeValue{
			"correlationId": &types.AttributeValueMemberS{Value: event.CorrelationID},
			sortKey:         &types.AttributeValueMemberS{Value: occurred + "#" + event.EventID},
			"type":          &types.AttributeValueMemberS{Value: event.Type},
			"version":       &types.AttributeValueMemberN{Value: strconv.Itoa(event.Version)},
			"data":          &types.AttributeValueMemberS{Value: string(event.Data)},
		},
		ConditionExpression: aws.String("attribute_not_exists(correlationId)"),
	})
	var alreadyStored *types.ConditionalCheckFailedException
	if errors.As(err, &alreadyStored) {
		return nil
	}
	if err != nil {
		return fmt.Errorf("escribir en %s: %w", h.table, err)
	}
	return nil
}

// ByCorrelationID devuelve los eventos de un pedido, del más antiguo al más reciente.
func (h *DynamoHistory) ByCorrelationID(ctx context.Context, correlationID string) ([]audit.Event, error) {
	pages := dynamodb.NewQueryPaginator(h.client, &dynamodb.QueryInput{
		TableName:              aws.String(h.table),
		KeyConditionExpression: aws.String("correlationId = :id"),
		ExpressionAttributeValues: map[string]types.AttributeValue{
			":id": &types.AttributeValueMemberS{Value: correlationID},
		},
		ConsistentRead: aws.Bool(true),
	})
	var events []audit.Event
	for pages.HasMorePages() {
		page, err := pages.NextPage(ctx)
		if err != nil {
			return nil, fmt.Errorf("consultar %s: %w", h.table, err)
		}
		for _, item := range page.Items {
			event, err := toEvent(item)
			if err != nil {
				return nil, err
			}
			events = append(events, event)
		}
	}
	return events, nil
}

func toEvent(item map[string]types.AttributeValue) (audit.Event, error) {
	text := func(name string) string {
		if value, ok := item[name].(*types.AttributeValueMemberS); ok {
			return value.Value
		}
		return ""
	}
	occurred, eventID, _ := strings.Cut(text(sortKey), "#")
	at, err := time.Parse(sortableTime, occurred)
	if err != nil {
		return audit.Event{}, fmt.Errorf("fecha no válida en el historial: %w", err)
	}
	version := 0
	if value, ok := item["version"].(*types.AttributeValueMemberN); ok {
		version, _ = strconv.Atoi(value.Value)
	}
	return audit.Event{
		EventID:       eventID,
		Type:          text("type"),
		Version:       version,
		OccurredAt:    at,
		CorrelationID: text("correlationId"),
		Data:          json.RawMessage(text("data")),
	}, nil
}
