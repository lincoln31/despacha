package adapter

import (
	"context"
	"fmt"
	"os"
	"strconv"
	"testing"
	"time"

	"github.com/aws/aws-sdk-go-v2/aws"
	"github.com/aws/aws-sdk-go-v2/service/dynamodb"
	"github.com/aws/aws-sdk-go-v2/service/dynamodb/types"
)

// Necesita DynamoDB Local con las tablas creadas: docker compose up -d dynamodb-init
func localClient(t *testing.T) *dynamodb.Client {
	t.Helper()
	endpoint := os.Getenv("DYNAMODB_ENDPOINT")
	if endpoint == "" {
		t.Skip("sin DYNAMODB_ENDPOINT")
	}
	return NewLocalDynamoClient(endpoint)
}

// Un consumidor distinto en cada ejecución evita chocar con datos anteriores.
func unique(name string) string { return fmt.Sprintf("%s-%d", name, time.Now().UnixNano()) }

func TestDynamoStoreRemembersTheEvent(t *testing.T) {
	ctx := context.Background()
	store := NewDynamoStore(localClient(t), "processed_events", unique("a"), time.Hour)

	if seen, err := store.Exists(ctx, "e1"); err != nil || seen {
		t.Fatalf("antes de marcar: seen=%v err=%v", seen, err)
	}
	if err := store.Mark(ctx, "e1"); err != nil {
		t.Fatal(err)
	}
	if seen, err := store.Exists(ctx, "e1"); err != nil || !seen {
		t.Fatalf("después de marcar: seen=%v err=%v", seen, err)
	}
}

func TestDynamoStoreKeepsTheFirstMarkAndSetsTTL(t *testing.T) {
	ctx := context.Background()
	client := localClient(t)
	store := NewDynamoStore(client, "processed_events", unique("b"), time.Hour)
	first := time.Date(2027, 1, 15, 10, 0, 0, 0, time.UTC)

	for _, moment := range []time.Time{first, first.Add(time.Minute)} {
		store.now = func() time.Time { return moment }
		if err := store.Mark(ctx, "e1"); err != nil {
			t.Fatal(err)
		}
	}

	out, err := client.GetItem(ctx, &dynamodb.GetItemInput{
		TableName: aws.String("processed_events"), Key: store.key("e1"), ConsistentRead: aws.Bool(true),
	})
	if err != nil {
		t.Fatal(err)
	}
	expires, ok := out.Item["expiresAt"].(*types.AttributeValueMemberN)
	want := strconv.FormatInt(first.Add(time.Hour).Unix(), 10)
	if !ok || expires.Value != want {
		t.Fatalf("expiresAt=%v, se esperaba %s", out.Item["expiresAt"], want)
	}
}

func TestDynamoStoreSeparatesConsumers(t *testing.T) {
	ctx := context.Background()
	client := localClient(t)
	notifications := NewDynamoStore(client, "processed_events", unique("notifications"), time.Hour)
	audit := NewDynamoStore(client, "processed_events", unique("audit"), time.Hour)

	if err := notifications.Mark(ctx, "e1"); err != nil {
		t.Fatal(err)
	}
	if seen, err := audit.Exists(ctx, "e1"); err != nil || seen {
		t.Fatalf("otro consumidor no debe verlo: seen=%v err=%v", seen, err)
	}
}

func TestDynamoStoreReportsErrors(t *testing.T) {
	store := NewDynamoStore(localClient(t), "no_existe", unique("c"), time.Hour)

	if _, err := store.Exists(context.Background(), "e1"); err == nil {
		t.Fatal("se esperaba un error al leer")
	}
	if err := store.Mark(context.Background(), "e1"); err == nil {
		t.Fatal("se esperaba un error al escribir")
	}
}
