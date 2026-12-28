# Message creation via Kafka

Publish a JSON string to `orbit.message.create` using the globally unique message ID as the Kafka key. The consumer group is `message-create`. Only trusted producers may publish. Each producer must validate the tenant and recipients before publishing.

```json
{
  "id": "01a2a76ec2127e0a88c9de152e512473",
  "tenantId": "tenant-1",
  "business": "ORDER_READY",
  "title": "Order ready",
  "content": "Your order is ready for collection.",
  "url": "/orders",
  "recipients": [
    {"userId": "user-1", "sendMode": "SYSTEM"},
    {"userId": "user-2", "sendMode": "SYSTEM"},
    {"userId": "user-1", "sendMode": "EMAIL", "deliveryAddress": "user@example.org"}
  ]
}
```

Java producers use the shared framework-core contract and the configured string serializer.

```java
producer.send(MessageCreateEvent.TOPIC, event.id(), mapper.writeValueAsString(event)).join();
```

- Reuse the same ID for retries. Each distinct message needs its own ID of up to 32 characters. Replays of persisted messages are ignored.
- Supply one target per user and channel. SYSTEM creates an unread inbox item. EMAIL and SMS create independent pending deliveries. SMS requires an installed sender.
- Omit deliveryAddress for SYSTEM. External addresses are optional snapshots of up to 128 characters. Keep credentials out of Kafka and the shared body.
- The consumer retries transient database failures. Invalid JSON and invalid envelopes are non-retryable. Monitor consumer errors and correct invalid events before resubmitting.

## Migration

Publish framework-core first and rebuild IAM and Message against that version. Provision the new topic and ACLs before switching producers. Stop old welcome publishers and let the old message-tenant-welcome group drain orbit.tenant.welcome before retiring its consumer. The new consumer reads only the new topic. Pending IAM outbox rows retain their existing format and are converted at publication time.
