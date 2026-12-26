package notification

import (
	"context"
	"crypto/sha256"
	"fmt"
	"time"
)

// Puertos: las interfaces las define quien las usa.

type ProcessedStore interface {
	Exists(ctx context.Context, eventID string) (bool, error)
	Mark(ctx context.Context, eventID string) error
}

type Notifier interface {
	Notify(ctx context.Context, order OrderCreated) error
}

type Publisher interface {
	Publish(ctx context.Context, event Event[NotificationSent]) error
}

type Service struct {
	store     ProcessedStore
	notifier  Notifier
	publisher Publisher
	now       func() time.Time
}

func NewService(store ProcessedStore, notifier Notifier, publisher Publisher) *Service {
	return &Service{store: store, notifier: notifier, publisher: publisher, now: time.Now}
}

// Handle procesa un evento order.created. Si devuelve error, el mensaje se reintenta.
// El evento se marca al final: si algo falla antes, el aviso puede repetirse, pero no se pierde.
func (s *Service) Handle(ctx context.Context, event Event[OrderCreated]) error {
	if event.Type != OrderCreatedType || event.Version != 1 {
		return fmt.Errorf("evento no soportado: %s v%d", event.Type, event.Version)
	}

	done, err := s.store.Exists(ctx, event.EventID)
	if err != nil {
		return fmt.Errorf("consultar evento: %w", err)
	}
	if done {
		return nil
	}

	if err := s.notifier.Notify(ctx, event.Data); err != nil {
		return fmt.Errorf("enviar aviso: %w", err)
	}

	sentAt := s.now().UTC()
	sent := Event[NotificationSent]{
		// Derivado del evento de origen: un reintento publica el mismo identificador.
		EventID:       derivedID(event.EventID, NotificationSentType),
		Type:          NotificationSentType,
		Version:       1,
		OccurredAt:    sentAt,
		CorrelationID: event.CorrelationID,
		Data:          NotificationSent{OrderID: event.Data.OrderID, Channel: "simulated", SentAt: sentAt},
	}
	if err := s.publisher.Publish(ctx, sent); err != nil {
		return fmt.Errorf("publicar %s: %w", NotificationSentType, err)
	}

	if err := s.store.Mark(ctx, event.EventID); err != nil {
		return fmt.Errorf("registrar evento: %w", err)
	}
	return nil
}

// derivedID genera un UUID determinista (versión 8) a partir de sus partes.
func derivedID(parts ...string) string {
	h := sha256.Sum256([]byte(fmt.Sprintf("%q", parts)))
	h[6] = h[6]&0x0f | 0x80
	h[8] = h[8]&0x3f | 0x80
	return fmt.Sprintf("%x-%x-%x-%x-%x", h[0:4], h[4:6], h[6:8], h[8:10], h[10:16])
}
