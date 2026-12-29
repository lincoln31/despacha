package notification

import (
	"context"
	"encoding/json"
	"errors"
	"os"
	"regexp"
	"testing"
)

type fakes struct {
	processed map[string]bool
	sent      int
	published []Event[NotificationSent]
	fail      error
}

func (f *fakes) Exists(_ context.Context, id string) (bool, error) { return f.processed[id], nil }
func (f *fakes) Mark(_ context.Context, id string) error           { f.processed[id] = true; return nil }

func (f *fakes) Notify(context.Context, OrderCreated) error {
	if f.fail != nil {
		return f.fail
	}
	f.sent++
	return nil
}

func (f *fakes) Publish(_ context.Context, e Event[NotificationSent]) error {
	f.published = append(f.published, e)
	return nil
}

// El ejemplo de contracts/ es el mismo que verifica la API en Java.
func example(t *testing.T) Event[OrderCreated] {
	t.Helper()
	raw, err := os.ReadFile("../../../contracts/examples/order.created.json")
	if err != nil {
		t.Fatal(err)
	}
	var event Event[OrderCreated]
	if err := json.Unmarshal(raw, &event); err != nil {
		t.Fatal(err)
	}
	return event
}

func TestReadsTheContract(t *testing.T) {
	event := example(t)
	if event.Data.OrderID == "" || event.Data.CustomerEmail == "" || event.Data.Total != 45000 ||
		len(event.Data.Items) != 1 || event.Data.Items[0].Quantity != 2 {
		t.Fatalf("el contrato no se leyó completo: %+v", event)
	}
}

func TestDuplicatedEventNotifiesOnce(t *testing.T) {
	f := &fakes{processed: map[string]bool{}}
	service := NewService(f, f, f)

	for range 2 {
		if err := service.Handle(context.Background(), example(t)); err != nil {
			t.Fatal(err)
		}
	}

	if f.sent != 1 || len(f.published) != 1 {
		t.Fatalf("avisos=%d publicados=%d, se esperaba 1 y 1", f.sent, len(f.published))
	}
}

func TestFailedNotificationIsNotMarked(t *testing.T) {
	f := &fakes{processed: map[string]bool{}, fail: errors.New("canal caído")}

	err := NewService(f, f, f).Handle(context.Background(), example(t))

	if err == nil || len(f.processed) != 0 || len(f.published) != 0 {
		t.Fatalf("un fallo no debe marcar ni publicar: err=%v", err)
	}
}

func TestDerivedIDIsAStableUUID(t *testing.T) {
	id := derivedID("origen", NotificationSentType)
	uuid := regexp.MustCompile(`^[0-9a-f]{8}-[0-9a-f]{4}-8[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$`)

	if !uuid.MatchString(id) || id != derivedID("origen", NotificationSentType) {
		t.Fatalf("identificador no válido o inestable: %s", id)
	}
}

// La API en Java lee este mismo ejemplo: un campo que sobre o falte rompe la prueba.
func TestSentEventMatchesTheContract(t *testing.T) {
	file, err := os.Open("../../../contracts/examples/notification.sent.json")
	if err != nil {
		t.Fatal(err)
	}
	defer file.Close()

	decoder := json.NewDecoder(file)
	decoder.DisallowUnknownFields()
	var event Event[NotificationSent]
	if err := decoder.Decode(&event); err != nil {
		t.Fatal(err)
	}
	if event.Type != NotificationSentType || event.Data.OrderID == "" ||
		event.Data.Channel == "" || event.Data.SentAt.IsZero() {
		t.Fatalf("el contrato no se leyó completo: %+v", event)
	}
}
