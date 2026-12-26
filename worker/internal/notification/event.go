// Package notification avisa al cliente cuando se crea un pedido.
package notification

import "time"

const (
	OrderCreatedType     = "order.created"
	NotificationSentType = "notification.sent"
)

// Event es el sobre común definido en contracts/.
type Event[T any] struct {
	EventID       string    `json:"eventId"`
	Type          string    `json:"type"`
	Version       int       `json:"version"`
	OccurredAt    time.Time `json:"occurredAt"`
	CorrelationID string    `json:"correlationId"`
	Data          T         `json:"data"`
}

type Item struct {
	ProductID string `json:"productId"`
	Quantity  int    `json:"quantity"`
}

type OrderCreated struct {
	OrderID       string `json:"orderId"`
	CustomerEmail string `json:"customerEmail"`
	Total         int64  `json:"total"`
	Items         []Item `json:"items"`
}

type NotificationSent struct {
	OrderID string    `json:"orderId"`
	Channel string    `json:"channel"`
	SentAt  time.Time `json:"sentAt"`
}
