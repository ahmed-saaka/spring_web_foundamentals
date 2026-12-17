# Testing

## Running the tests

The automated test suite can be executed with:

```powershell
mvn test
```

The tests use a separate PostgreSQL database named `frontline_tickets_test`, keeping test data separate from the development database.

## Latest test results

The latest test run completed successfully on 17 December 2026.

| Test class | Tests | Failures |
|---|---:|---:|
| EventApiTest | 7 | 0 |
| TicketClaimApiTest | 14 | 0 |
| TicketTypeApiTest | 7 | 0 |
| **Total** | **28** | **0** |

Build result: **BUILD SUCCESS**

No tests failed, produced errors, or were skipped.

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

The availability endpoint is also checked to confirm that ticket counts are updated correctly after successful claims and remain unchanged after rejected duplicate requests.

## Existing API tests

The existing event and ticket-type API tests continue to pass. This helps verify that the new ticket claim feature has not broken the existing CRUD functionality.

The event tests also verify that:

- Deleting an event without existing claims succeeds.
- Deleting an unknown event returns `404 Not Found`.
- Deleting an event with existing ticket claims is rejected with `409 Conflict`, preserving the claim history.

## Test limitations

The tests cover the main claim, retry, validation, and concurrency scenarios, but they do not cover every possible production situation.

In particular:

- The concurrency tests use two simultaneous requests at a time; they do not represent every possible production traffic pattern.
- Payment processing is not implemented or tested.
- Authentication and authorization are outside the scope of this implementation.
- Refunds and claim cancellations are not implemented or tested.

The successful claim response represents a ticket claim, not a completed payment.