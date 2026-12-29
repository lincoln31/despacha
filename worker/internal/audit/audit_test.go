package audit

import (
	"context"
	"encoding/json"
	"os"
	"testing"
)

type memory []Event

func (m *memory) Append(_ context.Context, e Event) error { *m = append(*m, e); return nil }

func TestStoresTheContractExamples(t *testing.T) {
	history := &memory{}
	service := NewService(history)

	for _, name := range []string{"order.created", "notification.sent"} {
		raw, err := os.ReadFile("../../../contracts/examples/" + name + ".json")
		if err != nil {
			t.Fatal(err)
		}
		var event Event
		if err := json.Unmarshal(raw, &event); err != nil {
			t.Fatal(err)
		}
		if err := service.Handle(context.Background(), event); err != nil {
			t.Fatal(err)
		}
	}

	if len(*history) != 2 || (*history)[0].CorrelationID != (*history)[1].CorrelationID {
		t.Fatalf("se esperaban dos eventos del mismo pedido: %+v", *history)
	}
}

func TestRejectsAnIncompleteEvent(t *testing.T) {
	history := &memory{}

	if err := NewService(history).Handle(context.Background(), Event{EventID: "e1"}); err == nil {
		t.Fatal("se esperaba un error")
	}
	if len(*history) != 0 {
		t.Fatal("no debe guardarse")
	}
}
