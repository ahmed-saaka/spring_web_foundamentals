
# Frontline Tickets – API Design Note

## 1. Introduction

The purpose of this work is to extend the existing Frontline Tickets API to allow customers to claim tickets safely.

The new functionality must:

- Prevent tickets from being oversold.
- Prevent duplicate claims when clients retry requests because of network problems.
- Keep a record of successful claims.
- Allow customers to check ticket availability and prices.
- Explain clearly why a claim request is rejected.
- Support different ticket categories, each with its own capacity and price.

The existing event and ticket-type CRUD functionality must continue working without breaking its existing tests.

## 2. Application Structure

We will maintain the existing layered application structure.

| Layer | Responsibility |
|---|---|
| Controller | Receives HTTP requests and returns HTTP responses. |
| Service | Applies business rules and processes ticket claims. |
| Repository | Reads and writes information in the database. |
| Model | Represents database records. |
| DTO | Controls the information received from and sent to clients. |
| Global exception handler | Returns consistent error responses. |

We will use constructor injection to provide dependencies to classes.

We will use PostgreSQL with Spring JDBC (`JdbcTemplate`) for database operations. We will not introduce JPA or Hibernate.

## 3. Database Design

We will use three main tables.

### Events

Stores event information, such as the event name and location.

### Ticket Types

Stores the different ticket categories belonging to each event.

Important fields:

- `id`
- `event_id`
- `name`
- `price`
- `capacity`
- `claimed_count`

`claimed_count` represents the total number of individual tickets claimed, not the number of claim records.

For example, if a customer claims 3 tickets, the claimed count increases by 3.

### Ticket Claims

Stores successful customer claims.

Important fields:

- `id`
- `event_id`
- `event_name`
- `ticket_type_id`
- `ticket_type_name`
- `buyer_id`
- `quantity`
- `unit_price`
- `total_price`
- `idempotency_key`
- `created_at`

We will save the event name, ticket type name and prices at the time of the claim. This preserves the original claim information even if event details, ticket names or prices change later.

The `idempotency_key` must be unique across the entire API.

## 4. Claiming Tickets

**Endpoint**

`POST /api/events/{eventId}/claims`

Required header:

`Idempotency-Key`

Example request:

```json
{
  "ticketTypeId": 3,
  "buyerId": "BUYER-001",
  "quantity": 3
}
```

A customer can request between 1 and 10 tickets per claim.

The API will:

1. Check that the event exists.
2. Check that the ticket type exists and belongs to the event.
3. Validate the requested quantity.
4. Check whether the idempotency key has already been used.
5. Check the latest ticket availability.
6. Create the claim if enough tickets are available.
7. Update the claimed count.

On successful creation, the API returns:

- HTTP `201 Created`.
- The claim details.
- A `Location` header pointing to `/api/events/{eventId}/claims/{claimId}`.

A claim is created only when enough tickets are available for the entire requested quantity.

## 5. Checking Ticket Availability

Customers should be able to check how many tickets remain and how much each ticket costs before making a claim.

**Endpoint**

`GET /api/events/{eventId}/ticket-types/{ticketTypeId}/availability`

Example response:

```json
{
  "eventId": 2,
  "ticketTypeId": 3,
  "ticketTypeName": "Conference pass",
  "price": 300.00,
  "capacity": 50,
  "claimedCount": 47,
  "availableCount": 3,
  "maximumAllowedPerRequest": 10,
  "message": "3 tickets are currently available."
}
```

The message will change depending on availability:

- More than one ticket: "3 tickets are currently available."
- One ticket: "Only 1 ticket is currently available."
- No tickets: "Sorry, this ticket type is sold out."

Availability information does not reserve tickets. The claim endpoint must always check the latest availability before creating a claim.

## 6. Claim Rejection and Customer Messages

The API must explain why a claim was rejected. Customers should receive useful information instead of a general error message.

### A. Requested Quantity Exceeds Availability

Suppose only 3 tickets remain and a customer requests 5.

HTTP `409 Conflict`

```json
{
  "status": 409,
  "error": "Insufficient tickets available",
  "message": "You requested 5 tickets, but only 3 are currently available.",
  "requestedQuantity": 5,
  "availableCount": 3
}
```

No claim is created, and the claimed count remains unchanged.

The customer can then decide whether to submit another request for a smaller quantity.

### B. Requested Quantity Exceeds the Maximum of 10

Suppose a customer requests 11 tickets.

HTTP `400 Bad Request`

```json
{
  "status": 400,
  "error": "Invalid ticket quantity",
  "message": "You can claim a maximum of 10 tickets per request. You requested 11.",
  "requestedQuantity": 11,
  "maximumAllowedPerRequest": 10
}
```

### C. No Tickets Are Available

HTTP `409 Conflict`

```json
{
  "status": 409,
  "error": "Tickets sold out",
  "message": "Sorry, no tickets are currently available.",
  "requestedQuantity": 2,
  "availableCount": 0
}
```

### Other Rejection Rules

| Situation | HTTP status | Explanation |
|---|---:|---|
| Quantity is zero or negative | 400 | Quantity must be at least 1. |
| Quantity exceeds 10 | 400 | Maximum is 10 tickets per request. |
| Missing or invalid required input | 400 | Explains which input is invalid. |
| Missing idempotency key | 400 | An idempotency key is required. |
| Event does not exist | 404 | Event was not found. |
| Ticket type does not exist | 404 | Ticket type was not found. |
| Ticket type belongs to another event | 404 | Ticket type was not found for that event. |
| Claim does not exist | 404 | Claim was not found. |
| Same key used with different request details | 409 | The key has already been used for another request. |
| Capacity reduction below claimed count | 409 | Capacity cannot be lower than tickets already claimed. |
| Deleting an event or ticket type with claims | 409 | Existing claims prevent deletion. |

All errors will use a consistent response structure. Validation errors will include field-level details where appropriate.

## 7. Preventing Duplicate Claims with Idempotency Keys

The API will use an idempotency key supplied in the request header.

The key must be unique across the entire API.

The following rules will apply:

- **First request:** Process the claim normally.
- **Same key and same request details:** Return the original claim without increasing the claimed count again.
- **Same key but different request details:** Return `409 Conflict`.
- **Different key:** Treat it as a new claim request.

The request details used for comparison include the event, ticket type, buyer and quantity.

The database will enforce uniqueness of the idempotency key.

We must also handle two identical requests arriving at nearly the same time. The database uniqueness constraint will help prevent duplicate claim records in this situation.

A repeated successful request will return the original claim response, including its original claim ID and `Location` header.

## 8. Preventing Overselling

The system must prevent customers from claiming more tickets than the available capacity, even when several customers submit requests at almost the same time.

We will use a conditional database update:

```sql
UPDATE ticket_types
SET claimed_count = claimed_count + ?
WHERE id = ?
AND claimed_count + ? <= capacity;
```

This allows the database to increase the claimed count only when enough tickets remain.

If no row is updated, the request cannot be fulfilled.

The service will then return `409 Conflict` and include the latest available quantity in the rejection response.

The claimed-count update and claim insertion will happen in one database transaction using Spring's `@Transactional`.

This ensures that if either operation fails, both operations are rolled back.

## 9. Protecting Existing Records

Two additional rules will protect ticket information:

- A ticket capacity cannot be reduced below the number of tickets already claimed.
- An event or ticket type cannot be deleted while claims reference it.

The service will check these rules, and PostgreSQL foreign-key constraints will provide additional protection.

## 10. Retrieving a Claim

Customers should be able to retrieve the details of a successful claim.

**Endpoint**

`GET /api/events/{eventId}/claims/{claimId}`

The API returns:

- HTTP `200 OK` with the claim details when found.
- HTTP `404 Not Found` when the claim does not exist.

The response will contain the saved event name, ticket type name, buyer, quantity, unit price, total price and creation date.

## 11. Validation and Exception Handling

We will use Bean Validation to validate incoming request data.

The global exception handler will handle:

- Invalid input: `400 Bad Request`.
- Missing resources: `404 Not Found`.
- Business conflicts: `409 Conflict`.

Error responses will contain understandable messages. Internal database errors and technical details must not be exposed to customers.

## 12. Testing

We will test both the existing API and the new functionality.

| Test area | What we will verify |
|---|---|
| Existing functionality | Event and ticket-type CRUD still works. |
| Successful claim | Claim is saved and claimed count increases correctly. |
| Quantity validation | Values below 1 or above 10 are rejected. |
| Insufficient availability | Customer sees requested and available quantities. |
| Sold-out ticket type | Customer receives a clear message. |
| Availability endpoint | Correct price and available quantity are returned. |
| Idempotency | Repeated requests do not create duplicate claims. |
| Different request, same key | API returns 409. |
| Concurrent claims | Tickets cannot be oversold. |
| Claim retrieval | Existing claims can be retrieved. |
| Capacity changes | Capacity cannot be reduced below claimed count. |
| Deletion | Events and ticket types with claims cannot be deleted. |

Tests will use a separate PostgreSQL test database so they do not interfere with normal application data.

All existing tests must continue passing.

## 13. Additional Scope and Limitations

The following are outside this implementation:

- Payment processing.
- Buyer registration and authentication.
- Email or SMS notifications.
- Refunds and cancellations.
- Administrative dashboards.

A successful ticket claim does not mean payment has been received.

Claim records will be retained as historical records.

## Final Agreed Decisions

| Decision | Agreed approach |
|---|---|
| Database | PostgreSQL |
| Maximum tickets per request | 10 |
| Minimum tickets per request | 1 |
| Duplicate protection | Idempotency key |
| Availability | Before and during claiming |
| Rejected claim | Clear reason and available quantity |
| Overselling protection | Conditional database update |
| Claim history | Retained |
| Database operations | Spring JDBC |
