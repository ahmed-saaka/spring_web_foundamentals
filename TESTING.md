# Testing

## Running the tests

The automated test suite can be executed with:

```powershell
mvn test
```

The tests use a separate PostgreSQL database named `frontline_tickets_test`, keeping test data separate from the development database.

## Latest test results

The latest test run completed successfully on 18 December 2026.

| Result | Count |
|---|---:|
| Tests run | 37 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |

Build result: **BUILD SUCCESS**

All 37 tests passed successfully.

## Ticket claim test coverage

The ticket claim tests cover:

- Successfully creating a ticket claim and returning `201 Created` with a `Location` header.
- Reusing the same idempotency key with the same request and receiving the original claim.
- Sending simultaneous requests with the same idempotency key and verifying that only one claim is created.
- Rejecting reuse of an idempotency key with a different quantity, buyer, or ticket type.
- Creating separate claims when different idempotency keys are supplied.
- Rejecting claims when tickets are sold out.
- Preventing overselling when different customers attempt to claim limited tickets simultaneously.
- Rejecting invalid claim quantities with `400 Bad Request` and field-level validation details.
- Returning `404 Not Found` for an unknown event.
- Returning `404 Not Found` when the requested ticket type does not exist.
- Rejecting a ticket type that belongs to a different event with `404 Not Found`.
- Rejecting requests that do not include the required `Idempotency-Key` header.
- Rejecting an idempotency key that exceeds the permitted length.
- Retrieving an existing claim using its claim ID and event ID.
- Returning `404 Not Found` when a claim does not exist or does not belong to the specified event.
- Rejecting buyer IDs that exceed the permitted length.
- Rejecting a blank idempotency key.

The availability endpoint is also checked to confirm that ticket counts are updated correctly after successful claims and remain unchanged after rejected duplicate requests.

## Existing API tests

The existing event and ticket-type API tests continue to pass. This helps verify that the new ticket claim feature has not broken the existing CRUD functionality.

The event tests also verify that:

- Deleting an event without existing claims succeeds.
- Deleting an unknown event returns `404 Not Found`.
- Deleting an event with existing ticket claims is rejected with `409 Conflict`, preserving the claim history.
- Event names exceeding the permitted length are rejected.
- Event venues exceeding the permitted length are rejected.

Ticket-type validation tests also cover name length and price precision constraints.

## Test limitations

The tests cover the main claim, retry, validation, and concurrency scenarios, but they do not cover every possible production situation.

In particular:

- The concurrency tests use two simultaneous requests at a time; they do not represent every possible production traffic pattern.
- Payment processing is not implemented or tested.
- Authentication and authorization are outside the scope of this implementation.
- The claim retrieval endpoint (`GET /api/events/{eventId}/claims/{claimId}`) does not currently enforce authentication or authorization. Anyone who can access the endpoint and identify a valid claim ID may retrieve claim details, including the buyer ID, ticket quantity, and pricing information. This is a known security limitation that should be addressed before production use.
- Refunds and claim cancellations are not implemented or tested.

The successful claim response represents a ticket claim, not a completed payment.