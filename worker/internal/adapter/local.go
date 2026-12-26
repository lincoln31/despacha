// Package adapter implementa los puertos. Estas versiones sirven para ejecutar en local.
package adapter

import (
	"context"
	"log/slog"
	"sync"

	"github.com/lincoln31/despacha/worker/internal/notification"
)

type MemoryStore struct{ seen sync.Map }

func (s *MemoryStore) Exists(_ context.Context, id string) (bool, error) {
	_, ok := s.seen.Load(id)
	return ok, nil
}

func (s *MemoryStore) Mark(_ context.Context, id string) error {
	s.seen.Store(id, true)
	return nil
}

type LogNotifier struct{}

func (LogNotifier) Notify(_ context.Context, order notification.OrderCreated) error {
	slog.Info("aviso simulado", "orderId", order.OrderID)
	return nil
}

type LogPublisher struct{}

func (LogPublisher) Publish(_ context.Context, event notification.Event[notification.NotificationSent]) error {
	slog.Info("evento publicado", "type", event.Type, "correlationId", event.CorrelationID)
	return nil
}
