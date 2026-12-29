package adapter

import (
	"context"
	"encoding/json"
	"testing"
	"time"

	"github.com/lincoln31/despacha/worker/internal/audit"
)

func TestDynamoHistoryReturnsEventsInOrderWithoutDuplicates(t *testing.T) {
	ctx := context.Background()
	history := NewDynamoHistory(localClient(t), "order_history")
	order := unique("pedido")
	base := time.Date(2027, 1, 15, 10, 30, 5, 0, time.UTC)
	event := func(id string, at time.Time) audit.Event {
		return audit.Event{EventID: id, Type: "tipo." + id, Version: 1, OccurredAt: at,
			CorrelationID: order, Data: json.RawMessage(`{"n":1}`)}
	}
	// El posterior llega primero, y solo se distingue por medio segundo.
	later := event("b", base.Add(500*time.Millisecond))
	earlier := event("a", base)

	for _, e := range []audit.Event{later, earlier, later} {
		if err := history.Append(ctx, e); err != nil {
			t.Fatal(err)
		}
	}

	events, err := history.ByCorrelationID(ctx, order)
	if err != nil {
		t.Fatal(err)
	}
	if len(events) != 2 || events[0].EventID != "a" || events[1].EventID != "b" {
		t.Fatalf("orden o duplicados incorrectos: %+v", events)
	}
	if !events[1].OccurredAt.Equal(later.OccurredAt) || string(events[1].Data) != `{"n":1}` ||
		events[1].Version != 1 || events[1].Type != "tipo.b" {
		t.Fatalf("el evento no se recuperó completo: %+v", events[1])
	}
}
