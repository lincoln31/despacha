package notification

import (
	"context"
	"encoding/json"
	"os"
	"testing"

	"github.com/santhosh-tekuri/jsonschema/v6"
)

// Los esquemas son los mismos que usa la API en Java.
func followsContract(t *testing.T, eventType string, message []byte) error {
	t.Helper()
	compiler := jsonschema.NewCompiler()
	compiler.AssertFormat()
	schema, err := compiler.Compile("../../../contracts/schemas/" + eventType + ".schema.json")
	if err != nil {
		t.Fatal(err)
	}
	var value any
	if err := json.Unmarshal(message, &value); err != nil {
		t.Fatal(err)
	}
	return schema.Validate(value)
}

// Valida lo que el servicio produce de verdad, no un ejemplo escrito a mano.
func TestPublishedEventFollowsItsSchema(t *testing.T) {
	f := &fakes{processed: map[string]bool{}}
	if err := NewService(f, f, f).Handle(context.Background(), example(t)); err != nil {
		t.Fatal(err)
	}
	message, err := json.Marshal(f.published[0])
	if err != nil {
		t.Fatal(err)
	}

	if err := followsContract(t, NotificationSentType, message); err != nil {
		t.Fatal(err)
	}
}

func TestConsumedExampleFollowsItsSchema(t *testing.T) {
	message, err := os.ReadFile("../../../contracts/examples/order.created.json")
	if err != nil {
		t.Fatal(err)
	}

	if err := followsContract(t, OrderCreatedType, message); err != nil {
		t.Fatal(err)
	}
}
