# Design Rationale

## 1. Idempotency and retry safety

The ticket claim endpoint requires an `Idempotency-Key` header. This is important because a client may send a claim request but fail to receive the response due to a network problem. The client might then retry the request without knowing whether the first request succeeded.

The idempotency key allows the application to recognise a request that has already been processed. When the same key and request details are received again, the application returns the original claim instead of creating another one.

If a client reuses the same key with different request details, the application returns `409 Conflict`. This prevents one key from being used for different claims.

A unique database constraint on the idempotency key provides an additional safeguard against duplicate records.

## 2. Handling simultaneous requests

Checking for an existing claim is not enough when two requests using the same key arrive at almost the same time. Both requests could initially find that no claim exists.

To handle this, the application uses a PostgreSQL transaction-level advisory lock based on the idempotency key. A second request using the same key waits until the first transaction finishes. It can then check for the existing claim and return it instead of creating another one.

The service method is transactional, so PostgreSQL releases the lock when the transaction commits or rolls back.

## 3. Preventing ticket overselling

Ticket availability must remain correct even when different customers attempt to claim tickets simultaneously.

The application uses a conditional SQL update that increases `claimed_count` only when the requested quantity does not exceed the remaining capacity.

This check and update happen in one database operation. It prevents separate requests from both relying on an outdated availability count and claiming more tickets than the ticket type can accommodate.

If there is insufficient capacity, the service returns `409 Conflict`.

## 4. Transaction management and claim history

The ticket reservation and claim record insertion are performed within one database transaction.

This ensures that the inventory count and claim history remain consistent. If saving the claim fails, the inventory update is rolled back as well.

The `ticket_claims` table stores details including the event, ticket type, buyer, quantity, unit price, total price, idempotency key and creation timestamp.

The event and ticket type names are also stored with the claim. This preserves useful information about the claim even if those names are changed later.

## 5. Supporting future ticket categories

Ticket categories such as Standard and VIP can be represented as separate records in the `ticket_types` table.

Each ticket type has its own price, capacity and claimed count. The claim operation works with a ticket type ID rather than relying on hard-coded category names.

This means additional ticket categories can be introduced by adding ticket type records without rewriting the core claim logic.

## 6. Improvement beyond the original feature

An availability endpoint was added:

`GET /api/events/{eventId}/ticket-types/{ticketTypeId}/availability`

It returns the ticket type's capacity, claimed count, available count and maximum quantity allowed per request.

This gives clients a way to check availability before submitting a claim. It can help reduce unnecessary failed requests and improve the customer experience.

However, availability is only a snapshot. Another customer may claim tickets immediately afterwards, so the conditional database update remains responsible for enforcing the actual capacity limit.

## 7. HTTP response choices

The claim endpoint uses the following status codes:

- `201 Created` when a claim is successfully created. The response includes a `Location` header identifying the created claim.
- `400 Bad Request` when the request is invalid or the required idempotency header is missing.
- `404 Not Found` when the requested event or ticket type cannot be found for that event.
- `409 Conflict` when there are insufficient tickets or an idempotency key is reused with different request details.

These responses help clients understand whether a request succeeded, needs correction or conflicts with the current state of the system.

## 8. Scope and existing functionality

The implementation uses PostgreSQL for persistent storage and keeps the existing event and ticket type CRUD functionality.

Payment processing, authentication, refunds and claim cancellations are outside the scope of this feature. A successful claim therefore represents a reservation of tickets, not confirmation of payment.