// Package audit guarda la historia de cada pedido a partir de sus eventos.
package audit

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"time"
)

// Event es el sobre común. Los datos se guardan tal como llegan, sea cual sea el tipo.
type Event struct {
	EventID       string          `json:"eventId"`
	Type          string          `json:"type"`
	Version       int             `json:"version"`
	OccurredAt    time.Time       `json:"occurredAt"`
	CorrelationID string          `json:"correlationId"`
	Data          json.RawMessage `json:"data"`
}

// History es el puerto de almacenamiento. Guardar dos veces el mismo evento no lo duplica.
type History interface {
	Append(ctx context.Context, event Event) error
}

type Service struct{ history History }

func NewService(history History) *Service { return &Service{history: history} }

// Handle guarda cualquier evento, también los de tipos que aún no existen.
func (s *Service) Handle(ctx context.Context, event Event) error {
	if event.EventID == "" || event.Type == "" || event.CorrelationID == "" || event.OccurredAt.IsZero() {
		return errors.New("evento incompleto")
	}
	if err := s.history.Append(ctx, event); err != nil {
		return fmt.Errorf("guardar en el historial: %w", err)
	}
	return nil
}
