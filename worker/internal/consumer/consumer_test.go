package consumer

import (
	"context"
	"errors"
	"testing"

	"github.com/aws/aws-sdk-go-v2/aws"
	"github.com/aws/aws-sdk-go-v2/service/sqs"
	"github.com/aws/aws-sdk-go-v2/service/sqs/types"
	"github.com/lincoln31/despacha/worker/internal/notification"
)

type fakeQueue struct {
	bodies  []string
	deleted []string
}

func (q *fakeQueue) ReceiveMessage(context.Context, *sqs.ReceiveMessageInput, ...func(*sqs.Options)) (*sqs.ReceiveMessageOutput, error) {
	var messages []types.Message
	for _, body := range q.bodies {
		messages = append(messages, types.Message{Body: aws.String(body), ReceiptHandle: aws.String(body)})
	}
	return &sqs.ReceiveMessageOutput{Messages: messages}, nil
}

func (q *fakeQueue) DeleteMessage(_ context.Context, in *sqs.DeleteMessageInput, _ ...func(*sqs.Options)) (*sqs.DeleteMessageOutput, error) {
	q.deleted = append(q.deleted, aws.ToString(in.ReceiptHandle))
	return &sqs.DeleteMessageOutput{}, nil
}

func TestDeletesOnlyProcessedMessages(t *testing.T) {
	ok, failing, broken := `{"eventId":"ok"}`, `{"eventId":"falla"}`, `no es json`
	queue := &fakeQueue{bodies: []string{failing, broken, ok}}
	handle := func(_ context.Context, e notification.Event[notification.OrderCreated]) error {
		if e.EventID == "falla" {
			return errors.New("canal caído")
		}
		return nil
	}

	if err := New(queue, "cola", JSON(handle)).poll(context.Background()); err != nil {
		t.Fatal(err)
	}

	if len(queue.deleted) != 1 || queue.deleted[0] != ok {
		t.Fatalf("borrados=%v, solo se esperaba el procesado", queue.deleted)
	}
}
